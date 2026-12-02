package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TangaryLightColorScheme = lightColorScheme(
    primary = MidnightBlue800,
    onPrimary = PureWhite,
    primaryContainer = MidnightBlue100,
    onPrimaryContainer = MidnightBlue900,
    secondary = Emerald600,
    onSecondary = PureWhite,
    secondaryContainer = Emerald100,
    onSecondaryContainer = Emerald700,
    tertiary = Gold500,
    onTertiary = MidnightBlue900,
    tertiaryContainer = Gold100,
    onTertiaryContainer = MidnightBlue900,
    background = SoftCanvas,
    onBackground = MidnightBlue900,
    surface = PureWhite,
    onSurface = MidnightBlue900,
    surfaceVariant = SoftGray100,
    onSurfaceVariant = SoftGray700,
    outline = SoftGray200,
    outlineVariant = SoftGray100,
    error = SemanticError,
    onError = PureWhite
)

private val TangaryDarkColorScheme = darkColorScheme(
    primary = Emerald500,
    onPrimary = MidnightBlue900,
    primaryContainer = MidnightBlue600,
    onPrimaryContainer = PureWhite,
    secondary = Gold400,
    onSecondary = MidnightBlue900,
    secondaryContainer = Emerald700,
    onSecondaryContainer = Emerald100,
    tertiary = Gold500,
    onTertiary = MidnightBlue900,
    tertiaryContainer = MidnightBlue700,
    onTertiaryContainer = Gold100,
    background = MidnightBlue900,
    onBackground = PureWhite,
    surface = DarkSurface,
    onSurface = PureWhite,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = SoftGray200,
    outline = SoftGray700,
    outlineVariant = MidnightBlue700,
    error = SemanticError,
    onError = PureWhite
)

val TangaryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TangaryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TangaryDarkColorScheme else TangaryLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = TangaryShapes,
        content = content
    )
}
