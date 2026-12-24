package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ShamsDarkColorScheme = darkColorScheme(
    primary = SolarAmber,
    onPrimary = ObsidianBackground,
    primaryContainer = SolarAmberDark,
    onPrimaryContainer = SolarAmber,
    secondary = EmeraldReady,
    onSecondary = ObsidianBackground,
    secondaryContainer = EmeraldSoft,
    onSecondaryContainer = EmeraldReady,
    tertiary = SignalRed,
    onTertiary = SlateTextPrimary,
    background = ObsidianBackground,
    onBackground = SlateTextPrimary,
    surface = ObsidianSurface,
    onSurface = SlateTextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = SlateTextSecondary,
    outline = HairlineStrong,
    outlineVariant = HairlineBorder,
    error = SignalRed,
    onError = SlateTextPrimary,
)

private val ShamsShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ShamsCamTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = ShamsDarkColorScheme,
            typography = ShamsTypography,
            shapes = ShamsShapes,
            content = content,
        )
    }
}
