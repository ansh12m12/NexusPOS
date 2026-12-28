package com.example

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.ThemePalette
import com.example.ui.components.CeramicComboboxSearch
import com.example.ui.components.NexusNavDestination
import com.example.ui.components.NexusNavigationBar
import com.example.ui.components.ThermalReceiptPaperCard
import com.example.ui.theme.RetailCoreTheme
import com.example.ui.theme.colorSchemeFor
import com.example.ui.theme.semanticColorsFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiRedesignWave6Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allNineThemes_supportLightDarkAndOled_withWarmCeramicDefault() {
        assertEquals(9, ThemePalette.entries.size)
        assertEquals(ThemePalette.WARM_CERAMIC, ThemePalette.fromRaw(null))
        assertEquals(ThemePalette.WARM_CERAMIC, ThemePalette.fromRaw("UNKNOWN_OLD"))
        assertTrue(
            ThemePalette.entries.containsAll(
                listOf(
                    ThemePalette.MIDNIGHT_GOLD,
                    ThemePalette.SAKURA_ROSE,
                    ThemePalette.MATCHA_SAGE,
                    ThemePalette.CYBER_PLUM
                )
            )
        )

        val lightPrimaries = mutableSetOf<Color>()
        val darkPrimaries = mutableSetOf<Color>()
        ThemePalette.entries.forEach { palette ->
            val light = colorSchemeFor(darkTheme = false, palette = palette, oledDark = false)
            val dark = colorSchemeFor(darkTheme = true, palette = palette, oledDark = false)
            val oled = colorSchemeFor(darkTheme = true, palette = palette, oledDark = true)
            lightPrimaries.add(light.primary)
            darkPrimaries.add(dark.primary)

            assertNotEquals(light.background, dark.background)
            assertEquals(Color.Black, oled.background)

            val lightSem = semanticColorsFor(darkTheme = false, palette = palette, oledDark = false)
            val darkSem = semanticColorsFor(darkTheme = true, palette = palette, oledDark = false)
            assertNotEquals(lightSem.dockBackground, darkSem.dockBackground)
            assertEquals(lightSem.paperBackground, darkSem.paperBackground)
        }
        assertEquals("Each theme palette should have a distinct light primary color", 9, lightPrimaries.size)
        assertEquals("Each theme palette should have a distinct dark primary color", 9, darkPrimaries.size)
    }

    @Test
    fun appPreferences_persistsAllNineThemePalettes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppPreferences(context)
        ThemePalette.entries.forEach { palette ->
            prefs.setThemePalette(palette)
            assertEquals(palette, prefs.prefsFlow.first().themePalette)
        }
        prefs.setThemePalette(ThemePalette.WARM_CERAMIC)
    }

    @Test
    fun ceramicComboboxSearch_filtersAndSelectsItem() {
        val items = listOf("Basmati Rice", "Brown Sugar", "Olive Oil")
        var picked = ""
        composeRule.setContent {
            var q by mutableStateOf("")
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                CeramicComboboxSearch(
                    query = q,
                    onQueryChange = { q = it },
                    placeholder = "Search items",
                    suggestions = items.filter { it.contains(q, ignoreCase = true) },
                    itemKey = { it },
                    itemTitle = { it },
                    onSelect = { picked = it },
                    searchTestTag = "test_combo_input"
                )
            }
        }

        composeRule.onNodeWithTag("test_combo_input").performClick().performTextInput("Rice")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("combobox_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("combobox_option_0").performClick()
        assertEquals("Basmati Rice", picked)
    }

    @Test
    fun thermalReceiptPaperCard_rendersTitleTotalAndQrCaption() {
        composeRule.setContent {
            RetailCoreTheme(darkTheme = true, palette = ThemePalette.WARM_CERAMIC, oledDark = true) {
                ThermalReceiptPaperCard(
                    receiptText = "Rice 1kg      120.00\n--------------------\nTOTAL         120.00",
                    badgeText = "58mm Thermal",
                    title = "NEXUS MART",
                    subtitle = "INV-1042",
                    qrPayload = "NPOS|INV:INV-1042|TOTAL:120.00",
                    qrCaption = "Invoice ref: INV-1042"
                )
            }
        }
        composeRule.onNodeWithTag("thermal_receipt_paper").assertIsDisplayed()
        composeRule.onNodeWithText("NEXUS MART").assertIsDisplayed()
        composeRule.onNodeWithText("58MM THERMAL").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 15_000L) {
            composeRule.onAllNodesWithText("Invoice ref: INV-1042").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Invoice ref: INV-1042").assertIsDisplayed()
    }

    @Test
    fun floatingCeramicDock_rendersTabsAndSwitchesSelection() {
        val dests = listOf(
            NexusNavDestination("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
            NexusNavDestination("sell", "Sell", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
            NexusNavDestination("stock", "Stock", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
            NexusNavDestination("khata", "Khata", Icons.Rounded.People, Icons.Outlined.People),
            NexusNavDestination("more", "More", Icons.Rounded.Menu, Icons.Outlined.Menu)
        )
        var active by mutableStateOf("home")
        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                NexusNavigationBar(
                    destinations = dests,
                    selectedId = active,
                    onSelect = { active = it }
                )
            }
        }
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_sell").performClick()
        composeRule.waitForIdle()
        assertEquals("sell", active)
        composeRule.onNodeWithText("Sell").assertIsDisplayed()
    }
}
