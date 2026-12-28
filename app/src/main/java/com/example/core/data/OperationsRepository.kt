package com.example.core.data

import androidx.room.withTransaction
import com.example.core.database.AuditLogEntity
import com.example.core.database.BackupRecordEntity
import com.example.core.database.BranchEntity
import com.example.core.database.BranchTransferEntity
import com.example.core.database.PharmacyDispenseLogEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.StockMovementEntity
import com.example.core.database.SyncConflictEntity
import com.example.core.database.SyncQueueEntity
import com.example.core.datastore.AppPreferences
import com.example.core.domain.ValidationGuards
import com.example.core.security.EmployeeRole
import com.example.core.security.EncryptedBackupEngine
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class QuotaSnapshot(
    val estimatedDailyReads: Int,
    val dailyReadsLimit: Int = 50_000,
    val estimatedDailyWrites: Int,
    val dailyWritesLimit: Int = 20_000,
    val estimatedStorageBytes: Long,
    val storageLimitBytes: Long = 1_073_741_824L // 1 GiB Spark free tier
) {
    val readFraction: Float get() = (estimatedDailyReads.toFloat() / dailyReadsLimit).coerceIn(0f, 1f)
    val writeFraction: Float get() = (estimatedDailyWrites.toFloat() / dailyWritesLimit).coerceIn(0f, 1f)
    val storageFraction: Float get() = (estimatedStorageBytes.toFloat() / storageLimitBytes).coerceIn(0f, 1f)
    val isWarning: Boolean get() = readFraction >= 0.70f || writeFraction >= 0.70f || storageFraction >= 0.70f
    val isCritical: Boolean get() = readFraction >= 0.90f || writeFraction >= 0.90f || storageFraction >= 0.90f
}

data class BackupExportResult(
    val archiveBytes: ByteArray,
    val record: BackupRecordEntity
)

class OperationsRepository(
    private val db: RetailCoreDatabase,
    private val prefs: AppPreferences
) {
    fun observeBranches(orgId: String): Flow<List<BranchEntity>> =
        db.branchDao().observeByOrg(orgId)

    fun observeTransfers(orgId: String): Flow<List<BranchTransferEntity>> =
        db.branchTransferDao().observeAll(orgId)

    fun observeBackups(orgId: String): Flow<List<BackupRecordEntity>> =
        db.backupRecordDao().observeAll(orgId)

    fun observeSyncQueue(orgId: String): Flow<List<SyncQueueEntity>> =
        db.syncQueueDao().observeAll(orgId)

    fun observeSyncedCount(orgId: String): Flow<Int> =
        db.syncQueueDao().observeSyncedCount(orgId)

    fun observeConflicts(orgId: String): Flow<List<SyncConflictEntity>> =
        db.syncConflictDao().observeAll(orgId)

    fun observePharmacyLogs(orgId: String): Flow<List<PharmacyDispenseLogEntity>> =
        db.pharmacyDispenseDao().observeAll(orgId)

    fun observeExpiringProducts(orgId: String, withinDays: Int = 30): Flow<List<ProductEntity>> {
        val threshold = System.currentTimeMillis() + withinDays.toLong() * 86_400_000L
        return db.productDao().observeExpiringBefore(orgId, threshold)
    }

    suspend fun createBranch(
        orgId: String,
        actor: EmployeeEntityProxy,
        branchCode: String,
        name: String,
        address: String = "",
        phone: String = ""
    ): Result<BranchEntity> = runGuarded {
        requirePermission(actor.role, Permission.MANAGE_SETTINGS)
        val cleanCode = branchCode.trim().uppercase()
        val cleanName = name.trim()
        require(cleanCode.length in 2..16 && cleanCode.all { it.isLetterOrDigit() || it == '-' }) {
            "Branch code must be 2–16 alphanumeric characters."
        }
        require(cleanName.length >= 2) { "Branch name must be at least 2 characters." }
        val org = db.organisationDao().getById(orgId) ?: error("Organisation not found.")
        val now = System.currentTimeMillis()
        val syncState = if (isLocalOnlyOwner(org.ownerUid)) "LOCAL" else "QUEUED"
        val branch = BranchEntity(
            id = "br_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            orgId = orgId,
            branchCode = cleanCode,
            name = cleanName,
            address = address.trim(),
            phone = phone.trim(),
            active = true,
            syncVersion = 1L,
            syncState = syncState,
            createdAtMs = now,
            updatedAtMs = now
        )
        db.withTransaction {
            check(db.branchDao().getByCode(orgId, cleanCode) == null) {
                "Branch code '$cleanCode' already exists."
            }
            db.branchDao().upsert(branch)
            appendAudit(
                orgId, branch.id, actor, "BRANCH_CREATED", "BRANCH", branch.id,
                "Created branch '${branch.name}' (${branch.branchCode})", now
            )
        }
        branch
    }

    suspend fun toggleBranchActive(
        orgId: String,
        actor: EmployeeEntityProxy,
        branchId: String,
        active: Boolean
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.MANAGE_SETTINGS)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val branch = db.branchDao().getById(branchId) ?: error("Branch not found.")
            ValidationGuards.requireSameOrg(branch.orgId, orgId, "Branch")
            val all = db.branchDao().getAllByOrg(orgId)
            if (!active) {
                check(all.count { it.active } > 1) { "At least one branch must remain active." }
            }
            db.branchDao().setActive(branchId, active, now)
            appendAudit(
                orgId, branchId, actor, if (active) "BRANCH_ENABLED" else "BRANCH_DISABLED",
                "BRANCH", branchId, "${if (active) "Enabled" else "Disabled"} '${branch.name}'", now
            )
        }
    }

    suspend fun switchActiveBranch(orgId: String, branchId: String) {
        prefs.setActiveOrgAndBranch(orgId, branchId)
    }

    suspend fun transferStockBetweenBranches(
        orgId: String,
        actor: EmployeeEntityProxy,
        fromBranchId: String,
        toBranchId: String,
        productId: String,
        qty: Double,
        note: String = ""
    ): Result<BranchTransferEntity> = runGuarded {
        requirePermission(actor.role, Permission.EDIT_CATALOG_AND_STOCK)
        require(fromBranchId != toBranchId) { "Choose two different branches for transfer." }
        ValidationGuards.requireFinitePositive(qty, "Transfer quantity")
        val now = System.currentTimeMillis()
        db.withTransaction {
            val from = db.branchDao().getById(fromBranchId) ?: error("Source branch not found.")
            val to = db.branchDao().getById(toBranchId) ?: error("Destination branch not found.")
            val product = db.productDao().getById(productId) ?: error("Product not found.")
            ValidationGuards.requireSameOrg(from.orgId, orgId, "Source branch")
            ValidationGuards.requireSameOrg(to.orgId, orgId, "Destination branch")
            ValidationGuards.requireSameOrg(product.orgId, orgId, "Product")
            check(product.stockQty + 0.0001 >= qty) {
                "Insufficient stock (${product.stockQty} available) to transfer $qty."
            }
            val prefix = "TR-${from.branchCode}-"
            val existingNos = db.branchTransferDao().getTransferNumbersWithPrefix(orgId, prefix)
            val seqRegex = Regex("""^${Regex.escape(prefix)}(\d+)$""")
            val maxSeq = existingNos.mapNotNull { seqRegex.matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }.maxOrNull() ?: 0
            val seq = maxSeq + 1
            val transferNo = "$prefix${seq.toString().padStart(5, '0')}"
            val transfer = BranchTransferEntity(
                id = "trf_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = orgId,
                transferNo = transferNo,
                fromBranchId = from.id,
                fromBranchName = from.name,
                toBranchId = to.id,
                toBranchName = to.name,
                productId = product.id,
                productName = product.name,
                sku = product.sku,
                qty = round2(qty),
                unitCost = product.purchasePrice,
                batchNumber = product.batchNumber,
                status = "COMPLETED",
                note = note.trim(),
                employeeId = actor.id,
                employeeName = actor.displayName,
                createdAtMs = now
            )
            db.branchTransferDao().insert(transfer)

            // Balanced append-only stock movements preserve the org stock invariant while auditing branch flow.
            val afterOut = round2(product.stockQty - qty)
            val afterIn = round2(product.stockQty)
            db.stockMovementDao().append(
                StockMovementEntity(
                    id = "mov_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    idempotencyKey = "trf_out_${transfer.id}",
                    orgId = orgId,
                    branchId = from.id,
                    productId = product.id,
                    productName = product.name,
                    batchNumber = product.batchNumber,
                    refType = "TRANSFER_OUT",
                    refId = transfer.transferNo,
                    qtyDelta = -round2(qty),
                    balanceAfter = afterOut,
                    unitCost = product.purchasePrice,
                    note = "Transfer to ${to.name} (${to.branchCode})",
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    createdAtMs = now
                )
            )
            db.stockMovementDao().append(
                StockMovementEntity(
                    id = "mov_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    idempotencyKey = "trf_in_${transfer.id}",
                    orgId = orgId,
                    branchId = to.id,
                    productId = product.id,
                    productName = product.name,
                    batchNumber = product.batchNumber,
                    refType = "TRANSFER_IN",
                    refId = transfer.transferNo,
                    qtyDelta = round2(qty),
                    balanceAfter = afterIn,
                    unitCost = product.purchasePrice,
                    note = "Received from ${from.name} (${from.branchCode})",
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    createdAtMs = now + 1L
                )
            )
            appendAudit(
                orgId, from.id, actor, "BRANCH_TRANSFER", "TRANSFER", transfer.id,
                "$transferNo: ${transfer.qty}x ${product.name} from ${from.branchCode} to ${to.branchCode}", now
            )
            transfer
        }
    }

    suspend fun scheduleRetryWithBackoff(itemId: String, errorMsg: String, nowMs: Long = System.currentTimeMillis()): Long {
        val item = db.syncQueueDao().getById(itemId) ?: return 0L
        val nextRetryCount = item.retryCount + 1
        val nextRetryAt = nowMs + computeBackoffMs(nextRetryCount)
        db.syncQueueDao().updateStatus(itemId, "FAILED", nextRetryCount, errorMsg.take(240), nextRetryAt)
        return nextRetryAt
    }

    suspend fun resetSyncItemForImmediateRetry(orgId: String, branchId: String, actor: EmployeeEntityProxy, itemId: String): Result<Unit> = runGuarded {
        val existing = db.syncQueueDao().getById(itemId) ?: error("Queue item not found.")
        db.syncQueueDao().updateStatus(itemId, "PENDING", existing.retryCount, "", 0L)
        appendAudit(orgId, branchId, actor, "SYNC_RETRY_QUEUED", "SYNC_QUEUE", itemId, "Manual retry queued for ${existing.entityType}", System.currentTimeMillis())
    }

    suspend fun resolveConflict(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        conflictId: String,
        keepLocal: Boolean
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.MANAGE_BACKUP_AND_SYNC)
        val now = System.currentTimeMillis()
        val status = if (keepLocal) "KEPT_LOCAL" else "ACCEPTED_CLOUD"
        db.withTransaction {
            val conflict = db.syncConflictDao().getById(conflictId) ?: error("Conflict not found.")
            ValidationGuards.requireSameOrg(conflict.orgId, orgId, "Sync conflict")
            db.syncConflictDao().resolve(conflictId, status, now)
            appendAudit(
                orgId, branchId, actor, "SYNC_CONFLICT_RESOLVED", conflict.entityType, conflict.entityId,
                "Resolved conflict $conflictId -> $status", now
            )
        }
    }

    suspend fun estimateQuota(orgId: String, syncedQueueCount: Int, pendingQueueCount: Int): QuotaSnapshot {
        val sqlite = db.openHelper.readableDatabase
        val (_, rows) = EncryptedBackupEngine.dumpOrgTables(sqlite, orgId)
        val estBytes = rows.toLong() * 512L
        return QuotaSnapshot(
            estimatedDailyReads = (rows + syncedQueueCount).coerceAtLeast(0),
            estimatedDailyWrites = (syncedQueueCount + pendingQueueCount).coerceAtLeast(0),
            estimatedStorageBytes = estBytes
        )
    }

    suspend fun createEncryptedBackup(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        passphrase: String,
        fileLabel: String = "nexuspos_backup.nposbak"
    ): Result<BackupExportResult> = runGuarded {
        requirePermission(actor.role, Permission.MANAGE_BACKUP_AND_SYNC)
        val now = System.currentTimeMillis()
        val (tablesJson, count) = EncryptedBackupEngine.dumpOrgTables(db.openHelper.readableDatabase, orgId)
        val (archiveBytes, meta) = EncryptedBackupEngine.encrypt(orgId, tablesJson, count, passphrase, now)
        val record = BackupRecordEntity(
            id = "bkp_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            orgId = orgId,
            backupType = "EXPORT_AES256",
            fileLabel = fileLabel,
            sizeBytes = meta.sizeBytes,
            sha256Hex = meta.sha256Hex,
            recordCount = meta.recordCount,
            employeeName = actor.displayName,
            createdAtMs = now
        )
        db.withTransaction {
            db.backupRecordDao().insert(record)
            appendAudit(
                orgId, branchId, actor, "BACKUP_EXPORTED", "BACKUP", record.id,
                "Encrypted AES-256-GCM backup ($count records, ${meta.sizeBytes} bytes, sha256=${meta.sha256Hex.take(12)}...)", now
            )
        }
        BackupExportResult(archiveBytes, record)
    }

    suspend fun restoreEncryptedBackup(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        archiveBytes: ByteArray,
        passphrase: String,
        fileLabel: String = "restored.nposbak"
    ): Result<BackupRecordEntity> = runGuarded {
        requirePermission(actor.role, Permission.MANAGE_BACKUP_AND_SYNC)
        val decrypted = EncryptedBackupEngine.decryptAndVerify(archiveBytes, passphrase)
        val now = System.currentTimeMillis()
        val record = BackupRecordEntity(
            id = "rst_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            orgId = orgId,
            backupType = "RESTORE_VERIFIED",
            fileLabel = fileLabel,
            sizeBytes = archiveBytes.size.toLong(),
            sha256Hex = decrypted.sha256Hex,
            recordCount = decrypted.recordCount,
            employeeName = actor.displayName,
            createdAtMs = now
        )
        db.withTransaction {
            EncryptedBackupEngine.restoreOrgTables(db.openHelper.writableDatabase, decrypted, expectedOrgId = orgId)
            db.backupRecordDao().insert(record)
            appendAudit(
                orgId, branchId, actor, "BACKUP_RESTORED", "BACKUP", record.id,
                "Verified SHA-256 & restored ${decrypted.recordCount} records from $fileLabel", now
            )
        }
        record
    }

    suspend fun logPharmacyDispense(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        product: ProductEntity,
        scheduleClass: String,
        batchNumber: String,
        expiryDateMs: Long,
        doctorName: String,
        prescriptionRef: String,
        customerName: String = "Walk-in Patient",
        saleId: String = "",
        invoiceNo: String = "",
        allowExpiredOverride: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Result<PharmacyDispenseLogEntity> = runGuarded {
        requirePermission(actor.role, Permission.POS_CHECKOUT)
        ValidationGuards.requireSameOrg(product.orgId, orgId, "Product")
        val sched = scheduleClass.uppercase()
        val cleanBatch = batchNumber.trim()
        val cleanDoc = doctorName.trim()
        require(cleanBatch.isNotBlank()) { "Batch number is required for Pharmacy Mode dispensing." }
        if (sched in setOf("H", "H1", "X")) {
            require(cleanDoc.length >= 2) { "Prescribing doctor name is mandatory for Schedule $sched medicines." }
        }
        if (expiryDateMs in 1L..nowMs) {
            if (!allowExpiredOverride) {
                error("Batch $cleanBatch is EXPIRED. Dispensing blocked for safety.")
            } else {
                requirePermission(actor.role, Permission.PROCESS_RETURNS)
            }
        }
        val entry = PharmacyDispenseLogEntity(
            id = "rx_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            orgId = orgId,
            branchId = branchId,
            saleId = saleId,
            invoiceNo = invoiceNo,
            customerName = customerName.trim().ifBlank { "Walk-in Patient" },
            productId = product.id,
            productName = product.name,
            batchNumber = cleanBatch,
            expiryDateMs = expiryDateMs,
            scheduleClass = sched,
            doctorName = cleanDoc,
            prescriptionRef = prescriptionRef.trim(),
            dispensedBy = actor.displayName,
            createdAtMs = nowMs
        )
        db.withTransaction {
            db.pharmacyDispenseDao().insert(entry)
            appendAudit(
                orgId, branchId, actor, "PHARMACY_DISPENSED", "PHARMACY", entry.id,
                "Schedule $sched: ${product.name} (Batch $cleanBatch) Dr. $cleanDoc", nowMs
            )
        }
        entry
    }

    private suspend fun appendAudit(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        action: String,
        entityType: String,
        entityId: String,
        details: String,
        now: Long
    ) {
        db.auditLogDao().append(
            AuditLogEntity(
                id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                idempotencyKey = ValidationGuards.uniqueAuditKey(action, entityId, now),
                orgId = orgId,
                branchId = branchId,
                employeeId = actor.id,
                employeeName = actor.displayName,
                action = action,
                entityType = entityType,
                entityId = entityId,
                details = details,
                syncState = "LOCAL",
                createdAtMs = now
            )
        )
    }

    private fun requirePermission(roleRaw: String, perm: Permission) {
        val role = EmployeeRole.fromRaw(roleRaw)
        check(RbacPolicy.hasPermission(role, perm)) {
            "Role ${role.label} does not have permission for this action."
        }
    }

    private suspend fun <T> runGuarded(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    companion object {
        fun computeBackoffMs(retryCount: Int): Long = when {
            retryCount <= 1 -> 30_000L       // 30s
            retryCount == 2 -> 120_000L      // 2m
            retryCount == 3 -> 600_000L      // 10m
            else -> 3_600_000L               // 1h
        }
    }
}
