package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["org_id", "incurred_at_ms"]),
        Index(value = ["org_id", "category"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    val category: String, // RENT, UTILITIES, SALARY, SUPPLIES, TRANSPORT, MAINTENANCE, MARKETING, OTHER
    val title: String,
    val amount: Double,
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "CASH", // CASH, UPI, CARD, BANK
    @ColumnInfo(name = "vendor_name") val vendorName: String = "",
    @ColumnInfo(name = "reference_no") val referenceNo: String = "",
    val note: String = "",
    @ColumnInfo(name = "employee_id") val employeeId: String,
    @ColumnInfo(name = "employee_name") val employeeName: String,
    @ColumnInfo(name = "incurred_at_ms") val incurredAtMs: Long,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Entity(
    tableName = "cash_drawer_sessions",
    indices = [
        Index(value = ["org_id", "branch_id", "status"]),
        Index(value = ["org_id", "opened_at_ms"])
    ]
)
data class CashDrawerSessionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    val status: String = "OPEN", // OPEN, CLOSED
    @ColumnInfo(name = "opening_float") val openingFloat: Double,
    @ColumnInfo(name = "cash_sales") val cashSales: Double = 0.0,
    @ColumnInfo(name = "cash_refunds") val cashRefunds: Double = 0.0,
    @ColumnInfo(name = "cash_collections") val cashCollections: Double = 0.0,
    @ColumnInfo(name = "cash_expenses") val cashExpenses: Double = 0.0,
    @ColumnInfo(name = "cash_supplier_payments") val cashSupplierPayments: Double = 0.0,
    @ColumnInfo(name = "cash_in") val cashIn: Double = 0.0,
    @ColumnInfo(name = "cash_out") val cashOut: Double = 0.0,
    @ColumnInfo(name = "expected_cash") val expectedCash: Double = 0.0,
    @ColumnInfo(name = "counted_cash") val countedCash: Double = 0.0,
    val variance: Double = 0.0,
    @ColumnInfo(name = "opened_by") val openedBy: String,
    @ColumnInfo(name = "closed_by") val closedBy: String = "",
    val notes: String = "",
    @ColumnInfo(name = "opened_at_ms") val openedAtMs: Long,
    @ColumnInfo(name = "closed_at_ms") val closedAtMs: Long = 0L
)

@Entity(
    tableName = "cash_drawer_movements",
    indices = [
        Index(value = ["org_id", "session_id", "created_at_ms"]),
        Index(value = ["org_id", "branch_id", "created_at_ms"])
    ]
)
data class CashDrawerMovementEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "movement_type") val movementType: String, // CASH_IN, CASH_OUT
    val amount: Double,
    val reason: String,
    @ColumnInfo(name = "reference_no") val referenceNo: String = "",
    @ColumnInfo(name = "employee_id") val employeeId: String,
    @ColumnInfo(name = "employee_name") val employeeName: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)
