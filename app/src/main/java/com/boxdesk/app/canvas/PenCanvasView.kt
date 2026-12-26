package com.boxdesk.app.canvas

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.ink.authoring.InProgressStrokeId
import androidx.ink.authoring.InProgressStrokesFinishedListener
import androidx.ink.authoring.InProgressStrokesView
import androidx.ink.brush.Brush
import androidx.ink.brush.StockBrushes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import androidx.input.motionprediction.MotionEventPredictor

/**
 * The paper. The stroke being drawn is shown by Ink's low-latency layer ([wet]); once the pen lifts,
 * it moves to the normal layer ([dry]). Only the pen draws, so a palm or finger never leaves a mark.
 *
 * This is a plain Android view rather than a composable so pen events arrive directly, with all of
 * their history and pressure samples.
 */
@SuppressLint("ViewConstructor")
class PenCanvasView(
    context: Context,
    private val strokes: MutableList<Stroke>,
) : FrameLayout(context) {

    private val dry = DryView(context)
    private val wet = InProgressStrokesView(context)
    private val predictor = MotionEventPredictor.newInstance(this)
    private val pageToView = Matrix()
    private val viewToPage = Matrix()

    private var brush = Brush.createWithColorIntArgb(
        family = StockBrushes.pressurePen(),
        colorIntArgb = Color.BLACK,
        size = PEN_SIZE,
        epsilon = EPSILON,
    )

    /** The pen currently touching the paper. Device id matters: a palm reports on a different device. */
    private class ActivePen(val deviceId: Int, val pointerId: Int, val strokeId: InProgressStrokeId)

    private var active: ActivePen? = null

    var deskColor: Int = Color.LTGRAY
        set(value) {
            field = value
            dry.invalidate()
        }

    init {
        addView(dry, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(wet, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        wet.addFinishedStrokesListener(object : InProgressStrokesFinishedListener {
            override fun onStrokesFinished(strokes: Map<InProgressStrokeId, Stroke>) = keep(strokes)
        })
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        wet.eagerInit() // So the first stroke isn't slower than the rest.
    }

    /** Collects strokes that are finished but not yet handed over. Call before hiding the canvas. */
    fun flush() = keep(wet.getFinishedStrokes())

    private fun keep(finished: Map<InProgressStrokeId, Stroke>) {
        if (finished.isEmpty()) return
        strokes += finished.values
        // Both in the same frame, so the stroke doesn't flicker as it changes layer.
        dry.invalidate()
        wet.removeFinishedStrokes(finished.keys)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w == 0 || h == 0) return
        val fit = PageFit.inside(w, h, margin = 12 * resources.displayMetrics.density)
        pageToView.setScale(fit.scale, fit.scale)
        pageToView.postTranslate(fit.offsetX, fit.offsetY)
        pageToView.invert(viewToPage)
        // Hide ink that runs off the edge of the paper.
        wet.maskPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
            addPath(
                Path().apply { addRect(0f, 0f, Page.WIDTH, Page.HEIGHT, Path.Direction.CW) },
                pageToView,
            )
        }
        dry.invalidate()
    }

    override fun onInterceptTouchEvent(event: MotionEvent) = true

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val pen = active
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> startIfPen(event)

            MotionEvent.ACTION_MOVE -> if (pen != null && pen.deviceId == event.deviceId) {
                predictor.record(event)
                // Ink reads the event's history itself. The prediction is only drawn, never kept.
                val prediction = predictor.predict()
                wet.addToStroke(event, pen.pointerId, pen.strokeId, prediction)
                prediction?.recycle()
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> if (
                pen != null && pen.deviceId == event.deviceId &&
                pen.pointerId == event.getPointerId(event.actionIndex)
            ) {
                predictor.record(event)
                active = null
                if (event.flags and MotionEvent.FLAG_CANCELED != 0) {
                    wet.cancelStroke(pen.strokeId, event)
                } else {
                    wet.finishStroke(event, pen.pointerId, pen.strokeId)
                }
            }

            MotionEvent.ACTION_CANCEL -> if (pen != null && pen.deviceId == event.deviceId) {
                active = null
                wet.cancelStroke(pen.strokeId, event)
            }
        }
        return true
    }

    private fun startIfPen(event: MotionEvent) {
        val index = event.actionIndex
        if (event.getToolType(index) != MotionEvent.TOOL_TYPE_STYLUS) return
        // A new pen-down means the old stroke's pen-up never arrived.
        active?.let { wet.cancelStroke(it.strokeId, null) }
        requestUnbufferedDispatch(event) // Deliver pen samples at once instead of once per frame.
        predictor.record(event)
        val pointerId = event.getPointerId(index)
        active = ActivePen(event.deviceId, pointerId, wet.startStroke(event, pointerId, brush, viewToPage))
    }

    private inner class DryView(context: Context) : View(context) {
        private val renderer = CanvasStrokeRenderer.create()
        private val paper = Paint().apply { color = Color.WHITE }

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(deskColor)
            canvas.save()
            canvas.concat(pageToView)
            canvas.clipRect(0f, 0f, Page.WIDTH, Page.HEIGHT)
            canvas.drawRect(0f, 0f, Page.WIDTH, Page.HEIGHT, paper)
            strokes.forEach { renderer.draw(canvas, it, pageToView) }
            canvas.restore()
        }
    }

    private companion object {
        /** Page units; about 0.8 mm at its widest. */
        const val PEN_SIZE = 3f

        /** Smallest detail Ink keeps, in page units. Fine enough to stay smooth when zoomed in. */
        const val EPSILON = 0.025f
    }
}
