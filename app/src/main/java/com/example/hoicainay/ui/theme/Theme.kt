package com.example.hoicainay.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = WarmRed,
    onPrimary = Color.White,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceContainer = PaperGray,
    surfaceContainerHigh = TileGray,
    onSurfaceVariant = MutedInk
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = OnDarkAccent,
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkBackground,
    onSurface = DarkInk,
    surfaceContainer = DarkPanel,
    surfaceContainerHigh = DarkTileGray,
    onSurfaceVariant = DarkMutedInk
)

@Composable
fun HoiCaiNayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
