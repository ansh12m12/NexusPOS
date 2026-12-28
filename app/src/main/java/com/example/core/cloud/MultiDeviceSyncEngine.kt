package com.example.core.cloud

import androidx.room.withTransaction
import com.example.core.data.ConnectivityMonitor
import com.example.core.data.OperationsRepository
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.StockMovementEntity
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Coordinates real-time Firestore listeners, append-only stock movement replay,
 * offline retry queue flushing, and shop-code staff invites across devices.
 *
 * Conflict policy:
 * - Products: latest updatedAtMs wins for catalog metadata (stock preserved from replay).
 * - Stock movements: append-only deduplicated by id/idempotencyKey; replays stock_qty deterministically.
 * - Sales: atomic bundles with embedded items & payments; latest updatedAtMs wins for status/returns.
 */
class MultiDeviceSyncEngine(
    private val db: RetailCoreDatabase,
    private val cloud: CloudSyncBackend,
    private val prefs: AppPreferences,
    private val eventBus: DomainEventBus,
    private val connectivity: ConnectivityMonitor? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val _status = MutableStateFlow(MultiDeviceSyncStatus())
    val status: StateFlow<MultiDeviceSyncStatus> = _status.asStateFlow()

    internal val customerFinance = CustomerFinanceSyncHandler(
        db = db,
        cloud = cloud,
        enqueueEntity = ::enqueueEntity,
        finishQueueAttempt = ::finishQueueAttempt
    )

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
            } else {
                stopRealtimeListeners()
                _status.update { it.copy(enabled = false, isListening = false) }
            }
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

        realtimeJob = scope.launch {
            launch {
                cloud.observeRemoteProducts(orgId)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        recordError("Product listener error: ${e.message}", e)
                    }
                    .collect { list ->
                        applyRemoteProducts(orgId, list)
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
                } else if (ev is DomainEvent.SaleReturned && ev.orgId == orgId) {
                    enqueueAndPushSale(orgId, ev.saleId)
                } else if (ev is DomainEvent.CustomerPaymentRecorded && ev.orgId == orgId) {
                    customerFinance.pushLedgerForCustomer(orgId, ev.customerId)
                } else if (ev is DomainEvent.ProductTagsUpdated && ev.orgId == orgId) {
                    enqueueAndPushProduct(orgId, ev.productId)
                } else if (ev is DomainEvent.PoReceived && ev.orgId == orgId) {
                    flushRetryQueue(orgId)
                    pushRecentMovementsForOrg(orgId)
                }
            }
        }

        connectivity?.let { monitor ->
            connectivityJob = scope.launch {
                monitor.isOnline.distinctUntilChanged().collect { online ->
                    if (online) flushRetryQueue(orgId)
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
        if (enabled) startRealtime(orgId) else stop()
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
        db.productDao().getAllForSync(orgId).size,
        db.stockMovementDao().getAllForSync(orgId).size,
        db.saleDao().getAllForSync(orgId).size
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

    internal suspend fun applyRemoteCustomers(orgId: String, list: List<com.example.core.database.CustomerEntity>) {
        if (customerFinance.applyRemoteCustomers(orgId, list) > 0) {
            _status.update { it.copy(lastCustomersSynced = list.size, lastSyncedAtMs = System.currentTimeMillis()) }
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

    fun pushMovementsForProductIfEnabled(orgId: String, productId: String) {
        if (!_status.value.enabled || activeOrgId != orgId) return
        scope.launch {
            enqueueAndPushProduct(orgId, productId)
            val recent = db.stockMovementDao().getAllForSync(orgId)
                .filter { it.productId == productId }
                .takeLast(5)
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
            pushRecentMovementsForOrg(orgId, refIdFilter = saleId)
        }
        return finishQueueAttempt(queueItem, pushed)
    }

    private suspend fun pushRecentMovementsForOrg(orgId: String, refIdFilter: String? = null) {
        val movements = db.stockMovementDao().getAllForSync(orgId)
            .filter { refIdFilter == null || it.refId == refIdFilter }
        movements.forEach { mv ->
            val queueItem = enqueueEntity(orgId, "STOCK_MOVEMENT", mv.id, "APPEND", mv.createdAtMs)
            val pushed = cloud.pushStockMovement(mv)
            finishQueueAttempt(queueItem, pushed)
        }
    }

    suspend fun runFullSync(
        orgId: String,
        onProgress: ((String) -> Unit)? = null
    ): Result<MultiDeviceSyncStatus> = try {
        _status.update { it.copy(isSyncing = true, lastError = "") }

        onProgress?.invoke("Uploading catalog items...")
        val localProducts = db.productDao().getAllForSync(orgId)
        var pCount = 0
        for (p in localProducts) {
            val res = cloud.pushProduct(p)
            if (res.isSuccess) pCount++
        }

        onProgress?.invoke("Uploading stock movements...")
        val localMovements = db.stockMovementDao().getAllForSync(orgId)
        var mCount = 0
        for (mv in localMovements) {
            val res = cloud.pushStockMovement(mv)
            if (res.isSuccess) mCount++
        }

        onProgress?.invoke("Uploading sales & receipts...")
        val localSales = db.saleDao().getAllForSync(orgId)
        var sCount = 0
        for (sale in localSales) {
            val items = db.saleDao().getItemsForSale(sale.id)
            val payments = db.saleDao().getPaymentsForSale(sale.id)
            val res = cloud.pushSale(CloudSaleBundle(sale, items, payments))
            if (res.isSuccess) sCount++
        }

        onProgress?.invoke("Uploading customers, khata & expenses...")
        var cCount = customerFinance.pushAllCustomers(orgId)
        var lCount = customerFinance.pushAllLedger(orgId)
        var eCount = customerFinance.pushAllExpenses(orgId)

        onProgress?.invoke("Downloading updates & replaying ledgers...")
        cloud.fetchProducts(orgId).getOrNull()?.let { remoteProducts ->
            applyRemoteProducts(orgId, remoteProducts)
            pCount = maxOf(pCount, remoteProducts.size)
        }
        cloud.fetchStockMovements(orgId).getOrNull()?.let { remoteMoves ->
            applyRemoteStockMovements(orgId, remoteMoves)
            mCount = maxOf(mCount, remoteMoves.size)
        }
        cloud.fetchSales(orgId).getOrNull()?.let { remoteSales ->
            applyRemoteSales(orgId, remoteSales)
            sCount = maxOf(sCount, remoteSales.size)
        }
        cloud.fetchCustomers(orgId).getOrNull()?.let { remoteCustomers ->
            applyRemoteCustomers(orgId, remoteCustomers)
            cCount = maxOf(cCount, remoteCustomers.size)
        }
        cloud.fetchCreditLedger(orgId).getOrNull()?.let { remoteLedger ->
            applyRemoteCreditLedger(orgId, remoteLedger)
            lCount = maxOf(lCount, remoteLedger.size)
        }
        cloud.fetchExpenses(orgId).getOrNull()?.let { remoteExpenses ->
            applyRemoteExpenses(orgId, remoteExpenses)
            eCount = maxOf(eCount, remoteExpenses.count { !it.deleted })
        }

        flushRetryQueue(orgId)

        val now = System.currentTimeMillis()
        prefs.setLastSyncedAt(now)
        val pending = db.syncQueueDao().getPendingBatch(orgId, 100).size
        val nextStatus = _status.value.copy(
            enabled = true,
            isSyncing = false,
            lastSyncedAtMs = now,
            pendingQueueCount = pending,
            lastProductsSynced = pCount,
            lastMovementsSynced = mCount,
            lastSalesSynced = sCount,
            lastCustomersSynced = cCount,
            lastLedgerSynced = lCount,
            lastExpensesSynced = eCount,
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
                else -> customerFinance.retryItem(item) ?: continue
            }
            if (finishQueueAttempt(item, res).isSuccess) succeeded++
        }
        val remaining = db.syncQueueDao().getPendingBatch(orgId, 100).size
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
        db.withTransaction {
            val productDao = db.productDao()
            val movementDao = db.stockMovementDao()
            for (remote in remoteProducts) {
                if (remote.orgId != orgId) continue
                val local = productDao.getById(remote.id)
                val moveCount = movementDao.countForProduct(remote.id)
                val replayedQty = if (moveCount > 0) movementDao.sumMovementsForProduct(remote.id) else null
                val merged = StockReplayResolver.mergeProductMetadata(local, remote, replayedQty)
                if (merged != local) {
                    productDao.upsertFromSync(merged)
                }
            }
        }
        _status.update { it.copy(lastProductsSynced = remoteProducts.size, lastSyncedAtMs = System.currentTimeMillis()) }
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

    private suspend fun enqueueEntity(
        orgId: String,
        entityType: String,
        entityId: String,
        operation: String,
        versionMs: Long
    ): SyncQueueEntity {
        val now = System.currentTimeMillis()
        val idKey = "${entityType}_${entityId}_$versionMs"
        val item = SyncQueueEntity(
            id = "sq_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            idempotencyKey = idKey,
            orgId = orgId,
            entityType = entityType,
            entityId = entityId,
            operation = operation,
            payloadJson = "{}",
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
            Result.failure(result.exceptionOrNull() ?: IllegalStateException(msg))
        }
    }

    private fun recordError(message: String, t: Throwable) {
        _status.update { it.copy(lastError = message) }
        AppErrorLogger.logWarning("SYNC", message, "MultiDeviceSyncEngine", t)
    }
}
