package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "categories",
    indices = [Index(value = ["org_id", "name"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    val name: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Entity(
    tableName = "brands",
    indices = [Index(value = ["org_id", "name"], unique = true)]
)
data class BrandEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    val name: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Entity(
    tableName = "suppliers",
    indices = [Index(value = ["org_id", "name"])]
)
data class SupplierEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    val name: String,
    @ColumnInfo(name = "contact_person") val contactPerson: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val gstin: String = "",
    val category: String = "General",
    @ColumnInfo(name = "credit_terms_days") val creditTermsDays: Int = 0,
    @ColumnInfo(name = "opening_balance") val openingBalance: Double = 0.0,
    val status: String = "ACTIVE",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["org_id", "sku"], unique = true),
        Index(value = ["org_id", "barcode"]),
        Index(value = ["org_id", "name"]),
        Index(value = ["org_id", "expiry_date_ms"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    val name: String,
    val sku: String,
    val barcode: String = "",
    @ColumnInfo(name = "image_uri") val imageUri: String = "",
    @ColumnInfo(name = "category_name") val categoryName: String = "General",
    @ColumnInfo(name = "brand_name") val brandName: String = "",
    @ColumnInfo(name = "supplier_id") val supplierId: String = "",
    val description: String = "",
    @ColumnInfo(name = "purchase_price") val purchasePrice: Double = 0.0,
    @ColumnInfo(name = "selling_price") val sellingPrice: Double = 0.0,
    @ColumnInfo(name = "wholesale_price") val wholesalePrice: Double = 0.0,
    val mrp: Double = 0.0,
    @ColumnInfo(name = "tax_rate_percent") val taxRatePercent: Double = 0.0,
    @ColumnInfo(name = "hsn_code") val hsnCode: String = "",
    val unit: String = "PCS",
    @ColumnInfo(name = "min_stock") val minStock: Double = 5.0,
    @ColumnInfo(name = "max_stock") val maxStock: Double = 500.0,
    @ColumnInfo(name = "stock_qty") val stockQty: Double = 0.0,
    @ColumnInfo(name = "batch_number") val batchNumber: String = "",
    @ColumnInfo(name = "expiry_date_ms") val expiryDateMs: Long = 0L,
    @ColumnInfo(name = "serial_number") val serialNumber: String = "",
    @ColumnInfo(name = "variant_summary") val variantSummary: String = "",
    @ColumnInfo(name = "sell_by_weight") val sellByWeight: Boolean = false,
    @ColumnInfo(name = "has_variants") val hasVariants: Boolean = false,
    @ColumnInfo(name = "tags") val tags: String = "",
    val status: String = "ACTIVE",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(
    tableName = "product_variants",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["product_id"]),
        Index(value = ["org_id", "product_id"]),
        Index(value = ["org_id", "barcode"]),
        Index(value = ["org_id", "sku"])
    ]
)
data class ProductVariantEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "variant_name") val variantName: String,
    val sku: String = "",
    val barcode: String = "",
    @ColumnInfo(name = "purchase_price") val purchasePrice: Double = 0.0,
    @ColumnInfo(name = "selling_price") val sellingPrice: Double = 0.0,
    val mrp: Double = 0.0,
    @ColumnInfo(name = "stock_qty") val stockQty: Double = 0.0,
    @ColumnInfo(name = "min_stock") val minStock: Double = 0.0,
    val unit: String = "PCS",
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    val active: Boolean = true,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(
    tableName = "price_history",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["product_id", "created_at_ms"])]
)
data class PriceHistoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "old_purchase_price") val oldPurchasePrice: Double,
    @ColumnInfo(name = "new_purchase_price") val newPurchasePrice: Double,
    @ColumnInfo(name = "old_selling_price") val oldSellingPrice: Double,
    @ColumnInfo(name = "new_selling_price") val newSellingPrice: Double,
    @ColumnInfo(name = "changed_by") val changedBy: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

/**
 * STRICT APPEND-ONLY stock movement ledger.
 * Every quantity change across GRN, adjustments, audits, damage, or returns MUST append here.
 */
@Entity(
    tableName = "stock_movements",
    indices = [
        Index(value = ["idempotency_key"], unique = true),
        Index(value = ["org_id", "product_id", "created_at_ms"]),
        Index(value = ["org_id", "created_at_ms"])
    ]
)
data class StockMovementEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "variant_id") val variantId: String = "",
    @ColumnInfo(name = "variant_name") val variantName: String = "",
    @ColumnInfo(name = "batch_number") val batchNumber: String = "",
    @ColumnInfo(name = "ref_type") val refType: String,
    @ColumnInfo(name = "ref_id") val refId: String = "",
    @ColumnInfo(name = "qty_delta") val qtyDelta: Double,
    @ColumnInfo(name = "balance_after") val balanceAfter: Double,
    @ColumnInfo(name = "unit_cost") val unitCost: Double = 0.0,
    val note: String = "",
    @ColumnInfo(name = "employee_id") val employeeId: String,
    @ColumnInfo(name = "employee_name") val employeeName: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Entity(
    tableName = "purchase_orders",
    indices = [
        Index(value = ["org_id", "po_number"], unique = true),
        Index(value = ["org_id", "supplier_id"]),
        Index(value = ["org_id", "docstatus", "created_at_ms"]),
        Index(value = ["org_id", "created_at_ms"])
    ]
)
data class PurchaseOrderEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "po_number") val poNumber: String,
    @ColumnInfo(name = "supplier_id") val supplierId: String,
    @ColumnInfo(name = "supplier_name") val supplierName: String,
    val status: String = "ORDERED",
    @ColumnInfo(name = "total_amount") val totalAmount: Double = 0.0,
    @ColumnInfo(name = "paid_amount") val paidAmount: Double = 0.0,
    @ColumnInfo(name = "supplier_invoice_no") val supplierInvoiceNo: String = "",
    @ColumnInfo(name = "tax_amount") val taxAmount: Double = 0.0,
    @ColumnInfo(name = "discount_amount") val discountAmount: Double = 0.0,
    val notes: String = "",
    @ColumnInfo(name = "created_by") val createdBy: String,
    val docstatus: Int = 1, // 0 = DRAFT, 1 = SUBMITTED, 2 = CANCELLED
    @ColumnInfo(name = "amended_from") val amendedFrom: String = "",
    @ColumnInfo(name = "amendment_seq") val amendmentSeq: Int = 0,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(
    tableName = "purchase_order_items",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseOrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["po_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["po_id"])]
)
data class PurchaseOrderItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "po_id") val poId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "variant_id") val variantId: String = "",
    @ColumnInfo(name = "variant_name") val variantName: String = "",
    @ColumnInfo(name = "ordered_qty") val orderedQty: Double,
    @ColumnInfo(name = "received_qty") val receivedQty: Double = 0.0,
    @ColumnInfo(name = "unit_cost") val unitCost: Double,
    @ColumnInfo(name = "batch_number") val batchNumber: String = "",
    @ColumnInfo(name = "expiry_date_ms") val expiryDateMs: Long = 0L,
    val uom: String = "",
    @ColumnInfo(name = "conversion_factor") val conversionFactor: Double = 1.0,
    @ColumnInfo(name = "stock_qty") val stockQty: Double = orderedQty
)

/**
 * STRICT APPEND-ONLY supplier credit ledger.
 * Outstanding payable to supplier is always SUM(debit - credit).
 */
@Entity(
    tableName = "supplier_ledger",
    indices = [
        Index(value = ["idempotency_key"], unique = true),
        Index(value = ["org_id", "supplier_id", "created_at_ms"])
    ]
)
data class SupplierLedgerEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "supplier_id") val supplierId: String,
    @ColumnInfo(name = "entry_type") val entryType: String,
    @ColumnInfo(name = "ref_id") val refId: String = "",
    @ColumnInfo(name = "po_number") val poNumber: String = "",
    @ColumnInfo(name = "reference_no") val referenceNo: String = "",
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "",
    @ColumnInfo(name = "due_date_ms") val dueDateMs: Long = 0L,
    val note: String = "",
    @ColumnInfo(name = "attachment_path") val attachmentPath: String = "",
    @ColumnInfo(name = "attachment_label") val attachmentLabel: String = "",
    @ColumnInfo(name = "employee_name") val employeeName: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)
