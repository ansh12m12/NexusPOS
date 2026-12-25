package com.example.core.database

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "restaurant_tables",
    indices = [
        Index(value = ["org_id", "branch_id", "sort_order"]),
        Index(value = ["org_id", "status"])
    ]
)
data class RestaurantTableEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    val zone: String = "Main Hall",
    val label: String,
    val capacity: Int = 4,
    val status: String = "AVAILABLE", // AVAILABLE, OCCUPIED, BILLED, RESERVED
    @ColumnInfo(name = "active_order_id") val activeOrderId: String = "",
    @ColumnInfo(name = "guest_count") val guestCount: Int = 0,
    @ColumnInfo(name = "occupied_at_ms") val occupiedAtMs: Long = 0L,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Immutable
@Entity(
    tableName = "dining_orders",
    indices = [
        Index(value = ["org_id", "branch_id", "status"]),
        Index(value = ["org_id", "table_id"]),
        Index(value = ["org_id", "created_at_ms"])
    ]
)
data class DiningOrderEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "order_no") val orderNo: String,
    @ColumnInfo(name = "order_type") val orderType: String = "DINE_IN", // DINE_IN, TAKEAWAY, DELIVERY
    @ColumnInfo(name = "table_id") val tableId: String = "",
    @ColumnInfo(name = "table_label") val tableLabel: String = "",
    @ColumnInfo(name = "guest_count") val guestCount: Int = 1,
    @ColumnInfo(name = "customer_name") val customerName: String = "Walk-in Guest",
    @ColumnInfo(name = "customer_phone") val customerPhone: String = "",
    val status: String = "OPEN", // OPEN, BILLED, SETTLED, CANCELLED
    @ColumnInfo(name = "items_json") val itemsJson: String = "[]",
    val subtotal: Double = 0.0,
    @ColumnInfo(name = "service_charge_percent") val serviceChargePercent: Double = 0.0,
    @ColumnInfo(name = "service_charge_amount") val serviceChargeAmount: Double = 0.0,
    @ColumnInfo(name = "tip_amount") val tipAmount: Double = 0.0,
    @ColumnInfo(name = "tax_amount") val taxAmount: Double = 0.0,
    @ColumnInfo(name = "grand_total") val grandTotal: Double = 0.0,
    @ColumnInfo(name = "split_count") val splitCount: Int = 1,
    @ColumnInfo(name = "sale_id") val saleId: String = "",
    @ColumnInfo(name = "cashier_name") val cashierName: String = "",
    val notes: String = "",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Immutable
@Entity(
    tableName = "kot_tickets",
    indices = [
        Index(value = ["org_id", "branch_id", "status", "created_at_ms"]),
        Index(value = ["dining_order_id"])
    ]
)
data class KotTicketEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "dining_order_id") val diningOrderId: String,
    @ColumnInfo(name = "kot_no") val kotNo: String,
    @ColumnInfo(name = "order_type") val orderType: String = "DINE_IN",
    @ColumnInfo(name = "table_label") val tableLabel: String = "",
    val station: String = "KITCHEN", // KITCHEN, BAR, DESSERT
    val status: String = "NEW", // NEW, PREPARING, READY, SERVED, VOID
    @ColumnInfo(name = "waiter_name") val waiterName: String = "",
    @ColumnInfo(name = "void_reason") val voidReason: String = "",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Immutable
@Entity(
    tableName = "kot_items",
    foreignKeys = [
        ForeignKey(
            entity = KotTicketEntity::class,
            parentColumns = ["id"],
            childColumns = ["kot_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["kot_id"])]
)
data class KotItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "kot_id") val kotId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_name") val productName: String,
    val qty: Double,
    @ColumnInfo(name = "modifiers_summary") val modifiersSummary: String = "",
    @ColumnInfo(name = "kitchen_note") val kitchenNote: String = "",
    val station: String = "KITCHEN",
    val status: String = "NEW"
)

@Immutable
@Entity(
    tableName = "modifier_groups",
    indices = [Index(value = ["org_id", "sort_order"])]
)
data class ModifierGroupEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    val name: String,
    @ColumnInfo(name = "selection_type") val selectionType: String = "MULTI", // SINGLE, MULTI
    val required: Boolean = false,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Immutable
@Entity(
    tableName = "modifier_options",
    foreignKeys = [
        ForeignKey(
            entity = ModifierGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["group_id", "sort_order"])]
)
data class ModifierOptionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "group_id") val groupId: String,
    val name: String,
    @ColumnInfo(name = "price_delta") val priceDelta: Double = 0.0,
    @ColumnInfo(name = "dietary_tag") val dietaryTag: String = "NONE", // NONE, VEG, NON_VEG, VEGAN
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0
)

@Immutable
@Entity(
    tableName = "product_meta",
    indices = [Index(value = ["org_id"])]
)
data class ProductMetaEntity(
    @PrimaryKey @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "dietary_tag") val dietaryTag: String = "NONE", // NONE, VEG, NON_VEG, VEGAN
    @ColumnInfo(name = "kitchen_station") val kitchenStation: String = "KITCHEN", // KITCHEN, BAR, DESSERT
    @ColumnInfo(name = "prep_time_min") val prepTimeMin: Int = 10,
    @ColumnInfo(name = "modifier_group_ids_csv") val modifierGroupIdsCsv: String = ""
)
