package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.config.AutomationSettings
import com.example.core.config.FeatureFlags
import com.example.core.data.CartLine
import com.example.core.data.CartTotals
import com.example.core.data.DiscountType
import com.example.core.data.LoyaltyTierCalculator
import com.example.core.data.NegativeStockBlockedException
import com.example.core.data.NegativeStockWarningException
import com.example.core.data.PaymentTenderInput
import com.example.core.data.SaleDetail
import com.example.core.data.WeightUnitHelper
import com.example.core.database.BranchEntity
import com.example.core.database.CashierSalesSummary
import com.example.core.database.CustomerEntity
import com.example.core.database.CustomerPointsSummary
import com.example.core.database.EmployeeEntity
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.RestaurantTableEntity
import com.example.core.database.SaleEntity
import com.example.core.domain.DocStatus
import com.example.core.domain.PricingEvaluationResult
import com.example.core.domain.StockShortfall
import com.example.core.domain.UomConversionHelper
import com.example.core.domain.UomLookupIndex
import com.example.core.domain.UomOption
import com.example.core.hardware.BarcodeScannerDialog
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AmendedFromHint
import com.example.ui.components.CancelDocumentReasonDialog
import com.example.ui.components.CeramicComboboxSearch
import com.example.ui.components.DocStatusBadge
import com.example.ui.components.FloatingViewBillBar
import com.example.ui.components.NegativeStockBlockedDialog
import com.example.ui.components.NegativeStockConfirmDialog
import com.example.ui.components.NexusInlinePillStepper
import com.example.ui.components.NexusTabTitle
import com.example.ui.components.NexusTextField
import com.example.ui.components.ProductCategoryGlyph
import com.example.ui.components.confirmTick
import com.example.ui.components.staggeredEntrance
import com.example.ui.components.tapLight
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.PosViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PosHubScreen(
    vm: PosViewModel,
    org: OrganisationEntity,
    branch: BranchEntity?,
    actor: EmployeeEntity,
    onShowMessage: (String) -> Unit,
    featureFlags: FeatureFlags = FeatureFlags(),
    activeTable: RestaurantTableEntity? = null,
    selectedOrderType: String = "DINE_IN",
    onSelectOrderType: (String) -> Unit = {},
    onOpenTables: () -> Unit = {},
    onSendKot: (List<CartLine>) -> Unit = {},
    automationSettings: AutomationSettings = AutomationSettings(),
    onOpenSettings: (() -> Unit)? = null,
    onAutoCreditSms: (
        customer: CustomerEntity,
        invoiceNo: String,
        billTotal: Double,
        creditAmount: Double,
        previousBalance: Double
    ) -> Unit = { _, _, _, _, _ -> }
) {
    val haptic = LocalHapticFeedback.current
    val products by vm.products.collectAsStateWithLifecycle()
    val variantsByProductId by vm.variantsByProductId.collectAsStateWithLifecycle()
    val quickTopProducts by vm.quickTopProducts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val customers by vm.customers.collectAsStateWithLifecycle()
    val customerBalances by vm.customerBalances.collectAsStateWithLifecycle()
    val cartLines by vm.cartLines.collectAsStateWithLifecycle()
    val cartTotals by vm.cartTotals.collectAsStateWithLifecycle()
    val selectedCustomer by vm.selectedCustomer.collectAsStateWithLifecycle()
    val invoiceDiscType by vm.invoiceDiscountType.collectAsStateWithLifecycle()
    val invoiceDiscValue by vm.invoiceDiscountValue.collectAsStateWithLifecycle()
    val taxInclusive by vm.taxInclusive.collectAsStateWithLifecycle()
    val cartNotes by vm.cartNotes.collectAsStateWithLifecycle()
    val heldBills by vm.heldBills.collectAsStateWithLifecycle()
    val quotesAndOrders by vm.quotesAndOrders.collectAsStateWithLifecycle()
    val invoices by vm.invoices.collectAsStateWithLifecycle()
    val cashierSummaries by vm.todayCashierSummaries.collectAsStateWithLifecycle()
    val loyaltyConfig by vm.loyaltyConfig.collectAsStateWithLifecycle()
    val customerPointsMap by vm.customerPointsMap.collectAsStateWithLifecycle()
    val activeReceipt by vm.activeReceipt.collectAsStateWithLifecycle()
    val lastChangeDue by vm.lastChangeDue.collectAsStateWithLifecycle()
    val uomIndex by vm.uomIndex.collectAsStateWithLifecycle()
    val pricingEval by vm.pricingEvaluation.collectAsStateWithLifecycle()

    val role = EmployeeRole.fromRaw(actor.role)
    val canReturn = RbacPolicy.hasPermission(role, Permission.PROCESS_RETURNS)
    val canOverrideCredit = RbacPolicy.hasPermission(role, Permission.CREDIT_LIMIT_OVERRIDE)
    val scope = rememberCoroutineScope()
    val productsById = remember(products) { products.associateBy { it.id } }

    val currencySymbol = remember(org.currencyCode) {
        when (org.currencyCode) {
            "INR" -> "₹"
            "USD" -> "$"
            "EUR" -> "€"
            "GBP" -> "£"
            "AED" -> "AED "
            else -> "${org.currencyCode} "
        }
    }

    val branchId = branch?.id ?: "default_branch"
    val branchCode = branch?.branchCode ?: "BR01"
    val stockPolicy = automationSettings.negativeStockPolicy

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showScanner by remember { mutableStateOf(false) }
    var showCartModal by remember { mutableStateOf(false) }
    var editingLine by remember { mutableStateOf<CartLine?>(null) }
    var showDiscountDialog by remember { mutableStateOf(false) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showCheckout by remember { mutableStateOf(false) }
    var showHeldBills by remember { mutableStateOf(false) }
    var showHoldNoteDialog by remember { mutableStateOf(false) }
    var showPromoBreakdown by remember { mutableStateOf(false) }
    var convertSource by remember { mutableStateOf<SaleEntity?>(null) }
    var returnDetail by remember { mutableStateOf<SaleDetail?>(null) }
    var cancelTargetDoc by remember { mutableStateOf<SaleEntity?>(null) }
    var blockedShortfalls by remember { mutableStateOf<List<StockShortfall>?>(null) }
    var warnPendingAction by remember { mutableStateOf<Pair<List<StockShortfall>, () -> Unit>?>(null) }
    var isGridView by remember { mutableStateOf(true) }
    var expandedProductId by remember { mutableStateOf<String?>(null) }
    var weightTarget by remember { mutableStateOf<Pair<ProductEntity, ProductVariantEntity?>?>(null) }

    fun handleStockError(err: Throwable, fallbackMessage: String, retryWithConfirm: () -> Unit) {
        when (err) {
            is NegativeStockBlockedException -> blockedShortfalls = err.shortfalls
            is NegativeStockWarningException -> warnPendingAction = err.shortfalls to retryWithConfirm
            else -> onShowMessage(err.message ?: fallbackMessage)
        }
    }

    fun handleProductTap(product: ProductEntity) {
        haptic.tapLight()
        val vars = variantsByProductId[product.id].orEmpty()
        when {
            vars.isNotEmpty() -> {
                expandedProductId = if (expandedProductId == product.id) null else product.id
            }
            WeightUnitHelper.isWeightedProduct(product.unit, product.sellByWeight) -> weightTarget = product to null
            else -> vm.addProduct(product, 1.0)
        }
    }

    fun handleSelectVariant(product: ProductEntity, variant: ProductVariantEntity) {
        val vUnit = variant.unit.ifBlank { product.unit }
        if (WeightUnitHelper.isWeightedProduct(vUnit, product.sellByWeight)) {
            weightTarget = product to variant
        } else {
            haptic.tapLight()
            vm.addVariant(product, variant, 1.0)
        }
    }

    fun handleExpressCheckout(method: String, confirmNeg: Boolean = false) {
        haptic.confirmTick()
        vm.expressCheckout(
            branchId = branchId,
            branchCode = branchCode,
            actor = actor,
            method = method,
            negativeStockPolicy = stockPolicy,
            confirmNegativeStock = confirmNeg
        ) { res ->
            res.onSuccess {
                showCartModal = false
                onShowMessage("${it.detail.sale.invoiceNo} paid via $method!")
            }.onFailure { err ->
                handleStockError(err, "Express checkout failed.") {
                    handleExpressCheckout(method, confirmNeg = true)
                }
            }
        }
    }

    val cartQtyByProductId = remember(cartLines) {
        cartLines.groupBy { it.productId }.mapValues { (_, list) -> list.sumOf { it.qty } }
    }
    val cartQtyByVariantId = remember(cartLines) {
        cartLines.filter { it.variantId.isNotBlank() }.associate { it.variantId to it.qty }
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            val matchCat = selectedCategory == "ALL" || p.categoryName.equals(selectedCategory, true)
            val q = searchQuery.trim()
            val matchQuery = q.isEmpty() ||
                p.name.contains(q, true) ||
                p.sku.contains(q, true) ||
                p.barcode.contains(q, true) ||
                p.categoryName.contains(q, true)
            matchCat && matchQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            com.example.ui.components.NexusGliderTabs(
                items = listOf("Billing", "Orders & Quotes", "History").mapIndexed { idx, label ->
                    com.example.ui.components.NexusGliderTabItem(
                        label = if (idx == 1) "Orders" else label,
                        badgeCount = if (idx == 1) quotesAndOrders.size else 0,
                        testTag = "pos_tab_${label.lowercase().replace(" ", "_").replace("&", "and")}"
                    )
                },
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )
        }

        if (selectedTab == 0 && featureFlags.restaurantMode && (featureFlags.orderTypesEnabled || featureFlags.tablesEnabled)) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (featureFlags.orderTypesEnabled) {
                        listOf("DINE_IN" to "Dine-In", "TAKEAWAY" to "Takeaway", "DELIVERY" to "Delivery").forEach { (code, lbl) ->
                            FilterChip(
                                selected = selectedOrderType == code,
                                onClick = {
                                    haptic.tapLight()
                                    onSelectOrderType(code)
                                },
                                label = { Text(lbl) },
                                modifier = Modifier.testTag("pos_order_type_${code.lowercase()}")
                            )
                        }
                    }
                    if (featureFlags.tablesEnabled && selectedOrderType == "DINE_IN") {
                        FilterChip(
                            selected = activeTable != null,
                            onClick = onOpenTables,
                            leadingIcon = { Icon(Icons.Rounded.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(activeTable?.let { "Table ${it.label}" } ?: "Pick Table") },
                            modifier = Modifier.testTag("pos_table_chip")
                        )
                    }
                    if (featureFlags.kotEnabled && cartLines.isNotEmpty()) {
                        Button(
                            onClick = {
                                haptic.confirmTick()
                                onSendKot(cartLines)
                            },
                            modifier = Modifier.height(36.dp).testTag("pos_send_kot_button")
                        ) {
                            Text("Send KOT", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 720.dp
                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        CatalogPane(
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            onSubmitScanCode = { code ->
                                vm.scanOrLookupAndAdd(code, onShowMessage)
                                searchQuery = ""
                            },
                            categories = categories,
                            selectedCategory = selectedCategory,
                            onCategorySelect = { selectedCategory = it },
                            products = filteredProducts,
                            variantsByProductId = variantsByProductId,
                            topProducts = quickTopProducts,
                            cartQtyMap = cartQtyByProductId,
                            cartQtyByVariantId = cartQtyByVariantId,
                            expandedProductId = expandedProductId,
                            currencySymbol = currencySymbol,
                            heldCount = heldBills.size,
                            isGridView = isGridView,
                            onToggleGridView = { isGridView = !isGridView },
                            isWide = true,
                            onOpenScanner = { showScanner = true },
                            onOpenHeld = { showHeldBills = true },
                            onAddProduct = ::handleProductTap,
                            onSelectVariant = ::handleSelectVariant,
                            onStepProductQty = { p, delta ->
                                val vars = variantsByProductId[p.id].orEmpty()
                                if (vars.isNotEmpty()) {
                                    expandedProductId = if (expandedProductId == p.id) null else p.id
                                } else {
                                    val step = WeightUnitHelper.stepperDelta(p.unit, p.sellByWeight) * if (delta < 0) -1.0 else 1.0
                                    val cur = cartLines.firstOrNull { it.lineKey == p.id }?.qty ?: 0.0
                                    val next = WeightUnitHelper.round3(cur + step)
                                    if (next <= 0.0) vm.removeLine(p.id) else vm.updateLineQty(p.id, next)
                                }
                            },
                            bottomExtraPadding = 96.dp,
                            modifier = Modifier.weight(1.35f).fillMaxHeight()
                        )
                        VerticalDivider()
                        CartPanel(
                            cartTotals = cartTotals,
                            productsById = productsById,
                            uomIndex = uomIndex,
                            pricingEval = pricingEval,
                            selectedCustomer = selectedCustomer,
                            customerPoints = selectedCustomer?.let { customerPointsMap[it.id] },
                            loyaltyConfig = loyaltyConfig,
                            taxInclusive = taxInclusive,
                            invoiceDiscValue = invoiceDiscValue,
                            currencySymbol = currencySymbol,
                            onPickCustomer = { showCustomerPicker = true },
                            onEditLine = { editingLine = it },
                            onSwitchLineUom = { line, opt -> vm.switchLineUom(line.lineKey, opt) },
                            onOpenPromoBreakdown = { showPromoBreakdown = true },
                            onStepQty = { line, delta ->
                                val step = WeightUnitHelper.stepperDelta(line.unit, line.sellByWeight) * if (delta < 0) -1.0 else 1.0
                                vm.updateLineQty(line.lineKey, line.qty + step)
                            },
                            onRemoveLine = { vm.removeLine(it.lineKey) },
                            onOpenDiscount = { showDiscountDialog = true },
                            onHold = { showHoldNoteDialog = true },
                            onClear = vm::clearCart,
                            onExpressCash = { handleExpressCheckout("CASH") },
                            onExpressUpi = { handleExpressCheckout("UPI") },
                            onCheckout = { showCheckout = true },
                            modifier = Modifier.weight(0.95f).fillMaxHeight()
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CatalogPane(
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            onSubmitScanCode = { code ->
                                vm.scanOrLookupAndAdd(code, onShowMessage)
                                searchQuery = ""
                            },
                            categories = categories,
                            selectedCategory = selectedCategory,
                            onCategorySelect = { selectedCategory = it },
                            products = filteredProducts,
                            variantsByProductId = variantsByProductId,
                            topProducts = quickTopProducts,
                            cartQtyMap = cartQtyByProductId,
                            cartQtyByVariantId = cartQtyByVariantId,
                            expandedProductId = expandedProductId,
                            currencySymbol = currencySymbol,
                            heldCount = heldBills.size,
                            isGridView = isGridView,
                            onToggleGridView = { isGridView = !isGridView },
                            isWide = false,
                            onOpenScanner = { showScanner = true },
                            onOpenHeld = { showHeldBills = true },
                            onAddProduct = ::handleProductTap,
                            onSelectVariant = ::handleSelectVariant,
                            onStepProductQty = { p, delta ->
                                val vars = variantsByProductId[p.id].orEmpty()
                                if (vars.isNotEmpty()) {
                                    expandedProductId = if (expandedProductId == p.id) null else p.id
                                } else {
                                    val step = WeightUnitHelper.stepperDelta(p.unit, p.sellByWeight) * if (delta < 0) -1.0 else 1.0
                                    val cur = cartLines.firstOrNull { it.lineKey == p.id }?.qty ?: 0.0
                                    val next = WeightUnitHelper.round3(cur + step)
                                    if (next <= 0.0) vm.removeLine(p.id) else vm.updateLineQty(p.id, next)
                                }
                            },
                            bottomExtraPadding = if (cartLines.isNotEmpty()) 172.dp else 104.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (cartLines.isNotEmpty()) {
                            FastExpressCheckoutBar(
                                itemCount = cartLines.size,
                                totalFormatted = fmtMoney(currencySymbol, cartTotals.grandTotal),
                                customerName = selectedCustomer?.name,
                                onExpressCash = { handleExpressCheckout("CASH") },
                                onExpressUpi = { handleExpressCheckout("UPI") },
                                onOpenBill = { showCartModal = true },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(start = 12.dp, end = 12.dp, bottom = 92.dp)
                                    .testTag("pos_mobile_cart_bar")
                            )
                        }
                    }
                }
            }

            1 -> OrdersAndQuotesList(
                docs = quotesAndOrders,
                currencySymbol = currencySymbol,
                canCancel = canReturn,
                onView = { vm.openReceipt(it.id) },
                onMarkDelivered = { doc ->
                    vm.updateOrderStatus(branchId, actor, doc.id, "DELIVERED") { res ->
                        res.onSuccess { onShowMessage("${doc.invoiceNo} marked delivered") }
                            .onFailure { onShowMessage(it.message ?: "Update failed") }
                    }
                },
                onConvert = { convertSource = it },
                onCancelDoc = { cancelTargetDoc = it },
                onAmendDoc = { doc ->
                    vm.amendSaleDocument(branchId, actor, doc.id) { res ->
                        res.onSuccess { onShowMessage("Amended ${doc.invoiceNo} → ${it.sale.invoiceNo} (Draft)") }
                            .onFailure { onShowMessage(it.message ?: "Amend failed") }
                    }
                },
                modifier = Modifier.weight(1f)
            )

            2 -> InvoicesHistoryList(
                invoices = invoices,
                cashierSummaries = cashierSummaries,
                canReturn = canReturn,
                currencySymbol = currencySymbol,
                onViewReceipt = { vm.openReceipt(it.id) },
                onRepeatInvoice = { inv ->
                    vm.repeatInvoiceIntoCart(inv.id) { msg ->
                        onShowMessage(msg)
                        selectedTab = 0
                    }
                },
                onOpenReturn = { inv ->
                    scope.launch {
                        returnDetail = vm.loadSaleDetail(inv.id)
                    }
                },
                onCancelDoc = { cancelTargetDoc = it },
                onAmendDoc = { inv ->
                    vm.amendSaleDocument(branchId, actor, inv.id) { res ->
                        res.onSuccess {
                            onShowMessage("Amended ${inv.invoiceNo} → ${it.sale.invoiceNo} (Draft in Orders)")
                            selectedTab = 1
                        }.onFailure { onShowMessage(it.message ?: "Amend failed") }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showCartModal) {
        Dialog(onDismissRequest = { showCartModal = false }) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.88f)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Current Cart", style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = { showCartModal = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close cart")
                        }
                    }
                    CartPanel(
                        cartTotals = cartTotals,
                        productsById = productsById,
                        uomIndex = uomIndex,
                        pricingEval = pricingEval,
                        selectedCustomer = selectedCustomer,
                        customerPoints = selectedCustomer?.let { customerPointsMap[it.id] },
                        loyaltyConfig = loyaltyConfig,
                        taxInclusive = taxInclusive,
                        invoiceDiscValue = invoiceDiscValue,
                        currencySymbol = currencySymbol,
                        onPickCustomer = { showCustomerPicker = true },
                        onEditLine = { editingLine = it },
                        onSwitchLineUom = { line, opt -> vm.switchLineUom(line.lineKey, opt) },
                        onOpenPromoBreakdown = { showPromoBreakdown = true },
                        onStepQty = { line, delta ->
                            val step = WeightUnitHelper.stepperDelta(line.unit, line.sellByWeight) * if (delta < 0) -1.0 else 1.0
                            vm.updateLineQty(line.lineKey, line.qty + step)
                        },
                        onRemoveLine = { vm.removeLine(it.lineKey) },
                        onOpenDiscount = { showDiscountDialog = true },
                        onHold = {
                            showCartModal = false
                            showHoldNoteDialog = true
                        },
                        onClear = vm::clearCart,
                        onExpressCash = { handleExpressCheckout("CASH") },
                        onExpressUpi = { handleExpressCheckout("UPI") },
                        onCheckout = {
                            showCartModal = false
                            showCheckout = true
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        }
    }

    // Variants now expand inline inside each parent product card (zero popup interruption).

    weightTarget?.let { (prod, variant) ->
        val effectiveUnit = variant?.unit?.ifBlank { prod.unit } ?: prod.unit
        val effectivePrice = variant?.sellingPrice ?: prod.sellingPrice
        val effectiveStock = variant?.stockQty ?: prod.stockQty
        val title = if (variant != null) "${prod.name} (${variant.variantName})" else prod.name
        WeightEntryDialog(
            title = title,
            unit = effectiveUnit,
            unitPrice = effectivePrice,
            availableStock = effectiveStock,
            currencySymbol = currencySymbol,
            onAddQty = { qty ->
                haptic.tapLight()
                if (variant != null) vm.addVariant(prod, variant, qty)
                else vm.addProduct(prod, qty)
                weightTarget = null
            },
            onDismiss = { weightTarget = null }
        )
    }

    if (showScanner) {
        BarcodeScannerDialog(
            title = "Scan Product / Customer",
            onResult = { code ->
                showScanner = false
                vm.scanOrLookupAndAdd(code, onShowMessage)
            },
            onDismiss = { showScanner = false }
        )
    }

    editingLine?.let { line ->
        CartLineEditDialog(
            line = line,
            currencySymbol = currencySymbol,
            onSave = { q, p, dt, dv ->
                vm.updateLineDetails(line.lineKey, q, p, dt, dv)
                editingLine = null
            },
            onRemove = {
                vm.removeLine(line.lineKey)
                editingLine = null
            },
            onDismiss = { editingLine = null }
        )
    }

    if (showDiscountDialog) {
        InvoiceDiscountDialog(
            currentType = invoiceDiscType,
            currentValue = invoiceDiscValue,
            taxInclusive = taxInclusive,
            notes = cartNotes,
            currencySymbol = currencySymbol,
            onApply = { dt, dv, inc, note ->
                vm.setInvoiceDiscount(dt, dv)
                vm.setTaxInclusive(inc)
                vm.setCartNotes(note)
                showDiscountDialog = false
            },
            onDismiss = { showDiscountDialog = false }
        )
    }

    if (showCustomerPicker) {
        CustomerPickerDialog(
            customers = customers,
            balances = customerBalances,
            currencySymbol = currencySymbol,
            onSelect = {
                vm.selectCustomer(it)
                showCustomerPicker = false
            },
            onDismiss = { showCustomerPicker = false }
        )
    }

    if (showCheckout && cartLines.isNotEmpty()) {
        val bal = selectedCustomer?.let { customerBalances[it.id] ?: 0.0 } ?: 0.0
        val ptsBal = selectedCustomer?.let { customerPointsMap[it.id]?.balance ?: 0 } ?: 0
        val cfg = loyaltyConfig
        val maxRedeem = if (cfg != null) LoyaltyTierCalculator.maxRedeemablePoints(ptsBal, cartTotals.grandTotal, cfg) else 0
        CheckoutPaymentDialog(
            grandTotal = cartTotals.grandTotal,
            selectedCustomer = selectedCustomer,
            customerBalance = bal,
            canOverrideCreditLimit = canOverrideCredit,
            currencySymbol = currencySymbol,
            availablePoints = ptsBal,
            minRedeemPoints = cfg?.minRedeemPoints ?: 10,
            maxRedeemablePoints = maxRedeem,
            pointValue = cfg?.redeemValuePerPoint ?: 1.0,
            automationSettings = automationSettings,
            orgName = org.businessName,
            currencyCode = org.currencyCode,
            cartLines = cartTotals.lines,
            onOpenUpiSettings = onOpenSettings?.let { open ->
                {
                    showCheckout = false
                    open()
                }
            },
            onShowMessage = onShowMessage,
            onConfirmWithNote = { docType, payments, overrideCredit, redeemPts, splitNote ->
                val custSnap = selectedCustomer
                val prevBal = custSnap?.let { customerBalances[it.id] ?: 0.0 } ?: 0.0
                val creditAmt = payments.filter { it.method == "CREDIT" }.sumOf { it.amount }
                fun runCheckout(confirmNeg: Boolean) {
                    vm.checkout(
                        branchId, branchCode, actor, docType, payments, overrideCredit, redeemPts, splitNote,
                        negativeStockPolicy = stockPolicy, confirmNegativeStock = confirmNeg
                    ) { res ->
                        res.onSuccess {
                            showCheckout = false
                            onShowMessage("${it.detail.sale.invoiceNo} saved!")
                            if (custSnap != null && docType == "INVOICE" && creditAmt > 0.01) {
                                onAutoCreditSms(custSnap, it.detail.sale.invoiceNo, it.detail.sale.grandTotal, creditAmt, prevBal)
                            }
                        }.onFailure { err ->
                            handleStockError(err, "Checkout failed.") { runCheckout(true) }
                        }
                    }
                }
                runCheckout(false)
            },
            onConfirm = { docType, payments, overrideCredit, redeemPts ->
                val custSnap = selectedCustomer
                val prevBal = custSnap?.let { customerBalances[it.id] ?: 0.0 } ?: 0.0
                val creditAmt = payments.filter { it.method == "CREDIT" }.sumOf { it.amount }
                fun runCheckout(confirmNeg: Boolean) {
                    vm.checkout(
                        branchId, branchCode, actor, docType, payments, overrideCredit, redeemPts,
                        negativeStockPolicy = stockPolicy, confirmNegativeStock = confirmNeg
                    ) { res ->
                        res.onSuccess {
                            showCheckout = false
                            onShowMessage("${it.detail.sale.invoiceNo} saved!")
                            if (custSnap != null && docType == "INVOICE" && creditAmt > 0.01) {
                                onAutoCreditSms(custSnap, it.detail.sale.invoiceNo, it.detail.sale.grandTotal, creditAmt, prevBal)
                            }
                        }.onFailure { err ->
                            handleStockError(err, "Checkout failed.") { runCheckout(true) }
                        }
                    }
                }
                runCheckout(false)
            },
            onDismiss = { showCheckout = false }
        )
    }

    if (showHoldNoteDialog && cartLines.isNotEmpty()) {
        HoldBillNoteDialog(
            defaultLabel = selectedCustomer?.name ?: "Counter Hold",
            onHold = { label ->
                vm.holdCurrentBill(branchId, actor, label) { res ->
                    res.onSuccess {
                        showHoldNoteDialog = false
                        onShowMessage("Bill held (${it.label})")
                    }.onFailure {
                        onShowMessage(it.message ?: "Could not hold bill")
                    }
                }
            },
            onDismiss = { showHoldNoteDialog = false }
        )
    }

    convertSource?.let { doc ->
        val cust = customers.firstOrNull { it.id == doc.customerId }
        val bal = cust?.let { customerBalances[it.id] ?: 0.0 } ?: 0.0
        CheckoutPaymentDialog(
            grandTotal = doc.grandTotal,
            selectedCustomer = cust,
            customerBalance = bal,
            canOverrideCreditLimit = canOverrideCredit,
            allowDocumentModeSwitch = false,
            currencySymbol = currencySymbol,
            automationSettings = automationSettings,
            orgName = org.businessName,
            currencyCode = org.currencyCode,
            onOpenUpiSettings = onOpenSettings?.let { open ->
                {
                    convertSource = null
                    open()
                }
            },
            onShowMessage = onShowMessage,
            onConfirm = { _, payments, overrideCredit, _ ->
                val creditAmt = payments.filter { it.method == "CREDIT" }.sumOf { it.amount }
                fun runConvert(confirmNeg: Boolean) {
                    vm.convertToInvoice(
                        branchId, branchCode, actor, doc.id, payments, overrideCredit,
                        negativeStockPolicy = stockPolicy, confirmNegativeStock = confirmNeg
                    ) { res ->
                        res.onSuccess {
                            convertSource = null
                            onShowMessage("Converted to ${it.detail.sale.invoiceNo}")
                            if (cust != null && creditAmt > 0.01) {
                                onAutoCreditSms(cust, it.detail.sale.invoiceNo, it.detail.sale.grandTotal, creditAmt, bal)
                            }
                        }.onFailure { err ->
                            handleStockError(err, "Conversion failed.") { runConvert(true) }
                        }
                    }
                }
                runConvert(false)
            },
            onDismiss = { convertSource = null }
        )
    }

    if (showHeldBills) {
        HeldBillsDialog(
            bills = heldBills,
            onResume = {
                vm.resumeHeldBill(it)
                showHeldBills = false
                onShowMessage("Resumed ${it.label}")
            },
            onDiscard = { vm.discardHeldBill(it.id) },
            onDismiss = { showHeldBills = false }
        )
    }

    activeReceipt?.let { detail ->
        val matchedCustPhone = customers.firstOrNull { it.id == detail.sale.customerId }?.phone.orEmpty()
        ReceiptPreviewAndPrintDialog(
            org = org,
            detail = detail,
            changeDue = lastChangeDue,
            currencySymbol = currencySymbol,
            customerPhone = matchedCustPhone,
            defaultCountryCode = automationSettings.defaultCountryCode,
            upiVpa = automationSettings.upiVpa,
            footerNote = automationSettings.receiptFooterNote,
            onShowMessage = onShowMessage,
            onDismiss = vm::closeReceipt
        )
    }

    returnDetail?.let { detail ->
        ReturnSaleDialog(
            detail = detail,
            currencySymbol = currencySymbol,
            onConfirm = { qtys, method, reason ->
                vm.processReturn(branchId, actor, detail.sale.id, qtys, method, reason) { res ->
                    res.onSuccess { refunded ->
                        returnDetail = null
                        onShowMessage("Returned ${fmtMoney(currencySymbol, refunded)} via $method")
                    }.onFailure {
                        onShowMessage(it.message ?: "Return failed.")
                    }
                }
            },
            onDismiss = { returnDetail = null }
        )
    }

    if (showPromoBreakdown) {
        PromoBreakdownDialog(
            evaluation = pricingEval,
            currencySymbol = currencySymbol,
            onDismiss = { showPromoBreakdown = false }
        )
    }

    blockedShortfalls?.let { shortfalls ->
        NegativeStockBlockedDialog(
            shortfalls = shortfalls,
            onDismiss = { blockedShortfalls = null }
        )
    }

    warnPendingAction?.let { (shortfalls, retry) ->
        NegativeStockConfirmDialog(
            shortfalls = shortfalls,
            onGoBack = { warnPendingAction = null },
            onProceedAnyway = {
                warnPendingAction = null
                retry()
            }
        )
    }

    cancelTargetDoc?.let { doc ->
        val isInv = doc.docType == "INVOICE"
        CancelDocumentReasonDialog(
            docNumber = doc.invoiceNo,
            impactDescription = if (isInv) {
                "Cancelling reverses remaining items back into stock and adjusts customer credit or refund records."
            } else {
                "Marks this ${doc.docType.lowercase().replace("_", " ")} as Cancelled so it can be amended into a new Draft."
            },
            onConfirmCancel = { reason ->
                val target = doc
                cancelTargetDoc = null
                vm.cancelSaleDocument(branchId, actor, target.id, reason) { res ->
                    res.onSuccess { onShowMessage("Cancelled ${target.invoiceNo}") }
                        .onFailure { onShowMessage(it.message ?: "Could not cancel document.") }
                }
            },
            onDismiss = { cancelTargetDoc = null }
        )
    }
}

@Composable
private fun FastExpressCheckoutBar(
    itemCount: Int,
    totalFormatted: String,
    customerName: String?,
    onExpressCash: () -> Unit,
    onExpressUpi: () -> Unit,
    onOpenBill: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onOpenBill,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "$itemCount item${if (itemCount == 1) "" else "s"}" + (customerName?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = totalFormatted,
                        style = MaterialTheme.typography.titleMedium.merge(MonoTabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = onExpressCash,
                shape = RoundedCornerShape(14.dp),
                color = semantics.success,
                modifier = Modifier.height(48.dp).testTag("pos_express_cash_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Payments,
                        contentDescription = "Instant cash checkout",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Cash",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            Surface(
                onClick = onExpressUpi,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.height(48.dp).testTag("pos_express_upi_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.QrCode2,
                        contentDescription = "Instant UPI checkout",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "UPI",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogPane(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSubmitScanCode: (String) -> Unit,
    categories: List<String>,
    selectedCategory: String,
    onCategorySelect: (String) -> Unit,
    products: List<ProductEntity>,
    variantsByProductId: Map<String, List<ProductVariantEntity>> = emptyMap(),
    topProducts: List<ProductEntity> = emptyList(),
    cartQtyMap: Map<String, Double>,
    cartQtyByVariantId: Map<String, Double> = emptyMap(),
    expandedProductId: String? = null,
    currencySymbol: String,
    heldCount: Int,
    isGridView: Boolean = true,
    onToggleGridView: () -> Unit = {},
    isWide: Boolean = false,
    onOpenScanner: () -> Unit,
    onOpenHeld: () -> Unit,
    onAddProduct: (ProductEntity) -> Unit,
    onSelectVariant: (ProductEntity, ProductVariantEntity) -> Unit = { _, _ -> },
    onStepProductQty: (ProductEntity, Double) -> Unit,
    modifier: Modifier = Modifier,
    bottomExtraPadding: androidx.compose.ui.unit.Dp = 16.dp
) {
    val semantics = LocalNexusSemanticColors.current
    val reducedMotion = rememberReducedMotion()
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NexusTabTitle(
            title = "Sell",
            modifier = Modifier.staggeredEntrance(0, reducedMotion),
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onToggleGridView,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantics.borderSubtle),
                        modifier = Modifier.size(48.dp).testTag("pos_view_toggle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isGridView) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenHeld,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantics.borderSubtle),
                        modifier = Modifier.height(48.dp).testTag("pos_held_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.PauseCircleOutline,
                                contentDescription = "Held bills",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (heldCount > 0) "$heldCount held" else "Held",
                                style = TabularNumberStyle.merge(MaterialTheme.typography.labelLarge),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        )

        CeramicComboboxSearch(
            query = searchQuery,
            onQueryChange = onSearchChange,
            placeholder = "Search item, SKU, or scan barcode",
            suggestions = products,
            itemKey = { it.id },
            itemTitle = { it.name },
            itemSubtitle = { p ->
                val stockTxt = WeightUnitHelper.formatQtyWithUnit(p.stockQty, p.unit)
                val extra = when {
                    variantsByProductId[p.id]?.isNotEmpty() == true -> " · ${variantsByProductId[p.id]!!.size} variants"
                    WeightUnitHelper.isWeightedProduct(p.unit, p.sellByWeight) -> " · By weight"
                    else -> ""
                }
                val stockLabel = if (p.stockQty <= 0.0) "$stockTxt (sellable)" else "$stockTxt left"
                "${p.categoryName} · $stockLabel$extra"
            },
            itemTrailing = { p -> "+ ${fmtMoney(currencySymbol, p.sellingPrice)}" },
            onSelect = { product ->
                onAddProduct(product)
                onSearchChange("")
            },
            onScanBarcode = onOpenScanner,
            onSearchAction = { onSubmitScanCode(searchQuery) },
            searchTestTag = "pos_search_input",
            scanTestTag = "pos_scan_button"
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = selectedCategory == "ALL",
                onClick = { onCategorySelect("ALL") },
                label = { Text("All") },
                shape = RoundedCornerShape(50)
            )
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onCategorySelect(cat) },
                    label = { Text(cat) },
                    shape = RoundedCornerShape(50)
                )
            }
        }

        if (searchQuery.isBlank() && selectedCategory == "ALL" && topProducts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.FlashOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Quick Add · Tap to Bill",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    topProducts.forEach { tp ->
                        val qty = cartQtyMap[tp.id] ?: 0.0
                        Surface(
                            onClick = { onAddProduct(tp) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (qty > 0.0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (qty > 0.0) MaterialTheme.colorScheme.primary else semantics.borderSubtle
                            ),
                            modifier = Modifier.height(48.dp).testTag("pos_quick_add_${tp.sku}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tp.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (qty > 0.0) "×${trimPosQty(qty)}" else fmtMoney(currencySymbol, tp.sellingPrice),
                                    style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                                    color = if (qty > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (products.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (searchQuery.isBlank()) "No products found. Add items in the Stock tab." else "No item matches \"$searchQuery\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isWide) 3 else 2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomExtraPadding),
                modifier = Modifier.weight(1f)
            ) {
                items(
                    items = products,
                    key = { it.id },
                    span = { p ->
                        if (p.id == expandedProductId && !variantsByProductId[p.id].isNullOrEmpty()) {
                            GridItemSpan(maxLineSpan)
                        } else {
                            GridItemSpan(1)
                        }
                    }
                ) { p ->
                    val variants = variantsByProductId[p.id].orEmpty()
                    PosProductGridCard(
                        product = p,
                        variants = variants,
                        qtyInCart = cartQtyMap[p.id] ?: 0.0,
                        cartQtyByVariantId = cartQtyByVariantId,
                        isExpanded = p.id == expandedProductId && variants.isNotEmpty(),
                        currencySymbol = currencySymbol,
                        onTapParent = { onAddProduct(p) },
                        onSelectVariant = { v -> onSelectVariant(p, v) }
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = bottomExtraPadding),
                modifier = Modifier.weight(1f)
            ) {
                items(products, key = { it.id }) { p ->
                    val variants = variantsByProductId[p.id].orEmpty()
                    PosProductListCard(
                        product = p,
                        variants = variants,
                        qtyInCart = cartQtyMap[p.id] ?: 0.0,
                        cartQtyByVariantId = cartQtyByVariantId,
                        isExpanded = p.id == expandedProductId && variants.isNotEmpty(),
                        currencySymbol = currencySymbol,
                        onTapParent = { onAddProduct(p) },
                        onStepQty = { delta -> onStepProductQty(p, delta) },
                        onSelectVariant = { v -> onSelectVariant(p, v) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CartPanel(
    cartTotals: CartTotals,
    productsById: Map<String, ProductEntity> = emptyMap(),
    uomIndex: UomLookupIndex = UomLookupIndex.EMPTY,
    pricingEval: PricingEvaluationResult = PricingEvaluationResult.NONE,
    selectedCustomer: CustomerEntity?,
    customerPoints: CustomerPointsSummary? = null,
    loyaltyConfig: LoyaltyConfigEntity? = null,
    taxInclusive: Boolean,
    invoiceDiscValue: Double,
    currencySymbol: String,
    onPickCustomer: () -> Unit,
    onEditLine: (CartLine) -> Unit,
    onSwitchLineUom: (CartLine, UomOption) -> Unit = { _, _ -> },
    onOpenPromoBreakdown: () -> Unit = {},
    onStepQty: (CartLine, Double) -> Unit,
    onRemoveLine: (CartLine) -> Unit,
    onOpenDiscount: () -> Unit,
    onHold: () -> Unit,
    onClear: () -> Unit,
    onExpressCash: () -> Unit = {},
    onExpressUpi: () -> Unit = {},
    onCheckout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    Column(modifier = modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Customer selector chip
        Surface(
            onClick = onPickCustomer,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth().testTag("pos_customer_picker_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "Select customer", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                val tierText = if (customerPoints != null && loyaltyConfig != null) {
                    val tier = LoyaltyTierCalculator.evaluate(customerPoints.lifetimeEarned, loyaltyConfig)
                    " · ${tier.tier.label} (${customerPoints.balance} pts)"
                } else ""
                Text(
                    text = selectedCustomer?.let { "${it.name}$tierText" } ?: "Walk-in Customer (Tap to attach)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (cartTotals.lines.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.ShoppingCart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        "Tap products or scan barcode to build a bill.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(cartTotals.lines, key = { it.source.lineKey }) { cl ->
                    val line = cl.source
                    val willOversell = line.maxAvailableStock - line.qty < 0.0
                    val isWeighted = line.sellByWeight || WeightUnitHelper.isWeightOrVolumeUnit(line.unit)
                    val unitShort = WeightUnitHelper.shortUnitLabel(line.unit)
                    val qtyLabel = if (isWeighted) {
                        WeightUnitHelper.friendlyWeightDisplay(line.qty, line.unit)
                    } else {
                        WeightUnitHelper.formatQty(line.qty)
                    }
                    Surface(
                        onClick = { onEditLine(line) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (willOversell) semantics.warning.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (willOversell) semantics.warning.copy(alpha = 0.55f) else semantics.borderSubtle
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = line.displayTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = fmtMoney(currencySymbol, cl.lineTotal),
                                    style = MaterialTheme.typography.titleSmall.merge(MonoTabularStyle),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${fmtMoney(currencySymbol, line.unitPrice)}/$unitShort" +
                                        if (cl.totalDiscountAmount > 0.0) " · Disc -${fmtMoney(currencySymbol, cl.totalDiscountAmount)}" else "",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onStepQty(line, -1.0) }) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = qtyLabel,
                                        style = MaterialTheme.typography.labelLarge.merge(MonoTabularStyle),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    IconButton(onClick = { onStepQty(line, 1.0) }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onRemoveLine(line) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            val parentProduct = productsById[line.productId]
                            val uomOptions = if (!line.isFreeItem && parentProduct != null && line.variantId.isBlank()) {
                                uomIndex.optionsForProduct(
                                    productId = parentProduct.id,
                                    baseUnit = parentProduct.unit,
                                    baseSellingPrice = parentProduct.sellingPrice,
                                    basePurchasePrice = parentProduct.purchasePrice
                                )
                            } else emptyList()
                            if (line.isFreeItem || line.appliedRuleTitle.isNotBlank() || uomOptions.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (line.isFreeItem) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = semantics.success.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "FREE · ${line.appliedRuleTitle}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = semantics.success,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (line.appliedRuleTitle.isNotBlank()) {
                                        Surface(
                                            onClick = onOpenPromoBreakdown,
                                            shape = RoundedCornerShape(50),
                                            color = semantics.success.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "Promo: ${line.appliedRuleTitle}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = semantics.success,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (uomOptions.size > 1) {
                                        uomOptions.forEach { opt ->
                                            val isCurrent = line.unit.equals(opt.uom, true)
                                            Surface(
                                                onClick = { if (!isCurrent) onSwitchLineUom(line, opt) },
                                                shape = RoundedCornerShape(50),
                                                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                border = if (isCurrent) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else null,
                                                modifier = Modifier.testTag("cart_uom_chip_${opt.uom.lowercase()}")
                                            ) {
                                                Text(
                                                    text = WeightUnitHelper.shortUnitLabel(opt.uom).uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (kotlin.math.abs(line.conversionFactor - 1.0) > 0.0001) {
                                Text(
                                    text = UomConversionHelper.formatConversionHint(line.qty, line.unit, line.conversionFactor, line.baseUnit),
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            if (willOversell && !line.isFreeItem) {
                                Text(
                                    text = "Unrecorded stock · reconcile later",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantics.warning,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        if (pricingEval.hasPromos) {
            Surface(
                onClick = onOpenPromoBreakdown,
                shape = RoundedCornerShape(12.dp),
                color = semantics.success.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, semantics.success.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("cart_promo_summary_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Rounded.LocalOffer,
                            contentDescription = "Applied promotions",
                            tint = semantics.success,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Promo Applied: ${pricingEval.summaryLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = semantics.success,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "-${fmtMoney(currencySymbol, pricingEval.totalSavings)}",
                        style = MaterialTheme.typography.labelMedium.merge(MonoTabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = semantics.success
                    )
                }
            }
        }

        HorizontalDivider()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(fmtMoney(currencySymbol, cartTotals.subtotal), style = MaterialTheme.typography.bodySmall.merge(MonoTabularStyle))
        }
        if (cartTotals.discountTotal > 0.0) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Discounts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Text("-${fmtMoney(currencySymbol, cartTotals.discountTotal)}", style = MaterialTheme.typography.bodySmall.merge(MonoTabularStyle), color = MaterialTheme.colorScheme.primary)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Tax (${if (taxInclusive) "Incl." else "Excl."})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(fmtMoney(currencySymbol, cartTotals.taxTotal), style = MaterialTheme.typography.bodySmall.merge(MonoTabularStyle))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Grand Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = fmtMoney(currencySymbol, cartTotals.grandTotal),
                style = MaterialTheme.typography.headlineSmall.merge(MonoTabularStyle),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onOpenDiscount, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (invoiceDiscValue > 0.0) "Disc*" else "Disc", maxLines = 1)
            }
            OutlinedButton(onClick = onHold, enabled = cartTotals.lines.isNotEmpty(), modifier = Modifier.weight(1f)) {
                Text("Hold", maxLines = 1)
            }
            TextButton(onClick = onClear, enabled = cartTotals.lines.isNotEmpty()) {
                Text("Clear", color = MaterialTheme.colorScheme.error)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onExpressCash,
                enabled = cartTotals.lines.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                color = if (cartTotals.lines.isNotEmpty()) semantics.success.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (cartTotals.lines.isNotEmpty()) semantics.success.copy(alpha = 0.45f) else semantics.borderSubtle
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("pos_panel_express_cash")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Payments,
                        contentDescription = "Quick Cash Checkout",
                        tint = if (cartTotals.lines.isNotEmpty()) semantics.success else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Quick Cash",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (cartTotals.lines.isNotEmpty()) semantics.success else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = onExpressUpi,
                enabled = cartTotals.lines.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                color = if (cartTotals.lines.isNotEmpty()) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (cartTotals.lines.isNotEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else semantics.borderSubtle
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("pos_panel_express_upi")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.QrCode2,
                        contentDescription = "Quick UPI Checkout",
                        tint = if (cartTotals.lines.isNotEmpty()) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Quick UPI",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (cartTotals.lines.isNotEmpty()) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        Button(
            onClick = onCheckout,
            enabled = cartTotals.lines.isNotEmpty(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pos_checkout_button")
        ) {
            Text(
                text = "Charge / Split ${fmtMoney(currencySymbol, cartTotals.grandTotal)}",
                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun OrdersAndQuotesList(
    docs: List<SaleEntity>,
    currencySymbol: String,
    canCancel: Boolean = true,
    onView: (SaleEntity) -> Unit,
    onMarkDelivered: (SaleEntity) -> Unit,
    onConvert: (SaleEntity) -> Unit,
    onCancelDoc: (SaleEntity) -> Unit = {},
    onAmendDoc: (SaleEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    if (docs.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text("No quotations or sales orders yet. Save one during checkout.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(docs, key = { it.id }) { doc ->
            val docState = DocStatus.fromCode(doc.docstatus)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${doc.invoiceNo} · ${doc.docType.replace("_", " ")}", style = MaterialTheme.typography.titleSmall)
                            Text("${doc.customerName} · ${fmt.format(Date(doc.createdAtMs))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmendedFromHint(doc.amendedFrom)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(fmtMoney(currencySymbol, doc.grandTotal), style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                            DocStatusBadge(docstatus = doc.docstatus)
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { onView(doc) }) { Text("View / PDF") }
                        if (doc.docType == "SALES_ORDER" && doc.status == "OPEN" && docState != DocStatus.CANCELLED) {
                            TextButton(onClick = { onMarkDelivered(doc) }) { Text("Mark Delivered") }
                        }
                        if (doc.status != "CONVERTED" && docState != DocStatus.CANCELLED) {
                            Button(onClick = { onConvert(doc) }) { Text("Convert to Invoice") }
                        }
                        if (canCancel && docState == DocStatus.SUBMITTED && doc.status != "CONVERTED") {
                            TextButton(onClick = { onCancelDoc(doc) }) {
                                Text("Cancel", color = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (docState == DocStatus.CANCELLED) {
                            OutlinedButton(onClick = { onAmendDoc(doc) }) {
                                Text("Amend")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoicesHistoryList(
    invoices: List<SaleEntity>,
    cashierSummaries: List<CashierSalesSummary>,
    canReturn: Boolean,
    currencySymbol: String,
    onViewReceipt: (SaleEntity) -> Unit,
    onRepeatInvoice: (SaleEntity) -> Unit,
    onOpenReturn: (SaleEntity) -> Unit,
    onCancelDoc: (SaleEntity) -> Unit = {},
    onAmendDoc: (SaleEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (cashierSummaries.isNotEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Today by Cashier", style = MaterialTheme.typography.titleSmall)
                        cashierSummaries.forEach { cs ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${cs.cashierName} (${cs.billCount} bills)", style = MaterialTheme.typography.bodySmall)
                                Text(fmtMoney(currencySymbol, cs.totalSales), style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        if (invoices.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("No invoices yet. Complete a sale from the Billing tab.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(invoices, key = { it.id }) { inv ->
                val docState = DocStatus.fromCode(inv.docstatus)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(inv.invoiceNo, style = MaterialTheme.typography.titleSmall)
                                Text("${inv.customerName} · ${inv.cashierName} · ${fmt.format(Date(inv.createdAtMs))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(inv.paymentSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (inv.appliedPricingRuleSummary.isNotBlank()) {
                                    Text(
                                        "Promo: ${inv.appliedPricingRuleSummary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LocalNexusSemanticColors.current.success,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                AmendedFromHint(inv.amendedFrom)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(fmtMoney(currencySymbol, inv.grandTotal), style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                                DocStatusBadge(docstatus = inv.docstatus)
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(onClick = { onViewReceipt(inv) }) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Receipt")
                            }
                            TextButton(
                                onClick = { onRepeatInvoice(inv) },
                                modifier = Modifier.testTag("invoice_repeat_${inv.invoiceNo}")
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Repeat")
                            }
                            if (canReturn && docState == DocStatus.SUBMITTED && (inv.status == "COMPLETED" || inv.status == "PARTIAL_RETURN")) {
                                TextButton(onClick = { onOpenReturn(inv) }) {
                                    Icon(Icons.Rounded.Undo, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Return", color = MaterialTheme.colorScheme.error)
                                }
                                TextButton(onClick = { onCancelDoc(inv) }) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (docState == DocStatus.CANCELLED) {
                                OutlinedButton(onClick = { onAmendDoc(inv) }) {
                                    Text("Amend")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
