package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = TurquoisePrimary,
    onPrimary = TurquoiseOnPrimary,
    primaryContainer = TurquoisePrimaryContainer,
    onPrimaryContainer = TurquoiseOnPrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = TerracottaOnSecondary,
    secondaryContainer = TerracottaSecondaryContainer,
    onSecondaryContainer = TerracottaOnSecondaryContainer,
    tertiary = BotanicalTertiary,
    onTertiary = BotanicalOnTertiary,
    tertiaryContainer = BotanicalTertiaryContainer,
    onTertiaryContainer = BotanicalOnTertiaryContainer,
    background = OasisBackground,
    onBackground = OasisOnBackground,
    surface = OasisSurface,
    onSurface = OasisOnSurface,
    surfaceVariant = OasisSurfaceVariant,
    onSurfaceVariant = OasisOnSurfaceVariant,
    surfaceContainerLowest = OasisSurfaceContainerLowest,
    surfaceContainerLow = OasisSurfaceContainerLow,
    surfaceContainer = OasisSurfaceContainer,
    surfaceContainerHigh = OasisSurfaceContainerHigh,
    surfaceContainerHighest = OasisSurfaceContainerHighest,
    outline = OasisOutline,
    outlineVariant = OasisOutlineVariant,
    error = OasisError,
    onError = OasisOnError,
    errorContainer = OasisErrorContainer,
    onErrorContainer = OasisOnErrorContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = TurquoisePrimaryDark,
    onPrimary = TurquoiseOnPrimaryDark,
    primaryContainer = TurquoisePrimaryContainerDark,
    onPrimaryContainer = TurquoiseOnPrimaryContainerDark,
    secondary = TerracottaSecondaryDark,
    onSecondary = TerracottaOnSecondaryDark,
    secondaryContainer = TerracottaSecondaryContainerDark,
    onSecondaryContainer = TerracottaOnSecondaryContainerDark,
    tertiary = BotanicalTertiaryDark,
    onTertiary = BotanicalOnTertiaryDark,
    tertiaryContainer = BotanicalTertiaryContainerDark,
    onTertiaryContainer = BotanicalOnTertiaryContainerDark,
    background = OasisBackgroundDark,
    onBackground = OasisOnBackgroundDark,
    surface = OasisSurfaceDark,
    onSurface = OasisOnSurfaceDark,
    surfaceVariant = OasisSurfaceVariantDark,
    onSurfaceVariant = OasisOnSurfaceVariantDark,
    surfaceContainerLowest = OasisSurfaceContainerLowestDark,
    surfaceContainerLow = OasisSurfaceContainerLowDark,
    surfaceContainer = OasisSurfaceContainerDark,
    surfaceContainerHigh = OasisSurfaceContainerHighDark,
    surfaceContainerHighest = OasisSurfaceContainerHighestDark,
    outline = OasisOutlineDark,
    outlineVariant = OasisOutlineVariantDark,
    error = OasisErrorDark,
    onError = OasisOnErrorDark,
    errorContainer = OasisErrorContainerDark,
    onErrorContainer = OasisOnErrorContainerDark,
)

val CheshmehShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun CheshmehTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CheshmehTypography,
            shapes = CheshmehShapes,
            content = content,
        )
    }
}
