package com.example.message_test.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val LiquidGlassColorScheme = darkColorScheme(
    primary = GlassCyan,
    onPrimary = GlassBgStart,
    primaryContainer = GlassCyanGlow,
    onPrimaryContainer = GlassCyan,

    secondary = GlassViolet,
    onSecondary = GlassBgStart,
    secondaryContainer = GlassVioletGlow,
    onSecondaryContainer = GlassViolet,

    tertiary = GlassSuccess,
    onTertiary = GlassBgStart,

    background = GlassBgStart,
    onBackground = GlassTextPrimary,

    surface = GlassSurface,
    onSurface = GlassTextPrimary,
    surfaceVariant = GlassSurfaceLight,
    onSurfaceVariant = GlassTextSecondary,

    outline = GlassBorder,
    outlineVariant = GlassBorderSubtle,

    error = GlassError,
    onError = GlassBgStart
)

@Composable
fun Message_testTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LiquidGlassColorScheme,
        typography = Typography,
        content = content
    )
}