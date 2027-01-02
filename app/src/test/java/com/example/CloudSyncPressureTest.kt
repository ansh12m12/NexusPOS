package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.cloud.CloudSaleBundle
import com.example.core.cloud.CloudSyncBackend
import com.example.core.cloud.MultiDeviceSyncEngine
import com.example.core.cloud.SyncCollectionKey
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SyncQueueEntity
import com.example.core.datastore.AppPreferences
import com.example.core.domain.DomainEventBus
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncPressureTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var prefs: AppPreferences
    private lateinit var eventBus: DomainEventBus
    private lateinit var cloud: PressureFakeCloud
    private val backgroundSyncRequests = AtomicInteger(0)
    private lateinit var engine: MultiDeviceSyncEngine

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = AppPreferences(context)
        eventBus = DomainEventBus()
        cloud = PressureFakeCloud()
        backgroundSyncRequests.set(0)
        engine = MultiDeviceSyncEngine(
            db = db,
            cloud = cloud,
            prefs = prefs,
            eventBus = eventBus,
            onBackgroundSyncNeeded = { backgroundSyncRequests.incrementAndGet() }
        )
    }

    @After
    fun tearDown() {
        engine.stop()
        db.close()
    }

    @Test
    fun deltaSync_doesNotAdvancePushWatermarkWhenPushFails() = runBlocking {
        val orgId = "org_wm_1"
        val initialPushMs = 1_000L
        prefs.updateSyncWatermark(orgId, SyncCollectionKey.PRODUCTS, 1_000L)
        prefs.setSyncLastPushMs(orgId, initialPushMs)

        db.productDao().upsertFromSync(sampleProduct(orgId, "p_ok", updatedAtMs = 2_000L))
        db.productDao().upsertFromSync(sampleProduct(orgId, "p_fail", updatedAtMs = 2_100L))
        cloud.failingProductIds.add("p_fail")

        val failedRes = engine.runDeltaSync(orgId)
        assertTrue(failedRes.isFailure)
        assertEquals(initialPushMs, prefs.loadSyncWatermarks(orgId).lastPushMs)
        assertTrue(engine.status.value.lastError.contains("upload"))

        // Once the transient failure resolves, the record is still within the push window and retries cleanly.
        cloud.failingProductIds.clear()
        val okRes = engine.runDeltaSync(orgId)
        assertTrue(okRes.isSuccess)
        assertTrue(prefs.loadSyncWatermarks(orgId).lastPushMs > initialPushMs)
        assertTrue(cloud.pushedProducts.contains("p_fail"))
    }

    @Test
    fun deltaSync_propagatesPullFailureAndStillAppliesHealthyCollections() = runBlocking {
        val orgId = "org_pull_1"
        prefs.updateSyncWatermark(orgId, SyncCollectionKey.PRODUCTS, 1_000L)
        prefs.setSyncLastPushMs(orgId, 1_000L)

        cloud.remoteProducts = listOf(sampleProduct(orgId, "p_remote_ok", updatedAtMs = 5_000L))
        cloud.failSalesPull = true

        val res = engine.runDeltaSync(orgId)
        assertTrue(res.isFailure)
        assertTrue(engine.status.value.lastError.contains("sales"))
        // Healthy collection still applied and updated its watermark.
        assertEquals("Item p_remote_ok", db.productDao().getById("p_remote_ok")?.name)
        assertEquals(5_000L, prefs.loadSyncWatermarks(orgId).productsMs)
        assertEquals(0L, engine.status.value.lastSyncedAtMs)
    }

    @Test
    fun concurrentDeltaSync_isSingleFlightGuarded() = runBlocking {
        val orgId = "org_sf_1"
        prefs.updateSyncWatermark(orgId, SyncCollectionKey.PRODUCTS, 1_000L)
        prefs.setSyncLastPushMs(orgId, 1_000L)
        cloud.fetchDelayMs = 150L

        val results = listOf(
            async { engine.runDeltaSync(orgId) },
            async { engine.runDeltaSync(orgId) },
            async { engine.runDeltaSync(orgId) }
        ).awaitAll()

        assertTrue(results.all { it.isSuccess })
        assertEquals(1, cloud.productFetchCount.get())
    }

    @Test
    fun flushRetryQueue_doesNotStarveReadyItemsBehindBackedOffItems() = runBlocking {
        val orgId = "org_q_1"
        val futureBackoff = System.currentTimeMillis() + 600_000L
        repeat(55) { idx ->
            db.syncQueueDao().enqueue(
                SyncQueueEntity(
                    id = "sq_old_$idx",
                    idempotencyKey = "k_old_$idx",
                    orgId = orgId,
                    entityType = "PRODUCT",
                    entityId = "p_old_$idx",
                    operation = "UPSERT",
                    payloadJson = "{}",
                    status = "FAILED",
                    retryCount = 1,
                    lastError = "temp",
                    nextRetryMs = futureBackoff,
                    createdAtMs = 100L + idx
                )
            )
        }
        val readyProduct = sampleProduct(orgId, "p_ready", updatedAtMs = 9_000L)
        db.productDao().upsertFromSync(readyProduct)
        db.syncQueueDao().enqueue(
            SyncQueueEntity(
                id = "sq_ready",
                idempotencyKey = "k_ready",
                orgId = orgId,
                entityType = "PRODUCT",
                entityId = "p_ready",
                operation = "UPSERT",
                payloadJson = "{}",
                status = "PENDING",
                retryCount = 0,
                lastError = "",
                nextRetryMs = 0L,
                createdAtMs = 5_000L
            )
        )

        val flushed = engine.flushRetryQueue(orgId)
        assertEquals(1, flushed)
        assertTrue(cloud.pushedProducts.contains("p_ready"))
    }

    @Test
    fun flushRetryQueue_shortCircuitsAfterRepeatedFailuresAndCoalescesWorkTrigger() = runBlocking {
        val orgId = "org_q_2"
        repeat(10) { idx ->
            db.productDao().upsertFromSync(sampleProduct(orgId, "p_fail_$idx", updatedAtMs = 1_000L + idx))
            cloud.failingProductIds.add("p_fail_$idx")
            db.syncQueueDao().enqueue(
                SyncQueueEntity(
                    id = "sq_f_$idx",
                    idempotencyKey = "k_f_$idx",
                    orgId = orgId,
                    entityType = "PRODUCT",
                    entityId = "p_fail_$idx",
                    operation = "UPSERT",
                    payloadJson = "{}",
                    status = "PENDING",
                    retryCount = 0,
                    lastError = "",
                    nextRetryMs = 0L,
                    createdAtMs = 100L + idx
                )
            )
        }

        val flushed = engine.flushRetryQueue(orgId)
        assertEquals(0, flushed)
        // Stops after 3 consecutive failures instead of firing all 10 doomed requests.
        assertEquals(3, cloud.productPushAttempts.get())
        // Schedules WorkManager retry at most once for the whole batch.
        assertEquals(1, backgroundSyncRequests.get())
    }

    private fun sampleProduct(orgId: String, id: String, updatedAtMs: Long) = ProductEntity(
        id = id,
        orgId = orgId,
        name = "Item $id",
        sku = "SKU-$id",
        sellingPrice = 50.0,
        stockQty = 5.0,
        createdAtMs = 100L,
        updatedAtMs = updatedAtMs
    )
}

private class PressureFakeCloud : CloudSyncBackend {
    override val providerName: String = "PressureFake"
    val failingProductIds = mutableSetOf<String>()
    val pushedProducts = mutableSetOf<String>()
    val productPushAttempts = AtomicInteger(0)
    val productFetchCount = AtomicInteger(0)
    var remoteProducts: List<ProductEntity> = emptyList()
    var failSalesPull: Boolean = false
    var fetchDelayMs: Long = 0L

    override suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String) = Result.success(Unit)
    override suspend fun upsertBranch(branch: BranchEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun fetchUserOrgId(userId: String) = Result.success<String?>(null)

    override suspend fun pushProduct(product: ProductEntity): Result<Unit> {
        productPushAttempts.incrementAndGet()
        if (product.id in failingProductIds) {
            return Result.failure(IllegalStateException("Network unavailable"))
        }
        pushedProducts.add(product.id)
        return Result.success(Unit)
    }

    override suspend fun fetchProducts(orgId: String): Result<List<ProductEntity>> {
        productFetchCount.incrementAndGet()
        if (fetchDelayMs > 0L) delay(fetchDelayMs)
        return Result.success(remoteProducts)
    }

    override suspend fun fetchSales(orgId: String): Result<List<CloudSaleBundle>> =
        if (failSalesPull) Result.failure(IllegalStateException("Sales unavailable"))
        else Result.success(emptyList())
}
