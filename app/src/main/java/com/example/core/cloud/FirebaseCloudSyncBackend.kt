package com.example.core.cloud

import android.annotation.SuppressLint
import android.content.Context
import com.example.core.auth.safeFirebaseAuthOrNull
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.OrganisationEntity
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Firebase Firestore implementation of [CloudSyncBackend].
 * Connects to the provisioned named database ID from `firestore_database_id` when
 * `firebase_applet_config.xml` is present, falling back to the default database otherwise
 * so CI builds without the optional XML config still compile cleanly.
 */
class FirebaseCloudSyncBackend(private val db: FirebaseFirestore) : CloudSyncBackend {
    constructor(context: Context) : this(resolveFirestore(context))

    private val multiDeviceOps = FirebaseMultiDeviceSyncOps(db, ::requireUid)
    private val customerFinanceOps = FirebaseCustomerFinanceSyncOps(db, ::requireUid)

    companion object {
        private const val PLACEHOLDER_DB_ID = "YOUR_FIRESTORE_DATABASE_ID"

        @SuppressLint("DiscouragedApi")
        private fun resolveFirestore(context: Context): FirebaseFirestore {
            val appCtx = context.applicationContext
            val resId = appCtx.resources.getIdentifier(
                "firestore_database_id",
                "string",
                appCtx.packageName
            )
            val dbId = if (resId != 0) appCtx.getString(resId).trim() else ""
            return if (dbId.isNotEmpty() && dbId != PLACEHOLDER_DB_ID) {
                FirebaseFirestore.getInstance(dbId)
            } else {
                FirebaseFirestore.getInstance()
            }
        }
    }

    override val providerName: String = "Firebase Firestore (Spark)"

    private fun requireUid(): String =
        safeFirebaseAuthOrNull()?.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required before cloud sync.")

    override suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit> {
        val path = "orgs/${org.id}"
        return try {
            val uid = requireUid()
            check(uid == ownerUid) { "Owner UID mismatch" }
            val payload = mutableMapOf<String, Any?>(
                "ownerUid" to ownerUid,
                "memberUids" to listOf(ownerUid),
                "businessName" to org.businessName.take(120),
                "businessType" to org.businessType,
                "currencyCode" to org.currencyCode.take(6),
                "taxScheme" to org.taxScheme,
                "gstin" to org.gstin.takeIf { it.isNotBlank() }?.take(32),
                "phone" to org.phone.takeIf { it.isNotBlank() }?.take(32),
                "address" to org.address.takeIf { it.isNotBlank() }?.take(300),
                "defaultLanguage" to org.defaultLanguage,
                "syncVersion" to org.syncVersion,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("orgs").document(org.id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit> {
        val path = "orgs/${org.id}"
        return try {
            val uid = requireUid()
            check(uid == ownerUid) { "Owner UID mismatch" }
            val payload = mutableMapOf<String, Any?>(
                "businessName" to org.businessName.take(120),
                "businessType" to org.businessType,
                "currencyCode" to org.currencyCode.take(6),
                "taxScheme" to org.taxScheme,
                "gstin" to org.gstin.takeIf { it.isNotBlank() }?.take(32),
                "phone" to org.phone.takeIf { it.isNotBlank() }?.take(32),
                "address" to org.address.takeIf { it.isNotBlank() }?.take(300),
                "defaultLanguage" to org.defaultLanguage,
                "syncVersion" to org.syncVersion,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("orgs").document(org.id).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUid()
            check(uid == userId) { "User UID mismatch" }
            val payload = mapOf(
                "userId" to userId,
                "orgId" to orgId,
                "role" to role,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(userId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun upsertBranch(branch: BranchEntity, ownerUid: String): Result<Unit> {
        val path = "orgs/${branch.orgId}/branches/${branch.id}"
        return try {
            val uid = requireUid()
            check(uid == ownerUid) { "Owner UID mismatch" }
            val payload = mutableMapOf<String, Any?>(
                "orgId" to branch.orgId,
                "ownerUid" to ownerUid,
                "memberUids" to listOf(ownerUid),
                "branchCode" to branch.branchCode.take(16),
                "name" to branch.name.take(120),
                "address" to branch.address.takeIf { it.isNotBlank() }?.take(300),
                "phone" to branch.phone.takeIf { it.isNotBlank() }?.take(32),
                "active" to branch.active,
                "syncVersion" to branch.syncVersion,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("orgs").document(branch.orgId)
                .collection("branches").document(branch.id)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String): Result<Unit> {
        val path = "orgs/${entry.orgId}/audit_logs/${entry.id}"
        return try {
            val uid = requireUid()
            check(uid == ownerUid) { "Owner UID mismatch" }
            val payload = mutableMapOf<String, Any?>(
                "orgId" to entry.orgId,
                "ownerUid" to ownerUid,
                "memberUids" to listOf(ownerUid),
                "branchId" to entry.branchId,
                "employeeId" to entry.employeeId,
                "employeeName" to entry.employeeName.take(100),
                "action" to entry.action.take(64),
                "entityType" to entry.entityType.take(64),
                "entityId" to entry.entityId.takeIf { it.isNotBlank() }?.take(128),
                "details" to entry.details.take(1000),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("orgs").document(entry.orgId)
                .collection("audit_logs").document(entry.id)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteOrganisation(orgId: String, ownerUid: String): Result<Unit> {
        val path = "orgs/$orgId"
        return try {
            val uid = requireUid()
            check(uid == ownerUid) { "Only the business owner can delete this business." }
            val orgRef = db.collection("orgs").document(orgId)
            val scopedCols = listOf("branches", "audit_logs")
            for (colName in scopedCols) {
                deleteQueryInChunks(orgRef.collection(colName).whereArrayContains("memberUids", uid))
            }
            val dataCols = listOf(
                "products", "stock_movements", "sales",
                "customers", "credit_ledger", "expenses", "held_bills"
            )
            for (colName in dataCols) {
                deleteQueryInChunks(orgRef.collection(colName))
            }
            orgRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteQueryInChunks(query: com.google.firebase.firestore.Query) {
        while (true) {
            val snap = query.limit(FirestoreQueryLimits.MAX_BATCH_OPS.toLong()).get().await()
            if (snap.isEmpty) break
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            if (snap.documents.size < FirestoreQueryLimits.MAX_BATCH_OPS) break
        }
    }

    override suspend fun fetchUserOrgId(userId: String): Result<String?> {
        val path = "users/$userId"
        return try {
            requireUid()
            val snapshot = db.collection("users").document(userId).get().await()
            Result.success(snapshot.getString("orgId"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun fetchUserOrganisations(ownerUid: String): Result<List<OrganisationEntity>> {
        val path = "orgs"
        return try {
            val uid = requireUid()
            if (uid != ownerUid) return Result.success(emptyList())
            val snap = db.collection("orgs")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val now = System.currentTimeMillis()
            val list = snap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                val name = (data["businessName"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val created = (data["createdAt"] as? com.google.firebase.Timestamp)?.toDate()?.time ?: now
                val updated = (data["updatedAt"] as? com.google.firebase.Timestamp)?.toDate()?.time ?: created
                OrganisationEntity(
                    id = doc.id,
                    ownerUid = (data["ownerUid"] as? String) ?: uid,
                    businessName = name,
                    businessType = (data["businessType"] as? String) ?: "GENERAL",
                    currencyCode = (data["currencyCode"] as? String) ?: "INR",
                    taxScheme = (data["taxScheme"] as? String) ?: "GST",
                    gstin = (data["gstin"] as? String).orEmpty(),
                    phone = (data["phone"] as? String).orEmpty(),
                    address = (data["address"] as? String).orEmpty(),
                    defaultLanguage = (data["defaultLanguage"] as? String) ?: "en",
                    syncVersion = (data["syncVersion"] as? Number)?.toLong() ?: 1L,
                    syncState = "SYNCED",
                    createdAtMs = created,
                    updatedAtMs = updated
                )
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override suspend fun createShopCode(
        code: String,
        orgId: String,
        ownerUid: String,
        orgName: String,
        defaultRole: String,
        expiresAtMs: Long
    ) = multiDeviceOps.createShopCode(code, orgId, ownerUid, orgName, defaultRole, expiresAtMs)

    override suspend fun revokeShopCode(code: String, ownerUid: String) =
        multiDeviceOps.revokeShopCode(code, ownerUid)

    override suspend fun fetchShopCode(code: String) = multiDeviceOps.fetchShopCode(code)

    override suspend fun joinOrganisationWithShopCode(code: String, userUid: String) =
        multiDeviceOps.joinOrganisationWithShopCode(code, userUid)

    override suspend fun pushProduct(product: com.example.core.database.ProductEntity) =
        multiDeviceOps.pushProduct(product)

    override suspend fun pushStockMovement(movement: com.example.core.database.StockMovementEntity) =
        multiDeviceOps.pushStockMovement(movement)

    override suspend fun pushSale(bundle: CloudSaleBundle) = multiDeviceOps.pushSale(bundle)

    override suspend fun fetchProducts(orgId: String) = multiDeviceOps.fetchProducts(orgId, 0L)

    override suspend fun fetchProductsSince(orgId: String, sinceMs: Long) = multiDeviceOps.fetchProducts(orgId, sinceMs)

    override suspend fun fetchStockMovements(orgId: String) = multiDeviceOps.fetchStockMovements(orgId, 0L)

    override suspend fun fetchStockMovementsSince(orgId: String, sinceMs: Long) = multiDeviceOps.fetchStockMovements(orgId, sinceMs)

    override suspend fun fetchSales(orgId: String) = multiDeviceOps.fetchSales(orgId, 0L)

    override suspend fun fetchSalesSince(orgId: String, sinceMs: Long) = multiDeviceOps.fetchSales(orgId, sinceMs)

    override fun observeRemoteProducts(orgId: String) = multiDeviceOps.observeRemoteProducts(orgId)

    override fun observeRemoteStockMovements(orgId: String) = multiDeviceOps.observeRemoteStockMovements(orgId)

    override fun observeRemoteSales(orgId: String) = multiDeviceOps.observeRemoteSales(orgId)

    override suspend fun pushCustomer(customer: com.example.core.database.CustomerEntity) =
        customerFinanceOps.pushCustomer(customer)

    override suspend fun pushCreditLedgerEntry(entry: com.example.core.database.CreditLedgerEntity) =
        customerFinanceOps.pushCreditLedgerEntry(entry)

    override suspend fun pushExpense(expense: com.example.core.database.ExpenseEntity) =
        customerFinanceOps.pushExpense(expense)

    override suspend fun softDeleteExpense(orgId: String, expenseId: String) =
        customerFinanceOps.softDeleteExpense(orgId, expenseId)

    override suspend fun fetchCustomers(orgId: String) = customerFinanceOps.fetchCustomers(orgId, 0L)

    override suspend fun fetchCustomersSince(orgId: String, sinceMs: Long) = customerFinanceOps.fetchCustomers(orgId, sinceMs)

    override suspend fun fetchCreditLedger(orgId: String) = customerFinanceOps.fetchCreditLedger(orgId, 0L)

    override suspend fun fetchCreditLedgerSince(orgId: String, sinceMs: Long) = customerFinanceOps.fetchCreditLedger(orgId, sinceMs)

    override suspend fun fetchExpenses(orgId: String) = customerFinanceOps.fetchExpenses(orgId, 0L)

    override suspend fun fetchExpensesSince(orgId: String, sinceMs: Long) = customerFinanceOps.fetchExpenses(orgId, sinceMs)

    override fun observeRemoteCustomers(orgId: String) = customerFinanceOps.observeRemoteCustomers(orgId)

    override fun observeRemoteCreditLedger(orgId: String) = customerFinanceOps.observeRemoteCreditLedger(orgId)

    override fun observeRemoteExpenses(orgId: String) = customerFinanceOps.observeRemoteExpenses(orgId)

    override suspend fun pushHeldBill(record: RemoteHeldBillRecord) = multiDeviceOps.pushHeldBill(record)

    override suspend fun fetchHeldBillsSince(orgId: String, sinceMs: Long) = multiDeviceOps.fetchHeldBills(orgId, sinceMs)

    override fun observeRemoteHeldBills(orgId: String) = multiDeviceOps.observeRemoteHeldBills(orgId)

    override suspend fun pushProductsBatch(products: List<com.example.core.database.ProductEntity>) =
        multiDeviceOps.pushProductsBatch(products)

    override suspend fun pushSalesBatch(bundles: List<CloudSaleBundle>) =
        multiDeviceOps.pushSalesBatch(bundles)

    override suspend fun pushCustomersBatch(customers: List<com.example.core.database.CustomerEntity>) =
        customerFinanceOps.pushCustomersBatch(customers)

    override suspend fun pushHeldBillsBatch(records: List<RemoteHeldBillRecord>) =
        multiDeviceOps.pushHeldBillsBatch(records)
}
