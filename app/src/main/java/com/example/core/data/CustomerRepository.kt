package com.example.core.data

import androidx.room.withTransaction
import com.example.core.automation.OverdueChargePreview
import com.example.core.database.AuditLogEntity
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CreditReminderEntity
import com.example.core.database.CustomerBalanceSummary
import com.example.core.database.CustomerEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.domain.DomainEvent
import com.example.core.domain.DomainEventBus
import com.example.core.domain.ValidationGuards
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class CustomerInput(
    val existingId: String? = null,
    val customerCode: String = "",
    val name: String,
    val companyName: String = "",
    val identityTitle: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val gstin: String = "",
    val dobText: String = "",
    val segment: String = "REGULAR",
    val creditLimit: Double = 0.0,
    val defaultDiscountPercent: Double = 0.0,
    val defaultDueDays: Int = 15,
    val reminderConsent: Boolean = true,
    val photoPath: String = "",
    val overdueChargeEnabled: Boolean = true,
    val autoCreditSmsEnabled: Boolean = true,
    val creditSmsPresetId: String = "",
    val openingBalance: Double = 0.0,
    val openingAdvance: Double = 0.0,
    val notes: String = ""
)

data class OverduePostSummary(
    val postedCount: Int,
    val skippedCount: Int,
    val totalCharged: Double
)

fun normalizePhoneDigits(raw: String): String = raw.filter { it.isDigit() }

data class AgeingBuckets(
    val days0To30: Double = 0.0,
    val days31To60: Double = 0.0,
    val days61To90: Double = 0.0,
    val days90Plus: Double = 0.0,
    val overdueTotal: Double = 0.0
) {
    val totalOutstanding: Double get() = days0To30 + days31To60 + days61To90 + days90Plus
}

data class CustomerAgeingSummary(
    val customerId: String,
    val balance: Double,
    val overdueAmount: Double,
    val oldestOpenAgeDays: Int
)

/**
 * Pure FIFO ageing calculator reconciling open debits against total credits.
 */
object CreditAgeingCalculator {
    private const val DAY_MS = 86_400_000L

    /**
     * Filters out matched original + REVERSAL entry pairs (keeping append-only DB rows untouched)
     * so reversing a payment restores the true age & due date of older unpaid bills.
     */
    fun netReversals(entriesAsc: List<CreditLedgerEntity>): List<CreditLedgerEntity> {
        if (entriesAsc.isEmpty()) return emptyList()
        val ids = entriesAsc.mapTo(HashSet()) { it.id }
        val reversedIds = HashSet<String>()
        val reversalRowIds = HashSet<String>()
        for (e in entriesAsc) {
            if (e.entryType == "REVERSAL" && e.refId.isNotBlank() && e.refId in ids) {
                reversedIds.add(e.refId)
                reversalRowIds.add(e.id)
            }
        }
        return entriesAsc
            .filter { it.id !in reversedIds && it.id !in reversalRowIds }
            .sortedBy { it.createdAtMs }
    }

    fun compute(
        entriesAsc: List<CreditLedgerEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): AgeingBuckets {
        val netEntries = netReversals(entriesAsc)
        var remainingCredit = netEntries.sumOf { it.credit.coerceAtLeast(0.0) }
        var b0 = 0.0
        var b31 = 0.0
        var b61 = 0.0
        var b90 = 0.0
        var overdue = 0.0

        for (e in netEntries) {
            if (e.debit <= 0.0) continue
            val covered = minOf(e.debit, remainingCredit)
            remainingCredit -= covered
            val open = e.debit - covered
            if (open <= 0.0001) continue

            val ageDays = ((nowMs - e.createdAtMs) / DAY_MS).coerceAtLeast(0L)
            when {
                ageDays <= 30L -> b0 += open
                ageDays <= 60L -> b31 += open
                ageDays <= 90L -> b61 += open
                else -> b90 += open
            }
            if (e.dueDateMs > 0L && nowMs > e.dueDateMs) {
                overdue += open
            }
        }
        return AgeingBuckets(
            days0To30 = b0,
            days31To60 = b31,
            days61To90 = b61,
            days90Plus = b90,
            overdueTotal = overdue
        )
    }

    fun computePerCustomer(
        allEntriesAsc: List<CreditLedgerEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<AgeingBuckets, Map<String, CustomerAgeingSummary>> {
        val grouped = allEntriesAsc.groupBy { it.customerId }
        var b0 = 0.0
        var b31 = 0.0
        var b61 = 0.0
        var b90 = 0.0
        var overdueSum = 0.0
        val summaries = mutableMapOf<String, CustomerAgeingSummary>()

        grouped.forEach { (custId, list) ->
            val sorted = netReversals(list)
            val buckets = compute(sorted, nowMs)
            b0 += buckets.days0To30
            b31 += buckets.days31To60
            b61 += buckets.days61To90
            b90 += buckets.days90Plus
            overdueSum += buckets.overdueTotal

            val balance = sorted.sumOf { it.debit - it.credit }
            var oldestDays = 0
            if (balance > 0.0001) {
                var remCredit = sorted.sumOf { it.credit.coerceAtLeast(0.0) }
                for (e in sorted) {
                    if (e.debit <= 0.0) continue
                    val covered = minOf(e.debit, remCredit)
                    remCredit -= covered
                    if (e.debit - covered > 0.0001) {
                        oldestDays = ((nowMs - e.createdAtMs) / DAY_MS).coerceAtLeast(0L).toInt()
                        break
                    }
                }
            }
            summaries[custId] = CustomerAgeingSummary(
                customerId = custId,
                balance = balance,
                overdueAmount = buckets.overdueTotal,
                oldestOpenAgeDays = oldestDays
            )
        }
        return AgeingBuckets(b0, b31, b61, b90, overdueSum) to summaries
    }
}

/**
 * Offline-first repository for Phase 3 (CRM & Append-Only Credit Ledger).
 * Balances are strictly computed as SUM(debit - credit); existing rows are never edited or deleted.
 */
class CustomerRepository(
    private val db: RetailCoreDatabase,
    private val eventBus: DomainEventBus? = null
) {

    fun observeCustomers(orgId: String): Flow<List<CustomerEntity>> =
        db.customerDao().observeActive(orgId)

    fun observeBalances(orgId: String): Flow<List<CustomerBalanceSummary>> =
        db.creditLedgerDao().observeBalances(orgId)

    fun observeTotalReceivables(orgId: String): Flow<Double> =
        db.creditLedgerDao().observeTotalReceivables(orgId)

    fun observeCustomerLedger(orgId: String, customerId: String): Flow<List<CreditLedgerEntity>> =
        db.creditLedgerDao().observeByCustomer(orgId, customerId)

    fun observeAllLedgerAsc(orgId: String): Flow<List<CreditLedgerEntity>> =
        db.creditLedgerDao().observeAllAsc(orgId)

    fun observeReminders(orgId: String): Flow<List<CreditReminderEntity>> =
        db.creditReminderDao().observeAll(orgId)

    suspend fun getCustomerLedgerAsc(orgId: String, customerId: String): List<CreditLedgerEntity> =
        db.creditLedgerDao().getByCustomerAsc(orgId, customerId)

    suspend fun loadSaleDetailForLedger(
        orgId: String,
        billSaleId: String,
        refId: String
    ): SaleDetail? {
        val sale = if (billSaleId.isNotBlank()) {
            db.saleDao().getSaleById(billSaleId)
        } else if (refId.isNotBlank()) {
            db.saleDao().getSaleByInvoiceNo(orgId, refId)
        } else null
        sale ?: return null
        return SaleDetail(
            sale = sale,
            items = db.saleDao().getItemsForSale(sale.id),
            payments = db.saleDao().getPaymentsForSale(sale.id)
        )
    }

    suspend fun getCustomerBalance(orgId: String, customerId: String): Double =
        db.creditLedgerDao().getCustomerBalance(orgId, customerId)

    suspend fun findByCodeOrPhone(orgId: String, code: String): CustomerEntity? =
        db.customerDao().findByCodeOrPhone(orgId, code.trim())

    suspend fun saveCustomer(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        input: CustomerInput
    ): Result<CustomerEntity> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_SALE_AND_COLLECT)
        val cleanName = input.name.trim()
        require(cleanName.length >= 2) { "Customer name must be at least 2 characters." }
        ValidationGuards.requireFiniteNonNegative(input.creditLimit, "Credit limit")
        ValidationGuards.requireFiniteInRange(input.defaultDiscountPercent, 0.0, 100.0, "Discount")
        ValidationGuards.requireFiniteNonNegative(input.openingBalance, "Opening balance")
        ValidationGuards.requireFiniteNonNegative(input.openingAdvance, "Opening advance")
        require(!(input.openingBalance > 0.0 && input.openingAdvance > 0.0)) {
            "Enter either an opening receivable or an opening advance, not both."
        }
        require(input.defaultDueDays >= 0) { "Due days cannot be negative." }

        val now = System.currentTimeMillis()
        val cleanPhone = input.phone.trim()
        val cleanPhoneDigits = normalizePhoneDigits(cleanPhone)
        val requestedCode = input.customerCode.trim().uppercase()

        db.withTransaction {
            val excludeId = input.existingId.orEmpty()
            if (cleanPhoneDigits.length >= 6) {
                val phoneDup = db.customerDao().getAllByOrg(orgId)
                    .firstOrNull { it.id != excludeId && normalizePhoneDigits(it.phone) == cleanPhoneDigits }
                require(phoneDup == null) {
                    val hint = if (phoneDup?.status == "ARCHIVED") " (archived — restore instead)" else ""
                    "Mobile '$cleanPhone' is already registered to '${phoneDup?.name}' (${phoneDup?.customerCode})$hint."
                }
            }

            if (input.existingId == null) {
                val existingCodes = db.customerDao().getAllCustomerCodes(orgId)
                val code = if (requestedCode.isNotBlank()) {
                    require(requestedCode.length in 2..24) { "Customer code must be 2–24 characters." }
                    val codeDup = db.customerDao().findByCodeAnyStatus(orgId, requestedCode)
                    require(codeDup == null) {
                        val hint = if (codeDup?.status == "ARCHIVED") " (archived)" else ""
                        "Customer code '$requestedCode' is already used by '${codeDup?.name}'$hint."
                    }
                    requestedCode
                } else {
                    val maxSeq = existingCodes
                        .filter { it.startsWith("CUST-", ignoreCase = true) }
                        .mapNotNull { it.substringAfterLast('-').toIntOrNull() }
                        .maxOrNull() ?: 0
                    "CUST-${(maxSeq + 1).toString().padStart(4, '0')}"
                }
                val custId = "cus_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                val customer = CustomerEntity(
                    id = custId,
                    orgId = orgId,
                    customerCode = code,
                    name = cleanName,
                    companyName = input.companyName.trim().take(120),
                    identityTitle = input.identityTitle.trim().take(80),
                    phone = cleanPhone,
                    email = input.email.trim(),
                    address = input.address.trim(),
                    gstin = input.gstin.trim().uppercase(),
                    dobText = input.dobText.trim(),
                    segment = input.segment.uppercase(),
                    creditLimit = input.creditLimit,
                    defaultDiscountPercent = input.defaultDiscountPercent,
                    defaultDueDays = input.defaultDueDays,
                    reminderConsent = input.reminderConsent,
                    photoPath = input.photoPath,
                    overdueChargeEnabled = input.overdueChargeEnabled,
                    autoCreditSmsEnabled = input.autoCreditSmsEnabled,
                    creditSmsPresetId = input.creditSmsPresetId.trim(),
                    notes = input.notes.trim(),
                    status = "ACTIVE",
                    createdAtMs = now,
                    updatedAtMs = now
                )
                db.customerDao().insert(customer)

                if (input.openingBalance > 0.0) {
                    val dueMs = now + input.defaultDueDays.toLong() * 86_400_000L
                    db.creditLedgerDao().append(
                        CreditLedgerEntity(
                            id = "cl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                            idempotencyKey = "cust_opening_$custId",
                            orgId = orgId,
                            branchId = branchId,
                            customerId = custId,
                            customerName = customer.name,
                            entryType = "OPENING",
                            refId = code,
                            debit = input.openingBalance,
                            credit = 0.0,
                            paymentMode = "",
                            dueDateMs = dueMs,
                            note = "Opening credit balance",
                            employeeId = actor.id,
                            employeeName = actor.displayName,
                            createdAtMs = now
                        )
                    )
                } else if (input.openingAdvance > 0.0) {
                    db.creditLedgerDao().append(
                        CreditLedgerEntity(
                            id = "cl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                            idempotencyKey = "cust_open_adv_$custId",
                            orgId = orgId,
                            branchId = branchId,
                            customerId = custId,
                            customerName = customer.name,
                            entryType = "ADVANCE",
                            refId = code,
                            debit = 0.0,
                            credit = input.openingAdvance,
                            paymentMode = "OPENING",
                            dueDateMs = 0L,
                            note = "Opening prepaid advance",
                            employeeId = actor.id,
                            employeeName = actor.displayName,
                            createdAtMs = now
                        )
                    )
                }
                appendAudit(orgId, branchId, actor, "CUSTOMER_ADDED", "CUSTOMER", custId, "Added '$cleanName' ($code, limit ${input.creditLimit})", now)
                customer
            } else {
                val existing = db.customerDao().getById(input.existingId) ?: error("Customer not found.")
                ValidationGuards.requireSameOrg(existing.orgId, orgId, "Customer")
                if (input.creditLimit != existing.creditLimit) {
                    requirePermission(actor.role, Permission.CREDIT_LIMIT_OVERRIDE)
                }
                val finalCode = requestedCode.ifBlank { existing.customerCode }
                if (!finalCode.equals(existing.customerCode, ignoreCase = true)) {
                    require(finalCode.length in 2..24) { "Customer code must be 2–24 characters." }
                    val codeDup = db.customerDao().findByCodeAnyStatus(orgId, finalCode, existing.id)
                    require(codeDup == null) {
                        val hint = if (codeDup?.status == "ARCHIVED") " (archived)" else ""
                        "Customer code '$finalCode' is already used by '${codeDup?.name}'$hint."
                    }
                }
                val updated = existing.copy(
                    customerCode = finalCode,
                    name = cleanName,
                    companyName = input.companyName.trim().take(120),
                    identityTitle = input.identityTitle.trim().take(80),
                    phone = cleanPhone,
                    email = input.email.trim(),
                    address = input.address.trim(),
                    gstin = input.gstin.trim().uppercase(),
                    dobText = input.dobText.trim(),
                    segment = input.segment.uppercase(),
                    creditLimit = input.creditLimit,
                    defaultDiscountPercent = input.defaultDiscountPercent,
                    defaultDueDays = input.defaultDueDays,
                    reminderConsent = input.reminderConsent,
                    photoPath = input.photoPath,
                    overdueChargeEnabled = input.overdueChargeEnabled,
                    autoCreditSmsEnabled = input.autoCreditSmsEnabled,
                    creditSmsPresetId = input.creditSmsPresetId.trim(),
                    notes = input.notes.trim(),
                    updatedAtMs = now
                )
                db.customerDao().update(updated)
                appendAudit(orgId, branchId, actor, "CUSTOMER_UPDATED", "CUSTOMER", updated.id, "Updated '${updated.name}' (${updated.customerCode})", now)
                updated
            }
        }
    }

    suspend fun archiveCustomer(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customer: CustomerEntity
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_LIMIT_OVERRIDE)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = db.customerDao().getById(customer.id) ?: error("Customer not found.")
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Customer")
            val bal = db.creditLedgerDao().getCustomerBalance(orgId, customer.id)
            require(kotlin.math.abs(bal) < 0.01) {
                "Settle outstanding balance before archiving ${customer.name}."
            }
            db.customerDao().archive(customer.id, now)
            appendAudit(orgId, branchId, actor, "CUSTOMER_ARCHIVED", "CUSTOMER", customer.id, "Archived '${customer.name}' (${customer.customerCode})", now)
        }
    }

    suspend fun restoreCustomer(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_LIMIT_OVERRIDE)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = db.customerDao().getById(customerId) ?: error("Customer not found.")
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Customer")
            db.customerDao().restore(customerId, now)
            appendAudit(orgId, branchId, actor, "CUSTOMER_RESTORED", "CUSTOMER", customerId, "Restored '${existing.name}' (${existing.customerCode})", now)
        }
    }

    /**
     * Records a credit sale debit enforcing the customer's credit limit unless actor has CREDIT_LIMIT_OVERRIDE
     * and explicitly overrides it.
     */
    suspend fun recordCreditSale(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        amount: Double,
        invoiceRef: String,
        dueDaysOverride: Int? = null,
        note: String = "",
        allowLimitOverride: Boolean = false,
        idempotencyKey: String = "sale_cr_${customerId}_${UUID.randomUUID().toString().take(10)}",
        createdAtMs: Long = System.currentTimeMillis(),
        attachmentPath: String = "",
        attachmentLabel: String = ""
    ): Result<Double> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_SALE_AND_COLLECT)
        ValidationGuards.requireFinitePositive(amount, "Credit amount")
        db.withTransaction {
            val customer = db.customerDao().getById(customerId) ?: error("Customer not found.")
            ValidationGuards.requireSameOrg(customer.orgId, orgId, "Customer")
            check(customer.status == "ACTIVE") {
                "Customer '${customer.name}' is archived. Restore them before recording a credit sale."
            }
            val currentBal = db.creditLedgerDao().getCustomerBalance(orgId, customerId)
            val projected = currentBal + amount
            if (customer.creditLimit > 0.0 && projected > customer.creditLimit) {
                check(allowLimitOverride && RbacPolicy.hasPermission(EmployeeRole.fromRaw(actor.role), Permission.CREDIT_LIMIT_OVERRIDE)) {
                    "Exceeds credit limit (${customer.creditLimit}). Projected due: $projected. Manager/Owner override required."
                }
            }
            val dueDays = (dueDaysOverride ?: customer.defaultDueDays).coerceAtLeast(0)
            val dueMs = createdAtMs + dueDays.toLong() * 86_400_000L
            val cleanRef = invoiceRef.trim()
            val matchedSale = if (cleanRef.isNotBlank()) db.saleDao().getSaleByInvoiceNo(orgId, cleanRef) else null
            db.creditLedgerDao().append(
                CreditLedgerEntity(
                    id = "cl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    idempotencyKey = idempotencyKey,
                    orgId = orgId,
                    branchId = branchId,
                    customerId = customerId,
                    customerName = customer.name,
                    entryType = "SALE_CREDIT",
                    refId = cleanRef.ifBlank { idempotencyKey },
                    debit = amount,
                    credit = 0.0,
                    paymentMode = "CREDIT",
                    dueDateMs = dueMs,
                    note = note.trim().ifBlank { "Credit sale $cleanRef".trim() },
                    billSaleId = matchedSale?.id.orEmpty(),
                    billInvoiceNo = matchedSale?.invoiceNo.orEmpty(),
                    attachmentPath = attachmentPath,
                    attachmentLabel = attachmentLabel.ifBlank {
                        when {
                            matchedSale != null -> "POS Bill ${matchedSale.invoiceNo}"
                            attachmentPath.isNotBlank() -> "Attached bill"
                            else -> ""
                        }
                    },
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    createdAtMs = createdAtMs
                )
            )
            appendAudit(
                orgId, branchId, actor, "CREDIT_SALE_POSTED", "CUSTOMER", customerId,
                "Debited $amount to ${customer.name} (ref=$invoiceRef, new bal=$projected)", createdAtMs
            )
            projected
        }
    }

    /**
     * Records a partial, full, or advance payment (credit entry).
     */
    suspend fun recordPayment(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        amount: Double,
        paymentMode: String,
        isAdvance: Boolean = false,
        note: String = "",
        idempotencyKey: String = "pay_${customerId}_${UUID.randomUUID().toString().take(10)}",
        createdAtMs: Long = System.currentTimeMillis(),
        attachmentPath: String = "",
        attachmentLabel: String = "",
        referenceNo: String = ""
    ): Result<Double> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_SALE_AND_COLLECT)
        ValidationGuards.requireFinitePositive(amount, "Payment amount")
        val newBalance = db.withTransaction {
            val customer = db.customerDao().getById(customerId) ?: error("Customer not found.")
            ValidationGuards.requireSameOrg(customer.orgId, orgId, "Customer")
            val entryType = if (isAdvance) "ADVANCE" else "PAYMENT"
            val cleanRef = referenceNo.trim()
            db.creditLedgerDao().append(
                CreditLedgerEntity(
                    id = "cl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    idempotencyKey = idempotencyKey,
                    orgId = orgId,
                    branchId = branchId,
                    customerId = customerId,
                    customerName = customer.name,
                    entryType = entryType,
                    refId = cleanRef.ifBlank { idempotencyKey },
                    debit = 0.0,
                    credit = amount,
                    paymentMode = paymentMode,
                    referenceNo = cleanRef,
                    dueDateMs = 0L,
                    note = note.trim().ifBlank { "${entryType.lowercase().replaceFirstChar { it.uppercase() }} via $paymentMode" },
                    attachmentPath = attachmentPath,
                    attachmentLabel = attachmentLabel.ifBlank { if (attachmentPath.isNotBlank()) "Payment proof" else "" },
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    createdAtMs = createdAtMs
                )
            )
            val newBal = db.creditLedgerDao().getCustomerBalance(orgId, customerId)
            appendAudit(
                orgId, branchId, actor, "CREDIT_PAYMENT", "CUSTOMER", customerId,
                "Received $amount from ${customer.name} via $paymentMode (new bal=$newBal)", createdAtMs
            )
            newBal
        }
        eventBus?.emit(
            DomainEvent.CustomerPaymentRecorded(
                orgId = orgId,
                customerId = customerId,
                amount = amount,
                paymentMode = paymentMode,
                isAdvance = isAdvance,
                newBalance = newBalance
            )
        )
        newBalance
    }

    /**
     * Manual debit/credit adjustment or refund (Manager/Owner only).
     */
    suspend fun recordAdjustment(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        entryType: String, // ADJUSTMENT or REFUND
        isDebit: Boolean,
        amount: Double,
        note: String,
        attachmentPath: String = "",
        attachmentLabel: String = "",
        createdAtMs: Long = System.currentTimeMillis(),
        paymentMode: String = ""
    ): Result<Double> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_LIMIT_OVERRIDE)
        ValidationGuards.requireFinitePositive(amount, "Amount")
        require(note.trim().length >= 3) { "Provide an audit reason for adjustments/refunds." }
        db.withTransaction {
            val customer = db.customerDao().getById(customerId) ?: error("Customer not found.")
            ValidationGuards.requireSameOrg(customer.orgId, orgId, "Customer")
            val resolvedMode = paymentMode.trim().uppercase().ifBlank {
                if (entryType == "REFUND") "CREDIT_NOTE" else "ADJUST"
            }
            db.creditLedgerDao().append(
                CreditLedgerEntity(
                    id = "cl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    idempotencyKey = "adj_${customerId}_${UUID.randomUUID().toString().take(10)}",
                    orgId = orgId,
                    branchId = branchId,
                    customerId = customerId,
                    customerName = customer.name,
                    entryType = entryType,
                    refId = "MANUAL",
                    debit = if (isDebit) amount else 0.0,
                    credit = if (isDebit) 0.0 else amount,
                    paymentMode = resolvedMode,
                    dueDateMs = 0L,
                    note = note.trim(),
                    attachmentPath = attachmentPath,
                    attachmentLabel = attachmentLabel.ifBlank { if (attachmentPath.isNotBlank()) "Attached slip" else "" },
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    createdAtMs = createdAtMs
                )
            )
            val newBal = db.creditLedgerDao().getCustomerBalance(orgId, customerId)
            appendAudit(
                orgId, branchId, actor, "CREDIT_ADJUSTMENT", "CUSTOMER", customerId,
                "$entryType (${if (isDebit) "+" else "-"}$amount) for ${customer.name}: ${note.trim()}", createdAtMs
            )
            newBal
        }
    }

    /**
     * Strict append-only reversal: appends a compensating REVERSAL entry swapping debit/credit.
     * Existing row stays intact forever.
     */
    suspend fun reverseLedgerEntry(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        originalEntryId: String,
        reason: String
    ): Result<Double> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_LIMIT_OVERRIDE)
        require(reason.trim().length >= 3) { "Enter a reason to reverse this entry." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val orig = db.creditLedgerDao().getById(originalEntryId) ?: error("Ledger entry not found.")
            ValidationGuards.requireSameOrg(orig.orgId, orgId, "Ledger entry")
            check(orig.entryType != "REVERSAL") { "Cannot reverse a reversal entry." }
            val idemKey = "rev_${orig.id}"
            check(!db.creditLedgerDao().existsByIdempotencyKey(idemKey)) {
                "This ledger entry has already been reversed."
            }
            db.creditLedgerDao().append(
                CreditLedgerEntity(
                    id = "cl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    idempotencyKey = idemKey,
                    orgId = orgId,
                    branchId = branchId,
                    customerId = orig.customerId,
                    customerName = orig.customerName,
                    entryType = "REVERSAL",
                    refId = orig.id,
                    debit = orig.credit,
                    credit = orig.debit,
                    paymentMode = orig.paymentMode,
                    dueDateMs = 0L,
                    note = "Reversal of ${orig.entryType}: ${reason.trim()}",
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    createdAtMs = now
                )
            )
            val newBal = db.creditLedgerDao().getCustomerBalance(orgId, orig.customerId)
            appendAudit(
                orgId, branchId, actor, "CREDIT_REVERSAL", "CUSTOMER", orig.customerId,
                "Reversed ${orig.entryType} (${orig.id}) for ${orig.customerName}: ${reason.trim()}", now
            )
            newBal
        }
    }

    suspend fun updateCustomerPhoto(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        photoPath: String
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_SALE_AND_COLLECT)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val cust = db.customerDao().getById(customerId) ?: error("Customer not found.")
            ValidationGuards.requireSameOrg(cust.orgId, orgId, "Customer")
            db.customerDao().updatePhotoPath(customerId, photoPath, now)
            appendAudit(
                orgId, branchId, actor,
                if (photoPath.isBlank()) "CUSTOMER_PHOTO_REMOVED" else "CUSTOMER_PHOTO_UPDATED",
                "CUSTOMER", customerId,
                if (photoPath.isBlank()) "Removed profile photo" else "Updated profile photo",
                now
            )
        }
    }

    suspend fun setCustomerOverdueChargeEnabled(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        enabled: Boolean
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_LIMIT_OVERRIDE)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val cust = db.customerDao().getById(customerId) ?: error("Customer not found.")
            ValidationGuards.requireSameOrg(cust.orgId, orgId, "Customer")
            db.customerDao().updateOverdueChargeEnabled(customerId, enabled, now)
            appendAudit(
                orgId, branchId, actor, "OVERDUE_TOGGLE_UPDATED", "CUSTOMER", customerId,
                "Overdue charges ${if (enabled) "enabled" else "exempted"} for ${cust.name}", now
            )
        }
    }

    suspend fun updateCustomerCreditSmsPrefs(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        autoSmsEnabled: Boolean,
        presetId: String
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_SALE_AND_COLLECT)
        val now = System.currentTimeMillis()
        val cleanPreset = presetId.trim()
        db.withTransaction {
            val cust = db.customerDao().getById(customerId) ?: error("Customer not found.")
            ValidationGuards.requireSameOrg(cust.orgId, orgId, "Customer")
            db.customerDao().updateCreditSmsPrefs(customerId, autoSmsEnabled, cleanPreset, now)
            appendAudit(
                orgId, branchId, actor, "CREDIT_SMS_PREFS_UPDATED", "CUSTOMER", customerId,
                "Auto Credit SMS ${if (autoSmsEnabled) "enabled" else "disabled"} (preset=${cleanPreset.ifBlank { "default" }}) for ${cust.name}",
                now
            )
        }
    }

    /**
     * Batch-updates auto-credit SMS opt-in and/or preset selection for multiple customers.
     * Pass null for [autoSmsEnabled] or [presetId] to leave that field unchanged.
     */
    suspend fun batchUpdateCreditSmsPrefs(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerIds: List<String>,
        autoSmsEnabled: Boolean?,
        presetId: String?
    ): Result<Int> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_SALE_AND_COLLECT)
        val uniqueIds = customerIds.distinct().filter { it.isNotBlank() }
        require(uniqueIds.isNotEmpty()) { "Select at least one customer." }
        require(autoSmsEnabled != null || presetId != null) { "Choose an SMS toggle or preset to apply." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            uniqueIds.chunked(500).forEach { chunk ->
                if (autoSmsEnabled != null) {
                    db.customerDao().batchUpdateAutoCreditSms(chunk, autoSmsEnabled, now)
                }
                if (presetId != null) {
                    db.customerDao().batchUpdateCreditSmsPreset(chunk, presetId.trim(), now)
                }
            }
            val desc = buildString {
                append("Batch SMS update (${uniqueIds.size} customer(s))")
                if (autoSmsEnabled != null) append(" · autoSms=$autoSmsEnabled")
                if (presetId != null) append(" · preset=${presetId.ifBlank { "default" }}")
            }
            appendAudit(orgId, branchId, actor, "CREDIT_SMS_BATCH_UPDATED", "CUSTOMER", orgId, desc, now)
        }
        uniqueIds.size
    }

    suspend fun setAutoCreditSmsForAll(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        enabled: Boolean
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_SALE_AND_COLLECT)
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.customerDao().setAutoCreditSmsForAll(orgId, enabled, now)
            appendAudit(
                orgId, branchId, actor, "CREDIT_SMS_ALL_TOGGLED", "CUSTOMER", orgId,
                "Auto Credit SMS ${if (enabled) "enabled" else "disabled"} for all active customers",
                now
            )
        }
    }

    /**
     * Atomically appends immutable `OVERDUE_CHARGE` debit rows for each eligible preview.
     * Protected by unique `OVERDUE:<customerId>:<cycleKey>` idempotency keys so the same
     * billing cycle can never be double-charged.
     */
    suspend fun postOverdueChargesBatch(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        previews: List<OverdueChargePreview>,
        currencySymbol: String = "₹",
        createdAtMs: Long = System.currentTimeMillis()
    ): Result<OverduePostSummary> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_LIMIT_OVERRIDE)
        var posted = 0
        var skipped = 0
        var total = 0.0
        db.withTransaction {
            for (p in previews) {
                if (!p.canPost) {
                    skipped++
                    continue
                }
                val freshCustomer = db.customerDao().getById(p.customer.id)
                if (freshCustomer == null || freshCustomer.orgId != orgId || !freshCustomer.overdueChargeEnabled) {
                    skipped++
                    continue
                }
                if (db.creditLedgerDao().existsByIdempotencyKey(p.idempotencyKey)) {
                    skipped++
                    continue
                }
                val capNote = if (p.wasCapped) " (capped)" else ""
                val note = "Late fee [${p.cycleKey}] · ${p.daysPastDue}d past due$capNote: " +
                    "flat ${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, p.flatComponent)} + " +
                    "% ${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, p.percentComponent)}"
                db.creditLedgerDao().append(
                    CreditLedgerEntity(
                        id = "cl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        idempotencyKey = p.idempotencyKey,
                        orgId = orgId,
                        branchId = branchId,
                        customerId = freshCustomer.id,
                        customerName = freshCustomer.name,
                        entryType = "OVERDUE_CHARGE",
                        refId = p.cycleKey,
                        debit = p.cappedTotal,
                        credit = 0.0,
                        paymentMode = "",
                        dueDateMs = 0L,
                        note = note,
                        employeeId = actor.id,
                        employeeName = actor.displayName,
                        createdAtMs = createdAtMs
                    )
                )
                appendAudit(
                    orgId, branchId, actor, "OVERDUE_CHARGE_POSTED", "CUSTOMER", freshCustomer.id,
                    "Charged ${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, p.cappedTotal)} (${p.cycleKey}) to ${freshCustomer.name}",
                    createdAtMs
                )
                posted++
                total += p.cappedTotal
            }
        }
        OverduePostSummary(postedCount = posted, skippedCount = skipped, totalCharged = total)
    }

    suspend fun findRecentSentReminder(
        orgId: String,
        customerId: String,
        cooldownHours: Int,
        nowMs: Long = System.currentTimeMillis()
    ): CreditReminderEntity? {
        val sinceMs = nowMs - cooldownHours.coerceAtLeast(1).toLong() * 3_600_000L
        return db.creditReminderDao().findRecentSentForCustomer(orgId, customerId, sinceMs)
    }

    suspend fun queueReminder(
        orgId: String,
        customer: CustomerEntity,
        amountDue: Double,
        message: String,
        channel: String = "SHARE",
        upiLink: String = "",
        status: String = "QUEUED",
        errorDetail: String = "",
        sentAtMs: Long = 0L
    ): Result<CreditReminderEntity> = runGuarded {
        ValidationGuards.requireFinite(amountDue, "Reminder amount")
        require(amountDue > 0.0 || channel.startsWith("RECEIPT")) { "Customer has no outstanding due to remind." }
        val now = System.currentTimeMillis()
        val reminder = CreditReminderEntity(
            id = "rem_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            orgId = orgId,
            customerId = customer.id,
            customerName = customer.name,
            phone = customer.phone,
            amountDue = amountDue,
            message = message.trim(),
            channel = channel,
            status = status,
            upiLink = upiLink,
            errorDetail = errorDetail,
            sentAtMs = sentAtMs,
            scheduledAtMs = now,
            createdAtMs = now
        )
        db.creditReminderDao().insert(reminder)
        if (status == "SENT" || status == "DELIVERED" || status == "SHARED") {
            eventBus?.emit(
                DomainEvent.ReminderSent(
                    orgId = orgId,
                    customerId = customer.id,
                    customerName = customer.name,
                    amountDue = amountDue,
                    channel = channel
                )
            )
        }
        reminder
    }

    suspend fun updateReminderStatus(reminderId: String, status: String) {
        val prev = if (status == "SENT" || status == "DELIVERED" || status == "SHARED") {
            db.creditReminderDao().getById(reminderId)
        } else null
        db.creditReminderDao().updateStatus(reminderId, status)
        if (prev != null && prev.status != status) {
            eventBus?.emit(
                DomainEvent.ReminderSent(
                    orgId = prev.orgId,
                    customerId = prev.customerId,
                    customerName = prev.customerName,
                    amountDue = prev.amountDue,
                    channel = prev.channel
                )
            )
        }
    }

    suspend fun updateReminderStatusDetailed(
        reminderId: String,
        status: String,
        errorDetail: String = "",
        sentAtMs: Long = if (status == "SENT" || status == "DELIVERED" || status == "SHARED") System.currentTimeMillis() else 0L
    ) {
        val prev = if (status == "SENT" || status == "DELIVERED" || status == "SHARED") {
            db.creditReminderDao().getById(reminderId)
        } else null
        db.creditReminderDao().updateStatusDetailed(reminderId, status, errorDetail, sentAtMs)
        if (prev != null && prev.status != status) {
            eventBus?.emit(
                DomainEvent.ReminderSent(
                    orgId = prev.orgId,
                    customerId = prev.customerId,
                    customerName = prev.customerName,
                    amountDue = prev.amountDue,
                    channel = prev.channel
                )
            )
        }
    }

    suspend fun exportCustomersCsv(orgId: String): String {
        val customers = db.customerDao().getAllActive(orgId)
        val sb = StringBuilder()
        sb.appendLine("name,customerCode,phone,email,segment,creditLimit,discountPercent,dueDays,gstin,address,overdueChargeEnabled,autoCreditSmsEnabled,creditSmsPresetId,companyName,identityTitle")
        customers.forEach { c ->
            sb.appendLine(
                listOf(
                    csvEsc(c.name), csvEsc(c.customerCode), csvEsc(c.phone),
                    csvEsc(c.email), csvEsc(c.segment), c.creditLimit,
                    c.defaultDiscountPercent, c.defaultDueDays, csvEsc(c.gstin),
                    csvEsc(c.address), c.overdueChargeEnabled, c.autoCreditSmsEnabled,
                    csvEsc(c.creditSmsPresetId), csvEsc(c.companyName), csvEsc(c.identityTitle)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    suspend fun importCustomersCsv(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        csvContent: String
    ): Result<Int> = runGuarded {
        requirePermission(actor.role, Permission.CREDIT_SALE_AND_COLLECT)
        val lines = csvContent.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        require(lines.size >= 2) { "CSV must include a header row and at least one customer." }
        val existingCodes = db.customerDao().getAllCustomerCodes(orgId).map { it.uppercase() }.toMutableSet()
        val existingPhones = db.customerDao().getAllActive(orgId)
            .map { normalizePhoneDigits(it.phone) }
            .filter { it.length >= 6 }
            .toMutableSet()
        var imported = 0
        for (line in lines.drop(1)) {
            val cols = parseCsvLine(line)
            if (cols.isEmpty()) continue
            val name = cols[0].trim()
            if (name.length < 2) continue
            val code = cols.getOrNull(1).orEmpty().trim()
            val phone = cols.getOrNull(2).orEmpty().trim()
            val phoneDigits = normalizePhoneDigits(phone)
            if ((code.isNotBlank() && code.uppercase() in existingCodes) ||
                (phoneDigits.length >= 6 && phoneDigits in existingPhones)
            ) {
                continue
            }
            val creditLimit = parseCsvNonNegative(cols.getOrNull(5), 0.0) ?: continue
            val discountPct = parseCsvNonNegative(cols.getOrNull(6), 0.0)?.takeIf { it <= 100.0 } ?: continue
            val rawDueDays = cols.getOrNull(7)?.trim().orEmpty()
            val dueDays = if (rawDueDays.isEmpty()) 15 else rawDueDays.toIntOrNull()?.takeIf { it in 0..365 } ?: continue
            val input = CustomerInput(
                customerCode = code,
                name = name,
                phone = phone,
                email = cols.getOrNull(3).orEmpty().trim(),
                segment = cols.getOrNull(4).orEmpty().ifBlank { "REGULAR" },
                creditLimit = creditLimit,
                defaultDiscountPercent = discountPct,
                defaultDueDays = dueDays,
                gstin = cols.getOrNull(8).orEmpty().trim(),
                address = cols.getOrNull(9).orEmpty().trim(),
                overdueChargeEnabled = cols.getOrNull(10)?.toBooleanStrictOrNull() ?: true,
                autoCreditSmsEnabled = cols.getOrNull(11)?.toBooleanStrictOrNull() ?: true,
                creditSmsPresetId = cols.getOrNull(12).orEmpty().trim(),
                companyName = cols.getOrNull(13).orEmpty().trim().take(120),
                identityTitle = cols.getOrNull(14).orEmpty().trim().take(80)
            )
            if (saveCustomer(orgId, branchId, actor, input).isSuccess) {
                imported++
                if (code.isNotBlank()) existingCodes.add(code.uppercase())
                if (phoneDigits.length >= 6) existingPhones.add(phoneDigits)
            }
        }
        imported
    }

    private suspend fun appendAudit(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        action: String,
        entityType: String,
        entityId: String,
        details: String,
        now: Long
    ) {
        db.auditLogDao().append(
            AuditLogEntity(
                id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                idempotencyKey = ValidationGuards.uniqueAuditKey(action, entityId, now),
                orgId = orgId,
                branchId = branchId,
                employeeId = actor.id,
                employeeName = actor.displayName,
                action = action,
                entityType = entityType,
                entityId = entityId,
                details = details,
                syncState = "LOCAL",
                createdAtMs = now
            )
        )
    }

    private fun requirePermission(roleRaw: String, perm: Permission) {
        val role = EmployeeRole.fromRaw(roleRaw)
        check(RbacPolicy.hasPermission(role, perm)) {
            "Role ${role.label} does not have permission for this action."
        }
    }

    private suspend fun <T> runGuarded(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun csvEsc(raw: String): String =
        if (raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')) "\"${raw.replace("\"", "\"\"")}\"" else raw

    private fun parseCsvNonNegative(raw: String?, defaultVal: Double): Double? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return defaultVal
        val parsed = trimmed.toDoubleOrNull() ?: return null
        return if (parsed.isFinite() && parsed >= 0.0) parsed else null
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    cur.append('"'); i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(cur.toString()); cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }
}

/** Lightweight actor projection so repository remains decoupled from Compose/UI classes. */
data class EmployeeEntityProxy(
    val id: String,
    val displayName: String,
    val role: String
)

fun com.example.core.database.EmployeeEntity.toProxy(): EmployeeEntityProxy =
    EmployeeEntityProxy(id = id, displayName = displayName, role = role)
