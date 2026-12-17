package com.smk37.companion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkStageColorScheme = darkColorScheme(
    primary = LimeAccent,
    onPrimary = LimeDarkText,
    primaryContainer = GraphiteCard,
    onPrimaryContainer = LimeAccent,
    secondary = CyanAccent,
    onSecondary = DeepBlack,
    background = DeepBlack,
    onBackground = PureWhite,
    surface = GraphiteSurface,
    onSurface = PureWhite,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = SoftGray,
    outline = GraphiteBorder,
    error = CoralAlert,
    onError = PureWhite
)

@Composable
fun SMK37CompanionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkStageColorScheme,
        typography = AppTypography,
        content = content
    )
}
