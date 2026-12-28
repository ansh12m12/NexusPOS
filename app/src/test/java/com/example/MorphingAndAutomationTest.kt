package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.DomainEventTimelineSubscriber
import com.example.core.database.ProductEntity
import com.example.core.database.RecordActivityEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.domain.DomainEvent
import com.example.core.domain.DomainEventBus
import com.example.core.domain.SmartReorderHelper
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
class MorphingAndAutomationTest {

    private fun product(
        id: String,
        name: String,
        stock: Double,
        min: Double,
        max: Double,
        tags: String = ""
    ) = ProductEntity(
        id = id,
        orgId = "org_1",
        name = name,
        sku = "SKU-$id",
        barcode = "",
        imageUri = "",
        categoryName = "General",
        brandName = "",
        supplierId = "",
        description = "",
        purchasePrice = 50.0,
        sellingPrice = 80.0,
        wholesalePrice = 70.0,
        mrp = 90.0,
        taxRatePercent = 0.0,
        hsnCode = "",
        unit = "PCS",
        minStock = min,
        maxStock = max,
        stockQty = stock,
        tags = tags,
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    @Test
    fun smartReorderSelectsLowAndTaggedItemsAndCalculatesPoQty() {
        val ok = product("1", "Healthy", stock = 20.0, min = 5.0, max = 30.0)
        val low = product("2", "Low Tea", stock = 3.0, min = 5.0, max = 25.0)
        val tagged = product("3", "Seasonal", stock = 12.0, min = 5.0, max = 20.0, tags = "Reorder Soon,Fast Mover")
        val oversold = product("4", "Oversold Milk", stock = -2.0, min = 5.0, max = 15.0)

        assertFalse(SmartReorderHelper.isReorderCandidate(ok))
        assertTrue(SmartReorderHelper.isReorderCandidate(low))
        assertTrue(SmartReorderHelper.isReorderCandidate(tagged))
        assertTrue(SmartReorderHelper.isReorderCandidate(oversold))

        assertEquals(22.0, SmartReorderHelper.suggestedOrderQty(low), 0.001)
        assertEquals(17.0, SmartReorderHelper.suggestedOrderQty(oversold), 0.001)

        val lines = SmartReorderHelper.buildReorderPoLines(listOf(ok, low, tagged, oversold))
        assertEquals(3, lines.size)
        // High-priority (oversold & Fast Mover/Reorder Soon) should appear before plain low stock
        assertEquals("4", lines.first().productId)
    }

    @Test
    fun domainEventTimelineSubscriberLogsSaleAndPoLifecycleEntries() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val subscriber = DomainEventTimelineSubscriber(db, DomainEventBus())
            subscriber.handleEvent(DomainEvent.SaleSubmitted("org_1", "sale_1", "INV-101", 450.0), nowMs = 100L)
            subscriber.handleEvent(DomainEvent.SaleCancelled("org_1", "sale_1", "INV-101"), nowMs = 200L)
            subscriber.handleEvent(
                DomainEvent.SaleReturned("org_1", "sale_1", "INV-101", 120.0, "CASH", "Damaged pack"),
                nowMs = 250L
            )
            subscriber.handleEvent(DomainEvent.PoReceived("org_1", "po_1", "PO-009"), nowMs = 300L)
            subscriber.handleEvent(
                DomainEvent.CustomerPaymentRecorded("org_1", "cust_1", 500.0, "UPI", false, 200.0),
                nowMs = 350L
            )
            subscriber.handleEvent(
                DomainEvent.ReminderSent("org_1", "cust_1", "Asha", 200.0, "SMS"),
                nowMs = 400L
            )

            val saleNotes = db.recordActivityDao()
                .observeForRecord("org_1", RecordActivityEntity.ENTITY_SALE, "sale_1")
                .first()
            assertEquals(3, saleNotes.size)
            assertTrue(saleNotes.all { it.activityType == RecordActivityEntity.TYPE_STATUS })
            assertTrue(saleNotes.any { it.summary.contains("INV-101") && it.summary.contains("Cancelled") })
            assertTrue(saleNotes.any { it.summary.contains("Returned") && it.summary.contains("Damaged pack") })

            val poNotes = db.recordActivityDao()
                .observeForRecord("org_1", RecordActivityEntity.ENTITY_PURCHASE_ORDER, "po_1")
                .first()
            assertEquals(1, poNotes.size)
            assertTrue(poNotes.first().summary.contains("PO-009"))

            val custNotes = db.recordActivityDao()
                .observeForRecord("org_1", RecordActivityEntity.ENTITY_CUSTOMER, "cust_1")
                .first()
            assertEquals(2, custNotes.size)
            assertTrue(custNotes.any { it.summary.contains("Payment received") && it.summary.contains("UPI") })
            assertTrue(custNotes.any { it.summary.contains("Reminder sent") && it.summary.contains("SMS") })
        } finally {
            db.close()
        }
    }

    @Test
    fun savedFilterPresetRoundTripsPurchaseOrdersScope() {
        val original = listOf(
            com.example.core.config.SavedFilterPreset(
                id = "po_open",
                scope = com.example.core.config.SavedFilterPreset.SCOPE_PURCHASE_ORDERS,
                name = "Open POs",
                filterKey = "OPEN"
            )
        )
        val decoded = com.example.core.config.SavedFilterPreset.decodeList(
            com.example.core.config.SavedFilterPreset.encodeList(original)
        )
        assertEquals(1, decoded.size)
        assertEquals(com.example.core.config.SavedFilterPreset.SCOPE_PURCHASE_ORDERS, decoded.first().scope)
        assertEquals("OPEN", decoded.first().filterKey)
    }
}
