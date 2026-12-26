package com.boxdesk.app

import android.content.Context
import androidx.core.content.edit
import com.boxdesk.app.layout.ScreenMode
import com.boxdesk.app.layout.SplitState

/** Small choices remembered between launches. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var lastUrl: String?
        get() = prefs.getString("lastUrl", null)
        set(value) = prefs.edit { putString("lastUrl", value) }

    var split: SplitState
        get() = SplitState(
            mode = ScreenMode.entries.find { it.name == prefs.getString("mode", null) } ?: ScreenMode.WEB,
            webFraction = SplitState.clampFraction(prefs.getFloat("webFraction", 0.5f)),
            webOnLeft = prefs.getBoolean("webOnLeft", true),
        )
        set(value) = prefs.edit {
            putString("mode", value.mode.name)
            putFloat("webFraction", value.webFraction)
            putBoolean("webOnLeft", value.webOnLeft)
        }
}
