package com.example

import com.example.core.database.SaleEntity
import com.example.core.domain.ProductTagHelper
import com.example.core.domain.ValidationGuards
import com.example.core.hardware.BarcodeGenerator
import com.example.core.hardware.HidBarcodeBuffer
import com.example.core.security.EmployeeRole
import com.example.ui.components.ChartRange
import com.example.ui.components.aggregateRevenueBuckets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5ValidationReliabilityTest {

    @Test
    fun barcodeGenerator_rejectsBlankAndInvalidDimensions() {
        assertNull(BarcodeGenerator.generateCode128("   "))
        assertNull(BarcodeGenerator.generateCode128("123456", width = 0, height = 100))
        assertNull(BarcodeGenerator.generateCode128("123456", width = 200, height = -5))
        assertNotNull(BarcodeGenerator.generateCode128("SKU-1001", width = 240, height = 80))
    }

    @Test
    fun hidBarcodeBuffer_resetsOnNonMonotonicTimestampAndRejectsNegativeEnterElapsed() {
        val buf = HidBarcodeBuffer(maxInterKeyGapMs = 80L, minLength = 4)
        buf.onChar('8', 100L)
        buf.onChar('9', 110L)
        buf.onChar('0', 120L)
        // Backwards clock jump must discard the previous partial burst.
        buf.onChar('1', 50L)
        buf.onChar('2', 60L)
        buf.onChar('3', 70L)
        assertNull(buf.onEnter(80L))

        val buf2 = HidBarcodeBuffer(maxInterKeyGapMs = 80L, minLength = 4)
        "12345".forEachIndexed { idx, ch -> buf2.onChar(ch, 200L + idx * 10L) }
        // Enter timestamp earlier than last char timestamp must be rejected.
        assertNull(buf2.onEnter(150L))

        val buf3 = HidBarcodeBuffer(maxInterKeyGapMs = 80L, minLength = 4)
        "54321".forEachIndexed { idx, ch -> buf3.onChar(ch, 300L + idx * 10L) }
        assertEquals("54321", buf3.onEnter(360L))
    }

    @Test
    fun employeeRoleFromRaw_trimsWhitespaceAndHandlesCasing() {
        assertEquals(EmployeeRole.OWNER, EmployeeRole.fromRaw("  owner  "))
        assertEquals(EmployeeRole.MANAGER, EmployeeRole.fromRaw("\tMaNaGeR\n"))
        assertEquals(EmployeeRole.INVENTORY, EmployeeRole.fromRaw("INVENTORY"))
        assertEquals(EmployeeRole.CASHIER, EmployeeRole.fromRaw("UNKNOWN_ROLE"))
    }

    @Test
    fun aggregateRevenueBuckets_sanitizesNonFiniteTotalsAcrossRanges() {
        val now = 1_700_000_000_000L
        val badSales = listOf(
            SaleEntity(
                id = "s1", orgId = "org1", branchId = "b1", invoiceNo = "INV-1",
                status = "COMPLETED", grandTotal = Double.NaN,
                cashierId = "e1", cashierName = "Owner",
                createdAtMs = now - 1_000L, updatedAtMs = now - 1_000L
            ),
            SaleEntity(
                id = "s2", orgId = "org1", branchId = "b1", invoiceNo = "INV-2",
                status = "COMPLETED", grandTotal = Double.POSITIVE_INFINITY,
                cashierId = "e1", cashierName = "Owner",
                createdAtMs = now - 2_000L, updatedAtMs = now - 2_000L
            ),
            SaleEntity(
                id = "s3", orgId = "org1", branchId = "b1", invoiceNo = "INV-3",
                status = "COMPLETED", grandTotal = 250.0,
                cashierId = "e1", cashierName = "Owner",
                createdAtMs = now - 3_000L, updatedAtMs = now - 3_000L
            )
        )
        ChartRange.entries.forEach { range ->
            val pts = aggregateRevenueBuckets(badSales, range, now)
            assertTrue(pts.all { it.revenue.isFinite() })
            assertEquals(250.0, pts.sumOf { it.revenue }, 0.001)
        }
    }

    @Test
    fun productTagHelper_normalizesDeduplicatesAndMatchesSafely() {
        assertEquals(emptyList<String>(), ProductTagHelper.parse("  , ; |  "))
        val parsed = ProductTagHelper.parse(" Fast  Mover , fast mover | Organic;ORGANIC ")
        assertEquals(listOf("Fast Mover", "Organic"), parsed)
        assertTrue(ProductTagHelper.matchesTag("Fast Mover,Organic", "  organic "))
        assertEquals("Organic", ProductTagHelper.toggleTag("Fast Mover,Organic", "fast mover"))
    }

    @Test(expected = CancellationException::class)
    fun validationGuardsRunGuarded_rethrowsCancellationException() = runTest {
        ValidationGuards.runGuarded {
            throw CancellationException("cancelled")
        }
    }
}
