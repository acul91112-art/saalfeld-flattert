package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SaalfeldDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = ForestDeep,
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = MintOnContainer,
    secondary = CrownGold,
    onSecondary = ForestDeep,
    secondaryContainer = CrownGoldContainer,
    onSecondaryContainer = CrownGoldSoft,
    tertiary = Rarity3Color,
    onTertiary = ForestDeep,
    background = ForestDeep,
    onBackground = TextWhite,
    surface = ForestSurface,
    onSurface = TextWhite,
    surfaceVariant = ForestElevated,
    onSurfaceVariant = TextSage,
    surfaceContainerLow = ForestCanopy,
    surfaceContainer = ForestSurface,
    surfaceContainerHigh = ForestElevated,
    surfaceContainerHighest = ForestCardHighlight,
    outline = ForestOutline,
    outlineVariant = ForestOutline.copy(alpha = 0.5f),
    error = ErrorCoral,
    onError = ForestDeep,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ColorTokens.ErrorLight
)

private object ColorTokens {
    val ErrorLight = androidx.compose.ui.graphics.Color(0xFFFEE2E2)
}

val SaalfeldShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SaalfeldFlattertTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SaalfeldDarkColorScheme,
        typography = SaalfeldTypography,
        shapes = SaalfeldShapes,
        content = content
    )
}
