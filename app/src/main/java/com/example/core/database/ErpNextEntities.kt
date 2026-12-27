package com.example.core.database

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Dynamic pricing and promotion rule modeled after ERPNext's Pricing Rule doctype.
 * Priority is evaluated descending (higher integer wins); ties break by target specificity
 * (ITEM -> CATEGORY -> BRAND -> TRANSACTION).
 */
@Immutable
@Entity(
    tableName = "pricing_rules",
    indices = [
        Index(value = ["org_id", "active", "priority"]),
        Index(value = ["org_id", "apply_on", "target_ref_id"])
    ]
)
data class PricingRuleEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    val title: String,
    val active: Boolean = true,
    val priority: Int = 1,
    @ColumnInfo(name = "apply_on") val applyOn: String = "TRANSACTION", // ITEM, CATEGORY, BRAND, TRANSACTION
    @ColumnInfo(name = "target_ref_id") val targetRefId: String = "",
    @ColumnInfo(name = "target_ref_label") val targetRefLabel: String = "",
    @ColumnInfo(name = "customer_segment") val customerSegment: String = "ALL", // ALL, REGULAR, VIP, WHOLESALE, NEW
    @ColumnInfo(name = "min_qty") val minQty: Double = 0.0,
    @ColumnInfo(name = "min_amount") val minAmount: Double = 0.0,
    @ColumnInfo(name = "valid_from_ms") val validFromMs: Long = 0L,
    @ColumnInfo(name = "valid_to_ms") val validToMs: Long = 0L,
    @ColumnInfo(name = "rule_type") val ruleType: String = "PERCENT_OFF", // PERCENT_OFF, FLAT_OFF, FIXED_RATE, FREE_ITEM
    @ColumnInfo(name = "discount_value") val discountValue: Double = 0.0,
    @ColumnInfo(name = "free_product_id") val freeProductId: String = "",
    @ColumnInfo(name = "free_qty") val freeQty: Double = 0.0,
    @ColumnInfo(name = "allow_stacking") val allowStacking: Boolean = false,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

/**
 * Alternate Unit of Measure (UOM) conversion mapped to a product's canonical base stock unit.
 * Example: Base = PCS, UOM = BOX, conversionFactor = 12.0 -> 1 BOX = 12 PCS.
 * Every inventory ledger movement always posts stock_qty = qty * conversion_factor.
 */
@Immutable
@Entity(
    tableName = "product_uom_conversions",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["product_id", "uom"], unique = true),
        Index(value = ["org_id", "barcode"]),
        Index(value = ["org_id", "product_id"])
    ]
)
data class ProductUomConversionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    val uom: String,
    @ColumnInfo(name = "conversion_factor") val conversionFactor: Double,
    @ColumnInfo(name = "default_selling_price") val defaultSellingPrice: Double = 0.0,
    @ColumnInfo(name = "default_purchase_price") val defaultPurchasePrice: Double = 0.0,
    val barcode: String = "",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long = 0L,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long = 0L
)
