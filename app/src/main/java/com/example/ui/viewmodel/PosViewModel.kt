package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.CartLine
import com.example.core.data.CartTotals
import com.example.core.data.CheckoutResult
import com.example.core.data.CustomerRepository
import com.example.core.data.DiscountType
import com.example.core.data.InventoryRepository
import com.example.core.data.LoyaltyRepository
import com.example.core.data.LoyaltyTierCalculator
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PosPricingEngine
import com.example.core.data.PosRepository
import com.example.core.data.QrVerificationResult
import com.example.core.data.SaleDetail
import com.example.core.data.WeightUnitHelper
import com.example.core.data.round2
import com.example.core.data.toProxy
import com.example.core.database.CashierSalesSummary
import com.example.core.database.CustomerEntity
import com.example.core.database.CustomerPointsSummary
import com.example.core.database.EmployeeEntity
import com.example.core.database.HeldBillEntity
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.security.LoyaltyQrEngine
import com.example.core.database.PaymentSplitSummary
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.SaleEntity
import com.example.core.database.TodaySalesSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PosViewModel(
    private val posRepo: PosRepository,
    private val invRepo: InventoryRepository,
    private val custRepo: CustomerRepository,
    private val orgId: String,
    private val loyaltyRepo: LoyaltyRepository? = null
) : ViewModel() {

    val products: StateFlow<List<ProductEntity>> = invRepo.observeProducts(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val variantsByProductId: StateFlow<Map<String, List<ProductVariantEntity>>> = invRepo.observeAllVariants(orgId)
        .map { list -> list.groupBy { it.productId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val categories: StateFlow<List<String>> = products
        .map { list -> list.map { it.categoryName }.filter { it.isNotBlank() }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = custRepo.observeCustomers(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<SaleEntity>> = posRepo.observeInvoices(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quotesAndOrders: StateFlow<List<SaleEntity>> = posRepo.observeQuotesAndOrders(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val heldBills: StateFlow<List<HeldBillEntity>> = posRepo.observeHeldBills(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todaySummary: StateFlow<TodaySalesSummary> = posRepo.observeTodaySummary(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodaySalesSummary())

    val todayPaymentSplits: StateFlow<List<PaymentSplitSummary>> = posRepo.observeTodayPaymentSplits(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayCashierSummaries: StateFlow<List<CashierSalesSummary>> = posRepo.observeTodayCashierSummaries(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quickTopProducts: StateFlow<List<ProductEntity>> = combine(
        posRepo.observeRecentTopProductIds(orgId, 10),
        products
    ) { topIds, catalog ->
        // Never hide zero or negative stock items — POS always sells unrecorded stock.
        val byId = catalog.associateBy { it.id }
        val ranked = topIds.mapNotNull { byId[it] }
        if (ranked.isNotEmpty()) {
            val remaining = catalog.filterNot { p -> ranked.any { it.id == p.id } }
            (ranked + remaining).take(10)
        } else {
            catalog.take(10)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customerBalances: StateFlow<Map<String, Double>> = custRepo.observeBalances(orgId)
        .combine(MutableStateFlow(Unit)) { list, _ -> list.associate { it.customerId to it.balance } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val loyaltyConfig: StateFlow<LoyaltyConfigEntity?> = (loyaltyRepo?.observeConfig(orgId) ?: MutableStateFlow(null))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val customerPointsMap: StateFlow<Map<String, CustomerPointsSummary>> = (loyaltyRepo?.observeCustomerSummaries(orgId) ?: MutableStateFlow(emptyList()))
        .map { list -> list.associateBy { it.customerId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _scannedCardTokenId = MutableStateFlow("")
    val scannedCardTokenId: StateFlow<String> = _scannedCardTokenId.asStateFlow()

    private val _cartLines = MutableStateFlow<List<CartLine>>(emptyList())
    val cartLines: StateFlow<List<CartLine>> = _cartLines.asStateFlow()

    private val _selectedCustomer = MutableStateFlow<CustomerEntity?>(null)
    val selectedCustomer: StateFlow<CustomerEntity?> = _selectedCustomer.asStateFlow()

    private val _invoiceDiscountType = MutableStateFlow(DiscountType.FIXED)
    val invoiceDiscountType: StateFlow<DiscountType> = _invoiceDiscountType.asStateFlow()

    private val _invoiceDiscountValue = MutableStateFlow(0.0)
    val invoiceDiscountValue: StateFlow<Double> = _invoiceDiscountValue.asStateFlow()

    private val _taxInclusive = MutableStateFlow(false)
    val taxInclusive: StateFlow<Boolean> = _taxInclusive.asStateFlow()

    private val _cartNotes = MutableStateFlow("")
    val cartNotes: StateFlow<String> = _cartNotes.asStateFlow()

    val cartTotals: StateFlow<CartTotals> = combine(
        _cartLines,
        _invoiceDiscountType,
        _invoiceDiscountValue,
        _taxInclusive
    ) { lines, dType, dVal, inclusive ->
        PosPricingEngine.compute(lines, dType, dVal, inclusive)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PosPricingEngine.compute(emptyList()))

    private val _activeReceipt = MutableStateFlow<SaleDetail?>(null)
    val activeReceipt: StateFlow<SaleDetail?> = _activeReceipt.asStateFlow()

    private val _lastChangeDue = MutableStateFlow(0.0)
    val lastChangeDue: StateFlow<Double> = _lastChangeDue.asStateFlow()

    fun addProduct(product: ProductEntity, qtyToAdd: Double = 1.0) {
        val current = _cartLines.value.toMutableList()
        val targetKey = product.id
        val idx = current.indexOfFirst { it.lineKey == targetKey }
        if (idx >= 0) {
            val old = current[idx]
            current[idx] = old.copy(
                qty = WeightUnitHelper.round3(old.qty + qtyToAdd),
                maxAvailableStock = product.stockQty
            )
        } else {
            current.add(
                CartLine(
                    productId = product.id,
                    productName = product.name,
                    sku = product.sku,
                    hsnCode = product.hsnCode,
                    unit = product.unit,
                    qty = WeightUnitHelper.round3(qtyToAdd),
                    unitCost = product.purchasePrice,
                    unitPrice = product.sellingPrice,
                    taxRatePercent = product.taxRatePercent,
                    maxAvailableStock = product.stockQty,
                    sellByWeight = WeightUnitHelper.isWeightedProduct(product.unit, product.sellByWeight)
                )
            )
        }
        _cartLines.value = current
    }

    fun addVariant(product: ProductEntity, variant: ProductVariantEntity, qtyToAdd: Double = 1.0) {
        val current = _cartLines.value.toMutableList()
        val targetKey = "${product.id}::${variant.id}"
        val idx = current.indexOfFirst { it.lineKey == targetKey }
        val effectiveUnit = variant.unit.ifBlank { product.unit }
        val isWeighted = WeightUnitHelper.isWeightedProduct(effectiveUnit, product.sellByWeight)
        if (idx >= 0) {
            val old = current[idx]
            current[idx] = old.copy(
                qty = WeightUnitHelper.round3(old.qty + qtyToAdd),
                maxAvailableStock = variant.stockQty
            )
        } else {
            current.add(
                CartLine(
                    productId = product.id,
                    productName = product.name,
                    sku = variant.sku.ifBlank { product.sku },
                    hsnCode = product.hsnCode,
                    unit = effectiveUnit,
                    qty = WeightUnitHelper.round3(qtyToAdd),
                    unitCost = variant.purchasePrice,
                    unitPrice = variant.sellingPrice,
                    taxRatePercent = product.taxRatePercent,
                    maxAvailableStock = variant.stockQty,
                    variantId = variant.id,
                    variantName = variant.variantName,
                    sellByWeight = isWeighted
                )
            )
        }
        _cartLines.value = current
    }

    fun scanOrLookupAndAdd(code: String, onMessage: (String) -> Unit) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            if (LoyaltyQrEngine.isLoyaltyQr(clean) && loyaltyRepo != null) {
                when (val check = loyaltyRepo.verifyQrOffline(orgId, clean)) {
                    is QrVerificationResult.Valid -> {
                        selectCustomer(check.customer)
                        _scannedCardTokenId.value = check.card.tokenId
                        onMessage("QR Verified: ${check.customer.name} · ${check.tierInfo.tier.label} (${check.pointsBalance} pts)")
                    }
                    is QrVerificationResult.Invalid -> {
                        onMessage("QR Rejected: ${check.reason}")
                    }
                }
                return@launch
            }
            val matchedVariant = invRepo.findVariantByBarcodeOrSku(orgId, clean)
            if (matchedVariant != null) {
                val parent = products.value.firstOrNull { it.id == matchedVariant.productId }
                if (parent != null) {
                    addVariant(parent, matchedVariant, 1.0)
                    onMessage("Added ${parent.name} (${matchedVariant.variantName}) to cart")
                    return@launch
                }
            }
            val prod = invRepo.findByBarcodeOrSku(orgId, clean)
                ?: products.value.firstOrNull {
                    it.barcode.equals(clean, true) || it.sku.equals(clean, true)
                }
            if (prod != null) {
                addProduct(prod, 1.0)
                onMessage("Added ${prod.name} to cart")
                return@launch
            }
            val cust = custRepo.findByCodeOrPhone(orgId, clean)
            if (cust != null) {
                selectCustomer(cust)
                _scannedCardTokenId.value = ""
                onMessage("Attached customer: ${cust.name}")
                return@launch
            }
            onMessage("No product or customer found for '$clean'")
        }
    }

    fun updateLineQty(lineKeyOrProductId: String, newQty: Double) {
        if (newQty <= 0.0) {
            removeLine(lineKeyOrProductId)
            return
        }
        val cleanQty = WeightUnitHelper.round3(newQty)
        _cartLines.value = _cartLines.value.map {
            if (it.lineKey == lineKeyOrProductId || it.productId == lineKeyOrProductId) {
                it.copy(qty = cleanQty)
            } else it
        }
    }

    fun updateLineDetails(
        lineKeyOrProductId: String,
        newQty: Double,
        newUnitPrice: Double,
        discountType: DiscountType,
        discountValue: Double
    ) {
        if (newQty <= 0.0) {
            removeLine(lineKeyOrProductId)
            return
        }
        val cleanQty = WeightUnitHelper.round3(newQty)
        _cartLines.value = _cartLines.value.map {
            if (it.lineKey == lineKeyOrProductId || it.productId == lineKeyOrProductId) {
                it.copy(
                    qty = cleanQty,
                    unitPrice = newUnitPrice.coerceAtLeast(0.0),
                    discountType = discountType,
                    discountValue = discountValue.coerceAtLeast(0.0)
                )
            } else it
        }
    }

    fun removeLine(lineKeyOrProductId: String) {
        _cartLines.value = _cartLines.value.filterNot {
            it.lineKey == lineKeyOrProductId || it.productId == lineKeyOrProductId
        }
    }

    fun selectCustomer(customer: CustomerEntity?) {
        _selectedCustomer.value = customer
        if (customer != null && customer.defaultDiscountPercent > 0.0 && _invoiceDiscountValue.value == 0.0) {
            _invoiceDiscountType.value = DiscountType.PERCENT
            _invoiceDiscountValue.value = customer.defaultDiscountPercent
        }
    }

    fun setInvoiceDiscount(type: DiscountType, value: Double) {
        _invoiceDiscountType.value = type
        _invoiceDiscountValue.value = value.coerceAtLeast(0.0)
    }

    fun setTaxInclusive(inclusive: Boolean) {
        _taxInclusive.value = inclusive
    }

    fun setCartNotes(notes: String) {
        _cartNotes.value = notes
    }

    fun clearCart() {
        _cartLines.value = emptyList()
        _selectedCustomer.value = null
        _scannedCardTokenId.value = ""
        _invoiceDiscountType.value = DiscountType.FIXED
        _invoiceDiscountValue.value = 0.0
        _cartNotes.value = ""
    }

    fun checkout(
        branchId: String,
        branchCode: String,
        actor: EmployeeEntity,
        docType: String,
        payments: List<PaymentTenderInput>,
        allowCreditOverride: Boolean,
        redeemPointsCount: Int = 0,
        extraNote: String = "",
        onResult: (Result<CheckoutResult>) -> Unit
    ) {
        viewModelScope.launch {
            val cust = _selectedCustomer.value
            val tokenId = _scannedCardTokenId.value
            val cfg = loyaltyConfig.value
            val redeemDiscount = if (docType == "INVOICE" && cust != null && loyaltyRepo != null && redeemPointsCount > 0 && cfg != null) {
                round2(redeemPointsCount * cfg.redeemValuePerPoint)
            } else 0.0

            val baseTotals = cartTotals.value
            val effectiveDiscType = if (redeemDiscount > 0.0) DiscountType.FIXED else _invoiceDiscountType.value
            val effectiveDiscValue = if (redeemDiscount > 0.0) {
                round2(baseTotals.invoiceDiscountTotal + redeemDiscount)
            } else _invoiceDiscountValue.value

            val composedNotes = buildList {
                if (_cartNotes.value.isNotBlank()) add(_cartNotes.value.trim())
                if (extraNote.isNotBlank()) add(extraNote.trim())
                if (redeemPointsCount > 0) add("[Redeemed $redeemPointsCount pts]")
            }.joinToString(" · ")

            val result = posRepo.completeSale(
                orgId = orgId,
                branchId = branchId,
                branchCode = branchCode,
                actor = actor.toProxy(),
                cartLines = _cartLines.value,
                docType = docType,
                customerId = cust?.id.orEmpty(),
                customerName = cust?.name ?: "Walk-in Customer",
                invoiceDiscountType = effectiveDiscType,
                invoiceDiscountValue = effectiveDiscValue,
                taxInclusive = _taxInclusive.value,
                payments = payments,
                allowCreditOverride = allowCreditOverride,
                notes = composedNotes
            )
            result.onSuccess { res ->
                if (docType == "INVOICE" && cust != null && loyaltyRepo != null) {
                    if (redeemPointsCount > 0) {
                        loyaltyRepo.redeemPoints(
                            orgId = orgId,
                            branchId = branchId,
                            actor = actor.toProxy(),
                            customerId = cust.id,
                            customerName = cust.name,
                            pointsToRedeem = redeemPointsCount,
                            billAmount = baseTotals.grandTotal,
                            invoiceRef = res.detail.sale.invoiceNo
                        )
                    }
                    loyaltyRepo.earnPointsForSale(
                        orgId = orgId,
                        branchId = branchId,
                        actor = actor.toProxy(),
                        customerId = cust.id,
                        customerName = cust.name,
                        billAmount = res.detail.sale.grandTotal,
                        invoiceRef = res.detail.sale.invoiceNo,
                        cardTokenId = tokenId
                    )
                }
                clearCart()
                _lastChangeDue.value = res.changeDue
                _activeReceipt.value = res.detail
            }
            onResult(result)
        }
    }

    fun holdCurrentBill(
        branchId: String,
        actor: EmployeeEntity,
        label: String,
        onResult: (Result<HeldBillEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val cust = _selectedCustomer.value
            val res = posRepo.holdBill(
                orgId = orgId,
                branchId = branchId,
                actor = actor.toProxy(),
                label = label,
                customerId = cust?.id.orEmpty(),
                customerName = cust?.name ?: "Walk-in Customer",
                lines = _cartLines.value,
                invoiceDiscountType = _invoiceDiscountType.value,
                invoiceDiscountValue = _invoiceDiscountValue.value,
                taxInclusive = _taxInclusive.value,
                notes = _cartNotes.value
            )
            if (res.isSuccess) clearCart()
            onResult(res)
        }
    }

    fun resumeHeldBill(bill: HeldBillEntity) {
        viewModelScope.launch {
            val resumed = posRepo.decodeHeldBill(bill)
            _cartLines.value = resumed.lines
            _selectedCustomer.value = if (resumed.customerId.isNotBlank()) {
                customers.value.firstOrNull { it.id == resumed.customerId }
            } else null
            _invoiceDiscountType.value = resumed.invoiceDiscountType
            _invoiceDiscountValue.value = resumed.invoiceDiscountValue
            _taxInclusive.value = resumed.taxInclusive
            _cartNotes.value = resumed.notes
            posRepo.deleteHeldBill(bill.id)
        }
    }

    fun discardHeldBill(id: String) {
        viewModelScope.launch { posRepo.deleteHeldBill(id) }
    }

    fun openReceipt(saleId: String) {
        viewModelScope.launch {
            _lastChangeDue.value = 0.0
            _activeReceipt.value = posRepo.getSaleDetail(saleId)
        }
    }

    fun closeReceipt() {
        _activeReceipt.value = null
        _lastChangeDue.value = 0.0
    }

    suspend fun loadSaleDetail(saleId: String): SaleDetail? = posRepo.getSaleDetail(saleId)

    fun expressCheckout(
        branchId: String,
        branchCode: String,
        actor: EmployeeEntity,
        method: String,
        onResult: (Result<CheckoutResult>) -> Unit
    ) {
        val total = cartTotals.value.grandTotal
        if (_cartLines.value.isEmpty() || total < 0.0) {
            onResult(Result.failure(IllegalArgumentException("Cart is empty.")))
            return
        }
        checkout(
            branchId = branchId,
            branchCode = branchCode,
            actor = actor,
            docType = "INVOICE",
            payments = listOf(PaymentTenderInput(method = method.uppercase(), amount = total)),
            allowCreditOverride = false,
            onResult = onResult
        )
    }

    fun repeatInvoiceIntoCart(saleId: String, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val detail = posRepo.getSaleDetail(saleId)
            if (detail == null) {
                onMessage("Could not load invoice items.")
                return@launch
            }
            val catalogById = products.value.associateBy { it.id }
            val variantsMap = variantsByProductId.value
            var added = 0
            var skipped = 0
            val newLines = _cartLines.value.toMutableList()
            for (item in detail.items) {
                val live = catalogById[item.productId]
                if (live == null) {
                    skipped++
                    continue
                }
                val liveVariant = if (item.variantId.isNotBlank()) {
                    variantsMap[live.id]?.firstOrNull { it.id == item.variantId }
                } else null
                val qty = item.qty.coerceAtLeast(0.001)
                val targetKey = if (liveVariant != null) "${live.id}::${liveVariant.id}" else live.id
                val idx = newLines.indexOfFirst { it.lineKey == targetKey }
                if (idx >= 0) {
                    val old = newLines[idx]
                    newLines[idx] = old.copy(
                        qty = WeightUnitHelper.round3(old.qty + qty),
                        maxAvailableStock = liveVariant?.stockQty ?: live.stockQty
                    )
                } else {
                    val effectiveUnit = liveVariant?.unit?.ifBlank { live.unit } ?: live.unit
                    newLines.add(
                        CartLine(
                            productId = live.id,
                            productName = live.name,
                            sku = liveVariant?.sku?.ifBlank { live.sku } ?: live.sku,
                            hsnCode = live.hsnCode,
                            unit = effectiveUnit,
                            qty = qty,
                            unitCost = liveVariant?.purchasePrice ?: live.purchasePrice,
                            unitPrice = liveVariant?.sellingPrice ?: live.sellingPrice,
                            taxRatePercent = live.taxRatePercent,
                            maxAvailableStock = liveVariant?.stockQty ?: live.stockQty,
                            variantId = liveVariant?.id.orEmpty(),
                            variantName = liveVariant?.variantName.orEmpty(),
                            sellByWeight = WeightUnitHelper.isWeightedProduct(effectiveUnit, live.sellByWeight)
                        )
                    )
                }
                added++
            }
            _cartLines.value = newLines
            if (detail.sale.customerId.isNotBlank()) {
                customers.value.firstOrNull { it.id == detail.sale.customerId }?.let { selectCustomer(it) }
            }
            when {
                added == 0 -> onMessage("No items from ${detail.sale.invoiceNo} are available in catalog.")
                skipped > 0 -> onMessage("Added $added item(s) to cart ($skipped archived).")
                else -> onMessage("Repeated ${detail.sale.invoiceNo} ($added items added to cart).")
            }
        }
    }

    fun convertToInvoice(
        branchId: String,
        branchCode: String,
        actor: EmployeeEntity,
        sourceSaleId: String,
        payments: List<PaymentTenderInput>,
        allowCreditOverride: Boolean,
        onResult: (Result<CheckoutResult>) -> Unit
    ) {
        viewModelScope.launch {
            val res = posRepo.convertDocToInvoice(
                orgId = orgId,
                branchId = branchId,
                branchCode = branchCode,
                actor = actor.toProxy(),
                sourceSaleId = sourceSaleId,
                payments = payments,
                allowCreditOverride = allowCreditOverride
            )
            res.onSuccess {
                _lastChangeDue.value = it.changeDue
                _activeReceipt.value = it.detail
            }
            onResult(res)
        }
    }

    fun updateOrderStatus(branchId: String, actor: EmployeeEntity, saleId: String, status: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onDone(posRepo.updateOrderStatus(orgId, branchId, actor.toProxy(), saleId, status))
        }
    }

    fun processReturn(
        branchId: String,
        actor: EmployeeEntity,
        saleId: String,
        returnQtys: Map<String, Double>,
        refundMethod: String,
        reason: String,
        onDone: (Result<Double>) -> Unit
    ) {
        viewModelScope.launch {
            val res = posRepo.returnOrVoidSale(orgId, branchId, actor.toProxy(), saleId, returnQtys, refundMethod, reason)
            res.onSuccess { refundedAmt ->
                if (loyaltyRepo != null && refundedAmt > 0.0) {
                    val detail = posRepo.getSaleDetail(saleId)
                    if (detail != null && detail.sale.customerId.isNotBlank()) {
                        loyaltyRepo.reversePointsForReturn(
                            orgId = orgId,
                            branchId = branchId,
                            actor = actor.toProxy(),
                            customerId = detail.sale.customerId,
                            customerName = detail.sale.customerName,
                            invoiceRef = detail.sale.invoiceNo,
                            returnedBillAmount = refundedAmt
                        )
                    }
                }
            }
            onDone(res)
        }
    }
}
