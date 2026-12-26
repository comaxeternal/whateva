package com.boxdesk.app.layout

import kotlin.math.roundToInt

enum class ScreenMode { WEB, SPLIT, CANVAS }

/** What the user has chosen: which panes are open, where the divider is, and which side is which. */
data class SplitState(
    val mode: ScreenMode = ScreenMode.WEB,
    /** Share of the width the website gets while split. */
    val webFraction: Float = 0.5f,
    val webOnLeft: Boolean = true,
) {
    fun withDividerAt(dividerCenter: Int, totalWidth: Int): SplitState {
        if (totalWidth <= 0) return this
        val left = dividerCenter.toFloat() / totalWidth
        return copy(webFraction = clampFraction(if (webOnLeft) left else 1f - left))
    }

    companion object {
        const val MIN_FRACTION = 0.2f

        fun clampFraction(value: Float): Float =
            if (value.isNaN()) 0.5f else value.coerceIn(MIN_FRACTION, 1f - MIN_FRACTION)
    }
}

/** Horizontal position of each pane, in pixels. */
data class Panes(
    val webX: Int,
    val webWidth: Int,
    val canvasX: Int,
    val canvasWidth: Int,
    val dividerX: Int,
)

/**
 * With the canvas full screen, the website keeps its split-screen width underneath. That way going
 * full screen and back never re-flows the page.
 */
fun SplitState.panes(totalWidth: Int, dividerWidth: Int): Panes {
    if (mode == ScreenMode.WEB) return Panes(0, totalWidth, totalWidth, 0, totalWidth)

    val usable = (totalWidth - dividerWidth).coerceAtLeast(0)
    val web = (usable * SplitState.clampFraction(webFraction)).roundToInt()
    val canvas = usable - web
    val split = if (webOnLeft) {
        Panes(webX = 0, webWidth = web, canvasX = web + dividerWidth, canvasWidth = canvas, dividerX = web)
    } else {
        Panes(webX = canvas + dividerWidth, webWidth = web, canvasX = 0, canvasWidth = canvas, dividerX = canvas)
    }
    return if (mode == ScreenMode.CANVAS) split.copy(canvasX = 0, canvasWidth = totalWidth) else split
}
