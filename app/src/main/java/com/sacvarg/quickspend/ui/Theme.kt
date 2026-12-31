package com.sacvarg.quickspend.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Signature mint accent reused on the hero card and progress bars. */
val Mint = Color(0xFFB9F2D0)

private val LightColors = lightColorScheme(
    primary = Color(0xFF17221F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB9F2D0),
    onPrimaryContainer = Color(0xFF17221F),
    secondary = Color(0xFF34845D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6EEDD),
    onSecondaryContainer = Color(0xFF17221F),
    background = Color(0xFFF5F7F5),
    onBackground = Color(0xFF17221F),
    surface = Color.White,
    onSurface = Color(0xFF17221F),
    surfaceVariant = Color(0xFFE3EAE5),
    onSurfaceVariant = Color(0xFF51605A),
    error = Color(0xFFBA1A1A)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9F2D0),
    onPrimary = Color(0xFF10241B),
    primaryContainer = Color(0xFF275C42),
    onPrimaryContainer = Color(0xFFB9F2D0),
    secondary = Color(0xFF8AD5AC),
    onSecondary = Color(0xFF10241B),
    secondaryContainer = Color(0xFF1E4030),
    onSecondaryContainer = Color(0xFFCFEDDD),
    background = Color(0xFF101513),
    onBackground = Color(0xFFE4ECE6),
    surface = Color(0xFF191F1C),
    onSurface = Color(0xFFE4ECE6),
    surfaceVariant = Color(0xFF24302A),
    onSurfaceVariant = Color(0xFFAEC0B4),
    error = Color(0xFFFFB4AB)
)

@Composable
fun QuickSpendTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
