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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
        finishQueueAttempt = ::finishQueueAttempt
    )

    private val retentionManager = SyncRetentionManager(db = db, prefs = prefs)

    private var activeOrgId: String? = null
    private var realtimeJob: Job? = null
    private var eventJob: Job? = null
    private var connectivityJob: Job? = null
    private var shopCodeJob: Job? = null

    fun startIfEnabled(orgId: String, userUid: String?) {
        shopCodeJob?.cancel()
        shopCodeJob = null
        if (orgId.isBlank() || userUid.isNullOrBlank()) {
            stop()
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

    fun startRealtime(orgId: String) {
        if (orgId.isBlank()) return
        if (activeOrgId == orgId && realtimeJob?.isActive == true) return
        stopRealtimeListeners()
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
                monitor.isOnline.distinctUntilChanged().collect { online ->
                    if (online) {
                        flushRetryQueue(orgId)
                        runDeltaSync(orgId)
                    }
                }
            }
        }
    }

    private fun stopRealtimeListeners() {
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
        shopCodeJob?.cancel()
        shopCodeJob = null
        stopRealtimeListeners()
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
     * - If no watermark exists yet, automatically bootstraps with [runFullSync].
     * - Otherwise pushes only records changed since the last push watermark (plus pending queue),
     *   pulls only docs with server timestamp > (watermark - 5s overlap), updates watermarks,
     *   and runs periodic retention pruning.
     */
    suspend fun runDeltaSync(
        orgId: String,
        onProgress: ((String) -> Unit)? = null
    ): Result<MultiDeviceSyncStatus> {
        val wm = prefs.loadSyncWatermarks(orgId)
        if (!wm.hasAnyWatermark()) {
            return runFullSync(orgId, onProgress)
        }
        return try {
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
            var pCount = pushConcurrently(changedProducts) { cloud.pushProduct(it).isSuccess }

            val changedMovements = if (safePushSince > 0L) {
                db.stockMovementDao().getChangedSince(orgId, safePushSince)
            } else {
                db.stockMovementDao().getAllForSync(orgId)
            }
            var mCount = pushConcurrently(changedMovements) { cloud.pushStockMovement(it).isSuccess }

            val changedSales = if (safePushSince > 0L) {
                db.saleDao().getChangedSince(orgId, safePushSince)
            } else {
                db.saleDao().getAllForSync(orgId)
            }
            var sCount = pushSalesBatched(changedSales)

            var cCount = customerFinance.pushAllCustomers(orgId, safePushSince)
            var lCount = customerFinance.pushAllLedger(orgId, safePushSince)
            var eCount = customerFinance.pushAllExpenses(orgId, safePushSince)

            val changedHeldBills = if (safePushSince > 0L) {
                db.heldBillDao().getChangedSince(orgId, safePushSince)
            } else {
                db.heldBillDao().getAllForOrg(orgId)
            }
            var hCount = pushConcurrently(changedHeldBills) { bill ->
                val rec = RemoteHeldBillRecord(
                    bill = bill,
                    status = RemoteHeldBillRecord.STATUS_ACTIVE,
                    updatedAtMs = bill.updatedAtMs
                )
                cloud.pushHeldBill(rec).isSuccess
            }
            prefs.setSyncLastPushMs(orgId, pushStartMs)

            onProgress?.invoke("Pulling new branch updates...")
            cloud.fetchProductsSince(orgId, wm.safeSince(wm.productsMs)).getOrNull()?.let { list ->
                applyRemoteProducts(orgId, list)
                pCount = maxOf(pCount, list.size)
                list.maxOfOrNull { it.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.PRODUCTS, it) }
            }
            cloud.fetchStockMovementsSince(orgId, wm.safeSince(wm.stockMovementsMs)).getOrNull()?.let { list ->
                applyRemoteStockMovements(orgId, list)
                mCount = maxOf(mCount, list.size)
                list.maxOfOrNull { it.createdAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.STOCK_MOVEMENTS, it) }
            }
            cloud.fetchSalesSince(orgId, wm.safeSince(wm.salesMs)).getOrNull()?.let { list ->
                applyRemoteSales(orgId, list)
                sCount = maxOf(sCount, list.size)
                list.maxOfOrNull { it.sale.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.SALES, it) }
            }
            cloud.fetchCustomersSince(orgId, wm.safeSince(wm.customersMs)).getOrNull()?.let { list ->
                applyRemoteCustomers(orgId, list)
                cCount = maxOf(cCount, list.size)
                list.maxOfOrNull { it.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.CUSTOMERS, it) }
            }
            cloud.fetchCreditLedgerSince(orgId, wm.safeSince(wm.creditLedgerMs)).getOrNull()?.let { list ->
                applyRemoteCreditLedger(orgId, list)
                lCount = maxOf(lCount, list.size)
                list.maxOfOrNull { it.createdAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.CREDIT_LEDGER, it) }
            }
            cloud.fetchExpensesSince(orgId, wm.safeSince(wm.expensesMs)).getOrNull()?.let { list ->
                applyRemoteExpenses(orgId, list)
                eCount = maxOf(eCount, list.count { !it.deleted })
                list.maxOfOrNull { it.expense.createdAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.EXPENSES, it) }
            }
            cloud.fetchHeldBillsSince(orgId, wm.safeSince(wm.heldBillsMs)).getOrNull()?.let { list ->
                applyRemoteHeldBills(orgId, list)
                hCount = maxOf(hCount, list.count { it.isActive })
                list.maxOfOrNull { it.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.HELD_BILLS, it) }
            }

            val retention = retentionManager.pruneIfDue(orgId)
            val now = System.currentTimeMillis()
            prefs.setLastSyncedAt(now)
            val pending = db.syncQueueDao().countPending(orgId)
            val openConflicts = db.syncConflictDao().countOpen(orgId)
            val nextStatus = _status.value.copy(
                enabled = true,
                isSyncing = false,
                lastSyncedAtMs = now,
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
                lastError = ""
            )
            _status.value = nextStatus
            Result.success(nextStatus)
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
    ): Result<MultiDeviceSyncStatus> = try {
        _status.update { it.copy(isSyncing = true, lastError = "") }
        val pushStartMs = System.currentTimeMillis()

        onProgress?.invoke("Uploading catalog items...")
        val localProducts = db.productDao().getAllForSync(orgId)
        var pCount = pushConcurrently(localProducts) { cloud.pushProduct(it).isSuccess }

        onProgress?.invoke("Uploading stock movements...")
        val localMovements = db.stockMovementDao().getAllForSync(orgId)
        var mCount = pushConcurrently(localMovements) { cloud.pushStockMovement(it).isSuccess }

        onProgress?.invoke("Uploading sales & receipts...")
        val localSales = db.saleDao().getAllForSync(orgId)
        var sCount = pushSalesBatched(localSales)

        onProgress?.invoke("Uploading customers, khata & expenses...")
        var cCount = customerFinance.pushAllCustomers(orgId)
        var lCount = customerFinance.pushAllLedger(orgId)
        var eCount = customerFinance.pushAllExpenses(orgId)

        onProgress?.invoke("Sharing held bills...")
        val localHeldBills = db.heldBillDao().getAllForOrg(orgId)
        var hCount = pushConcurrently(localHeldBills) { bill ->
            val rec = RemoteHeldBillRecord(
                bill = bill,
                status = RemoteHeldBillRecord.STATUS_ACTIVE,
                updatedAtMs = bill.updatedAtMs
            )
            cloud.pushHeldBill(rec).isSuccess
        }
        prefs.setSyncLastPushMs(orgId, pushStartMs)

        onProgress?.invoke("Downloading updates & replaying ledgers...")
        cloud.fetchProducts(orgId).getOrNull()?.let { remoteProducts ->
            applyRemoteProducts(orgId, remoteProducts)
            pCount = maxOf(pCount, remoteProducts.size)
            remoteProducts.maxOfOrNull { it.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.PRODUCTS, it) }
        }
        cloud.fetchStockMovements(orgId).getOrNull()?.let { remoteMoves ->
            applyRemoteStockMovements(orgId, remoteMoves)
            mCount = maxOf(mCount, remoteMoves.size)
            remoteMoves.maxOfOrNull { it.createdAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.STOCK_MOVEMENTS, it) }
        }
        cloud.fetchSales(orgId).getOrNull()?.let { remoteSales ->
            applyRemoteSales(orgId, remoteSales)
            sCount = maxOf(sCount, remoteSales.size)
            remoteSales.maxOfOrNull { it.sale.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.SALES, it) }
        }
        cloud.fetchCustomers(orgId).getOrNull()?.let { remoteCustomers ->
            applyRemoteCustomers(orgId, remoteCustomers)
            cCount = maxOf(cCount, remoteCustomers.size)
            remoteCustomers.maxOfOrNull { it.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.CUSTOMERS, it) }
        }
        cloud.fetchCreditLedger(orgId).getOrNull()?.let { remoteLedger ->
            applyRemoteCreditLedger(orgId, remoteLedger)
            lCount = maxOf(lCount, remoteLedger.size)
            remoteLedger.maxOfOrNull { it.createdAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.CREDIT_LEDGER, it) }
        }
        cloud.fetchExpenses(orgId).getOrNull()?.let { remoteExpenses ->
            applyRemoteExpenses(orgId, remoteExpenses)
            eCount = maxOf(eCount, remoteExpenses.count { !it.deleted })
            remoteExpenses.maxOfOrNull { it.expense.createdAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.EXPENSES, it) }
        }
        cloud.fetchHeldBillsSince(orgId, 0L).getOrNull()?.let { remoteHeld ->
            applyRemoteHeldBills(orgId, remoteHeld)
            hCount = maxOf(hCount, remoteHeld.count { it.isActive })
            remoteHeld.maxOfOrNull { it.updatedAtMs }?.let { prefs.updateSyncWatermark(orgId, SyncCollectionKey.HELD_BILLS, it) }
        }

        flushRetryQueue(orgId)
        val retention = retentionManager.pruneIfDue(orgId)

        val now = System.currentTimeMillis()
        prefs.setLastSyncedAt(now)
        val pending = db.syncQueueDao().countPending(orgId)
        val openConflicts = db.syncConflictDao().countOpen(orgId)
        val nextStatus = _status.value.copy(
            enabled = true,
            isSyncing = false,
            lastSyncedAtMs = now,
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
            lastError = ""
        )
        _status.value = nextStatus
        Result.success(nextStatus)
    } catch (e: CancellationException) {
        _status.update { it.copy(isSyncing = false) }
        throw e
    } catch (e: Exception) {
        _status.update { it.copy(isSyncing = false, lastError = e.message ?: "Sync failed") }
        AppErrorLogger.logError("SYNC", "Full multi-device sync failed", "MultiDeviceSyncEngine", e)
        Result.failure(e)
    }

    suspend fun runRetentionNow(orgId: String): SyncRetentionSummary {
        val summary = retentionManager.pruneIfDue(orgId, force = true)
        _status.update { it.copy(lastPrunedCount = summary.totalPruned) }
        return summary
    }

    suspend fun flushRetryQueue(orgId: String): Int {
        val now = System.currentTimeMillis()
        val pending = db.syncQueueDao().getPendingBatch(orgId, 50)
            .filter { it.nextRetryMs <= now }
        var succeeded = 0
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
            if (finishQueueAttempt(item, res).isSuccess) succeeded++
        }
        val remaining = db.syncQueueDao().countPending(orgId)
        _status.update {
            it.copy(
                pendingQueueCount = remaining,
                lastSyncedAtMs = if (succeeded > 0) now else it.lastSyncedAtMs
            )
        }
        return succeeded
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

    private suspend fun finishQueueAttempt(item: SyncQueueEntity, result: Result<Unit>): Result<Unit> {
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
            onBackgroundSyncNeeded?.invoke(item.orgId)
            Result.failure(result.exceptionOrNull() ?: IllegalStateException(msg))
        }
    }

    private suspend fun <T> pushConcurrently(
        items: List<T>,
        concurrency: Int = 4,
        block: suspend (T) -> Boolean
    ): Int {
        if (items.isEmpty()) return 0
        if (items.size == 1) return if (block(items.first())) 1 else 0
        val semaphore = Semaphore(concurrency)
        val successCount = AtomicInteger(0)
        coroutineScope {
            items.map { item ->
                async {
                    semaphore.withPermit {
                        if (block(item)) successCount.incrementAndGet()
                    }
                }
            }.awaitAll()
        }
        return successCount.get()
    }

    private suspend fun pushSalesBatched(
        sales: List<com.example.core.database.SaleEntity>
    ): Int {
        if (sales.isEmpty()) return 0
        val itemsBySale = HashMap<String, MutableList<com.example.core.database.SaleItemEntity>>(sales.size)
        val paymentsBySale = HashMap<String, MutableList<com.example.core.database.SalePaymentEntity>>(sales.size)
        for (chunk in sales.map { it.id }.chunked(200)) {
            db.saleDao().getItemsForSales(chunk).groupByTo(itemsBySale) { it.saleId }
            db.saleDao().getPaymentsForSales(chunk).groupByTo(paymentsBySale) { it.saleId }
        }
        return pushConcurrently(sales) { sale ->
            val items = itemsBySale[sale.id].orEmpty()
            val payments = paymentsBySale[sale.id].orEmpty()
            cloud.pushSale(CloudSaleBundle(sale, items, payments)).isSuccess
        }
    }

    private fun recordError(message: String, t: Throwable) {
        _status.update { it.copy(lastError = message) }
        AppErrorLogger.logWarning("SYNC", message, "MultiDeviceSyncEngine", t)
    }
}
