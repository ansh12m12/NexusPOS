package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.ThemePalette
import com.example.core.hardware.SoundFeedback
import com.example.ui.theme.colorSchemeFor
import com.example.ui.theme.semanticColorsFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Wave3AndWave5PolishTest {

    @Test
    fun oledDarkTheme_usesPureBlackBackground_forBothPalettes() {
        ThemePalette.entries.forEach { palette ->
            val normalDark = colorSchemeFor(darkTheme = true, palette = palette, oledDark = false)
            val oledDark = colorSchemeFor(darkTheme = true, palette = palette, oledDark = true)
            val light = colorSchemeFor(darkTheme = false, palette = palette, oledDark = true)

            assertNotEquals(Color.Black, normalDark.background)
            assertEquals(Color.Black, oledDark.background)
            assertNotEquals(Color.Black, light.background)

            val oledSemantic = semanticColorsFor(darkTheme = true, palette = palette, oledDark = true)
            assertNotEquals(
                semanticColorsFor(darkTheme = true, palette = palette, oledDark = false).cardElevated,
                oledSemantic.cardElevated
            )
        }
    }

    @Test
    fun appPreferences_persistsOledAndScanBeepFlags() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppPreferences(context)

        val initial = prefs.prefsFlow.first()
        assertFalse(initial.oledTrueBlack)
        assertTrue(initial.scanBeepEnabled)

        prefs.setOledTrueBlack(true)
        prefs.setScanBeepEnabled(false)

        val updated = prefs.prefsFlow.first()
        assertTrue(updated.oledTrueBlack)
        assertFalse(updated.scanBeepEnabled)

        // Restore defaults cleanly for subsequent tests.
        prefs.setOledTrueBlack(false)
        prefs.setScanBeepEnabled(true)
    }

    @Test
    fun soundFeedback_respectsToggleSafely() {
        SoundFeedback.scanBeepEnabled = false
        // Should no-op cleanly in JVM/Robolectric environment without throwing.
        SoundFeedback.playScanBeep()
        SoundFeedback.scanBeepEnabled = true
        assertTrue(SoundFeedback.scanBeepEnabled)
    }

    @Test
    fun localizedStrings_presentForHindiAndGujarati() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val requiredResIds = listOf(
            R.string.nav_help,
            R.string.menu_sync_log,
            R.string.menu_sync_log_desc,
            R.string.settings_oled_black,
            R.string.settings_oled_black_desc,
            R.string.settings_scan_beep,
            R.string.settings_scan_beep_desc,
            R.string.menu_error_logs,
            R.string.menu_error_logs_desc,
            R.string.kds_serve_all,
            R.string.dash_insights
        )

        val enCtx = createLocaleContext(base, "en")
        val hiCtx = createLocaleContext(base, "hi")
        val guCtx = createLocaleContext(base, "gu")

        requiredResIds.forEach { resId ->
            val enVal = enCtx.getString(resId)
            val hiVal = hiCtx.getString(resId)
            val guVal = guCtx.getString(resId)
            assertTrue("English string empty for $resId", enVal.isNotBlank())
            assertTrue("Hindi string missing/blank for $resId", hiVal.isNotBlank())
            assertTrue("Gujarati string missing/blank for $resId", guVal.isNotBlank())
            assertNotEquals("Hindi string untranslated for $resId", enVal, hiVal)
            assertNotEquals("Gujarati string untranslated for $resId", enVal, guVal)
        }
    }

    private fun createLocaleContext(base: Context, languageCode: String): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(languageCode))
        return base.createConfigurationContext(config)
    }
}
