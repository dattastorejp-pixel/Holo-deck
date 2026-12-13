package com.hololivedeck.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HololiveColorScheme = darkColorScheme(
    primary = HoloCyan,
    onPrimary = StageMidnight,
    secondary = IdolMagenta,
    onSecondary = TextPrimary,
    tertiary = StarlightGold,
    onTertiary = StageMidnight,
    background = StageMidnight,
    onBackground = TextPrimary,
    surface = StageDeepNavy,
    onSurface = TextPrimary,
    surfaceVariant = StageSurface,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    error = CrimsonBreach,
    onError = TextPrimary
)

private val HololiveShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun HololiveDeckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HololiveColorScheme,
        typography = HololiveTypography,
        shapes = HololiveShapes,
        content = content
    )
}
