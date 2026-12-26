package com.boxdesk.app

import com.boxdesk.app.web.UrlPolicy
import com.boxdesk.app.web.UrlPolicy.Target
import org.junit.Assert.assertEquals
import org.junit.Test

class UrlPolicyTest {
    private fun check(expected: Target, vararg urls: String) =
        urls.forEach { assertEquals(it, expected, UrlPolicy.targetFor(it)) }

    @Test fun `drawabox stays in the app`() = check(
        Target.IN_APP,
        "https://drawabox.com", "https://drawabox.com/lesson/1", "https://www.drawabox.com/a?b=c d|e",
        "HTTPS://DrawABox.com/", "http://drawabox.com:80/x", "https://drawabox.com./",
    )

    @Test fun `other sites go to the browser`() = check(
        Target.BROWSER,
        "https://www.youtube.com/watch?v=1", "https://accounts.google.com/x", "mailto:a@example.com",
        "https://notdrawabox.com", "https://drawabox.com.example.org", "https://drawabox.com@example.org/",
        "https://example.org/?u=https://drawabox.com", "https://example.org\\.drawabox.com/",
    )

    @Test fun `unsafe schemes are blocked`() =
        check(Target.BLOCK, "intent://x#Intent;end", "file:///sdcard/a", "javascript:alert(1)", "about:blank", "")

    @Test fun `reopens on the last drawabox page only`() {
        assertEquals("https://drawabox.com/lesson/2", UrlPolicy.startPage("https://drawabox.com/lesson/2"))
        assertEquals(UrlPolicy.HOME, UrlPolicy.startPage(null))
        assertEquals(UrlPolicy.HOME, UrlPolicy.startPage("https://example.org"))
    }
}
