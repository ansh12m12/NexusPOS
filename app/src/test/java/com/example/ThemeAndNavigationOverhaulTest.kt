package com.example

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.config.FeatureFlags
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.ThemeMode
import com.example.core.datastore.ThemePalette
import com.example.ui.screens.MoreHubScreen
import com.example.ui.theme.RetailCoreTheme
import com.example.ui.theme.colorSchemeFor
import com.example.ui.theme.semanticColorsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ThemeAndNavigationOverhaulTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val org = OrganisationEntity(
        id = "org_1",
        ownerUid = "local_device_owner",
        businessName = "Metro Mart",
        businessType = "GROCERY",
        currencyCode = "INR",
        taxScheme = "GST",
        createdAtMs = 1L,
        updatedAtMs = 1L
    )
    private val branch = BranchEntity(
        id = "br_1",
        orgId = "org_1",
        branchCode = "BR01",
        name = "Main",
        createdAtMs = 1L,
        updatedAtMs = 1L
    )
    private val owner = EmployeeEntity(
        id = "emp_1",
        orgId = "org_1",
        branchId = "br_1",
        displayName = "Owner",
        role = "OWNER",
        pinSalt = "s",
        pinHash = "h",
        active = true,
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    @Test
    fun dualPalettesProvideDistinctPrimariesAndPreservedGreenSuccess() {
        val indigoLight = colorSchemeFor(darkTheme = false, palette = ThemePalette.INDIGO_SLATE)
        val emeraldLight = colorSchemeFor(darkTheme = false, palette = ThemePalette.EMERALD_COMMERCE)
        val indigoDark = colorSchemeFor(darkTheme = true, palette = ThemePalette.INDIGO_SLATE)
        val emeraldDark = colorSchemeFor(darkTheme = true, palette = ThemePalette.EMERALD_COMMERCE)

        assertNotEquals(indigoLight.primary, emeraldLight.primary)
        assertNotEquals(indigoDark.primary, emeraldDark.primary)

        // Semantic success stays distinct green (not indigo) in Indigo Slate palette
        val indigoLightSem = semanticColorsFor(darkTheme = false, palette = ThemePalette.INDIGO_SLATE)
        assertNotEquals(indigoLight.primary, indigoLightSem.success)
    }

    @Test
    fun moreHubRendersAndSwitchesThemePaletteAndAppearance() {
        var selectedMode = ThemeMode.SYSTEM
        var selectedPalette = ThemePalette.INDIGO_SLATE

        composeRule.setContent {
            RetailCoreTheme(
                darkTheme = selectedMode == ThemeMode.DARK,
                palette = selectedPalette
            ) {
                MoreHubScreen(
                    org = org,
                    branch = branch,
                    employee = owner,
                    cloudProvider = "Local Storage Only",
                    isOnline = true,
                    pendingSyncCount = 0,
                    themeMode = selectedMode,
                    themePalette = selectedPalette,
                    language = AppLanguage.ENGLISH,
                    onThemeChange = { selectedMode = it },
                    onPaletteChange = { selectedPalette = it },
                    onOpenSettings = {},
                    onOpenAudit = {},
                    onOpenStaff = {},
                    onTriggerSync = {},
                    onLockCounter = {},
                    onSignOutGoogle = {},
                    isLocalOnly = false,
                    featureFlags = FeatureFlags()
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("more_theme_mode_dark").performScrollTo().performClick()
        assertEquals(ThemeMode.DARK, selectedMode)

        composeRule.onNodeWithTag("more_oled_black_switch").performScrollTo()
        composeRule.onNodeWithTag("theme_swatch_emerald_commerce").performScrollTo().performClick()
        assertEquals(ThemePalette.EMERALD_COMMERCE, selectedPalette)
    }
}
