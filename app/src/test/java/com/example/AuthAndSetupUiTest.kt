package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.core.datastore.ThemePalette
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessSetupScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.RetailCoreTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class AuthAndSetupUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboardingScreen_advancesAndCompletes() {
        var done = false
        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                OnboardingScreen(onComplete = { done = true })
            }
        }
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        assertTrue(done)
    }

    @Test
    fun authScreen_rendersBrandButtonsAndTriggersLocalOnly() {
        var localClicked = false
        composeRule.setContent {
            RetailCoreTheme(darkTheme = true, palette = ThemePalette.WARM_CERAMIC, oledDark = true) {
                AuthScreen(
                    onAuthSuccess = {},
                    onContinueLocalOnly = { localClicked = true }
                )
            }
        }
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("continue_local_only_button").performScrollTo().performClick()
        assertTrue(localClicked)
        composeRule.onNodeWithText("Offline Ready").assertIsDisplayed()
    }

    @Test
    fun businessSetupScreen_updatesLiveReceiptAndSubmitsValidForm() {
        var submittedName = ""
        var submittedPin = ""
        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                BusinessSetupScreen(
                    ownerEmail = "owner@nexuspos.test",
                    defaultOwnerName = "Aarav",
                    isBusy = false,
                    errorBanner = null,
                    onSubmit = { name, _, _, _, _, _, _, _, _, _, pin ->
                        submittedName = name
                        submittedPin = pin
                    }
                )
            }
        }
        composeRule.onNodeWithTag("setup_business_name_input").performScrollTo().performTextInput("Sunrise Mart")
        composeRule.onNodeWithTag("setup_owner_pin_input").performScrollTo().performTextInput("2580")
        composeRule.onNodeWithTag("setup_live_receipt_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("SUNRISE MART").assertIsDisplayed()
        composeRule.onNodeWithTag("setup_submit_button").performScrollTo().performClick()
        assertEquals("Sunrise Mart", submittedName)
        assertEquals("2580", submittedPin)
    }
}
