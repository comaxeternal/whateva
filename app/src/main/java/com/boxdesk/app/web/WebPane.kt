package com.boxdesk.app.web

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/** The live Drawabox site. */
class WebPane(
    private val activity: ComponentActivity,
    startUrl: String,
    private val onPageChanged: (String) -> Unit,
    private val onShowFullscreen: (View) -> Unit,
    private val onHideFullscreen: () -> Unit,
) {
    /** Add this to the screen once and leave it there. */
    val host = FrameLayout(activity)

    var canGoBack by mutableStateOf(false)
        private set
    var canGoForward by mutableStateOf(false)
        private set

    private var lastUrl = startUrl
    private var webView = createWebView()
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var pendingUpload: ValueCallback<Array<Uri>>? = null

    private val pickOne = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) {
        finishUpload(listOfNotNull(it))
    }
    private val pickMany = activity.registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        finishUpload(it)
    }

    init {
        webView.loadUrl(startUrl)
    }

    fun goBack() = webView.goBack()
    fun goForward() = webView.goForward()
    fun refresh() = webView.reload()
    fun goHome() = webView.loadUrl(UrlPolicy.HOME)

    fun onStart() = webView.onResume()

    fun onStop() {
        webView.onPause()
        CookieManager.getInstance().flush() // Write the login to storage now, in case the app is killed.
    }

    fun destroy() {
        pendingUpload?.onReceiveValue(null)
        pendingUpload = null
        host.removeAllViews()
        webView.destroy()
    }

    /** Leaves fullscreen video. Returns false if there was none. */
    fun exitFullscreen(): Boolean {
        val callback = fullscreenCallback ?: return false
        fullscreenCallback = null
        onHideFullscreen()
        callback.onCustomViewHidden()
        return true
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView() = WebView(activity).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        webViewClient = Client()
        webChromeClient = Chrome()
        setDownloadListener { url, _, _, _, _ -> openInBrowser(url) }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            val script = activity.assets.open("keep_scroll.js").bufferedReader().use { it.readText() }
            WebViewCompat.addDocumentStartJavaScript(
                this, script, setOf("https://drawabox.com", "https://*.drawabox.com"),
            )
        }
        host.addView(this, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    private fun openInBrowser(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            activity.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, "No app can open this link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun finishUpload(files: List<Uri>) {
        // The page must always get an answer, even "nothing", or its upload button stops working.
        pendingUpload?.onReceiveValue(files.takeIf { it.isNotEmpty() }?.toTypedArray())
        pendingUpload = null
    }

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            // Embedded frames, such as video players, load where they are.
            if (!request.isForMainFrame) return false
            val url = request.url.toString()
            return when (UrlPolicy.targetFor(url)) {
                UrlPolicy.Target.IN_APP -> false
                UrlPolicy.Target.BROWSER -> true.also { openInBrowser(url) }
                UrlPolicy.Target.BLOCK -> true
            }
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            canGoBack = view.canGoBack()
            canGoForward = view.canGoForward()
            if (UrlPolicy.isDrawabox(url)) {
                lastUrl = url
                onPageChanged(url)
            }
        }

        /** The site runs in its own process. If that dies, replace it instead of crashing the drawing. */
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            exitFullscreen()
            finishUpload(emptyList())
            host.removeView(view)
            view.destroy()
            canGoBack = false
            canGoForward = false
            webView = createWebView().also { it.loadUrl(lastUrl) }
            return true
        }
    }

    private inner class Chrome : WebChromeClient() {
        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            if (fullscreenCallback != null) {
                callback.onCustomViewHidden()
                return
            }
            fullscreenCallback = callback
            onShowFullscreen(view)
        }

        override fun onHideCustomView() {
            exitFullscreen()
        }

        override fun onShowFileChooser(
            view: WebView,
            callback: ValueCallback<Array<Uri>>,
            params: FileChooserParams,
        ): Boolean {
            finishUpload(emptyList())
            pendingUpload = callback
            val types = params.acceptTypes
                .flatMap { it.split(',') }
                .map { it.trim() }
                .mapNotNull {
                    if (it.startsWith(".")) MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.drop(1).lowercase())
                    else it.ifEmpty { null }
                }
                .ifEmpty { listOf("*/*") }
                .toTypedArray()
            try {
                if (params.mode == FileChooserParams.MODE_OPEN_MULTIPLE) pickMany.launch(types) else pickOne.launch(types)
            } catch (_: ActivityNotFoundException) {
                finishUpload(emptyList())
            }
            return true
        }
    }
}
