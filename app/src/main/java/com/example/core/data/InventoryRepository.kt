package com.example.core.data

import androidx.room.withTransaction
import com.example.core.database.AuditLogEntity
import com.example.core.database.BrandEntity
import com.example.core.database.CategoryEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.InventoryValuationSummary
import com.example.core.database.PriceHistoryEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductUomConversionEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.PurchaseOrderEntity
import com.example.core.database.PurchaseOrderItemEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.StockMovementEntity
import com.example.core.config.NegativeStockPolicy
import com.example.core.domain.DocStatus
import com.example.core.domain.DocumentLifecycleController
import com.example.core.domain.NegativeStockCheckResult
import com.example.core.domain.NegativeStockGuard
import com.example.core.domain.ProductTagHelper
import com.example.core.domain.StockDemandItem
import com.example.core.domain.UomConversionHelper
import com.example.core.domain.ValidationGuards
import com.example.core.database.SupplierBalanceSummary
import com.example.core.database.SupplierEntity
import com.example.core.database.SupplierLedgerEntity
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class ProductVariantDraft(
    val id: String? = null,
    val variantName: String,
    val sku: String = "",
    val barcode: String = "",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val mrp: Double = 0.0,
    val stockQty: Double = 0.0,
    val minStock: Double = 0.0,
    val unit: String = ""
)

data class ProductUomDraft(
    val id: String? = null,
    val uom: String,
    val conversionFactor: Double,
    val defaultSellingPrice: Double = 0.0,
    val defaultPurchasePrice: Double = 0.0,
    val barcode: String = ""
)

data class ProductInput(
    val existingId: String? = null,
    val name: String,
    val sku: String,
    val barcode: String,
    val imageUri: String,
    val categoryName: String,
    val brandName: String,
    val supplierId: String,
    val description: String,
    val purchasePrice: Double,
    val sellingPrice: Double,
    val wholesalePrice: Double,
    val mrp: Double,
    val taxRatePercent: Double,
    val hsnCode: String,
    val unit: String,
    val minStock: Double,
    val maxStock: Double,
    val openingStock: Double,
    val batchNumber: String,
    val expiryDateMs: Long,
    val serialNumber: String,
    val variantSummary: String,
    val sellByWeight: Boolean = false,
    val variants: List<ProductVariantDraft> = emptyList(),
    val uoms: List<ProductUomDraft> = emptyList(),
    val tags: String = ""
)

data class SupplierInput(
    val existingId: String? = null,
    val name: String,
    val contactPerson: String,
    val phone: String,
    val email: String,
    val address: String,
    val gstin: String,
    val category: String,
    val creditTermsDays: Int,
    val openingBalance: Double
)

data class PoLineDraft(
    val productId: String,
    val productName: String,
    val orderedQty: Double,
    val unitCost: Double,
    val batchNumber: String = "",
    val expiryDateMs: Long = 0L,
    val uom: String = "",
    val conversionFactor: Double = 1.0,
    val variantId: String = "",
    val variantName: String = ""
)

data class GrnLineInput(
    val itemId: String,
    val receivedQty: Double,
    val unitCost: Double,
    val batchNumber: String = "",
    val expiryDateMs: Long = 0L
)

data class PurchaseReturnLineInput(
    val productId: String,
    val variantId: String = "",
    val qty: Double,
    val unitCost: Double,
    val batchNumber: String = ""
)

data class SupplierAgeingSummary(
    val supplierId: String,
    val balance: Double,
    val overdueAmount: Double,
    val oldestOpenAgeDays: Int
)

data class CsvImportResult(
    val imported: Int,
    val skipped: Int,
    val reasons: List<String> = emptyList()
)

object SupplierAgeingCalculator {
    private const val DAY_MS = 86_400_000L

    fun netReversals(entriesAsc: List<SupplierLedgerEntity>): List<SupplierLedgerEntity> {
        if (entriesAsc.isEmpty()) return emptyList()
        val ids = entriesAsc.mapTo(HashSet()) { it.id }
        val reversedIds = HashSet<String>()
        val reversalRowIds = HashSet<String>()
        for (e in entriesAsc) {
            if (e.entryType == "REVERSAL" && e.refId.isNotBlank() && e.refId in ids) {
                reversedIds.add(e.refId)
                reversalRowIds.add(e.id)
            }
        }
        return entriesAsc
            .filter { it.id !in reversedIds && it.id !in reversalRowIds }
            .sortedBy { it.createdAtMs }
    }

    fun computePerSupplier(
        suppliers: List<SupplierEntity>,
        allEntriesAsc: List<SupplierLedgerEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<AgeingBuckets, Map<String, SupplierAgeingSummary>> {
        val supplierById = suppliers.associateBy { it.id }
        val grouped = allEntriesAsc.groupBy { it.supplierId }
        var b0 = 0.0
        var b31 = 0.0
        var b61 = 0.0
        var b90 = 0.0
        var overdueSum = 0.0
        val summaries = mutableMapOf<String, SupplierAgeingSummary>()

        grouped.forEach { (supId, list) ->
            val sorted = netReversals(list)
            val termsDays = (supplierById[supId]?.creditTermsDays ?: 0).coerceAtLeast(0)
            var remCredit = sorted.sumOf { it.credit.coerceAtLeast(0.0) }
            var overdue = 0.0
            var oldestDays = 0
            for (e in sorted) {
                if (e.debit <= 0.0) continue
                val covered = minOf(e.debit, remCredit)
                remCredit -= covered
                val open = e.debit - covered
                if (open <= 0.0001) continue
                val ageDays = ((nowMs - e.createdAtMs) / DAY_MS).coerceAtLeast(0L)
                if (oldestDays == 0) oldestDays = ageDays.toInt()
                when {
                    ageDays <= 30L -> b0 += open
                    ageDays <= 60L -> b31 += open
                    ageDays <= 90L -> b61 += open
                    else -> b90 += open
                }
                val dueMs = if (e.dueDateMs > 0L) e.dueDateMs else e.createdAtMs + termsDays * DAY_MS
                if (termsDays > 0 || e.dueDateMs > 0L) {
                    if (nowMs > dueMs) overdue += open
                }
            }
            val balance = sorted.sumOf { it.debit - it.credit }
            overdueSum += overdue
            summaries[supId] = SupplierAgeingSummary(
                supplierId = supId,
                balance = round2(balance),
                overdueAmount = round2(overdue),
                oldestOpenAgeDays = if (balance > 0.0001) oldestDays else 0
            )
        }
        return AgeingBuckets(b0, b31, b61, b90, overdueSum) to summaries
    }
}

fun computeWeightedAverageCost(
    existingQty: Double,
    existingCost: Double,
    receivedQty: Double,
    receivedUnitCost: Double
): Double {
    val safeReceivedQty = receivedQty.coerceAtLeast(0.0)
    val safeReceivedCost = receivedUnitCost.coerceAtLeast(0.0)
    if (safeReceivedQty <= 0.0) return round2(existingCost.coerceAtLeast(0.0))
    return if (existingQty > 0.0001) {
        round2(((existingQty * existingCost.coerceAtLeast(0.0)) + (safeReceivedQty * safeReceivedCost)) / (existingQty + safeReceivedQty))
    } else {
        round2(safeReceivedCost)
    }
}

/**
 * Offline-first repository enforcing strict append-only stock_movements and supplier_ledger invariants.
 * Every stock mutation runs inside a single SQLite transaction alongside its ledger entry and audit record.
 */
class InventoryRepository(
    private val db: RetailCoreDatabase,
    private val eventBus: com.example.core.domain.DomainEventBus? = null
) {

    fun observeProducts(orgId: String): Flow<List<ProductEntity>> =
        db.productDao().observeActive(orgId)

    fun observeAllVariants(orgId: String): Flow<List<ProductVariantEntity>> =
        db.productVariantDao().observeActiveByOrg(orgId)

    fun observeVariantsForProduct(productId: String): Flow<List<ProductVariantEntity>> =
        db.productVariantDao().observeActiveForProduct(productId)

    suspend fun getVariantsForProduct(productId: String): List<ProductVariantEntity> =
        db.productVariantDao().getActiveForProduct(productId)

    suspend fun findVariantByBarcodeOrSku(orgId: String, code: String): ProductVariantEntity? =
        db.productVariantDao().findByBarcodeOrSku(orgId, code.trim())

    fun observeAllUoms(orgId: String): Flow<List<ProductUomConversionEntity>> =
        db.productUomDao().observeByOrg(orgId)

    fun observeUomsForProduct(productId: String): Flow<List<ProductUomConversionEntity>> =
        db.productUomDao().observeForProduct(productId)

    suspend fun getUomsForProduct(productId: String): List<ProductUomConversionEntity> =
        db.productUomDao().getForProduct(productId)

    suspend fun findUomByBarcode(orgId: String, code: String): ProductUomConversionEntity? =
        db.productUomDao().findByBarcode(orgId, code.trim())

    fun observeLowStock(orgId: String): Flow<List<ProductEntity>> =
        db.productDao().observeLowStock(orgId)

    fun observeExpiringProducts(orgId: String, daysAhead: Int = 30): Flow<List<ProductEntity>> {
        val threshold = System.currentTimeMillis() + daysAhead * 86_400_000L
        return db.productDao().observeExpiringBefore(orgId, threshold)
    }

    fun observeValuation(orgId: String): Flow<InventoryValuationSummary> =
        db.productDao().observeValuation(orgId)

    fun observeStockMovements(orgId: String): Flow<List<StockMovementEntity>> =
        db.stockMovementDao().observeRecent(orgId)

    fun observeSuppliers(orgId: String): Flow<List<SupplierEntity>> =
        db.supplierDao().observeActive(orgId)

    fun observeAllSuppliers(orgId: String): Flow<List<SupplierEntity>> =
        db.supplierDao().observeAllByOrg(orgId)

    fun observeSupplierBalances(orgId: String): Flow<List<SupplierBalanceSummary>> =
        db.supplierDao().observeBalances(orgId)

    fun observeTotalPayables(orgId: String): Flow<Double> =
        db.supplierDao().observeTotalPayables(orgId)

    fun observeSupplierLedger(orgId: String, supplierId: String): Flow<List<SupplierLedgerEntity>> =
        db.supplierDao().observeLedger(orgId, supplierId)

    fun observeAllSupplierLedgerAsc(orgId: String): Flow<List<SupplierLedgerEntity>> =
        db.supplierDao().observeAllLedgerAsc(orgId)

    fun observePurchaseOrders(orgId: String): Flow<List<PurchaseOrderEntity>> =
        db.purchaseOrderDao().observeAll(orgId)

    fun observePoItems(poId: String): Flow<List<PurchaseOrderItemEntity>> =
        db.purchaseOrderDao().observeItems(poId)

    suspend fun getPoItems(poId: String): List<PurchaseOrderItemEntity> =
        db.purchaseOrderDao().getItems(poId)

    suspend fun findByBarcodeOrSku(orgId: String, code: String): ProductEntity? =
        db.productDao().findByBarcodeOrSku(orgId, code.trim())

    suspend fun saveProduct(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        input: ProductInput
    ): Result<ProductEntity> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        require(input.name.trim().length >= 2) { "Product name must be at least 2 characters." }
        val skuClean = input.sku.trim().uppercase()
        require(skuClean.length >= 2) { "SKU must be at least 2 characters." }
        ValidationGuards.requireFiniteNonNegative(input.sellingPrice, "Selling price")
        ValidationGuards.requireFiniteNonNegative(input.purchasePrice, "Purchase price")
        ValidationGuards.requireFiniteNonNegative(input.wholesalePrice, "Wholesale price")
        ValidationGuards.requireFiniteNonNegative(input.mrp, "MRP")
        ValidationGuards.requireFiniteInRange(input.taxRatePercent, 0.0, 100.0, "Tax rate")
        ValidationGuards.requireFiniteNonNegative(input.minStock, "Minimum stock")
        ValidationGuards.requireFiniteNonNegative(input.maxStock, "Maximum stock")
        ValidationGuards.requireFiniteNonNegative(input.openingStock, "Opening stock")
        val seenVariantSkus = HashSet<String>()
        val seenVariantBarcodes = HashSet<String>()
        input.variants.filter { it.variantName.trim().isNotEmpty() }.forEach { v ->
            val vLabel = v.variantName.trim()
            ValidationGuards.requireFiniteNonNegative(v.purchasePrice, "$vLabel purchase price")
            ValidationGuards.requireFiniteNonNegative(v.sellingPrice, "$vLabel selling price")
            ValidationGuards.requireFiniteNonNegative(v.mrp, "$vLabel MRP")
            if (v.mrp > 0.0 && v.sellingPrice > 0.0 && v.mrp < v.sellingPrice) {
                throw IllegalArgumentException("$vLabel MRP (${v.mrp}) cannot be lower than selling price (${v.sellingPrice}).")
            }
            ValidationGuards.requireFinite(v.stockQty, "$vLabel stock")
            if (input.existingId == null) {
                require(v.stockQty >= 0.0) { "$vLabel opening stock cannot be negative." }
            }
            ValidationGuards.requireFiniteNonNegative(v.minStock, "$vLabel minimum stock")
            val vSku = v.sku.trim().uppercase()
            if (vSku.isNotBlank()) {
                require(seenVariantSkus.add(vSku)) { "Duplicate variant SKU '$vSku'." }
            }
            val vBarcode = v.barcode.trim().uppercase()
            if (vBarcode.isNotBlank()) {
                require(seenVariantBarcodes.add(vBarcode)) { "Duplicate variant barcode '$vBarcode'." }
            }
        }
        if (input.mrp > 0.0 && input.sellingPrice > 0.0 && input.mrp < input.sellingPrice) {
            throw IllegalArgumentException("MRP (${input.mrp}) cannot be lower than selling price (${input.sellingPrice}).")
        }

        val now = System.currentTimeMillis()
        val catName = input.categoryName.trim().ifBlank { "General" }
        val brandName = input.brandName.trim()

        db.withTransaction {
            val excludeId = input.existingId.orEmpty()
            val skuConflict = db.productDao().findBySkuAnyStatus(orgId, skuClean, excludeId)
            require(skuConflict == null) {
                val stateHint = if (skuConflict?.status == "ARCHIVED") " (archived)" else ""
                "SKU '$skuClean' is already used by '${skuConflict?.name}'$stateHint."
            }
            val cleanBarcode = input.barcode.trim().ifBlank { skuClean }
            val barcodeConflict = db.productDao().findByBarcodeActive(orgId, cleanBarcode, excludeId)
            require(barcodeConflict == null) {
                "Barcode '$cleanBarcode' is already assigned to '${barcodeConflict?.name}'."
            }

            db.productDao().insertCategory(CategoryEntity("cat_${UUID.randomUUID().toString().take(10)}", orgId, catName, now))
            if (brandName.isNotBlank()) {
                db.productDao().insertBrand(BrandEntity("brd_${UUID.randomUUID().toString().take(10)}", orgId, brandName, now))
            }

            val cleanUnit = input.unit.trim().uppercase().ifBlank { "PCS" }
            val effectiveSellByWeight = input.sellByWeight || WeightUnitHelper.isWeightOrVolumeUnit(cleanUnit)
            val validVariants = input.variants.filter { it.variantName.trim().isNotEmpty() }
            val computedVariantSummary = if (validVariants.isNotEmpty()) {
                validVariants.joinToString(", ") { it.variantName.trim() }.take(120)
            } else {
                input.variantSummary.trim()
            }

            if (input.existingId == null) {
                val productId = "prd_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                val initialQty = if (validVariants.isNotEmpty()) {
                    validVariants.sumOf { it.stockQty }
                } else {
                    input.openingStock.coerceAtLeast(0.0)
                }
                val product = ProductEntity(
                    id = productId,
                    orgId = orgId,
                    name = input.name.trim(),
                    sku = skuClean,
                    barcode = input.barcode.trim().ifBlank { skuClean },
                    imageUri = input.imageUri,
                    categoryName = catName,
                    brandName = brandName,
                    supplierId = input.supplierId,
                    description = input.description.trim(),
                    purchasePrice = input.purchasePrice,
                    sellingPrice = input.sellingPrice,
                    wholesalePrice = input.wholesalePrice.coerceAtLeast(0.0),
                    mrp = input.mrp.coerceAtLeast(input.sellingPrice),
                    taxRatePercent = input.taxRatePercent,
                    hsnCode = input.hsnCode.trim().uppercase(),
                    unit = cleanUnit,
                    minStock = input.minStock.coerceAtLeast(0.0),
                    maxStock = input.maxStock.coerceAtLeast(input.minStock.coerceAtLeast(1.0)),
                    stockQty = initialQty,
                    batchNumber = input.batchNumber.trim(),
                    expiryDateMs = input.expiryDateMs,
                    serialNumber = input.serialNumber.trim(),
                    variantSummary = computedVariantSummary,
                    sellByWeight = effectiveSellByWeight,
                    hasVariants = validVariants.isNotEmpty(),
                    tags = ProductTagHelper.encode(ProductTagHelper.parse(input.tags)),
                    status = "ACTIVE",
                    createdAtMs = now,
                    updatedAtMs = now
                )
                db.productDao().insert(product)
                if (validVariants.isNotEmpty()) {
                    syncProductVariantsInTx(orgId, branchId, actor, product, validVariants, now)
                } else if (initialQty > 0.0) {
                    db.stockMovementDao().append(
                        StockMovementEntity(
                            id = "mv_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                            idempotencyKey = "opening_$productId",
                            orgId = orgId,
                            branchId = branchId,
                            productId = productId,
                            productName = product.name,
                            batchNumber = product.batchNumber,
                            refType = "OPENING",
                            refId = productId,
                            qtyDelta = initialQty,
                            balanceAfter = initialQty,
                            unitCost = product.purchasePrice,
                            note = "Opening stock balance",
                            employeeId = actor.id,
                            employeeName = actor.displayName,
                            createdAtMs = now
                        )
                    )
                }
                if (input.uoms.isNotEmpty()) {
                    syncProductUomsInTx(orgId, productId, cleanUnit, input.uoms, now)
                }
                appendAudit(orgId, branchId, actor, "PRODUCT_CREATED", "PRODUCT", productId, "Created '${product.name}' (SKU: $skuClean, opening qty: $initialQty)", now)
                product
            } else {
                val existing = db.productDao().getById(input.existingId)
                    ?: error("Product not found.")
                ValidationGuards.requireSameOrg(existing.orgId, orgId, "Product")
                val updated = existing.copy(
                    name = input.name.trim(),
                    sku = skuClean,
                    barcode = input.barcode.trim().ifBlank { skuClean },
                    imageUri = input.imageUri,
                    categoryName = catName,
                    brandName = brandName,
                    supplierId = input.supplierId,
                    description = input.description.trim(),
                    purchasePrice = input.purchasePrice,
                    sellingPrice = input.sellingPrice,
                    wholesalePrice = input.wholesalePrice.coerceAtLeast(0.0),
                    mrp = input.mrp.coerceAtLeast(input.sellingPrice),
                    taxRatePercent = input.taxRatePercent,
                    hsnCode = input.hsnCode.trim().uppercase(),
                    unit = cleanUnit,
                    minStock = input.minStock.coerceAtLeast(0.0),
                    maxStock = input.maxStock.coerceAtLeast(input.minStock.coerceAtLeast(1.0)),
                    batchNumber = input.batchNumber.trim(),
                    expiryDateMs = input.expiryDateMs,
                    serialNumber = input.serialNumber.trim(),
                    variantSummary = computedVariantSummary,
                    sellByWeight = effectiveSellByWeight,
                    hasVariants = validVariants.isNotEmpty(),
                    tags = ProductTagHelper.encode(ProductTagHelper.parse(input.tags)),
                    updatedAtMs = now
                )
                db.productDao().update(updated)
                if (validVariants.isNotEmpty() || existing.hasVariants) {
                    syncProductVariantsInTx(orgId, branchId, actor, updated, validVariants, now)
                }
                if (existing.purchasePrice != updated.purchasePrice || existing.sellingPrice != updated.sellingPrice) {
                    db.productDao().insertPriceHistory(
                        PriceHistoryEntity(
                            id = "ph_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                            orgId = orgId,
                            productId = existing.id,
                            oldPurchasePrice = existing.purchasePrice,
                            newPurchasePrice = updated.purchasePrice,
                            oldSellingPrice = existing.sellingPrice,
                            newSellingPrice = updated.sellingPrice,
                            changedBy = actor.displayName,
                            createdAtMs = now
                        )
                    )
                }
                syncProductUomsInTx(orgId, updated.id, cleanUnit, input.uoms, now)
                appendAudit(orgId, branchId, actor, "PRODUCT_UPDATED", "PRODUCT", updated.id, "Updated '${updated.name}' (SKU: $skuClean)", now)
                val synced = db.productDao().getById(updated.id) ?: updated
                synced
            }
        }
    }

    private suspend fun syncProductUomsInTx(
        orgId: String,
        productId: String,
        baseUnit: String,
        drafts: List<ProductUomDraft>,
        now: Long
    ) {
        val cleanDrafts = drafts.mapNotNull { d ->
            val uom = d.uom.trim().uppercase()
            val error = UomConversionHelper.validateConversionFactor(uom, d.conversionFactor, baseUnit)
            if (error != null) return@mapNotNull null
            d.copy(uom = uom)
        }.distinctBy { it.uom }
        db.productUomDao().deleteForProduct(productId)
        if (cleanDrafts.isEmpty()) return
        val entities = cleanDrafts.map { d ->
            ProductUomConversionEntity(
                id = d.id?.takeIf { it.isNotBlank() }
                    ?: "uom_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = orgId,
                productId = productId,
                uom = d.uom,
                conversionFactor = d.conversionFactor,
                defaultSellingPrice = d.defaultSellingPrice.coerceAtLeast(0.0),
                defaultPurchasePrice = d.defaultPurchasePrice.coerceAtLeast(0.0),
                barcode = d.barcode.trim(),
                createdAtMs = now,
                updatedAtMs = now
            )
        }
        db.productUomDao().upsertAll(entities)
    }

    private suspend fun syncProductVariantsInTx(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        product: ProductEntity,
        drafts: List<ProductVariantDraft>,
        now: Long
    ) {
        val existingList = db.productVariantDao().getActiveForProduct(product.id)
        val existingById = existingList.associateBy { it.id }
        val retainedIds = mutableSetOf<String>()

        drafts.forEachIndexed { idx, draft ->
            val vName = draft.variantName.trim()
            val vId = draft.id?.takeIf { it.isNotBlank() }
                ?: "var_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val prev = existingById[vId]
            val vSku = draft.sku.trim().uppercase().ifBlank { "${product.sku}-V${idx + 1}" }
            val vBarcode = draft.barcode.trim().ifBlank { vSku }
            val vUnit = draft.unit.trim().uppercase().ifBlank { product.unit }
            val vStock = draft.stockQty
            val entity = ProductVariantEntity(
                id = vId,
                orgId = orgId,
                productId = product.id,
                variantName = vName,
                sku = vSku,
                barcode = vBarcode,
                purchasePrice = draft.purchasePrice.coerceAtLeast(0.0).let { if (it == 0.0 && prev == null) product.purchasePrice else it },
                sellingPrice = draft.sellingPrice.coerceAtLeast(0.0).let { if (it == 0.0 && prev == null) product.sellingPrice else it },
                mrp = draft.mrp.coerceAtLeast(0.0).let { if (it == 0.0) maxOf(draft.sellingPrice, product.sellingPrice) else it },
                stockQty = vStock,
                minStock = draft.minStock.coerceAtLeast(0.0),
                unit = vUnit,
                sortOrder = idx,
                active = true,
                createdAtMs = prev?.createdAtMs ?: now,
                updatedAtMs = now
            )
            db.productVariantDao().upsert(entity)
            retainedIds.add(vId)

            val prevQty = prev?.stockQty ?: 0.0
            val delta = WeightUnitHelper.round3(vStock - prevQty)
            if (prev == null && vStock != 0.0) {
                db.stockMovementDao().append(
                    StockMovementEntity(
                        id = "mv_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        idempotencyKey = "opening_var_${vId}_${now}_${UUID.randomUUID().toString().take(8)}",
                        orgId = orgId,
                        branchId = branchId,
                        productId = product.id,
                        productName = product.name,
                        variantId = vId,
                        variantName = vName,
                        batchNumber = product.batchNumber,
                        refType = "OPENING",
                        refId = product.id,
                        qtyDelta = vStock,
                        balanceAfter = vStock,
                        unitCost = entity.purchasePrice,
                        note = "Variant opening stock ($vName)",
                        employeeId = actor.id,
                        employeeName = actor.displayName,
                        createdAtMs = now
                    )
                )
            } else if (prev != null && kotlin.math.abs(delta) > 0.0001) {
                db.stockMovementDao().append(
                    StockMovementEntity(
                        id = "mv_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        idempotencyKey = "var_sync_${vId}_${now}_${UUID.randomUUID().toString().take(8)}",
                        orgId = orgId,
                        branchId = branchId,
                        productId = product.id,
                        productName = product.name,
                        variantId = vId,
                        variantName = vName,
                        batchNumber = product.batchNumber,
                        refType = "MANUAL_ADJUST",
                        refId = vId,
                        qtyDelta = delta,
                        balanceAfter = vStock,
                        unitCost = entity.purchasePrice,
                        note = "Variant edit adjustment ($vName)",
                        employeeId = actor.id,
                        employeeName = actor.displayName,
                        createdAtMs = now
                    )
                )
            }
        }

        existingList.forEach { old ->
            if (old.id !in retainedIds) {
                check(kotlin.math.abs(old.stockQty) <= 0.0001) {
                    "Cannot remove variant '${old.variantName}' while it holds ${old.stockQty} ${old.unit} stock. Adjust or transfer it to 0 first."
                }
                db.productVariantDao().deactivate(old.id, now)
            }
        }

        val hasVariants = drafts.isNotEmpty()
        val syncedQty = when {
            hasVariants -> db.productVariantDao().sumActiveStock(product.id)
            existingList.isNotEmpty() -> 0.0
            else -> product.stockQty
        }
        val summary = if (hasVariants) drafts.joinToString(", ") { it.variantName.trim() }.take(120) else ""
        db.productDao().updateVariantSync(product.id, syncedQty, hasVariants, summary, now)
    }

    suspend fun adjustStock(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        productId: String,
        refType: String,
        qtyDelta: Double,
        note: String,
        batchNumber: String = "",
        idempotencyKey: String = "adj_${productId}_${UUID.randomUUID().toString().take(10)}",
        variantId: String = "",
        negativeStockPolicy: NegativeStockPolicy = NegativeStockPolicy.ALLOW,
        confirmNegativeStock: Boolean = false
    ): Result<Double> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        ValidationGuards.requireFiniteNonZero(qtyDelta, "Adjustment quantity")
        val now = System.currentTimeMillis()
        db.withTransaction {
            val product = db.productDao().getById(productId) ?: error("Product not found.")
            ValidationGuards.requireSameOrg(product.orgId, orgId, "Product")
            if (variantId.isNotBlank()) {
                val variant = db.productVariantDao().getById(variantId) ?: error("Variant not found.")
                ValidationGuards.requireSameOrg(variant.orgId, orgId, "Variant")
                val isLossWriteOff = qtyDelta < 0.0 && (refType == "DAMAGE" || refType == "EXPIRED")
                var oversoldFlag = false
                if (qtyDelta < 0.0 && (!isLossWriteOff || negativeStockPolicy != NegativeStockPolicy.ALLOW)) {
                    val guard = NegativeStockGuard.evaluate(
                        policy = negativeStockPolicy,
                        demands = listOf(
                            StockDemandItem(
                                productId = productId,
                                variantId = variant.id,
                                displayName = "${product.name} (${variant.variantName})",
                                baseUnit = variant.unit.ifBlank { product.unit },
                                availableBaseQty = variant.stockQty,
                                requestedBaseQty = -qtyDelta
                            )
                        )
                    )
                    when (guard) {
                        is NegativeStockCheckResult.Block -> throw NegativeStockBlockedException(guard.shortfalls)
                        is NegativeStockCheckResult.RequireConfirm -> if (!confirmNegativeStock) {
                            throw NegativeStockWarningException(guard.shortfalls)
                        } else {
                            oversoldFlag = true
                        }
                        is NegativeStockCheckResult.AllowWithOversoldNote -> oversoldFlag = true
                        NegativeStockCheckResult.Clear -> Unit
                    }
                }
                val effectiveDelta: Double
                val newVariantQty: Double
                if (isLossWriteOff && negativeStockPolicy == NegativeStockPolicy.ALLOW) {
                    require(variant.stockQty > 0.0) { "No available stock to record $refType." }
                    effectiveDelta = maxOf(qtyDelta, -variant.stockQty)
                    newVariantQty = maxOf(0.0, WeightUnitHelper.round3(variant.stockQty + effectiveDelta))
                } else {
                    effectiveDelta = qtyDelta
                    newVariantQty = WeightUnitHelper.round3(variant.stockQty + effectiveDelta)
                }
                db.productVariantDao().updateStockQty(variant.id, newVariantQty, now)
                val newParentQty = db.productVariantDao().sumActiveStock(productId)
                db.productDao().updateStockQty(productId, newParentQty, now)
                val baseNote = note.trim().ifBlank { "${refType.replace("_", " ")} (${variant.variantName})" }
                val finalNote = if (oversoldFlag && !baseNote.contains("oversold", ignoreCase = true)) "$baseNote [oversold]" else baseNote
                db.stockMovementDao().append(
                    StockMovementEntity(
                        id = "mv_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        idempotencyKey = idempotencyKey,
                        orgId = orgId,
                        branchId = branchId,
                        productId = productId,
                        productName = product.name,
                        variantId = variant.id,
                        variantName = variant.variantName,
                        batchNumber = batchNumber.ifBlank { product.batchNumber },
                        refType = refType,
                        refId = idempotencyKey,
                        qtyDelta = effectiveDelta,
                        balanceAfter = newVariantQty,
                        unitCost = variant.purchasePrice,
                        note = finalNote,
                        employeeId = actor.id,
                        employeeName = actor.displayName,
                        createdAtMs = now
                    )
                )
                appendAudit(
                    orgId, branchId, actor, "STOCK_ADJUSTED", "PRODUCT", productId,
                    "${product.name} (${variant.variantName}): ${if (effectiveDelta > 0) "+" else ""}$effectiveDelta ${variant.unit} ($refType -> bal $newVariantQty)", now
                )
                newVariantQty
            } else {
                val isLossWriteOff = qtyDelta < 0.0 && (refType == "DAMAGE" || refType == "EXPIRED")
                var oversoldFlag = false
                if (qtyDelta < 0.0 && (!isLossWriteOff || negativeStockPolicy != NegativeStockPolicy.ALLOW)) {
                    val guard = NegativeStockGuard.evaluate(
                        policy = negativeStockPolicy,
                        demands = listOf(
                            StockDemandItem(
                                productId = productId,
                                displayName = product.name,
                                baseUnit = product.unit,
                                availableBaseQty = product.stockQty,
                                requestedBaseQty = -qtyDelta
                            )
                        )
                    )
                    when (guard) {
                        is NegativeStockCheckResult.Block -> throw NegativeStockBlockedException(guard.shortfalls)
                        is NegativeStockCheckResult.RequireConfirm -> if (!confirmNegativeStock) {
                            throw NegativeStockWarningException(guard.shortfalls)
                        } else {
                            oversoldFlag = true
                        }
                        is NegativeStockCheckResult.AllowWithOversoldNote -> oversoldFlag = true
                        NegativeStockCheckResult.Clear -> Unit
                    }
                }
                val effectiveDelta: Double
                val newQty: Double
                if (isLossWriteOff && negativeStockPolicy == NegativeStockPolicy.ALLOW) {
                    require(product.stockQty > 0.0) { "No available stock to record $refType." }
                    effectiveDelta = maxOf(qtyDelta, -product.stockQty)
                    newQty = maxOf(0.0, WeightUnitHelper.round3(product.stockQty + effectiveDelta))
                } else {
                    effectiveDelta = qtyDelta
                    newQty = WeightUnitHelper.round3(product.stockQty + effectiveDelta)
                }
                db.productDao().updateStockQty(productId, newQty, now)
                val baseNote = note.trim().ifBlank { refType.replace("_", " ") }
                val finalNote = if (oversoldFlag && !baseNote.contains("oversold", ignoreCase = true)) "$baseNote [oversold]" else baseNote
                db.stockMovementDao().append(
                    StockMovementEntity(
                        id = "mv_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        idempotencyKey = idempotencyKey,
                        orgId = orgId,
                        branchId = branchId,
                        productId = productId,
                        productName = product.name,
                        batchNumber = batchNumber.ifBlank { product.batchNumber },
                        refType = refType,
                        refId = idempotencyKey,
                        qtyDelta = effectiveDelta,
                        balanceAfter = newQty,
                        unitCost = product.purchasePrice,
                        note = finalNote,
                        employeeId = actor.id,
                        employeeName = actor.displayName,
                        createdAtMs = now
                    )
                )
                appendAudit(
                    orgId, branchId, actor, "STOCK_ADJUSTED", "PRODUCT", productId,
                    "${product.name}: ${if (effectiveDelta > 0) "+" else ""}$effectiveDelta ${product.unit} ($refType -> bal $newQty)", now
                )
                newQty
            }
        }
    }

    suspend fun archiveProduct(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        product: ProductEntity
    ): Result<Unit> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = db.productDao().getById(product.id) ?: error("Product not found.")
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Product")
            db.productDao().archive(existing.id, now)
            appendAudit(orgId, branchId, actor, "PRODUCT_ARCHIVED", "PRODUCT", existing.id, "Archived '${existing.name}' (${existing.sku})", now)
        }
    }

    suspend fun saveSupplier(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        input: SupplierInput
    ): Result<SupplierEntity> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        require(input.name.trim().length >= 2) { "Supplier name is required." }
        ValidationGuards.requireFiniteNonNegative(input.openingBalance, "Opening balance")
        val now = System.currentTimeMillis()
        val isNew = input.existingId == null
        val id = input.existingId ?: "sup_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val cleanPhone = input.phone.trim()
        val cleanPhoneDigits = normalizePhoneDigits(cleanPhone)
        val cleanGstin = input.gstin.trim().uppercase()
        db.withTransaction {
            val allSuppliers = db.supplierDao().getAllByOrg(orgId).filter { it.id != id }
            if (cleanPhoneDigits.length >= 6) {
                val phoneDup = allSuppliers.firstOrNull { normalizePhoneDigits(it.phone) == cleanPhoneDigits }
                require(phoneDup == null) {
                    val hint = if (phoneDup?.status == "ARCHIVED") " (archived — restore instead)" else ""
                    "Phone '$cleanPhone' is already used by supplier '${phoneDup?.name}'$hint."
                }
            }
            if (cleanGstin.isNotBlank()) {
                val gstinDup = allSuppliers.firstOrNull { it.gstin.equals(cleanGstin, ignoreCase = true) }
                require(gstinDup == null) {
                    val hint = if (gstinDup?.status == "ARCHIVED") " (archived — restore instead)" else ""
                    "GSTIN '$cleanGstin' is already assigned to supplier '${gstinDup?.name}'$hint."
                }
            }
            val existing = if (!isNew) db.supplierDao().getById(id) else null
            if (existing != null) {
                ValidationGuards.requireSameOrg(existing.orgId, orgId, "Supplier")
            }
            val supplier = SupplierEntity(
                id = id,
                orgId = orgId,
                name = input.name.trim(),
                contactPerson = input.contactPerson.trim(),
                phone = cleanPhone,
                email = input.email.trim(),
                address = input.address.trim(),
                gstin = cleanGstin,
                category = input.category.trim().ifBlank { "General" },
                creditTermsDays = input.creditTermsDays.coerceAtLeast(0),
                openingBalance = existing?.openingBalance ?: input.openingBalance.coerceAtLeast(0.0),
                status = existing?.status ?: "ACTIVE",
                createdAtMs = existing?.createdAtMs ?: now,
                updatedAtMs = now
            )
            db.supplierDao().upsert(supplier)
            if (isNew && supplier.openingBalance > 0.0) {
                db.supplierDao().appendLedger(
                    SupplierLedgerEntity(
                        id = "sl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        idempotencyKey = "sup_opening_$id",
                        orgId = orgId,
                        branchId = branchId,
                        supplierId = id,
                        entryType = "OPENING",
                        refId = id,
                        debit = supplier.openingBalance,
                        credit = 0.0,
                        note = "Opening payable balance",
                        employeeName = actor.displayName,
                        createdAtMs = now
                    )
                )
            }
            appendAudit(orgId, branchId, actor, if (isNew) "SUPPLIER_ADDED" else "SUPPLIER_UPDATED", "SUPPLIER", id, "${supplier.name} (terms ${supplier.creditTermsDays}d)", now)
            supplier
        }
    }

    suspend fun archiveSupplier(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        supplier: SupplierEntity
    ): Result<Unit> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = db.supplierDao().getById(supplier.id) ?: error("Supplier not found.")
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Supplier")
            val bal = db.supplierDao().getSupplierBalance(orgId, supplier.id)
            require(kotlin.math.abs(bal) < 0.01) {
                "Settle payable balance (${round2(bal)}) before archiving ${supplier.name}."
            }
            db.supplierDao().archive(supplier.id, now)
            appendAudit(orgId, branchId, actor, "SUPPLIER_ARCHIVED", "SUPPLIER", supplier.id, "Archived '${supplier.name}'", now)
        }
    }

    suspend fun restoreSupplier(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        supplierId: String
    ): Result<Unit> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = db.supplierDao().getById(supplierId) ?: error("Supplier not found.")
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Supplier")
            db.supplierDao().restore(supplierId, now)
            appendAudit(orgId, branchId, actor, "SUPPLIER_RESTORED", "SUPPLIER", supplierId, "Restored '${existing.name}'", now)
        }
    }

    suspend fun createPurchaseOrder(
        orgId: String,
        branchId: String,
        branchCode: String,
        actor: EmployeeEntity,
        supplier: SupplierEntity,
        lines: List<PoLineDraft>,
        notes: String,
        supplierInvoiceNo: String = "",
        taxAmount: Double = 0.0,
        discountAmount: Double = 0.0
    ): Result<PurchaseOrderEntity> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        ValidationGuards.requireSameOrg(supplier.orgId, orgId, "Supplier")
        check(supplier.status == "ACTIVE") { "Supplier '${supplier.name}' is archived. Restore before creating a PO." }
        require(lines.isNotEmpty()) { "Add at least one product line." }
        ValidationGuards.requireFiniteNonNegative(taxAmount, "Tax amount")
        ValidationGuards.requireFiniteNonNegative(discountAmount, "Discount amount")
        lines.forEach {
            ValidationGuards.requireFinitePositive(it.orderedQty, "Order quantity for ${it.productName}")
            ValidationGuards.requireFiniteNonNegative(it.unitCost, "Unit cost for ${it.productName}")
            if (it.conversionFactor != 0.0) {
                ValidationGuards.requireFinitePositive(it.conversionFactor, "Conversion factor for ${it.productName}")
            }
        }

        val now = System.currentTimeMillis()
        val poId = "po_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val subtotal = lines.sumOf { it.orderedQty * it.unitCost }
        val total = round2((subtotal - discountAmount + taxAmount).coerceAtLeast(0.0))
        val items = lines.map { line ->
            val factor = if (line.conversionFactor > 0.0) line.conversionFactor else 1.0
            val stockQty = UomConversionHelper.toStockQty(line.orderedQty, factor)
            PurchaseOrderItemEntity(
                id = "poi_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                poId = poId,
                productId = line.productId,
                productName = line.productName,
                variantId = line.variantId,
                variantName = line.variantName,
                orderedQty = line.orderedQty,
                receivedQty = 0.0,
                unitCost = line.unitCost,
                batchNumber = line.batchNumber.trim(),
                expiryDateMs = line.expiryDateMs,
                uom = line.uom.trim().uppercase(),
                conversionFactor = factor,
                stockQty = stockQty
            )
        }
        db.withTransaction {
            val productsById = db.productDao().getByIds(lines.map { it.productId }.distinct()).associateBy { it.id }
            lines.forEach { line ->
                val product = productsById[line.productId]
                    ?: error("Product '${line.productName}' was not found.")
                ValidationGuards.requireSameOrg(product.orgId, orgId, "Product")
            }
            val cleanBranch = branchCode.uppercase().replace(Regex("[^A-Z0-9-]"), "").ifBlank { "BR01" }
            val existingNumbers = db.purchaseOrderDao().getAllPoNumbers(orgId)
            val seqRegex = Regex("""^PO-[^-]+-(\d+)(?:-\d+)?$""")
            val maxSeq = existingNumbers
                .mapNotNull { num -> seqRegex.matchEntire(num)?.groupValues?.get(1)?.toIntOrNull() }
                .maxOrNull() ?: 0
            var seq = maxSeq + 1
            var poNumber = "PO-$cleanBranch-${seq.toString().padStart(4, '0')}"
            while (db.purchaseOrderDao().existsByPoNumber(orgId, poNumber) != null) {
                seq += 1
                poNumber = "PO-$cleanBranch-${seq.toString().padStart(4, '0')}"
            }
            val po = PurchaseOrderEntity(
                id = poId,
                orgId = orgId,
                branchId = branchId,
                poNumber = poNumber,
                supplierId = supplier.id,
                supplierName = supplier.name,
                status = "ORDERED",
                totalAmount = total,
                paidAmount = 0.0,
                supplierInvoiceNo = supplierInvoiceNo.trim(),
                taxAmount = round2(taxAmount),
                discountAmount = round2(discountAmount),
                notes = notes.trim(),
                createdBy = actor.displayName,
                docstatus = DocStatus.SUBMITTED.code,
                createdAtMs = now,
                updatedAtMs = now
            )
            db.purchaseOrderDao().insertPo(po)
            db.purchaseOrderDao().insertItems(items)
            appendAudit(orgId, branchId, actor, "PO_CREATED", "PURCHASE_ORDER", poId, "$poNumber for ${supplier.name} (total $total)", now)
            po
        }
    }

    suspend fun updatePurchaseOrder(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        poId: String,
        supplier: SupplierEntity,
        lines: List<PoLineDraft>,
        notes: String,
        supplierInvoiceNo: String = "",
        taxAmount: Double = 0.0,
        discountAmount: Double = 0.0
    ): Result<PurchaseOrderEntity> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        ValidationGuards.requireSameOrg(supplier.orgId, orgId, "Supplier")
        require(lines.isNotEmpty()) { "Keep at least one product line, or cancel the PO." }
        ValidationGuards.requireFiniteNonNegative(taxAmount, "Tax amount")
        ValidationGuards.requireFiniteNonNegative(discountAmount, "Discount amount")
        lines.forEach {
            ValidationGuards.requireFinitePositive(it.orderedQty, "Order quantity for ${it.productName}")
            ValidationGuards.requireFiniteNonNegative(it.unitCost, "Unit cost for ${it.productName}")
            if (it.conversionFactor != 0.0) {
                ValidationGuards.requireFinitePositive(it.conversionFactor, "Conversion factor for ${it.productName}")
            }
        }

        val now = System.currentTimeMillis()
        val subtotal = lines.sumOf { it.orderedQty * it.unitCost }
        val total = round2((subtotal - discountAmount + taxAmount).coerceAtLeast(0.0))
        db.withTransaction {
            val existing = db.purchaseOrderDao().getById(poId) ?: error("Purchase order not found.")
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Purchase order")
            val productsById = db.productDao().getByIds(lines.map { it.productId }.distinct()).associateBy { it.id }
            lines.forEach { line ->
                val product = productsById[line.productId]
                    ?: error("Product '${line.productName}' was not found.")
                ValidationGuards.requireSameOrg(product.orgId, orgId, "Product")
            }
            check(existing.status == "ORDERED" || existing.docstatus == DocStatus.DRAFT.code) {
                "Only Draft or open Ordered purchase orders can be edited."
            }
            db.purchaseOrderDao().updatePoDetails(
                poId, supplier.id, supplier.name, total,
                supplierInvoiceNo.trim(), round2(taxAmount), round2(discountAmount),
                notes.trim(), now
            )
            db.purchaseOrderDao().deleteItemsForPo(poId)
            val items = lines.map { line ->
                val factor = if (line.conversionFactor > 0.0) line.conversionFactor else 1.0
                val stockQty = UomConversionHelper.toStockQty(line.orderedQty, factor)
                PurchaseOrderItemEntity(
                    id = "poi_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    poId = poId,
                    productId = line.productId,
                    productName = line.productName,
                    variantId = line.variantId,
                    variantName = line.variantName,
                    orderedQty = line.orderedQty,
                    receivedQty = 0.0,
                    unitCost = line.unitCost,
                    batchNumber = line.batchNumber.trim(),
                    expiryDateMs = line.expiryDateMs,
                    uom = line.uom.trim().uppercase(),
                    conversionFactor = factor,
                    stockQty = stockQty
                )
            }
            db.purchaseOrderDao().insertItems(items)
            appendAudit(
                orgId, branchId, actor, "PO_UPDATED", "PURCHASE_ORDER", poId,
                "Updated ${existing.poNumber} (${lines.size} lines, total $total)", now
            )
            existing.copy(
                supplierId = supplier.id,
                supplierName = supplier.name,
                totalAmount = total,
                supplierInvoiceNo = supplierInvoiceNo.trim(),
                taxAmount = round2(taxAmount),
                discountAmount = round2(discountAmount),
                notes = notes.trim(),
                updatedAtMs = now
            )
        }
    }

    suspend fun submitDraftPurchaseOrder(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        poId: String
    ): Result<Unit> = runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.EDIT_CATALOG_AND_STOCK)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val po = db.purchaseOrderDao().getById(poId) ?: error("Purchase order not found.")
            ValidationGuards.requireSameOrg(po.orgId, orgId, "Purchase order")
            val items = db.purchaseOrderDao().getItems(poId)
            val checkOutcome = DocumentLifecycleController.validateSubmit(
                currentStatus = DocStatus.fromCode(po.docstatus),
                lineCount = items.size
            )
            if (checkOutcome is com.example.core.domain.ValidationOutcome.Block) {
                error(checkOutcome.errors.joinToString("\n"))
            }
            db.purchaseOrderDao().updateLifecycleStatus(poId, "ORDERED", DocStatus.SUBMITTED.code, now)
            appendAudit(orgId, branchId, actor, "PO_SUBMITTED", "PURCHASE_ORDER", poId, "Submitted ${po.poNumber}", now)
        }
    }

    suspend fun cancelPurchaseOrder(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        poId: String,
        reason: String = "Cancelled by user"
    ): Result<Unit> = runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.EDIT_CATALOG_AND_STOCK)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = db.purchaseOrderDao().getById(poId) ?: error("Purchase order not found.")
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Purchase order")
            val downstream = if (existing.status == "RECEIVED" || existing.status == "PARTIAL") {
                listOf("GRN received stock")
            } else emptyList()
            val cancelOutcome = DocumentLifecycleController.validateCancel(
                currentStatus = DocStatus.fromCode(existing.docstatus),
                reason = reason,
                downstreamLinks = downstream
            )
            if (cancelOutcome is com.example.core.domain.ValidationOutcome.Block) {
                error(cancelOutcome.errors.joinToString("\n"))
            }
            db.purchaseOrderDao().updateLifecycleStatus(poId, "CANCELLED", DocStatus.CANCELLED.code, now)
            appendAudit(
                orgId, branchId, actor, "PO_CANCELLED", "PURCHASE_ORDER", poId,
                "Cancelled ${existing.poNumber}: ${reason.trim().ifBlank { "Cancelled" }}", now
            )
        }
    }

    suspend fun amendPurchaseOrder(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        originalPoId: String
    ): Result<PurchaseOrderEntity> = runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.EDIT_CATALOG_AND_STOCK)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val original = db.purchaseOrderDao().getById(originalPoId) ?: error("Purchase order not found.")
            ValidationGuards.requireSameOrg(original.orgId, orgId, "Purchase order")
            val checkOutcome = DocumentLifecycleController.validateAmend(DocStatus.fromCode(original.docstatus))
            if (checkOutcome is com.example.core.domain.ValidationOutcome.Block) {
                error(checkOutcome.errors.joinToString("\n"))
            }
            val items = db.purchaseOrderDao().getItems(originalPoId)
            var ref = DocumentLifecycleController.buildAmendmentRef(original.id, original.poNumber, original.amendmentSeq)
            while (db.purchaseOrderDao().existsByPoNumber(orgId, ref.nextDocNumber) != null) {
                ref = DocumentLifecycleController.buildAmendmentRef(original.id, ref.nextDocNumber, ref.nextSeq)
            }
            val newPoId = "po_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val amended = original.copy(
                id = newPoId,
                poNumber = ref.nextDocNumber,
                status = "DRAFT",
                docstatus = DocStatus.DRAFT.code,
                amendedFrom = original.id,
                amendmentSeq = ref.nextSeq,
                paidAmount = 0.0,
                notes = original.notes.ifBlank { "Amended from ${original.poNumber}" },
                createdBy = actor.displayName,
                createdAtMs = now,
                updatedAtMs = now
            )
            db.purchaseOrderDao().insertPo(amended)
            val clonedItems = items.map { it.copy(id = "poi_${UUID.randomUUID().toString().replace("-", "").take(12)}", poId = newPoId, receivedQty = 0.0) }
            db.purchaseOrderDao().insertItems(clonedItems)
            appendAudit(
                orgId, branchId, actor, "PO_AMENDED", "PURCHASE_ORDER", newPoId,
                "Amended ${original.poNumber} -> ${amended.poNumber}", now
            )
            amended
        }
    }

    /**
     * Goods Receipt Note (GRN): atomically receives full or partial PO quantities into stock
     * (variant + parent), updates weighted-average purchase cost, batch/expiry, price history,
     * and supplier payable with due date based on supplier credit terms.
     */
    suspend fun receivePurchaseOrder(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        poId: String,
        receiptLines: List<GrnLineInput>? = null,
        supplierInvoiceNo: String = ""
    ): Result<Unit> = runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.EDIT_CATALOG_AND_STOCK)
        val now = System.currentTimeMillis()
        var receivedPoNo = ""
        db.withTransaction {
            val po = db.purchaseOrderDao().getById(poId) ?: error("Purchase order not found.")
            ValidationGuards.requireSameOrg(po.orgId, orgId, "Purchase order")
            receivedPoNo = po.poNumber
            check(po.status == "ORDERED" || po.status == "PARTIAL") { "PO is already ${po.status}." }
            val supplier = db.supplierDao().getById(po.supplierId)
            val items = db.purchaseOrderDao().getItems(poId)
            val productsById = if (items.isNotEmpty()) {
                db.productDao().getByIds(items.map { it.productId }.distinct()).associateBy { it.id }.toMutableMap()
            } else mutableMapOf()
            val variantIds = items.mapNotNull { it.variantId.takeIf { v -> v.isNotBlank() } }.distinct()
            val variantsById = if (variantIds.isNotEmpty()) {
                db.productVariantDao().getByIds(variantIds).associateBy { it.id }.toMutableMap()
            } else mutableMapOf()

            val receiptMap = receiptLines?.associateBy { it.itemId }
            val orderedSubtotal = items.sumOf { it.orderedQty * it.unitCost }
            val priorReceivedBasis = items.sumOf { it.receivedQty * it.unitCost }
            val poNetAdj = round2(po.taxAmount - po.discountAmount)
            var receivedOrderedBasis = 0.0
            var invoiceTotal = 0.0
            var receivedAny = false
            var allCompleted = true

            items.forEach { item ->
                val remaining = (item.orderedQty - item.receivedQty).coerceAtLeast(0.0)
                val requested = receiptMap?.get(item.id)
                val receiveQty = if (receiptMap == null) {
                    remaining
                } else {
                    val qty = requested?.receivedQty ?: 0.0
                    ValidationGuards.requireFiniteNonNegative(qty, "Received qty for ${item.productName}")
                    require(qty <= remaining + 0.0001) {
                        "Received qty ($qty) for ${item.productName} exceeds remaining ($remaining)."
                    }
                    qty
                }
                val newTotalReceived = WeightUnitHelper.round3(item.receivedQty + receiveQty)
                if (newTotalReceived + 0.0001 < item.orderedQty) {
                    allCompleted = false
                }
                if (receiveQty <= 0.0001) return@forEach
                receivedAny = true

                val effectiveUnitCost = (requested?.unitCost ?: item.unitCost).also {
                    ValidationGuards.requireFiniteNonNegative(it, "Unit cost for ${item.productName}")
                }
                val effectiveBatch = requested?.batchNumber?.trim().orEmpty().ifBlank { item.batchNumber }
                val effectiveExpiry = requested?.expiryDateMs?.takeIf { it > 0L } ?: item.expiryDateMs

                val product = productsById[item.productId] ?: error("Missing product ${item.productName}")
                val factor = if (item.conversionFactor > 0.0) item.conversionFactor else 1.0
                val stockDelta = UomConversionHelper.toStockQty(receiveQty, factor)
                val baseUnitCost = if (factor > 0.0) effectiveUnitCost / factor else effectiveUnitCost
                val unitNote = if (factor != 1.0 && item.uom.isNotBlank()) {
                    " (${UomConversionHelper.formatConversionHint(receiveQty, item.uom, factor, product.unit)})"
                } else ""
                val grnBatch = effectiveBatch.ifBlank { product.batchNumber }
                val grnExpiry = if (effectiveExpiry > 0L) effectiveExpiry else product.expiryDateMs

                val newProductBalance: Double
                val newPurchaseCost: Double
                if (item.variantId.isNotBlank()) {
                    val variant = variantsById[item.variantId]
                        ?: error("Missing variant ${item.variantName} for ${item.productName}")
                    val newVariantCost = computeWeightedAverageCost(variant.stockQty, variant.purchasePrice, stockDelta, baseUnitCost)
                    val newVariantQty = WeightUnitHelper.round3(variant.stockQty + stockDelta)
                    db.productVariantDao().updateStockAndCost(variant.id, newVariantQty, newVariantCost, now)
                    variantsById[variant.id] = variant.copy(stockQty = newVariantQty, purchasePrice = newVariantCost)
                    newProductBalance = db.productVariantDao().sumActiveStock(product.id)
                    newPurchaseCost = computeWeightedAverageCost(product.stockQty, product.purchasePrice, stockDelta, baseUnitCost)
                    db.productDao().updateStockCostBatchExpiry(product.id, newProductBalance, newPurchaseCost, grnBatch, grnExpiry, now)
                    productsById[product.id] = product.copy(
                        stockQty = newProductBalance,
                        purchasePrice = newPurchaseCost,
                        batchNumber = grnBatch,
                        expiryDateMs = grnExpiry
                    )
                    db.stockMovementDao().append(
                        StockMovementEntity(
                            id = "mv_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                            idempotencyKey = "grn_${poId}_${item.id}_${now}_${UUID.randomUUID().toString().take(6)}",
                            orgId = orgId,
                            branchId = branchId,
                            productId = product.id,
                            productName = product.name,
                            variantId = variant.id,
                            variantName = variant.variantName,
                            batchNumber = grnBatch,
                            refType = "PURCHASE_GRN",
                            refId = po.poNumber,
                            qtyDelta = stockDelta,
                            balanceAfter = newVariantQty,
                            unitCost = baseUnitCost,
                            note = "Received against ${po.poNumber} (${variant.variantName})$unitNote from ${po.supplierName}",
                            employeeId = actor.id,
                            employeeName = actor.displayName,
                            createdAtMs = now
                        )
                    )
                } else {
                    newPurchaseCost = computeWeightedAverageCost(product.stockQty, product.purchasePrice, stockDelta, baseUnitCost)
                    newProductBalance = WeightUnitHelper.round3(product.stockQty + stockDelta)
                    db.productDao().updateStockCostBatchExpiry(product.id, newProductBalance, newPurchaseCost, grnBatch, grnExpiry, now)
                    productsById[product.id] = product.copy(
                        stockQty = newProductBalance,
                        purchasePrice = newPurchaseCost,
                        batchNumber = grnBatch,
                        expiryDateMs = grnExpiry
                    )
                    db.stockMovementDao().append(
                        StockMovementEntity(
                            id = "mv_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                            idempotencyKey = "grn_${poId}_${item.id}_${now}_${UUID.randomUUID().toString().take(6)}",
                            orgId = orgId,
                            branchId = branchId,
                            productId = product.id,
                            productName = product.name,
                            batchNumber = grnBatch,
                            refType = "PURCHASE_GRN",
                            refId = po.poNumber,
                            qtyDelta = stockDelta,
                            balanceAfter = newProductBalance,
                            unitCost = baseUnitCost,
                            note = "Received against ${po.poNumber}$unitNote from ${po.supplierName}",
                            employeeId = actor.id,
                            employeeName = actor.displayName,
                            createdAtMs = now
                        )
                    )
                }

                if (kotlin.math.abs(product.purchasePrice - newPurchaseCost) > 0.009) {
                    db.productDao().insertPriceHistory(
                        PriceHistoryEntity(
                            id = "ph_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                            orgId = orgId,
                            productId = product.id,
                            oldPurchasePrice = product.purchasePrice,
                            newPurchasePrice = newPurchaseCost,
                            oldSellingPrice = product.sellingPrice,
                            newSellingPrice = product.sellingPrice,
                            changedBy = "${actor.displayName} (GRN ${po.poNumber})",
                            createdAtMs = now
                        )
                    )
                }

                db.purchaseOrderDao().updateItemReceipt(item.id, newTotalReceived, effectiveUnitCost, effectiveBatch, effectiveExpiry)
                receivedOrderedBasis += receiveQty * item.unitCost
                invoiceTotal = round2(invoiceTotal + receiveQty * effectiveUnitCost)
            }

            require(receivedAny) { "Enter received quantity for at least one line." }
            val cleanInvNo = supplierInvoiceNo.trim().ifBlank { po.supplierInvoiceNo }
            if (cleanInvNo != po.supplierInvoiceNo && cleanInvNo.isNotBlank()) {
                db.purchaseOrderDao().updateSupplierInvoiceNo(poId, cleanInvNo, now)
            }
            val nextStatus = if (allCompleted) "RECEIVED" else "PARTIAL"
            db.purchaseOrderDao().updateLifecycleStatus(poId, nextStatus, DocStatus.SUBMITTED.code, now)

            if (poNetAdj != 0.0 && orderedSubtotal > 0.0001) {
                val priorShare = round2(poNetAdj * (priorReceivedBasis / orderedSubtotal).coerceIn(0.0, 1.0))
                val cumulativeShare = if (allCompleted) {
                    poNetAdj
                } else {
                    round2(poNetAdj * ((priorReceivedBasis + receivedOrderedBasis) / orderedSubtotal).coerceIn(0.0, 1.0))
                }
                val thisGrnAdj = round2(cumulativeShare - priorShare)
                invoiceTotal = round2((invoiceTotal + thisGrnAdj).coerceAtLeast(0.0))
            } else {
                invoiceTotal = round2(invoiceTotal)
            }
            if (invoiceTotal > 0.0) {
                val dueDays = (supplier?.creditTermsDays ?: 0).coerceAtLeast(0)
                val dueDateMs = if (dueDays > 0) now + dueDays.toLong() * 86_400_000L else now
                db.supplierDao().appendLedger(
                    SupplierLedgerEntity(
                        id = "sl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        idempotencyKey = "po_inv_${poId}_${if (allCompleted && receiptMap == null) "full" else now}",
                        orgId = orgId,
                        branchId = branchId,
                        supplierId = po.supplierId,
                        entryType = "PURCHASE_INVOICE",
                        refId = po.poNumber,
                        poNumber = po.poNumber,
                        referenceNo = cleanInvNo,
                        debit = invoiceTotal,
                        credit = 0.0,
                        dueDateMs = dueDateMs,
                        note = "${if (nextStatus == "PARTIAL") "Partial GRN" else "GRN"} received for ${po.poNumber}${if (cleanInvNo.isNotBlank()) " (Bill: $cleanInvNo)" else ""}",
                        attachmentLabel = "PO Bill ${po.poNumber}",
                        employeeName = actor.displayName,
                        createdAtMs = now
                    )
                )
            }
            appendAudit(orgId, branchId, actor, "GRN_RECEIVED", "PURCHASE_ORDER", poId, "$nextStatus ${po.poNumber} (invoice $invoiceTotal)", now)
        }
        if (receivedPoNo.isNotBlank()) {
            eventBus?.emit(
                com.example.core.domain.DomainEvent.PoReceived(
                    orgId = orgId,
                    poId = poId,
                    poNumber = receivedPoNo
                )
            )
        }
    }

    suspend fun recordSupplierPayment(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        supplier: SupplierEntity,
        amount: Double,
        paymentMode: String,
        note: String,
        attachmentPath: String = "",
        attachmentLabel: String = "",
        createdAtMs: Long = System.currentTimeMillis(),
        refNo: String = "",
        entryType: String = "PAYMENT",
        poNumber: String = ""
    ): Result<Unit> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        ValidationGuards.requireSameOrg(supplier.orgId, orgId, "Supplier")
        ValidationGuards.requireFinitePositive(amount, "Payment amount")
        db.withTransaction {
            val id = "sl_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val cleanPoNumber = poNumber.trim()
            val cleanRef = refNo.trim()
            var linkedPoNumber = cleanPoNumber
            // Allocate payment against specified PO, or FIFO across open unpaid POs for this supplier.
            var remainingToAllocate = round2(amount)
            if (cleanPoNumber.isNotBlank()) {
                val po = db.purchaseOrderDao().getByPoNumber(orgId, cleanPoNumber)
                if (po != null && po.supplierId == supplier.id) {
                    val unpaid = (po.totalAmount - po.paidAmount).coerceAtLeast(0.0)
                    val apply = minOf(remainingToAllocate, unpaid)
                    if (apply > 0.005) {
                        db.purchaseOrderDao().addPaidAmount(po.id, round2(apply), createdAtMs)
                    }
                }
            } else if (entryType == "PAYMENT") {
                val unpaidPos = db.purchaseOrderDao().getUnpaidPosForSupplierAsc(orgId, supplier.id)
                for (po in unpaidPos) {
                    if (remainingToAllocate <= 0.005) break
                    val unpaid = (po.totalAmount - po.paidAmount).coerceAtLeast(0.0)
                    val apply = minOf(remainingToAllocate, unpaid)
                    if (apply > 0.005) {
                        db.purchaseOrderDao().addPaidAmount(po.id, round2(apply), createdAtMs)
                        if (linkedPoNumber.isBlank()) linkedPoNumber = po.poNumber
                        remainingToAllocate = round2(remainingToAllocate - apply)
                    }
                }
            }
            db.supplierDao().appendLedger(
                SupplierLedgerEntity(
                    id = id,
                    idempotencyKey = "sup_pay_${supplier.id}_${UUID.randomUUID().toString().take(8)}",
                    orgId = orgId,
                    branchId = branchId,
                    supplierId = supplier.id,
                    entryType = entryType,
                    refId = cleanRef.ifBlank { linkedPoNumber.ifBlank { id } },
                    poNumber = linkedPoNumber,
                    referenceNo = cleanRef,
                    debit = 0.0,
                    credit = round2(amount),
                    paymentMode = paymentMode.uppercase(),
                    note = note.trim().ifBlank { "Payment via $paymentMode" },
                    attachmentPath = attachmentPath,
                    attachmentLabel = attachmentLabel.ifBlank { if (attachmentPath.isNotBlank()) "Payment slip" else "" },
                    employeeName = actor.displayName,
                    createdAtMs = createdAtMs
                )
            )
            appendAudit(orgId, branchId, actor, "SUPPLIER_PAYMENT", "SUPPLIER", supplier.id, "Paid $amount to ${supplier.name} via $paymentMode", createdAtMs)
        }
    }

    suspend fun recordPurchaseReturn(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        supplier: SupplierEntity,
        lines: List<PurchaseReturnLineInput>,
        reason: String,
        poNumber: String = "",
        refNo: String = ""
    ): Result<Double> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        ValidationGuards.requireSameOrg(supplier.orgId, orgId, "Supplier")
        require(lines.isNotEmpty()) { "Select at least one item to return to supplier." }
        require(reason.trim().length >= 2) { "Enter a reason for the purchase return." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            var returnTotal = 0.0
            val cleanRef = refNo.trim().ifBlank { "PRET-${now.toString().takeLast(6)}" }
            for (line in lines) {
                ValidationGuards.requireFinitePositive(line.qty, "Return qty")
                ValidationGuards.requireFiniteNonNegative(line.unitCost, "Return unit cost")
                val product = db.productDao().getById(line.productId) ?: error("Product not found.")
                ValidationGuards.requireSameOrg(product.orgId, orgId, "Product")
                if (line.variantId.isNotBlank()) {
                    val variant = db.productVariantDao().getById(line.variantId) ?: error("Variant not found.")
                    require(variant.stockQty + 0.0001 >= line.qty) {
                        "Return qty (${line.qty}) exceeds available stock (${variant.stockQty}) for ${product.name} (${variant.variantName})."
                    }
                    val newVariantQty = WeightUnitHelper.round3((variant.stockQty - line.qty).coerceAtLeast(0.0))
                    db.productVariantDao().updateStockQty(variant.id, newVariantQty, now)
                    val newParentQty = db.productVariantDao().sumActiveStock(product.id)
                    db.productDao().updateStockQty(product.id, newParentQty, now)
                    db.stockMovementDao().append(
                        StockMovementEntity(
                            id = "mv_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                            idempotencyKey = "pret_${supplier.id}_${variant.id}_${now}_${UUID.randomUUID().toString().take(6)}",
                            orgId = orgId,
                            branchId = branchId,
                            productId = product.id,
                            productName = product.name,
                            variantId = variant.id,
                            variantName = variant.variantName,
                            batchNumber = line.batchNumber.ifBlank { product.batchNumber },
                            refType = "PURCHASE_RETURN",
                            refId = cleanRef,
                            qtyDelta = -line.qty,
                            balanceAfter = newVariantQty,
                            unitCost = line.unitCost,
                            note = "Returned to ${supplier.name}: ${reason.trim()}",
                            employeeId = actor.id,
                            employeeName = actor.displayName,
                            createdAtMs = now
                        )
                    )
                } else {
                    require(product.stockQty + 0.0001 >= line.qty) {
                        "Return qty (${line.qty}) exceeds available stock (${product.stockQty}) for ${product.name}."
                    }
                    val newQty = WeightUnitHelper.round3((product.stockQty - line.qty).coerceAtLeast(0.0))
                    db.productDao().updateStockQty(product.id, newQty, now)
                    db.stockMovementDao().append(
                        StockMovementEntity(
                            id = "mv_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                            idempotencyKey = "pret_${supplier.id}_${product.id}_${now}_${UUID.randomUUID().toString().take(6)}",
                            orgId = orgId,
                            branchId = branchId,
                            productId = product.id,
                            productName = product.name,
                            batchNumber = line.batchNumber.ifBlank { product.batchNumber },
                            refType = "PURCHASE_RETURN",
                            refId = cleanRef,
                            qtyDelta = -line.qty,
                            balanceAfter = newQty,
                            unitCost = line.unitCost,
                            note = "Returned to ${supplier.name}: ${reason.trim()}",
                            employeeId = actor.id,
                            employeeName = actor.displayName,
                            createdAtMs = now
                        )
                    )
                }
                returnTotal = round2(returnTotal + line.qty * line.unitCost)
            }
            if (returnTotal > 0.0) {
                db.supplierDao().appendLedger(
                    SupplierLedgerEntity(
                        id = "sl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        idempotencyKey = "sup_pret_${supplier.id}_${now}_${UUID.randomUUID().toString().take(6)}",
                        orgId = orgId,
                        branchId = branchId,
                        supplierId = supplier.id,
                        entryType = "PURCHASE_RETURN",
                        refId = cleanRef,
                        poNumber = poNumber.trim(),
                        referenceNo = cleanRef,
                        debit = 0.0,
                        credit = returnTotal,
                        paymentMode = "DEBIT_NOTE",
                        note = "Debit note / return: ${reason.trim()}",
                        employeeName = actor.displayName,
                        createdAtMs = now
                    )
                )
            }
            appendAudit(orgId, branchId, actor, "PURCHASE_RETURN", "SUPPLIER", supplier.id, "Returned $returnTotal to ${supplier.name}: ${reason.trim()}", now)
            returnTotal
        }
    }

    suspend fun reverseSupplierLedgerEntry(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        originalEntryId: String,
        reason: String
    ): Result<Double> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        require(reason.trim().length >= 3) { "Enter a reason to reverse this entry." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val orig = db.supplierDao().getLedgerById(originalEntryId) ?: error("Supplier ledger entry not found.")
            ValidationGuards.requireSameOrg(orig.orgId, orgId, "Supplier ledger entry")
            check(orig.entryType != "REVERSAL") { "Cannot reverse a reversal entry." }
            val idemKey = "srev_${orig.id}"
            check(!db.supplierDao().existsLedgerByIdempotencyKey(idemKey)) {
                "This ledger entry has already been reversed."
            }
            db.supplierDao().appendLedger(
                SupplierLedgerEntity(
                    id = "sl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    idempotencyKey = idemKey,
                    orgId = orgId,
                    branchId = branchId,
                    supplierId = orig.supplierId,
                    entryType = "REVERSAL",
                    refId = orig.id,
                    poNumber = orig.poNumber,
                    referenceNo = orig.referenceNo,
                    debit = orig.credit,
                    credit = orig.debit,
                    paymentMode = orig.paymentMode,
                    dueDateMs = 0L,
                    note = "Reversal of ${orig.entryType}: ${reason.trim()}",
                    employeeName = actor.displayName,
                    createdAtMs = now
                )
            )
            if (orig.entryType == "PAYMENT") {
                var remainingToReverse = round2(orig.credit)
                val handledPoIds = HashSet<String>()
                if (orig.poNumber.isNotBlank()) {
                    val primaryPo = db.purchaseOrderDao().getByPoNumber(orgId, orig.poNumber)
                    if (primaryPo != null && primaryPo.supplierId == orig.supplierId && primaryPo.paidAmount > 0.0) {
                        val deduct = minOf(remainingToReverse, primaryPo.paidAmount)
                        if (deduct > 0.005) {
                            db.purchaseOrderDao().addPaidAmount(primaryPo.id, -round2(deduct), now)
                            handledPoIds.add(primaryPo.id)
                            remainingToReverse = round2(remainingToReverse - deduct)
                        }
                    }
                }
                if (remainingToReverse > 0.005) {
                    val otherPaidPos = db.purchaseOrderDao().getPaidPosForSupplierDesc(orgId, orig.supplierId)
                    for (po in otherPaidPos) {
                        if (remainingToReverse <= 0.005) break
                        if (po.id in handledPoIds) continue
                        val deduct = minOf(remainingToReverse, po.paidAmount)
                        if (deduct > 0.005) {
                            db.purchaseOrderDao().addPaidAmount(po.id, -round2(deduct), now)
                            remainingToReverse = round2(remainingToReverse - deduct)
                        }
                    }
                }
            }
            val newBal = db.supplierDao().getSupplierBalance(orgId, orig.supplierId)
            appendAudit(orgId, branchId, actor, "SUPPLIER_LEDGER_REVERSAL", "SUPPLIER", orig.supplierId, "Reversed ${orig.entryType} (${orig.id}): ${reason.trim()}", now)
            newBal
        }
    }

    suspend fun recordSupplierDebit(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        supplier: SupplierEntity,
        amount: Double,
        entryType: String = "MANUAL_BILL",
        refNo: String = "",
        paymentMode: String = "CREDIT",
        note: String = "",
        attachmentPath: String = "",
        attachmentLabel: String = "",
        createdAtMs: Long = System.currentTimeMillis()
    ): Result<Unit> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        ValidationGuards.requireSameOrg(supplier.orgId, orgId, "Supplier")
        ValidationGuards.requireFinitePositive(amount, "Debit amount")
        db.withTransaction {
            val id = "sl_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val cleanRef = refNo.trim()
            val dueDays = supplier.creditTermsDays.coerceAtLeast(0)
            val dueDateMs = if (dueDays > 0) createdAtMs + dueDays.toLong() * 86_400_000L else 0L
            db.supplierDao().appendLedger(
                SupplierLedgerEntity(
                    id = id,
                    idempotencyKey = "sup_dr_${supplier.id}_${UUID.randomUUID().toString().take(8)}",
                    orgId = orgId,
                    branchId = branchId,
                    supplierId = supplier.id,
                    entryType = entryType,
                    refId = cleanRef.ifBlank { id },
                    referenceNo = cleanRef,
                    debit = amount,
                    credit = 0.0,
                    paymentMode = paymentMode,
                    dueDateMs = dueDateMs,
                    note = note.trim().ifBlank { if (cleanRef.isNotBlank()) "Bill $cleanRef" else "Manual bill entry" },
                    attachmentPath = attachmentPath,
                    attachmentLabel = attachmentLabel.ifBlank {
                        when {
                            attachmentPath.isNotBlank() -> "Supplier bill"
                            cleanRef.isNotBlank() -> "Bill $cleanRef"
                            else -> ""
                        }
                    },
                    employeeName = actor.displayName,
                    createdAtMs = createdAtMs
                )
            )
            appendAudit(orgId, branchId, actor, "SUPPLIER_DEBIT", "SUPPLIER", supplier.id, "Added $entryType $amount for ${supplier.name} (ref=$cleanRef)", createdAtMs)
        }
    }

    suspend fun loadPoDetailForLedger(
        orgId: String,
        refId: String
    ): Pair<PurchaseOrderEntity, List<PurchaseOrderItemEntity>>? {
        if (refId.isBlank()) return null
        val po = db.purchaseOrderDao().getByPoNumber(orgId, refId)
            ?: db.purchaseOrderDao().getById(refId)?.takeIf { it.orgId == orgId }
            ?: return null
        return po to db.purchaseOrderDao().getItems(po.id)
    }

    suspend fun exportProductsCsv(orgId: String): String {
        val products = db.productDao().getAllActive(orgId)
        val sb = StringBuilder()
        sb.appendLine("name,sku,barcode,category,brand,purchasePrice,sellingPrice,mrp,taxRate,hsn,unit,minStock,stockQty,wholesalePrice,tags,batchNumber,expiryDateMs,supplierId")
        products.forEach { p ->
            sb.appendLine(
                listOf(
                    csvEsc(p.name), csvEsc(p.sku), csvEsc(p.barcode),
                    csvEsc(p.categoryName), csvEsc(p.brandName),
                    p.purchasePrice, p.sellingPrice, p.mrp, p.taxRatePercent,
                    csvEsc(p.hsnCode), csvEsc(p.unit), p.minStock, p.stockQty,
                    p.wholesalePrice, csvEsc(p.tags), csvEsc(p.batchNumber), p.expiryDateMs, csvEsc(p.supplierId)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    suspend fun importProductsCsv(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        csvContent: String
    ): Result<Int> = importProductsCsvDetailed(orgId, branchId, actor, csvContent).map { it.imported }

    suspend fun importProductsCsvDetailed(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        csvContent: String
    ): Result<CsvImportResult> = runGuarded {
        requirePermission(actor, Permission.EDIT_CATALOG_AND_STOCK)
        val lines = csvContent.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        require(lines.size >= 2) { "CSV must include a header row and at least one product row." }
        var imported = 0
        var skipped = 0
        val reasons = mutableListOf<String>()
        lines.drop(1).forEachIndexed { idx, line ->
            val rowNum = idx + 2
            val cols = parseCsvLine(line)
            if (cols.size < 7) {
                skipped++; reasons += "Row $rowNum: fewer than 7 columns"; return@forEachIndexed
            }
            val name = cols[0].trim()
            val sku = cols[1].trim().uppercase()
            if (name.length < 2 || sku.length < 2) {
                skipped++; reasons += "Row $rowNum: invalid name or SKU"; return@forEachIndexed
            }
            val existing = db.productDao().findBySkuAnyStatus(orgId, sku)
            if (existing != null) {
                skipped++; reasons += "Row $rowNum: SKU '$sku' already exists"; return@forEachIndexed
            }
            val purchasePrice = parseCsvNonNegative(cols.getOrNull(5), 0.0) ?: run {
                skipped++; reasons += "Row $rowNum: invalid purchase price"; return@forEachIndexed
            }
            val sellingPrice = parseCsvNonNegative(cols.getOrNull(6), 0.0) ?: run {
                skipped++; reasons += "Row $rowNum: invalid selling price"; return@forEachIndexed
            }
            val mrp = parseCsvNonNegative(cols.getOrNull(7), sellingPrice) ?: run {
                skipped++; reasons += "Row $rowNum: invalid MRP"; return@forEachIndexed
            }
            val taxRate = parseCsvNonNegative(cols.getOrNull(8), 0.0)?.takeIf { it <= 100.0 } ?: run {
                skipped++; reasons += "Row $rowNum: invalid tax rate"; return@forEachIndexed
            }
            val minStock = parseCsvNonNegative(cols.getOrNull(11), 5.0) ?: run {
                skipped++; reasons += "Row $rowNum: invalid min stock"; return@forEachIndexed
            }
            val openingStock = parseCsvNonNegative(cols.getOrNull(12), 0.0) ?: run {
                skipped++; reasons += "Row $rowNum: invalid opening stock"; return@forEachIndexed
            }
            val wholesalePrice = parseCsvNonNegative(cols.getOrNull(13), 0.0) ?: 0.0
            val tags = cols.getOrNull(14).orEmpty()
            val batchNumber = cols.getOrNull(15).orEmpty()
            val expiryDateMs = cols.getOrNull(16)?.trim()?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val supplierId = cols.getOrNull(17).orEmpty()
            val input = ProductInput(
                name = name,
                sku = sku,
                barcode = cols.getOrNull(2).orEmpty().ifBlank { sku },
                imageUri = "",
                categoryName = cols.getOrNull(3).orEmpty().ifBlank { "General" },
                brandName = cols.getOrNull(4).orEmpty(),
                supplierId = supplierId,
                description = "",
                purchasePrice = purchasePrice,
                sellingPrice = sellingPrice,
                wholesalePrice = wholesalePrice,
                mrp = if (mrp > 0.0 && mrp < sellingPrice) sellingPrice else mrp,
                taxRatePercent = taxRate,
                hsnCode = cols.getOrNull(9).orEmpty(),
                unit = cols.getOrNull(10).orEmpty().ifBlank { "PCS" },
                minStock = minStock,
                maxStock = 500.0,
                openingStock = openingStock,
                batchNumber = batchNumber,
                expiryDateMs = expiryDateMs,
                serialNumber = "",
                variantSummary = "",
                tags = tags
            )
            val saveRes = saveProduct(orgId, branchId, actor, input)
            if (saveRes.isSuccess) {
                imported++
            } else {
                skipped++
                reasons += "Row $rowNum ($sku): ${saveRes.exceptionOrNull()?.message ?: "failed"}"
            }
        }
        CsvImportResult(imported = imported, skipped = skipped, reasons = reasons.take(10))
    }

    private suspend fun appendAudit(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        action: String,
        entityType: String,
        entityId: String,
        details: String,
        now: Long
    ) {
        val org = db.organisationDao().getById(orgId)
        val syncState = if (org == null || isLocalOnlyOwner(org.ownerUid)) "LOCAL" else "QUEUED"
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
                syncState = syncState,
                createdAtMs = now
            )
        )
    }

    private fun requirePermission(actor: EmployeeEntity, perm: Permission) {
        val role = EmployeeRole.fromRaw(actor.role)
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

    private fun csvEsc(raw: String): String =
        if (raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')) "\"${raw.replace("\"", "\"\"")}\"" else raw

    private fun parseCsvNonNegative(raw: String?, defaultVal: Double): Double? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return defaultVal
        val parsed = trimmed.toDoubleOrNull() ?: return null
        return if (parsed.isFinite() && parsed >= 0.0) parsed else null
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    cur.append('"'); i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(cur.toString()); cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }
}
