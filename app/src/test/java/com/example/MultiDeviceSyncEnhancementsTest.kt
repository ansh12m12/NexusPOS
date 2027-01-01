package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.cloud.CloudSaleBundle
import com.example.core.cloud.CloudSyncBackend
import com.example.core.cloud.CustomerSyncResolver
import com.example.core.cloud.HeldBillSyncCodec
import com.example.core.cloud.MultiDeviceSyncEngine
import com.example.core.cloud.RemoteHeldBillRecord
import com.example.core.cloud.SalePayloadCodec
import com.example.core.cloud.StockReplayResolver
import com.example.core.cloud.SyncCompressionCodec
import com.example.core.cloud.SyncRetentionPolicy
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.HeldBillEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SaleItemEntity
import com.example.core.database.StockMovementEntity
import com.example.core.database.SyncConflictEntity
import com.example.core.database.SyncQueueEntity
import com.example.core.datastore.AppPreferences
import com.example.core.domain.DomainEventBus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MultiDeviceSyncEnhancementsTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var prefs: AppPreferences
    private lateinit var eventBus: DomainEventBus
    private lateinit var cloud: DeltaFakeCloud
    private lateinit var engine: MultiDeviceSyncEngine

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = AppPreferences(context)
        eventBus = DomainEventBus()
        cloud = DeltaFakeCloud()
        engine = MultiDeviceSyncEngine(db = db, cloud = cloud, prefs = prefs, eventBus = eventBus)
    }

    @After
    fun tearDown() {
        engine.stop()
        db.close()
    }

    @Test
    fun syncCompressionCodec_compressesLargePayloadsAndDecodesPlainJson() {
        val small = """[{"id":"1","name":"Tea"}]"""
        assertEquals(small, SyncCompressionCodec.compressIfBeneficial(small))
        assertFalse(SyncCompressionCodec.isCompressed(small))

        val large = (1..80).joinToString(prefix = "[", postfix = "]") { idx ->
            """{"id":"item_$idx","productName":"Organic Arabica Coffee Beans","sku":"COF-$idx","qty":2.0}"""
        }
        val compressed = SyncCompressionCodec.compressIfBeneficial(large)
        assertTrue(SyncCompressionCodec.isCompressed(compressed))
        assertTrue(compressed.length < large.length)
        assertEquals(large, SyncCompressionCodec.decompressIfNeeded(compressed))
        assertEquals(small, SyncCompressionCodec.decompressIfNeeded(small))
    }

    @Test
    fun salePayloadCodec_compressesWholesaleInvoiceAndRoundTrips() {
        val items = (1..40).map { i ->
            SaleItemEntity(
                id = "si_$i",
                saleId = "sale_bulk",
                productId = "prod_$i",
                productName = "Wholesale Detergent Pack $i",
                sku = "WH-DET-$i",
                qty = 3.0,
                unitPriceSnapshot = 240.0,
                unitCostSnapshot = 190.0,
                lineTotal = 720.0
            )
        }
        val encoded = SalePayloadCodec.encodeItems(items)
        assertTrue(SyncCompressionCodec.isCompressed(encoded))
        val decoded = SalePayloadCodec.decodeItems(encoded, "sale_bulk")
        assertEquals(40, decoded.size)
        assertEquals("Wholesale Detergent Pack 1", decoded.first().productName)
        assertEquals("Wholesale Detergent Pack 40", decoded.last().productName)
    }

    @Test
    fun fieldLevelMerge_preservesNonOverlappingEditsAndFlagsSameFieldCollisions() {
        val local = ProductEntity(
            id = "p_1",
            orgId = "org_1",
            name = "Filter Coffee",
            sku = "FC-1",
            barcode = "8901111111111",
            tags = "hot,morning",
            sellingPrice = 120.0,
            stockQty = 10.0,
            imageUri = "content://local/fc.jpg",
            createdAtMs = 1_000L,
            updatedAtMs = 10_000L
        )
        val remote = ProductEntity(
            id = "p_1",
            orgId = "org_1",
            name = "Filter Coffee",
            sku = "FC-1",
            barcode = "",
            description = "Fresh south Indian brew",
            tags = "morning,signature",
            sellingPrice = 135.0,
            stockQty = 99.0,
            createdAtMs = 1_000L,
            updatedAtMs = 12_000L
        )
        val result = StockReplayResolver.mergeProductWithConflicts(local, remote, replayedStockQty = 8.0)
        assertEquals(135.0, result.merged.sellingPrice, 0.0001)
        assertEquals("8901111111111", result.merged.barcode)
        assertEquals("Fresh south Indian brew", result.merged.description)
        assertEquals("content://local/fc.jpg", result.merged.imageUri)
        assertEquals(8.0, result.merged.stockQty, 0.0001)
        assertTrue(result.merged.tags.contains("hot") && result.merged.tags.contains("signature"))
        assertNotNull(result.conflict)
        assertEquals(listOf("sellingPrice"), result.conflict!!.conflictingFields)

        val localCust = CustomerEntity(
            id = "c_1",
            orgId = "org_1",
            customerCode = "C01",
            name = "Meera",
            phone = "9876543210",
            gstin = "24AAAPL1234C1Z1",
            photoPath = "/local/meera.jpg",
            creditLimit = 2000.0,
            createdAtMs = 1_000L,
            updatedAtMs = 50_000L
        )
        val remoteCust = CustomerEntity(
            id = "c_1",
            orgId = "org_1",
            customerCode = "C01",
            name = "Meera Patel",
            phone = "9876543210",
            email = "meera@shop.com",
            creditLimit = 5000.0,
            createdAtMs = 1_000L,
            updatedAtMs = 55_000L
        )
        val custMerge = CustomerSyncResolver.mergeCustomerWithConflicts(localCust, remoteCust)
        assertEquals("Meera Patel", custMerge.merged.name)
        assertEquals("24AAAPL1234C1Z1", custMerge.merged.gstin)
        assertEquals("meera@shop.com", custMerge.merged.email)
        assertEquals("/local/meera.jpg", custMerge.merged.photoPath)
        assertNotNull(custMerge.conflict)
        assertTrue(custMerge.conflict!!.conflictingFields.contains("creditLimit"))
    }

    @Test
    fun runDeltaSync_usesWatermarks_logsConflicts_syncsHeldBills_andPrunesRetention() = runBlocking {
        val orgId = "org_delta_test"
        val now = System.currentTimeMillis()
        val oldTime = now - (SyncRetentionPolicy.CONFLICT_LOG_RETENTION_DAYS + 5) * SyncRetentionPolicy.DAY_MS

        // Seed stale synced queue row & stale resolved conflict row
        db.syncQueueDao().enqueue(
            SyncQueueEntity(
                id = "sq_old",
                idempotencyKey = "k_old",
                orgId = orgId,
                entityType = "PRODUCT",
                entityId = "p_old",
                operation = "UPSERT",
                payloadJson = "{}",
                status = "SYNCED",
                createdAtMs = oldTime
            )
        )
        db.syncConflictDao().insert(
            SyncConflictEntity(
                id = "sc_old",
                orgId = orgId,
                entityType = "PRODUCT",
                entityId = "p_old",
                localVersion = oldTime,
                serverVersion = oldTime,
                localJson = "{}",
                serverJson = "{}",
                status = "ACCEPTED_CLOUD",
                createdAtMs = oldTime,
                resolvedAtMs = oldTime
            )
        )

        // Seed watermark so runDeltaSync runs in DELTA mode
        prefs.updateSyncWatermark(orgId, "products", 100_000L)
        prefs.updateSyncWatermark(orgId, "held_bills", 100_000L)
        prefs.setSyncLastPushMs(orgId, 100_000L)

        // Seed local product that will collide with remote product inside conflict window
        db.productDao().upsertFromSync(
            ProductEntity(
                id = "p_collide",
                orgId = orgId,
                name = "Croissant",
                sku = "CR-1",
                sellingPrice = 80.0,
                stockQty = 5.0,
                createdAtMs = 1_000L,
                updatedAtMs = 101_000L
            )
        )
        cloud.deltaProducts = listOf(
            ProductEntity(
                id = "p_collide",
                orgId = orgId,
                name = "Croissant",
                sku = "CR-1",
                sellingPrice = 95.0,
                stockQty = 5.0,
                createdAtMs = 1_000L,
                updatedAtMs = 105_000L
            )
        )

        // Seed local held bill that gets resumed tombstone from Counter 1
        val heldLocal = HeldBillEntity(
            id = "hold_shared",
            orgId = orgId,
            branchId = "br_1",
            label = "Table 2",
            cartJson = HeldBillSyncCodec.encodeCartJson("[]"),
            cashierName = "Bob",
            createdAtMs = 99_000L
        )
        db.heldBillDao().upsert(heldLocal)
        cloud.deltaHeldBills = listOf(
            RemoteHeldBillRecord(
                bill = heldLocal,
                status = RemoteHeldBillRecord.STATUS_RESUMED,
                updatedAtMs = 106_000L
            ),
            RemoteHeldBillRecord(
                bill = heldLocal.copy(id = "hold_new", label = "Table 9"),
                status = RemoteHeldBillRecord.STATUS_ACTIVE,
                updatedAtMs = 107_000L
            )
        )

        val status = engine.runDeltaSync(orgId).getOrThrow()
        assertEquals("DELTA", status.lastSyncMode)
        assertEquals(100_000L - SyncRetentionPolicy.WATERMARK_OVERLAP_MS, cloud.lastProductsSinceMs)
        assertEquals(1, db.syncConflictDao().countOpen(orgId))
        assertNull(db.heldBillDao().getById("hold_shared"))
        assertNotNull(db.heldBillDao().getById("hold_new"))
        assertEquals(2, status.lastPrunedCount)
        assertEquals(1, db.heldBillDao().observeAll(orgId).first().size)
    }
}

private class DeltaFakeCloud : CloudSyncBackend {
    override val providerName: String = "DeltaFake"
    var lastProductsSinceMs: Long = -1L
    var deltaProducts: List<ProductEntity> = emptyList()
    var deltaHeldBills: List<RemoteHeldBillRecord> = emptyList()

    override suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String) = Result.success(Unit)
    override suspend fun upsertBranch(branch: BranchEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun fetchUserOrgId(userId: String) = Result.success<String?>(null)

    override suspend fun fetchProductsSince(orgId: String, sinceMs: Long): Result<List<ProductEntity>> {
        lastProductsSinceMs = sinceMs
        return Result.success(deltaProducts)
    }

    override suspend fun fetchHeldBillsSince(orgId: String, sinceMs: Long): Result<List<RemoteHeldBillRecord>> =
        Result.success(deltaHeldBills)

    override suspend fun pushHeldBill(record: RemoteHeldBillRecord) = Result.success(Unit)
    override suspend fun fetchStockMovementsSince(orgId: String, sinceMs: Long) = Result.success(emptyList<StockMovementEntity>())
    override suspend fun fetchSalesSince(orgId: String, sinceMs: Long) = Result.success(emptyList<CloudSaleBundle>())
}
