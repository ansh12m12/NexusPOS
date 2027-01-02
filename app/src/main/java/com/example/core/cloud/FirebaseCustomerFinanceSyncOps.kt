package com.example.core.cloud

import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.ExpenseEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

/**
 * Modular Firestore implementation of multi-device sync for customers,
 * append-only khata (credit_ledger) entries, and expenses with owner-only soft delete.
 */
internal class FirebaseCustomerFinanceSyncOps(
    private val db: FirebaseFirestore,
    private val requireUid: () -> String
) {
    private fun safeFinite(v: Double): Double = if (v.isFinite()) v else 0.0

    private fun buildCustomerPayload(customer: CustomerEntity, uid: String): Map<String, Any?> {
        val segment = customer.segment.takeIf { it in setOf("REGULAR", "VIP", "WHOLESALE", "NEW") } ?: "REGULAR"
        val status = if (customer.status == "ARCHIVED") "ARCHIVED" else "ACTIVE"
        return mapOf(
            "orgId" to customer.orgId,
            "customerCode" to customer.customerCode.trim().take(40).ifBlank { customer.id.take(16) },
            "name" to customer.name.trim().take(120).ifBlank { "Customer" },
            "companyName" to customer.companyName.trim().take(120),
            "identityTitle" to customer.identityTitle.trim().take(80),
            "phone" to customer.phone.take(32),
            "email" to customer.email.take(120),
            "address" to customer.address.take(300),
            "gstin" to customer.gstin.take(32),
            "dobText" to customer.dobText.take(32),
            "segment" to segment,
            "creditLimit" to safeFinite(customer.creditLimit).coerceAtLeast(0.0),
            "defaultDiscountPercent" to safeFinite(customer.defaultDiscountPercent).coerceIn(0.0, 100.0),
            "defaultDueDays" to customer.defaultDueDays.coerceIn(0, 365),
            "reminderConsent" to customer.reminderConsent,
            "overdueChargeEnabled" to customer.overdueChargeEnabled,
            "autoCreditSmsEnabled" to customer.autoCreditSmsEnabled,
            "creditSmsPresetId" to customer.creditSmsPresetId.take(64),
            "notes" to customer.notes.take(500),
            "status" to status,
            "createdAtMs" to customer.createdAtMs.coerceAtLeast(0L),
            "updatedAtMs" to customer.updatedAtMs.coerceAtLeast(0L),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun pushCustomer(customer: CustomerEntity): Result<Unit> {
        val path = "orgs/${customer.orgId}/customers/${customer.id}"
        return try {
            val uid = requireUid()
            db.collection("orgs").document(customer.orgId)
                .collection("customers").document(customer.id)
                .set(buildCustomerPayload(customer, uid), SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushCustomersBatch(customers: List<CustomerEntity>): Set<String> {
        val uid = try {
            requireUid()
        } catch (_: Exception) {
            return customers.mapTo(mutableSetOf()) { it.id }
        }
        return commitUpsertsInBatches(
            db = db,
            items = customers,
            idOf = { it.id },
            refOf = { db.collection("orgs").document(it.orgId).collection("customers").document(it.id) },
            payloadOf = { buildCustomerPayload(it, uid) },
            fallbackSingle = ::pushCustomer
        )
    }

    suspend fun pushCreditLedgerEntry(entry: CreditLedgerEntity): Result<Unit> {
        val path = "orgs/${entry.orgId}/credit_ledger/${entry.id}"
        if (!entry.isValidForSync()) {
            return Result.failure(IllegalArgumentException("Invalid khata ledger entry for sync."))
        }
        return try {
            val uid = requireUid()
            val allowedTypes = setOf(
                "OPENING", "SALE_CREDIT", "PAYMENT", "ADVANCE",
                "REFUND", "ADJUSTMENT", "REVERSAL", "OVERDUE_CHARGE"
            )
            val entryType = entry.entryType.takeIf { it in allowedTypes } ?: "ADJUSTMENT"
            val payload = mapOf(
                "orgId" to entry.orgId,
                "idempotencyKey" to entry.idempotencyKey.take(160),
                "branchId" to entry.branchId,
                "customerId" to entry.customerId,
                "customerName" to entry.customerName.trim().take(120).ifBlank { "Customer" },
                "entryType" to entryType,
                "refId" to entry.refId.take(128),
                "debit" to safeFinite(entry.debit).coerceAtLeast(0.0),
                "credit" to safeFinite(entry.credit).coerceAtLeast(0.0),
                "paymentMode" to entry.paymentMode.take(32),
                "dueDateMs" to entry.dueDateMs.coerceAtLeast(0L),
                "note" to entry.note.take(500),
                "billSaleId" to entry.billSaleId.take(128),
                "billInvoiceNo" to entry.billInvoiceNo.take(64),
                "employeeId" to entry.employeeId,
                "employeeName" to entry.employeeName.trim().take(100).ifBlank { "Staff" },
                "referenceNo" to entry.referenceNo.take(80),
                "createdAtMs" to entry.createdAtMs.coerceAtLeast(0L),
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            val ref = db.collection("orgs").document(entry.orgId)
                .collection("credit_ledger").document(entry.id)
            // Strict append-only idempotency check (cache first to cut redundant server reads).
            if (!existsInCacheOrServer(ref)) {
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushExpense(expense: ExpenseEntity): Result<Unit> {
        val path = "orgs/${expense.orgId}/expenses/${expense.id}"
        if (!expense.isValidForSync()) {
            return Result.failure(IllegalArgumentException("Invalid expense for sync."))
        }
        return try {
            val uid = requireUid()
            val mode = expense.paymentMode.uppercase().takeIf { it in setOf("CASH", "UPI", "CARD", "BANK") } ?: "CASH"
            val payload = mapOf(
                "orgId" to expense.orgId,
                "branchId" to expense.branchId,
                "category" to expense.category.trim().take(40).ifBlank { "OTHER" },
                "title" to expense.title.trim().take(160).ifBlank { "Expense" },
                "amount" to safeFinite(expense.amount).coerceAtLeast(0.0),
                "paymentMode" to mode,
                "vendorName" to expense.vendorName.take(120),
                "referenceNo" to expense.referenceNo.take(80),
                "note" to expense.note.take(500),
                "employeeId" to expense.employeeId,
                "employeeName" to expense.employeeName.trim().take(100).ifBlank { "Staff" },
                "incurredAtMs" to expense.incurredAtMs.coerceAtLeast(0L),
                "createdAtMs" to expense.createdAtMs.coerceAtLeast(0L),
                "deleted" to false,
                "createdByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ref = db.collection("orgs").document(expense.orgId)
                .collection("expenses").document(expense.id)
            // Rules restrict updates to owner soft-delete fields only; check cache before server read so
            // delta/full re-pushes never trigger PERMISSION_DENIED or revert a deleted tombstone.
            if (!existsInCacheOrServer(ref)) {
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun softDeleteExpense(orgId: String, expenseId: String): Result<Unit> {
        val path = "orgs/$orgId/expenses/$expenseId"
        return try {
            requireUid()
            val ref = db.collection("orgs").document(orgId)
                .collection("expenses").document(expenseId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "deleted" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCustomers(orgId: String, sinceMs: Long = 0L): Result<List<CustomerEntity>> = try {
        requireUid()
        val col = db.collection("orgs").document(orgId).collection("customers")
        val baseQuery = if (sinceMs > 0L) col.whereGreaterThan("updatedAt", Timestamp(Date(sinceMs))) else col
        val docs = fetchPaginatedDocuments(baseQuery, "updatedAt")
        Result.success(docs.mapNotNull { decodeCustomer(it, orgId) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "orgs/$orgId/customers")
        Result.failure(e)
    }

    suspend fun fetchCreditLedger(orgId: String, sinceMs: Long = 0L): Result<List<CreditLedgerEntity>> = try {
        requireUid()
        val col = db.collection("orgs").document(orgId).collection("credit_ledger")
        val baseQuery = if (sinceMs > 0L) col.whereGreaterThan("createdAt", Timestamp(Date(sinceMs))) else col
        val docs = fetchPaginatedDocuments(baseQuery, "createdAt")
        Result.success(docs.mapNotNull { decodeCreditLedger(it, orgId) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "orgs/$orgId/credit_ledger")
        Result.failure(e)
    }

    suspend fun fetchExpenses(orgId: String, sinceMs: Long = 0L): Result<List<RemoteExpenseRecord>> = try {
        requireUid()
        val col = db.collection("orgs").document(orgId).collection("expenses")
        val baseQuery = if (sinceMs > 0L) col.whereGreaterThan("updatedAt", Timestamp(Date(sinceMs))) else col
        val docs = fetchPaginatedDocuments(baseQuery, "updatedAt")
        Result.success(docs.mapNotNull { decodeExpense(it, orgId) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "orgs/$orgId/expenses")
        Result.failure(e)
    }

    fun observeRemoteCustomers(orgId: String): Flow<List<CustomerEntity>> = callbackFlow {
        val reg = db.collection("orgs").document(orgId).collection("customers")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(FirestoreQueryLimits.REALTIME_CATALOG_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "orgs/$orgId/customers")
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val delta = snapshot.documentChanges
                        .filter { it.type != DocumentChange.Type.REMOVED }
                        .mapNotNull { decodeCustomer(it.document, orgId) }
                    if (delta.isNotEmpty()) trySend(delta)
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteCreditLedger(orgId: String): Flow<List<CreditLedgerEntity>> = callbackFlow {
        val reg = db.collection("orgs").document(orgId).collection("credit_ledger")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(FirestoreQueryLimits.REALTIME_LEDGER_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "orgs/$orgId/credit_ledger")
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val delta = snapshot.documentChanges
                        .filter { it.type != DocumentChange.Type.REMOVED }
                        .mapNotNull { decodeCreditLedger(it.document, orgId) }
                    if (delta.isNotEmpty()) trySend(delta)
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteExpenses(orgId: String): Flow<List<RemoteExpenseRecord>> = callbackFlow {
        val reg = db.collection("orgs").document(orgId).collection("expenses")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(FirestoreQueryLimits.REALTIME_SALES_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "orgs/$orgId/expenses")
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val delta = snapshot.documentChanges
                        .filter { it.type != DocumentChange.Type.REMOVED }
                        .mapNotNull { decodeExpense(it.document, orgId) }
                    if (delta.isNotEmpty()) trySend(delta)
                }
            }
        awaitClose { reg.remove() }
    }

    private fun serverTimestampMs(doc: DocumentSnapshot, field: String): Long? =
        doc.getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?.takeIf { it > 0L }

    private fun decodeCustomer(doc: DocumentSnapshot, orgId: String): CustomerEntity? {
        val data = doc.data ?: return null
        val id = doc.id
        val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val code = (data["customerCode"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val now = System.currentTimeMillis()
        val clientUpdated = (data["updatedAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L)
        val authoritativeUpdated = serverTimestampMs(doc, "updatedAt") ?: clientUpdated ?: now
        return CustomerEntity(
            id = id,
            orgId = (data["orgId"] as? String) ?: orgId,
            customerCode = code,
            name = name,
            companyName = (data["companyName"] as? String).orEmpty(),
            identityTitle = (data["identityTitle"] as? String).orEmpty(),
            phone = (data["phone"] as? String).orEmpty(),
            email = (data["email"] as? String).orEmpty(),
            address = (data["address"] as? String).orEmpty(),
            gstin = (data["gstin"] as? String).orEmpty(),
            dobText = (data["dobText"] as? String).orEmpty(),
            segment = (data["segment"] as? String).orEmpty().ifBlank { "REGULAR" },
            creditLimit = safeFinite((data["creditLimit"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0),
            defaultDiscountPercent = safeFinite((data["defaultDiscountPercent"] as? Number)?.toDouble() ?: 0.0).coerceIn(0.0, 100.0),
            defaultDueDays = (data["defaultDueDays"] as? Number)?.toInt()?.coerceIn(0, 365) ?: 15,
            reminderConsent = (data["reminderConsent"] as? Boolean) ?: true,
            overdueChargeEnabled = (data["overdueChargeEnabled"] as? Boolean) ?: true,
            autoCreditSmsEnabled = (data["autoCreditSmsEnabled"] as? Boolean) ?: true,
            creditSmsPresetId = (data["creditSmsPresetId"] as? String).orEmpty(),
            notes = (data["notes"] as? String).orEmpty(),
            status = if ((data["status"] as? String) == "ARCHIVED") "ARCHIVED" else "ACTIVE",
            createdAtMs = (data["createdAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: now,
            updatedAtMs = authoritativeUpdated
        )
    }

    private fun decodeCreditLedger(doc: DocumentSnapshot, orgId: String): CreditLedgerEntity? {
        val data = doc.data ?: return null
        val id = doc.id
        val key = (data["idempotencyKey"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val customerId = (data["customerId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val branchId = (data["branchId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val now = System.currentTimeMillis()
        val clientCreated = (data["createdAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L)
        return CreditLedgerEntity(
            id = id,
            idempotencyKey = key,
            orgId = (data["orgId"] as? String) ?: orgId,
            branchId = branchId,
            customerId = customerId,
            customerName = (data["customerName"] as? String).orEmpty().ifBlank { "Customer" },
            entryType = (data["entryType"] as? String).orEmpty().ifBlank { "ADJUSTMENT" },
            refId = (data["refId"] as? String).orEmpty(),
            debit = safeFinite((data["debit"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0),
            credit = safeFinite((data["credit"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0),
            paymentMode = (data["paymentMode"] as? String).orEmpty(),
            referenceNo = (data["referenceNo"] as? String).orEmpty(),
            dueDateMs = (data["dueDateMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
            note = (data["note"] as? String).orEmpty(),
            billSaleId = (data["billSaleId"] as? String).orEmpty(),
            billInvoiceNo = (data["billInvoiceNo"] as? String).orEmpty(),
            employeeId = (data["employeeId"] as? String).orEmpty().ifBlank { "sync" },
            employeeName = (data["employeeName"] as? String).orEmpty().ifBlank { "Staff" },
            createdAtMs = serverTimestampMs(doc, "createdAt") ?: clientCreated ?: now
        )
    }

    private fun decodeExpense(doc: DocumentSnapshot, orgId: String): RemoteExpenseRecord? {
        val data = doc.data ?: return null
        val id = doc.id
        val title = (data["title"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val branchId = (data["branchId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val now = System.currentTimeMillis()
        val clientCreated = (data["createdAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L)
        val expense = ExpenseEntity(
            id = id,
            orgId = (data["orgId"] as? String) ?: orgId,
            branchId = branchId,
            category = (data["category"] as? String).orEmpty().ifBlank { "OTHER" },
            title = title,
            amount = safeFinite((data["amount"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0),
            paymentMode = (data["paymentMode"] as? String).orEmpty().ifBlank { "CASH" },
            vendorName = (data["vendorName"] as? String).orEmpty(),
            referenceNo = (data["referenceNo"] as? String).orEmpty(),
            note = (data["note"] as? String).orEmpty(),
            employeeId = (data["employeeId"] as? String).orEmpty().ifBlank { "sync" },
            employeeName = (data["employeeName"] as? String).orEmpty().ifBlank { "Staff" },
            incurredAtMs = (data["incurredAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: now,
            createdAtMs = serverTimestampMs(doc, "updatedAt") ?: clientCreated ?: now
        )
        return RemoteExpenseRecord(expense = expense, deleted = (data["deleted"] as? Boolean) ?: false)
    }
}
