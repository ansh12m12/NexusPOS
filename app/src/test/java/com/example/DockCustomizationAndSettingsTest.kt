package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.config.DockFunctionId
import com.example.core.config.FeatureFlags
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.ThemeMode
import com.example.core.datastore.ThemePalette
import com.example.ui.screens.MoreSideDrawerOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RetailCoreTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class DockCustomizationAndSettingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val org = OrganisationEntity(
        id = "org_dock_1",
        ownerUid = "local_device_owner",
        businessName = "Metro Mart",
        businessType = "GROCERY",
        currencyCode = "INR",
        taxScheme = "GST",
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    private val owner = EmployeeEntity(
        id = "emp_dock_1",
        orgId = "org_dock_1",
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
    fun dockConfig_sanitizesReordersPinsUnpinsAndEncodesProperly() {
        // Drops "more", unknown IDs, duplicates, and caps at 4
        val cleaned = DockFunctionId.sanitize(
            listOf("pos", "more", "unknown", "pos", "suppliers", "home", "reports", "stock")
        )
        assertEquals(listOf("pos", "suppliers", "home", "reports"), cleaned)

        // Empty falls back to default
        assertEquals(DockFunctionId.DEFAULT_ORDER, DockFunctionId.decode(""))
        assertEquals(cleaned, DockFunctionId.decode(DockFunctionId.encode(cleaned)))

        // Move Up / Down
        val movedUp = DockFunctionId.move(cleaned, "suppliers", -1)
        assertEquals(listOf("suppliers", "pos", "home", "reports"), movedUp)
        val movedDown = DockFunctionId.move(movedUp, "pos", 1)
        assertEquals(listOf("suppliers", "home", "pos", "reports"), movedDown)

        // Cannot exceed MAX_PINNED (4)
        assertEquals(4, DockFunctionId.pin(cleaned, "stock").size)

        // Unpin removes item until MIN_PINNED (1)
        val single = DockFunctionId.unpin(listOf("home", "pos"), "pos")
        assertEquals(listOf("home"), single)
        assertEquals(listOf("home"), DockFunctionId.unpin(single, "home"))

        // Feature flags filter unavailable modules
        val flagsOff = FeatureFlags(restaurantMode = false, financeReports = false, creditLedger = false, loyalty = false)
        val visible = DockFunctionId.resolveVisible(listOf("restaurant", "reports", "customers"), flagsOff)
        assertEquals(listOf(DockFunctionId.HOME), visible)
    }

    @Test
    fun settingsDockTab_allowsUnpinPinReorderAndReset() {
        var currentDock by mutableStateOf(listOf("home", "pos", "stock", "customers"))
        var resetCalled = false

        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.INDIGO_SLATE) {
                SettingsScreen(
                    org = org,
                    employee = owner,
                    themeMode = ThemeMode.LIGHT,
                    dockItems = currentDock,
                    featureFlags = FeatureFlags(restaurantMode = true, financeReports = true, creditLedger = true),
                    language = AppLanguage.ENGLISH,
                    onThemeChange = {},
                    onDockItemsChange = { currentDock = it },
                    onResetDockItems = {
                        resetCalled = true
                        currentDock = DockFunctionId.DEFAULT_ORDER
                    },
                    onSave = { _, _, _, _, _, _, _, _ -> },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Expand collapsible automation section on Rules tab
        composeRule.onNodeWithTag("settings_tab_rules").performClick()
        composeRule.onNodeWithTag("settings_toggle_automation_section").performScrollTo().performClick()

        // Switch to Look tab (Dock customization is now merged into Look)
        composeRule.onNodeWithTag("settings_tab_appearance").performClick()
        composeRule.onNodeWithTag("dock_live_preview").performScrollTo().assertIsDisplayed()

        // Reorder POS left (swap with Home)
        composeRule.onNodeWithTag("dock_move_up_pos").performScrollTo().performClick()
        assertEquals(listOf("pos", "home", "stock", "customers"), currentDock)

        // Unpin Customers, then Pin Suppliers
        composeRule.onNodeWithTag("dock_unpin_customers").performScrollTo().performClick()
        assertFalse("customers" in currentDock)
        composeRule.onNodeWithTag("dock_pin_suppliers").performScrollTo().performClick()
        assertTrue("suppliers" in currentDock)
        assertEquals(4, currentDock.size)

        // Reset Default
        composeRule.onNodeWithTag("dock_reset_default_button").performScrollTo().performClick()
        assertTrue(resetCalled)
        assertEquals(DockFunctionId.DEFAULT_ORDER, currentDock)
    }

    @Test
    fun moreMenu_hidesAlreadyPinnedPagesButKeepsSettings() {
        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.INDIGO_SLATE) {
                MoreSideDrawerOverlay(
                    visible = true,
                    featureFlags = FeatureFlags(restaurantMode = true, financeReports = true),
                    pinnedDockIds = setOf("home", "pos", "suppliers", "reports"),
                    onDismiss = {},
                    onOpenRestaurant = {},
                    onOpenSuppliers = {},
                    onOpenReports = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithTag("more_side_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_restaurant_item").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_suppliers_item").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_finance_item").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_settings_item").assertIsDisplayed()
    }
}
