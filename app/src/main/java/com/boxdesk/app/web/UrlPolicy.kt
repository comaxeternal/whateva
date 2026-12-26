package com.boxdesk.app.web

import java.net.URI

/** Decides where a link opens. Only Drawabox stays in the app. */
object UrlPolicy {
    const val HOME = "https://drawabox.com/"

    enum class Target { IN_APP, BROWSER, BLOCK }

    fun targetFor(url: String): Target {
        val scheme = url.substringBefore(':', "").lowercase()
        return when (scheme) {
            "https", "http" -> if (isDrawabox(url)) Target.IN_APP else Target.BROWSER
            "mailto" -> Target.BROWSER
            else -> Target.BLOCK
        }
    }

    /** The page to open at launch. */
    fun startPage(saved: String?): String = saved?.takeIf(::isDrawabox) ?: HOME

    fun isDrawabox(url: String): Boolean {
        val host = hostOf(url) ?: return false
        return host == "drawabox.com" || host.endsWith(".drawabox.com")
    }

    private fun hostOf(url: String): String? {
        // Only the part before the path, since real links often have characters URI rejects.
        val scheme = url.substringBefore("://", "").lowercase()
        if (scheme != "https" && scheme != "http") return null
        val authority = url.substringAfter("://").takeWhile { it !in "/?#\\" }
        return runCatching { URI("$scheme://$authority").host?.lowercase()?.trimEnd('.') }.getOrNull()
    }
}
