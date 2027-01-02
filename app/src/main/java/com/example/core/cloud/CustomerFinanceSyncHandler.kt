package com.example.core.cloud

import androidx.room.withTransaction
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SyncQueueEntity

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger

internal data class PushBatchOutcome(
    val succeeded: Int = 0,
    val failed: Int = 0
) {
    val allSucceeded: Boolean get() = failed == 0
}

/**
 * Modular handler for customers, append-only khata (credit_ledger),
 * and expenses (with owner-only soft-delete propagation).
 */
internal class CustomerFinanceSyncHandler(
    private val db: RetailCoreDatabase,
    private val cloud: CloudSyncBackend,
    private val enqueueEntity: suspend (orgId: String, entityType: String, entityId: String, operation: String, versionMs: Long) -> SyncQueueEntity,
    private val finishQueueAttempt: suspend (item: SyncQueueEntity, result: Result<Unit>) -> Result<Unit>
) {
    suspend fun pushCustomer(orgId: String, customerId: String): Result<Unit> {
        val customer = db.customerDao().getById(customerId) ?: return Result.success(Unit)
        if (customer.orgId != orgId) return Result.success(Unit)
        val q = enqueueEntity(orgId, "CUSTOMER", customer.id, "UPSERT", customer.updatedAtMs)
        return finishQueueAttempt(q, cloud.pushCustomer(customer))
    }

    suspend fun pushAllCustomers(orgId: String, sinceMs: Long = 0L): PushBatchOutcome {
        val customers = if (sinceMs > 0L) {
            db.customerDao().getChangedSince(orgId, sinceMs)
        } else {
            db.customerDao().getAllForSync(orgId)
        }
        if (customers.isEmpty()) return PushBatchOutcome()
        val failedIds = cloud.pushCustomersBatch(customers)
        return PushBatchOutcome(
            succeeded = customers.size - failedIds.size,
            failed = failedIds.size
        )
    }

    suspend fun pushLedgerForCustomer(orgId: String, customerId: String, limitRecent: Int = 5) {
        val entries = if (customerId.isNotBlank()) {
            db.creditLedgerDao().getRecentByCustomer(orgId, customerId, limitRecent).asReversed()
        } else {
            db.creditLedgerDao().getAllForSync(orgId).takeLast(limitRecent)
        }
        for (entry in entries) {
            val q = enqueueEntity(orgId, "CREDIT_LEDGER", entry.id, "APPEND", entry.createdAtMs)
            finishQueueAttempt(q, cloud.pushCreditLedgerEntry(entry))
        }
    }

    suspend fun pushLedgerForSale(orgId: String, saleId: String) {
        val entries = db.creditLedgerDao().getByBillSaleOrRef(orgId, saleId)
        for (entry in entries) {
            val q = enqueueEntity(orgId, "CREDIT_LEDGER", entry.id, "APPEND", entry.createdAtMs)
            finishQueueAttempt(q, cloud.pushCreditLedgerEntry(entry))
        }
    }

    suspend fun pushAllLedger(orgId: String, sinceMs: Long = 0L): PushBatchOutcome {
        val entries = if (sinceMs > 0L) {
            db.creditLedgerDao().getChangedSince(orgId, sinceMs)
        } else {
            db.creditLedgerDao().getAllForSync(orgId)
        }
        return pushConcurrently(entries) { cloud.pushCreditLedgerEntry(it).isSuccess }
    }

    suspend fun pushExpense(orgId: String, expenseId: String): Result<Unit> {
        val expense = db.expenseDao().getById(expenseId) ?: return Result.success(Unit)
        if (expense.orgId != orgId) return Result.success(Unit)
        val q = enqueueEntity(orgId, "EXPENSE", expense.id, "APPEND", expense.createdAtMs)
        return finishQueueAttempt(q, cloud.pushExpense(expense))
    }

    suspend fun softDeleteExpense(orgId: String, expenseId: String): Result<Unit> {
        val q = enqueueEntity(orgId, "EXPENSE_DELETE", expenseId, "DELETE", System.currentTimeMillis())
        return finishQueueAttempt(q, cloud.softDeleteExpense(orgId, expenseId))
    }

    suspend fun pushAllExpenses(orgId: String, sinceMs: Long = 0L): PushBatchOutcome {
        val expenses = if (sinceMs > 0L) {
            db.expenseDao().getChangedSince(orgId, sinceMs)
        } else {
            db.expenseDao().getAllForSync(orgId)
        }
        return pushConcurrently(expenses) { cloud.pushExpense(it).isSuccess }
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
        val ok = AtomicInteger(0)
        val fail = AtomicInteger(0)
        coroutineScope {
            items.map { item ->
                async {
                    semaphore.withPermit {
                        if (block(item)) ok.incrementAndGet() else fail.incrementAndGet()
                    }
                }
            }.awaitAll()
        }
        return PushBatchOutcome(succeeded = ok.get(), failed = fail.get())
    }

    suspend fun retryItem(item: SyncQueueEntity): Result<Unit>? = when (item.entityType) {
        "CUSTOMER" -> {
            val c = db.customerDao().getById(item.entityId)
            if (c == null) Result.success(Unit) else cloud.pushCustomer(c)
        }
        "CREDIT_LEDGER" -> {
            val entry = db.creditLedgerDao().getById(item.entityId)
            if (entry == null) Result.success(Unit) else cloud.pushCreditLedgerEntry(entry)
        }
        "EXPENSE" -> {
            val exp = db.expenseDao().getById(item.entityId)
            if (exp == null) Result.success(Unit) else cloud.pushExpense(exp)
        }
        "EXPENSE_DELETE" -> cloud.softDeleteExpense(item.orgId, item.entityId)
        else -> null
    }

    suspend fun applyRemoteCustomers(orgId: String, remoteCustomers: List<CustomerEntity>): Int {
        if (remoteCustomers.isEmpty()) return 0
        var applied = 0
        db.withTransaction {
            val dao = db.customerDao()
            val conflictDao = db.syncConflictDao()
            val now = System.currentTimeMillis()
            for (remote in remoteCustomers) {
                if (remote.orgId != orgId) continue
                val local = dao.getById(remote.id)
                val result = CustomerSyncResolver.mergeCustomerWithConflicts(local, remote)
                if (result.merged != local) {
                    dao.upsertFromSync(result.merged)
                    applied++
                }
                result.conflict?.let { c ->
                    conflictDao.insert(
                        com.example.core.database.SyncConflictEntity(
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
                }
            }
        }
        return applied
    }

    suspend fun applyRemoteCreditLedger(orgId: String, remoteEntries: List<CreditLedgerEntity>): Int {
        if (remoteEntries.isEmpty()) return 0
        var inserted = 0
        db.withTransaction {
            val dao = db.creditLedgerDao()
            for (entry in remoteEntries.sortedBy { it.createdAtMs }) {
                if (entry.orgId != orgId || !entry.isValidForSync()) continue
                if (dao.existsByIdOrKey(entry.id, entry.idempotencyKey)) continue
                if (dao.insertIgnore(entry) != -1L) {
                    inserted++
                }
            }
        }
        return inserted
    }

    suspend fun applyRemoteExpenses(orgId: String, remoteRecords: List<RemoteExpenseRecord>): Int {
        if (remoteRecords.isEmpty()) return 0
        var changed = 0
        db.withTransaction {
            val dao = db.expenseDao()
            for (rec in remoteRecords) {
                val exp = rec.expense
                if (exp.orgId != orgId) continue
                if (rec.deleted) {
                    if (dao.getById(exp.id) != null) {
                        dao.deleteById(exp.id)
                        changed++
                    }
                } else if (exp.isValidForSync()) {
                    if (dao.insertIgnore(exp) != -1L) {
                        changed++
                    }
                }
            }
        }
        return changed
    }
}
