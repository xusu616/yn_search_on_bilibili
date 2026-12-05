package com.yn.bilisearchunlock

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF904461),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E4),
    onPrimaryContainer = Color(0xFF42152A),
    surface = Color(0xFFFFF8F9),
    onSurface = Color(0xFF211A1C),
    surfaceVariant = Color(0xFFF0E0E4),
    onSurfaceVariant = Color(0xFF534349),
    outline = Color(0xFF857379),
    outlineVariant = Color(0xFFD7C2C9),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB0CB),
    onPrimary = Color(0xFF561D36),
    primaryContainer = Color(0xFF5D2E41),
    onPrimaryContainer = Color(0xFFFFD9E4),
    surface = Color(0xFF191316),
    onSurface = Color(0xFFEFE0E4),
    surfaceVariant = Color(0xFF504349),
    onSurfaceVariant = Color(0xFFD7C2C9),
    outline = Color(0xFFA18D95),
    outlineVariant = Color(0xFF534349),
)

@Composable
internal fun SearchTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, content = content)
}
