package com.boxdesk.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.boxdesk.app.R
import com.boxdesk.app.layout.ScreenMode

@Composable
fun BoxDeskTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
    content = content,
)

@Composable
fun WebBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    canvasOpen: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onRefresh: () -> Unit,
    onHome: () -> Unit,
    onOpenCanvas: () -> Unit,
) = Bar {
    BarButton(R.drawable.ic_back, "Back", onBack, enabled = canGoBack)
    BarButton(R.drawable.ic_forward, "Forward", onForward, enabled = canGoForward)
    BarButton(R.drawable.ic_refresh, "Refresh", onRefresh)
    BarButton(R.drawable.ic_home, "Drawabox home", onHome)
    Spacer(Modifier.weight(1f))
    if (!canvasOpen) {
        FilledTonalIconButton(onClick = onOpenCanvas, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_pen), "Open canvas")
        }
    }
}

@Composable
fun CanvasBar(
    mode: ScreenMode,
    onSwap: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onClose: () -> Unit,
) = Bar {
    Spacer(Modifier.weight(1f))
    if (mode == ScreenMode.CANVAS) {
        BarButton(R.drawable.ic_split, "Back to split screen", onToggleFullscreen)
    } else {
        BarButton(R.drawable.ic_swap, "Swap sides", onSwap)
        BarButton(R.drawable.ic_fullscreen, "Canvas full screen", onToggleFullscreen)
    }
    BarButton(R.drawable.ic_close, "Close canvas", onClose)
}

@Composable
private fun Bar(content: @Composable RowScope.() -> Unit) = Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = Modifier.fillMaxSize(),
) {
    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
private fun BarButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit, enabled: Boolean = true) =
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(52.dp)) {
        Icon(painterResource(icon), label)
    }
