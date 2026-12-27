package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.config.BusinessPreset
import com.example.core.config.FeatureFlags
import com.example.core.data.DiningOrderLine
import com.example.core.data.RestaurantRepository
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SaleEntity
import com.example.ui.components.ChartRange
import com.example.ui.components.aggregateRevenueBuckets
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase9FlagshipAndRestaurantTest {

    @Test
    fun featureFlagsPresetsAndSettingsRoundTrip() {
        val restFlags = FeatureFlags.forPreset(BusinessPreset.RESTAURANT_CAFE)
        assertTrue(restFlags.restaurantMode)
        assertTrue(restFlags.tablesEnabled)
        assertTrue(restFlags.kotEnabled)
        assertFalse(restFlags.pharmacyMode)
        assertFalse(restFlags.creditLedger)

        val entries = restFlags.toSettingEntries("org_1", 1000L)
        val decoded = FeatureFlags.fromSettings(entries)
        assertEquals(restFlags, decoded)

        val minimal = FeatureFlags.forPreset(BusinessPreset.MINIMAL_COUNTER)
        assertFalse(minimal.restaurantMode)
        assertFalse(minimal.loyalty)
        assertFalse(minimal.suppliersPo)
        assertFalse(minimal.financeReports)
        assertEquals(0, minimal.activeModuleCount)
    }

    @Test
    fun restaurantTablesKotDeltaTransferMergeAndSettlement() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RestaurantRepository(db)
            val orgId = "org_rest"
            val brId = "br_rest_1"

            repo.ensureStarterTablesIfEmpty(orgId, brId)
            val tables = repo.observeTables(orgId, brId).first()
            assertEquals(6, tables.size)
            val t1 = tables.first { it.label == "T1" }
            val t2 = tables.first { it.label == "T2" }
            val t3 = tables.first { it.label == "T3" }

            // Open order on T1
            val order = repo.openOrGetOrderForTable(orgId, brId, t1.id, 3, "Chef Ari").getOrThrow()
            assertEquals("DINE_IN", order.orderType)

            // Dispatch delta KOT grouped by station (KITCHEN + BAR)
            val lines = listOf(
                DiningOrderLine(productId = "p1", productName = "Paneer Tikka", unitPrice = 280.0, qty = 2.0, station = "KITCHEN", modifiersSummary = "Extra Spicy"),
                DiningOrderLine(productId = "p2", productName = "Cold Brew", unitPrice = 160.0, qty = 1.0, station = "BAR", kitchenNote = "No ice")
            )
            val tickets = repo.dispatchKotForOrder(
                orgId = orgId,
                branchId = brId,
                orderId = order.id,
                orderType = "DINE_IN",
                tableId = t1.id,
                tableLabel = t1.label,
                guestCount = 3,
                waiterName = "Ari",
                lines = lines,
                serviceChargePercent = 5.0,
                tipAmount = 40.0
            ).getOrThrow()
            assertEquals(2, tickets.size)

            val kitchenTicket = tickets.first { it.station == "KITCHEN" }
            val kitchenItems = db.kotDao().getItemsForTicket(kitchenTicket.id)
            val slip = repo.formatKotSlipText(kitchenTicket, kitchenItems, "Spice Garden")
            assertTrue(slip.contains("Paneer Tikka"))
            assertTrue(slip.contains("Extra Spicy"))

            // Advance KOT status
            repo.advanceKotStatus(kitchenTicket.id, "PREPARING")
            repo.advanceKotStatus(kitchenTicket.id, "READY")

            // Transfer T1 -> T2
            repo.transferTable(t1.id, t2.id).getOrThrow()
            val afterTransferT1 = db.restaurantTableDao().getById(t1.id)!!
            val afterTransferT2 = db.restaurantTableDao().getById(t2.id)!!
            assertEquals("AVAILABLE", afterTransferT1.status)
            assertEquals("OCCUPIED", afterTransferT2.status)

            // Open order on T3 and merge into T2
            val ord3 = repo.openOrGetOrderForTable(orgId, brId, t3.id, 2, "Ari").getOrThrow()
            repo.dispatchKotForOrder(
                orgId, brId, ord3.id, "DINE_IN", t3.id, t3.label, 2, "Ari",
                listOf(DiningOrderLine(productId = "p3", productName = "Garlic Naan", unitPrice = 70.0, qty = 3.0))
            ).getOrThrow()
            repo.mergeTables(t3.id, t2.id).getOrThrow()
            val mergedTable = db.restaurantTableDao().getById(t2.id)!!
            assertEquals(5, mergedTable.guestCount)
            assertEquals("AVAILABLE", db.restaurantTableDao().getById(t3.id)!!.status)

            // Settle order clears table occupancy
            repo.markOrderSettled(order.id, "sale_1")
            assertEquals("AVAILABLE", db.restaurantTableDao().getById(t2.id)!!.status)
        } finally {
            db.close()
        }
    }

    @Test
    fun chartBucketAggregationMatchesRealInvoiceTotals() {
        val now = System.currentTimeMillis()
        val invoices = listOf(
            SaleEntity(
                id = "s1", orgId = "o", branchId = "b", invoiceNo = "INV-1",
                status = "COMPLETED", cashierId = "c", cashierName = "C",
                grandTotal = 450.0, createdAtMs = now - 60_000L, updatedAtMs = now
            ),
            SaleEntity(
                id = "s2", orgId = "o", branchId = "b", invoiceNo = "INV-2",
                status = "VOIDED", cashierId = "c", cashierName = "C",
                grandTotal = 999.0, createdAtMs = now - 30_000L, updatedAtMs = now
            )
        )
        val weekBuckets = aggregateRevenueBuckets(invoices, ChartRange.WEEK, now)
        assertEquals(7, weekBuckets.size)
        assertEquals(450.0, weekBuckets.sumOf { it.revenue }, 0.01)

        val monthBuckets = aggregateRevenueBuckets(invoices, ChartRange.MONTH, now)
        assertEquals(4, monthBuckets.size)
        assertEquals(450.0, monthBuckets.sumOf { it.revenue }, 0.01)
    }
}
