package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.BackupExportResult
import com.example.core.data.InventoryRepository
import com.example.core.data.OperationsRepository
import com.example.core.data.QuotaSnapshot
import com.example.core.data.toProxy
import com.example.core.database.BackupRecordEntity
import com.example.core.database.BranchEntity
import com.example.core.database.BranchTransferEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.PharmacyDispenseLogEntity
import com.example.core.database.ProductEntity
import com.example.core.database.SyncConflictEntity
import com.example.core.database.SyncQueueEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OperationsViewModel(
    private val opsRepo: OperationsRepository,
    invRepo: InventoryRepository,
    private val orgId: String
) : ViewModel() {

    val branches: StateFlow<List<BranchEntity>> = opsRepo.observeBranches(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val transfers: StateFlow<List<BranchTransferEntity>> = opsRepo.observeTransfers(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val products: StateFlow<List<ProductEntity>> = invRepo.observeProducts(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val backups: StateFlow<List<BackupRecordEntity>> = opsRepo.observeBackups(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val syncQueue: StateFlow<List<SyncQueueEntity>> = opsRepo.observeSyncQueue(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val syncedCount: StateFlow<Int> = opsRepo.observeSyncedCount(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val conflicts: StateFlow<List<SyncConflictEntity>> = opsRepo.observeConflicts(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pharmacyLogs: StateFlow<List<PharmacyDispenseLogEntity>> = opsRepo.observePharmacyLogs(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val expiringProducts: StateFlow<List<ProductEntity>> = opsRepo.observeExpiringProducts(orgId, 30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _quota = MutableStateFlow(QuotaSnapshot(0, estimatedDailyWrites = 0, estimatedStorageBytes = 0L))
    val quota: StateFlow<QuotaSnapshot> = _quota.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    init {
        refreshQuota()
    }

    fun refreshQuota() {
        viewModelScope.launch {
            val pending = syncQueue.value.count { it.status != "SYNCED" }
            val snap = withContext(Dispatchers.IO) {
                opsRepo.estimateQuota(orgId, syncedCount.value, pending)
            }
            _quota.value = snap
        }
    }

    fun createBranch(
        actor: EmployeeEntity,
        code: String,
        name: String,
        address: String,
        phone: String,
        onResult: (Result<BranchEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val res = opsRepo.createBranch(orgId, actor.toProxy(), code, name, address, phone)
            onResult(res)
        }
    }

    fun toggleBranchActive(actor: EmployeeEntity, branchId: String, active: Boolean, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(opsRepo.toggleBranchActive(orgId, actor.toProxy(), branchId, active))
        }
    }

    fun switchActiveBranch(branchId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            opsRepo.switchActiveBranch(orgId, branchId)
            onDone()
        }
    }

    fun transferStock(
        actor: EmployeeEntity,
        fromBranchId: String,
        toBranchId: String,
        productId: String,
        qty: Double,
        note: String,
        onResult: (Result<BranchTransferEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val res = opsRepo.transferStockBetweenBranches(
                orgId, actor.toProxy(), fromBranchId, toBranchId, productId, qty, note
            )
            onResult(res)
        }
    }

    fun retrySyncItem(actor: EmployeeEntity, branchId: String, itemId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(opsRepo.resetSyncItemForImmediateRetry(orgId, branchId, actor.toProxy(), itemId))
        }
    }

    fun resolveConflict(actor: EmployeeEntity, branchId: String, conflictId: String, keepLocal: Boolean, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(opsRepo.resolveConflict(orgId, branchId, actor.toProxy(), conflictId, keepLocal))
        }
    }

    fun createEncryptedBackup(
        actor: EmployeeEntity,
        branchId: String,
        passphrase: String,
        fileLabel: String,
        onResult: (Result<BackupExportResult>) -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = withContext(Dispatchers.IO) {
                opsRepo.createEncryptedBackup(orgId, branchId, actor.toProxy(), passphrase, fileLabel)
            }
            _busy.value = false
            refreshQuota()
            onResult(res)
        }
    }

    fun restoreEncryptedBackup(
        actor: EmployeeEntity,
        branchId: String,
        archiveBytes: ByteArray,
        passphrase: String,
        fileLabel: String,
        onResult: (Result<BackupRecordEntity>) -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = withContext(Dispatchers.IO) {
                opsRepo.restoreEncryptedBackup(orgId, branchId, actor.toProxy(), archiveBytes, passphrase, fileLabel)
            }
            _busy.value = false
            refreshQuota()
            onResult(res)
        }
    }

    fun logPharmacyDispense(
        actor: EmployeeEntity,
        branchId: String,
        product: ProductEntity,
        scheduleClass: String,
        batchNumber: String,
        expiryDateMs: Long,
        doctorName: String,
        prescriptionRef: String,
        customerName: String,
        allowExpiredOverride: Boolean,
        onResult: (Result<PharmacyDispenseLogEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val res = opsRepo.logPharmacyDispense(
                orgId = orgId,
                branchId = branchId,
                actor = actor.toProxy(),
                product = product,
                scheduleClass = scheduleClass,
                batchNumber = batchNumber,
                expiryDateMs = expiryDateMs,
                doctorName = doctorName,
                prescriptionRef = prescriptionRef,
                customerName = customerName,
                allowExpiredOverride = allowExpiredOverride
            )
            onResult(res)
        }
    }
}
