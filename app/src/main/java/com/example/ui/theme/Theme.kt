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
import com.example.core.datastore.UiStylePreset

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
    val paperDivider: Color = ThermalPaperDivider,
    // ezBookkeeping x Monekin semantic money & tonal surface tokens
    val income: Color = success,
    val onIncome: Color = onSuccess,
    val incomeContainer: Color = successContainer,
    val onIncomeContainer: Color = onSuccessContainer,
    val expense: Color = EbkExpenseLight,
    val onExpense: Color = EbkOnExpenseLight,
    val expenseContainer: Color = EbkExpenseContainerLight,
    val onExpenseContainer: Color = EbkOnExpenseContainerLight,
    val neutral: Color = EbkNeutralLight,
    val onNeutral: Color = EbkOnNeutralLight,
    val neutralContainer: Color = EbkNeutralContainerLight,
    val onNeutralContainer: Color = EbkOnNeutralContainerLight,
    val tonalSurface: Color = EbkTonalLight
)

private val EbkLightSemantic = NexusSemanticColors(
    success = EbkIncomeLight,
    onSuccess = EbkOnIncomeLight,
    successContainer = EbkIncomeContainerLight,
    onSuccessContainer = EbkOnIncomeContainerLight,
    warning = EbkWarningLight,
    onWarning = EbkOnWarningLight,
    warningContainer = EbkWarningContainerLight,
    onWarningContainer = EbkOnWarningContainerLight,
    borderSubtle = EbkDividerLight,
    cardElevated = EbkCardLight,
    inputResting = EbkInputLight,
    inputFocused = EbkCardLight,
    dockBackground = EbkDockBgLight,
    dockActivePill = EbkDockActivePillLight,
    income = EbkIncomeLight,
    onIncome = EbkOnIncomeLight,
    incomeContainer = EbkIncomeContainerLight,
    onIncomeContainer = EbkOnIncomeContainerLight,
    expense = EbkExpenseLight,
    onExpense = EbkOnExpenseLight,
    expenseContainer = EbkExpenseContainerLight,
    onExpenseContainer = EbkOnExpenseContainerLight,
    neutral = EbkNeutralLight,
    onNeutral = EbkOnNeutralLight,
    neutralContainer = EbkNeutralContainerLight,
    onNeutralContainer = EbkOnNeutralContainerLight,
    tonalSurface = EbkTonalLight
)

private val EbkDarkSemantic = NexusSemanticColors(
    success = EbkIncomeDark,
    onSuccess = EbkOnIncomeDark,
    successContainer = EbkIncomeContainerDark,
    onSuccessContainer = EbkOnIncomeContainerDark,
    warning = EbkWarningDark,
    onWarning = EbkOnWarningDark,
    warningContainer = EbkWarningContainerDark,
    onWarningContainer = EbkOnWarningContainerDark,
    borderSubtle = EbkDividerDark,
    cardElevated = EbkCardElevatedDark,
    inputResting = EbkInputDark,
    inputFocused = EbkCardDark,
    dockBackground = EbkDockBgDark,
    dockActivePill = EbkDockActivePillDark,
    income = EbkIncomeDark,
    onIncome = EbkOnIncomeDark,
    incomeContainer = EbkIncomeContainerDark,
    onIncomeContainer = EbkOnIncomeContainerDark,
    expense = EbkExpenseDark,
    onExpense = EbkOnExpenseDark,
    expenseContainer = EbkExpenseContainerDark,
    onExpenseContainer = EbkOnExpenseContainerDark,
    neutral = EbkNeutralDark,
    onNeutral = EbkOnNeutralDark,
    neutralContainer = EbkNeutralContainerDark,
    onNeutralContainer = EbkOnNeutralContainerDark,
    tonalSurface = EbkTonalDark
)

val LocalNexusSemanticColors = staticCompositionLocalOf { EbkLightSemantic }
val LocalNexusThemePalette = staticCompositionLocalOf { ThemePalette.WARM_CERAMIC }

private val EbkLightColorScheme = lightColorScheme(
    primary = EbkPrimaryLight,
    onPrimary = EbkOnPrimaryLight,
    primaryContainer = EbkPrimaryContainerLight,
    onPrimaryContainer = EbkOnPrimaryContainerLight,
    secondary = EbkSecondaryLight,
    onSecondary = EbkOnSecondaryLight,
    secondaryContainer = EbkSecondaryContainerLight,
    onSecondaryContainer = EbkOnSecondaryContainerLight,
    tertiary = EbkWarningLight,
    onTertiary = EbkOnWarningLight,
    tertiaryContainer = EbkWarningContainerLight,
    onTertiaryContainer = EbkOnWarningContainerLight,
    error = EbkExpenseLight,
    onError = EbkOnExpenseLight,
    errorContainer = EbkExpenseContainerLight,
    onErrorContainer = EbkOnExpenseContainerLight,
    background = EbkCanvasLight,
    onBackground = EbkInkLight,
    surface = EbkCardLight,
    onSurface = EbkInkLight,
    surfaceVariant = EbkTonalLight,
    onSurfaceVariant = EbkMutedInkLight,
    surfaceTint = EbkPrimaryLight,
    inverseSurface = Color(0xFF1E293B),
    inverseOnSurface = Color(0xFFE8EDF3),
    inversePrimary = EbkPrimaryDark,
    outline = EbkOutlineLight,
    outlineVariant = EbkDividerLight,
    surfaceDim = Color(0xFFD8DFEA),
    surfaceBright = EbkCardLight,
    surfaceContainerLowest = EbkCardLight,
    surfaceContainerLow = Color(0xFFE9EDF4),
    surfaceContainer = EbkTonalLight,
    surfaceContainerHigh = Color(0xFFD9E0EB),
    surfaceContainerHighest = Color(0xFFD2DAE6)
)

private val EbkDarkColorScheme = darkColorScheme(
    primary = EbkPrimaryDark,
    onPrimary = EbkOnPrimaryDark,
    primaryContainer = EbkPrimaryContainerDark,
    onPrimaryContainer = EbkOnPrimaryContainerDark,
    secondary = EbkSecondaryDark,
    onSecondary = EbkOnSecondaryDark,
    secondaryContainer = EbkSecondaryContainerDark,
    onSecondaryContainer = EbkOnSecondaryContainerDark,
    tertiary = EbkWarningDark,
    onTertiary = EbkOnWarningDark,
    tertiaryContainer = EbkWarningContainerDark,
    onTertiaryContainer = EbkOnWarningContainerDark,
    error = EbkExpenseDark,
    onError = EbkOnExpenseDark,
    errorContainer = EbkExpenseContainerDark,
    onErrorContainer = EbkOnExpenseContainerDark,
    background = EbkCanvasDark,
    onBackground = EbkInkDark,
    surface = EbkCardDark,
    onSurface = EbkInkDark,
    surfaceVariant = EbkTonalDark,
    onSurfaceVariant = EbkMutedInkDark,
    surfaceTint = EbkPrimaryDark,
    inverseSurface = Color(0xFFEDF1F7),
    inverseOnSurface = Color(0xFF171D27),
    inversePrimary = EbkPrimaryLight,
    outline = EbkOutlineDark,
    outlineVariant = EbkDividerDark,
    surfaceDim = Color(0xFF0A0D12),
    surfaceBright = Color(0xFF2B3547),
    surfaceContainerLowest = Color(0xFF0A0D12),
    surfaceContainerLow = Color(0xFF131820),
    surfaceContainer = Color(0xFF1B222E),
    surfaceContainerHigh = EbkTonalDark,
    surfaceContainerHighest = Color(0xFF273142)
)

val RetailCoreShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

/** Unified corner radius tokens balancing crisp structure and modern M3 softness. */
object NexusRadius {
    val xs = 8.dp
    val sm = 10.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val dock = 24.dp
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

/** Unified subtle elevation tokens: borderless tonal cards with soft ambient lift. */
object NexusElevation {
    val flat = 0.dp
    val card = 1.dp
    val raised = 3.dp
    val overlay = 8.dp
    val dock = 10.dp
}

/**
 * Returns the Light or Dark Material 3 color scheme for the selected [palette], [oledDark], and [uiStyle].
 */
fun colorSchemeFor(
    darkTheme: Boolean,
    palette: ThemePalette = ThemePalette.WARM_CERAMIC,
    oledDark: Boolean = false,
    uiStyle: UiStylePreset = UiStylePreset.SOFT_BORDERLESS
): ColorScheme = buildPaletteColorScheme(
    darkTheme = darkTheme,
    palette = palette,
    oledDark = oledDark,
    uiStyle = uiStyle
)

/**
 * Returns semantic money/surface tokens for the selected [palette], [oledDark], and [uiStyle].
 */
fun semanticColorsFor(
    darkTheme: Boolean,
    palette: ThemePalette = ThemePalette.WARM_CERAMIC,
    oledDark: Boolean = false,
    uiStyle: UiStylePreset = UiStylePreset.SOFT_BORDERLESS
): NexusSemanticColors = buildPaletteSemanticColors(
    darkTheme = darkTheme,
    palette = palette,
    oledDark = oledDark,
    uiStyle = uiStyle
)

@Composable
fun RetailCoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.WARM_CERAMIC,
    oledDark: Boolean = false,
    uiStyle: UiStylePreset = UiStylePreset.SOFT_BORDERLESS,
    content: @Composable () -> Unit
) {
    val styleTokens = remember(uiStyle) { styleTokensFor(uiStyle) }
    val colorScheme = remember(darkTheme, palette, oledDark, uiStyle) {
        colorSchemeFor(darkTheme = darkTheme, palette = palette, oledDark = oledDark, uiStyle = uiStyle)
    }
    val semantics = remember(darkTheme, palette, oledDark, uiStyle) {
        semanticColorsFor(darkTheme = darkTheme, palette = palette, oledDark = oledDark, uiStyle = uiStyle)
    }
    CompositionLocalProvider(
        LocalNexusSemanticColors provides semantics,
        LocalNexusThemePalette provides palette,
        LocalNexusStyleTokens provides styleTokens
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RetailCoreTypography,
            shapes = styleTokens.shapes,
            content = content
        )
    }
}

/**
 * Derives a high-contrast two-stop hero card gradient from the active palette's primary color
 * so hero cards on Home, Loyalty, and Finance adapt instantaneously to all 12 themes.
 */
fun adaptiveHeroGradient(primary: Color, isDark: Boolean): List<Color> {
    return if (isDark) {
        val deepAnchor = Color(0xFF0C1017)
        listOf(
            lerp(primary, deepAnchor, 0.58f),
            lerp(primary, deepAnchor, 0.78f)
        )
    } else {
        listOf(
            lerp(primary, Color.Black, 0.22f),
            primary
        )
    }
}

