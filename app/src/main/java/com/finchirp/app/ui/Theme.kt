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

class Accent(val name: String, val color: Color)

val Accents = listOf(
    Accent("Violet", Color(0xFF9B7BF0)),
    Accent("Ocean", Color(0xFF3F8CF0)),
    Accent("Rose", Color(0xFFE0559C)),
    Accent("Forest", Color(0xFF2E9E6B)),
    Accent("Amber", Color(0xFFE59A12)),
    Accent("Ember", Color(0xFFE0453A)),
)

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
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = Color(0xFFF2F2F2),
            background = if (black) Color.Black else Color(0xFF0E0D15),
            onBackground = Color(0xFFF2F2F2),
            surface = if (black) Color.Black else Color(0xFF0E0D15),
            onSurface = Color(0xFFF2F2F2),
            surfaceVariant = if (black) Color(0xFF15131C) else Color(0xFF1A1925),
            onSurfaceVariant = Color(0xFF9A97A8),
            outline = Color(0xFF2A2838),
            error = Color(0xFFFF8A80),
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
    val scale = when (s.textSize) { 0 -> 0.9f; 2 -> 1.15f; else -> 1f }
    CompositionLocalProvider(LocalDensity provides Density(base.density, base.fontScale * scale)) {
        MaterialTheme(colorScheme = scheme, shapes = Shape, content = content)
    }
}
