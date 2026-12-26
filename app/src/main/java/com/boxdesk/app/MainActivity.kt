package com.boxdesk.app

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.ComposeView
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.ink.strokes.Stroke
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import com.boxdesk.app.canvas.PenCanvasView
import com.boxdesk.app.layout.ScreenMode
import com.boxdesk.app.layout.SplitContainer
import com.boxdesk.app.layout.SplitState
import com.boxdesk.app.ui.BoxDeskTheme
import com.boxdesk.app.ui.CanvasBar
import com.boxdesk.app.ui.WebBar
import com.boxdesk.app.web.UrlPolicy
import com.boxdesk.app.web.WebPane
import kotlinx.coroutines.launch

/** Stage 1: one page, kept only while the app is running. Stage 2 replaces this with saved pages. */
class DrawingModel : ViewModel() {
    val strokes = mutableListOf<Stroke>()
}

class MainActivity : ComponentActivity() {
    private val drawing: DrawingModel by viewModels()
    private lateinit var settings: Settings
    private lateinit var web: WebPane
    private lateinit var canvas: PenCanvasView
    private lateinit var container: SplitContainer
    private lateinit var fullscreen: FrameLayout

    private var split by mutableStateOf(SplitState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        settings = Settings(this)

        fullscreen = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
        }
        web = WebPane(
            activity = this,
            startUrl = UrlPolicy.startPage(settings.lastUrl),
            onPageChanged = { settings.lastUrl = it },
            onShowFullscreen = ::showFullscreen,
            onHideFullscreen = ::hideFullscreen,
        )
        canvas = PenCanvasView(this, drawing.strokes)
        container = SplitContainer(
            context = this,
            webBar = composeView {
                WebBar(
                    canGoBack = web.canGoBack,
                    canGoForward = web.canGoForward,
                    canvasOpen = split.mode != ScreenMode.WEB,
                    onBack = web::goBack,
                    onForward = web::goForward,
                    onRefresh = web::refresh,
                    onHome = web::goHome,
                    onOpenCanvas = { changeSplit(split.copy(mode = ScreenMode.SPLIT)) },
                )
            },
            webHost = web.host,
            canvasBar = composeView {
                CanvasBar(
                    mode = split.mode,
                    onSwap = { changeSplit(split.copy(webOnLeft = !split.webOnLeft)) },
                    onToggleFullscreen = {
                        val next = if (split.mode == ScreenMode.CANVAS) ScreenMode.SPLIT else ScreenMode.CANVAS
                        changeSplit(split.copy(mode = next))
                    },
                    onClose = { changeSplit(split.copy(mode = ScreenMode.WEB)) },
                )
            },
            canvas = canvas,
            onDividerMoved = ::changeSplit,
        )

        val root = FrameLayout(this)
        root.addView(container, MATCH_PARENT, MATCH_PARENT)
        root.addView(fullscreen, MATCH_PARENT, MATCH_PARENT)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            // Ignoring visibility: hiding the bars for a fullscreen video must not resize the page.
            val bars: Insets = insets.getInsetsIgnoringVisibility(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            container.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            container.keyboardHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            WindowInsetsCompat.CONSUMED
        }
        setContentView(root)
        applyColors()
        changeSplit(settings.split)
        handleBack()
    }

    private fun composeView(content: @Composable () -> Unit) = ComposeView(this).apply {
        setContent { BoxDeskTheme(content) }
    }

    private fun changeSplit(next: SplitState) {
        canvas.flush()
        split = next
        container.state = next
        settings.split = next
    }

    /** Back leaves fullscreen video, then the full-screen canvas, then steps back through the site. */
    private fun handleBack() {
        val callback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                when {
                    web.exitFullscreen() -> Unit
                    split.mode == ScreenMode.CANVAS -> changeSplit(split.copy(mode = ScreenMode.SPLIT))
                    else -> web.goBack()
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, callback)
        lifecycleScope.launch {
            snapshotFlow { videoFullscreen || split.mode == ScreenMode.CANVAS || web.canGoBack }
                .collect { callback.isEnabled = it }
        }
    }

    private var videoFullscreen by mutableStateOf(false)

    private fun showFullscreen(video: View) {
        fullscreen.addView(video, MATCH_PARENT, MATCH_PARENT)
        fullscreen.visibility = View.VISIBLE
        videoFullscreen = true
        systemBars().apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun hideFullscreen() {
        fullscreen.removeAllViews()
        fullscreen.visibility = View.GONE
        videoFullscreen = false
        systemBars().show(WindowInsetsCompat.Type.systemBars())
    }

    private fun systemBars() = WindowCompat.getInsetsController(window, window.decorView)

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge() // Refreshes status bar icon colours after a light/dark change.
        applyColors()
    }

    private fun applyColors() {
        val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val bar = if (dark) 0xFF211F26.toInt() else 0xFFF3EDF7.toInt()
        container.setBackgroundColor(bar)
        container.setDividerColors(bar, if (dark) 0xFF938F99.toInt() else 0xFF79747E.toInt())
        canvas.deskColor = if (dark) 0xFF36343B.toInt() else 0xFFDED8E1.toInt()
    }

    override fun onStart() {
        super.onStart()
        web.onStart()
    }

    override fun onStop() {
        canvas.flush()
        web.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}
