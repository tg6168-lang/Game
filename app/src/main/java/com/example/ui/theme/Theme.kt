package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TacticalColorScheme = darkColorScheme(
    primary = ArmBlueLight,
    onPrimary = TaBevelDark,
    secondary = TaEnergyBar,
    onSecondary = TaBevelDark,
    tertiary = NanoGreen,
    background = TaSlateBg,
    onBackground = TaTextPrimary,
    surface = TaPanelSurface,
    onSurface = TaTextPrimary,
    surfaceVariant = TaPanelSurfaceElevated,
    onSurfaceVariant = TaTextSecondary,
    error = TaDrainRed,
    onError = TaTextPrimary,
    outline = TaBevelLight
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = TacticalColorScheme,
        typography = Typography,
        content = content
    )
}
