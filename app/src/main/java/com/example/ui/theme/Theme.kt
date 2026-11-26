package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PaySaathiLightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = PureWhite,
    primaryContainer = SoftSage,
    onPrimaryContainer = DeepForestGreen,
    secondary = WarmGoldDeep,
    onSecondary = PureWhite,
    secondaryContainer = WarmGoldSurface,
    onSecondaryContainer = RiskAmberOnContainer,
    tertiary = WarmGold,
    onTertiary = InkDark,
    tertiaryContainer = WarmGoldSurface,
    onTertiaryContainer = WarmGoldDeep,
    background = WarmCream,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = SoftSage,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = WarmCreamElevated,
    surfaceContainer = WarmCream,
    surfaceContainerHigh = SoftSage,
    surfaceContainerHighest = SoftSageMuted,
    outline = SoftOutline,
    outlineVariant = SoftSageMuted,
    error = RiskRedAccent,
    onError = PureWhite,
    errorContainer = RiskRedContainer,
    onErrorContainer = RiskRedOnContainer
)

private val PaySaathiDarkColorScheme = darkColorScheme(
    primary = ColorPrimaryDark(),
    onPrimary = DarkForestBackground,
    primaryContainer = DarkSageContainer,
    onPrimaryContainer = DarkCreamText,
    secondary = WarmGold,
    onSecondary = InkDark,
    secondaryContainer = ColorSecondaryContainerDark(),
    onSecondaryContainer = WarmGoldSurface,
    background = DarkForestBackground,
    onBackground = DarkCreamText,
    surface = DarkForestSurface,
    onSurface = DarkCreamText,
    surfaceVariant = DarkSageContainer,
    onSurfaceVariant = DarkSageText,
    outline = ColorOutlineDark(),
    error = ColorErrorDark(),
    onError = InkDark,
    errorContainer = ColorErrorContainerDark(),
    onErrorContainer = RiskRedContainer
)

private fun ColorPrimaryDark() = androidx.compose.ui.graphics.Color(0xFF7FD1AE)
private fun ColorSecondaryContainerDark() = androidx.compose.ui.graphics.Color(0xFF473314)
private fun ColorOutlineDark() = androidx.compose.ui.graphics.Color(0xFF566B60)
private fun ColorErrorDark() = androidx.compose.ui.graphics.Color(0xFFFFB4AB)
private fun ColorErrorContainerDark() = androidx.compose.ui.graphics.Color(0xFF691815)

val PaySaathiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun PaySaathiTheme(
    darkTheme: Boolean = false,
    textScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PaySaathiDarkColorScheme else PaySaathiLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildPaySaathiTypography(textScale),
        shapes = PaySaathiShapes,
        content = content
    )
}
