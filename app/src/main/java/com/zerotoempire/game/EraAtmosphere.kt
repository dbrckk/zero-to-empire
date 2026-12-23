package com.zerotoempire.game

import androidx.compose.ui.graphics.Color

internal data class EraAtmosphere(
    val skyTop: Color,
    val skyMid: Color,
    val skyBottom: Color,
    val accent: Color,
    val warmLight: Color,
    val hazeAlpha: Float,
    val lightDensity: Int,
)

internal fun eraAtmosphere(eraIndex: Int): EraAtmosphere = when (eraIndex.coerceIn(0, 10)) {
    0 -> EraAtmosphere(Color(0xFF07101C), Color(0xFF101B24), Color(0xFF080D13), EmpireColors.Gold, EmpireColors.WindowWarm, .055f, 10)
    1 -> EraAtmosphere(Color(0xFF100F1C), Color(0xFF192029), Color(0xFF090D13), EmpireColors.Gold, Color(0xFFFFB46B), .065f, 12)
    2 -> EraAtmosphere(Color(0xFF07141E), Color(0xFF102734), Color(0xFF071017), EmpireColors.Cyan, Color(0xFFFFC27A), .075f, 14)
    3 -> EraAtmosphere(Color(0xFF0B0B20), Color(0xFF171A3A), Color(0xFF080812), EmpireColors.Violet, Color(0xFFFFD68A), .080f, 16)
    4 -> EraAtmosphere(Color(0xFF080F1F), Color(0xFF15233D), Color(0xFF070C16), EmpireColors.Cyan, Color(0xFFDCEBFF), .070f, 12)
    5 -> EraAtmosphere(Color(0xFF1A0D0D), Color(0xFF2B1714), Color(0xFF0D0808), Color(0xFFFF9B55), Color(0xFFFFD0A0), .085f, 10)
    6 -> EraAtmosphere(Color(0xFF0D0B02), Color(0xFF2A220B), Color(0xFF0A0804), EmpireColors.GoldBright, EmpireColors.GoldBright, .090f, 14)
    7 -> EraAtmosphere(Color(0xFF0A0B18), Color(0xFF1D1636), Color(0xFF070812), EmpireColors.Violet, EmpireColors.Cyan, .075f, 16)
    8 -> EraAtmosphere(Color(0xFF061018), Color(0xFF0E2930), Color(0xFF050A0F), EmpireColors.Cyan, Color(0xFFB6F6FF), .080f, 14)
    9 -> EraAtmosphere(Color(0xFF160A17), Color(0xFF2A1231), Color(0xFF0C0610), Color(0xFFFF68D8), Color(0xFFFFC7F0), .070f, 12)
    else -> EraAtmosphere(Color(0xFF141006), Color(0xFF2E2510), Color(0xFF0C0904), EmpireColors.GoldBright, Color(0xFFFFF3C4), .085f, 15)
}