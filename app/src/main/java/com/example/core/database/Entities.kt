package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "organisations",
    indices = [Index(value = ["owner_uid"])]
)
data class OrganisationEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "owner_uid") val ownerUid: String,
    @ColumnInfo(name = "business_name") val businessName: String,
    @ColumnInfo(name = "business_type") val businessType: String,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "tax_scheme") val taxScheme: String,
    val gstin: String = "",
    val phone: String = "",
    val address: String = "",
    @ColumnInfo(name = "default_language") val defaultLanguage: String = "en",
    @ColumnInfo(name = "pharmacy_mode") val pharmacyMode: Boolean = false,
    @ColumnInfo(name = "sync_version") val syncVersion: Long = 1L,
    @ColumnInfo(name = "sync_state") val syncState: String = "QUEUED",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(
    tableName = "branches",
    foreignKeys = [
        ForeignKey(
            entity = OrganisationEntity::class,
            parentColumns = ["id"],
            childColumns = ["org_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["org_id", "branch_code"], unique = true),
        Index(value = ["org_id"])
    ]
)
data class BranchEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_code") val branchCode: String,
    val name: String,
    val address: String = "",
    val phone: String = "",
    val active: Boolean = true,
    @ColumnInfo(name = "sync_version") val syncVersion: Long = 1L,
    @ColumnInfo(name = "sync_state") val syncState: String = "QUEUED",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(
    tableName = "employees",
    foreignKeys = [
        ForeignKey(
            entity = OrganisationEntity::class,
            parentColumns = ["id"],
            childColumns = ["org_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = BranchEntity::class,
            parentColumns = ["id"],
            childColumns = ["branch_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["org_id", "display_name"]),
        Index(value = ["branch_id"])
    ]
)
data class EmployeeEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    val role: String,
    val phone: String = "",
    @ColumnInfo(name = "pin_salt") val pinSalt: String,
    @ColumnInfo(name = "pin_hash") val pinHash: String,
    val active: Boolean = true,
    @ColumnInfo(name = "sync_version") val syncVersion: Long = 1L,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

/**
 * Append-only security & business accountability audit log.
 * Entries must never be modified or deleted in production flows.
 */
@Entity(
    tableName = "audit_logs",
    indices = [
        Index(value = ["org_id", "created_at_ms"]),
        Index(value = ["idempotency_key"], unique = true)
    ]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "employee_id") val employeeId: String,
    @ColumnInfo(name = "employee_name") val employeeName: String,
    val action: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String = "",
    val details: String,
    @ColumnInfo(name = "sync_state") val syncState: String = "QUEUED",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

/**
 * Persistent transactional outbox for offline-first cloud synchronization.
 */
@Entity(
    tableName = "sync_queue",
    indices = [
        Index(value = ["status", "next_retry_ms"]),
        Index(value = ["entity_type", "entity_id", "idempotency_key"], unique = true)
    ]
)
data class SyncQueueEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    val operation: String,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    val status: String = "PENDING",
    @ColumnInfo(name = "retry_count") val retryCount: Int = 0,
    @ColumnInfo(name = "last_error") val lastError: String = "",
    @ColumnInfo(name = "next_retry_ms") val nextRetryMs: Long = 0L,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Entity(
    tableName = "settings",
    primaryKeys = ["org_id", "setting_key"]
)
data class BusinessSettingEntity(
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "setting_key") val settingKey: String,
    @ColumnInfo(name = "setting_value") val settingValue: String,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)
