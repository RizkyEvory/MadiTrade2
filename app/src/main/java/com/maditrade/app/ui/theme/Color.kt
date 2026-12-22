package com.maditrade.app.ui.theme

import androidx.compose.ui.graphics.Color

// Terminal Amber Premium Palette (Dark only)
val Bg0 = Color(0xFF06070A)
val Bg1 = Color(0xFF0B0D11)
val Bg2 = Color(0xFF12141A)
val Bg3 = Color(0xFF171A22)

val Line0 = Color(0xFF232733)
val Line1 = Color(0xFF2E3340)

val Amber = Color(0xFFFFB000)
val AmberHi = Color(0xFFFFC93C)
val AmberGlow = Color(0x59FFB000) // rgba(255,176,0,.35)

val UpStandard = Color(0xFF2EBD85)
val DownStandard = Color(0xFFF6465D)
val UpColorblind = Color(0xFF4DA3FF)
val DownColorblind = Color(0xFFFF9500)

val Blue = Color(0xFF4DA3FF)
val Purple = Color(0xFFA78BFA)
val Cyan = Color(0xFF00E5FF)

val TextPrimary = Color(0xFFE8E2D4)
val TextSecondary = Color(0xFF9AA1AE)
val TextTertiary = Color(0xFF5C6472)

data class MadiSemanticColors(
    val up: Color = UpStandard,
    val down: Color = DownStandard,
    val upBg: Color = UpStandard.copy(alpha = 0.14f),
    val downBg: Color = DownStandard.copy(alpha = 0.14f),
    val amber: Color = Amber,
    val amberHi: Color = AmberHi,
    val amberGlow: Color = AmberGlow,
    val bg0: Color = Bg0,
    val bg1: Color = Bg1,
    val bg2: Color = Bg2,
    val bg3: Color = Bg3,
    val line0: Color = Line0,
    val line1: Color = Line1,
    val text1: Color = TextPrimary,
    val text2: Color = TextSecondary,
    val text3: Color = TextTertiary,
    val blue: Color = Blue,
    val purple: Color = Purple,
    val cyan: Color = Cyan
)
