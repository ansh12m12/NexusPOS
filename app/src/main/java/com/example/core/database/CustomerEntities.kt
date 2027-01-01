package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "customers",
    indices = [
        Index(value = ["org_id", "customer_code"], unique = true),
        Index(value = ["org_id", "phone"]),
        Index(value = ["org_id", "name"])
    ]
)
data class CustomerEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "customer_code") val customerCode: String,
    val name: String,
    @ColumnInfo(name = "company_name") val companyName: String = "",
    @ColumnInfo(name = "identity_title") val identityTitle: String = "", // Internal-only label; NEVER included in SMS/messages
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val gstin: String = "",
    @ColumnInfo(name = "dob_text") val dobText: String = "",
    val segment: String = "REGULAR", // REGULAR, VIP, WHOLESALE, NEW
    @ColumnInfo(name = "credit_limit") val creditLimit: Double = 0.0,
    @ColumnInfo(name = "default_discount_percent") val defaultDiscountPercent: Double = 0.0,
    @ColumnInfo(name = "default_due_days") val defaultDueDays: Int = 15,
    @ColumnInfo(name = "reminder_consent") val reminderConsent: Boolean = true,
    @ColumnInfo(name = "photo_path") val photoPath: String = "",
    @ColumnInfo(name = "overdue_charge_enabled") val overdueChargeEnabled: Boolean = true,
    @ColumnInfo(name = "auto_credit_sms_enabled") val autoCreditSmsEnabled: Boolean = true,
    @ColumnInfo(name = "credit_sms_preset_id") val creditSmsPresetId: String = "", // "" = store default
    val notes: String = "",
    val status: String = "ACTIVE", // ACTIVE, ARCHIVED
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

/**
 * STRICT APPEND-ONLY customer credit ledger.
 * Customer outstanding balance is ALWAYS computed as SUM(debit - credit).
 * Corrections MUST append a REVERSAL or ADJUSTMENT row; existing rows are never edited or deleted.
 */
@Entity(
    tableName = "credit_ledger",
    indices = [
        Index(value = ["idempotency_key"], unique = true),
        Index(value = ["org_id", "customer_id", "created_at_ms"]),
        Index(value = ["org_id", "due_date_ms"])
    ]
)
data class CreditLedgerEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "entry_type") val entryType: String, // OPENING, SALE_CREDIT, PAYMENT, ADVANCE, REFUND, ADJUSTMENT, REVERSAL
    @ColumnInfo(name = "ref_id") val refId: String = "",
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "",
    @ColumnInfo(name = "reference_no") val referenceNo: String = "",
    @ColumnInfo(name = "due_date_ms") val dueDateMs: Long = 0L,
    val note: String = "",
    @ColumnInfo(name = "bill_sale_id") val billSaleId: String = "",
    @ColumnInfo(name = "bill_invoice_no") val billInvoiceNo: String = "",
    @ColumnInfo(name = "attachment_path") val attachmentPath: String = "",
    @ColumnInfo(name = "attachment_label") val attachmentLabel: String = "",
    @ColumnInfo(name = "employee_id") val employeeId: String,
    @ColumnInfo(name = "employee_name") val employeeName: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

/**
 * Honest reminder queue — never fakes "DELIVERED".
 * Tracks QUEUED -> SENDING -> SENT / DELIVERED (via SmsManager receiver),
 * SHARED (opened WhatsApp/share sheet), FAILED (with errorDetail), or DISMISSED.
 */
@Entity(
    tableName = "credit_reminders",
    indices = [
        Index(value = ["org_id", "customer_id"]),
        Index(value = ["org_id", "status", "scheduled_at_ms"])
    ]
)
data class CreditReminderEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "customer_name") val customerName: String,
    val phone: String = "",
    @ColumnInfo(name = "amount_due") val amountDue: Double,
    val message: String,
    val channel: String = "SHARE", // SHARE, WHATSAPP_INTENT, SMS_AUTO, SMS_INTENT, RECEIPT_WA, RECEIPT_SMS
    val status: String = "QUEUED", // QUEUED, SENDING, SENT, DELIVERED, FAILED, SHARED, DISMISSED
    @ColumnInfo(name = "upi_link") val upiLink: String = "",
    @ColumnInfo(name = "error_detail") val errorDetail: String = "",
    @ColumnInfo(name = "sent_at_ms") val sentAtMs: Long = 0L,
    @ColumnInfo(name = "scheduled_at_ms") val scheduledAtMs: Long,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)
