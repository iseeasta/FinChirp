package com.finchirp.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Scheme = darkColorScheme(
    primary = Color(0xFFB9A2F5),
    onPrimary = Color(0xFF1B1530),
    secondary = Color(0xFF8F7CCB),
    background = Color(0xFF0D0D12),
    onBackground = Color(0xFFF1EFF7),
    surface = Color(0xFF15151D),
    onSurface = Color(0xFFF1EFF7),
    surfaceVariant = Color(0xFF1C1C27),
    onSurfaceVariant = Color(0xFF9894A5),
    outline = Color(0xFF292735),
    error = Color(0xFFE58C96),
)

val Success = Color(0xFF8BC6A3)

/** Dark only, no custom fonts, no animations beyond Material defaults: keeps the APK small and calm. */
@Composable
fun FinChirpTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
