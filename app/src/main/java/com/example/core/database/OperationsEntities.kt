package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "branch_transfers",
    indices = [
        Index(value = ["org_id", "transfer_no"], unique = true),
        Index(value = ["org_id", "created_at_ms"])
    ]
)
data class BranchTransferEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "transfer_no") val transferNo: String,
    @ColumnInfo(name = "from_branch_id") val fromBranchId: String,
    @ColumnInfo(name = "from_branch_name") val fromBranchName: String,
    @ColumnInfo(name = "to_branch_id") val toBranchId: String,
    @ColumnInfo(name = "to_branch_name") val toBranchName: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_name") val productName: String,
    val sku: String = "",
    val qty: Double,
    @ColumnInfo(name = "unit_cost") val unitCost: Double = 0.0,
    @ColumnInfo(name = "batch_number") val batchNumber: String = "",
    val status: String = "COMPLETED", // COMPLETED, CANCELLED
    val note: String = "",
    @ColumnInfo(name = "employee_id") val employeeId: String,
    @ColumnInfo(name = "employee_name") val employeeName: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Entity(
    tableName = "backup_records",
    indices = [Index(value = ["org_id", "created_at_ms"])]
)
data class BackupRecordEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "backup_type") val backupType: String, // EXPORT_AES256, RESTORE_VERIFIED
    @ColumnInfo(name = "file_label") val fileLabel: String,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long,
    @ColumnInfo(name = "sha256_hex") val sha256Hex: String,
    @ColumnInfo(name = "record_count") val recordCount: Int,
    @ColumnInfo(name = "employee_name") val employeeName: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Entity(
    tableName = "sync_conflicts",
    indices = [Index(value = ["org_id", "status", "created_at_ms"])]
)
data class SyncConflictEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    @ColumnInfo(name = "local_version") val localVersion: Long,
    @ColumnInfo(name = "server_version") val serverVersion: Long,
    @ColumnInfo(name = "local_json") val localJson: String,
    @ColumnInfo(name = "server_json") val serverJson: String,
    val status: String = "OPEN", // OPEN, KEPT_LOCAL, ACCEPTED_CLOUD
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "resolved_at_ms") val resolvedAtMs: Long = 0L
)

@Entity(
    tableName = "pharmacy_dispense_logs",
    indices = [
        Index(value = ["org_id", "created_at_ms"]),
        Index(value = ["org_id", "schedule_class"])
    ]
)
data class PharmacyDispenseLogEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "sale_id") val saleId: String = "",
    @ColumnInfo(name = "invoice_no") val invoiceNo: String = "",
    @ColumnInfo(name = "customer_name") val customerName: String = "Walk-in Patient",
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "batch_number") val batchNumber: String,
    @ColumnInfo(name = "expiry_date_ms") val expiryDateMs: Long = 0L,
    @ColumnInfo(name = "schedule_class") val scheduleClass: String = "H", // OTC, H, H1, X
    @ColumnInfo(name = "doctor_name") val doctorName: String = "",
    @ColumnInfo(name = "prescription_ref") val prescriptionRef: String = "",
    @ColumnInfo(name = "dispensed_by") val dispensedBy: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)
