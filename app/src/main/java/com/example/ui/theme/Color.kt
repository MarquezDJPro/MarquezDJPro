package com.example.ui.theme

import androidx.compose.ui.graphics.Color

data class VdjPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val deckA: Color,
    val deckADim: Color,
    val deckB: Color,
    val deckBDim: Color,
    val cueRed: Color,
    val playGreen: Color,
    val fxPurple: Color,
    val warningAmber: Color,
    val isHighContrast: Boolean
)

val ClubDarkPalette = VdjPalette(
    background = Color(0xFF07090F),
    surface = Color(0xFF101520),
    surfaceElevated = Color(0xFF182030),
    border = Color(0xFF2B354B),
    textPrimary = Color(0xFFF5F8FC),
    textSecondary = Color(0xFF98A7C0),
    deckA = Color(0xFF00EEFF),
    deckADim = Color(0xFF063442),
    deckB = Color(0xFFFFA524),
    deckBDim = Color(0xFF402806),
    cueRed = Color(0xFFFF385C),
    playGreen = Color(0xFF00EB7A),
    fxPurple = Color(0xFFB366FF),
    warningAmber = Color(0xFFFFC125),
    isHighContrast = false
)

val NightClubPalette = VdjPalette(
    background = Color(0xFF040507),
    surface = Color(0xFF0A0C10),
    surfaceElevated = Color(0xFF12141A),
    border = Color(0xFF2A181B),
    textPrimary = Color(0xFFE6C8C8),
    textSecondary = Color(0xFF9B7474),
    deckA = Color(0xFF38BDF8),
    deckADim = Color(0xFF082230),
    deckB = Color(0xFFEA580C),
    deckBDim = Color(0xFF2D1405),
    cueRed = Color(0xFFEF4444),
    playGreen = Color(0xFF22C55E),
    fxPurple = Color(0xFFC084FC),
    warningAmber = Color(0xFFF59E0B),
    isHighContrast = false
)

val HighContrastPalette = VdjPalette(
    background = Color(0xFF000000),
    surface = Color(0xFF0B0B0B),
    surfaceElevated = Color(0xFF161616),
    border = Color(0xFFFFFFFF),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFE5E7EB),
    deckA = Color(0xFF33F3FF),
    deckADim = Color(0xFF003B42),
    deckB = Color(0xFFFFD600),
    deckBDim = Color(0xFF423600),
    cueRed = Color(0xFFFF2E55),
    playGreen = Color(0xFF00FF66),
    fxPurple = Color(0xFFE879F9),
    warningAmber = Color(0xFFFFEA00),
    isHighContrast = true
)
