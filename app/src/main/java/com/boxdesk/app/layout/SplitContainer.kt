package com.boxdesk.app.layout

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import kotlin.math.roundToInt

/**
 * Holds the website and canvas side by side. The children are added once and only ever moved, resized
 * or hidden, never removed, so the page can't reload when the layout changes.
 */
class SplitContainer(
    context: Context,
    private val webBar: View,
    private val webHost: View,
    private val canvasBar: View,
    private val canvas: View,
    private val onDividerMoved: (SplitState) -> Unit,
) : ViewGroup(context) {

    private val density = resources.displayMetrics.density
    private val barHeight = (56 * density).roundToInt()
    private val dividerWidth = (24 * density).roundToInt()
    private val divider = DividerView(context)

    /** Space taken by the on-screen keyboard. Only the website needs to make room for it. */
    var keyboardHeight = 0
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    var state = SplitState()
        set(value) {
            field = value
            val canvasOpen = value.mode != ScreenMode.WEB
            canvasBar.visibility = if (canvasOpen) VISIBLE else GONE
            canvas.visibility = if (canvasOpen) VISIBLE else GONE
            divider.visibility = if (value.mode == ScreenMode.SPLIT) VISIBLE else GONE
            requestLayout()
        }

    init {
        // Order matters: later children are drawn on top.
        listOf(webBar, webHost, divider, canvasBar, canvas).forEach(::addView)
        state = SplitState()
    }

    fun setDividerColors(background: Int, grip: Int) = divider.setColors(background, grip)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        val innerHeight = (height - paddingTop - paddingBottom).coerceAtLeast(0)
        val body = (innerHeight - barHeight).coerceAtLeast(0)
        val keyboard = (keyboardHeight - paddingBottom).coerceAtLeast(0)
        val panes = panes(width)
        webBar.measureExactly(panes.webWidth, barHeight)
        webHost.measureExactly(panes.webWidth, (body - keyboard).coerceAtLeast(0))
        if (canvas.visibility != GONE) {
            canvasBar.measureExactly(panes.canvasWidth, barHeight)
            canvas.measureExactly(panes.canvasWidth, body)
        }
        if (divider.visibility != GONE) divider.measureExactly(dividerWidth, innerHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val panes = panes(r - l)
        val bodyTop = paddingTop + barHeight
        webBar.place(paddingLeft + panes.webX, paddingTop)
        webHost.place(paddingLeft + panes.webX, bodyTop)
        if (canvas.visibility != GONE) {
            canvasBar.place(paddingLeft + panes.canvasX, paddingTop)
            canvas.place(paddingLeft + panes.canvasX, bodyTop)
        }
        if (divider.visibility != GONE) divider.place(paddingLeft + panes.dividerX, paddingTop)
    }

    private fun innerWidth(width: Int) = (width - paddingLeft - paddingRight).coerceAtLeast(0)
    private fun panes(width: Int) = state.panes(innerWidth(width), dividerWidth)

    private fun View.measureExactly(w: Int, h: Int) = measure(
        MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY),
    )

    private fun View.place(x: Int, y: Int) = layout(x, y, x + measuredWidth, y + measuredHeight)

    /** Follows the finger or pen while dragging; the panes resize once, on release. */
    private inner class DividerView(context: Context) : View(context) {
        private val grip = Paint(Paint.ANTI_ALIAS_FLAG)
        private var downX = 0f

        init {
            contentDescription = "Drag to resize"
            elevation = 4 * density
        }

        fun setColors(background: Int, gripColor: Int) {
            setBackgroundColor(background)
            grip.color = gripColor
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val halfWidth = 2.5f * density
            val halfHeight = 28 * density
            val cx = width / 2f
            val cy = height / 2f
            canvas.drawRoundRect(cx - halfWidth, cy - halfHeight, cx + halfWidth, cy + halfHeight, halfWidth, halfWidth, grip)
        }

        @Suppress("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val total = innerWidth(this@SplitContainer.width)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> downX = event.rawX
                MotionEvent.ACTION_MOVE -> {
                    val min = total * SplitState.MIN_FRACTION - width / 2f
                    val max = total * (1 - SplitState.MIN_FRACTION) - width / 2f
                    val start = (left - this@SplitContainer.paddingLeft).toFloat()
                    translationX = (start + event.rawX - downX).coerceIn(min, max) - start
                }
                MotionEvent.ACTION_UP -> {
                    val center = left - this@SplitContainer.paddingLeft + translationX + width / 2f
                    val moved = translationX != 0f
                    translationX = 0f
                    if (moved) onDividerMoved(state.withDividerAt(center.roundToInt(), total))
                }
                MotionEvent.ACTION_CANCEL -> translationX = 0f
            }
            return true
        }
    }
}
