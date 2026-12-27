package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.core.diagnostics.AppErrorLogger
import com.example.core.diagnostics.DownloadsLogWriter
import com.example.core.diagnostics.ErrorLogEntry
import com.example.core.diagnostics.ErrorSeverity
import com.example.core.diagnostics.SensitiveDataRedactor
import com.example.ui.screens.ErrorLogsScreen
import com.example.ui.theme.RetailCoreTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ErrorManagementSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var ctx: Context

    @Before
    fun setup() {
        ctx = ApplicationProvider.getApplicationContext()
        AppErrorLogger.resetForTest(ctx)
    }

    @Test
    fun redactor_masksEmailsKeysPinsPasswordsTokensAndPhones() {
        val raw = "Failed for john.doe@example.com pin=4829 password=supersecret " +
            "key=AIzaSyDummyKeyValue123456789012345 Bearer eyJhbGciOiJIUzI1NiJ9.abc " +
            "phone 9876543210"
        val clean = SensitiveDataRedactor.redact(raw)

        assertFalse(clean.contains("john.doe@example.com"))
        assertFalse(clean.contains("4829"))
        assertFalse(clean.contains("supersecret"))
        assertFalse(clean.contains("AIzaSyDummyKeyValue123456789012345"))
        assertFalse(clean.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(clean.contains("9876543210"))
        assertTrue(clean.contains("3210"))
        assertTrue(clean.contains("[REDACTED]"))
    }

    @Test
    fun logger_recordsErrors_suppressesRapidDuplicates_andIgnoresSuccessMessages() {
        AppErrorLogger.logIfFailureMessage("Saved invoice INV-101 successfully", source = "POS")
        assertTrue(AppErrorLogger.entries.value.isEmpty())

        AppErrorLogger.logIfFailureMessage("PDF export failed: storage full", source = "FINANCE")
        AppErrorLogger.logIfFailureMessage("PDF export failed: storage full", source = "FINANCE")
        assertEquals(1, AppErrorLogger.entries.value.size)
        assertEquals("FINANCE", AppErrorLogger.entries.value.first().category)
        assertEquals(ErrorSeverity.ERROR, AppErrorLogger.entries.value.first().severity)

        AppErrorLogger.logError("SYNC", "Firestore write failed", screenOrAction = "SyncQueue")
        assertEquals(2, AppErrorLogger.entries.value.size)

        AppErrorLogger.clearLogs()
        assertTrue(AppErrorLogger.entries.value.isEmpty())
    }

    @Test
    fun diagnosticTest_writesReadableReportAndFormatsStackTraces() {
        val result = AppErrorLogger.logDiagnosticTest()
        assertNotNull(result)
        assertTrue(result!!.fileName.startsWith("nexuspos_errors_"))
        assertTrue(result.fileName.endsWith(".txt"))

        val entry = ErrorLogEntry(
            id = "e1",
            timestampMs = 1_700_000_000_000L,
            severity = ErrorSeverity.FATAL,
            category = "CRASH",
            message = "NullPointerException at checkout",
            screenOrAction = "PosHubScreen",
            stackTrace = "java.lang.NullPointerException: boom"
        )
        val report = AppErrorLogger.formatLogFileContent(listOf(entry))
        assertTrue(report.contains("NexusPOS Error & Crash Report"))
        assertTrue(report.contains("FATAL | CRASH"))
        assertTrue(report.contains("PosHubScreen"))
        assertTrue(report.contains("java.lang.NullPointerException: boom"))

        val dailyName = DownloadsLogWriter.dailyFileName(1_700_000_000_000L)
        assertTrue(dailyName.matches(Regex("nexuspos_errors_\\d{4}-\\d{2}-\\d{2}\\.txt")))
    }

    @Test
    fun errorLogsScreen_rendersControlsProperly() {
        composeRule.setContent {
            RetailCoreTheme {
                ErrorLogsScreen(onShowMessage = {}, onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("error_logs_export_button").assertExists()
        composeRule.onNodeWithTag("error_logs_test_button").assertExists()
        composeRule.onNodeWithTag("error_logs_share_button").assertExists()
        composeRule.onNodeWithTag("error_filter_all").assertExists()
    }
}
