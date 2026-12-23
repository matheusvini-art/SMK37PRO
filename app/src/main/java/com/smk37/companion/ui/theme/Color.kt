package com.smk37.companion.ui.theme

import androidx.compose.ui.graphics.Color

// SMK37 Studio visual system: deep navy surfaces, restrained electric-blue action color.
val DeepBlack = Color(0xFF0A0E14)
val GraphiteSurface = Color(0xFF111925)
val GraphiteCard = Color(0xFF172231)
val GraphiteBorder = Color(0xFF29394B)
val PureWhite = Color(0xFFF3F6FA)
val SoftGray = Color(0xFF9AAABD)
val LimeAccent = Color(0xFF5AAEFF)
val LimeDarkText = Color(0xFF071421)
val CyanAccent = Color(0xFF43D5D8)
val CoralAlert = Color(0xFFFF7185)
val MidiOnline = Color(0xFF43D49A)
val ElectricBlue = Color(0xFF5AAEFF)
val WarningAmber = Color(0xFFFFC36B)
val MutedSurface = Color(0xFF1D2A39)

/** Eight stable accent colours mapped to the sixteen physical RGB pads. */
val PadPalette = listOf(
    Color(0xFF5AAEFF), Color(0xFF43D5D8), Color(0xFFFF628A), Color(0xFFFFC36B),
    Color(0xFFAB8CFF), Color(0xFF43D49A), Color(0xFFFF8B5C), Color(0xFF71C7F2)
)

/** Persistent identity accents for the eight performance layers. */
val PerformanceLayerColors = listOf(
    Color(0xFF5AAEFF), Color(0xFFAB8CFF), Color(0xFF43D5D8), Color(0xFFFF9F5A),
    Color(0xFFFFD166), Color(0xFFF472B6), Color(0xFF71A8FF), Color(0xFF43D49A)
)
