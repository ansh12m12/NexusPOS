package com.example

import com.example.core.hardware.HidBarcodeBuffer
import com.example.core.util.NexusFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ProfessionalPolishTest {

    @Test
    fun hidBarcodeBuffer_capturesRapidScanBurstAndIgnoresHumanTyping() {
        val scanner = HidBarcodeBuffer(maxInterKeyGapMs = 80L, minLength = 4)

        // Rapid scan of "89012345" at 15ms intervals
        val code = "89012345"
        var t = 1_000L
        code.forEach { ch ->
            scanner.onChar(ch, t)
            t += 15L
        }
        assertEquals("89012345", scanner.onEnter(t + 10L))
        assertEquals(0, scanner.currentLength())

        // Slow human typing (160ms gap) should NOT trigger scan
        t = 2_000L
        "89012".forEach { ch ->
            scanner.onChar(ch, t)
            t += 160L
        }
        assertNull(scanner.onEnter(t + 20L))

        // Too-short burst should NOT trigger scan
        scanner.onChar('1', 3_000L)
        scanner.onChar('2', 3_015L)
        scanner.onChar('3', 3_030L)
        assertNull(scanner.onEnter(3_045L))

        // Pause before Enter should discard stale burst
        scanner.onChar('4', 4_000L)
        scanner.onChar('5', 4_012L)
        scanner.onChar('6', 4_024L)
        scanner.onChar('7', 4_036L)
        assertNull(scanner.onEnter(4_300L))
    }

    @Test
    fun hidBarcodeBuffer_clearDropsPartialScan() {
        val scanner = HidBarcodeBuffer()
        scanner.onChar('A', 100L)
        scanner.onChar('B', 110L)
        scanner.onChar('C', 120L)
        scanner.onChar('D', 130L)
        scanner.clear()
        assertEquals(0, scanner.currentLength())
        assertNull(scanner.onEnter(140L))
    }

    @Test
    fun nexusFormatters_formatsMoneyQtyAndDateHeadersConsistently() {
        assertEquals("₹125.50", NexusFormatters.formatMoney("₹", 125.5))
        assertEquals("-₹42.00", NexusFormatters.formatMoney("₹", -42.0))
        assertEquals("₹0.00", NexusFormatters.formatMoney("₹", Double.NaN))
        assertEquals("12", NexusFormatters.formatQty(12.0))
        assertEquals("1.50", NexusFormatters.formatQty(1.5))
        assertEquals("99.95", NexusFormatters.formatDecimal2(99.95))

        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 27, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis
        val yesterdayMs = nowMs - 86_400_000L
        val olderMs = nowMs - 5L * 86_400_000L

        assertEquals("Today", NexusFormatters.formatDateHeader(nowMs, nowMs))
        assertEquals("Yesterday", NexusFormatters.formatDateHeader(yesterdayMs, nowMs))
        val olderHeader = NexusFormatters.formatDateHeader(olderMs, nowMs)
        assertTrue(olderHeader.contains("2026"))
        assertTrue(NexusFormatters.formatDayOfWeek(nowMs).length == 3)
        assertTrue(NexusFormatters.formatMonthShort(nowMs).length == 3)
    }
}
