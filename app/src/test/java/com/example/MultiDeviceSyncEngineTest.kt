package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.cloud.CloudSaleBundle
import com.example.core.cloud.CloudSyncBackend
import com.example.core.cloud.MultiDeviceSyncEngine
import com.example.core.cloud.SalePayloadCodec
import com.example.core.cloud.ShopCodeGenerator
import com.example.core.cloud.ShopCodeInfo
import com.example.core.cloud.StockReplayResolver
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SaleEntity
import com.example.core.database.SaleItemEntity
import com.example.core.database.SalePaymentEntity
import com.example.core.database.StockMovementEntity
import com.example.core.datastore.AppPreferences
import com.example.core.domain.DomainEventBus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MultiDeviceSyncEngineTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var prefs: AppPreferences
    private lateinit var eventBus: DomainEventBus
    private lateinit var fakeCloud: InMemoryMultiDeviceCloud
    private lateinit var engine: MultiDeviceSyncEngine

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = AppPreferences(context)
        eventBus = DomainEventBus()
        fakeCloud = InMemoryMultiDeviceCloud()
        engine = MultiDeviceSyncEngine(db, fakeCloud, prefs, eventBus)
    }

    @After
    fun tearDown() {
        engine.stop()
        db.close()
    }

    @Test
    fun shopCodeGenerator_producesValidNormalizedUnambiguousCodes() {
        repeat(25) {
            val code = ShopCodeGenerator.generate(6)
            assertEquals(6, code.length)
            assertTrue(ShopCodeGenerator.isValid(code))
            assertFalse(code.contains('0') || code.contains('O') || code.contains('1') || code.contains('I'))
        }
        assertEquals("K7M4P9", ShopCodeGenerator.normalize(" k7m-4p9 "))
        assertFalse(ShopCodeGenerator.isValid("AB12"))
    }

    @Test
    fun salePayloadCodec_roundTripsAndSanitizesNonFiniteNumbers() {
        val items = listOf(
            SaleItemEntity(
                id = "si_1",
                saleId = "sale_1",
                productId = "p_1",
                productName = "Cappuccino",
                sku = "CAP-1",
                qty = 2.0,
                unitCostSnapshot = 60.0,
                unitPriceSnapshot = 150.0,
                discountAmount = Double.NaN,
                taxAmount = 15.0,
                lineTotal = Double.POSITIVE_INFINITY,
                conversionFactor = 0.0
            )
        )
        val payments = listOf(
            SalePaymentEntity(
                id = "sp_1",
                saleId = "sale_1",
                orgId = "org_1",
                branchId = "br_1",
                method = "UPI",
                amount = 315.0,
                reference = "TXN99",
                createdAtMs = 1000L
            )
        )
        val decodedItems = SalePayloadCodec.decodeItems(SalePayloadCodec.encodeItems(items), "sale_1")
        val decodedPayments = SalePayloadCodec.decodePayments(SalePayloadCodec.encodePayments(payments), "sale_1", "org_1")

        assertEquals(1, decodedItems.size)
        assertEquals("Cappuccino", decodedItems[0].productName)
        assertEquals(0.0, decodedItems[0].discountAmount, 0.0001)
        assertEquals(0.0, decodedItems[0].lineTotal, 0.0001)
        assertEquals(1.0, decodedItems[0].conversionFactor, 0.0001)
        assertEquals(1, decodedPayments.size)
        assertEquals("UPI", decodedPayments[0].method)
        assertEquals(315.0, decodedPayments[0].amount, 0.0001)
    }

    @Test
    fun stockReplayResolver_latestMetadataWinsAndPreservesImageAndReplayedStock() {
        val local = sampleProduct(id = "p_1", name = "Old Name", price = 100.0, stockQty = 5.0, updatedAtMs = 2000L)
            .copy(imageUri = "content://local/latte.jpg")
        val newerRemote = sampleProduct(id = "p_1", name = "Oat Latte", price = 180.0, stockQty = 99.0, updatedAtMs = 3000L)
            .copy(imageUri = "")
        val olderRemote = sampleProduct(id = "p_1", name = "Stale Latte", price = 90.0, stockQty = 1.0, updatedAtMs = 1000L)

        val mergedNewer = StockReplayResolver.mergeProductMetadata(local, newerRemote, replayedStockQty = 7.0)
        assertEquals("Oat Latte", mergedNewer.name)
        assertEquals(180.0, mergedNewer.sellingPrice, 0.0001)
        assertEquals("content://local/latte.jpg", mergedNewer.imageUri)
        assertEquals(7.0, mergedNewer.stockQty, 0.0001)

        val mergedOlder = StockReplayResolver.mergeProductMetadata(local, olderRemote, replayedStockQty = 7.0)
        assertEquals("Old Name", mergedOlder.name)
        assertEquals(7.0, mergedOlder.stockQty, 0.0001)
    }

    @Test
    fun concurrentStockMovementReplay_deduplicatesAndRecomputesDeterministicStock() = runBlocking {
        db.productDao().upsertFromSync(sampleProduct(id = "p_1", name = "Croissant", price = 90.0, stockQty = 10.0, updatedAtMs = 1000L))

        val opening = sampleMove("mv_open", "key_open", "p_1", qtyDelta = 10.0, createdAtMs = 100L)
        val deviceASale = sampleMove("mv_a", "key_sale_a", "p_1", qtyDelta = -2.0, createdAtMs = 200L)
        val deviceBSale = sampleMove("mv_b", "key_sale_b", "p_1", qtyDelta = -3.0, createdAtMs = 205L)
        // Duplicate delivery with same idempotencyKey
        val duplicateDeviceA = sampleMove("mv_a_dup", "key_sale_a", "p_1", qtyDelta = -2.0, createdAtMs = 210L)

        engine.applyRemoteStockMovements("org_1", listOf(opening, deviceASale, deviceBSale, duplicateDeviceA))
        val replayed = db.productDao().getById("p_1")!!
        assertEquals(5.0, replayed.stockQty, 0.0001)
        assertEquals(3, db.stockMovementDao().countForProduct("p_1"))

        // Re-delivering the same batch is a no-op
        engine.applyRemoteStockMovements("org_1", listOf(opening, deviceASale, deviceBSale))
        assertEquals(5.0, db.productDao().getById("p_1")!!.stockQty, 0.0001)
    }

    @Test
    fun runFullSync_uploadsLocalPullsRemoteAndRetriesQueuedFailures() = runBlocking {
        val localProd = sampleProduct(id = "p_local", name = "Espresso", price = 110.0, stockQty = 10.0, updatedAtMs = 1000L)
        db.productDao().upsertFromSync(localProd)
        db.stockMovementDao().insertIgnore(sampleMove("mv_1", "k_1", "p_local", qtyDelta = 10.0, createdAtMs = 100L))

        val remoteProd = sampleProduct(id = "p_remote", name = "Muffin", price = 85.0, stockQty = 12.0, updatedAtMs = 2000L)
        fakeCloud.remoteProducts.value = listOf(remoteProd)
        fakeCloud.remoteMoves.value = listOf(sampleMove("mv_r1", "k_r1", "p_remote", qtyDelta = 12.0, createdAtMs = 120L))

        val localSale = sampleSale("s_1", updatedAtMs = 1500L)
        db.saleDao().upsertSaleFromSync(localSale)

        val result = engine.runFullSync("org_1")
        assertTrue(result.isSuccess)
        assertEquals("Muffin", db.productDao().getById("p_remote")?.name)
        assertEquals(12.0, db.productDao().getById("p_remote")?.stockQty ?: -1.0, 0.0001)
        assertTrue(fakeCloud.pushedProducts.containsKey("p_local"))
        assertTrue(fakeCloud.pushedSales.containsKey("s_1"))

        // Simulate offline failure then reconnect retry
        fakeCloud.failNextPushes = true
        val failedPush = engine.enqueueAndPushProduct("org_1", "p_local")
        assertTrue(failedPush.isFailure)
        val pendingAfterFail = db.syncQueueDao().getPendingBatch("org_1", 10)
        assertEquals(1, pendingAfterFail.size)
        assertEquals("FAILED", pendingAfterFail[0].status)
        assertEquals(1, pendingAfterFail[0].retryCount)

        // Force retry window open and verify retry succeeds
        db.syncQueueDao().updateStatus(pendingAfterFail[0].id, "FAILED", 1, "temp error", 0L)
        fakeCloud.failNextPushes = false
        val flushed = engine.flushRetryQueue("org_1")
        assertEquals(1, flushed)
        assertEquals(0, db.syncQueueDao().getPendingBatch("org_1", 10).size)
    }

    private fun sampleProduct(
        id: String,
        name: String,
        price: Double,
        stockQty: Double,
        updatedAtMs: Long
    ) = ProductEntity(
        id = id,
        orgId = "org_1",
        name = name,
        sku = "SKU-$id",
        sellingPrice = price,
        stockQty = stockQty,
        createdAtMs = 100L,
        updatedAtMs = updatedAtMs
    )

    private fun sampleMove(
        id: String,
        key: String,
        productId: String,
        qtyDelta: Double,
        createdAtMs: Long
    ) = StockMovementEntity(
        id = id,
        idempotencyKey = key,
        orgId = "org_1",
        branchId = "br_1",
        productId = productId,
        productName = "Item",
        refType = "SALE",
        qtyDelta = qtyDelta,
        balanceAfter = 0.0,
        employeeId = "emp_1",
        employeeName = "Barista",
        createdAtMs = createdAtMs
    )

    private fun sampleSale(id: String, updatedAtMs: Long) = SaleEntity(
        id = id,
        orgId = "org_1",
        branchId = "br_1",
        invoiceNo = "INV-1",
        cashierId = "emp_1",
        cashierName = "Barista",
        subtotal = 110.0,
        grandTotal = 110.0,
        paidTotal = 110.0,
        createdAtMs = 1000L,
        updatedAtMs = updatedAtMs
    )
}

private class InMemoryMultiDeviceCloud : CloudSyncBackend {
    override val providerName: String = "InMemoryFake"
    val pushedProducts = LinkedHashMap<String, ProductEntity>()
    val pushedMoves = LinkedHashMap<String, StockMovementEntity>()
    val pushedSales = LinkedHashMap<String, CloudSaleBundle>()
    val remoteProducts = MutableStateFlow<List<ProductEntity>>(emptyList())
    val remoteMoves = MutableStateFlow<List<StockMovementEntity>>(emptyList())
    val remoteSales = MutableStateFlow<List<CloudSaleBundle>>(emptyList())
    var failNextPushes = false

    override suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun deleteOrganisation(orgId: String, ownerUid: String) = Result.success(Unit)
    override suspend fun fetchUserOrganisations(ownerUid: String) = Result.success(emptyList<OrganisationEntity>())
    override suspend fun upsertBranch(branch: BranchEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun upsertUserOrgLink(userUid: String, orgId: String, role: String) = Result.success(Unit)
    override suspend fun fetchUserOrgId(userUid: String) = Result.success<String?>(null)

    override suspend fun createShopCode(
        code: String,
        orgId: String,
        ownerUid: String,
        orgName: String,
        defaultRole: String,
        expiresAtMs: Long
    ) = Result.success(ShopCodeInfo(code, orgId, ownerUid, orgName, defaultRole, true, expiresAtMs))

    override suspend fun pushProduct(product: ProductEntity): Result<Unit> {
        if (failNextPushes) return Result.failure(IllegalStateException("Network offline"))
        pushedProducts[product.id] = product
        return Result.success(Unit)
    }

    override suspend fun pushStockMovement(movement: StockMovementEntity): Result<Unit> {
        if (failNextPushes) return Result.failure(IllegalStateException("Network offline"))
        pushedMoves[movement.id] = movement
        return Result.success(Unit)
    }

    override suspend fun pushSale(bundle: CloudSaleBundle): Result<Unit> {
        if (failNextPushes) return Result.failure(IllegalStateException("Network offline"))
        pushedSales[bundle.sale.id] = bundle
        return Result.success(Unit)
    }

    override suspend fun fetchProducts(orgId: String) = Result.success(remoteProducts.value)
    override suspend fun fetchStockMovements(orgId: String) = Result.success(remoteMoves.value)
    override suspend fun fetchSales(orgId: String) = Result.success(remoteSales.value)
    override fun observeRemoteProducts(orgId: String): Flow<List<ProductEntity>> = remoteProducts
    override fun observeRemoteStockMovements(orgId: String): Flow<List<StockMovementEntity>> = remoteMoves
    override fun observeRemoteSales(orgId: String): Flow<List<CloudSaleBundle>> = remoteSales
}
