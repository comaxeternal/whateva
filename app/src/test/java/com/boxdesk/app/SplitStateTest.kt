package com.boxdesk.app

import com.boxdesk.app.layout.ScreenMode
import com.boxdesk.app.layout.SplitState
import com.boxdesk.app.layout.panes
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitStateTest {
    private val split = SplitState(ScreenMode.SPLIT)

    @Test fun `website starts full width`() {
        val p = SplitState().panes(3504, 48)
        assertEquals(0, p.webX)
        assertEquals(3504, p.webWidth)
        assertEquals(0, p.canvasWidth)
    }

    @Test fun `split is even and fills the screen`() {
        val p = split.panes(3504, 48)
        assertEquals(p.webWidth, p.canvasWidth)
        assertEquals(3504, p.webWidth + p.canvasWidth + 48)
        assertEquals(p.webWidth, p.dividerX)
    }

    @Test fun `swapping sides keeps both widths`() {
        val left = split.copy(webFraction = 0.3f).panes(2000, 40)
        val right = split.copy(webFraction = 0.3f, webOnLeft = false).panes(2000, 40)
        assertEquals(left.webWidth, right.webWidth)
        assertEquals(left.canvasWidth, right.canvasWidth)
        assertEquals(0, right.canvasX)
        assertEquals(right.canvasWidth + 40, right.webX)
    }

    @Test fun `full screen canvas leaves the website its size`() {
        val before = split.panes(3504, 48)
        val after = split.copy(mode = ScreenMode.CANVAS).panes(3504, 48)
        assertEquals(before.webWidth, after.webWidth)
        assertEquals(3504, after.canvasWidth)
        assertEquals(0, after.canvasX)
    }

    @Test fun `dragging the divider works on either side`() {
        assertEquals(0.3f, split.withDividerAt(300, 1000).webFraction, 0.001f)
        assertEquals(0.7f, split.copy(webOnLeft = false).withDividerAt(300, 1000).webFraction, 0.001f)
    }

    @Test fun `neither pane can be squeezed away`() {
        assertEquals(0.2f, split.withDividerAt(0, 1000).webFraction, 0.001f)
        assertEquals(0.8f, split.withDividerAt(1000, 1000).webFraction, 0.001f)
        assertEquals(0.5f, SplitState.clampFraction(Float.NaN), 0f)
    }
}
