package com.example.core.database

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Per-record contextual Chatter & Follow-up timeline entry inspired by AureusERP's Chatter plugin.
 * Unifies internal notes, scheduled follow-ups/to-dos, call logs, and status commentary across
 * Customers (Khata), Sales/Quotes/Invoices, and Purchase Orders.
 */
@Immutable
@Entity(
    tableName = "record_activities",
    indices = [
        Index(value = ["org_id", "entity_type", "entity_id", "created_at_ms"]),
        Index(value = ["org_id", "activity_type", "is_done", "due_at_ms"])
    ]
)
data class RecordActivityEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String = "",
    @ColumnInfo(name = "entity_type") val entityType: String, // CUSTOMER, SALE, PURCHASE_ORDER
    @ColumnInfo(name = "entity_id") val entityId: String,
    @ColumnInfo(name = "activity_type") val activityType: String = "NOTE", // NOTE, FOLLOW_UP, CALL, STATUS
    val summary: String,
    @ColumnInfo(name = "due_at_ms") val dueAtMs: Long = 0L,
    @ColumnInfo(name = "is_done") val isDone: Boolean = false,
    @ColumnInfo(name = "completed_at_ms") val completedAtMs: Long = 0L,
    @ColumnInfo(name = "created_by_id") val createdById: String = "",
    @ColumnInfo(name = "created_by_name") val createdByName: String = "",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
) {
    companion object {
        const val ENTITY_CUSTOMER = "CUSTOMER"
        const val ENTITY_SALE = "SALE"
        const val ENTITY_PURCHASE_ORDER = "PURCHASE_ORDER"

        const val TYPE_NOTE = "NOTE"
        const val TYPE_FOLLOW_UP = "FOLLOW_UP"
        const val TYPE_CALL = "CALL"
        const val TYPE_STATUS = "STATUS"
    }
}
