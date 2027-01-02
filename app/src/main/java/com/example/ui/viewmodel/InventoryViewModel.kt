package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.AgeingBuckets
import com.example.core.data.GrnLineInput
import com.example.core.data.InventoryRepository
import com.example.core.data.PoLineDraft
import com.example.core.data.ProductInput
import com.example.core.data.PurchaseReturnLineInput
import com.example.core.data.SupplierAgeingCalculator
import com.example.core.data.SupplierAgeingSummary
import com.example.core.data.SupplierInput
import com.example.core.data.WeightUnitHelper
import com.example.core.database.EmployeeEntity
import com.example.core.database.InventoryValuationSummary
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.PurchaseOrderEntity
import com.example.core.database.PurchaseOrderItemEntity
import com.example.core.database.StockMovementEntity
import com.example.core.database.SupplierEntity
import com.example.core.database.SupplierLedgerEntity
import com.example.core.config.NegativeStockPolicy
import com.example.core.data.NegativeStockBlockedException
import com.example.core.data.NegativeStockWarningException
import com.example.core.domain.StockShortfall
import com.example.core.domain.UomLookupIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class InventoryViewModel(
    private val repo: InventoryRepository,
    val orgId: String,
    private val onProductSaved: ((String) -> Unit)? = null,
    private val onStockAdjusted: ((String) -> Unit)? = null
) : ViewModel() {

    val products: StateFlow<List<ProductEntity>> = repo.observeProducts(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val variantsByProductId: StateFlow<Map<String, List<ProductVariantEntity>>> = repo.observeAllVariants(orgId)
        .map { list -> list.groupBy { it.productId } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyMap())

    val uomIndex: StateFlow<UomLookupIndex> = repo.observeAllUoms(orgId)
        .distinctUntilChanged()
        .map { UomLookupIndex(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), UomLookupIndex.EMPTY)

    val oversoldProducts: StateFlow<List<ProductEntity>> = products
        .map { list -> list.filter { it.stockQty < 0.0 } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val lowStockProducts: StateFlow<List<ProductEntity>> = repo.observeLowStock(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val expiringProducts: StateFlow<List<ProductEntity>> = repo.observeExpiringProducts(orgId, 30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val valuation: StateFlow<InventoryValuationSummary> = repo.observeValuation(orgId)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(30_000L),
            InventoryValuationSummary(0.0, 0, 0, 0)
        )

    val stockMovements: StateFlow<List<StockMovementEntity>> = repo.observeStockMovements(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val suppliers: StateFlow<List<SupplierEntity>> = repo.observeSuppliers(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val allSuppliers: StateFlow<List<SupplierEntity>> = repo.observeAllSuppliers(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val allSupplierLedgerAsc: StateFlow<List<SupplierLedgerEntity>> = repo.observeAllSupplierLedgerAsc(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    private val supplierAgeingComputation = combine(suppliers, allSupplierLedgerAsc) { sups, entries ->
        SupplierAgeingCalculator.computePerSupplier(sups, entries)
    }.flowOn(Dispatchers.Default)

    val supplierAgeingBuckets: StateFlow<AgeingBuckets> = supplierAgeingComputation
        .map { it.first }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), AgeingBuckets())

    val supplierAgeingMap: StateFlow<Map<String, SupplierAgeingSummary>> = supplierAgeingComputation
        .map { it.second }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyMap())

    val supplierBalances: StateFlow<Map<String, Double>> = repo.observeSupplierBalances(orgId)
        .map { list -> list.associate { it.supplierId to it.balance } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyMap())

    val totalPayables: StateFlow<Double> = repo.observeTotalPayables(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), 0.0)

    val purchaseOrders: StateFlow<List<PurchaseOrderEntity>> = repo.observePurchaseOrders(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun observeSupplierLedger(supplierId: String): Flow<List<SupplierLedgerEntity>> =
        repo.observeSupplierLedger(orgId, supplierId)

    fun saveProduct(branchId: String, actor: EmployeeEntity, input: ProductInput, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveProduct(orgId, branchId, actor, input)
                .onSuccess {
                    _message.value = if (input.existingId == null) "Added '${it.name}'" else "Updated '${it.name}'"
                    onProductSaved?.invoke(it.id)
                    onSaved()
                }
                .onFailure { _message.value = it.message ?: "Failed to save product" }
        }
    }

    fun archiveProduct(branchId: String, actor: EmployeeEntity, product: ProductEntity) {
        viewModelScope.launch {
            repo.archiveProduct(orgId, branchId, actor, product)
                .onSuccess { _message.value = "Archived '${product.name}'" }
                .onFailure { _message.value = it.message ?: "Failed to archive" }
        }
    }

    fun adjustStock(
        branchId: String,
        actor: EmployeeEntity,
        product: ProductEntity,
        refType: String,
        qtyDelta: Double,
        note: String,
        variantId: String = "",
        variantName: String = "",
        negativeStockPolicy: NegativeStockPolicy = NegativeStockPolicy.WARN,
        confirmNegativeStock: Boolean = false,
        onBlocked: (List<StockShortfall>) -> Unit = {},
        onWarn: (List<StockShortfall>) -> Unit = {},
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.adjustStock(
                orgId = orgId,
                branchId = branchId,
                actor = actor,
                productId = product.id,
                refType = refType,
                qtyDelta = qtyDelta,
                note = note,
                variantId = variantId,
                negativeStockPolicy = negativeStockPolicy,
                confirmNegativeStock = confirmNegativeStock
            )
                .onSuccess { newBal ->
                    val label = if (variantName.isNotBlank()) "${product.name} ($variantName)" else product.name
                    _message.value = "Updated $label balance to ${WeightUnitHelper.formatQtyWithUnit(newBal, product.unit)}"
                    onStockAdjusted?.invoke(product.id)
                    onDone()
                }
                .onFailure { err ->
                    when (err) {
                        is NegativeStockBlockedException -> onBlocked(err.shortfalls)
                        is NegativeStockWarningException -> onWarn(err.shortfalls)
                        else -> _message.value = err.message ?: "Adjustment failed"
                    }
                }
        }
    }

    fun saveSupplier(branchId: String, actor: EmployeeEntity, input: SupplierInput, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveSupplier(orgId, branchId, actor, input)
                .onSuccess {
                    _message.value = "Saved supplier '${it.name}'"
                    onSaved()
                }
                .onFailure { _message.value = it.message ?: "Failed to save supplier" }
        }
    }

    fun archiveSupplier(branchId: String, actor: EmployeeEntity, supplier: SupplierEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.archiveSupplier(orgId, branchId, actor, supplier)
                .onSuccess {
                    _message.value = "Archived supplier '${supplier.name}'"
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Unable to archive supplier" }
        }
    }

    fun restoreSupplier(branchId: String, actor: EmployeeEntity, supplierId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.restoreSupplier(orgId, branchId, actor, supplierId)
                .onSuccess {
                    _message.value = "Supplier restored"
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Unable to restore supplier" }
        }
    }

    fun createPurchaseOrder(
        branchId: String,
        branchCode: String,
        actor: EmployeeEntity,
        supplier: SupplierEntity,
        lines: List<PoLineDraft>,
        notes: String,
        supplierInvoiceNo: String = "",
        taxAmount: Double = 0.0,
        discountAmount: Double = 0.0,
        onCreated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.createPurchaseOrder(
                orgId = orgId,
                branchId = branchId,
                branchCode = branchCode,
                actor = actor,
                supplier = supplier,
                lines = lines,
                notes = notes,
                supplierInvoiceNo = supplierInvoiceNo,
                taxAmount = taxAmount,
                discountAmount = discountAmount
            )
                .onSuccess {
                    _message.value = "Created ${it.poNumber}"
                    onCreated()
                }
                .onFailure { _message.value = it.message ?: "Failed to create PO" }
        }
    }

    suspend fun getPoItems(poId: String): List<PurchaseOrderItemEntity> = repo.getPoItems(poId)

    fun updatePurchaseOrder(
        branchId: String,
        actor: EmployeeEntity,
        poId: String,
        supplier: SupplierEntity,
        lines: List<PoLineDraft>,
        notes: String,
        supplierInvoiceNo: String = "",
        taxAmount: Double = 0.0,
        discountAmount: Double = 0.0,
        onUpdated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.updatePurchaseOrder(
                orgId = orgId,
                branchId = branchId,
                actor = actor,
                poId = poId,
                supplier = supplier,
                lines = lines,
                notes = notes,
                supplierInvoiceNo = supplierInvoiceNo,
                taxAmount = taxAmount,
                discountAmount = discountAmount
            )
                .onSuccess {
                    _message.value = "Updated ${it.poNumber}"
                    onUpdated()
                }
                .onFailure { _message.value = it.message ?: "Failed to update PO" }
        }
    }

    fun submitDraftPurchaseOrder(branchId: String, actor: EmployeeEntity, po: PurchaseOrderEntity) {
        viewModelScope.launch {
            repo.submitDraftPurchaseOrder(orgId, branchId, actor, po.id)
                .onSuccess { _message.value = "Submitted ${po.poNumber}" }
                .onFailure { _message.value = it.message ?: "Failed to submit PO" }
        }
    }

    fun cancelPurchaseOrder(branchId: String, actor: EmployeeEntity, po: PurchaseOrderEntity, reason: String = "Cancelled by user") {
        viewModelScope.launch {
            repo.cancelPurchaseOrder(orgId, branchId, actor, po.id, reason)
                .onSuccess { _message.value = "Cancelled ${po.poNumber}" }
                .onFailure { _message.value = it.message ?: "Failed to cancel PO" }
        }
    }

    fun amendPurchaseOrder(branchId: String, actor: EmployeeEntity, po: PurchaseOrderEntity, onAmended: (PurchaseOrderEntity) -> Unit = {}) {
        viewModelScope.launch {
            repo.amendPurchaseOrder(orgId, branchId, actor, po.id)
                .onSuccess { amended ->
                    _message.value = "Amended ${po.poNumber} → ${amended.poNumber} (Draft)"
                    onAmended(amended)
                }
                .onFailure { _message.value = it.message ?: "Failed to amend PO" }
        }
    }

    fun receivePurchaseOrder(
        branchId: String,
        actor: EmployeeEntity,
        po: PurchaseOrderEntity,
        receiptLines: List<GrnLineInput>? = null,
        supplierInvoiceNo: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.receivePurchaseOrder(orgId, branchId, actor, po.id, receiptLines, supplierInvoiceNo)
                .onSuccess {
                    val label = if (receiptLines != null) "GRN posted for ${po.poNumber}" else "Received ${po.poNumber} into stock & supplier ledger"
                    _message.value = label
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "GRN failed" }
        }
    }

    suspend fun loadPoDetailForLedger(refId: String): Pair<PurchaseOrderEntity, List<PurchaseOrderItemEntity>>? =
        repo.loadPoDetailForLedger(orgId, refId)

    fun recordSupplierPayment(
        branchId: String,
        actor: EmployeeEntity,
        supplier: SupplierEntity,
        amount: Double,
        mode: String,
        note: String,
        attachmentPath: String = "",
        attachmentLabel: String = "",
        createdAtMs: Long = System.currentTimeMillis(),
        refNo: String = "",
        entryType: String = "PAYMENT",
        poNumber: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.recordSupplierPayment(
                orgId = orgId,
                branchId = branchId,
                actor = actor,
                supplier = supplier,
                amount = amount,
                paymentMode = mode,
                note = note,
                attachmentPath = attachmentPath,
                attachmentLabel = attachmentLabel,
                createdAtMs = createdAtMs,
                refNo = refNo,
                entryType = entryType,
                poNumber = poNumber
            )
                .onSuccess {
                    _message.value = "Credit entry recorded for ${supplier.name}"
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Payment failed" }
        }
    }

    fun recordPurchaseReturn(
        branchId: String,
        actor: EmployeeEntity,
        supplier: SupplierEntity,
        lines: List<PurchaseReturnLineInput>,
        reason: String,
        poNumber: String = "",
        refNo: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.recordPurchaseReturn(orgId, branchId, actor, supplier, lines, reason, poNumber, refNo)
                .onSuccess { total ->
                    _message.value = "Purchase return posted (${com.example.core.util.NexusFormatters.formatDecimal2(total)}) for ${supplier.name}"
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Purchase return failed" }
        }
    }

    fun reverseSupplierLedgerEntry(
        branchId: String,
        actor: EmployeeEntity,
        originalEntryId: String,
        reason: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.reverseSupplierLedgerEntry(orgId, branchId, actor, originalEntryId, reason)
                .onSuccess {
                    _message.value = "Reversal entry appended to supplier ledger"
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Reversal failed" }
        }
    }

    fun recordSupplierDebit(
        branchId: String,
        actor: EmployeeEntity,
        supplier: SupplierEntity,
        amount: Double,
        entryType: String = "MANUAL_BILL",
        refNo: String = "",
        mode: String = "CREDIT",
        note: String = "",
        attachmentPath: String = "",
        attachmentLabel: String = "",
        createdAtMs: Long = System.currentTimeMillis(),
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.recordSupplierDebit(
                orgId = orgId,
                branchId = branchId,
                actor = actor,
                supplier = supplier,
                amount = amount,
                entryType = entryType,
                refNo = refNo,
                paymentMode = mode,
                note = note,
                attachmentPath = attachmentPath,
                attachmentLabel = attachmentLabel,
                createdAtMs = createdAtMs
            )
                .onSuccess {
                    _message.value = "Debit bill recorded for ${supplier.name}"
                    onDone()
                }
                .onFailure { _message.value = it.message ?: "Failed to record debit" }
        }
    }

    suspend fun exportCsv(): String = repo.exportProductsCsv(orgId)

    fun importCsv(branchId: String, actor: EmployeeEntity, csvContent: String) {
        viewModelScope.launch {
            repo.importProductsCsvDetailed(orgId, branchId, actor, csvContent)
                .onSuccess { res ->
                    val detail = if (res.skipped > 0) {
                        val sample = res.reasons.take(2).joinToString("; ")
                        "Imported ${res.imported}, skipped ${res.skipped}" + if (sample.isNotBlank()) " ($sample)" else ""
                    } else {
                        "Imported ${res.imported} new product(s) from CSV"
                    }
                    _message.value = detail
                }
                .onFailure { _message.value = it.message ?: "CSV import failed" }
        }
    }
}
