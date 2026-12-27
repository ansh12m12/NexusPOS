package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.BusinessIntelligenceEngine
import com.example.core.data.FinanceRepository
import com.example.core.data.ReorderRisk
import com.example.core.data.ReportPeriod
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.PeriodSalesMetrics
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SaleEntity
import com.example.core.database.SaleItemEntity
import com.example.core.database.SaleLineAnalyticsRow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Wave4BusinessIntelligenceTest {

    private val orgId = "org_bi_test"
    private val branchId = "br_bi_test"
    private val dayMs = BusinessIntelligenceEngine.DAY_MS

    private fun testProduct(
        id: String,
        name: String,
        category: String = "Grocery",
        stockQty: Double = 10.0,
        minStock: Double = 5.0,
        purchasePrice: Double = 50.0,
        sellingPrice: Double = 80.0
    ) = ProductEntity(
        id = id,
        orgId = orgId,
        name = name,
        sku = "SKU-$id",
        categoryName = category,
        purchasePrice = purchasePrice,
        sellingPrice = sellingPrice,
        stockQty = stockQty,
        minStock = minStock,
        unit = "PCS",
        createdAtMs = 1000L,
        updatedAtMs = 1000L
    )

    private fun testSale(id: String, total: Double, createdAtMs: Long) = SaleEntity(
        id = id,
        orgId = orgId,
        branchId = branchId,
        invoiceNo = "INV-$id",
        cashierId = "emp_1",
        cashierName = "Owner",
        grandTotal = total,
        createdAtMs = createdAtMs,
        updatedAtMs = createdAtMs
    )

    private fun testCustomer(id: String, name: String) = CustomerEntity(
        id = id,
        orgId = orgId,
        customerCode = "C-$id",
        name = name,
        createdAtMs = 1000L,
        updatedAtMs = 1000L
    )

    @Test
    fun periodDelta_calculatesPositiveNegativeAndZeroPrevious() {
        val up = BusinessIntelligenceEngine.buildDelta("Revenue", 1500.0, 1000.0)
        assertEquals(50.0, up.deltaPercent ?: -1.0, 0.01)
        assertTrue(up.isImproving)

        val down = BusinessIntelligenceEngine.buildDelta("Revenue", 800.0, 1000.0)
        assertEquals(-20.0, down.deltaPercent ?: 1.0, 0.01)
        assertFalse(down.isImproving)

        val fresh = BusinessIntelligenceEngine.buildDelta("Revenue", 500.0, 0.0)
        assertNull(fresh.deltaPercent)
        assertTrue(fresh.isImproving)
    }

    @Test
    fun peakHours_identifiesBusiestTwoHourBlock() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 18, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sixThirtyPm = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 10)
        val tenThirtyAm = cal.timeInMillis

        val buckets = BusinessIntelligenceEngine.computePeakHours(
            listOf(
                testSale("1", 400.0, tenThirtyAm),
                testSale("2", 1200.0, sixThirtyPm),
                testSale("3", 800.0, sixThirtyPm + 60_000L)
            )
        )

        assertEquals(12, buckets.size)
        val peak = buckets.single { it.isPeak }
        assertEquals(18, peak.blockStartHour)
        assertEquals(2, peak.billCount)
        assertEquals(2000.0, peak.revenue, 0.01)
    }

    @Test
    fun reorderForecastAndDeadStock_prioritizeUrgencyAndCapitalTiedUp() {
        val fastCritical = testProduct("p1", "Milk 1L", stockQty = 5.0, minStock = 4.0, purchasePrice = 40.0)
        val outOfStock = testProduct("p2", "Bread", stockQty = 0.0, minStock = 5.0, purchasePrice = 30.0)
        val deadItem = testProduct("p3", "Fancy Vase", stockQty = 12.0, minStock = 2.0, purchasePrice = 200.0)
        val healthy = testProduct("p4", "Sugar 1kg", stockQty = 100.0, minStock = 10.0, purchasePrice = 35.0)

        val lines = listOf(
            // Milk sold 60 units in 30 days => 2/day => 2.5 days left => CRITICAL
            SaleLineAnalyticsRow("s1", "p1", "Milk 1L", 60.0, 3600.0, 2400.0, 1000L),
            // Bread sold 30 units in 30 days => 1/day => 0 days left => CRITICAL
            SaleLineAnalyticsRow("s2", "p2", "Bread", 30.0, 1200.0, 900.0, 1000L),
            // Sugar sold 30 units => 1/day => 100 days left => OK
            SaleLineAnalyticsRow("s3", "p4", "Sugar 1kg", 30.0, 1500.0, 1050.0, 1000L)
        )

        val forecast = BusinessIntelligenceEngine.computeReorderForecast(
            products = listOf(fastCritical, outOfStock, deadItem, healthy),
            last30DaysLineRows = lines
        )
        assertEquals(2, forecast.size)
        assertEquals("p2", forecast[0].productId)
        assertEquals(ReorderRisk.CRITICAL, forecast[0].risk)
        assertEquals(0.0, forecast[0].daysRemaining ?: -1.0, 0.01)
        assertEquals(14.0, forecast[0].suggestedOrderQty, 0.01)
        assertEquals("p1", forecast[1].productId)
        assertEquals(ReorderRisk.CRITICAL, forecast[1].risk)
        assertEquals(2.5, forecast[1].daysRemaining ?: -1.0, 0.01)
        assertEquals(23.0, forecast[1].suggestedOrderQty, 0.01) // ceil(2*14 - 5)

        val dead = BusinessIntelligenceEngine.computeDeadStock(
            products = listOf(fastCritical, outOfStock, deadItem, healthy),
            last30DaysLineRows = lines
        )
        assertEquals(1, dead.size)
        assertEquals("p3", dead[0].productId)
        assertEquals(2400.0, dead[0].tiedUpValue, 0.01)

        val shareText = BusinessIntelligenceEngine.formatRestockShareText("Demo Store", forecast, "₹")
        assertTrue(shareText.contains("Bread"))
        assertTrue(shareText.contains("OUT OF STOCK"))
        assertTrue(shareText.contains("Milk 1L"))
    }

    @Test
    fun categoryMarginsAndDigest_respectProfitVisibility() {
        val products = listOf(
            testProduct("p1", "Tea", category = "Beverages"),
            testProduct("p2", "Soap", category = "Care")
        )
        val lines = listOf(
            SaleLineAnalyticsRow("s1", "p1", "Tea", 10.0, 1000.0, 600.0, 1000L),
            SaleLineAnalyticsRow("s2", "p2", "Soap", 5.0, 500.0, 400.0, 1000L)
        )
        val margins = BusinessIntelligenceEngine.computeCategoryMargins(lines, products.associateBy { it.id })
        assertEquals(2, margins.size)
        assertEquals("Beverages", margins[0].category)
        assertEquals(40.0, margins[0].marginPercent, 0.01)
        assertEquals(400.0, margins[0].grossProfit, 0.01)

        val snapWithProfit = BusinessIntelligenceEngine.compute(
            businessName = "Apex Mart",
            period = ReportPeriod.WEEK,
            currencySymbol = "₹",
            nowMs = 40L * dayMs,
            currentMetrics = PeriodSalesMetrics(1500.0, 100.0, 1000.0, 0.0, 3),
            previousMetrics = PeriodSalesMetrics(1000.0, 50.0, 700.0, 0.0, 2),
            currentExpenses = 100.0,
            previousExpenses = 50.0,
            periodSales = emptyList(),
            periodLineRows = lines,
            last30DaysLineRows = lines,
            products = products,
            customers = emptyList(),
            creditEntriesAsc = emptyList(),
            includeProfit = true
        )
        assertTrue(snapWithProfit.dailyDigestText.contains("Net Profit:"))
        assertTrue(snapWithProfit.dailyDigestText.contains("Expenses:"))

        val snapHidden = BusinessIntelligenceEngine.compute(
            businessName = "Apex Mart",
            period = ReportPeriod.WEEK,
            currencySymbol = "₹",
            nowMs = 40L * dayMs,
            currentMetrics = PeriodSalesMetrics(1500.0, 100.0, 1000.0, 0.0, 3),
            previousMetrics = PeriodSalesMetrics(1000.0, 50.0, 700.0, 0.0, 2),
            currentExpenses = 100.0,
            previousExpenses = 50.0,
            periodSales = emptyList(),
            periodLineRows = lines,
            last30DaysLineRows = lines,
            products = products,
            customers = emptyList(),
            creditEntriesAsc = emptyList(),
            includeProfit = false
        )
        assertFalse(snapHidden.dailyDigestText.contains("Net Profit:"))
        assertFalse(snapHidden.dailyDigestText.contains("Expenses:"))
    }

    @Test
    fun receivablesAging_usesFifoForOverdueBuckets() {
        val now = 100L * dayMs
        val c1 = testCustomer("c1", "Old Unpaid")
        val c2 = testCustomer("c2", "Recent Paid Old")
        val entries = listOf(
            // c1 owes 500 from 45 days ago -> 31-60d bucket & overdue
            CreditLedgerEntity(
                id = "l1", idempotencyKey = "k1", orgId = orgId, branchId = branchId,
                customerId = "c1", customerName = "Old Unpaid", entryType = "SALE_CREDIT",
                debit = 500.0, credit = 0.0, employeeId = "emp_1", employeeName = "Owner",
                createdAtMs = now - 45L * dayMs
            ),
            // c2 owed 300 65 days ago, paid 300, then owed 200 4 days ago -> 0-7d bucket, NOT overdue
            CreditLedgerEntity(
                id = "l2", idempotencyKey = "k2", orgId = orgId, branchId = branchId,
                customerId = "c2", customerName = "Recent Paid Old", entryType = "SALE_CREDIT",
                debit = 300.0, credit = 0.0, employeeId = "emp_1", employeeName = "Owner",
                createdAtMs = now - 65L * dayMs
            ),
            CreditLedgerEntity(
                id = "l3", idempotencyKey = "k3", orgId = orgId, branchId = branchId,
                customerId = "c2", customerName = "Recent Paid Old", entryType = "PAYMENT",
                debit = 0.0, credit = 300.0, employeeId = "emp_1", employeeName = "Owner",
                createdAtMs = now - 50L * dayMs
            ),
            CreditLedgerEntity(
                id = "l4", idempotencyKey = "k4", orgId = orgId, branchId = branchId,
                customerId = "c2", customerName = "Recent Paid Old", entryType = "SALE_CREDIT",
                debit = 200.0, credit = 0.0, employeeId = "emp_1", employeeName = "Owner",
                createdAtMs = now - 4L * dayMs
            )
        )

        val (buckets, total, overdue) = BusinessIntelligenceEngine.computeReceivablesAging(listOf(c1, c2), entries, now)
        assertEquals(700.0, total, 0.01)
        assertEquals(1, overdue)
        assertEquals(200.0, buckets.single { it.label == "0-7d" }.amount, 0.01)
        assertEquals(500.0, buckets.single { it.label == "31-60d" }.amount, 0.01)
    }

    @Test
    fun financeRepository_loadInsights_queriesRoomSafely() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val now = 200L * dayMs
            db.productDao().insert(testProduct("p1", "Coffee", category = "Beverages", stockQty = 2.0, minStock = 5.0, purchasePrice = 100.0, sellingPrice = 180.0))
            db.saleDao().insertSale(testSale("s1", 1800.0, now - 1L * dayMs).copy(taxTotal = 0.0, costTotal = 1000.0))
            db.saleDao().insertItems(
                listOf(
                    SaleItemEntity(
                        id = "si1",
                        saleId = "s1",
                        productId = "p1",
                        productName = "Coffee",
                        qty = 10.0,
                        unitCostSnapshot = 100.0,
                        unitPriceSnapshot = 180.0,
                        lineTotal = 1800.0
                    )
                )
            )
            db.expenseDao().insert(
                ExpenseEntity(
                    id = "e1",
                    orgId = orgId,
                    branchId = branchId,
                    category = "UTILITIES",
                    title = "Power",
                    amount = 200.0,
                    paymentMode = "CASH",
                    employeeId = "emp_1",
                    employeeName = "Owner",
                    incurredAtMs = now - 1L * dayMs,
                    createdAtMs = now - 1L * dayMs
                )
            )

            val repo = FinanceRepository(db)
            val snap = repo.loadInsights(orgId, "Roast Hub", ReportPeriod.WEEK, "₹", includeProfit = true, nowMs = now)
            assertNotNull(snap)
            assertEquals(1800.0, snap.currentMetrics.grossSales, 0.01)
            assertEquals(200.0, snap.currentExpenses, 0.01)
            assertEquals(600.0, snap.netProfitDelta.currentValue, 0.01)
            assertEquals("Beverages", snap.categoryMargins.first().category)
            assertEquals("p1", snap.reorderForecast.first().productId)
            assertTrue(snap.dailyDigestText.contains("Roast Hub"))
        } finally {
            db.close()
        }
    }
}
