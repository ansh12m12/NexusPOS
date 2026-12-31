package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.datastore.ThemePalette
import com.example.core.datastore.UiStylePreset

@Immutable
data class NexusStyleTokens(
    val preset: UiStylePreset,
    val cornerXs: Dp,
    val cornerSm: Dp,
    val cornerMd: Dp,
    val cornerLg: Dp,
    val cornerXl: Dp,
    val dockCorner: Dp,
    val cardElevation: Dp,
    val raisedElevation: Dp,
    val dockElevation: Dp,
    val cardPadding: Dp,
    val canvasTintStrength: Float,
    val shapes: Shapes
)

fun styleTokensFor(preset: UiStylePreset): NexusStyleTokens = when (preset) {
    UiStylePreset.SOFT_BORDERLESS -> NexusStyleTokens(
        preset = preset,
        cornerXs = 8.dp,
        cornerSm = 10.dp,
        cornerMd = 12.dp,
        cornerLg = 16.dp,
        cornerXl = 20.dp,
        dockCorner = 24.dp,
        cardElevation = 1.dp,
        raisedElevation = 3.dp,
        dockElevation = 12.dp,
        cardPadding = 16.dp,
        canvasTintStrength = 0f,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(16.dp),
            extraLarge = RoundedCornerShape(22.dp)
        )
    )
    UiStylePreset.AIRY_ELEVATED -> NexusStyleTokens(
        preset = preset,
        cornerXs = 10.dp,
        cornerSm = 14.dp,
        cornerMd = 18.dp,
        cornerLg = 22.dp,
        cornerXl = 26.dp,
        dockCorner = 30.dp,
        cardElevation = 4.dp,
        raisedElevation = 7.dp,
        dockElevation = 18.dp,
        cardPadding = 18.dp,
        canvasTintStrength = 0.03f,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp)
        )
    )
    UiStylePreset.CRISP_TONAL -> NexusStyleTokens(
        preset = preset,
        cornerXs = 4.dp,
        cornerSm = 6.dp,
        cornerMd = 8.dp,
        cornerLg = 10.dp,
        cornerXl = 12.dp,
        dockCorner = 14.dp,
        cardElevation = 0.dp,
        raisedElevation = 1.dp,
        dockElevation = 6.dp,
        cardPadding = 14.dp,
        canvasTintStrength = 0.06f,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(4.dp),
            small = RoundedCornerShape(6.dp),
            medium = RoundedCornerShape(8.dp),
            large = RoundedCornerShape(10.dp),
            extraLarge = RoundedCornerShape(14.dp)
        )
    )
    UiStylePreset.PAPER_CRAFT -> NexusStyleTokens(
        preset = preset,
        cornerXs = 6.dp,
        cornerSm = 8.dp,
        cornerMd = 10.dp,
        cornerLg = 12.dp,
        cornerXl = 16.dp,
        dockCorner = 20.dp,
        cardElevation = 2.dp,
        raisedElevation = 4.dp,
        dockElevation = 10.dp,
        cardPadding = 16.dp,
        canvasTintStrength = 0.12f,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp),
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(10.dp),
            large = RoundedCornerShape(12.dp),
            extraLarge = RoundedCornerShape(18.dp)
        )
    )
}

val LocalNexusStyleTokens = staticCompositionLocalOf { styleTokensFor(UiStylePreset.SOFT_BORDERLESS) }

@Immutable
private data class NeutralRamp(
    val lightInk: Color,
    val lightMutedInk: Color,
    val lightOutline: Color,
    val lightInverseSurface: Color,
    val lightInverseOnSurface: Color,
    val darkInk: Color,
    val darkMutedInk: Color,
    val darkOutline: Color,
    val darkInverseSurface: Color,
    val darkInverseOnSurface: Color
)

private fun neutralRampFor(palette: ThemePalette): NeutralRamp = when (palette) {
    ThemePalette.SUNSET_TERRACOTTA,
    ThemePalette.MIDNIGHT_GOLD,
    ThemePalette.WARM_PAPER -> NeutralRamp(
        lightInk = Color(0xFF1F1915),
        lightMutedInk = Color(0xFF564A41),
        lightOutline = Color(0xFFBFB1A5),
        lightInverseSurface = Color(0xFF2B231E),
        lightInverseOnSurface = Color(0xFFF0EAE3),
        darkInk = Color(0xFFF2ECE6),
        darkMutedInk = Color(0xFFB3A599),
        darkOutline = Color(0xFF564B42),
        darkInverseSurface = Color(0xFFF2ECE6),
        darkInverseOnSurface = Color(0xFF1F1915)
    )
    ThemePalette.EMERALD_COMMERCE,
    ThemePalette.MATCHA_SAGE,
    ThemePalette.NORDIC_MIST -> NeutralRamp(
        lightInk = Color(0xFF121F1C),
        lightMutedInk = Color(0xFF42544F),
        lightOutline = Color(0xFFAEBFB9),
        lightInverseSurface = Color(0xFF1B2B27),
        lightInverseOnSurface = Color(0xFFE5EFEC),
        darkInk = Color(0xFFEAF2F0),
        darkMutedInk = Color(0xFF9AB0A9),
        darkOutline = Color(0xFF3F524C),
        darkInverseSurface = Color(0xFFEAF2F0),
        darkInverseOnSurface = Color(0xFF121F1C)
    )
    ThemePalette.SAKURA_ROSE,
    ThemePalette.CYBER_PLUM -> NeutralRamp(
        lightInk = Color(0xFF1E1621),
        lightMutedInk = Color(0xFF544759),
        lightOutline = Color(0xFFBFB2C3),
        lightInverseSurface = Color(0xFF2A202E),
        lightInverseOnSurface = Color(0xFFEEE7F1),
        darkInk = Color(0xFFF2ECF5),
        darkMutedInk = Color(0xFFB2A3B8),
        darkOutline = Color(0xFF534659),
        darkInverseSurface = Color(0xFFF2ECF5),
        darkInverseOnSurface = Color(0xFF1E1621)
    )
    ThemePalette.WARM_CERAMIC,
    ThemePalette.INDIGO_SLATE,
    ThemePalette.OCEAN_COBALT,
    ThemePalette.OBSIDIAN_LAB -> NeutralRamp(
        lightInk = Color(0xFF101828),
        lightMutedInk = Color(0xFF475569),
        lightOutline = Color(0xFFB3C0D1),
        lightInverseSurface = Color(0xFF1E293B),
        lightInverseOnSurface = Color(0xFFE8EDF3),
        darkInk = Color(0xFFEDF1F7),
        darkMutedInk = Color(0xFF9AA7B8),
        darkOutline = Color(0xFF424E63),
        darkInverseSurface = Color(0xFFEDF1F7),
        darkInverseOnSurface = Color(0xFF171D27)
    )
}

@Immutable
private data class PaletteAccentSpec(
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val lightSecondary: Color,
    val lightOnSecondary: Color,
    val lightSecondaryContainer: Color,
    val lightOnSecondaryContainer: Color,
    val lightTertiary: Color,
    val lightOnTertiary: Color,
    val lightTertiaryContainer: Color,
    val lightOnTertiaryContainer: Color,
    val lightCanvas: Color,
    val lightCard: Color,
    val lightTonal: Color,
    val lightDivider: Color,
    val lightDockPill: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkSecondary: Color,
    val darkOnSecondary: Color,
    val darkSecondaryContainer: Color,
    val darkOnSecondaryContainer: Color,
    val darkTertiary: Color,
    val darkOnTertiary: Color,
    val darkTertiaryContainer: Color,
    val darkOnTertiaryContainer: Color,
    val darkCanvas: Color,
    val darkCard: Color,
    val darkTonal: Color,
    val darkDivider: Color,
    val darkDockPill: Color
)

private fun paletteSpec(palette: ThemePalette): PaletteAccentSpec = when (palette) {
    ThemePalette.WARM_CERAMIC -> PaletteAccentSpec(
        lightPrimary = Color(0xFF1E56D9), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFD8E4FA), lightOnPrimaryContainer = Color(0xFF123278),
        lightSecondary = Color(0xFF475569), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFDCE3EE), lightOnSecondaryContainer = Color(0xFF1E293B),
        lightTertiary = Color(0xFF0F766E), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFD1EAE7), lightOnTertiaryContainer = Color(0xFF0D4742),
        lightCanvas = Color(0xFFE4E9F0), lightCard = Color(0xFFF0F3F8),
        lightTonal = Color(0xFFD9E0EB), lightDivider = Color(0xFFCAD3E0), lightDockPill = Color(0xFFD6E3FA),
        darkPrimary = Color(0xFF78A9FA), darkOnPrimary = Color(0xFF081F44),
        darkPrimaryContainer = Color(0xFF1A2F52), darkOnPrimaryContainer = Color(0xFFD8E7FE),
        darkSecondary = Color(0xFF9AA8BC), darkOnSecondary = Color(0xFF1A2332),
        darkSecondaryContainer = Color(0xFF232C3C), darkOnSecondaryContainer = Color(0xFFDDE4EE),
        darkTertiary = Color(0xFF69CBC0), darkOnTertiary = Color(0xFF06322E),
        darkTertiaryContainer = Color(0xFF163634), darkOnTertiaryContainer = Color(0xFFC7F3ED),
        darkCanvas = Color(0xFF0F131A), darkCard = Color(0xFF171D27),
        darkTonal = Color(0xFF212937), darkDivider = Color(0xFF2B3445), darkDockPill = Color(0xFF1F3659)
    )
    ThemePalette.INDIGO_SLATE -> PaletteAccentSpec(
        lightPrimary = Color(0xFF4338CA), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFDDE1FA), lightOnPrimaryContainer = Color(0xFF28217A),
        lightSecondary = Color(0xFF4B556B), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFDBDFEE), lightOnSecondaryContainer = Color(0xFF1E2438),
        lightTertiary = Color(0xFF0E7490), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFD2E8EF), lightOnTertiaryContainer = Color(0xFF0B4456),
        lightCanvas = Color(0xFFE3E6F0), lightCard = Color(0xFFEFF1F7),
        lightTonal = Color(0xFFD8DCEB), lightDivider = Color(0xFFC8CEE0), lightDockPill = Color(0xFFD9DEFA),
        darkPrimary = Color(0xFF9AA4F8), darkOnPrimary = Color(0xFF171647),
        darkPrimaryContainer = Color(0xFF262757), darkOnPrimaryContainer = Color(0xFFE1E4FF),
        darkSecondary = Color(0xFFA0A9BE), darkOnSecondary = Color(0xFF1D2233),
        darkSecondaryContainer = Color(0xFF24283B), darkOnSecondaryContainer = Color(0xFFE0E4F0),
        darkTertiary = Color(0xFF6CC8DE), darkOnTertiary = Color(0xFF062F3A),
        darkTertiaryContainer = Color(0xFF16333D), darkOnTertiaryContainer = Color(0xFFCDEFF7),
        darkCanvas = Color(0xFF0F1019), darkCard = Color(0xFF181A27),
        darkTonal = Color(0xFF222536), darkDivider = Color(0xFF2D3146), darkDockPill = Color(0xFF2A2B5E)
    )
    ThemePalette.EMERALD_COMMERCE -> PaletteAccentSpec(
        lightPrimary = Color(0xFF047857), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFD3ECE2), lightOnPrimaryContainer = Color(0xFF064B37),
        lightSecondary = Color(0xFF475B55), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFD7E2DE), lightOnSecondaryContainer = Color(0xFF1C2D28),
        lightTertiary = Color(0xFF1D5E82), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFD2E4EE), lightOnTertiaryContainer = Color(0xFF0D3A52),
        lightCanvas = Color(0xFFE1EAE6), lightCard = Color(0xFFEDF3F0),
        lightTonal = Color(0xFFD5E1DC), lightDivider = Color(0xFFC3D2CC), lightDockPill = Color(0xFFCCE8DC),
        darkPrimary = Color(0xFF5BC9A4), darkOnPrimary = Color(0xFF052B20),
        darkPrimaryContainer = Color(0xFF12362C), darkOnPrimaryContainer = Color(0xFFC9F4E3),
        darkSecondary = Color(0xFF98B0A7), darkOnSecondary = Color(0xFF182722),
        darkSecondaryContainer = Color(0xFF202E29), darkOnSecondaryContainer = Color(0xFFD9E8E3),
        darkTertiary = Color(0xFF72B8DF), darkOnTertiary = Color(0xFF06293D),
        darkTertiaryContainer = Color(0xFF153140), darkOnTertiaryContainer = Color(0xFFCFEAF8),
        darkCanvas = Color(0xFF0D1311), darkCard = Color(0xFF151D1A),
        darkTonal = Color(0xFF1F2A26), darkDivider = Color(0xFF2A3833), darkDockPill = Color(0xFF174035)
    )
    ThemePalette.OCEAN_COBALT -> PaletteAccentSpec(
        lightPrimary = Color(0xFF0369A1), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFD1E6F3), lightOnPrimaryContainer = Color(0xFF093E5C),
        lightSecondary = Color(0xFF475C6E), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFD6E1EA), lightOnSecondaryContainer = Color(0xFF1A2A37),
        lightTertiary = Color(0xFF43519E), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFD9DEF3), lightOnTertiaryContainer = Color(0xFF1F2861),
        lightCanvas = Color(0xFFE0E8F0), lightCard = Color(0xFFEDF2F7),
        lightTonal = Color(0xFFD4DFEA), lightDivider = Color(0xFFC2D0DE), lightDockPill = Color(0xFFCBE2F3),
        darkPrimary = Color(0xFF61BFF0), darkOnPrimary = Color(0xFF062C42),
        darkPrimaryContainer = Color(0xFF14354A), darkOnPrimaryContainer = Color(0xFFD0EEFC),
        darkSecondary = Color(0xFF96AEBF), darkOnSecondary = Color(0xFF172530),
        darkSecondaryContainer = Color(0xFF1E2D38), darkOnSecondaryContainer = Color(0xFFD8E6F0),
        darkTertiary = Color(0xFF9AA7E8), darkOnTertiary = Color(0xFF161E4A),
        darkTertiaryContainer = Color(0xFF22284A), darkOnTertiaryContainer = Color(0xFFDCE2FA),
        darkCanvas = Color(0xFF0C1217), darkCard = Color(0xFF141C23),
        darkTonal = Color(0xFF1E2832), darkDivider = Color(0xFF283542), darkDockPill = Color(0xFF183E56)
    )
    ThemePalette.SUNSET_TERRACOTTA -> PaletteAccentSpec(
        lightPrimary = Color(0xFFB54014), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFF3DDD2), lightOnPrimaryContainer = Color(0xFF6E2408),
        lightSecondary = Color(0xFF6A564C), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFE6DBD4), lightOnSecondaryContainer = Color(0xFF332620),
        lightTertiary = Color(0xFF7B5B20), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFECE1CA), lightOnTertiaryContainer = Color(0xFF47320C),
        lightCanvas = Color(0xFFECE3DC), lightCard = Color(0xFFF5EFEA),
        lightTonal = Color(0xFFE2D7CE), lightDivider = Color(0xFFD2C4B9), lightDockPill = Color(0xFFF1D6C7),
        darkPrimary = Color(0xFFE89B6C), darkOnPrimary = Color(0xFF3B1606),
        darkPrimaryContainer = Color(0xFF45261A), darkOnPrimaryContainer = Color(0xFFFCE4D4),
        darkSecondary = Color(0xFFB8A397), darkOnSecondary = Color(0xFF2D211B),
        darkSecondaryContainer = Color(0xFF2E2520), darkOnSecondaryContainer = Color(0xFFECE0D8),
        darkTertiary = Color(0xFFD9BC7A), darkOnTertiary = Color(0xFF332506),
        darkTertiaryContainer = Color(0xFF362C19), darkOnTertiaryContainer = Color(0xFFF4E6C5),
        darkCanvas = Color(0xFF14110F), darkCard = Color(0xFF1E1916),
        darkTonal = Color(0xFF2A231F), darkDivider = Color(0xFF382F2A), darkDockPill = Color(0xFF4D2B1D)
    )
    ThemePalette.MIDNIGHT_GOLD -> PaletteAccentSpec(
        lightPrimary = Color(0xFF9A5A0A), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFF0E3C6), lightOnPrimaryContainer = Color(0xFF5E3403),
        lightSecondary = Color(0xFF5F5648), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFE3DDD0), lightOnSecondaryContainer = Color(0xFF2C261D),
        lightTertiary = Color(0xFF2F6B60), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFD2E6E0), lightOnTertiaryContainer = Color(0xFF133F37),
        lightCanvas = Color(0xFFECE6DA), lightCard = Color(0xFFF4F0E7),
        lightTonal = Color(0xFFE1DACB), lightDivider = Color(0xFFD0C7B5), lightDockPill = Color(0xFFEEDBB3),
        darkPrimary = Color(0xFFE6BE6A), darkOnPrimary = Color(0xFF362204),
        darkPrimaryContainer = Color(0xFF403217), darkOnPrimaryContainer = Color(0xFFFAF0CE),
        darkSecondary = Color(0xFFB3A896), darkOnSecondary = Color(0xFF29231A),
        darkSecondaryContainer = Color(0xFF2C271F), darkOnSecondaryContainer = Color(0xFFEAE3D6),
        darkTertiary = Color(0xFF72C2B3), darkOnTertiary = Color(0xFF0A3029),
        darkTertiaryContainer = Color(0xFF19332E), darkOnTertiaryContainer = Color(0xFFCDEEE8),
        darkCanvas = Color(0xFF12100D), darkCard = Color(0xFF1B1813),
        darkTonal = Color(0xFF26221B), darkDivider = Color(0xFF342F25), darkDockPill = Color(0xFF473718)
    )
    ThemePalette.SAKURA_ROSE -> PaletteAccentSpec(
        lightPrimary = Color(0xFFAD1D5B), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFF2D7E3), lightOnPrimaryContainer = Color(0xFF6B0E36),
        lightSecondary = Color(0xFF66515D), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFE4D8DF), lightOnSecondaryContainer = Color(0xFF31222A),
        lightTertiary = Color(0xFF6D4C96), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFE2DAF0), lightOnTertiaryContainer = Color(0xFF382257),
        lightCanvas = Color(0xFFECE3E8), lightCard = Color(0xFFF5EEF2),
        lightTonal = Color(0xFFE2D7DD), lightDivider = Color(0xFFD2C3CB), lightDockPill = Color(0xFFF0CDE0),
        darkPrimary = Color(0xFFE88EB8), darkOnPrimary = Color(0xFF410A25),
        darkPrimaryContainer = Color(0xFF452034), darkOnPrimaryContainer = Color(0xFFFCE2EE),
        darkSecondary = Color(0xFFB5A0AC), darkOnSecondary = Color(0xFF2B1F26),
        darkSecondaryContainer = Color(0xFF2C2228), darkOnSecondaryContainer = Color(0xFFEBDEE5),
        darkTertiary = Color(0xFFBA9FE0), darkOnTertiary = Color(0xFF281942),
        darkTertiaryContainer = Color(0xFF2F2442), darkOnTertiaryContainer = Color(0xFFE6DCF7),
        darkCanvas = Color(0xFF130F12), darkCard = Color(0xFF1D171B),
        darkTonal = Color(0xFF292026), darkDivider = Color(0xFF372C33), darkDockPill = Color(0xFF4F223A)
    )
    ThemePalette.MATCHA_SAGE -> PaletteAccentSpec(
        lightPrimary = Color(0xFF3D6122), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFDDE8CD), lightOnPrimaryContainer = Color(0xFF1F340F),
        lightSecondary = Color(0xFF535D4B), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFDCE2D5), lightOnSecondaryContainer = Color(0xFF242B1E),
        lightTertiary = Color(0xFF7D5D28), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFEBE0CC), lightOnTertiaryContainer = Color(0xFF422F10),
        lightCanvas = Color(0xFFE4E9DF), lightCard = Color(0xFFF0F3EC),
        lightTonal = Color(0xFFD8DFD1), lightDivider = Color(0xFFC5CEBB), lightDockPill = Color(0xFFD5E4C2),
        darkPrimary = Color(0xFFA8CC7A), darkOnPrimary = Color(0xFF1D300B),
        darkPrimaryContainer = Color(0xFF2B3A1B), darkOnPrimaryContainer = Color(0xFFE6F4D1),
        darkSecondary = Color(0xFFA3AE9A), darkOnSecondary = Color(0xFF20261B),
        darkSecondaryContainer = Color(0xFF242B20), darkOnSecondaryContainer = Color(0xFFDFE6D8),
        darkTertiary = Color(0xFFD7BC8A), darkOnTertiary = Color(0xFF30230A),
        darkTertiaryContainer = Color(0xFF332B1D), darkOnTertiaryContainer = Color(0xFFF0E4CC),
        darkCanvas = Color(0xFF10130E), darkCard = Color(0xFF191D16),
        darkTonal = Color(0xFF23291F), darkDivider = Color(0xFF30382B), darkDockPill = Color(0xFF334320)
    )
    ThemePalette.CYBER_PLUM -> PaletteAccentSpec(
        lightPrimary = Color(0xFF6D28D9), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFE3D8F8), lightOnPrimaryContainer = Color(0xFF40128B),
        lightSecondary = Color(0xFF5A516B), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFDFD8EA), lightOnSecondaryContainer = Color(0xFF282135),
        lightTertiary = Color(0xFF9F2E6E), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFEFD6E5), lightOnTertiaryContainer = Color(0xFF57123B),
        lightCanvas = Color(0xFFE6E2EE), lightCard = Color(0xFFF1EEF6),
        lightTonal = Color(0xFFDBD4E6), lightDivider = Color(0xFFC9C0D8), lightDockPill = Color(0xFFDCCDFB),
        darkPrimary = Color(0xFFC198F5), darkOnPrimary = Color(0xFF290C52),
        darkPrimaryContainer = Color(0xFF362254), darkOnPrimaryContainer = Color(0xFFECE0FE),
        darkSecondary = Color(0xFFABA0BE), darkOnSecondary = Color(0xFF241E30),
        darkSecondaryContainer = Color(0xFF272233), darkOnSecondaryContainer = Color(0xFFE5DEF0),
        darkTertiary = Color(0xFFE08DBB), darkOnTertiary = Color(0xFF3F0C2A),
        darkTertiaryContainer = Color(0xFF3D2134), darkOnTertiaryContainer = Color(0xFFF7DCEC),
        darkCanvas = Color(0xFF110F16), darkCard = Color(0xFF1A1622),
        darkTonal = Color(0xFF252031), darkDivider = Color(0xFF332C42), darkDockPill = Color(0xFF412866)
    )
    ThemePalette.OBSIDIAN_LAB -> PaletteAccentSpec(
        lightPrimary = Color(0xFF111827), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFD6DCE5), lightOnPrimaryContainer = Color(0xFF111827),
        lightSecondary = Color(0xFF4B5563), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFD9DEE6), lightOnSecondaryContainer = Color(0xFF1F2937),
        lightTertiary = Color(0xFF0369A1), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFD1E5F2), lightOnTertiaryContainer = Color(0xFF0A3D5C),
        lightCanvas = Color(0xFFE2E6EC), lightCard = Color(0xFFEEEFF3),
        lightTonal = Color(0xFFD6DBE3), lightDivider = Color(0xFFC4CBD5), lightDockPill = Color(0xFFD0D7E2),
        darkPrimary = Color(0xFF93C5E8), darkOnPrimary = Color(0xFF0A2438),
        darkPrimaryContainer = Color(0xFF1E2D3A), darkOnPrimaryContainer = Color(0xFFDDEEFB),
        darkSecondary = Color(0xFF9EA9B8), darkOnSecondary = Color(0xFF1B222D),
        darkSecondaryContainer = Color(0xFF212833), darkOnSecondaryContainer = Color(0xFFDCE2EB),
        darkTertiary = Color(0xFF6CC4BA), darkOnTertiary = Color(0xFF082E2A),
        darkTertiaryContainer = Color(0xFF18312F), darkOnTertiaryContainer = Color(0xFFCDEEE9),
        darkCanvas = Color(0xFF0B0E14), darkCard = Color(0xFF141821),
        darkTonal = Color(0xFF1D2330), darkDivider = Color(0xFF293142), darkDockPill = Color(0xFF1E3245)
    )
    ThemePalette.WARM_PAPER -> PaletteAccentSpec(
        lightPrimary = Color(0xFF684A36), lightOnPrimary = Color(0xFFFAF6F1),
        lightPrimaryContainer = Color(0xFFE4D5C5), lightOnPrimaryContainer = Color(0xFF392518),
        lightSecondary = Color(0xFF62564A), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFE1D8CC), lightOnSecondaryContainer = Color(0xFF2D251E),
        lightTertiary = Color(0xFF476348), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFD6E2D5), lightOnTertiaryContainer = Color(0xFF203321),
        lightCanvas = Color(0xFFE9E2D7), lightCard = Color(0xFFF3EDE3),
        lightTonal = Color(0xFFDED6C8), lightDivider = Color(0xFFCDC2B2), lightDockPill = Color(0xFFE2D3C0),
        darkPrimary = Color(0xFFD3B498), darkOnPrimary = Color(0xFF2D1E13),
        darkPrimaryContainer = Color(0xFF3C2F24), darkOnPrimaryContainer = Color(0xFFF3E4D5),
        darkSecondary = Color(0xFFB3A698), darkOnSecondary = Color(0xFF28211B),
        darkSecondaryContainer = Color(0xFF2B251F), darkOnSecondaryContainer = Color(0xFFE9E0D6),
        darkTertiary = Color(0xFF96B898), darkOnTertiary = Color(0xFF1A2D1C),
        darkTertiaryContainer = Color(0xFF243025), darkOnTertiaryContainer = Color(0xFFDCEADC),
        darkCanvas = Color(0xFF13110E), darkCard = Color(0xFF1D1A15),
        darkTonal = Color(0xFF28241D), darkDivider = Color(0xFF363027), darkDockPill = Color(0xFF453528)
    )
    ThemePalette.NORDIC_MIST -> PaletteAccentSpec(
        lightPrimary = Color(0xFF0F6B66), lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFCEE7E4), lightOnPrimaryContainer = Color(0xFF0D4744),
        lightSecondary = Color(0xFF495E60), lightOnSecondary = Color.White,
        lightSecondaryContainer = Color(0xFFD4E2E2), lightOnSecondaryContainer = Color(0xFF1B2B2D),
        lightTertiary = Color(0xFF365E8A), lightOnTertiary = Color.White,
        lightTertiaryContainer = Color(0xFFD4E2EE), lightOnTertiaryContainer = Color(0xFF163554),
        lightCanvas = Color(0xFFDFE9E9), lightCard = Color(0xFFECF3F3),
        lightTonal = Color(0xFFD2E0E0), lightDivider = Color(0xFFBFD0D0), lightDockPill = Color(0xFFC4E4E1),
        darkPrimary = Color(0xFF6ACDC0), darkOnPrimary = Color(0xFF062D2A),
        darkPrimaryContainer = Color(0xFF153835), darkOnPrimaryContainer = Color(0xFFC9F2EC),
        darkSecondary = Color(0xFF97AFB1), darkOnSecondary = Color(0xFF182527),
        darkSecondaryContainer = Color(0xFF1F2C2E), darkOnSecondaryContainer = Color(0xFFD8E6E7),
        darkTertiary = Color(0xFF83B1DE), darkOnTertiary = Color(0xFF0C2742),
        darkTertiaryContainer = Color(0xFF1A2E42), darkOnTertiaryContainer = Color(0xFFD2E5F7),
        darkCanvas = Color(0xFF0C1213), darkCard = Color(0xFF141D1E),
        darkTonal = Color(0xFF1D292A), darkDivider = Color(0xFF283638), darkDockPill = Color(0xFF19423F)
    )
}

internal fun buildPaletteColorScheme(
    darkTheme: Boolean,
    palette: ThemePalette,
    oledDark: Boolean,
    uiStyle: UiStylePreset = UiStylePreset.SOFT_BORDERLESS
): ColorScheme {
    val s = paletteSpec(palette)
    val n = neutralRampFor(palette)
    val styleTokens = styleTokensFor(uiStyle)
    val base = if (darkTheme) {
        val lowest = lerp(s.darkCanvas, Color(0xFF040608), 0.48f)
        val low = lerp(s.darkCanvas, s.darkCard, 0.50f)
        val container = lerp(s.darkCard, s.darkTonal, 0.35f)
        val highest = lerp(s.darkTonal, Color.White, 0.06f)
        darkColorScheme(
            primary = s.darkPrimary,
            onPrimary = s.darkOnPrimary,
            primaryContainer = s.darkPrimaryContainer,
            onPrimaryContainer = s.darkOnPrimaryContainer,
            secondary = s.darkSecondary,
            onSecondary = s.darkOnSecondary,
            secondaryContainer = s.darkSecondaryContainer,
            onSecondaryContainer = s.darkOnSecondaryContainer,
            tertiary = s.darkTertiary,
            onTertiary = s.darkOnTertiary,
            tertiaryContainer = s.darkTertiaryContainer,
            onTertiaryContainer = s.darkOnTertiaryContainer,
            error = EbkExpenseDark,
            onError = EbkOnExpenseDark,
            errorContainer = EbkExpenseContainerDark,
            onErrorContainer = EbkOnExpenseContainerDark,
            background = s.darkCanvas,
            onBackground = n.darkInk,
            surface = s.darkCard,
            onSurface = n.darkInk,
            surfaceVariant = s.darkTonal,
            onSurfaceVariant = n.darkMutedInk,
            surfaceTint = s.darkPrimary,
            inverseSurface = n.darkInverseSurface,
            inverseOnSurface = n.darkInverseOnSurface,
            inversePrimary = s.lightPrimary,
            outline = n.darkOutline,
            outlineVariant = s.darkDivider,
            surfaceDim = lowest,
            surfaceBright = lerp(s.darkTonal, Color.White, 0.12f),
            surfaceContainerLowest = lowest,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = s.darkTonal,
            surfaceContainerHighest = highest
        )
    } else {
        val warmPaperTint = if (uiStyle == UiStylePreset.PAPER_CRAFT) ThermalPaperBg else s.lightPrimary
        val canvas = if (styleTokens.canvasTintStrength > 0f) {
            lerp(s.lightCanvas, warmPaperTint, styleTokens.canvasTintStrength)
        } else s.lightCanvas
        val card = if (uiStyle == UiStylePreset.PAPER_CRAFT) lerp(s.lightCard, ThermalPaperBg, 0.30f) else s.lightCard
        val low = lerp(canvas, card, 0.45f)
        val container = lerp(canvas, s.lightTonal, 0.55f)
        val highest = lerp(s.lightTonal, s.lightDivider, 0.48f)
        lightColorScheme(
            primary = s.lightPrimary,
            onPrimary = s.lightOnPrimary,
            primaryContainer = s.lightPrimaryContainer,
            onPrimaryContainer = s.lightOnPrimaryContainer,
            secondary = s.lightSecondary,
            onSecondary = s.lightOnSecondary,
            secondaryContainer = s.lightSecondaryContainer,
            onSecondaryContainer = s.lightOnSecondaryContainer,
            tertiary = s.lightTertiary,
            onTertiary = s.lightOnTertiary,
            tertiaryContainer = s.lightTertiaryContainer,
            onTertiaryContainer = s.lightOnTertiaryContainer,
            error = EbkExpenseLight,
            onError = EbkOnExpenseLight,
            errorContainer = EbkExpenseContainerLight,
            onErrorContainer = EbkOnExpenseContainerLight,
            background = canvas,
            onBackground = n.lightInk,
            surface = card,
            onSurface = n.lightInk,
            surfaceVariant = s.lightTonal,
            onSurfaceVariant = n.lightMutedInk,
            surfaceTint = s.lightPrimary,
            inverseSurface = n.lightInverseSurface,
            inverseOnSurface = n.lightInverseOnSurface,
            inversePrimary = s.darkPrimary,
            outline = n.lightOutline,
            outlineVariant = s.lightDivider,
            surfaceDim = lerp(canvas, s.lightDivider, 0.45f),
            surfaceBright = card,
            surfaceContainerLowest = card,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = s.lightTonal,
            surfaceContainerHighest = highest
        )
    }
    if (!darkTheme || !oledDark) return base
    return base.copy(
        background = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = lerp(base.surface, Color.Black, 0.62f),
        surface = lerp(base.surface, Color.Black, 0.42f),
        surfaceContainer = lerp(base.surfaceContainer, Color.Black, 0.38f),
        surfaceContainerHigh = lerp(base.surfaceContainerHigh, Color.Black, 0.34f),
        surfaceContainerHighest = lerp(base.surfaceContainerHighest, Color.Black, 0.28f),
        surfaceVariant = lerp(base.surfaceVariant, Color.Black, 0.36f),
        outlineVariant = lerp(base.outlineVariant, Color.Black, 0.32f)
    )
}

internal fun buildPaletteSemanticColors(
    darkTheme: Boolean,
    palette: ThemePalette,
    oledDark: Boolean,
    uiStyle: UiStylePreset = UiStylePreset.SOFT_BORDERLESS
): NexusSemanticColors {
    val s = paletteSpec(palette)
    val base = if (darkTheme) {
        NexusSemanticColors(
            success = EbkIncomeDark, onSuccess = EbkOnIncomeDark,
            successContainer = EbkIncomeContainerDark, onSuccessContainer = EbkOnIncomeContainerDark,
            warning = EbkWarningDark, onWarning = EbkOnWarningDark,
            warningContainer = EbkWarningContainerDark, onWarningContainer = EbkOnWarningContainerDark,
            borderSubtle = s.darkDivider,
            cardElevated = lerp(s.darkCard, Color.White, 0.055f),
            inputResting = lerp(s.darkCard, s.darkTonal, 0.62f),
            inputFocused = s.darkCard,
            dockBackground = lerp(s.darkCanvas, s.darkCard, 0.86f),
            dockActivePill = s.darkDockPill,
            income = EbkIncomeDark, onIncome = EbkOnIncomeDark,
            incomeContainer = EbkIncomeContainerDark, onIncomeContainer = EbkOnIncomeContainerDark,
            expense = EbkExpenseDark, onExpense = EbkOnExpenseDark,
            expenseContainer = EbkExpenseContainerDark, onExpenseContainer = EbkOnExpenseContainerDark,
            neutral = s.darkSecondary, onNeutral = s.darkOnSecondary,
            neutralContainer = s.darkSecondaryContainer, onNeutralContainer = s.darkOnSecondaryContainer,
            tonalSurface = s.darkTonal
        )
    } else {
        val cardSurface = if (uiStyle == UiStylePreset.PAPER_CRAFT) lerp(s.lightCard, ThermalPaperBg, 0.30f) else s.lightCard
        val dockSurface = lerp(s.lightCanvas, cardSurface, 0.72f)
        NexusSemanticColors(
            success = EbkIncomeLight, onSuccess = EbkOnIncomeLight,
            successContainer = EbkIncomeContainerLight, onSuccessContainer = EbkOnIncomeContainerLight,
            warning = EbkWarningLight, onWarning = EbkOnWarningLight,
            warningContainer = EbkWarningContainerLight, onWarningContainer = EbkOnWarningContainerLight,
            borderSubtle = s.lightDivider,
            cardElevated = cardSurface,
            inputResting = lerp(s.lightCanvas, s.lightTonal, 0.60f),
            inputFocused = cardSurface,
            dockBackground = dockSurface,
            dockActivePill = s.lightDockPill,
            income = EbkIncomeLight, onIncome = EbkOnIncomeLight,
            incomeContainer = EbkIncomeContainerLight, onIncomeContainer = EbkOnIncomeContainerLight,
            expense = EbkExpenseLight, onExpense = EbkOnExpenseLight,
            expenseContainer = EbkExpenseContainerLight, onExpenseContainer = EbkOnExpenseContainerLight,
            neutral = s.lightSecondary, onNeutral = s.lightOnSecondary,
            neutralContainer = s.lightSecondaryContainer, onNeutralContainer = s.lightOnSecondaryContainer,
            tonalSurface = s.lightTonal
        )
    }
    if (!darkTheme || !oledDark) return base
    return base.copy(
        borderSubtle = lerp(base.borderSubtle, Color.Black, 0.35f),
        cardElevated = lerp(base.cardElevated, Color.Black, 0.42f),
        inputResting = lerp(base.inputResting, Color.Black, 0.40f),
        inputFocused = lerp(base.inputFocused, Color.Black, 0.46f),
        dockBackground = lerp(base.dockBackground, Color.Black, 0.48f),
        dockActivePill = lerp(base.dockActivePill, Color.Black, 0.30f),
        tonalSurface = lerp(base.tonalSurface, Color.Black, 0.38f)
    )
}
