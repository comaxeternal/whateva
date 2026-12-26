package com.boxdesk.app

import com.boxdesk.app.canvas.Page
import com.boxdesk.app.canvas.PageFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageFitTest {
    private val sizes = listOf(1728 to 2000, 3504 to 2000, 2190 to 3300, 700 to 2000, 1500 to 400)

    @Test fun `page is always fully visible and centred`() = sizes.forEach { (w, h) ->
        val fit = PageFit.inside(w, h, margin = 24f)
        val right = fit.offsetX + Page.WIDTH * fit.scale
        val bottom = fit.offsetY + Page.HEIGHT * fit.scale
        assertTrue(fit.offsetX >= 23.9f && fit.offsetY >= 23.9f)
        assertTrue(right <= w - 23.9f && bottom <= h - 23.9f)
        assertEquals(fit.offsetX, w - right, 0.01f)
        assertEquals(fit.offsetY, h - bottom, 0.01f)
    }

    @Test fun `page is letter size`() = assertEquals(8.5f / 11f, Page.WIDTH / Page.HEIGHT, 0.0001f)

    @Test fun `tiny view does not break`() = assertTrue(PageFit.inside(1, 1, 24f).scale > 0)
}
