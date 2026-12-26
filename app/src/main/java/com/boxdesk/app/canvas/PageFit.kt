package com.boxdesk.app.canvas

import kotlin.math.min

/**
 * US Letter paper. One page unit is 1/96 inch, whatever the screen size, so strokes are stored
 * relative to the paper and never change when the view does.
 */
object Page {
    const val UNITS_PER_INCH = 96f
    const val WIDTH = 8.5f * UNITS_PER_INCH
    const val HEIGHT = 11f * UNITS_PER_INCH
}

/** Places the whole page, centred and undistorted, in a view. Scale is the same in both directions. */
data class PageFit(val scale: Float, val offsetX: Float, val offsetY: Float) {
    companion object {
        fun inside(viewWidth: Int, viewHeight: Int, margin: Float): PageFit {
            val scale = min(
                (viewWidth - 2 * margin) / Page.WIDTH,
                (viewHeight - 2 * margin) / Page.HEIGHT,
            ).coerceAtLeast(0.01f)
            return PageFit(
                scale,
                (viewWidth - Page.WIDTH * scale) / 2,
                (viewHeight - Page.HEIGHT * scale) / 2,
            )
        }
    }
}
