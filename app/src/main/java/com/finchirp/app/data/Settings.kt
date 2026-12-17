package com.finchirp.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { System, Light, Dark, Black }
enum class HomeLayout { Grid, List }
enum class PreviewLevel { Hidden, Sender, Full }
enum class BubbleShape { Round, Soft, Square }
enum class BubbleColor { Accent, Neutral, Solid }
enum class Density { Comfortable, Compact }
enum class AvatarShape { Circle, Rounded }
enum class Scenery { Off, Subtle, Rich }

/**
 * Everything the user can customise. Stored ONLY on this phone: the server never sees any of it.
 */
data class AppSettings(
    // appearance
    val theme: ThemeMode = ThemeMode.Dark,
    val palette: Int = 0,                // colour theme (matches the app icon colourways), index into Palettes
    val accent: Int = -1,                // -1 = use the colour theme's accent, otherwise index into Accents
    val layout: HomeLayout = HomeLayout.List,
    val textSize: Int = 1,               // 0 small, 1 normal, 2 large, 3 extra large
    val scenery: Scenery = Scenery.Subtle,
    val density: Density = Density.Comfortable,
    val avatarShape: AvatarShape = AvatarShape.Circle,
    val navLabels: Boolean = true,
    val uiStyle: Int = 0,                // interface: 0 Expressive, 1 Professional, 2 Minimal
    val navStyle: Int = 0,               // bottom bar look, 0..7
    val showStories: Boolean = true,     // stories strip above the chat list
    // chat
    val bubbleShape: BubbleShape = BubbleShape.Round,
    val bubbleColor: BubbleColor = BubbleColor.Accent,
    val showTimestamps: Boolean = true,
    val showTicks: Boolean = true,
    val enterSends: Boolean = false,
    val showPreviews: Boolean = true,    // last-message text in the chat list
    val showUnreadBadges: Boolean = true,
    // notifications
    val notifyMessages: Boolean = true,
    val notifyGroups: Boolean = true,
    val notifyRequests: Boolean = true,
    val preview: PreviewLevel = PreviewLevel.Hidden,
    val quietEnabled: Boolean = false,
    val quietStart: Int = 22,            // hour of day, 0..23
    val quietEnd: Int = 7,
    // privacy
    val secureScreen: Boolean = false,   // blocks screenshots and hides the app in the recents list
    val appLock: Boolean = false,        // fingerprint / device credential on open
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
            palette = sp.getInt("palette", d.palette),
            accent = sp.getInt("accent", d.accent),
            layout = enumOf("layout", d.layout),
            textSize = sp.getInt("textSize", d.textSize),
            scenery = enumOf("scenery", d.scenery),
            density = enumOf("density", d.density),
            avatarShape = enumOf("avatarShape", d.avatarShape),
            navLabels = sp.getBoolean("navLabels", d.navLabels),
            uiStyle = sp.getInt("uiStyle", d.uiStyle),
            navStyle = sp.getInt("navStyle", d.navStyle),
            showStories = sp.getBoolean("showStories", d.showStories),
            bubbleShape = enumOf("bubbleShape", d.bubbleShape),
            bubbleColor = enumOf("bubbleColor", d.bubbleColor),
            showTimestamps = sp.getBoolean("showTimestamps", d.showTimestamps),
            showTicks = sp.getBoolean("showTicks", d.showTicks),
            enterSends = sp.getBoolean("enterSends", d.enterSends),
            showPreviews = sp.getBoolean("showPreviews", d.showPreviews),
            showUnreadBadges = sp.getBoolean("showUnreadBadges", d.showUnreadBadges),
            notifyMessages = sp.getBoolean("notifyMessages", d.notifyMessages),
            notifyGroups = sp.getBoolean("notifyGroups", d.notifyGroups),
            notifyRequests = sp.getBoolean("notifyRequests", d.notifyRequests),
            preview = enumOf("preview", d.preview),
            quietEnabled = sp.getBoolean("quietEnabled", d.quietEnabled),
            quietStart = sp.getInt("quietStart", d.quietStart),
            quietEnd = sp.getInt("quietEnd", d.quietEnd),
            secureScreen = sp.getBoolean("secureScreen", d.secureScreen),
            appLock = sp.getBoolean("appLock", d.appLock),
        )
    }

    private fun write(s: AppSettings) {
        sp.edit()
            .putString("theme", s.theme.name).putInt("palette", s.palette).putInt("accent", s.accent).putString("layout", s.layout.name)
            .putInt("textSize", s.textSize).putString("scenery", s.scenery.name).putString("density", s.density.name)
            .putString("avatarShape", s.avatarShape.name).putBoolean("navLabels", s.navLabels).putInt("navStyle", s.navStyle).putInt("uiStyle", s.uiStyle).putBoolean("showStories", s.showStories)
            .putString("bubbleShape", s.bubbleShape.name).putString("bubbleColor", s.bubbleColor.name)
            .putBoolean("showTimestamps", s.showTimestamps).putBoolean("showTicks", s.showTicks)
            .putBoolean("enterSends", s.enterSends).putBoolean("showPreviews", s.showPreviews)
            .putBoolean("showUnreadBadges", s.showUnreadBadges)
            .putBoolean("notifyMessages", s.notifyMessages).putBoolean("notifyGroups", s.notifyGroups)
            .putBoolean("notifyRequests", s.notifyRequests).putString("preview", s.preview.name)
            .putBoolean("quietEnabled", s.quietEnabled).putInt("quietStart", s.quietStart).putInt("quietEnd", s.quietEnd)
            .putBoolean("secureScreen", s.secureScreen).putBoolean("appLock", s.appLock)
            .apply()
    }

    // Per-chat wallpaper index (0 = none). Phone-only, so it lives outside AppSettings.
    private val wp = ctx.getSharedPreferences("finchirp_wallpapers", Context.MODE_PRIVATE)
    private val _wallpapers = MutableStateFlow(wp.all.mapNotNull { (k, v) -> (v as? Int)?.let { k to it } }.toMap())
    val wallpapers: StateFlow<Map<String, Int>> = _wallpapers.asStateFlow()

    fun setWallpaper(roomId: String, index: Int) {
        wp.edit().putInt(roomId, index).apply()
        _wallpapers.value = _wallpapers.value + (roomId to index)
    }
}
