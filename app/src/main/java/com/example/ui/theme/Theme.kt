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

private val MFloatingDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianBlack,
    primaryContainer = GoldContainer,
    onPrimaryContainer = BrightGold,
    secondary = EmeraldAccent,
    onSecondary = ObsidianBlack,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldBright,
    tertiary = WarningAmber,
    onTertiary = ObsidianBlack,
    tertiaryContainer = WarningAmberContainer,
    onTertiaryContainer = WarningAmber,
    background = ObsidianBlack,
    onBackground = WarmIvory,
    surface = GraphiteSurface,
    onSurface = WarmIvory,
    surfaceVariant = SlateCard,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = ElevatedCard,
    surfaceContainerHighest = ElevatedCard,
    outline = CardStroke,
    outlineVariant = CardStroke.copy(alpha = 0.6f),
    error = RecordingRed,
    onError = WarmIvory,
    errorContainer = RecordingRedContainer,
    onErrorContainer = RecordingRed
)

private val MFloatingShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MFloatingTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = MFloatingDarkColorScheme,
            typography = AppTypography,
            shapes = MFloatingShapes,
            content = content
        )
    }
}
