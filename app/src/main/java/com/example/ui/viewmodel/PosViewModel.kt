package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.config.NegativeStockPolicy
import com.example.core.data.CartLine
import com.example.core.data.CartTotals
import com.example.core.data.CheckoutResult
import com.example.core.data.CustomerRepository
import com.example.core.data.DiscountType
import com.example.core.data.HeldBillResumeMode
import com.example.core.data.InventoryRepository
import com.example.core.data.LoyaltyRepository
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PosPricingEngine
import com.example.core.data.PosRepository
import com.example.core.data.PricingRulesRepository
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
import com.example.core.database.PaymentSplitSummary
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.SaleEntity
import com.example.core.database.TodaySalesSummary
import com.example.core.domain.PricingEvaluationResult
import com.example.core.domain.PricingRuleBucketIndex
import com.example.core.domain.PricingRuleEngine
import com.example.core.domain.UomConversionHelper
import com.example.core.domain.UomLookupIndex
import com.example.core.domain.UomOption
import com.example.core.security.LoyaltyQrEngine
import kotlinx.coroutines.Dispatchers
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

class PosViewModel(
    private val posRepo: PosRepository,
    private val invRepo: InventoryRepository,
    private val custRepo: CustomerRepository,
    private val orgId: String,
    private val loyaltyRepo: LoyaltyRepository? = null,
    private val pricingRulesRepo: PricingRulesRepository? = null,
    private val onHeldBillChanged: ((String) -> Unit)? = null,
    private val onHeldBillRemoved: ((String, String) -> Unit)? = null
) : ViewModel() {

    val products: StateFlow<List<ProductEntity>> = invRepo.observeProducts(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    private val productsById: StateFlow<Map<String, ProductEntity>> = products
        .map { list -> list.associateBy { it.id } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyMap())

    val variantsByProductId: StateFlow<Map<String, List<ProductVariantEntity>>> = invRepo.observeAllVariants(orgId)
        .map { list -> list.groupBy { it.productId } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyMap())

    val uomIndex: StateFlow<UomLookupIndex> = invRepo.observeAllUoms(orgId)
        .distinctUntilChanged()
        .map { list -> UomLookupIndex(list) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), UomLookupIndex.EMPTY)

    val pricingRuleIndex: StateFlow<PricingRuleBucketIndex> = (pricingRulesRepo?.observeActive(orgId) ?: MutableStateFlow(emptyList()))
        .distinctUntilChanged()
        .map { list -> PricingRuleBucketIndex(list) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), PricingRuleBucketIndex.EMPTY)

    val categories: StateFlow<List<String>> = products
        .map { list -> list.map { it.categoryName }.filter { it.isNotBlank() }.distinct().sorted() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = custRepo.observeCustomers(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val invoices: StateFlow<List<SaleEntity>> = posRepo.observeInvoices(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val quotesAndOrders: StateFlow<List<SaleEntity>> = posRepo.observeQuotesAndOrders(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val heldBills: StateFlow<List<HeldBillEntity>> = posRepo.observeHeldBills(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val todaySummary: StateFlow<TodaySalesSummary> = posRepo.observeTodaySummary(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), TodaySalesSummary())

    val todayPaymentSplits: StateFlow<List<PaymentSplitSummary>> = posRepo.observeTodayPaymentSplits(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val todayCashierSummaries: StateFlow<List<CashierSalesSummary>> = posRepo.observeTodayCashierSummaries(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val quickTopProducts: StateFlow<List<ProductEntity>> = combine(
        posRepo.observeRecentTopProductIds(orgId, 10),
        products
    ) { topIds, catalog ->
        val byId = catalog.associateBy { it.id }
        val ranked = topIds.mapNotNull { byId[it] }
        if (ranked.isNotEmpty()) {
            val rankedIds = ranked.mapTo(HashSet()) { it.id }
            val remaining = catalog.filterNot { it.id in rankedIds }
            (ranked + remaining).take(10)
        } else {
            catalog.take(10)
        }
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val customerBalances: StateFlow<Map<String, Double>> = custRepo.observeBalances(orgId)
        .map { list -> list.associate { it.customerId to it.balance } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyMap())

    val loyaltyConfig: StateFlow<LoyaltyConfigEntity?> = (loyaltyRepo?.observeConfig(orgId) ?: MutableStateFlow(null))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), null)

    val customerPointsMap: StateFlow<Map<String, CustomerPointsSummary>> = (loyaltyRepo?.observeCustomerSummaries(orgId) ?: MutableStateFlow(emptyList()))
        .map { list -> list.associateBy { it.customerId } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyMap())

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

    val pricingEvaluation: StateFlow<PricingEvaluationResult> = combine(
        _cartLines,
        pricingRuleIndex,
        productsById,
        _selectedCustomer
    ) { lines, ruleIdx, byId, customer ->
        PricingRuleEngine.evaluate(
            lines = lines,
            ruleIndex = ruleIdx,
            productsById = byId,
            customerSegment = customer?.segment ?: "REGULAR"
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), PricingEvaluationResult.NONE)

    val effectiveCartLines: StateFlow<List<CartLine>> = combine(
        pricingEvaluation,
        productsById
    ) { eval, byId ->
        val freeLines = eval.freeItemGrants.mapNotNull { grant ->
            val fp = byId[grant.productId] ?: return@mapNotNull null
            CartLine(
                productId = fp.id,
                productName = fp.name,
                sku = fp.sku,
                hsnCode = fp.hsnCode,
                unit = fp.unit,
                baseUnit = fp.unit,
                qty = grant.qty,
                unitCost = fp.purchasePrice,
                unitPrice = 0.0,
                taxRatePercent = 0.0,
                maxAvailableStock = fp.stockQty,
                conversionFactor = 1.0,
                appliedRuleId = grant.ruleId,
                appliedRuleTitle = grant.ruleTitle,
                isFreeItem = true
            )
        }
        eval.adjustedLines + freeLines
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyList())

    val cartTotals: StateFlow<CartTotals> = combine(
        effectiveCartLines,
        pricingEvaluation,
        _invoiceDiscountType,
        _invoiceDiscountValue,
        _taxInclusive
    ) { lines, eval, dType, dVal, inclusive ->
        val baseTotals = if (eval.billDiscountAmount > 0.0) {
            val manualBillDisc = when (dType) {
                DiscountType.FIXED -> dVal
                DiscountType.PERCENT -> {
                    val sub = lines.sumOf { line ->
                        val g = line.qty * line.unitPrice
                        val ld = when (line.discountType) {
                            DiscountType.FIXED -> line.discountValue.coerceIn(0.0, g)
                            DiscountType.PERCENT -> g * (line.discountValue.coerceIn(0.0, 100.0) / 100.0)
                        }
                        (g - ld).coerceAtLeast(0.0)
                    }
                    round2(sub * (dVal.coerceIn(0.0, 100.0) / 100.0))
                }
            }
            PosPricingEngine.compute(
                lines = lines,
                invoiceDiscountType = DiscountType.FIXED,
                invoiceDiscountValue = round2(manualBillDisc + eval.billDiscountAmount),
                taxInclusive = inclusive
            )
        } else {
            PosPricingEngine.compute(lines, dType, dVal, inclusive)
        }
        baseTotals
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), PosPricingEngine.compute(emptyList()))

    private val _activeReceipt = MutableStateFlow<SaleDetail?>(null)
    val activeReceipt: StateFlow<SaleDetail?> = _activeReceipt.asStateFlow()

    private val _lastChangeDue = MutableStateFlow(0.0)
    val lastChangeDue: StateFlow<Double> = _lastChangeDue.asStateFlow()

    fun addProduct(
        product: ProductEntity,
        qtyToAdd: Double = 1.0,
        uomOption: UomOption? = null
    ) {
        val current = _cartLines.value.toMutableList()
        val chosenUnit = uomOption?.uom ?: product.unit
        val chosenFactor = uomOption?.conversionFactor?.takeIf { it > 0.0 } ?: 1.0
        val chosenPrice = uomOption?.defaultSellingPrice ?: product.sellingPrice
        val chosenCost = uomOption?.defaultPurchasePrice ?: product.purchasePrice
        val candidate = CartLine(
            productId = product.id,
            productName = product.name,
            sku = product.sku,
            hsnCode = product.hsnCode,
            unit = chosenUnit,
            baseUnit = product.unit,
            qty = WeightUnitHelper.round3(qtyToAdd),
            unitCost = chosenCost,
            unitPrice = chosenPrice,
            taxRatePercent = product.taxRatePercent,
            maxAvailableStock = product.stockQty,
            sellByWeight = WeightUnitHelper.isWeightedProduct(chosenUnit, product.sellByWeight),
            conversionFactor = chosenFactor
        )
        val idx = current.indexOfFirst { it.lineKey == candidate.lineKey }
        if (idx >= 0) {
            val old = current[idx]
            current[idx] = old.copy(
                qty = WeightUnitHelper.round3(old.qty + qtyToAdd),
                maxAvailableStock = product.stockQty
            )
        } else {
            current.add(candidate)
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
                    baseUnit = effectiveUnit,
                    qty = WeightUnitHelper.round3(qtyToAdd),
                    unitCost = variant.purchasePrice,
                    unitPrice = variant.sellingPrice,
                    taxRatePercent = product.taxRatePercent,
                    maxAvailableStock = variant.stockQty,
                    variantId = variant.id,
                    variantName = variant.variantName,
                    sellByWeight = isWeighted,
                    conversionFactor = 1.0
                )
            )
        }
        _cartLines.value = current
    }

    fun switchLineUom(lineKey: String, option: UomOption) {
        val current = _cartLines.value.toMutableList()
        val idx = current.indexOfFirst { it.lineKey == lineKey }
        if (idx < 0) return
        val old = current[idx]
        if (old.isFreeItem) return
        val prod = productsById.value[old.productId]
        val isVariantLine = old.variantId.isNotBlank()
        val basePrice = if (isVariantLine) {
            old.unitPrice / old.conversionFactor.coerceAtLeast(0.0001)
        } else {
            prod?.sellingPrice ?: (old.unitPrice / old.conversionFactor.coerceAtLeast(0.0001))
        }
        val baseCost = if (isVariantLine) {
            old.unitCost / old.conversionFactor.coerceAtLeast(0.0001)
        } else {
            prod?.purchasePrice ?: (old.unitCost / old.conversionFactor.coerceAtLeast(0.0001))
        }
        val preserveWeightFlag = option.uom.equals(old.baseUnit, ignoreCase = true) && (prod?.sellByWeight == true)
        val nextLine = old.copy(
            unit = option.uom,
            conversionFactor = option.conversionFactor.coerceAtLeast(0.0001),
            unitPrice = if (option.defaultSellingPrice > 0.0) option.defaultSellingPrice else UomConversionHelper.effectivePrice(basePrice, option.conversionFactor, 0.0),
            unitCost = if (option.defaultPurchasePrice > 0.0) option.defaultPurchasePrice else UomConversionHelper.effectivePrice(baseCost, option.conversionFactor, 0.0),
            sellByWeight = WeightUnitHelper.isWeightedProduct(option.uom, preserveWeightFlag)
        )
        val existingMergeIdx = current.indexOfFirst { it.lineKey == nextLine.lineKey && it.lineKey != lineKey }
        if (existingMergeIdx >= 0) {
            val target = current[existingMergeIdx]
            current[existingMergeIdx] = target.copy(qty = WeightUnitHelper.round3(target.qty + nextLine.qty))
            current.removeAt(idx)
        } else {
            current[idx] = nextLine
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
            // Check alternate UOM pack barcodes first (e.g., BOX / CASE barcode)
            val matchedUom = uomIndex.value.findByBarcode(clean) ?: invRepo.findUomByBarcode(orgId, clean)
            if (matchedUom != null) {
                val parent = productsById.value[matchedUom.productId]
                if (parent != null) {
                    val opt = UomOption(
                        uom = matchedUom.uom.trim().uppercase(),
                        conversionFactor = matchedUom.conversionFactor,
                        defaultSellingPrice = UomConversionHelper.effectivePrice(parent.sellingPrice, matchedUom.conversionFactor, matchedUom.defaultSellingPrice),
                        defaultPurchasePrice = UomConversionHelper.effectivePrice(parent.purchasePrice, matchedUom.conversionFactor, matchedUom.defaultPurchasePrice),
                        barcode = matchedUom.barcode
                    )
                    addProduct(parent, 1.0, opt)
                    onMessage("Added 1 ${opt.uom} of ${parent.name} (${WeightUnitHelper.formatQtyWithUnit(opt.conversionFactor, parent.unit)})")
                    return@launch
                }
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
            if (it.lineKey == lineKeyOrProductId) {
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
            if (it.lineKey == lineKeyOrProductId) {
                it.copy(
                    qty = cleanQty,
                    unitPrice = newUnitPrice.coerceAtLeast(0.0),
                    discountType = discountType,
                    discountValue = discountValue.coerceAtLeast(0.0),
                    appliedRuleId = "",
                    appliedRuleTitle = ""
                )
            } else it
        }
    }

    fun removeLine(lineKeyOrProductId: String) {
        _cartLines.value = _cartLines.value.filterNot {
            it.lineKey == lineKeyOrProductId
        }
    }

    fun selectCustomer(customer: CustomerEntity?) {
        _selectedCustomer.value = customer
        if (customer != null && customer.defaultDiscountPercent > 0.0 && _invoiceDiscountValue.value == 0.0) {
            _invoiceDiscountType.value = DiscountType.PERCENT
            _invoiceDiscountValue.value = customer.defaultDiscountPercent
        }
    }

    fun quickCreateCustomer(
        branchId: String,
        actor: EmployeeEntity,
        rawQuery: String,
        onResult: (Result<CustomerEntity>) -> Unit
    ) {
        val clean = rawQuery.trim()
        if (clean.length < 2) {
            onResult(Result.failure(IllegalArgumentException("Enter at least 2 characters for the customer name or phone.")))
            return
        }
        val digits = clean.filter { it.isDigit() }
        val looksLikePhone = digits.length >= 6 && digits.length * 2 >= clean.length
        val input = com.example.core.data.CustomerInput(
            name = if (looksLikePhone) "Customer $digits" else clean,
            phone = if (looksLikePhone) clean else ""
        )
        viewModelScope.launch {
            val res = custRepo.saveCustomer(
                orgId = orgId,
                branchId = branchId,
                actor = actor.toProxy(),
                input = input
            )
            res.onSuccess { created -> selectCustomer(created) }
            onResult(res)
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
        negativeStockPolicy: NegativeStockPolicy = NegativeStockPolicy.WARN,
        confirmNegativeStock: Boolean = false,
        onResult: (Result<CheckoutResult>) -> Unit
    ) {
        viewModelScope.launch {
            val cust = _selectedCustomer.value
            val tokenId = _scannedCardTokenId.value
            val cfg = loyaltyConfig.value
            val redeemDiscount = if (docType == "INVOICE" && cust != null && loyaltyRepo != null && redeemPointsCount > 0 && cfg != null) {
                round2(redeemPointsCount * cfg.redeemValuePerPoint)
            } else 0.0

            val eval = pricingEvaluation.value
            val linesToSave = effectiveCartLines.value.ifEmpty { _cartLines.value }
            val baseTotals = cartTotals.value

            val combinedBillDisc = round2(
                (if (_invoiceDiscountType.value == DiscountType.FIXED) _invoiceDiscountValue.value else 0.0) +
                    eval.billDiscountAmount +
                    redeemDiscount
            )
            val useFixedDisc = redeemDiscount > 0.0 || eval.billDiscountAmount > 0.0
            val effectiveDiscType = if (useFixedDisc) DiscountType.FIXED else _invoiceDiscountType.value
            val effectiveDiscValue = if (useFixedDisc) {
                if (_invoiceDiscountType.value == DiscountType.PERCENT) {
                    round2(baseTotals.invoiceDiscountTotal + redeemDiscount)
                } else {
                    combinedBillDisc
                }
            } else _invoiceDiscountValue.value

            val composedNotes = buildList {
                if (_cartNotes.value.isNotBlank()) add(_cartNotes.value.trim())
                if (extraNote.isNotBlank()) add(extraNote.trim())
                if (redeemPointsCount > 0) add("[Redeemed $redeemPointsCount pts]")
                if (eval.hasPromos) add("[Promo: ${eval.summaryLabel}]")
            }.joinToString(" · ")

            val result = posRepo.completeSale(
                orgId = orgId,
                branchId = branchId,
                branchCode = branchCode,
                actor = actor.toProxy(),
                cartLines = linesToSave,
                docType = docType,
                customerId = cust?.id.orEmpty(),
                customerName = cust?.name ?: "Walk-in Customer",
                invoiceDiscountType = effectiveDiscType,
                invoiceDiscountValue = effectiveDiscValue,
                taxInclusive = _taxInclusive.value,
                payments = payments,
                allowCreditOverride = allowCreditOverride,
                notes = composedNotes,
                negativeStockPolicy = negativeStockPolicy,
                confirmNegativeStock = confirmNegativeStock,
                appliedPricingRuleSummary = eval.summaryLabel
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
        notesOverride: String? = null,
        onResult: (Result<HeldBillEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val cust = _selectedCustomer.value
            val finalNotes = notesOverride ?: _cartNotes.value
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
                notes = finalNotes
            )
            res.onSuccess { held ->
                clearCart()
                onHeldBillChanged?.invoke(held.id)
            }
            onResult(res)
        }
    }

    private fun refreshStockLimits(lines: List<CartLine>): List<CartLine> {
        val prods = products.value.associateBy { it.id }
        val vars = variantsByProductId.value
        return lines.map { line ->
            val p = prods[line.productId]
            val v = if (line.variantId.isNotBlank()) {
                vars[line.productId]?.firstOrNull { it.id == line.variantId }
            } else null
            val latestStock = v?.stockQty ?: p?.stockQty ?: line.maxAvailableStock
            line.copy(maxAvailableStock = latestStock)
        }
    }

    fun resumeHeldBill(
        bill: HeldBillEntity,
        mode: HeldBillResumeMode = HeldBillResumeMode.REPLACE,
        branchId: String = "",
        actor: EmployeeEntity? = null,
        onComplete: ((String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val resumed = posRepo.decodeHeldBill(bill)
            val refreshedLines = refreshStockLimits(resumed.lines)
            val currentLines = _cartLines.value

            when {
                mode == HeldBillResumeMode.MERGE && currentLines.isNotEmpty() -> {
                    val merged = currentLines.toMutableList()
                    for (incoming in refreshedLines) {
                        val existingIdx = merged.indexOfFirst { it.lineKey == incoming.lineKey }
                        if (existingIdx >= 0) {
                            val existing = merged[existingIdx]
                            val nextQty = WeightUnitHelper.round3(existing.qty + incoming.qty)
                            merged[existingIdx] = existing.copy(
                                qty = nextQty,
                                maxAvailableStock = incoming.maxAvailableStock
                            )
                        } else {
                            merged.add(incoming)
                        }
                    }
                    _cartLines.value = merged
                    if (_selectedCustomer.value == null && resumed.customerId.isNotBlank()) {
                        _selectedCustomer.value = customers.value.firstOrNull { it.id == resumed.customerId }
                    }
                    if (_cartNotes.value.isBlank() && resumed.notes.isNotBlank()) {
                        _cartNotes.value = resumed.notes
                    } else if (_cartNotes.value.isNotBlank() && resumed.notes.isNotBlank() && !_cartNotes.value.contains(resumed.notes)) {
                        _cartNotes.value = "${_cartNotes.value} · ${resumed.notes}"
                    }
                    posRepo.deleteHeldBill(bill.id)
                    onHeldBillRemoved?.invoke(bill.id, "RESUMED")
                    onComplete?.invoke("Merged ${bill.label} into cart")
                }

                mode == HeldBillResumeMode.SWAP && currentLines.isNotEmpty() && actor != null && branchId.isNotBlank() -> {
                    val currentCust = _selectedCustomer.value
                    val nextSeq = (heldBills.value.size + 1)
                    val holdRes = posRepo.holdBill(
                        orgId = orgId,
                        branchId = branchId,
                        actor = actor.toProxy(),
                        label = currentCust?.name?.takeIf { it.isNotBlank() } ?: "Hold #$nextSeq",
                        customerId = currentCust?.id.orEmpty(),
                        customerName = currentCust?.name ?: "Walk-in Customer",
                        lines = currentLines,
                        invoiceDiscountType = _invoiceDiscountType.value,
                        invoiceDiscountValue = _invoiceDiscountValue.value,
                        taxInclusive = _taxInclusive.value,
                        notes = _cartNotes.value
                    )
                    holdRes.onSuccess { newHeld ->
                        _cartLines.value = refreshedLines
                        _selectedCustomer.value = if (resumed.customerId.isNotBlank()) {
                            customers.value.firstOrNull { it.id == resumed.customerId }
                        } else null
                        _invoiceDiscountType.value = resumed.invoiceDiscountType
                        _invoiceDiscountValue.value = resumed.invoiceDiscountValue
                        _taxInclusive.value = resumed.taxInclusive
                        _cartNotes.value = resumed.notes
                        posRepo.deleteHeldBill(bill.id)
                        onHeldBillChanged?.invoke(newHeld.id)
                        onHeldBillRemoved?.invoke(bill.id, "RESUMED")
                        onComplete?.invoke("Swapped cart with ${bill.label}")
                    }.onFailure {
                        onComplete?.invoke("Could not hold current cart before swapping")
                    }
                }

                else -> {
                    _cartLines.value = refreshedLines
                    _selectedCustomer.value = if (resumed.customerId.isNotBlank()) {
                        customers.value.firstOrNull { it.id == resumed.customerId }
                    } else null
                    _invoiceDiscountType.value = resumed.invoiceDiscountType
                    _invoiceDiscountValue.value = resumed.invoiceDiscountValue
                    _taxInclusive.value = resumed.taxInclusive
                    _cartNotes.value = resumed.notes
                    posRepo.deleteHeldBill(bill.id)
                    onHeldBillRemoved?.invoke(bill.id, "RESUMED")
                    onComplete?.invoke("Resumed ${bill.label}")
                }
            }
        }
    }

    fun updateHeldBillMeta(id: String, label: String, notes: String) {
        viewModelScope.launch {
            posRepo.updateHeldBillMeta(id, label, notes)
            onHeldBillChanged?.invoke(id)
        }
    }

    fun clearAllHeldBills() {
        viewModelScope.launch {
            val ids = heldBills.value.map { it.id }
            posRepo.clearAllHeldBills(orgId)
            ids.forEach { id -> onHeldBillRemoved?.invoke(id, "DISCARDED") }
        }
    }

    fun discardHeldBill(id: String) {
        viewModelScope.launch {
            posRepo.deleteHeldBill(id)
            onHeldBillRemoved?.invoke(id, "DISCARDED")
        }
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
        negativeStockPolicy: NegativeStockPolicy = NegativeStockPolicy.WARN,
        confirmNegativeStock: Boolean = false,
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
            negativeStockPolicy = negativeStockPolicy,
            confirmNegativeStock = confirmNegativeStock,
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
                if (item.isFreeItem) continue
                val live = catalogById[item.productId]
                if (live == null) {
                    skipped++
                    continue
                }
                val liveVariant = if (item.variantId.isNotBlank()) {
                    variantsMap[live.id]?.firstOrNull { it.id == item.variantId }
                } else null
                val qty = item.qty.coerceAtLeast(0.001)
                val effectiveUnit = item.unit.ifBlank { liveVariant?.unit?.ifBlank { live.unit } ?: live.unit }
                val effectiveFactor = if (item.conversionFactor > 0.0) item.conversionFactor else 1.0
                val basePrice = liveVariant?.sellingPrice ?: live.sellingPrice
                val baseCost = liveVariant?.purchasePrice ?: live.purchasePrice
                val candidate = CartLine(
                    productId = live.id,
                    productName = live.name,
                    sku = liveVariant?.sku?.ifBlank { live.sku } ?: live.sku,
                    hsnCode = live.hsnCode,
                    unit = effectiveUnit,
                    baseUnit = liveVariant?.unit?.ifBlank { live.unit } ?: live.unit,
                    qty = qty,
                    unitCost = UomConversionHelper.effectivePrice(baseCost, effectiveFactor, 0.0),
                    unitPrice = UomConversionHelper.effectivePrice(basePrice, effectiveFactor, 0.0),
                    taxRatePercent = live.taxRatePercent,
                    maxAvailableStock = liveVariant?.stockQty ?: live.stockQty,
                    variantId = liveVariant?.id.orEmpty(),
                    variantName = liveVariant?.variantName.orEmpty(),
                    sellByWeight = WeightUnitHelper.isWeightedProduct(effectiveUnit, live.sellByWeight),
                    conversionFactor = effectiveFactor
                )
                val idx = newLines.indexOfFirst { it.lineKey == candidate.lineKey }
                if (idx >= 0) {
                    val old = newLines[idx]
                    newLines[idx] = old.copy(
                        qty = WeightUnitHelper.round3(old.qty + qty),
                        maxAvailableStock = liveVariant?.stockQty ?: live.stockQty
                    )
                } else {
                    newLines.add(candidate)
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
        negativeStockPolicy: NegativeStockPolicy = NegativeStockPolicy.WARN,
        confirmNegativeStock: Boolean = false,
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
                allowCreditOverride = allowCreditOverride,
                negativeStockPolicy = negativeStockPolicy,
                confirmNegativeStock = confirmNegativeStock
            )
            res.onSuccess {
                _lastChangeDue.value = it.changeDue
                _activeReceipt.value = it.detail
            }
            onResult(res)
        }
    }

    fun cancelSaleDocument(
        branchId: String,
        actor: EmployeeEntity,
        saleId: String,
        reason: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(posRepo.cancelSaleDocument(orgId, branchId, actor.toProxy(), saleId, reason))
        }
    }

    fun amendSaleDocument(
        branchId: String,
        actor: EmployeeEntity,
        originalSaleId: String,
        onResult: (Result<SaleDetail>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(posRepo.amendSaleDocument(orgId, branchId, actor.toProxy(), originalSaleId))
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
