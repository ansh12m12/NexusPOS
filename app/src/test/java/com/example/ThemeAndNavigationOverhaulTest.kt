package com.example

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.ThemeMode
import com.example.core.datastore.ThemePalette
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RetailCoreTheme
import com.example.ui.theme.colorSchemeFor
import com.example.ui.theme.semanticColorsFor
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
    fun unifiedThemeProvidesDistinctIncomeExpenseNeutralMoneyColors() {
        val light = colorSchemeFor(darkTheme = false)
        val dark = colorSchemeFor(darkTheme = true)
        val lightSem = semanticColorsFor(darkTheme = false)
        val darkSem = semanticColorsFor(darkTheme = true)

        assertNotEquals(light.background, dark.background)
        assertNotEquals(lightSem.income, lightSem.expense)
        assertNotEquals(lightSem.income, lightSem.neutral)
        assertNotEquals(darkSem.income, darkSem.expense)
        assertNotEquals(darkSem.income, darkSem.neutral)
        assertNotEquals(light.primary, lightSem.income)
    }

    @Test
    fun darkThemeHasLayeredNonNearBlackBackground() {
        val normalDark = colorSchemeFor(darkTheme = true, oledDark = false)
        assertTrue(
            "Dark background luminance (${normalDark.background.luminance()}) should be clearly above near-black",
            normalDark.background.luminance() > 0.006f
        )
        assertNotEquals(normalDark.background, normalDark.surface)
    }

    @Test
    fun settingsScreenRendersAndSwitchesAppearanceMode() {
        var selectedMode = ThemeMode.SYSTEM

        composeRule.setContent {
            RetailCoreTheme(
                darkTheme = selectedMode == ThemeMode.DARK
            ) {
                SettingsScreen(
                    org = org,
                    employee = owner,
                    themeMode = selectedMode,
                    language = AppLanguage.ENGLISH,
                    onThemeChange = { selectedMode = it },
                    onSave = { _, _, _, _, _, _, _, _ -> },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_tab_rules").performClick()
        composeRule.onNodeWithTag("settings_toggle_automation_section").performScrollTo()

        composeRule.onNodeWithTag("settings_tab_sms").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_tab_appearance").performClick()
        composeRule.onNodeWithTag("settings_theme_mode_dark").performScrollTo().performClick()
        assertEquals(ThemeMode.DARK, selectedMode)

        composeRule.onNodeWithTag("theme_swatch_warm_ceramic").performScrollTo()
        composeRule.onNodeWithTag("settings_style_soft_borderless").performScrollTo()
        composeRule.onNodeWithTag("settings_oled_black_switch").performScrollTo()

        composeRule.onNodeWithTag("settings_tab_admin").performClick()
        composeRule.onNodeWithTag("settings_link_staff").performScrollTo()
        composeRule.onNodeWithTag("about_app_card").performScrollTo()
        composeRule.onNodeWithTag("about_github_button").performScrollTo()
    }
}
