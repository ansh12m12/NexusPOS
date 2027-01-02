package com.example.core.cloud

import com.example.core.database.HeldBillEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.SaleEntity
import com.example.core.database.StockMovementEntity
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
 * Modular Firestore implementation of shop-code invites and multi-device sync
 * for products, append-only stock_movements, and atomic sales bundles.
 */
internal class FirebaseMultiDeviceSyncOps(
    private val db: FirebaseFirestore,
    private val requireUid: () -> String
) {
    private fun safeFinite(v: Double): Double = if (v.isFinite()) v else 0.0

    suspend fun createShopCode(
        code: String,
        orgId: String,
        ownerUid: String,
        orgName: String,
        defaultRole: String,
        expiresAtMs: Long
    ): Result<ShopCodeInfo> {
        val cleanCode = ShopCodeGenerator.normalize(code)
        val path = "shop_codes/$cleanCode"
        return try {
            val uid = requireUid()
            check(uid == ownerUid) { "Only the business owner can issue a shop code." }
            require(ShopCodeGenerator.isValid(cleanCode)) { "Shop code must be 6-10 alphanumeric characters." }
            val safeRole = if (defaultRole in setOf("MANAGER", "CASHIER", "INVENTORY")) defaultRole else "CASHIER"
            val safeExpires = expiresAtMs.coerceAtLeast(0L)
            val payload = mapOf(
                "code" to cleanCode,
                "orgId" to orgId,
                "ownerUid" to ownerUid,
                "orgName" to orgName.trim().take(120).ifBlank { "NexusPOS Store" },
                "defaultRole" to safeRole,
                "active" to true,
                "expiresAtMs" to safeExpires,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("shop_codes").document(cleanCode).set(payload).await()
            Result.success(
                ShopCodeInfo(
                    code = cleanCode,
                    orgId = orgId,
                    ownerUid = ownerUid,
                    orgName = orgName.trim().take(120).ifBlank { "NexusPOS Store" },
                    defaultRole = safeRole,
                    active = true,
                    expiresAtMs = safeExpires
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeShopCode(code: String, ownerUid: String): Result<Unit> {
        val cleanCode = ShopCodeGenerator.normalize(code)
        if (!ShopCodeGenerator.isValid(cleanCode)) return Result.success(Unit)
        val path = "shop_codes/$cleanCode"
        return try {
            val uid = requireUid()
            check(uid == ownerUid) { "Only the business owner can revoke a shop code." }
            db.collection("shop_codes").document(cleanCode).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchShopCode(code: String): Result<ShopCodeInfo?> {
        val cleanCode = ShopCodeGenerator.normalize(code)
        if (!ShopCodeGenerator.isValid(cleanCode)) return Result.success(null)
        val path = "shop_codes/$cleanCode"
        return try {
            requireUid()
            val snap = db.collection("shop_codes").document(cleanCode).get().await()
            if (!snap.exists()) return Result.success(null)
            val data = snap.data ?: return Result.success(null)
            val orgId = (data["orgId"] as? String)?.takeIf { it.isNotBlank() } ?: return Result.success(null)
            val ownerUid = (data["ownerUid"] as? String)?.takeIf { it.isNotBlank() } ?: return Result.success(null)
            Result.success(
                ShopCodeInfo(
                    code = cleanCode,
                    orgId = orgId,
                    ownerUid = ownerUid,
                    orgName = (data["orgName"] as? String).orEmpty().ifBlank { "NexusPOS Store" },
                    defaultRole = (data["defaultRole"] as? String) ?: "CASHIER",
                    active = (data["active"] as? Boolean) ?: false,
                    expiresAtMs = (data["expiresAtMs"] as? Number)?.toLong() ?: 0L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinOrganisationWithShopCode(code: String, userUid: String): Result<OrganisationEntity> {
        val cleanCode = ShopCodeGenerator.normalize(code)
        if (!ShopCodeGenerator.isValid(cleanCode)) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-10 character shop code."))
        }
        return try {
            val uid = requireUid()
            check(uid == userUid) { "User UID mismatch." }
            val info = fetchShopCode(cleanCode).getOrThrow()
                ?: return Result.failure(IllegalArgumentException("Shop code not found."))
            if (!info.active) {
                return Result.failure(IllegalStateException("This shop code has been revoked."))
            }
            if (info.expiresAtMs > 0L && System.currentTimeMillis() > info.expiresAtMs) {
                return Result.failure(IllegalStateException("This shop code has expired. Ask the owner for a new code."))
            }
            val orgRef = db.collection("orgs").document(info.orgId)
            val userLinkRef = db.collection("users").document(uid)
            val linkPayload = mapOf(
                "userId" to uid,
                "orgId" to info.orgId,
                "role" to info.defaultRole.takeIf { it in setOf("MANAGER", "CASHIER", "INVENTORY") }.orEmpty().ifBlank { "CASHIER" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Rule allows adding only request.auth.uid alongside an active, non-expired joinCode.
            // Commit membership and user-to-org link atomically in one WriteBatch.
            val batch = db.batch()
            batch.update(
                orgRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "joinCode" to cleanCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(userLinkRef, linkPayload)
            batch.commit().await()

            val snap = orgRef.get().await()
            val data = snap.data ?: return Result.failure(IllegalStateException("Unable to load joined shop details."))
            val now = System.currentTimeMillis()
            val org = OrganisationEntity(
                id = snap.id,
                ownerUid = (data["ownerUid"] as? String) ?: info.ownerUid,
                businessName = (data["businessName"] as? String) ?: info.orgName,
                businessType = (data["businessType"] as? String) ?: "GENERAL",
                currencyCode = (data["currencyCode"] as? String) ?: "INR",
                taxScheme = (data["taxScheme"] as? String) ?: "GST",
                gstin = (data["gstin"] as? String).orEmpty(),
                phone = (data["phone"] as? String).orEmpty(),
                address = (data["address"] as? String).orEmpty(),
                defaultLanguage = (data["defaultLanguage"] as? String) ?: "en",
                syncVersion = (data["syncVersion"] as? Number)?.toLong() ?: 1L,
                syncState = "SYNCED",
                createdAtMs = (data["createdAt"] as? Timestamp)?.toDate()?.time ?: now,
                updatedAtMs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: now
            )
            Result.success(org)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "orgs/join/$cleanCode")
            Result.failure(e)
        }
    }

    private fun buildProductPayload(product: ProductEntity, uid: String): Map<String, Any?> {
        val status = if (product.status == "ARCHIVED") "ARCHIVED" else "ACTIVE"
        return mapOf(
            "orgId" to product.orgId,
            "name" to product.name.trim().take(160).ifBlank { "Unnamed Item" },
            "sku" to product.sku.trim().take(64).ifBlank { product.id.take(16) },
            "barcode" to product.barcode.take(64),
            "categoryName" to product.categoryName.take(80),
            "brandName" to product.brandName.take(80),
            "description" to product.description.take(500),
            "purchasePrice" to safeFinite(product.purchasePrice).coerceAtLeast(0.0),
            "sellingPrice" to safeFinite(product.sellingPrice).coerceAtLeast(0.0),
            "wholesalePrice" to safeFinite(product.wholesalePrice).coerceAtLeast(0.0),
            "mrp" to safeFinite(product.mrp).coerceAtLeast(0.0),
            "taxRatePercent" to safeFinite(product.taxRatePercent).coerceIn(0.0, 100.0),
            "hsnCode" to product.hsnCode.take(32),
            "unit" to product.unit.take(24).ifBlank { "PCS" },
            "minStock" to safeFinite(product.minStock).coerceAtLeast(0.0),
            "maxStock" to safeFinite(product.maxStock).coerceAtLeast(0.0),
            "stockQty" to safeFinite(product.stockQty),
            "sellByWeight" to product.sellByWeight,
            "hasVariants" to product.hasVariants,
            "variantSummary" to product.variantSummary.take(300),
            "tags" to product.tags.take(500),
            "status" to status,
            "createdAtMs" to product.createdAtMs.coerceAtLeast(0L),
            "updatedAtMs" to product.updatedAtMs.coerceAtLeast(0L),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun pushProduct(product: ProductEntity): Result<Unit> {
        val path = "orgs/${product.orgId}/products/${product.id}"
        return try {
            val uid = requireUid()
            db.collection("orgs").document(product.orgId)
                .collection("products").document(product.id)
                .set(buildProductPayload(product, uid), SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushProductsBatch(products: List<ProductEntity>): Set<String> {
        val uid = try {
            requireUid()
        } catch (_: Exception) {
            return products.mapTo(mutableSetOf()) { it.id }
        }
        return commitUpsertsInBatches(
            db = db,
            items = products,
            idOf = { it.id },
            refOf = { db.collection("orgs").document(it.orgId).collection("products").document(it.id) },
            payloadOf = { buildProductPayload(it, uid) },
            fallbackSingle = ::pushProduct
        )
    }

    suspend fun pushStockMovement(movement: StockMovementEntity): Result<Unit> {
        val path = "orgs/${movement.orgId}/stock_movements/${movement.id}"
        if (!movement.isValidForSync()) {
            return Result.failure(IllegalArgumentException("Invalid stock movement for sync."))
        }
        return try {
            val uid = requireUid()
            val payload = mapOf(
                "orgId" to movement.orgId,
                "idempotencyKey" to movement.idempotencyKey.take(160),
                "branchId" to movement.branchId,
                "productId" to movement.productId,
                "productName" to movement.productName.trim().take(160).ifBlank { "Item" },
                "variantId" to movement.variantId.take(128),
                "variantName" to movement.variantName.take(120),
                "batchNumber" to movement.batchNumber.take(64),
                "refType" to movement.refType.trim().take(48).ifBlank { "ADJUST" },
                "refId" to movement.refId.take(128),
                "qtyDelta" to safeFinite(movement.qtyDelta),
                "balanceAfter" to safeFinite(movement.balanceAfter),
                "unitCost" to safeFinite(movement.unitCost),
                "note" to movement.note.take(400),
                "employeeId" to movement.employeeId,
                "employeeName" to movement.employeeName.trim().take(100).ifBlank { "Staff" },
                "createdAtMs" to movement.createdAtMs.coerceAtLeast(0L),
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            // Append-only: check local cache before server read so retries avoid redundant reads.
            val ref = db.collection("orgs").document(movement.orgId)
                .collection("stock_movements").document(movement.id)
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

    private fun buildSalePayload(bundle: CloudSaleBundle, uid: String): Map<String, Any?> {
        val sale = bundle.sale
        val itemsJson = SalePayloadCodec.encodeItems(bundle.items)
        val paymentsJson = SalePayloadCodec.encodePayments(bundle.payments)
        require(itemsJson.length <= 50_000) { "Sale items payload exceeds sync limit." }
        require(paymentsJson.length <= 16_000) { "Sale payments payload exceeds sync limit." }
        val docType = sale.docType.takeIf { it in setOf("INVOICE", "QUOTATION", "SALES_ORDER") } ?: "INVOICE"
        val discType = if (sale.invoiceDiscountType.equals("PERCENT", true)) "PERCENT" else "FIXED"
        return mapOf(
            "orgId" to sale.orgId,
            "branchId" to sale.branchId,
            "invoiceNo" to sale.invoiceNo.trim().take(64).ifBlank { sale.id.take(16) },
            "docType" to docType,
            "status" to sale.status.trim().take(32).ifBlank { "COMPLETED" },
            "customerId" to sale.customerId.take(128),
            "customerName" to sale.customerName.take(120),
            "cashierId" to sale.cashierId,
            "cashierName" to sale.cashierName.trim().take(100).ifBlank { "Cashier" },
            "taxInclusive" to sale.taxInclusive,
            "subtotal" to safeFinite(sale.subtotal),
            "discountTotal" to safeFinite(sale.discountTotal),
            "invoiceDiscountType" to discType,
            "invoiceDiscountValue" to safeFinite(sale.invoiceDiscountValue),
            "taxTotal" to safeFinite(sale.taxTotal),
            "grandTotal" to safeFinite(sale.grandTotal),
            "costTotal" to safeFinite(sale.costTotal),
            "paidTotal" to safeFinite(sale.paidTotal),
            "creditTotal" to safeFinite(sale.creditTotal),
            "paymentSummary" to sale.paymentSummary.take(240),
            "notes" to sale.notes.take(500),
            "refSaleId" to sale.refSaleId.take(128),
            "docstatus" to sale.docstatus.coerceIn(0, 2),
            "amendedFrom" to sale.amendedFrom.take(128),
            "amendmentSeq" to sale.amendmentSeq.coerceAtLeast(0),
            "appliedPricingRuleSummary" to sale.appliedPricingRuleSummary.take(500),
            "itemsJson" to itemsJson,
            "paymentsJson" to paymentsJson,
            "createdAtMs" to sale.createdAtMs.coerceAtLeast(0L),
            "updatedAtMs" to sale.updatedAtMs.coerceAtLeast(0L),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun pushSale(bundle: CloudSaleBundle): Result<Unit> {
        val sale = bundle.sale
        val path = "orgs/${sale.orgId}/sales/${sale.id}"
        return try {
            val uid = requireUid()
            val payload = buildSalePayload(bundle, uid)
            db.collection("orgs").document(sale.orgId)
                .collection("sales").document(sale.id)
                .set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushSalesBatch(bundles: List<CloudSaleBundle>): Set<String> {
        val uid = try {
            requireUid()
        } catch (_: Exception) {
            return bundles.mapTo(mutableSetOf()) { it.sale.id }
        }
        val valid = ArrayList<Pair<CloudSaleBundle, Map<String, Any?>>>(bundles.size)
        val invalidIds = LinkedHashSet<String>()
        for (bundle in bundles) {
            try {
                valid.add(bundle to buildSalePayload(bundle, uid))
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "orgs/${bundle.sale.orgId}/sales/${bundle.sale.id}")
                invalidIds.add(bundle.sale.id)
            }
        }
        val batchFailed = commitUpsertsInBatches(
            db = db,
            items = valid,
            idOf = { it.first.sale.id },
            refOf = { db.collection("orgs").document(it.first.sale.orgId).collection("sales").document(it.first.sale.id) },
            payloadOf = { it.second },
            fallbackSingle = { pushSale(it.first) }
        )
        return invalidIds + batchFailed
    }

    suspend fun fetchProducts(orgId: String, sinceMs: Long = 0L): Result<List<ProductEntity>> = try {
        requireUid()
        val col = db.collection("orgs").document(orgId).collection("products")
        val baseQuery = if (sinceMs > 0L) col.whereGreaterThan("updatedAt", Timestamp(Date(sinceMs))) else col
        val docs = fetchPaginatedDocuments(baseQuery, "updatedAt")
        Result.success(docs.mapNotNull { decodeProduct(it, orgId) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "orgs/$orgId/products")
        Result.failure(e)
    }

    suspend fun fetchStockMovements(orgId: String, sinceMs: Long = 0L): Result<List<StockMovementEntity>> = try {
        requireUid()
        val col = db.collection("orgs").document(orgId).collection("stock_movements")
        val baseQuery = if (sinceMs > 0L) col.whereGreaterThan("createdAt", Timestamp(Date(sinceMs))) else col
        val docs = fetchPaginatedDocuments(baseQuery, "createdAt")
        Result.success(docs.mapNotNull { decodeStockMovement(it, orgId) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "orgs/$orgId/stock_movements")
        Result.failure(e)
    }

    suspend fun fetchSales(orgId: String, sinceMs: Long = 0L): Result<List<CloudSaleBundle>> = try {
        requireUid()
        val col = db.collection("orgs").document(orgId).collection("sales")
        val baseQuery = if (sinceMs > 0L) col.whereGreaterThan("updatedAt", Timestamp(Date(sinceMs))) else col
        val docs = fetchPaginatedDocuments(baseQuery, "updatedAt")
        Result.success(docs.mapNotNull { decodeSale(it, orgId) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "orgs/$orgId/sales")
        Result.failure(e)
    }

    private fun buildHeldBillPayload(record: RemoteHeldBillRecord, uid: String): Map<String, Any?> {
        val bill = record.bill
        val discType = if (bill.discountType.equals("PERCENT", true)) "PERCENT" else "FIXED"
        val encodedCart = HeldBillSyncCodec.encodeCartJson(bill.cartJson)
        val safeStatus = RemoteHeldBillRecord.normalizeStatus(record.status)
        return mapOf(
            "orgId" to bill.orgId,
            "branchId" to bill.branchId.ifBlank { "default_branch" },
            "label" to bill.label.trim().take(120).ifBlank { "Held Bill" },
            "customerId" to bill.customerId.take(128),
            "customerName" to bill.customerName.trim().take(120).ifBlank { "Walk-in Customer" },
            "cartJson" to encodedCart,
            "discountType" to discType,
            "discountValue" to safeFinite(bill.discountValue).coerceAtLeast(0.0),
            "taxInclusive" to bill.taxInclusive,
            "notes" to bill.notes.take(500),
            "cashierName" to bill.cashierName.trim().take(100).ifBlank { "Cashier" },
            "status" to safeStatus,
            "createdAtMs" to bill.createdAtMs.coerceAtLeast(0L),
            "updatedAtMs" to record.updatedAtMs.coerceAtLeast(0L),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun pushHeldBill(record: RemoteHeldBillRecord): Result<Unit> {
        val bill = record.bill
        val path = "orgs/${bill.orgId}/held_bills/${bill.id}"
        return try {
            val uid = requireUid()
            db.collection("orgs").document(bill.orgId)
                .collection("held_bills").document(bill.id)
                .set(buildHeldBillPayload(record, uid), SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushHeldBillsBatch(records: List<RemoteHeldBillRecord>): Set<String> {
        val uid = try {
            requireUid()
        } catch (_: Exception) {
            return records.mapTo(mutableSetOf()) { it.bill.id }
        }
        return commitUpsertsInBatches(
            db = db,
            items = records,
            idOf = { it.bill.id },
            refOf = { db.collection("orgs").document(it.bill.orgId).collection("held_bills").document(it.bill.id) },
            payloadOf = { buildHeldBillPayload(it, uid) },
            fallbackSingle = ::pushHeldBill
        )
    }

    suspend fun fetchHeldBills(orgId: String, sinceMs: Long = 0L): Result<List<RemoteHeldBillRecord>> = try {
        requireUid()
        val col = db.collection("orgs").document(orgId).collection("held_bills")
        val baseQuery = if (sinceMs > 0L) col.whereGreaterThan("updatedAt", Timestamp(Date(sinceMs))) else col
        val docs = fetchPaginatedDocuments(baseQuery, "updatedAt")
        Result.success(docs.mapNotNull { decodeHeldBill(it, orgId) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "orgs/$orgId/held_bills")
        Result.failure(e)
    }

    fun observeRemoteProducts(orgId: String): Flow<List<ProductEntity>> = callbackFlow {
        val reg = db.collection("orgs").document(orgId).collection("products")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(FirestoreQueryLimits.REALTIME_CATALOG_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "orgs/$orgId/products")
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val delta = snapshot.documentChanges
                        .filter { it.type != DocumentChange.Type.REMOVED }
                        .mapNotNull { decodeProduct(it.document, orgId) }
                    if (delta.isNotEmpty()) trySend(delta)
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteStockMovements(orgId: String): Flow<List<StockMovementEntity>> = callbackFlow {
        val reg = db.collection("orgs").document(orgId).collection("stock_movements")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(FirestoreQueryLimits.REALTIME_LEDGER_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "orgs/$orgId/stock_movements")
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val delta = snapshot.documentChanges
                        .filter { it.type != DocumentChange.Type.REMOVED }
                        .mapNotNull { decodeStockMovement(it.document, orgId) }
                    if (delta.isNotEmpty()) trySend(delta)
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteSales(orgId: String): Flow<List<CloudSaleBundle>> = callbackFlow {
        val reg = db.collection("orgs").document(orgId).collection("sales")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(FirestoreQueryLimits.REALTIME_SALES_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "orgs/$orgId/sales")
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val delta = snapshot.documentChanges
                        .filter { it.type != DocumentChange.Type.REMOVED }
                        .mapNotNull { decodeSale(it.document, orgId) }
                    if (delta.isNotEmpty()) trySend(delta)
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteHeldBills(orgId: String): Flow<List<RemoteHeldBillRecord>> = callbackFlow {
        val reg = db.collection("orgs").document(orgId).collection("held_bills")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(FirestoreQueryLimits.REALTIME_HELD_BILLS_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "orgs/$orgId/held_bills")
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val delta = snapshot.documentChanges
                        .filter { it.type != DocumentChange.Type.REMOVED }
                        .mapNotNull { decodeHeldBill(it.document, orgId) }
                    if (delta.isNotEmpty()) trySend(delta)
                }
            }
        awaitClose { reg.remove() }
    }

    private fun serverTimestampMs(doc: DocumentSnapshot, field: String): Long? =
        doc.getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?.takeIf { it > 0L }

    private fun decodeProduct(doc: DocumentSnapshot, orgId: String): ProductEntity? {
        val data = doc.data ?: return null
        val id = doc.id
        val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val sku = (data["sku"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val now = System.currentTimeMillis()
        val clientUpdated = (data["updatedAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L)
        val authoritativeUpdated = serverTimestampMs(doc, "updatedAt") ?: clientUpdated ?: now
        return ProductEntity(
            id = id,
            orgId = (data["orgId"] as? String) ?: orgId,
            name = name,
            sku = sku,
            barcode = (data["barcode"] as? String).orEmpty(),
            categoryName = (data["categoryName"] as? String).orEmpty().ifBlank { "General" },
            brandName = (data["brandName"] as? String).orEmpty(),
            description = (data["description"] as? String).orEmpty(),
            purchasePrice = safeFinite((data["purchasePrice"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0),
            sellingPrice = safeFinite((data["sellingPrice"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0),
            wholesalePrice = safeFinite((data["wholesalePrice"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0),
            mrp = safeFinite((data["mrp"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0),
            taxRatePercent = safeFinite((data["taxRatePercent"] as? Number)?.toDouble() ?: 0.0).coerceIn(0.0, 100.0),
            hsnCode = (data["hsnCode"] as? String).orEmpty(),
            unit = (data["unit"] as? String).orEmpty().ifBlank { "PCS" },
            minStock = safeFinite((data["minStock"] as? Number)?.toDouble() ?: 5.0).coerceAtLeast(0.0),
            maxStock = safeFinite((data["maxStock"] as? Number)?.toDouble() ?: 500.0).coerceAtLeast(0.0),
            stockQty = safeFinite((data["stockQty"] as? Number)?.toDouble() ?: 0.0),
            sellByWeight = (data["sellByWeight"] as? Boolean) ?: false,
            hasVariants = (data["hasVariants"] as? Boolean) ?: false,
            variantSummary = (data["variantSummary"] as? String).orEmpty(),
            tags = (data["tags"] as? String).orEmpty(),
            status = if ((data["status"] as? String) == "ARCHIVED") "ARCHIVED" else "ACTIVE",
            createdAtMs = (data["createdAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: now,
            updatedAtMs = authoritativeUpdated
        )
    }

    private fun decodeStockMovement(doc: DocumentSnapshot, orgId: String): StockMovementEntity? {
        val data = doc.data ?: return null
        val id = doc.id
        val key = (data["idempotencyKey"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val productId = (data["productId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val branchId = (data["branchId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val now = System.currentTimeMillis()
        val clientCreated = (data["createdAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L)
        return StockMovementEntity(
            id = id,
            idempotencyKey = key,
            orgId = (data["orgId"] as? String) ?: orgId,
            branchId = branchId,
            productId = productId,
            productName = (data["productName"] as? String).orEmpty().ifBlank { "Item" },
            variantId = (data["variantId"] as? String).orEmpty(),
            variantName = (data["variantName"] as? String).orEmpty(),
            batchNumber = (data["batchNumber"] as? String).orEmpty(),
            refType = (data["refType"] as? String).orEmpty().ifBlank { "ADJUST" },
            refId = (data["refId"] as? String).orEmpty(),
            qtyDelta = safeFinite((data["qtyDelta"] as? Number)?.toDouble() ?: 0.0),
            balanceAfter = safeFinite((data["balanceAfter"] as? Number)?.toDouble() ?: 0.0),
            unitCost = safeFinite((data["unitCost"] as? Number)?.toDouble() ?: 0.0),
            note = (data["note"] as? String).orEmpty(),
            employeeId = (data["employeeId"] as? String).orEmpty().ifBlank { "sync" },
            employeeName = (data["employeeName"] as? String).orEmpty().ifBlank { "Staff" },
            createdAtMs = serverTimestampMs(doc, "createdAt") ?: clientCreated ?: now
        )
    }

    private fun decodeSale(doc: DocumentSnapshot, orgId: String): CloudSaleBundle? {
        val data = doc.data ?: return null
        val id = doc.id
        val invoiceNo = (data["invoiceNo"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val branchId = (data["branchId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val resolvedOrgId = (data["orgId"] as? String) ?: orgId
        val now = System.currentTimeMillis()
        val clientUpdated = (data["updatedAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L)
        val authoritativeUpdated = serverTimestampMs(doc, "updatedAt") ?: clientUpdated ?: now
        val sale = SaleEntity(
            id = id,
            orgId = resolvedOrgId,
            branchId = branchId,
            invoiceNo = invoiceNo,
            docType = (data["docType"] as? String).orEmpty().ifBlank { "INVOICE" },
            status = (data["status"] as? String).orEmpty().ifBlank { "COMPLETED" },
            customerId = (data["customerId"] as? String).orEmpty(),
            customerName = (data["customerName"] as? String).orEmpty().ifBlank { "Walk-in Customer" },
            cashierId = (data["cashierId"] as? String).orEmpty().ifBlank { "sync" },
            cashierName = (data["cashierName"] as? String).orEmpty().ifBlank { "Cashier" },
            taxInclusive = (data["taxInclusive"] as? Boolean) ?: false,
            subtotal = safeFinite((data["subtotal"] as? Number)?.toDouble() ?: 0.0),
            discountTotal = safeFinite((data["discountTotal"] as? Number)?.toDouble() ?: 0.0),
            invoiceDiscountType = (data["invoiceDiscountType"] as? String).orEmpty().ifBlank { "FIXED" },
            invoiceDiscountValue = safeFinite((data["invoiceDiscountValue"] as? Number)?.toDouble() ?: 0.0),
            taxTotal = safeFinite((data["taxTotal"] as? Number)?.toDouble() ?: 0.0),
            grandTotal = safeFinite((data["grandTotal"] as? Number)?.toDouble() ?: 0.0),
            costTotal = safeFinite((data["costTotal"] as? Number)?.toDouble() ?: 0.0),
            paidTotal = safeFinite((data["paidTotal"] as? Number)?.toDouble() ?: 0.0),
            creditTotal = safeFinite((data["creditTotal"] as? Number)?.toDouble() ?: 0.0),
            paymentSummary = (data["paymentSummary"] as? String).orEmpty(),
            notes = (data["notes"] as? String).orEmpty(),
            refSaleId = (data["refSaleId"] as? String).orEmpty(),
            docstatus = (data["docstatus"] as? Number)?.toInt()?.coerceIn(0, 2) ?: 1,
            amendedFrom = (data["amendedFrom"] as? String).orEmpty(),
            amendmentSeq = (data["amendmentSeq"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            appliedPricingRuleSummary = (data["appliedPricingRuleSummary"] as? String).orEmpty(),
            createdAtMs = (data["createdAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: now,
            updatedAtMs = authoritativeUpdated
        )
        val items = SalePayloadCodec.decodeItems((data["itemsJson"] as? String).orEmpty(), id)
        val payments = SalePayloadCodec.decodePayments((data["paymentsJson"] as? String).orEmpty(), id, resolvedOrgId)
        return CloudSaleBundle(sale, items, payments)
    }

    private fun decodeHeldBill(doc: DocumentSnapshot, orgId: String): RemoteHeldBillRecord? {
        val data = doc.data ?: return null
        val branchId = (data["branchId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val now = System.currentTimeMillis()
        val status = RemoteHeldBillRecord.normalizeStatus(data["status"] as? String)
        val rawCart = (data["cartJson"] as? String).orEmpty()
        val decodedCart = HeldBillSyncCodec.decodeCartJson(rawCart)
        val createdAtMs = (data["createdAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: now
        val clientUpdated = (data["updatedAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: createdAtMs
        val authoritativeUpdated = serverTimestampMs(doc, "updatedAt") ?: clientUpdated
        val bill = HeldBillEntity(
            id = doc.id,
            orgId = (data["orgId"] as? String) ?: orgId,
            branchId = branchId,
            label = (data["label"] as? String).orEmpty().ifBlank { "Held Bill" },
            customerId = (data["customerId"] as? String).orEmpty(),
            customerName = (data["customerName"] as? String).orEmpty().ifBlank { "Walk-in Customer" },
            cartJson = decodedCart,
            discountType = (data["discountType"] as? String).orEmpty().ifBlank { "FIXED" },
            discountValue = safeFinite((data["discountValue"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0),
            taxInclusive = (data["taxInclusive"] as? Boolean) ?: false,
            notes = (data["notes"] as? String).orEmpty(),
            cashierName = (data["cashierName"] as? String).orEmpty().ifBlank { "Cashier" },
            createdAtMs = createdAtMs,
            updatedAtMs = authoritativeUpdated
        )
        return RemoteHeldBillRecord(
            bill = bill,
            status = status,
            updatedAtMs = authoritativeUpdated,
            updatedByUid = (data["updatedByUid"] as? String).orEmpty()
        )
    }
}
