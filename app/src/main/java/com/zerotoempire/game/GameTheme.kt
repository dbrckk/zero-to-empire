package com.zerotoempire.game

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

internal val EmpireTitleFont = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.barlow_semibold, androidx.compose.ui.text.font.FontWeight.SemiBold)
)

object EmpireColors {
    val Void = Color(0xFF080F20)
    val DeepSpace = Color(0xFF09152A)
    val Surface = Color(0xFF142940)
    val SurfaceHigh = Color(0xFF172943)
    val Gold = Color(0xFFFFC65B)
    val GoldBright = Color(0xFFFFE08A)
    val Cyan = Color(0xFF45E5F5)
    val Violet = Color(0xFFAE84FF)
    val Success = Color(0xFF58D995)
    val TextPrimary = Color(0xFFFFF2D6)
    val TextSecondary = Color(0xFF9EB0C9)
    val TrackEmpty = Color(0xFF345476)
    val Warning = Color(0xFFFF884D)
    val LockedInk = Color(0xFF8FA4BD)
    val WindowWarm = Color(0xFFFFD68A)
    val Scrim = Color(0xCC080F20)
}

val EmpireColorScheme = darkColorScheme(
    primary = EmpireColors.Gold,
    secondary = EmpireColors.Cyan,
    tertiary = EmpireColors.Violet,
    background = EmpireColors.Void,
    surface = EmpireColors.Surface,
    onPrimary = EmpireColors.Void,
    onBackground = EmpireColors.TextPrimary,
    onSurface = EmpireColors.TextPrimary
)
