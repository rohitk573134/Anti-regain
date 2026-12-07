package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RegainDarkColorScheme = darkColorScheme(
    primary = RegainEmerald,
    onPrimary = RegainObsidian,
    primaryContainer = RegainEmeraldDark,
    onPrimaryContainer = RegainMint,
    secondary = RegainMint,
    onSecondary = RegainObsidian,
    secondaryContainer = RegainSurfaceElevated,
    onSecondaryContainer = RegainTextPrimary,
    tertiary = RegainAmber,
    onTertiary = RegainObsidian,
    tertiaryContainer = RegainAmberContainer,
    onTertiaryContainer = RegainAmber,
    background = RegainObsidian,
    onBackground = RegainTextPrimary,
    surface = RegainSurface,
    onSurface = RegainTextPrimary,
    surfaceVariant = RegainSurfaceElevated,
    onSurfaceVariant = RegainTextSecondary,
    outline = RegainBorder,
    outlineVariant = RegainSurfaceHighlight,
    error = RegainDanger,
    errorContainer = RegainDangerContainer,
    onError = RegainTextPrimary
)

@Composable
fun RegainTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RegainDarkColorScheme,
        typography = RegainTypography,
        content = content
    )
}
