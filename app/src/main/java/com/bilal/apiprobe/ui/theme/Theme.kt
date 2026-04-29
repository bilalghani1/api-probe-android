package com.bilal.apiprobe.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = Teal,
    secondary = Blue,
    surface = Sand,
    surfaceContainer = SandDeep,
    surfaceContainerLow = SandLow,
    surfaceContainerLowest = SandLowest,
    background = SandBg,
    onPrimary = WhiteText,
    onSurface = Ink,
    onSurfaceVariant = InkMuted,
    error = Rose
)

private val DarkColors = darkColorScheme(
    primary = TealDark,
    secondary = BlueDark,
    surface = Charcoal2,
    surfaceContainer = Charcoal3,
    surfaceContainerLow = Charcoal2,
    surfaceContainerLowest = Charcoal1,
    background = Charcoal1,
    onPrimary = Ink,
    onSurface = SandLowest,
    onSurfaceVariant = SandMid,
    error = RoseDark
)

@Composable
fun ApiProbeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content
    )
}
