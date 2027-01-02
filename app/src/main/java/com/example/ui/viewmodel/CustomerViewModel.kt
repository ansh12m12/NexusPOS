package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.automation.OverdueChargePreview
import com.example.core.data.AgeingBuckets
import com.example.core.data.CreditAgeingCalculator
import com.example.core.data.CustomerAgeingSummary
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.OverduePostSummary
import com.example.core.data.SaleDetail
import com.example.core.data.toProxy
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CreditReminderEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.EmployeeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CustomerViewModel(
    private val repo: CustomerRepository,
    val orgId: String,
    private val onCustomerChanged: ((String) -> Unit)? = null,
    private val onLedgerChanged: ((String) -> Unit)? = null
) : ViewModel() {

    val customers: StateFlow<List<CustomerEntity>> = repo.observeCustomers(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val balances: StateFlow<Map<String, Double>> = repo.observeBalances(orgId)
        .map { list -> list.associate { it.customerId to it.balance } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyMap())

    val totalReceivables: StateFlow<Double> = repo.observeTotalReceivables(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), 0.0)

    val allLedgerAsc: StateFlow<List<CreditLedgerEntity>> = repo.observeAllLedgerAsc(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    private val ageingComputation = allLedgerAsc
        .map { entries -> CreditAgeingCalculator.computePerCustomer(entries) }
        .flowOn(Dispatchers.Default)

    val overallAgeing: StateFlow<AgeingBuckets> = ageingComputation
        .map { it.first }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), AgeingBuckets())

    val customerAgeingMap: StateFlow<Map<String, CustomerAgeingSummary>> = ageingComputation
        .map { it.second }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyMap())

    val overdueCustomerCount: StateFlow<Int> = customerAgeingMap
        .map { map -> map.values.count { it.overdueAmount > 0.01 } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), 0)

    val reminders: StateFlow<List<CreditReminderEntity>> = repo.observeReminders(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun observeCustomerLedger(customerId: String): Flow<List<CreditLedgerEntity>> =
        repo.observeCustomerLedger(orgId, customerId)

    suspend fun getCustomerLedgerAsc(customerId: String): List<CreditLedgerEntity> =
        repo.getCustomerLedgerAsc(orgId, customerId)

    suspend fun getCustomerBalance(customerId: String): Double =
        repo.getCustomerBalance(orgId, customerId)

    suspend fun loadAttachedSaleDetail(entry: CreditLedgerEntity): SaleDetail? =
        repo.loadSaleDetailForLedger(
            orgId = orgId,
            billSaleId = entry.billSaleId,
            refId = entry.billInvoiceNo.ifBlank { entry.refId }
        )

    fun saveCustomer(branchId: String, actor: EmployeeEntity, input: CustomerInput, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveCustomer(orgId, branchId, actor.toProxy(), input)
                .onSuccess {
                    _message.value = if (input.existingId == null) "Added '${it.name}'" else "Updated '${it.name}'"
                    onCustomerChanged?.invoke(it.id)
                    onSaved()
                }
                .onFailure { _message.value = it.message ?: "Failed to save customer" }
        }
    }

    fun archiveCustomer(branchId: String, actor: EmployeeEntity, customer: CustomerEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.archiveCustomer(orgId, branchId, actor.toProxy(), customer)
                .onSuccess {
                    _message.value = "Archived '${customer.name}'"
                    onCustomerChanged?.invoke(customer.id)
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Unable to archive customer" }
        }
    }

    fun restoreCustomer(branchId: String, actor: EmployeeEntity, customerId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.restoreCustomer(orgId, branchId, actor.toProxy(), customerId)
                .onSuccess {
                    _message.value = "Customer restored"
                    onCustomerChanged?.invoke(customerId)
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Unable to restore customer" }
        }
    }

    fun recordCreditSale(
        branchId: String,
        actor: EmployeeEntity,
        customer: CustomerEntity,
        amount: Double,
        invoiceRef: String,
        dueDaysOverride: Int?,
        note: String,
        allowLimitOverride: Boolean,
        attachmentPath: String = "",
        attachmentLabel: String = "",
        createdAtMs: Long = System.currentTimeMillis(),
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.recordCreditSale(
                orgId = orgId,
                branchId = branchId,
                actor = actor.toProxy(),
                customerId = customer.id,
                amount = amount,
                invoiceRef = invoiceRef,
                dueDaysOverride = dueDaysOverride,
                note = note,
                allowLimitOverride = allowLimitOverride,
                createdAtMs = createdAtMs,
                attachmentPath = attachmentPath,
                attachmentLabel = attachmentLabel
            ).onSuccess {
                _message.value = "Credit debit posted for ${customer.name}"
                onLedgerChanged?.invoke(customer.id)
                onDone()
            }.onFailure { _message.value = it.message ?: "Failed to record credit sale" }
        }
    }

    fun recordPayment(
        branchId: String,
        actor: EmployeeEntity,
        customer: CustomerEntity,
        amount: Double,
        mode: String,
        isAdvance: Boolean,
        note: String,
        attachmentPath: String = "",
        attachmentLabel: String = "",
        createdAtMs: Long = System.currentTimeMillis(),
        referenceNo: String = "",
        onDone: (newBalance: Double) -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.recordPayment(
                orgId = orgId,
                branchId = branchId,
                actor = actor.toProxy(),
                customerId = customer.id,
                amount = amount,
                paymentMode = mode,
                isAdvance = isAdvance,
                note = note,
                createdAtMs = createdAtMs,
                attachmentPath = attachmentPath,
                attachmentLabel = attachmentLabel,
                referenceNo = referenceNo
            )
                .onSuccess { newBal ->
                    _message.value = "Payment recorded for ${customer.name}"
                    onLedgerChanged?.invoke(customer.id)
                    onDone(newBal)
                }
                .onFailure { _message.value = it.message ?: "Payment failed" }
        }
    }

    fun recordAdjustment(
        branchId: String,
        actor: EmployeeEntity,
        customer: CustomerEntity,
        entryType: String,
        isDebit: Boolean,
        amount: Double,
        note: String,
        attachmentPath: String = "",
        attachmentLabel: String = "",
        createdAtMs: Long = System.currentTimeMillis(),
        paymentMode: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.recordAdjustment(
                orgId = orgId,
                branchId = branchId,
                actor = actor.toProxy(),
                customerId = customer.id,
                entryType = entryType,
                isDebit = isDebit,
                amount = amount,
                note = note,
                attachmentPath = attachmentPath,
                attachmentLabel = attachmentLabel,
                createdAtMs = createdAtMs,
                paymentMode = paymentMode
            )
                .onSuccess {
                    _message.value = "$entryType posted for ${customer.name}"
                    onLedgerChanged?.invoke(customer.id)
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Adjustment failed" }
        }
    }

    fun reverseEntry(
        branchId: String,
        actor: EmployeeEntity,
        originalEntryId: String,
        reason: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.reverseLedgerEntry(orgId, branchId, actor.toProxy(), originalEntryId, reason)
                .onSuccess {
                    _message.value = "Reversal entry appended to ledger"
                    onLedgerChanged?.invoke("")
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Reversal failed" }
        }
    }

    fun updateCustomerPhoto(
        branchId: String,
        actor: EmployeeEntity,
        customerId: String,
        photoPath: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.updateCustomerPhoto(orgId, branchId, actor.toProxy(), customerId, photoPath)
                .onSuccess {
                    _message.value = if (photoPath.isBlank()) "Profile photo removed" else "Profile photo updated"
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Unable to update photo" }
        }
    }

    fun setCustomerOverdueChargeEnabled(
        branchId: String,
        actor: EmployeeEntity,
        customerId: String,
        enabled: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.setCustomerOverdueChargeEnabled(orgId, branchId, actor.toProxy(), customerId, enabled)
                .onSuccess {
                    _message.value = if (enabled) "Overdue charges enabled" else "Customer exempted from overdue charges"
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Unable to update overdue setting" }
        }
    }

    fun updateCustomerCreditSmsPrefs(
        branchId: String,
        actor: EmployeeEntity,
        customerId: String,
        autoSmsEnabled: Boolean,
        presetId: String,
        presetLabel: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.updateCustomerCreditSmsPrefs(orgId, branchId, actor.toProxy(), customerId, autoSmsEnabled, presetId)
                .onSuccess {
                    val displayLabel = when {
                        presetId.isBlank() -> "Store Default"
                        !presetLabel.isNullOrBlank() -> presetLabel
                        else -> presetId.replaceFirstChar { it.uppercase() }
                    }
                    _message.value = if (autoSmsEnabled) {
                        "Auto Credit SMS on ($displayLabel)"
                    } else {
                        "Auto Credit SMS turned off for customer"
                    }
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Unable to update SMS preference" }
        }
    }

    fun batchUpdateCreditSmsPrefs(
        branchId: String,
        actor: EmployeeEntity,
        customerIds: List<String>,
        autoSmsEnabled: Boolean?,
        presetId: String?,
        onDone: (Int) -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.batchUpdateCreditSmsPrefs(orgId, branchId, actor.toProxy(), customerIds, autoSmsEnabled, presetId)
                .onSuccess { count ->
                    val statusPart = when (autoSmsEnabled) {
                        true -> "enabled"
                        false -> "disabled"
                        null -> "updated"
                    }
                    _message.value = "Auto Credit SMS $statusPart for $count customer(s)"
                    onDone(count)
                }
                .onFailure { _message.value = it.message ?: "Batch SMS update failed" }
        }
    }

    fun setAutoCreditSmsForAll(
        branchId: String,
        actor: EmployeeEntity,
        enabled: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.setAutoCreditSmsForAll(orgId, branchId, actor.toProxy(), enabled)
                .onSuccess {
                    _message.value = if (enabled) "Auto Credit SMS enabled for all customers" else "Auto Credit SMS disabled for all customers"
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Unable to update all customers" }
        }
    }

    fun postOverdueChargesBatch(
        branchId: String,
        actor: EmployeeEntity,
        previews: List<OverdueChargePreview>,
        currencySymbol: String,
        onDone: (OverduePostSummary) -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.postOverdueChargesBatch(orgId, branchId, actor.toProxy(), previews, currencySymbol)
                .onSuccess { summary ->
                    if (summary.postedCount > 0) {
                        onLedgerChanged?.invoke("")
                    }
                    _message.value = if (summary.postedCount > 0) {
                        "Posted ${summary.postedCount} late fee(s) totalling ${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, summary.totalCharged)}"
                    } else {
                        "No new overdue charges were posted (${summary.skippedCount} skipped)."
                    }
                    onDone(summary)
                }
                .onFailure { _message.value = it.message ?: "Failed to post overdue charges" }
        }
    }

    suspend fun findRecentSentReminder(customerId: String, cooldownHours: Int): CreditReminderEntity? =
        repo.findRecentSentReminder(orgId, customerId, cooldownHours)

    suspend fun recordReminderEntry(
        customer: CustomerEntity,
        amountDue: Double,
        message: String,
        channel: String,
        upiLink: String = "",
        status: String = "QUEUED",
        errorDetail: String = "",
        sentAtMs: Long = 0L
    ): CreditReminderEntity? = repo.queueReminder(
        orgId = orgId,
        customer = customer,
        amountDue = amountDue,
        message = message,
        channel = channel,
        upiLink = upiLink,
        status = status,
        errorDetail = errorDetail,
        sentAtMs = sentAtMs
    ).getOrNull()

    fun queueReminder(
        customer: CustomerEntity,
        amountDue: Double,
        message: String,
        channel: String = "SHARE",
        upiLink: String = ""
    ) {
        viewModelScope.launch {
            repo.queueReminder(orgId, customer, amountDue, message, channel, upiLink)
                .onSuccess { _message.value = "Reminder queued for ${customer.name}" }
                .onFailure { _message.value = it.message ?: "Could not queue reminder" }
        }
    }

    fun updateReminderStatus(reminderId: String, status: String) {
        viewModelScope.launch {
            repo.updateReminderStatus(reminderId, status)
        }
    }

    fun updateReminderStatusDetailed(reminderId: String, status: String, errorDetail: String = "") {
        viewModelScope.launch {
            repo.updateReminderStatusDetailed(reminderId, status, errorDetail)
        }
    }

    suspend fun exportCsv(): String = repo.exportCustomersCsv(orgId)

    fun importCsv(branchId: String, actor: EmployeeEntity, csvContent: String) {
        viewModelScope.launch {
            repo.importCustomersCsv(orgId, branchId, actor.toProxy(), csvContent)
                .onSuccess { count -> _message.value = "Imported $count new customer(s) from CSV" }
                .onFailure { _message.value = it.message ?: "CSV import failed" }
        }
    }
}
