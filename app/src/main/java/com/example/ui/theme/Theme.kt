package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StoryDarkColorScheme = darkColorScheme(
    primary = SaffronPrimary,
    onPrimary = StudioObsidian,
    primaryContainer = SaffronDeep,
    onPrimaryContainer = SaffronSoft,
    secondary = TealSecondary,
    onSecondary = StudioObsidian,
    secondaryContainer = TealDeep,
    onSecondaryContainer = TealSecondary,
    tertiary = CoralTertiary,
    onTertiary = StudioObsidian,
    tertiaryContainer = CoralDeep,
    onTertiaryContainer = CoralTertiary,
    background = StudioObsidian,
    onBackground = WarmWhite,
    surface = StudioSurface,
    onSurface = WarmWhite,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = MutedLavender,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHighlight,
    outline = SubtleOutline,
    outlineVariant = StudioSurfaceHighlight,
    error = DangerRed,
    onError = StudioObsidian
)

private val StoryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun Story3DAITheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StoryDarkColorScheme,
        typography = StoryTypography,
        shapes = StoryShapes,
        content = content
    )
}
