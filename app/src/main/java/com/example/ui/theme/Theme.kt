package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PaySaathiLightColorScheme = lightColorScheme(
    primary = DeepDuskBlue,
    onPrimary = OnPrimaryWhite,
    primaryContainer = SkyTint,
    onPrimaryContainer = TextPrimary,
    secondary = DeepDuskBlue,
    onSecondary = OnPrimaryWhite,
    secondaryContainer = SkyTint,
    onSecondaryContainer = TextPrimary,
    tertiary = AccentGlow,
    onTertiary = TextPrimary,
    tertiaryContainer = PeachTint,
    onTertiaryContainer = DeepDuskBlue,
    background = CreamBottom,
    onBackground = TextPrimary,
    surface = PearlWhite,
    onSurface = TextPrimary,
    surfaceVariant = SkyTint,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = PearlWhite,
    surfaceContainer = PearlWhite,
    surfaceContainerHigh = SkyTint,
    surfaceContainerHighest = PeachTint,
    outline = SkyTint,
    outlineVariant = Taupe,
    error = DangerRed,
    onError = PureWhite,
    errorContainer = DangerRedContainer,
    onErrorContainer = DangerRedOnContainer
)

val PaySaathiShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = CircleShape
)

@Composable
fun PaySaathiTheme(
    darkTheme: Boolean = false,
    textScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PaySaathiLightColorScheme,
        typography = buildPaySaathiTypography(textScale),
        shapes = PaySaathiShapes,
        content = content
    )
}
