package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.datastore.ThemePalette

@Immutable
data class NexusSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val borderSubtle: Color,
    val cardElevated: Color
)

private val IndigoLightSemantic = NexusSemanticColors(
    success = IndigoLightSuccess,
    onSuccess = Color.White,
    successContainer = IndigoLightSuccessContainer,
    onSuccessContainer = IndigoLightOnSuccessContainer,
    warning = IndigoLightWarning,
    onWarning = Color.White,
    warningContainer = IndigoLightWarningContainer,
    onWarningContainer = IndigoLightOnWarningContainer,
    borderSubtle = IndigoLightBorder,
    cardElevated = IndigoLightCard
)

private val IndigoDarkSemantic = NexusSemanticColors(
    success = IndigoDarkSuccess,
    onSuccess = Color(0xFF062514),
    successContainer = IndigoDarkSuccessContainer,
    onSuccessContainer = IndigoDarkOnSuccessContainer,
    warning = IndigoDarkWarning,
    onWarning = Color(0xFF3A2200),
    warningContainer = IndigoDarkWarningContainer,
    onWarningContainer = IndigoDarkOnWarningContainer,
    borderSubtle = IndigoDarkBorder,
    cardElevated = Color(0xFF20202F)
)

private val EmeraldLightSemantic = NexusSemanticColors(
    success = EmeraldPrimary,
    onSuccess = EmeraldOnPrimary,
    successContainer = EmeraldPrimaryContainer,
    onSuccessContainer = EmeraldOnPrimaryContainer,
    warning = AmberTertiary,
    onWarning = AmberOnTertiary,
    warningContainer = AmberTertiaryContainer,
    onWarningContainer = AmberOnTertiaryContainer,
    borderSubtle = LightOutlineVariant,
    cardElevated = LightSurface
)

private val EmeraldDarkSemantic = NexusSemanticColors(
    success = DarkEmeraldPrimary,
    onSuccess = DarkEmeraldOnPrimary,
    successContainer = DarkEmeraldPrimaryContainer,
    onSuccessContainer = DarkEmeraldOnPrimaryContainer,
    warning = DarkAmberTertiary,
    onWarning = DarkAmberOnTertiary,
    warningContainer = DarkAmberTertiaryContainer,
    onWarningContainer = DarkAmberOnTertiaryContainer,
    borderSubtle = DarkOutlineVariant,
    cardElevated = Color(0xFF1B2521)
)

val LocalNexusSemanticColors = staticCompositionLocalOf { IndigoLightSemantic }
val LocalNexusThemePalette = staticCompositionLocalOf { ThemePalette.INDIGO_SLATE }

private val EmeraldLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = SlateSecondary,
    onSecondary = SlateOnSecondary,
    secondaryContainer = SlateSecondaryContainer,
    onSecondaryContainer = SlateOnSecondaryContainer,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = AmberOnTertiaryContainer,
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

private val EmeraldDarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldPrimaryContainer,
    onPrimaryContainer = DarkEmeraldOnPrimaryContainer,
    secondary = DarkSlateSecondary,
    onSecondary = DarkSlateOnSecondary,
    secondaryContainer = DarkSlateSecondaryContainer,
    onSecondaryContainer = DarkSlateOnSecondaryContainer,
    tertiary = DarkAmberTertiary,
    onTertiary = DarkAmberOnTertiary,
    tertiaryContainer = DarkAmberTertiaryContainer,
    onTertiaryContainer = DarkAmberOnTertiaryContainer,
    error = DarkCrimsonError,
    onError = DarkCrimsonOnError,
    errorContainer = DarkCrimsonErrorContainer,
    onErrorContainer = DarkCrimsonOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

private val IndigoLightColorScheme = lightColorScheme(
    primary = IndigoLightPrimary,
    onPrimary = IndigoLightOnPrimary,
    primaryContainer = IndigoLightPrimaryContainer,
    onPrimaryContainer = IndigoLightOnPrimaryContainer,
    secondary = IndigoLightPrimary,
    onSecondary = IndigoLightOnPrimary,
    secondaryContainer = IndigoLightSecondary,
    onSecondaryContainer = IndigoLightOnSecondary,
    tertiary = IndigoLightWarning,
    onTertiary = Color.White,
    tertiaryContainer = IndigoLightWarningContainer,
    onTertiaryContainer = IndigoLightOnWarningContainer,
    error = IndigoLightDestructive,
    onError = IndigoLightOnDestructive,
    errorContainer = IndigoLightDestructiveContainer,
    onErrorContainer = IndigoLightOnDestructiveContainer,
    background = IndigoLightBackground,
    onBackground = IndigoLightForeground,
    surface = IndigoLightCard,
    onSurface = IndigoLightForeground,
    surfaceVariant = IndigoLightSecondary,
    onSurfaceVariant = IndigoLightMutedForeground,
    outline = IndigoLightOutline,
    outlineVariant = IndigoLightBorder
)

private val IndigoDarkColorScheme = darkColorScheme(
    primary = IndigoDarkPrimary,
    onPrimary = IndigoDarkOnPrimary,
    primaryContainer = IndigoDarkPrimaryContainer,
    onPrimaryContainer = IndigoDarkOnPrimaryContainer,
    secondary = IndigoDarkPrimary,
    onSecondary = IndigoDarkOnPrimary,
    secondaryContainer = IndigoDarkSecondary,
    onSecondaryContainer = IndigoDarkOnSecondary,
    tertiary = IndigoDarkWarning,
    onTertiary = Color(0xFF3A2200),
    tertiaryContainer = IndigoDarkWarningContainer,
    onTertiaryContainer = IndigoDarkOnWarningContainer,
    error = IndigoDarkDestructive,
    onError = IndigoDarkOnDestructive,
    errorContainer = IndigoDarkDestructiveContainer,
    onErrorContainer = IndigoDarkOnDestructiveContainer,
    background = IndigoDarkBackground,
    onBackground = IndigoDarkForeground,
    surface = IndigoDarkCard,
    onSurface = IndigoDarkForeground,
    surfaceVariant = IndigoDarkSecondary,
    onSurfaceVariant = IndigoDarkMutedForeground,
    outline = IndigoDarkOutline,
    outlineVariant = IndigoDarkBorder
)

val RetailCoreShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

fun colorSchemeFor(darkTheme: Boolean, palette: ThemePalette): ColorScheme = when (palette) {
    ThemePalette.INDIGO_SLATE -> if (darkTheme) IndigoDarkColorScheme else IndigoLightColorScheme
    ThemePalette.EMERALD_COMMERCE -> if (darkTheme) EmeraldDarkColorScheme else EmeraldLightColorScheme
}

fun semanticColorsFor(darkTheme: Boolean, palette: ThemePalette): NexusSemanticColors = when (palette) {
    ThemePalette.INDIGO_SLATE -> if (darkTheme) IndigoDarkSemantic else IndigoLightSemantic
    ThemePalette.EMERALD_COMMERCE -> if (darkTheme) EmeraldDarkSemantic else EmeraldLightSemantic
}

@Composable
fun RetailCoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.INDIGO_SLATE,
    content: @Composable () -> Unit
) {
    val colorScheme = colorSchemeFor(darkTheme = darkTheme, palette = palette)
    val semantics = semanticColorsFor(darkTheme = darkTheme, palette = palette)
    CompositionLocalProvider(
        LocalNexusSemanticColors provides semantics,
        LocalNexusThemePalette provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RetailCoreTypography,
            shapes = RetailCoreShapes,
            content = content
        )
    }
}
