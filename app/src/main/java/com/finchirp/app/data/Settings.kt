package com.finchirp.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { System, Light, Dark, Black }
enum class HomeLayout { Grid, List }
enum class PreviewLevel { Hidden, Sender, Full }

/**
 * Everything the user can customise. Stored ONLY on this phone: the server never sees any of it.
 */
data class AppSettings(
    val theme: ThemeMode = ThemeMode.Dark,
    val accent: Int = 0,                 // index into the accent palette
    val layout: HomeLayout = HomeLayout.List,
    val textSize: Int = 1,               // 0 small, 1 normal, 2 large
    val notifyMessages: Boolean = true,
    val notifyRequests: Boolean = true,
    val preview: PreviewLevel = PreviewLevel.Hidden,
    val quietEnabled: Boolean = false,
    val quietStart: Int = 22,            // hour of day, 0..23
    val quietEnd: Int = 7,
    val enterSends: Boolean = false,
) {
    fun isQuietAt(hour: Int): Boolean {
        if (!quietEnabled || quietStart == quietEnd) return false
        return if (quietStart < quietEnd) hour in quietStart until quietEnd
        else hour >= quietStart || hour < quietEnd
    }
}

class SettingsStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("finchirp_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    fun update(change: (AppSettings) -> AppSettings) {
        val next = change(_state.value)
        write(next)
        _state.value = next
    }

    private inline fun <reified E : Enum<E>> enumOf(key: String, default: E): E =
        sp.getString(key, null)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    private fun read(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            theme = enumOf("theme", d.theme),
            accent = sp.getInt("accent", d.accent),
            layout = enumOf("layout", d.layout),
            textSize = sp.getInt("textSize", d.textSize),
            notifyMessages = sp.getBoolean("notifyMessages", d.notifyMessages),
            notifyRequests = sp.getBoolean("notifyRequests", d.notifyRequests),
            preview = enumOf("preview", d.preview),
            quietEnabled = sp.getBoolean("quietEnabled", d.quietEnabled),
            quietStart = sp.getInt("quietStart", d.quietStart),
            quietEnd = sp.getInt("quietEnd", d.quietEnd),
            enterSends = sp.getBoolean("enterSends", d.enterSends),
        )
    }

    private fun write(s: AppSettings) {
        sp.edit()
            .putString("theme", s.theme.name)
            .putInt("accent", s.accent)
            .putString("layout", s.layout.name)
            .putInt("textSize", s.textSize)
            .putBoolean("notifyMessages", s.notifyMessages)
            .putBoolean("notifyRequests", s.notifyRequests)
            .putString("preview", s.preview.name)
            .putBoolean("quietEnabled", s.quietEnabled)
            .putInt("quietStart", s.quietStart)
            .putInt("quietEnd", s.quietEnd)
            .putBoolean("enterSends", s.enterSends)
            .apply()
    }
}
