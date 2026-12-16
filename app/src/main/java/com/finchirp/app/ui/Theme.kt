package com.finchirp.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.finchirp.app.data.AppSettings
import com.finchirp.app.data.ThemeMode

val LocalAppSettings = androidx.compose.runtime.staticCompositionLocalOf { AppSettings() }
val LocalDark = androidx.compose.runtime.staticCompositionLocalOf { true }

class Accent(val name: String, val color: Color)

val Accents = listOf(
    Accent("Lavender", Color(0xFFA78BFA)),
    Accent("Blue", Color(0xFF4C8DF6)),
    Accent("Pink", Color(0xFFE066A6)),
    Accent("Green", Color(0xFF34B27B)),
    Accent("Amber", Color(0xFFF0A030)),
    Accent("Red", Color(0xFFE5484D)),
    Accent("Teal", Color(0xFF2BB5B0)),
    Accent("Orange", Color(0xFFF2703A)),
    Accent("Sky", Color(0xFF55B8F0)),
    Accent("Lime", Color(0xFF9BC53D)),
)

// Text colours shared by every dark palette.
val NightText = Color(0xFFF5F1FC)
val NightTextDim = Color(0xFFA49CAF)

/**
 * A colour theme. They follow the colourways of the app icons, so an icon and the app can match.
 * Only the dark surfaces are tinted; light mode stays white with the theme's accent.
 */
class Palette(
    val name: String,
    val accent: Color, val accent2: Color,
    val bg: Color, val surface: Color, val secondary: Color, val elevated: Color, val border: Color,
    val sky: Color, val onAccent: Color = Color(0xFF14101F),
)

val Palettes = listOf(
    Palette("Lavender", Color(0xFFA78BFA), Color(0xFFC4A7FF), Color(0xFF090910), Color(0xFF12121D), Color(0xFF191827), Color(0xFF211E32), Color(0xFF302B3B), Color(0xFF1A1433)),
    Palette("Forest", Color(0xFF5BD08F), Color(0xFFA6F0C6), Color(0xFF07100B), Color(0xFF0E1913), Color(0xFF14231B), Color(0xFF1B2E24), Color(0xFF28402F), Color(0xFF0F2A1C)),
    Palette("Rose", Color(0xFFF06FA6), Color(0xFFFFB3D1), Color(0xFF100810), Color(0xFF1B0F19), Color(0xFF251523), Color(0xFF301C2D), Color(0xFF4A2A44), Color(0xFF2E1328)),
    Palette("Ocean", Color(0xFF5B9CFF), Color(0xFFA9C8FF), Color(0xFF070B14), Color(0xFF0E1524), Color(0xFF131D32), Color(0xFF1A2640), Color(0xFF26365A), Color(0xFF0F1E3F)),
    Palette("Amber", Color(0xFFF2A65A), Color(0xFFFFD2A1), Color(0xFF0F0A07), Color(0xFF1A120D), Color(0xFF241912), Color(0xFF2F2118), Color(0xFF4A3626), Color(0xFF2E1C10)),
    Palette("Teal", Color(0xFF2BC4C4), Color(0xFF8FF0F0), Color(0xFF060F11), Color(0xFF0D1A1D), Color(0xFF122529), Color(0xFF183338), Color(0xFF244A50), Color(0xFF0E2E35)),
    Palette("Mono", Color(0xFFEDEDF2), Color(0xFFFFFFFF), Color(0xFF0A0A0C), Color(0xFF141417), Color(0xFF1B1B1F), Color(0xFF25252A), Color(0xFF36363D), Color(0xFF1E1E24)),
)

val LocalPalette = androidx.compose.runtime.staticCompositionLocalOf { Palettes[0] }

/** 12 avatar backgrounds; the index (0..11) is what is stored on the server. */
val AvatarColors = listOf(
    Color(0xFFF28B82), Color(0xFFFBBC04), Color(0xFFFDD663), Color(0xFFA8DAB5),
    Color(0xFF81C995), Color(0xFF78D9EC), Color(0xFF8AB4F8), Color(0xFFAECBFA),
    Color(0xFFC58AF9), Color(0xFFF59BC8), Color(0xFFE6C9A8), Color(0xFFBDC1C6),
)

fun avatarColor(i: Int): Color = AvatarColors[i.coerceIn(0, AvatarColors.lastIndex)]

val Success = Color(0xFF4CAF7A)

val Emojis = listOf(
    "🐦", "🦊", "🐼", "🐯", "🦁", "🐸", "🐙", "🦄", "🐧", "🐨", "🦉", "🐝",
    "🌸", "🌵", "🍀", "🔥", "⚡", "🌙", "☀️", "🌊", "🍕", "🎧", "🎮", "🚀",
)

private val Shape = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun FinChirpTheme(s: AppSettings, content: @Composable () -> Unit) {
    val dark = when (s.theme) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        else -> true
    }
    val pal = Palettes[s.palette.coerceIn(0, Palettes.lastIndex)]
    val accent = if (s.accent in Accents.indices) Accents[s.accent].color else pal.accent
    val onAccent = if (s.accent in Accents.indices) Color(0xFF14101F) else pal.onAccent
    val scheme = if (dark) {
        val black = s.theme == ThemeMode.Black
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent.copy(alpha = 0.20f),
            onPrimaryContainer = NightText,
            secondary = pal.accent2,
            background = if (black) Color.Black else pal.bg,
            onBackground = NightText,
            surface = if (black) Color.Black else pal.surface,
            onSurface = NightText,
            surfaceVariant = if (black) Color(0xFF111018) else pal.secondary,
            onSurfaceVariant = NightTextDim,
            surfaceContainerHigh = pal.elevated,
            outline = pal.border,
            outlineVariant = pal.border,
            error = Color(0xFFFF6B70),
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF111111),
            background = Color.White,
            onBackground = Color(0xFF111111),
            surface = Color.White,
            onSurface = Color(0xFF111111),
            surfaceVariant = Color(0xFFF1F1F1),
            onSurfaceVariant = Color(0xFF6B6B6B),
            outline = Color(0xFFDDDDDD),
            error = Color(0xFFC62828),
        )
    }
    val base = LocalDensity.current
    val scale = when (s.textSize) { 0 -> 0.9f; 2 -> 1.12f; 3 -> 1.25f; else -> 1f }
    CompositionLocalProvider(
        LocalDensity provides Density(base.density, base.fontScale * scale),
        LocalAppSettings provides s,
        LocalDark provides dark,
        LocalPalette provides pal,
    ) {
        MaterialTheme(colorScheme = scheme, shapes = Shape, content = content)
    }
}
