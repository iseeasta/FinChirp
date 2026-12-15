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

// Palette of the night theme.
val NightBg = Color(0xFF090910)
val NightSurface = Color(0xFF12121D)
val NightSecondary = Color(0xFF191827)
val NightElevated = Color(0xFF211E32)
val NightAccent2 = Color(0xFFC4A7FF)
val NightText = Color(0xFFF5F1FC)
val NightTextDim = Color(0xFFA49CAF)
val NightBorder = Color(0xFF302B3B)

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
    val accent = Accents[s.accent.coerceIn(0, Accents.lastIndex)].color
    val scheme = if (dark) {
        val black = s.theme == ThemeMode.Black
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF14101F),
            primaryContainer = accent.copy(alpha = 0.20f),
            onPrimaryContainer = NightText,
            secondary = NightAccent2,
            background = if (black) Color.Black else NightBg,
            onBackground = NightText,
            surface = if (black) Color.Black else NightSurface,
            onSurface = NightText,
            surfaceVariant = if (black) Color(0xFF111018) else NightSecondary,
            onSurfaceVariant = NightTextDim,
            surfaceContainerHigh = NightElevated,
            outline = NightBorder,
            outlineVariant = NightBorder,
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
    ) {
        MaterialTheme(colorScheme = scheme, shapes = Shape, content = content)
    }
}
