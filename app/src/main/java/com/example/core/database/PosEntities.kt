package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sales",
    indices = [
        Index(value = ["org_id", "branch_id", "invoice_no"], unique = true),
        Index(value = ["org_id", "created_at_ms"]),
        Index(value = ["org_id", "doc_type", "status"]),
        Index(value = ["org_id", "docstatus", "created_at_ms"]),
        Index(value = ["org_id", "customer_id"])
    ]
)
data class SaleEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "invoice_no") val invoiceNo: String,
    @ColumnInfo(name = "doc_type") val docType: String = "INVOICE", // INVOICE, QUOTATION, SALES_ORDER
    val status: String = "COMPLETED", // COMPLETED, RETURNED, PARTIAL_RETURN, VOIDED, OPEN, DELIVERED
    @ColumnInfo(name = "customer_id") val customerId: String = "",
    @ColumnInfo(name = "customer_name") val customerName: String = "Walk-in Customer",
    @ColumnInfo(name = "cashier_id") val cashierId: String,
    @ColumnInfo(name = "cashier_name") val cashierName: String,
    @ColumnInfo(name = "tax_inclusive") val taxInclusive: Boolean = false,
    val subtotal: Double = 0.0,
    @ColumnInfo(name = "discount_total") val discountTotal: Double = 0.0,
    @ColumnInfo(name = "invoice_discount_type") val invoiceDiscountType: String = "FIXED", // FIXED, PERCENT
    @ColumnInfo(name = "invoice_discount_value") val invoiceDiscountValue: Double = 0.0,
    @ColumnInfo(name = "tax_total") val taxTotal: Double = 0.0,
    @ColumnInfo(name = "grand_total") val grandTotal: Double = 0.0,
    @ColumnInfo(name = "cost_total") val costTotal: Double = 0.0,
    @ColumnInfo(name = "paid_total") val paidTotal: Double = 0.0,
    @ColumnInfo(name = "credit_total") val creditTotal: Double = 0.0,
    @ColumnInfo(name = "payment_summary") val paymentSummary: String = "",
    val notes: String = "",
    @ColumnInfo(name = "ref_sale_id") val refSaleId: String = "",
    val docstatus: Int = 1, // 0 = DRAFT, 1 = SUBMITTED, 2 = CANCELLED
    @ColumnInfo(name = "amended_from") val amendedFrom: String = "",
    @ColumnInfo(name = "amendment_seq") val amendmentSeq: Int = 0,
    @ColumnInfo(name = "applied_pricing_rule_summary") val appliedPricingRuleSummary: String = "",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

/**
 * Immutable checkout line-item snapshots.
 * Editing a product's price/cost later NEVER mutates historical invoices or profit reports.
 */
@Entity(
    tableName = "sale_items",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["sale_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sale_id"]),
        Index(value = ["product_id"])
    ]
)
data class SaleItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "sale_id") val saleId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "variant_id") val variantId: String = "",
    @ColumnInfo(name = "variant_name") val variantName: String = "",
    val sku: String = "",
    @ColumnInfo(name = "hsn_code") val hsnCode: String = "",
    val unit: String = "PCS",
    val qty: Double,
    @ColumnInfo(name = "unit_cost_snapshot") val unitCostSnapshot: Double,
    @ColumnInfo(name = "unit_price_snapshot") val unitPriceSnapshot: Double,
    @ColumnInfo(name = "discount_type") val discountType: String = "FIXED", // FIXED, PERCENT
    @ColumnInfo(name = "discount_value") val discountValue: Double = 0.0,
    @ColumnInfo(name = "discount_amount") val discountAmount: Double = 0.0,
    @ColumnInfo(name = "tax_rate_percent") val taxRatePercent: Double = 0.0,
    @ColumnInfo(name = "tax_amount") val taxAmount: Double = 0.0,
    @ColumnInfo(name = "line_total") val lineTotal: Double,
    @ColumnInfo(name = "returned_qty") val returnedQty: Double = 0.0,
    @ColumnInfo(name = "conversion_factor") val conversionFactor: Double = 1.0,
    @ColumnInfo(name = "stock_qty") val stockQty: Double = qty,
    @ColumnInfo(name = "applied_rule_id") val appliedRuleId: String = "",
    @ColumnInfo(name = "applied_rule_title") val appliedRuleTitle: String = "",
    @ColumnInfo(name = "is_free_item") val isFreeItem: Boolean = false
)

@Entity(
    tableName = "sale_payments",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["sale_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sale_id"]),
        Index(value = ["org_id", "created_at_ms"])
    ]
)
data class SalePaymentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "sale_id") val saleId: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    val method: String, // CASH, UPI, CARD, BANK, CREDIT
    val amount: Double, // Positive for collections, negative for cash/UPI/card refunds
    val reference: String = "",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Entity(
    tableName = "held_bills",
    indices = [
        Index(value = ["org_id", "created_at_ms"]),
        Index(value = ["org_id", "updated_at_ms"])
    ]
)
data class HeldBillEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    val label: String,
    @ColumnInfo(name = "customer_id") val customerId: String = "",
    @ColumnInfo(name = "customer_name") val customerName: String = "Walk-in Customer",
    @ColumnInfo(name = "cart_json") val cartJson: String,
    @ColumnInfo(name = "discount_type") val discountType: String = "FIXED",
    @ColumnInfo(name = "discount_value") val discountValue: Double = 0.0,
    @ColumnInfo(name = "tax_inclusive") val taxInclusive: Boolean = false,
    val notes: String = "",
    @ColumnInfo(name = "cashier_name") val cashierName: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long = createdAtMs
)
