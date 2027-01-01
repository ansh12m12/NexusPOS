package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class SupplierBalanceSummary(
    @ColumnInfo(name = "supplier_id") val supplierId: String,
    val balance: Double
)

data class InventoryValuationSummary(
    @ColumnInfo(name = "total_value") val totalValue: Double,
    @ColumnInfo(name = "product_count") val productCount: Int,
    @ColumnInfo(name = "low_stock_count") val lowStockCount: Int,
    @ColumnInfo(name = "out_of_stock_count") val outOfStockCount: Int,
    @ColumnInfo(name = "oversold_count") val oversoldCount: Int = 0
)

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE org_id = :orgId AND status = 'ACTIVE' ORDER BY name ASC")
    fun observeActive(orgId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE org_id = :orgId AND status = 'ACTIVE' AND stock_qty <= min_stock ORDER BY stock_qty ASC")
    fun observeLowStock(orgId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE org_id = :orgId AND status = 'ACTIVE' AND expiry_date_ms > 0 AND expiry_date_ms <= :thresholdMs ORDER BY expiry_date_ms ASC")
    fun observeExpiringBefore(orgId: String, thresholdMs: Long): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getById(productId: String): ProductEntity?

    @Query("SELECT * FROM products WHERE id IN (:productIds)")
    suspend fun getByIds(productIds: List<String>): List<ProductEntity>

    @Query("SELECT * FROM products WHERE org_id = :orgId AND (barcode = :code OR sku = :code) AND status = 'ACTIVE' LIMIT 1")
    suspend fun findByBarcodeOrSku(orgId: String, code: String): ProductEntity?

    @Query("SELECT * FROM products WHERE org_id = :orgId AND UPPER(sku) = UPPER(:sku) AND id != :excludeId LIMIT 1")
    suspend fun findBySkuAnyStatus(orgId: String, sku: String, excludeId: String = ""): ProductEntity?

    @Query("SELECT * FROM products WHERE org_id = :orgId AND barcode != '' AND UPPER(barcode) = UPPER(:barcode) AND status = 'ACTIVE' AND id != :excludeId LIMIT 1")
    suspend fun findByBarcodeActive(orgId: String, barcode: String, excludeId: String = ""): ProductEntity?

    @Query("SELECT * FROM products WHERE org_id = :orgId AND status = 'ACTIVE' ORDER BY name ASC")
    suspend fun getAllActive(orgId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE org_id = :orgId ORDER BY updated_at_ms ASC")
    suspend fun getAllForSync(orgId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE org_id = :orgId AND updated_at_ms >= :sinceMs ORDER BY updated_at_ms ASC")
    suspend fun getChangedSince(orgId: String, sinceMs: Long): List<ProductEntity>

    @Query("SELECT COUNT(*) FROM products WHERE org_id = :orgId")
    suspend fun countByOrg(orgId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFromSync(product: ProductEntity)

    @Query("""
        SELECT COALESCE(SUM(CASE WHEN stock_qty > 0 THEN stock_qty * purchase_price ELSE 0.0 END), 0.0) AS total_value,
               COUNT(*) AS product_count,
               COALESCE(SUM(CASE WHEN stock_qty > 0 AND stock_qty <= min_stock THEN 1 ELSE 0 END), 0) AS low_stock_count,
               COALESCE(SUM(CASE WHEN stock_qty <= 0 THEN 1 ELSE 0 END), 0) AS out_of_stock_count,
               COALESCE(SUM(CASE WHEN stock_qty < 0 THEN 1 ELSE 0 END), 0) AS oversold_count
        FROM products
        WHERE org_id = :orgId AND status = 'ACTIVE'
    """)
    fun observeValuation(orgId: String): Flow<InventoryValuationSummary>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(product: ProductEntity)

    @Update
    suspend fun update(product: ProductEntity)

    @Query("UPDATE products SET stock_qty = :newQty, updated_at_ms = :updatedAtMs WHERE id = :productId")
    suspend fun updateStockQty(productId: String, newQty: Double, updatedAtMs: Long)

    @Query("UPDATE products SET status = 'ARCHIVED', updated_at_ms = :updatedAtMs WHERE id = :productId")
    suspend fun archive(productId: String, updatedAtMs: Long)

    @Query("SELECT DISTINCT category_name FROM products WHERE org_id = :orgId AND status = 'ACTIVE' ORDER BY category_name ASC")
    fun observeCategories(orgId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBrand(brand: BrandEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPriceHistory(entry: PriceHistoryEntity)

    @Query("SELECT * FROM price_history WHERE product_id = :productId ORDER BY created_at_ms DESC")
    fun observePriceHistory(productId: String): Flow<List<PriceHistoryEntity>>

    @Query("UPDATE products SET stock_qty = :newQty, has_variants = :hasVariants, variant_summary = :variantSummary, updated_at_ms = :updatedAtMs WHERE id = :productId")
    suspend fun updateVariantSync(productId: String, newQty: Double, hasVariants: Boolean, variantSummary: String, updatedAtMs: Long)

    @Query("UPDATE products SET stock_qty = :newQty, purchase_price = :purchasePrice, batch_number = :batchNumber, expiry_date_ms = :expiryDateMs, updated_at_ms = :updatedAtMs WHERE id = :productId")
    suspend fun updateStockCostBatchExpiry(
        productId: String,
        newQty: Double,
        purchasePrice: Double,
        batchNumber: String,
        expiryDateMs: Long,
        updatedAtMs: Long
    )

    @Query("UPDATE products SET purchase_price = :purchasePrice, batch_number = :batchNumber, expiry_date_ms = :expiryDateMs, updated_at_ms = :updatedAtMs WHERE id = :productId")
    suspend fun updateCostBatchExpiry(
        productId: String,
        purchasePrice: Double,
        batchNumber: String,
        expiryDateMs: Long,
        updatedAtMs: Long
    )
}

@Dao
interface ProductVariantDao {
    @Query("SELECT * FROM product_variants WHERE org_id = :orgId AND active = 1 ORDER BY product_id ASC, sort_order ASC, variant_name ASC")
    fun observeActiveByOrg(orgId: String): Flow<List<ProductVariantEntity>>

    @Query("SELECT * FROM product_variants WHERE product_id = :productId AND active = 1 ORDER BY sort_order ASC, variant_name ASC")
    fun observeActiveForProduct(productId: String): Flow<List<ProductVariantEntity>>

    @Query("SELECT * FROM product_variants WHERE product_id = :productId AND active = 1 ORDER BY sort_order ASC, variant_name ASC")
    suspend fun getActiveForProduct(productId: String): List<ProductVariantEntity>

    @Query("SELECT * FROM product_variants WHERE id = :variantId LIMIT 1")
    suspend fun getById(variantId: String): ProductVariantEntity?

    @Query("SELECT * FROM product_variants WHERE id IN (:variantIds)")
    suspend fun getByIds(variantIds: List<String>): List<ProductVariantEntity>

    @Query("SELECT * FROM product_variants WHERE org_id = :orgId AND active = 1 AND ((barcode != '' AND UPPER(barcode) = UPPER(:code)) OR (sku != '' AND UPPER(sku) = UPPER(:code))) LIMIT 1")
    suspend fun findByBarcodeOrSku(orgId: String, code: String): ProductVariantEntity?

    @Query("SELECT COALESCE(SUM(stock_qty), 0.0) FROM product_variants WHERE product_id = :productId AND active = 1")
    suspend fun sumActiveStock(productId: String): Double

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(variant: ProductVariantEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(variants: List<ProductVariantEntity>)

    @Query("UPDATE product_variants SET stock_qty = :newQty, updated_at_ms = :updatedAtMs WHERE id = :variantId")
    suspend fun updateStockQty(variantId: String, newQty: Double, updatedAtMs: Long)

    @Query("UPDATE product_variants SET stock_qty = :newQty, purchase_price = :purchasePrice, updated_at_ms = :updatedAtMs WHERE id = :variantId")
    suspend fun updateStockAndCost(variantId: String, newQty: Double, purchasePrice: Double, updatedAtMs: Long)

    @Query("UPDATE product_variants SET active = 0, updated_at_ms = :updatedAtMs WHERE id = :variantId")
    suspend fun deactivate(variantId: String, updatedAtMs: Long)

    @Query("DELETE FROM product_variants WHERE product_id = :productId")
    suspend fun deleteForProduct(productId: String)
}

@Dao
interface StockMovementDao {
    @Query("SELECT * FROM stock_movements WHERE org_id = :orgId ORDER BY created_at_ms DESC LIMIT :limit")
    fun observeRecent(orgId: String, limit: Int = 250): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE product_id = :productId ORDER BY created_at_ms DESC")
    fun observeByProduct(productId: String): Flow<List<StockMovementEntity>>

    @Query("SELECT COALESCE(SUM(qty_delta), 0.0) FROM stock_movements WHERE product_id = :productId")
    suspend fun sumMovementsForProduct(productId: String): Double

    @Query("SELECT COUNT(*) FROM stock_movements WHERE product_id = :productId")
    suspend fun countForProduct(productId: String): Int

    @Query("SELECT * FROM stock_movements WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    suspend fun getAllForSync(orgId: String): List<StockMovementEntity>

    @Query("SELECT * FROM stock_movements WHERE org_id = :orgId AND created_at_ms >= :sinceMs ORDER BY created_at_ms ASC")
    suspend fun getChangedSince(orgId: String, sinceMs: Long): List<StockMovementEntity>

    @Query("SELECT COUNT(*) FROM stock_movements WHERE org_id = :orgId")
    suspend fun countByOrg(orgId: String): Int

    @Query("SELECT * FROM stock_movements WHERE org_id = :orgId AND ref_id = :refId ORDER BY created_at_ms ASC")
    suspend fun getByRefId(orgId: String, refId: String): List<StockMovementEntity>

    @Query("SELECT * FROM stock_movements WHERE org_id = :orgId AND product_id = :productId ORDER BY created_at_ms DESC LIMIT :limit")
    suspend fun getRecentForProduct(orgId: String, productId: String, limit: Int): List<StockMovementEntity>

    @Query("SELECT * FROM stock_movements WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): StockMovementEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM stock_movements WHERE id = :id OR idempotency_key = :idempotencyKey)")
    suspend fun existsByIdOrKey(id: String, idempotencyKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(movement: StockMovementEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun append(movement: StockMovementEntity)
}

@Dao
interface SupplierDao {
    @Query("SELECT * FROM suppliers WHERE org_id = :orgId AND status = 'ACTIVE' ORDER BY name ASC")
    fun observeActive(orgId: String): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE org_id = :orgId AND status = 'ACTIVE' ORDER BY name ASC")
    suspend fun getAllActive(orgId: String): List<SupplierEntity>

    @Query("SELECT * FROM suppliers WHERE org_id = :orgId ORDER BY name ASC")
    suspend fun getAllByOrg(orgId: String): List<SupplierEntity>

    @Query("SELECT * FROM suppliers WHERE org_id = :orgId ORDER BY status ASC, name ASC")
    fun observeAllByOrg(orgId: String): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE id = :supplierId LIMIT 1")
    suspend fun getById(supplierId: String): SupplierEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(supplier: SupplierEntity)

    @Query("UPDATE suppliers SET status = 'ARCHIVED', updated_at_ms = :updatedAtMs WHERE id = :supplierId")
    suspend fun archive(supplierId: String, updatedAtMs: Long)

    @Query("UPDATE suppliers SET status = 'ACTIVE', updated_at_ms = :updatedAtMs WHERE id = :supplierId")
    suspend fun restore(supplierId: String, updatedAtMs: Long)

    @Query("SELECT COALESCE(SUM(debit - credit), 0.0) FROM supplier_ledger WHERE org_id = :orgId")
    fun observeTotalPayables(orgId: String): Flow<Double>

    @Query("SELECT supplier_id, COALESCE(SUM(debit - credit), 0.0) AS balance FROM supplier_ledger WHERE org_id = :orgId GROUP BY supplier_id")
    fun observeBalances(orgId: String): Flow<List<SupplierBalanceSummary>>

    @Query("SELECT * FROM supplier_ledger WHERE org_id = :orgId AND supplier_id = :supplierId ORDER BY created_at_ms DESC")
    fun observeLedger(orgId: String, supplierId: String): Flow<List<SupplierLedgerEntity>>

    @Query("SELECT * FROM supplier_ledger WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    fun observeAllLedgerAsc(orgId: String): Flow<List<SupplierLedgerEntity>>

    @Query("SELECT * FROM supplier_ledger WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    suspend fun getAllLedgerAsc(orgId: String): List<SupplierLedgerEntity>

    @Query("SELECT * FROM supplier_ledger WHERE org_id = :orgId AND supplier_id = :supplierId ORDER BY created_at_ms ASC")
    suspend fun getLedgerBySupplierAsc(orgId: String, supplierId: String): List<SupplierLedgerEntity>

    @Query("SELECT * FROM supplier_ledger WHERE id = :entryId LIMIT 1")
    suspend fun getLedgerById(entryId: String): SupplierLedgerEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM supplier_ledger WHERE idempotency_key = :key)")
    suspend fun existsLedgerByIdempotencyKey(key: String): Boolean

    @Query("SELECT COALESCE(SUM(debit - credit), 0.0) FROM supplier_ledger WHERE org_id = :orgId AND supplier_id = :supplierId")
    suspend fun getSupplierBalance(orgId: String, supplierId: String): Double

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun appendLedger(entry: SupplierLedgerEntity)
}

@Dao
interface PurchaseOrderDao {
    @Query("SELECT * FROM purchase_orders WHERE org_id = :orgId ORDER BY created_at_ms DESC")
    fun observeAll(orgId: String): Flow<List<PurchaseOrderEntity>>

    @Query("SELECT * FROM purchase_orders WHERE id = :poId LIMIT 1")
    suspend fun getById(poId: String): PurchaseOrderEntity?

    @Query("SELECT * FROM purchase_orders WHERE org_id = :orgId AND po_number = :poNumber LIMIT 1")
    suspend fun getByPoNumber(orgId: String, poNumber: String): PurchaseOrderEntity?

    @Query("SELECT * FROM purchase_orders WHERE org_id = :orgId AND supplier_id = :supplierId AND status IN ('ORDERED', 'PARTIAL', 'RECEIVED') AND paid_amount < total_amount ORDER BY created_at_ms ASC")
    suspend fun getUnpaidPosForSupplierAsc(orgId: String, supplierId: String): List<PurchaseOrderEntity>

    @Query("SELECT * FROM purchase_orders WHERE org_id = :orgId AND supplier_id = :supplierId AND paid_amount > 0.0 ORDER BY created_at_ms DESC")
    suspend fun getPaidPosForSupplierDesc(orgId: String, supplierId: String): List<PurchaseOrderEntity>

    @Query("SELECT * FROM purchase_order_items WHERE po_id = :poId")
    suspend fun getItems(poId: String): List<PurchaseOrderItemEntity>

    @Query("SELECT * FROM purchase_order_items WHERE po_id = :poId")
    fun observeItems(poId: String): Flow<List<PurchaseOrderItemEntity>>

    @Query("SELECT COUNT(*) FROM purchase_orders WHERE org_id = :orgId")
    suspend fun countByOrg(orgId: String): Int

    @Query("SELECT po_number FROM purchase_orders WHERE org_id = :orgId")
    suspend fun getAllPoNumbers(orgId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPo(po: PurchaseOrderEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<PurchaseOrderItemEntity>)

    @Query("DELETE FROM purchase_order_items WHERE po_id = :poId")
    suspend fun deleteItemsForPo(poId: String)

    @Query("UPDATE purchase_orders SET supplier_id = :supplierId, supplier_name = :supplierName, total_amount = :totalAmount, supplier_invoice_no = :supplierInvoiceNo, tax_amount = :taxAmount, discount_amount = :discountAmount, notes = :notes, updated_at_ms = :updatedAtMs WHERE id = :poId")
    suspend fun updatePoDetails(
        poId: String,
        supplierId: String,
        supplierName: String,
        totalAmount: Double,
        supplierInvoiceNo: String,
        taxAmount: Double,
        discountAmount: Double,
        notes: String,
        updatedAtMs: Long
    )

    @Query("UPDATE purchase_orders SET supplier_invoice_no = :supplierInvoiceNo, updated_at_ms = :updatedAtMs WHERE id = :poId")
    suspend fun updateSupplierInvoiceNo(poId: String, supplierInvoiceNo: String, updatedAtMs: Long)

    @Query("UPDATE purchase_orders SET status = :status, updated_at_ms = :updatedAtMs WHERE id = :poId")
    suspend fun updateStatus(poId: String, status: String, updatedAtMs: Long)

    @Query("UPDATE purchase_orders SET status = :status, docstatus = :docstatus, updated_at_ms = :updatedAtMs WHERE id = :poId")
    suspend fun updateLifecycleStatus(poId: String, status: String, docstatus: Int, updatedAtMs: Long)

    @Query("SELECT * FROM purchase_orders WHERE amended_from = :originalPoId ORDER BY created_at_ms DESC LIMIT 1")
    suspend fun findAmendmentOf(originalPoId: String): PurchaseOrderEntity?

    @Query("SELECT * FROM purchase_orders WHERE org_id = :orgId AND po_number = :poNumber LIMIT 1")
    suspend fun existsByPoNumber(orgId: String, poNumber: String): PurchaseOrderEntity?

    @Query("UPDATE purchase_orders SET paid_amount = MAX(0.0, paid_amount + :amount), updated_at_ms = :updatedAtMs WHERE id = :poId")
    suspend fun addPaidAmount(poId: String, amount: Double, updatedAtMs: Long)

    @Query("UPDATE purchase_order_items SET received_qty = :receivedQty WHERE id = :itemId")
    suspend fun updateReceivedQty(itemId: String, receivedQty: Double)

    @Query("UPDATE purchase_order_items SET received_qty = :receivedQty, unit_cost = :unitCost, batch_number = :batchNumber, expiry_date_ms = :expiryDateMs WHERE id = :itemId")
    suspend fun updateItemReceipt(itemId: String, receivedQty: Double, unitCost: Double, batchNumber: String, expiryDateMs: Long)
}
