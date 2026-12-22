package com.maditrade.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalMadiColors = staticCompositionLocalOf { MadiSemanticColors() }

private val MadiDarkScheme = darkColorScheme(
    primary = Amber,
    onPrimary = Bg0,
    primaryContainer = Bg3,
    onPrimaryContainer = AmberHi,
    secondary = Blue,
    onSecondary = Bg0,
    tertiary = Cyan,
    background = Bg0,
    onBackground = TextPrimary,
    surface = Bg1,
    onSurface = TextPrimary,
    surfaceVariant = Bg2,
    onSurfaceVariant = TextSecondary,
    outline = Line0,
    outlineVariant = Line1,
    error = DownStandard,
    onError = TextPrimary
)

private val MadiShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun MadiTradeTheme(
    colorblindPalette: Boolean = false,
    content: @Composable () -> Unit
) {
    val semantic = if (colorblindPalette) {
        MadiSemanticColors(
            up = UpColorblind,
            down = DownColorblind,
            upBg = UpColorblind.copy(alpha = 0.16f),
            downBg = DownColorblind.copy(alpha = 0.16f)
        )
    } else {
        MadiSemanticColors()
    }
    CompositionLocalProvider(LocalMadiColors provides semantic) {
        MaterialTheme(
            colorScheme = MadiDarkScheme,
            typography = MadiTypography,
            shapes = MadiShapes,
            content = content
        )
    }
}

object MadiTheme {
    val colors: MadiSemanticColors
        @Composable get() = LocalMadiColors.current
}
