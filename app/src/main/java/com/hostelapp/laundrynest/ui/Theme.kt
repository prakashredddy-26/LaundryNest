package com.hostelapp.laundrynest.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E5A6B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2ECF1),
    onPrimaryContainer = Color(0xFF00303A),
    secondary = Color(0xFF8A5A00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE3A8),
    onSecondaryContainer = Color(0xFF2B1B00),
    background = Color(0xFFF1F6F7),
    onBackground = Color(0xFF111D20),
    surface = Color.White,
    onSurface = Color(0xFF111D20),
    surfaceVariant = Color(0xFFDDE9EC),
    onSurfaceVariant = Color(0xFF3E5157),
    error = Color(0xFFB3261E)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7CD3E3),
    onPrimary = Color(0xFF00363F),
    primaryContainer = Color(0xFF0C4652),
    onPrimaryContainer = Color(0xFFD2ECF1),
    secondary = Color(0xFFF2C14E),
    onSecondary = Color(0xFF3F2900),
    secondaryContainer = Color(0xFF5A3F00),
    onSecondaryContainer = Color(0xFFFFE3A8),
    background = Color(0xFF0E1517),
    onBackground = Color(0xFFE1ECEE),
    surface = Color(0xFF162124),
    onSurface = Color(0xFFE1ECEE),
    surfaceVariant = Color(0xFF223238),
    onSurfaceVariant = Color(0xFFB4C8CD),
    error = Color(0xFFFFB4AB)
)

@Composable
fun LaundryNestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
