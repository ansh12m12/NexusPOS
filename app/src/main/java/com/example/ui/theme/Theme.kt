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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
    val cardElevated: Color,
    val inputResting: Color,
    val inputFocused: Color,
    val dockBackground: Color,
    val dockActivePill: Color,
    val paperBackground: Color = ThermalPaperBg,
    val paperInk: Color = ThermalPaperInk,
    val paperMuted: Color = ThermalPaperMuted,
    val paperDivider: Color = ThermalPaperDivider
)

private val CeramicLightSemantic = NexusSemanticColors(
    success = CeramicLightSuccess,
    onSuccess = Color.White,
    successContainer = CeramicLightSuccessContainer,
    onSuccessContainer = CeramicLightOnSuccessContainer,
    warning = CeramicLightWarning,
    onWarning = Color.White,
    warningContainer = CeramicLightWarningContainer,
    onWarningContainer = CeramicLightOnWarningContainer,
    borderSubtle = CeramicLightBorder,
    cardElevated = CeramicLightCard,
    inputResting = CeramicLightInputRest,
    inputFocused = CeramicLightCard,
    dockBackground = CeramicLightDockBg,
    dockActivePill = Color.White
)

private val CeramicDarkSemantic = NexusSemanticColors(
    success = CeramicDarkSuccess,
    onSuccess = Color(0xFF052E16),
    successContainer = CeramicDarkSuccessContainer,
    onSuccessContainer = CeramicDarkOnSuccessContainer,
    warning = CeramicDarkWarning,
    onWarning = Color(0xFF3A2200),
    warningContainer = CeramicDarkWarningContainer,
    onWarningContainer = CeramicDarkOnWarningContainer,
    borderSubtle = CeramicDarkBorder,
    cardElevated = Color(0xFF383029),
    inputResting = CeramicDarkInputRest,
    inputFocused = CeramicDarkCard,
    dockBackground = CeramicDarkDockBg,
    dockActivePill = Color(0xFF4A3F35)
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
    cardElevated = IndigoLightCard,
    inputResting = Color(0xFFF0F0F6),
    inputFocused = IndigoLightCard,
    dockBackground = Color(0xFFECECF4),
    dockActivePill = Color.White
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
    cardElevated = Color(0xFF262456),
    inputResting = Color(0xFF2A275C),
    inputFocused = IndigoDarkCard,
    dockBackground = Color(0xFF1B193E),
    dockActivePill = Color(0xFF383576)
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
    cardElevated = LightSurface,
    inputResting = Color(0xFFEEF3F0),
    inputFocused = LightSurface,
    dockBackground = Color(0xFFE9F0EC),
    dockActivePill = Color.White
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
    cardElevated = Color(0xFF1A4035),
    inputResting = Color(0xFF1D463A),
    inputFocused = DarkSurface,
    dockBackground = Color(0xFF112E25),
    dockActivePill = Color(0xFF245748)
)

private val OceanLightSemantic = NexusSemanticColors(
    success = EmeraldPrimary,
    onSuccess = EmeraldOnPrimary,
    successContainer = EmeraldPrimaryContainer,
    onSuccessContainer = EmeraldOnPrimaryContainer,
    warning = AmberTertiary,
    onWarning = AmberOnTertiary,
    warningContainer = AmberTertiaryContainer,
    onWarningContainer = AmberOnTertiaryContainer,
    borderSubtle = OceanLightBorder,
    cardElevated = OceanLightCard,
    inputResting = OceanLightInputRest,
    inputFocused = OceanLightCard,
    dockBackground = OceanLightDockBg,
    dockActivePill = Color.White
)

private val OceanDarkSemantic = NexusSemanticColors(
    success = DarkEmeraldPrimary,
    onSuccess = DarkEmeraldOnPrimary,
    successContainer = DarkEmeraldPrimaryContainer,
    onSuccessContainer = DarkEmeraldOnPrimaryContainer,
    warning = DarkAmberTertiary,
    onWarning = DarkAmberOnTertiary,
    warningContainer = DarkAmberTertiaryContainer,
    onWarningContainer = DarkAmberOnTertiaryContainer,
    borderSubtle = OceanDarkBorder,
    cardElevated = Color(0xFF1B3B61),
    inputResting = OceanDarkInputRest,
    inputFocused = OceanDarkCard,
    dockBackground = OceanDarkDockBg,
    dockActivePill = Color(0xFF264E7E)
)

private val TerraLightSemantic = NexusSemanticColors(
    success = IndigoLightSuccess,
    onSuccess = Color.White,
    successContainer = IndigoLightSuccessContainer,
    onSuccessContainer = IndigoLightOnSuccessContainer,
    warning = CeramicLightWarning,
    onWarning = Color.White,
    warningContainer = CeramicLightWarningContainer,
    onWarningContainer = CeramicLightOnWarningContainer,
    borderSubtle = TerraLightBorder,
    cardElevated = TerraLightCard,
    inputResting = TerraLightInputRest,
    inputFocused = TerraLightCard,
    dockBackground = TerraLightDockBg,
    dockActivePill = Color.White
)

private val TerraDarkSemantic = NexusSemanticColors(
    success = IndigoDarkSuccess,
    onSuccess = Color(0xFF062514),
    successContainer = IndigoDarkSuccessContainer,
    onSuccessContainer = IndigoDarkOnSuccessContainer,
    warning = CeramicDarkWarning,
    onWarning = Color(0xFF3A2200),
    warningContainer = CeramicDarkWarningContainer,
    onWarningContainer = CeramicDarkOnWarningContainer,
    borderSubtle = TerraDarkBorder,
    cardElevated = Color(0xFF44271C),
    inputResting = TerraDarkInputRest,
    inputFocused = TerraDarkCard,
    dockBackground = TerraDarkDockBg,
    dockActivePill = Color(0xFF5B3525)
)

private val GoldLightSemantic = NexusSemanticColors(
    success = IndigoLightSuccess,
    onSuccess = Color.White,
    successContainer = IndigoLightSuccessContainer,
    onSuccessContainer = IndigoLightOnSuccessContainer,
    warning = CeramicLightWarning,
    onWarning = Color.White,
    warningContainer = CeramicLightWarningContainer,
    onWarningContainer = CeramicLightOnWarningContainer,
    borderSubtle = GoldLightBorder,
    cardElevated = GoldLightCard,
    inputResting = GoldLightInputRest,
    inputFocused = GoldLightCard,
    dockBackground = GoldLightDockBg,
    dockActivePill = Color.White
)

private val GoldDarkSemantic = NexusSemanticColors(
    success = IndigoDarkSuccess,
    onSuccess = Color(0xFF062514),
    successContainer = IndigoDarkSuccessContainer,
    onSuccessContainer = IndigoDarkOnSuccessContainer,
    warning = CeramicDarkWarning,
    onWarning = Color(0xFF3A2200),
    warningContainer = CeramicDarkWarningContainer,
    onWarningContainer = CeramicDarkOnWarningContainer,
    borderSubtle = GoldDarkBorder,
    cardElevated = Color(0xFF3B2F1C),
    inputResting = GoldDarkInputRest,
    inputFocused = GoldDarkCard,
    dockBackground = GoldDarkDockBg,
    dockActivePill = Color(0xFF524226)
)

private val RoseLightSemantic = NexusSemanticColors(
    success = EmeraldPrimary,
    onSuccess = EmeraldOnPrimary,
    successContainer = EmeraldPrimaryContainer,
    onSuccessContainer = EmeraldOnPrimaryContainer,
    warning = CeramicLightWarning,
    onWarning = Color.White,
    warningContainer = CeramicLightWarningContainer,
    onWarningContainer = CeramicLightOnWarningContainer,
    borderSubtle = RoseLightBorder,
    cardElevated = RoseLightCard,
    inputResting = RoseLightInputRest,
    inputFocused = RoseLightCard,
    dockBackground = RoseLightDockBg,
    dockActivePill = Color.White
)

private val RoseDarkSemantic = NexusSemanticColors(
    success = DarkEmeraldPrimary,
    onSuccess = DarkEmeraldOnPrimary,
    successContainer = DarkEmeraldPrimaryContainer,
    onSuccessContainer = DarkEmeraldOnPrimaryContainer,
    warning = CeramicDarkWarning,
    onWarning = Color(0xFF3A2200),
    warningContainer = CeramicDarkWarningContainer,
    onWarningContainer = CeramicDarkOnWarningContainer,
    borderSubtle = RoseDarkBorder,
    cardElevated = Color(0xFF432133),
    inputResting = RoseDarkInputRest,
    inputFocused = RoseDarkCard,
    dockBackground = RoseDarkDockBg,
    dockActivePill = Color(0xFF592D44)
)

private val MatchaLightSemantic = NexusSemanticColors(
    success = MatchaLightPrimary,
    onSuccess = Color.White,
    successContainer = MatchaLightPrimaryContainer,
    onSuccessContainer = MatchaLightOnPrimaryContainer,
    warning = AmberTertiary,
    onWarning = AmberOnTertiary,
    warningContainer = AmberTertiaryContainer,
    onWarningContainer = AmberOnTertiaryContainer,
    borderSubtle = MatchaLightBorder,
    cardElevated = MatchaLightCard,
    inputResting = MatchaLightInputRest,
    inputFocused = MatchaLightCard,
    dockBackground = MatchaLightDockBg,
    dockActivePill = Color.White
)

private val MatchaDarkSemantic = NexusSemanticColors(
    success = MatchaDarkPrimary,
    onSuccess = MatchaDarkOnPrimary,
    successContainer = MatchaDarkPrimaryContainer,
    onSuccessContainer = MatchaDarkOnPrimaryContainer,
    warning = DarkAmberTertiary,
    onWarning = DarkAmberOnTertiary,
    warningContainer = DarkAmberTertiaryContainer,
    onWarningContainer = DarkAmberOnTertiaryContainer,
    borderSubtle = MatchaDarkBorder,
    cardElevated = Color(0xFF2A3B20),
    inputResting = MatchaDarkInputRest,
    inputFocused = MatchaDarkCard,
    dockBackground = MatchaDarkDockBg,
    dockActivePill = Color(0xFF3B532C)
)

private val PlumLightSemantic = NexusSemanticColors(
    success = EmeraldPrimary,
    onSuccess = EmeraldOnPrimary,
    successContainer = EmeraldPrimaryContainer,
    onSuccessContainer = EmeraldOnPrimaryContainer,
    warning = AmberTertiary,
    onWarning = AmberOnTertiary,
    warningContainer = AmberTertiaryContainer,
    onWarningContainer = AmberOnTertiaryContainer,
    borderSubtle = PlumLightBorder,
    cardElevated = PlumLightCard,
    inputResting = PlumLightInputRest,
    inputFocused = PlumLightCard,
    dockBackground = PlumLightDockBg,
    dockActivePill = Color.White
)

private val PlumDarkSemantic = NexusSemanticColors(
    success = DarkEmeraldPrimary,
    onSuccess = DarkEmeraldOnPrimary,
    successContainer = DarkEmeraldPrimaryContainer,
    onSuccessContainer = DarkEmeraldOnPrimaryContainer,
    warning = DarkAmberTertiary,
    onWarning = DarkAmberOnTertiary,
    warningContainer = DarkAmberTertiaryContainer,
    onWarningContainer = DarkAmberOnTertiaryContainer,
    borderSubtle = PlumDarkBorder,
    cardElevated = Color(0xFF332357),
    inputResting = PlumDarkInputRest,
    inputFocused = PlumDarkCard,
    dockBackground = PlumDarkDockBg,
    dockActivePill = Color(0xFF483178)
)

val LocalNexusSemanticColors = staticCompositionLocalOf { CeramicLightSemantic }
val LocalNexusThemePalette = staticCompositionLocalOf { ThemePalette.WARM_CERAMIC }

private val CeramicLightColorScheme = lightColorScheme(
    primary = CeramicLightPrimary,
    onPrimary = CeramicLightOnPrimary,
    primaryContainer = CeramicLightPrimaryContainer,
    onPrimaryContainer = CeramicLightOnPrimaryContainer,
    secondary = CeramicLightSecondary,
    onSecondary = CeramicLightOnSecondary,
    secondaryContainer = CeramicLightSecondary,
    onSecondaryContainer = CeramicLightOnSecondary,
    tertiary = CeramicLightWarning,
    onTertiary = Color.White,
    tertiaryContainer = CeramicLightWarningContainer,
    onTertiaryContainer = CeramicLightOnWarningContainer,
    error = CeramicLightDestructive,
    onError = CeramicLightOnDestructive,
    errorContainer = CeramicLightDestructiveContainer,
    onErrorContainer = CeramicLightOnDestructiveContainer,
    background = CeramicLightBackground,
    onBackground = CeramicLightForeground,
    surface = CeramicLightCard,
    onSurface = CeramicLightForeground,
    surfaceVariant = CeramicLightInputRest,
    onSurfaceVariant = CeramicLightMutedForeground,
    outline = CeramicLightOutline,
    outlineVariant = CeramicLightBorder
)

private val CeramicDarkColorScheme = darkColorScheme(
    primary = CeramicDarkPrimary,
    onPrimary = CeramicDarkOnPrimary,
    primaryContainer = CeramicDarkPrimaryContainer,
    onPrimaryContainer = CeramicDarkOnPrimaryContainer,
    secondary = CeramicDarkSecondary,
    onSecondary = CeramicDarkOnSecondary,
    secondaryContainer = CeramicDarkSecondary,
    onSecondaryContainer = CeramicDarkOnSecondary,
    tertiary = CeramicDarkWarning,
    onTertiary = Color(0xFF3A2200),
    tertiaryContainer = CeramicDarkWarningContainer,
    onTertiaryContainer = CeramicDarkOnWarningContainer,
    error = CeramicDarkDestructive,
    onError = CeramicDarkOnDestructive,
    errorContainer = CeramicDarkDestructiveContainer,
    onErrorContainer = CeramicDarkOnDestructiveContainer,
    background = CeramicDarkBackground,
    onBackground = CeramicDarkForeground,
    surface = CeramicDarkCard,
    onSurface = CeramicDarkForeground,
    surfaceVariant = CeramicDarkInputRest,
    onSurfaceVariant = CeramicDarkMutedForeground,
    outline = CeramicDarkOutline,
    outlineVariant = CeramicDarkBorder
)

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

private val OceanLightColorScheme = lightColorScheme(
    primary = OceanLightPrimary,
    onPrimary = OceanLightOnPrimary,
    primaryContainer = OceanLightPrimaryContainer,
    onPrimaryContainer = OceanLightOnPrimaryContainer,
    secondary = OceanLightSecondary,
    onSecondary = OceanLightOnSecondary,
    secondaryContainer = OceanLightSecondary,
    onSecondaryContainer = OceanLightOnSecondary,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = AmberOnTertiaryContainer,
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonOnErrorContainer,
    background = OceanLightBackground,
    onBackground = OceanLightForeground,
    surface = OceanLightCard,
    onSurface = OceanLightForeground,
    surfaceVariant = OceanLightInputRest,
    onSurfaceVariant = OceanLightMutedForeground,
    outline = OceanLightOutline,
    outlineVariant = OceanLightBorder
)

private val OceanDarkColorScheme = darkColorScheme(
    primary = OceanDarkPrimary,
    onPrimary = OceanDarkOnPrimary,
    primaryContainer = OceanDarkPrimaryContainer,
    onPrimaryContainer = OceanDarkOnPrimaryContainer,
    secondary = OceanDarkSecondary,
    onSecondary = OceanDarkOnSecondary,
    secondaryContainer = OceanDarkSecondary,
    onSecondaryContainer = OceanDarkOnSecondary,
    tertiary = DarkAmberTertiary,
    onTertiary = DarkAmberOnTertiary,
    tertiaryContainer = DarkAmberTertiaryContainer,
    onTertiaryContainer = DarkAmberOnTertiaryContainer,
    error = DarkCrimsonError,
    onError = DarkCrimsonOnError,
    errorContainer = DarkCrimsonErrorContainer,
    onErrorContainer = DarkCrimsonOnErrorContainer,
    background = OceanDarkBackground,
    onBackground = OceanDarkForeground,
    surface = OceanDarkCard,
    onSurface = OceanDarkForeground,
    surfaceVariant = OceanDarkInputRest,
    onSurfaceVariant = OceanDarkMutedForeground,
    outline = OceanDarkOutline,
    outlineVariant = OceanDarkBorder
)

private val TerraLightColorScheme = lightColorScheme(
    primary = TerraLightPrimary,
    onPrimary = TerraLightOnPrimary,
    primaryContainer = TerraLightPrimaryContainer,
    onPrimaryContainer = TerraLightOnPrimaryContainer,
    secondary = TerraLightSecondary,
    onSecondary = TerraLightOnSecondary,
    secondaryContainer = TerraLightSecondary,
    onSecondaryContainer = TerraLightOnSecondary,
    tertiary = CeramicLightWarning,
    onTertiary = Color.White,
    tertiaryContainer = CeramicLightWarningContainer,
    onTertiaryContainer = CeramicLightOnWarningContainer,
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonOnErrorContainer,
    background = TerraLightBackground,
    onBackground = TerraLightForeground,
    surface = TerraLightCard,
    onSurface = TerraLightForeground,
    surfaceVariant = TerraLightInputRest,
    onSurfaceVariant = TerraLightMutedForeground,
    outline = TerraLightOutline,
    outlineVariant = TerraLightBorder
)

private val TerraDarkColorScheme = darkColorScheme(
    primary = TerraDarkPrimary,
    onPrimary = TerraDarkOnPrimary,
    primaryContainer = TerraDarkPrimaryContainer,
    onPrimaryContainer = TerraDarkOnPrimaryContainer,
    secondary = TerraDarkSecondary,
    onSecondary = TerraDarkOnSecondary,
    secondaryContainer = TerraDarkSecondary,
    onSecondaryContainer = TerraDarkOnSecondary,
    tertiary = CeramicDarkWarning,
    onTertiary = Color(0xFF3A2200),
    tertiaryContainer = CeramicDarkWarningContainer,
    onTertiaryContainer = CeramicDarkOnWarningContainer,
    error = DarkCrimsonError,
    onError = DarkCrimsonOnError,
    errorContainer = DarkCrimsonErrorContainer,
    onErrorContainer = DarkCrimsonOnErrorContainer,
    background = TerraDarkBackground,
    onBackground = TerraDarkForeground,
    surface = TerraDarkCard,
    onSurface = TerraDarkForeground,
    surfaceVariant = TerraDarkInputRest,
    onSurfaceVariant = TerraDarkMutedForeground,
    outline = TerraDarkOutline,
    outlineVariant = TerraDarkBorder
)

private val GoldLightColorScheme = lightColorScheme(
    primary = GoldLightPrimary,
    onPrimary = GoldLightOnPrimary,
    primaryContainer = GoldLightPrimaryContainer,
    onPrimaryContainer = GoldLightOnPrimaryContainer,
    secondary = GoldLightSecondary,
    onSecondary = GoldLightOnSecondary,
    secondaryContainer = GoldLightSecondary,
    onSecondaryContainer = GoldLightOnSecondary,
    tertiary = CeramicLightWarning,
    onTertiary = Color.White,
    tertiaryContainer = CeramicLightWarningContainer,
    onTertiaryContainer = CeramicLightOnWarningContainer,
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonOnErrorContainer,
    background = GoldLightBackground,
    onBackground = GoldLightForeground,
    surface = GoldLightCard,
    onSurface = GoldLightForeground,
    surfaceVariant = GoldLightInputRest,
    onSurfaceVariant = GoldLightMutedForeground,
    outline = GoldLightOutline,
    outlineVariant = GoldLightBorder
)

private val GoldDarkColorScheme = darkColorScheme(
    primary = GoldDarkPrimary,
    onPrimary = GoldDarkOnPrimary,
    primaryContainer = GoldDarkPrimaryContainer,
    onPrimaryContainer = GoldDarkOnPrimaryContainer,
    secondary = GoldDarkSecondary,
    onSecondary = GoldDarkOnSecondary,
    secondaryContainer = GoldDarkSecondary,
    onSecondaryContainer = GoldDarkOnSecondary,
    tertiary = CeramicDarkWarning,
    onTertiary = Color(0xFF3A2200),
    tertiaryContainer = CeramicDarkWarningContainer,
    onTertiaryContainer = CeramicDarkOnWarningContainer,
    error = DarkCrimsonError,
    onError = DarkCrimsonOnError,
    errorContainer = DarkCrimsonErrorContainer,
    onErrorContainer = DarkCrimsonOnErrorContainer,
    background = GoldDarkBackground,
    onBackground = GoldDarkForeground,
    surface = GoldDarkCard,
    onSurface = GoldDarkForeground,
    surfaceVariant = GoldDarkInputRest,
    onSurfaceVariant = GoldDarkMutedForeground,
    outline = GoldDarkOutline,
    outlineVariant = GoldDarkBorder
)

private val RoseLightColorScheme = lightColorScheme(
    primary = RoseLightPrimary,
    onPrimary = RoseLightOnPrimary,
    primaryContainer = RoseLightPrimaryContainer,
    onPrimaryContainer = RoseLightOnPrimaryContainer,
    secondary = RoseLightSecondary,
    onSecondary = RoseLightOnSecondary,
    secondaryContainer = RoseLightSecondary,
    onSecondaryContainer = RoseLightOnSecondary,
    tertiary = CeramicLightWarning,
    onTertiary = Color.White,
    tertiaryContainer = CeramicLightWarningContainer,
    onTertiaryContainer = CeramicLightOnWarningContainer,
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonOnErrorContainer,
    background = RoseLightBackground,
    onBackground = RoseLightForeground,
    surface = RoseLightCard,
    onSurface = RoseLightForeground,
    surfaceVariant = RoseLightInputRest,
    onSurfaceVariant = RoseLightMutedForeground,
    outline = RoseLightOutline,
    outlineVariant = RoseLightBorder
)

private val RoseDarkColorScheme = darkColorScheme(
    primary = RoseDarkPrimary,
    onPrimary = RoseDarkOnPrimary,
    primaryContainer = RoseDarkPrimaryContainer,
    onPrimaryContainer = RoseDarkOnPrimaryContainer,
    secondary = RoseDarkSecondary,
    onSecondary = RoseDarkOnSecondary,
    secondaryContainer = RoseDarkSecondary,
    onSecondaryContainer = RoseDarkOnSecondary,
    tertiary = CeramicDarkWarning,
    onTertiary = Color(0xFF3A2200),
    tertiaryContainer = CeramicDarkWarningContainer,
    onTertiaryContainer = CeramicDarkOnWarningContainer,
    error = DarkCrimsonError,
    onError = DarkCrimsonOnError,
    errorContainer = DarkCrimsonErrorContainer,
    onErrorContainer = DarkCrimsonOnErrorContainer,
    background = RoseDarkBackground,
    onBackground = RoseDarkForeground,
    surface = RoseDarkCard,
    onSurface = RoseDarkForeground,
    surfaceVariant = RoseDarkInputRest,
    onSurfaceVariant = RoseDarkMutedForeground,
    outline = RoseDarkOutline,
    outlineVariant = RoseDarkBorder
)

private val MatchaLightColorScheme = lightColorScheme(
    primary = MatchaLightPrimary,
    onPrimary = MatchaLightOnPrimary,
    primaryContainer = MatchaLightPrimaryContainer,
    onPrimaryContainer = MatchaLightOnPrimaryContainer,
    secondary = MatchaLightSecondary,
    onSecondary = MatchaLightOnSecondary,
    secondaryContainer = MatchaLightSecondary,
    onSecondaryContainer = MatchaLightOnSecondary,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = AmberOnTertiaryContainer,
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonOnErrorContainer,
    background = MatchaLightBackground,
    onBackground = MatchaLightForeground,
    surface = MatchaLightCard,
    onSurface = MatchaLightForeground,
    surfaceVariant = MatchaLightInputRest,
    onSurfaceVariant = MatchaLightMutedForeground,
    outline = MatchaLightOutline,
    outlineVariant = MatchaLightBorder
)

private val MatchaDarkColorScheme = darkColorScheme(
    primary = MatchaDarkPrimary,
    onPrimary = MatchaDarkOnPrimary,
    primaryContainer = MatchaDarkPrimaryContainer,
    onPrimaryContainer = MatchaDarkOnPrimaryContainer,
    secondary = MatchaDarkSecondary,
    onSecondary = MatchaDarkOnSecondary,
    secondaryContainer = MatchaDarkSecondary,
    onSecondaryContainer = MatchaDarkOnSecondary,
    tertiary = DarkAmberTertiary,
    onTertiary = DarkAmberOnTertiary,
    tertiaryContainer = DarkAmberTertiaryContainer,
    onTertiaryContainer = DarkAmberOnTertiaryContainer,
    error = DarkCrimsonError,
    onError = DarkCrimsonOnError,
    errorContainer = DarkCrimsonErrorContainer,
    onErrorContainer = DarkCrimsonOnErrorContainer,
    background = MatchaDarkBackground,
    onBackground = MatchaDarkForeground,
    surface = MatchaDarkCard,
    onSurface = MatchaDarkForeground,
    surfaceVariant = MatchaDarkInputRest,
    onSurfaceVariant = MatchaDarkMutedForeground,
    outline = MatchaDarkOutline,
    outlineVariant = MatchaDarkBorder
)

private val PlumLightColorScheme = lightColorScheme(
    primary = PlumLightPrimary,
    onPrimary = PlumLightOnPrimary,
    primaryContainer = PlumLightPrimaryContainer,
    onPrimaryContainer = PlumLightOnPrimaryContainer,
    secondary = PlumLightSecondary,
    onSecondary = PlumLightOnSecondary,
    secondaryContainer = PlumLightSecondary,
    onSecondaryContainer = PlumLightOnSecondary,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = AmberOnTertiaryContainer,
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonOnErrorContainer,
    background = PlumLightBackground,
    onBackground = PlumLightForeground,
    surface = PlumLightCard,
    onSurface = PlumLightForeground,
    surfaceVariant = PlumLightInputRest,
    onSurfaceVariant = PlumLightMutedForeground,
    outline = PlumLightOutline,
    outlineVariant = PlumLightBorder
)

private val PlumDarkColorScheme = darkColorScheme(
    primary = PlumDarkPrimary,
    onPrimary = PlumDarkOnPrimary,
    primaryContainer = PlumDarkPrimaryContainer,
    onPrimaryContainer = PlumDarkOnPrimaryContainer,
    secondary = PlumDarkSecondary,
    onSecondary = PlumDarkOnSecondary,
    secondaryContainer = PlumDarkSecondary,
    onSecondaryContainer = PlumDarkOnSecondary,
    tertiary = DarkAmberTertiary,
    onTertiary = DarkAmberOnTertiary,
    tertiaryContainer = DarkAmberTertiaryContainer,
    onTertiaryContainer = DarkAmberOnTertiaryContainer,
    error = DarkCrimsonError,
    onError = DarkCrimsonOnError,
    errorContainer = DarkCrimsonErrorContainer,
    onErrorContainer = DarkCrimsonOnErrorContainer,
    background = PlumDarkBackground,
    onBackground = PlumDarkForeground,
    surface = PlumDarkCard,
    onSurface = PlumDarkForeground,
    surfaceVariant = PlumDarkInputRest,
    onSurfaceVariant = PlumDarkMutedForeground,
    outline = PlumDarkOutline,
    outlineVariant = PlumDarkBorder
)

val RetailCoreShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/** Unified corner radius tokens for the NexusPOS design system. */
object NexusRadius {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val dock = 28.dp
    val pill = 50.dp
}

/** Unified spacing scale tokens (4.dp grid) for consistent rhythm across screens. */
object NexusSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Unified subtle elevation tokens tuned for crisp performance on mid/low-tier POS hardware. */
object NexusElevation {
    val flat = 0.dp
    val card = 1.dp
    val raised = 3.dp
    val overlay = 8.dp
    val dock = 10.dp
}

fun colorSchemeFor(
    darkTheme: Boolean,
    palette: ThemePalette,
    oledDark: Boolean = false
): ColorScheme {
    val base = when (palette) {
        ThemePalette.WARM_CERAMIC -> if (darkTheme) CeramicDarkColorScheme else CeramicLightColorScheme
        ThemePalette.INDIGO_SLATE -> if (darkTheme) IndigoDarkColorScheme else IndigoLightColorScheme
        ThemePalette.EMERALD_COMMERCE -> if (darkTheme) EmeraldDarkColorScheme else EmeraldLightColorScheme
        ThemePalette.OCEAN_COBALT -> if (darkTheme) OceanDarkColorScheme else OceanLightColorScheme
        ThemePalette.SUNSET_TERRACOTTA -> if (darkTheme) TerraDarkColorScheme else TerraLightColorScheme
        ThemePalette.MIDNIGHT_GOLD -> if (darkTheme) GoldDarkColorScheme else GoldLightColorScheme
        ThemePalette.SAKURA_ROSE -> if (darkTheme) RoseDarkColorScheme else RoseLightColorScheme
        ThemePalette.MATCHA_SAGE -> if (darkTheme) MatchaDarkColorScheme else MatchaLightColorScheme
        ThemePalette.CYBER_PLUM -> if (darkTheme) PlumDarkColorScheme else PlumLightColorScheme
    }
    if (!darkTheme || !oledDark) return base
    return base.copy(
        background = Color.Black,
        surface = lerp(base.surface, Color.Black, 0.50f),
        surfaceVariant = lerp(base.surfaceVariant, Color.Black, 0.45f),
        outlineVariant = lerp(base.outlineVariant, Color.Black, 0.42f)
    )
}

fun semanticColorsFor(
    darkTheme: Boolean,
    palette: ThemePalette,
    oledDark: Boolean = false
): NexusSemanticColors {
    val base = when (palette) {
        ThemePalette.WARM_CERAMIC -> if (darkTheme) CeramicDarkSemantic else CeramicLightSemantic
        ThemePalette.INDIGO_SLATE -> if (darkTheme) IndigoDarkSemantic else IndigoLightSemantic
        ThemePalette.EMERALD_COMMERCE -> if (darkTheme) EmeraldDarkSemantic else EmeraldLightSemantic
        ThemePalette.OCEAN_COBALT -> if (darkTheme) OceanDarkSemantic else OceanLightSemantic
        ThemePalette.SUNSET_TERRACOTTA -> if (darkTheme) TerraDarkSemantic else TerraLightSemantic
        ThemePalette.MIDNIGHT_GOLD -> if (darkTheme) GoldDarkSemantic else GoldLightSemantic
        ThemePalette.SAKURA_ROSE -> if (darkTheme) RoseDarkSemantic else RoseLightSemantic
        ThemePalette.MATCHA_SAGE -> if (darkTheme) MatchaDarkSemantic else MatchaLightSemantic
        ThemePalette.CYBER_PLUM -> if (darkTheme) PlumDarkSemantic else PlumLightSemantic
    }
    if (!darkTheme || !oledDark) return base
    return base.copy(
        borderSubtle = lerp(base.borderSubtle, Color.Black, 0.42f),
        cardElevated = lerp(base.cardElevated, Color.Black, 0.48f),
        inputResting = lerp(base.inputResting, Color.Black, 0.48f),
        inputFocused = lerp(base.inputFocused, Color.Black, 0.52f),
        dockBackground = lerp(base.dockBackground, Color.Black, 0.55f),
        dockActivePill = lerp(base.dockActivePill, Color.Black, 0.40f)
    )
}

@Composable
fun RetailCoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.WARM_CERAMIC,
    oledDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = remember(darkTheme, palette, oledDark) {
        colorSchemeFor(darkTheme = darkTheme, palette = palette, oledDark = oledDark)
    }
    val semantics = remember(darkTheme, palette, oledDark) {
        semanticColorsFor(darkTheme = darkTheme, palette = palette, oledDark = oledDark)
    }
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
