package com.sbmedia.museholder.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Warna brand (dari screenshot 1.1.18 + logo Forgebase):
// ungu #863BFF, aksen biru #47BFFF, di atas dark theme.
val BrandPurple = Color(0xFF863BFF)
val BrandBlue = Color(0xFF47BFFF)
val BrandGreen = Color(0xFF4CAF50)
val BrandRed = Color(0xFFFF5252)
val DarkBackground = Color(0xFF121212)
val DarkSurface = Color(0xFF1E1E1E)
val DarkSurface2 = Color(0xFF2A2A2A)
val GreyText = Color(0xFFB0B0B0)

/** Gradient horizontal ungu → biru untuk tombol utama & header. */
fun brandGradient(): Brush =
    Brush.horizontalGradient(listOf(BrandPurple, BrandBlue))

private val DarkScheme = darkColorScheme(
    primary = BrandPurple,
    secondary = BrandBlue,
    tertiary = BrandBlue,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkSurface2,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = GreyText,
    error = BrandRed,
    primaryContainer = Color(0xFF3D2A63),
    onPrimaryContainer = Color.White
)

@Composable
fun MuseHolderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
