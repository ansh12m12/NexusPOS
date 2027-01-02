package com.example.core.cloud

import androidx.room.withTransaction
import com.example.core.data.ConnectivityMonitor
import com.example.core.data.OperationsRepository
import com.example.core.database.HeldBillEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.StockMovementEntity
import com.example.core.database.SyncConflictEntity
import com.example.core.database.SyncQueueEntity
import com.example.core.datastore.AppPreferences
import com.example.core.diagnostics.AppErrorLogger
import com.example.core.domain.DomainEvent
import com.example.core.domain.DomainEventBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/**
 * Coordinates real-time Firestore incremental listeners (`DocumentChange`),
 * watermarked delta sync, append-only stock/khata replay, field-level merge
 * with conflict logging, shared same-branch held bills, offline retry queue
 * flushing (plus WorkManager handoff), and automatic retention pruning.
 */
class MultiDeviceSyncEngine(
    private val db: RetailCoreDatabase,
    private val cloud: CloudSyncBackend,
    private val prefs: AppPreferences,
    private val eventBus: DomainEventBus,
    private val connectivity: ConnectivityMonitor? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val onBackgroundSyncNeeded: ((String) -> Unit)? = null,
    private val onSyncEnabledChanged: ((String, Boolean) -> Unit)? = null
) {
    private val _status = MutableStateFlow(MultiDeviceSyncStatus())
    val status: StateFlow<MultiDeviceSyncStatus> = _status.asStateFlow()

    internal val customerFinance = CustomerFinanceSyncHandler(
        db = db,
        cloud = cloud,
        enqueueEntity = { orgId, type, entityId, op, versionMs ->
            enqueueEntity(orgId, type, entityId, op, versionMs)
        },
        finishQueueAttempt = { item, result -> finishQueueAttempt(item, result) }
    )

    private val retentionManager = SyncRetentionManager(db = db, prefs = prefs)
    private val lifecycleLock = Any()
    private val syncMutex = Mutex()
    private val queueMutex = Mutex()

    @Volatile
    private var activeOrgId: String? = null
    private var realtimeJob: Job? = null
    private var eventJob: Job? = null
    private var connectivityJob: Job? = null
    private var shopCodeJob: Job? = null

    fun startIfEnabled(orgId: String, userUid: String?) {
        synchronized(lifecycleLock) {
            shopCodeJob?.cancel()
            shopCodeJob = null
            if (orgId.isBlank() || userUid.isNullOrBlank()) {
                stopRealtimeListenersLocked()
                return
            }
            shopCodeJob = scope.launch {
                val enabled = prefs.isCloudSyncEnabled(orgId)
                if (enabled) {
                    startRealtime(orgId)
                    onSyncEnabledChanged?.invoke(orgId, true)
                    retentionManager.pruneIfDue(orgId).takeIf { it.ran }?.let { summary ->
                        _status.update { it.copy(lastPrunedCount = summary.totalPruned) }
                    }
                } else {
                    stopRealtimeListeners()
                    onSyncEnabledChanged?.invoke(orgId, false)
                    _status.update { it.copy(enabled = false, isListening = false) }
                }
                refreshHealthCounts(orgId)
                prefs.observeCloudShopCode(orgId).distinctUntilChanged().collect { code ->
                    if (activeOrgId == orgId || !enabled) {
                        _status.update { it.copy(activeShopCode = code) }
                    }
                }
            }
        }
    }

    fun startRealtime(orgId: String) {
        if (orgId.isBlank()) return
        synchronized(lifecycleLock) {
            if (activeOrgId == orgId && realtimeJob?.isActive == true) return
            stopRealtimeListenersLocked()
            activeOrgId = orgId
            _status.update { it.copy(enabled = true, isListening = true, lastError = "") }
            onSyncEnabledChanged?.invoke(orgId, true)

            realtimeJob = scope.launch {
            launch {
                cloud.observeRemoteProducts(orgId)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        recordError("Product listener error: ${e.message}", e)
                    }
                    .collect { list ->
                        applyRemoteProducts(orgId, list)
                        list.maxOfOrNull { it.updatedAtMs }?.let {
                            prefs.updateSyncWatermark(orgId, SyncCollectionKey.PRODUCTS, it)
                        }
                    }
            }
            launch {
                cloud.observeRemoteStockMovements(orgId)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        recordError("Stock listener error: ${e.message}", e)
                    }
                    .collect { list ->
                        applyRemoteStockMovements(orgId, list)
                        list.maxOfOrNull { it.createdAtMs }?.let {
                            prefs.updateSyncWatermark(orgId, SyncCollectionKey.STOCK_MOVEMENTS, it)
                        }
                    }
            }
            launch {
                cloud.observeRemoteSales(orgId)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        recordError("Sales listener error: ${e.message}", e)
                    }
                    .collect { list ->
                        applyRemoteSales(orgId, list)
                        list.maxOfOrNull { it.sale.updatedAtMs }?.let {
                            prefs.updateSyncWatermark(orgId, SyncCollectionKey.SALES, it)
                        }
                    }
            }
            launch {
                cloud.observeRemoteCustomers(orgId)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        recordError("Customer listener error: ${e.message}", e)
                    }
                    .collect { list ->
                        applyRemoteCustomers(orgId, list)
                        list.maxOfOrNull { it.updatedAtMs }?.let {
                            prefs.updateSyncWatermark(orgId, SyncCollectionKey.CUSTOMERS, it)
                        }
                    }
            }
            launch {
                cloud.observeRemoteCreditLedger(orgId)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        recordError("Khata listener error: ${e.message}", e)
                    }
                    .collect { list ->
                        applyRemoteCreditLedger(orgId, list)
                        list.maxOfOrNull { it.createdAtMs }?.let {
                            prefs.updateSyncWatermark(orgId, SyncCollectionKey.CREDIT_LEDGER, it)
                        }
                    }
            }
            launch {
                cloud.observeRemoteExpenses(orgId)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        recordError("Expense listener error: ${e.message}", e)
                    }
                    .collect { list ->
                        applyRemoteExpenses(orgId, list)
                        list.maxOfOrNull { it.expense.createdAtMs }?.let {
                            prefs.updateSyncWatermark(orgId, SyncCollectionKey.EXPENSES, it)
                        }
                    }
            }
            launch {
                cloud.observeRemoteHeldBills(orgId)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        recordError("Held bills listener error: ${e.message}", e)
                    }
                    .collect { list ->
                        applyRemoteHeldBills(orgId, list)
                        list.maxOfOrNull { it.updatedAtMs }?.let {
                            prefs.updateSyncWatermark(orgId, SyncCollectionKey.HELD_BILLS, it)
                        }
                    }
            }
        }

        eventJob = scope.launch {
            eventBus.events.collect { ev ->
                if (ev is DomainEvent.SaleSubmitted && ev.orgId == orgId) {
                    enqueueAndPushSale(orgId, ev.saleId)
                    customerFinance.pushLedgerForSale(orgId, ev.saleId)
                } else if (ev is DomainEvent.SaleCancelled && ev.orgId == orgId) {
                    enqueueAndPushSale(orgId, ev.saleId)
                    customerFinance.pushLedgerForSale(orgId, ev.saleId)
                } else if (ev is DomainEvent.SaleReturned && ev.orgId == orgId) {
                    enqueueAndPushSale(orgId, ev.saleId)
                    customerFinance.pushLedgerForSale(orgId, ev.saleId)
                } else if (ev is DomainEvent.CustomerPaymentRecorded && ev.orgId == orgId) {
                    customerFinance.pushLedgerForCustomer(orgId, ev.customerId)
                } else if (ev is DomainEvent.ProductTagsUpdated && ev.orgId == orgId) {
                    enqueueAndPushProduct(orgId, ev.productId)
                } else if (ev is DomainEvent.PoReceived && ev.orgId == orgId) {
                    flushRetryQueue(orgId)
                    pushRecentMovementsForOrg(orgId, refIdFilter = ev.poNumber)
                }
            }
        }

            connectivity?.let { monitor ->
                connectivityJob = scope.launch {
                    monitor.isOnline.distinctUntilChanged().collectLatest { online ->
                        if (online) {
                            // Debounce flaky mobile handoffs; runDeltaSync already flushes the retry queue.
                            delay(RECONNECT_DEBOUNCE_MS)
                            if (activeOrgId == orgId) {
                                runDeltaSync(orgId)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun stopRealtimeListeners() {
        synchronized(lifecycleLock) {
            stopRealtimeListenersLocked()
        }
    }

    private fun stopRealtimeListenersLocked() {
        realtimeJob?.cancel()
        eventJob?.cancel()
        connectivityJob?.cancel()
        realtimeJob = null
        eventJob = null
        connectivityJob = null
        activeOrgId = null
        _status.update { it.copy(isListening = false) }
    }

    fun stop() {
        synchronized(lifecycleLock) {
            shopCodeJob?.cancel()
            shopCodeJob = null
            stopRealtimeListenersLocked()
        }
    }

    suspend fun enableAndSaveWizard(orgId: String, enabled: Boolean) {
        prefs.setCloudSyncEnabled(orgId, enabled)
        prefs.setCloudSyncWizardDone(orgId, true)
        _status.update { it.copy(enabled = enabled) }
        if (enabled) {
            startRealtime(orgId)
            onSyncEnabledChanged?.invoke(orgId, true)
        } else {
            onSyncEnabledChanged?.invoke(orgId, false)
            stop()
        }
    }

    suspend fun issueOrRotateShopCode(
        org: OrganisationEntity,
        ownerUid: String,
        defaultRole: String = "CASHIER",
        previousCode: String = "",
        validityDays: Int = 30
    ): Result<ShopCodeInfo> {
        val cleanPrev = ShopCodeGenerator.normalize(previousCode)
        val newCode = ShopCodeGenerator.generate(6)
        val expiresAtMs = if (validityDays > 0) System.currentTimeMillis() + validityDays * 86_400_000L else 0L
        val res = cloud.createShopCode(
            code = newCode,
            orgId = org.id,
            ownerUid = ownerUid,
            orgName = org.businessName,
            defaultRole = defaultRole,
            expiresAtMs = expiresAtMs
        )
        res.onSuccess { info ->
            if (cleanPrev.isNotBlank() && cleanPrev != info.code) {
                cloud.revokeShopCode(cleanPrev, ownerUid)
            }
            prefs.setCloudShopCode(org.id, info.code)
            _status.update { it.copy(activeShopCode = info.code, lastError = "") }
        }.onFailure { e ->
            recordError("Could not create shop code: ${e.message}", e)
        }
        return res
    }

    suspend fun previewShopCode(rawCode: String): Result<ShopCodeInfo?> =
        cloud.fetchShopCode(rawCode)

    suspend fun joinShopWithCode(
        rawCode: String,
        userUid: String,
        displayName: String = "Staff",
        defaultRole: String = "CASHIER"
    ): Result<OrganisationEntity> {
        val normalizedCode = ShopCodeGenerator.normalize(rawCode)
        val res = cloud.joinOrganisationWithShopCode(normalizedCode, userUid)
        res.onSuccess { joinedOrg ->
            bootstrapJoinedOrg(joinedOrg, userUid, displayName, defaultRole)
            prefs.setCloudSyncEnabled(joinedOrg.id, true)
            prefs.setCloudSyncWizardDone(joinedOrg.id, true)
            prefs.setCloudShopCode(joinedOrg.id, normalizedCode)
            prefs.clearSyncWatermarks(joinedOrg.id)
            _status.update {
                it.copy(
                    enabled = true,
                    activeShopCode = normalizedCode,
                    lastError = ""
                )
            }
            startRealtime(joinedOrg.id)
        }
        return res
    }

    suspend fun bootstrapJoinedOrg(
        org: OrganisationEntity,
        userUid: String,
        displayName: String,
        defaultRole: String
    ) {
        val now = System.currentTimeMillis()
        val safeRole = if (defaultRole in setOf("MANAGER", "CASHIER", "INVENTORY")) defaultRole else "CASHIER"
        val cleanName = displayName.trim().ifBlank { "Staff Member" }
        var resolvedBranchId = ""
        db.withTransaction {
            db.organisationDao().upsert(org)
            val existingBranch = db.branchDao().getPrimaryBranch(org.id)
            resolvedBranchId = if (existingBranch != null) {
                existingBranch.id
            } else {
                val bId = "branch_joined_${org.id.take(16)}"
                db.branchDao().upsert(
                    com.example.core.database.BranchEntity(
                        id = bId,
                        orgId = org.id,
                        branchCode = "MAIN",
                        name = "Main Counter",
                        address = org.address,
                        phone = org.phone,
                        active = true,
                        syncVersion = 1L,
                        syncState = "SYNCED",
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )
                bId
            }
            val existingStaff = db.employeeDao().getAllByOrg(org.id)
            if (existingStaff.none { it.id == "emp_$userUid" || it.displayName.equals(cleanName, ignoreCase = true) }) {
                db.employeeDao().upsert(
                    com.example.core.database.EmployeeEntity(
                        id = "emp_$userUid",
                        orgId = org.id,
                        branchId = resolvedBranchId,
                        displayName = cleanName,
                        role = safeRole,
                        phone = "",
                        pinSalt = "",
                        pinHash = "",
                        active = true,
                        syncVersion = 1L,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )
            }
            db.settingDao().put(
                com.example.core.database.BusinessSettingEntity(
                    orgId = org.id,
                    settingKey = com.example.core.config.FeatureKeys.PIN_LOCK_ENABLED,
                    settingValue = "false",
                    updatedAtMs = now
                )
            )
        }
        prefs.setActiveOrgForOwner(userUid, org.id)
        prefs.setActiveOrgAndBranch(org.id, resolvedBranchId)
    }

    suspend fun countLocalRecords(orgId: String): Triple<Int, Int, Int> = Triple(
        db.productDao().countByOrg(orgId),
        db.stockMovementDao().countByOrg(orgId),
        db.saleDao().countByOrg(orgId)
    )

    fun enqueueAndPushProductIfEnabled(orgId: String, productId: String) {
        if (!_status.value.enabled || activeOrgId != orgId) return
        scope.launch { enqueueAndPushProduct(orgId, productId) }
    }

    fun enqueueAndPushCustomerIfEnabled(orgId: String, customerId: String) {
        if (!_status.value.enabled || activeOrgId != orgId) return
        scope.launch { customerFinance.pushCustomer(orgId, customerId) }
    }

    fun pushLedgerForCustomerIfEnabled(orgId: String, customerId: String) {
        if (!_status.value.enabled || activeOrgId != orgId) return
        scope.launch { customerFinance.pushLedgerForCustomer(orgId, customerId) }
    }

    fun enqueueAndPushExpenseIfEnabled(orgId: String, expenseId: String) {
        if (!_status.value.enabled || activeOrgId != orgId) return
        scope.launch { customerFinance.pushExpense(orgId, expenseId) }
    }

    fun enqueueAndDeleteExpenseIfEnabled(orgId: String, expenseId: String) {
        if (!_status.value.enabled || activeOrgId != orgId) return
        scope.launch { customerFinance.softDeleteExpense(orgId, expenseId) }
    }

    fun enqueueAndPushHeldBillIfEnabled(orgId: String, billId: String) {
        if (!_status.value.enabled || activeOrgId != orgId) return
        scope.launch { enqueueAndPushHeldBill(orgId, billId) }
    }

    fun enqueueAndTombstoneHeldBillIfEnabled(orgId: String, billId: String, status: String) {
        if (!_status.value.enabled || activeOrgId != orgId) return
        scope.launch { enqueueAndTombstoneHeldBill(orgId, billId, status) }
    }

    internal suspend fun applyRemoteCustomers(orgId: String, list: List<com.example.core.database.CustomerEntity>) {
        if (customerFinance.applyRemoteCustomers(orgId, list) > 0) {
            val openConflicts = db.syncConflictDao().countOpen(orgId)
            _status.update {
                it.copy(
                    lastCustomersSynced = list.size,
                    openConflictsCount = openConflicts,
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            }
        }
    }

    internal suspend fun applyRemoteCreditLedger(orgId: String, list: List<com.example.core.database.CreditLedgerEntity>) {
        if (customerFinance.applyRemoteCreditLedger(orgId, list) > 0) {
            _status.update { it.copy(lastLedgerSynced = list.size, lastSyncedAtMs = System.currentTimeMillis()) }
        }
    }

    internal suspend fun applyRemoteExpenses(orgId: String, list: List<RemoteExpenseRecord>) {
        if (customerFinance.applyRemoteExpenses(orgId, list) > 0) {
            _status.update {
                it.copy(
                    lastExpensesSynced = list.count { r -> !r.deleted },
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            }
        }
    }

    internal suspend fun applyRemoteHeldBills(orgId: String, records: List<RemoteHeldBillRecord>) {
        if (records.isEmpty()) return
        var applied = 0
        db.withTransaction {
            val dao = db.heldBillDao()
            for (rec in records) {
                if (rec.bill.orgId != orgId) continue
                if (rec.isActive) {
                    val existing = dao.getById(rec.bill.id)
                    if (existing == null || rec.bill != existing) {
                        dao.upsert(rec.bill)
                        applied++
                    }
                } else {
                    // RESUMED / DISCARDED tombstone removes parked basket from other counters immediately.
                    if (dao.getById(rec.bill.id) != null) {
                        dao.deleteById(rec.bill.id)
                        applied++
                    }
                }
            }
        }
        if (applied > 0) {
            _status.update {
                it.copy(
                    lastHeldBillsSynced = records.count { r -> r.isActive },
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            }
        }
    }

    fun pushMovementsForProductIfEnabled(orgId: String, productId: String) {
        if (!_status.value.enabled || activeOrgId != orgId) return
        scope.launch {
            enqueueAndPushProduct(orgId, productId)
            val recent = db.stockMovementDao().getRecentForProduct(orgId, productId, 5).asReversed()
            recent.forEach { mv ->
                val queueItem = enqueueEntity(orgId, "STOCK_MOVEMENT", mv.id, "APPEND", mv.createdAtMs)
                val pushed = cloud.pushStockMovement(mv)
                finishQueueAttempt(queueItem, pushed)
            }
        }
    }

    suspend fun enqueueAndPushProduct(orgId: String, productId: String): Result<Unit> {
        val product = db.productDao().getById(productId) ?: return Result.success(Unit)
        if (product.orgId != orgId) return Result.success(Unit)
        val queueItem = enqueueEntity(orgId, "PRODUCT", product.id, "UPSERT", product.updatedAtMs)
        val pushed = cloud.pushProduct(product)
        return finishQueueAttempt(queueItem, pushed)
    }

    suspend fun enqueueAndPushSale(orgId: String, saleId: String): Result<Unit> {
        val sale = db.saleDao().getSaleById(saleId) ?: return Result.success(Unit)
        if (sale.orgId != orgId) return Result.success(Unit)
        val items = db.saleDao().getItemsForSale(saleId)
        val payments = db.saleDao().getPaymentsForSale(saleId)
        val queueItem = enqueueEntity(orgId, "SALE", sale.id, "UPSERT", sale.updatedAtMs)
        val pushed = cloud.pushSale(CloudSaleBundle(sale, items, payments))
        if (pushed.isSuccess) {
            pushRecentMovementsForOrg(orgId, refIdFilter = sale.invoiceNo)
        }
        return finishQueueAttempt(queueItem, pushed)
    }

    suspend fun enqueueAndPushHeldBill(orgId: String, billId: String): Result<Unit> {
        val bill = db.heldBillDao().getById(billId) ?: return Result.success(Unit)
        if (bill.orgId != orgId) return Result.success(Unit)
        val now = System.currentTimeMillis()
        val rec = RemoteHeldBillRecord(bill = bill, status = RemoteHeldBillRecord.STATUS_ACTIVE, updatedAtMs = now)
        val queueItem = enqueueEntity(orgId, "HELD_BILL", bill.id, "UPSERT", now)
        val pushed = cloud.pushHeldBill(rec)
        return finishQueueAttempt(queueItem, pushed)
    }

    suspend fun enqueueAndTombstoneHeldBill(
        orgId: String,
        billId: String,
        status: String = RemoteHeldBillRecord.STATUS_RESUMED
    ): Result<Unit> {
        val now = System.currentTimeMillis()
        val safeStatus = RemoteHeldBillRecord.normalizeStatus(status)
        val stub = HeldBillEntity(
            id = billId,
            orgId = orgId,
            branchId = "default_branch",
            label = "Closed Held Bill",
            cartJson = "[]",
            cashierName = "Cashier",
            createdAtMs = now
        )
        val payload = HeldBillSyncCodec.toMetadataSnapshotJson(stub.label, "", stub.customerName, safeStatus)
        val queueItem = enqueueEntity(orgId, "HELD_BILL_TOMBSTONE", billId, safeStatus, now, payload)
        val pushed = cloud.pushHeldBill(RemoteHeldBillRecord(bill = stub, status = safeStatus, updatedAtMs = now))
        return finishQueueAttempt(queueItem, pushed)
    }

    private suspend fun pushRecentMovementsForOrg(orgId: String, refIdFilter: String? = null) {
        val movements = if (refIdFilter != null) {
            db.stockMovementDao().getByRefId(orgId, refIdFilter)
        } else {
            db.stockMovementDao().getAllForSync(orgId)
        }
        movements.forEach { mv ->
            val queueItem = enqueueEntity(orgId, "STOCK_MOVEMENT", mv.id, "APPEND", mv.createdAtMs)
            val pushed = cloud.pushStockMovement(mv)
            finishQueueAttempt(queueItem, pushed)
        }
    }

    /**
     * Bandwidth-efficient delta sync:
     * - Single-flight guarded so WorkManager, reconnect listeners, and manual triggers never stampede.
     * - If no watermark exists yet, automatically bootstraps with [runFullSyncUnlocked].
     * - Advances `lastPushMs` ONLY when every push in the cycle succeeds (prevents silent data loss).
     * - Fetches all 7 collections in parallel and applies them in dependency order, propagating failures.
     */
    suspend fun runDeltaSync(
        orgId: String,
        onProgress: ((String) -> Unit)? = null
    ): Result<MultiDeviceSyncStatus> {
        if (!syncMutex.tryLock()) {
            return Result.success(_status.value)
        }
        return try {
            runDeltaSyncUnlocked(orgId, onProgress)
        } finally {
            syncMutex.unlock()
        }
    }

    private suspend fun runDeltaSyncUnlocked(
        orgId: String,
        onProgress: ((String) -> Unit)? = null
    ): Result<MultiDeviceSyncStatus> {
        val wm = prefs.loadSyncWatermarks(orgId)
        if (!wm.hasAnyWatermark()) {
            return runFullSyncUnlocked(orgId, onProgress)
        }
        return try {
            val previousLastSyncedAtMs = _status.value.lastSyncedAtMs
            _status.update { it.copy(isSyncing = true, lastError = "") }
            val pushStartMs = System.currentTimeMillis()
            val safePushSince = wm.safeSince(wm.lastPushMs)

            onProgress?.invoke("Sending local changes...")
            flushRetryQueue(orgId)

            val changedProducts = if (safePushSince > 0L) {
                db.productDao().getChangedSince(orgId, safePushSince)
            } else {
                db.productDao().getAllForSync(orgId)
            }
            val pFailed = cloud.pushProductsBatch(changedProducts)
            val pPush = PushBatchOutcome(succeeded = changedProducts.size - pFailed.size, failed = pFailed.size)
            var pCount = pPush.succeeded

            val changedMovements = if (safePushSince > 0L) {
                db.stockMovementDao().getChangedSince(orgId, safePushSince)
            } else {
                db.stockMovementDao().getAllForSync(orgId)
            }
            val mPush = pushConcurrently(changedMovements) { cloud.pushStockMovement(it).isSuccess }
            var mCount = mPush.succeeded

            val changedSales = if (safePushSince > 0L) {
                db.saleDao().getChangedSince(orgId, safePushSince)
            } else {
                db.saleDao().getAllForSync(orgId)
            }
            val sPush = pushSalesBatched(changedSales)
            var sCount = sPush.succeeded

            val cPush = customerFinance.pushAllCustomers(orgId, safePushSince)
            val lPush = customerFinance.pushAllLedger(orgId, safePushSince)
            val ePush = customerFinance.pushAllExpenses(orgId, safePushSince)
            var cCount = cPush.succeeded
            var lCount = lPush.succeeded
            var eCount = ePush.succeeded

            val changedHeldBills = if (safePushSince > 0L) {
                db.heldBillDao().getChangedSince(orgId, safePushSince)
            } else {
                db.heldBillDao().getAllForOrg(orgId)
            }
            val heldRecords = changedHeldBills.map { bill ->
                RemoteHeldBillRecord(
                    bill = bill,
                    status = RemoteHeldBillRecord.STATUS_ACTIVE,
                    updatedAtMs = bill.updatedAtMs
                )
            }
            val hFailed = cloud.pushHeldBillsBatch(heldRecords)
            val hPush = PushBatchOutcome(succeeded = heldRecords.size - hFailed.size, failed = hFailed.size)
            var hCount = hPush.succeeded

            val totalPushFailures = pPush.failed + mPush.failed + sPush.failed +
                cPush.failed + lPush.failed + ePush.failed + hPush.failed
            if (totalPushFailures == 0) {
                prefs.setSyncLastPushMs(orgId, pushStartMs)
            }

            onProgress?.invoke("Pulling new branch updates...")
            val pulls = fetchAllCollectionsParallel(orgId, wm, isDelta = true)
            val pullErrors = applyPulledCollections(
                orgId = orgId,
                pulls = pulls,
                onCounts = { p, m, s, c, l, e, h ->
                    pCount = maxOf(pCount, p)
                    mCount = maxOf(mCount, m)
                    sCount = maxOf(sCount, s)
                    cCount = maxOf(cCount, c)
                    lCount = maxOf(lCount, l)
                    eCount = maxOf(eCount, e)
                    hCount = maxOf(hCount, h)
                }
            )

            val retention = retentionManager.pruneIfDue(orgId)
            val now = System.currentTimeMillis()
            val errors = buildList {
                if (totalPushFailures > 0) add("$totalPushFailures local upload(s) failed")
                addAll(pullErrors)
            }
            val errorMsg = errors.joinToString("; ").take(240)
            if (errors.isEmpty()) {
                prefs.setLastSyncedAt(now)
            }
            val pending = db.syncQueueDao().countPending(orgId)
            val openConflicts = db.syncConflictDao().countOpen(orgId)
            val nextStatus = _status.value.copy(
                enabled = true,
                isSyncing = false,
                lastSyncedAtMs = if (errors.isEmpty()) now else previousLastSyncedAtMs,
                pendingQueueCount = pending,
                openConflictsCount = openConflicts,
                lastProductsSynced = pCount,
                lastMovementsSynced = mCount,
                lastSalesSynced = sCount,
                lastCustomersSynced = cCount,
                lastLedgerSynced = lCount,
                lastExpensesSynced = eCount,
                lastHeldBillsSynced = hCount,
                lastPrunedCount = if (retention.ran) retention.totalPruned else _status.value.lastPrunedCount,
                lastSyncMode = "DELTA",
                lastError = errorMsg
            )
            _status.value = nextStatus
            if (errors.isEmpty()) {
                Result.success(nextStatus)
            } else {
                Result.failure(IllegalStateException(errorMsg))
            }
        } catch (e: CancellationException) {
            _status.update { it.copy(isSyncing = false) }
            throw e
        } catch (e: Exception) {
            _status.update { it.copy(isSyncing = false, lastError = e.message ?: "Delta sync failed") }
            AppErrorLogger.logError("SYNC", "Delta multi-device sync failed", "MultiDeviceSyncEngine", e)
            Result.failure(e)
        }
    }

    suspend fun runFullSync(
        orgId: String,
        onProgress: ((String) -> Unit)? = null
    ): Result<MultiDeviceSyncStatus> {
        if (!syncMutex.tryLock()) {
            return Result.success(_status.value)
        }
        return try {
            runFullSyncUnlocked(orgId, onProgress)
        } finally {
            syncMutex.unlock()
        }
    }

    private suspend fun runFullSyncUnlocked(
        orgId: String,
        onProgress: ((String) -> Unit)? = null
    ): Result<MultiDeviceSyncStatus> = try {
        val previousLastSyncedAtMs = _status.value.lastSyncedAtMs
        _status.update { it.copy(isSyncing = true, lastError = "") }
        val pushStartMs = System.currentTimeMillis()

        onProgress?.invoke("Uploading catalog items...")
        val localProducts = db.productDao().getAllForSync(orgId)
        val pFailed = cloud.pushProductsBatch(localProducts)
        val pPush = PushBatchOutcome(succeeded = localProducts.size - pFailed.size, failed = pFailed.size)
        var pCount = pPush.succeeded

        onProgress?.invoke("Uploading stock movements...")
        val localMovements = db.stockMovementDao().getAllForSync(orgId)
        val mPush = pushConcurrently(localMovements) { cloud.pushStockMovement(it).isSuccess }
        var mCount = mPush.succeeded

        onProgress?.invoke("Uploading sales & receipts...")
        val localSales = db.saleDao().getAllForSync(orgId)
        val sPush = pushSalesBatched(localSales)
        var sCount = sPush.succeeded

        onProgress?.invoke("Uploading customers, khata & expenses...")
        val cPush = customerFinance.pushAllCustomers(orgId)
        val lPush = customerFinance.pushAllLedger(orgId)
        val ePush = customerFinance.pushAllExpenses(orgId)
        var cCount = cPush.succeeded
        var lCount = lPush.succeeded
        var eCount = ePush.succeeded

        onProgress?.invoke("Sharing held bills...")
        val localHeldBills = db.heldBillDao().getAllForOrg(orgId)
        val localHeldRecords = localHeldBills.map { bill ->
            RemoteHeldBillRecord(
                bill = bill,
                status = RemoteHeldBillRecord.STATUS_ACTIVE,
                updatedAtMs = bill.updatedAtMs
            )
        }
        val hFailed = cloud.pushHeldBillsBatch(localHeldRecords)
        val hPush = PushBatchOutcome(succeeded = localHeldRecords.size - hFailed.size, failed = hFailed.size)
        var hCount = hPush.succeeded

        val totalPushFailures = pPush.failed + mPush.failed + sPush.failed +
            cPush.failed + lPush.failed + ePush.failed + hPush.failed
        if (totalPushFailures == 0) {
            prefs.setSyncLastPushMs(orgId, pushStartMs)
        }

        onProgress?.invoke("Downloading updates & replaying ledgers...")
        val pulls = fetchAllCollectionsParallel(orgId, SyncWatermarks(), isDelta = false)
        val pullErrors = applyPulledCollections(
            orgId = orgId,
            pulls = pulls,
            onCounts = { p, m, s, c, l, e, h ->
                pCount = maxOf(pCount, p)
                mCount = maxOf(mCount, m)
                sCount = maxOf(sCount, s)
                cCount = maxOf(cCount, c)
                lCount = maxOf(lCount, l)
                eCount = maxOf(eCount, e)
                hCount = maxOf(hCount, h)
            }
        )

        flushRetryQueue(orgId)
        val retention = retentionManager.pruneIfDue(orgId)

        val now = System.currentTimeMillis()
        val errors = buildList {
            if (totalPushFailures > 0) add("$totalPushFailures local upload(s) failed")
            addAll(pullErrors)
        }
        val errorMsg = errors.joinToString("; ").take(240)
        if (errors.isEmpty()) {
            prefs.setLastSyncedAt(now)
        }
        val pending = db.syncQueueDao().countPending(orgId)
        val openConflicts = db.syncConflictDao().countOpen(orgId)
        val nextStatus = _status.value.copy(
            enabled = true,
            isSyncing = false,
            lastSyncedAtMs = if (errors.isEmpty()) now else previousLastSyncedAtMs,
            pendingQueueCount = pending,
            openConflictsCount = openConflicts,
            lastProductsSynced = pCount,
            lastMovementsSynced = mCount,
            lastSalesSynced = sCount,
            lastCustomersSynced = cCount,
            lastLedgerSynced = lCount,
            lastExpensesSynced = eCount,
            lastHeldBillsSynced = hCount,
            lastPrunedCount = if (retention.ran) retention.totalPruned else _status.value.lastPrunedCount,
            lastSyncMode = "FULL",
            lastError = errorMsg
        )
        _status.value = nextStatus
        if (errors.isEmpty()) {
            Result.success(nextStatus)
        } else {
            Result.failure(IllegalStateException(errorMsg))
        }
    } catch (e: CancellationException) {
        _status.update { it.copy(isSyncing = false) }
        throw e
    } catch (e: Exception) {
        _status.update { it.copy(isSyncing = false, lastError = e.message ?: "Sync failed") }
        AppErrorLogger.logError("SYNC", "Full multi-device sync failed", "MultiDeviceSyncEngine", e)
        Result.failure(e)
    }

    private data class PulledBatch(
        val products: Result<List<ProductEntity>>,
        val movements: Result<List<StockMovementEntity>>,
        val sales: Result<List<CloudSaleBundle>>,
        val customers: Result<List<com.example.core.database.CustomerEntity>>,
        val ledger: Result<List<com.example.core.database.CreditLedgerEntity>>,
        val expenses: Result<List<RemoteExpenseRecord>>,
        val heldBills: Result<List<RemoteHeldBillRecord>>
    )

    private suspend fun fetchAllCollectionsParallel(
        orgId: String,
        wm: SyncWatermarks,
        isDelta: Boolean
    ): PulledBatch = coroutineScope {
        val productsDeferred = async {
            if (isDelta) cloud.fetchProductsSince(orgId, wm.safeSince(wm.productsMs)) else cloud.fetchProducts(orgId)
        }
        val movementsDeferred = async {
            if (isDelta) cloud.fetchStockMovementsSince(orgId, wm.safeSince(wm.stockMovementsMs)) else cloud.fetchStockMovements(orgId)
        }
        val salesDeferred = async {
            if (isDelta) cloud.fetchSalesSince(orgId, wm.safeSince(wm.salesMs)) else cloud.fetchSales(orgId)
        }
        val customersDeferred = async {
            if (isDelta) cloud.fetchCustomersSince(orgId, wm.safeSince(wm.customersMs)) else cloud.fetchCustomers(orgId)
        }
        val ledgerDeferred = async {
            if (isDelta) cloud.fetchCreditLedgerSince(orgId, wm.safeSince(wm.creditLedgerMs)) else cloud.fetchCreditLedger(orgId)
        }
        val expensesDeferred = async {
            if (isDelta) cloud.fetchExpensesSince(orgId, wm.safeSince(wm.expensesMs)) else cloud.fetchExpenses(orgId)
        }
        val heldBillsDeferred = async {
            if (isDelta) cloud.fetchHeldBillsSince(orgId, wm.safeSince(wm.heldBillsMs)) else cloud.fetchHeldBillsSince(orgId, 0L)
        }
        PulledBatch(
            products = productsDeferred.await(),
            movements = movementsDeferred.await(),
            sales = salesDeferred.await(),
            customers = customersDeferred.await(),
            ledger = ledgerDeferred.await(),
            expenses = expensesDeferred.await(),
            heldBills = heldBillsDeferred.await()
        )
    }

    private suspend fun applyPulledCollections(
        orgId: String,
        pulls: PulledBatch,
        onCounts: (p: Int, m: Int, s: Int, c: Int, l: Int, e: Int, h: Int) -> Unit
    ): List<String> {
        val errors = mutableListOf<String>()
        var pCount = 0
        var mCount = 0
        var sCount = 0
        var cCount = 0
        var lCount = 0
        var eCount = 0
        var hCount = 0

        pulls.products.onSuccess { list ->
            applyRemoteProducts(orgId, list)
            pCount = list.size
            list.maxOfOrNull { it.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.PRODUCTS, it) }
        }.onFailure { errors.add("products: ${it.message ?: "pull failed"}") }

        pulls.movements.onSuccess { list ->
            applyRemoteStockMovements(orgId, list)
            mCount = list.size
            list.maxOfOrNull { it.createdAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.STOCK_MOVEMENTS, it) }
        }.onFailure { errors.add("stock: ${it.message ?: "pull failed"}") }

        pulls.sales.onSuccess { list ->
            applyRemoteSales(orgId, list)
            sCount = list.size
            list.maxOfOrNull { it.sale.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.SALES, it) }
        }.onFailure { errors.add("sales: ${it.message ?: "pull failed"}") }

        pulls.customers.onSuccess { list ->
            applyRemoteCustomers(orgId, list)
            cCount = list.size
            list.maxOfOrNull { it.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.CUSTOMERS, it) }
        }.onFailure { errors.add("customers: ${it.message ?: "pull failed"}") }

        pulls.ledger.onSuccess { list ->
            applyRemoteCreditLedger(orgId, list)
            lCount = list.size
            list.maxOfOrNull { it.createdAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.CREDIT_LEDGER, it) }
        }.onFailure { errors.add("khata: ${it.message ?: "pull failed"}") }

        pulls.expenses.onSuccess { list ->
            applyRemoteExpenses(orgId, list)
            eCount = list.count { !it.deleted }
            list.maxOfOrNull { it.expense.createdAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.EXPENSES, it) }
        }.onFailure { errors.add("expenses: ${it.message ?: "pull failed"}") }

        pulls.heldBills.onSuccess { list ->
            applyRemoteHeldBills(orgId, list)
            hCount = list.count { it.isActive }
            list.maxOfOrNull { it.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.HELD_BILLS, it) }
        }.onFailure { errors.add("held bills: ${it.message ?: "pull failed"}") }

        onCounts(pCount, mCount, sCount, cCount, lCount, eCount, hCount)
        return errors
    }

    suspend fun runRetentionNow(orgId: String): SyncRetentionSummary {
        val summary = retentionManager.pruneIfDue(orgId, force = true)
        _status.update { it.copy(lastPrunedCount = summary.totalPruned) }
        return summary
    }

    suspend fun flushRetryQueue(orgId: String): Int {
        if (!queueMutex.tryLock()) return 0
        return try {
            val now = System.currentTimeMillis()
            val pending = db.syncQueueDao().getReadyPendingBatch(orgId, now, 50)
            var succeeded = 0
            var anyFailed = false
            var consecutiveFailures = 0
            for (item in pending) {
                val res: Result<Unit> = when (item.entityType) {
                    "PRODUCT" -> {
                        val p = db.productDao().getById(item.entityId)
                        if (p == null) Result.success(Unit) else cloud.pushProduct(p)
                    }
                    "STOCK_MOVEMENT" -> {
                        val mv = db.stockMovementDao().getById(item.entityId)
                        if (mv == null) Result.success(Unit) else cloud.pushStockMovement(mv)
                    }
                    "SALE" -> {
                        val sale = db.saleDao().getSaleById(item.entityId)
                        if (sale == null) {
                            Result.success(Unit)
                        } else {
                            val items = db.saleDao().getItemsForSale(sale.id)
                            val payments = db.saleDao().getPaymentsForSale(sale.id)
                            cloud.pushSale(CloudSaleBundle(sale, items, payments))
                        }
                    }
                    "HELD_BILL" -> {
                        val bill = db.heldBillDao().getById(item.entityId)
                        if (bill == null) {
                            Result.success(Unit)
                        } else {
                            cloud.pushHeldBill(
                                RemoteHeldBillRecord(bill = bill, status = RemoteHeldBillRecord.STATUS_ACTIVE, updatedAtMs = now)
                            )
                        }
                    }
                    "HELD_BILL_TOMBSTONE" -> {
                        val status = RemoteHeldBillRecord.normalizeStatus(item.operation)
                        val stub = HeldBillEntity(
                            id = item.entityId,
                            orgId = item.orgId,
                            branchId = "default_branch",
                            label = "Closed Held Bill",
                            cartJson = "[]",
                            cashierName = "Cashier",
                            createdAtMs = item.createdAtMs
                        )
                        cloud.pushHeldBill(RemoteHeldBillRecord(bill = stub, status = status, updatedAtMs = now))
                    }
                    else -> customerFinance.retryItem(item) ?: continue
                }
                val attempt = finishQueueAttempt(item, res, scheduleBackgroundRetry = false)
                if (attempt.isSuccess) {
                    succeeded++
                    consecutiveFailures = 0
                } else {
                    anyFailed = true
                    consecutiveFailures++
                    val errText = attempt.exceptionOrNull()?.message.orEmpty()
                    val isAuthError = errText.contains("Sign-In required", ignoreCase = true) ||
                        errText.contains("UNAUTHENTICATED", ignoreCase = true)
                    if (isAuthError || consecutiveFailures >= MAX_CONSECUTIVE_QUEUE_FAILURES) {
                        break
                    }
                }
            }
            if (anyFailed) {
                onBackgroundSyncNeeded?.invoke(orgId)
            }
            val remaining = db.syncQueueDao().countPending(orgId)
            _status.update {
                it.copy(
                    pendingQueueCount = remaining,
                    lastSyncedAtMs = if (succeeded > 0) now else it.lastSyncedAtMs
                )
            }
            succeeded
        } finally {
            queueMutex.unlock()
        }
    }

    internal suspend fun applyRemoteProducts(orgId: String, remoteProducts: List<ProductEntity>) {
        if (remoteProducts.isEmpty()) return
        var conflictsAdded = 0
        db.withTransaction {
            val productDao = db.productDao()
            val movementDao = db.stockMovementDao()
            val conflictDao = db.syncConflictDao()
            val now = System.currentTimeMillis()
            for (remote in remoteProducts) {
                if (remote.orgId != orgId) continue
                val local = productDao.getById(remote.id)
                val moveCount = movementDao.countForProduct(remote.id)
                val replayedQty = if (moveCount > 0) movementDao.sumMovementsForProduct(remote.id) else null
                val result = StockReplayResolver.mergeProductWithConflicts(local, remote, replayedQty)
                if (result.merged != local) {
                    productDao.upsertFromSync(result.merged)
                }
                result.conflict?.let { c ->
                    conflictDao.insert(
                        SyncConflictEntity(
                            id = "sc_${c.entityType.lowercase()}_${c.entityId}_${c.remoteVersionMs}",
                            orgId = orgId,
                            entityType = c.entityType,
                            entityId = c.entityId,
                            localVersion = c.localVersionMs,
                            serverVersion = c.remoteVersionMs,
                            localJson = c.localJson,
                            serverJson = c.remoteJson,
                            status = "OPEN",
                            createdAtMs = now
                        )
                    )
                    conflictsAdded++
                }
            }
        }
        val openConflicts = if (conflictsAdded > 0) db.syncConflictDao().countOpen(orgId) else _status.value.openConflictsCount
        _status.update {
            it.copy(
                lastProductsSynced = remoteProducts.size,
                openConflictsCount = openConflicts,
                lastSyncedAtMs = System.currentTimeMillis()
            )
        }
    }

    internal suspend fun applyRemoteStockMovements(orgId: String, remoteMoves: List<StockMovementEntity>) {
        if (remoteMoves.isEmpty()) return
        val touchedProductIds = LinkedHashSet<String>()
        db.withTransaction {
            val movementDao = db.stockMovementDao()
            val productDao = db.productDao()
            for (mv in remoteMoves.sortedBy { it.createdAtMs }) {
                if (mv.orgId != orgId || !mv.isValidForSync()) continue
                if (movementDao.existsByIdOrKey(mv.id, mv.idempotencyKey)) continue
                val rowId = movementDao.insertIgnore(mv)
                if (rowId != -1L) {
                    touchedProductIds.add(mv.productId)
                }
            }
            for (productId in touchedProductIds) {
                val product = productDao.getById(productId) ?: continue
                val replayedStock = movementDao.sumMovementsForProduct(productId)
                if (replayedStock.isFinite()) {
                    productDao.updateStockQty(productId, replayedStock, maxOf(product.updatedAtMs, System.currentTimeMillis()))
                }
            }
        }
        if (touchedProductIds.isNotEmpty()) {
            _status.update {
                it.copy(
                    lastMovementsSynced = remoteMoves.size,
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            }
        }
    }

    internal suspend fun applyRemoteSales(orgId: String, remoteSales: List<CloudSaleBundle>) {
        if (remoteSales.isEmpty()) return
        var applied = 0
        db.withTransaction {
            val saleDao = db.saleDao()
            for (bundle in remoteSales) {
                if (bundle.sale.orgId != orgId) continue
                val local = saleDao.getSaleById(bundle.sale.id)
                if (StockReplayResolver.shouldAcceptRemoteSale(local, bundle.sale)) {
                    saleDao.upsertSaleFromSync(bundle.sale)
                    if (bundle.items.isNotEmpty()) saleDao.upsertItemsFromSync(bundle.items)
                    if (bundle.payments.isNotEmpty()) saleDao.upsertPaymentsFromSync(bundle.payments)
                    applied++
                }
            }
        }
        if (applied > 0) {
            _status.update { it.copy(lastSalesSynced = remoteSales.size, lastSyncedAtMs = System.currentTimeMillis()) }
        }
    }

    private suspend fun refreshHealthCounts(orgId: String) {
        val pending = db.syncQueueDao().countPending(orgId)
        val openConflicts = db.syncConflictDao().countOpen(orgId)
        _status.update { it.copy(pendingQueueCount = pending, openConflictsCount = openConflicts) }
    }

    private suspend fun enqueueEntity(
        orgId: String,
        entityType: String,
        entityId: String,
        operation: String,
        versionMs: Long,
        payloadJson: String = "{}"
    ): SyncQueueEntity {
        val now = System.currentTimeMillis()
        val idKey = "${entityType}_${entityId}_$versionMs"
        val compressedPayload = SyncCompressionCodec.compressIfBeneficial(payloadJson)
        val item = SyncQueueEntity(
            id = "sq_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            idempotencyKey = idKey,
            orgId = orgId,
            entityType = entityType,
            entityId = entityId,
            operation = operation,
            payloadJson = compressedPayload,
            status = "PENDING",
            retryCount = 0,
            lastError = "",
            nextRetryMs = 0L,
            createdAtMs = now
        )
        db.syncQueueDao().enqueue(item)
        return item
    }

    private suspend fun finishQueueAttempt(
        item: SyncQueueEntity,
        result: Result<Unit>,
        scheduleBackgroundRetry: Boolean = true
    ): Result<Unit> {
        val now = System.currentTimeMillis()
        return if (result.isSuccess) {
            db.syncQueueDao().updateStatus(item.id, "SYNCED", item.retryCount, "", 0L)
            Result.success(Unit)
        } else {
            val nextRetry = item.retryCount + 1
            val backoffAt = now + OperationsRepository.computeBackoffMs(nextRetry)
            val msg = (result.exceptionOrNull()?.message ?: "Sync failed").take(240)
            db.syncQueueDao().updateStatus(item.id, "FAILED", nextRetry, msg, backoffAt)
            _status.update { it.copy(lastError = msg) }
            if (scheduleBackgroundRetry) {
                onBackgroundSyncNeeded?.invoke(item.orgId)
            }
            Result.failure(result.exceptionOrNull() ?: IllegalStateException(msg))
        }
    }

    private suspend fun <T> pushConcurrently(
        items: List<T>,
        concurrency: Int = 4,
        block: suspend (T) -> Boolean
    ): PushBatchOutcome {
        if (items.isEmpty()) return PushBatchOutcome()
        if (items.size == 1) {
            return if (block(items.first())) PushBatchOutcome(succeeded = 1) else PushBatchOutcome(failed = 1)
        }
        val semaphore = Semaphore(concurrency)
        val successCount = AtomicInteger(0)
        val failCount = AtomicInteger(0)
        coroutineScope {
            items.map { item ->
                async {
                    semaphore.withPermit {
                        if (block(item)) successCount.incrementAndGet() else failCount.incrementAndGet()
                    }
                }
            }.awaitAll()
        }
        return PushBatchOutcome(succeeded = successCount.get(), failed = failCount.get())
    }

    private suspend fun pushSalesBatched(
        sales: List<com.example.core.database.SaleEntity>
    ): PushBatchOutcome {
        if (sales.isEmpty()) return PushBatchOutcome()
        val itemsBySale = HashMap<String, MutableList<com.example.core.database.SaleItemEntity>>(sales.size)
        val paymentsBySale = HashMap<String, MutableList<com.example.core.database.SalePaymentEntity>>(sales.size)
        for (chunk in sales.map { it.id }.chunked(200)) {
            db.saleDao().getItemsForSales(chunk).groupByTo(itemsBySale) { it.saleId }
            db.saleDao().getPaymentsForSales(chunk).groupByTo(paymentsBySale) { it.saleId }
        }
        val bundles = sales.map { sale ->
            CloudSaleBundle(
                sale = sale,
                items = itemsBySale[sale.id].orEmpty(),
                payments = paymentsBySale[sale.id].orEmpty()
            )
        }
        val failedIds = cloud.pushSalesBatch(bundles)
        return PushBatchOutcome(succeeded = bundles.size - failedIds.size, failed = failedIds.size)
    }

    private fun recordError(message: String, t: Throwable) {
        _status.update { it.copy(lastError = message) }
        AppErrorLogger.logWarning("SYNC", message, "MultiDeviceSyncEngine", t)
    }

    companion object {
        private const val RECONNECT_DEBOUNCE_MS = 1_500L
        private const val MAX_CONSECUTIVE_QUEUE_FAILURES = 3
    }
}
