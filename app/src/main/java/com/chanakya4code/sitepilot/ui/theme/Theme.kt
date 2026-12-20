package com.chanakya4code.sitepilot.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val FieldDaylightScheme = lightColorScheme(
    primary = Terracotta,
    onPrimary = Color.White,
    primaryContainer = TerracottaTint,
    onPrimaryContainer = TerracottaDeep,
    secondary = Forest,
    onSecondary = Color.White,
    secondaryContainer = ForestTint,
    onSecondaryContainer = ForestDeep,
    tertiary = Ochre,
    onTertiary = Color.White,
    tertiaryContainer = OchreTint,
    onTertiaryContainer = Ochre,
    background = LinenCanvas,
    onBackground = InkPrimary,
    surface = LinenCanvas,
    onSurface = InkPrimary,
    surfaceVariant = SandstoneWell,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = CardSurface,
    surfaceContainerLow = SandstoneSubtle,
    surfaceContainer = CardSurface,
    surfaceContainerHigh = SandstoneWell,
    surfaceContainerHighest = HairlineBorder,
    outline = StrongBorder,
    outlineVariant = HairlineBorder,
    error = CriticalCrimson,
    onError = Color.White,
    errorContainer = CriticalTint,
    onErrorContainer = CriticalCrimson
)

@Composable
fun SitePilotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FieldDaylightScheme,
        typography = SitePilotTypography,
        content = content
    )
}
