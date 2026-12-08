package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val JaniDarkColorScheme = darkColorScheme(
    primary = HudCyan,
    onPrimary = HudBgDeep,
    primaryContainer = HudPanelSurface,
    onPrimaryContainer = HudTextMain,
    secondary = HudCyanMid,
    onSecondary = HudBgDeep,
    secondaryContainer = HudBgMid,
    onSecondaryContainer = HudTextSub,
    tertiary = HudBlueCore,
    onTertiary = HudTextMain,
    background = HudBgDeep,
    onBackground = HudTextMain,
    surface = HudPanelBgSolid,
    onSurface = HudTextMain,
    surfaceVariant = HudPanelSurface,
    onSurfaceVariant = HudTextSub,
    outline = HudCyanMid,
    error = HudError,
    onError = HudTextMain
)

@Composable
fun JaniAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JaniDarkColorScheme,
        typography = JaniTypography,
        content = content
    )
}
