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
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Undo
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
import com.example.core.data.SaleDetail
import com.example.core.database.BranchEntity
import com.example.core.database.CashierSalesSummary
import com.example.core.database.CustomerEntity
import com.example.core.database.CustomerPointsSummary
import com.example.core.database.EmployeeEntity
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RestaurantTableEntity
import com.example.core.database.SaleEntity
import com.example.core.hardware.BarcodeScannerDialog
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.FloatingViewBillBar
import com.example.ui.components.NexusInlinePillStepper
import com.example.ui.components.NexusTabTitle
import com.example.ui.components.NexusTextField
import com.example.ui.components.ProductCategoryGlyph
import com.example.ui.components.confirmTick
import com.example.ui.components.staggeredEntrance
import com.example.ui.components.tapLight
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.LocalNexusSemanticColors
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
    automationSettings: AutomationSettings = AutomationSettings()
) {
    val haptic = LocalHapticFeedback.current
    val products by vm.products.collectAsStateWithLifecycle()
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

    val role = EmployeeRole.fromRaw(actor.role)
    val canReturn = RbacPolicy.hasPermission(role, Permission.PROCESS_RETURNS)
    val canOverrideCredit = RbacPolicy.hasPermission(role, Permission.CREDIT_LIMIT_OVERRIDE)
    val scope = rememberCoroutineScope()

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
    var convertSource by remember { mutableStateOf<SaleEntity?>(null) }
    var returnDetail by remember { mutableStateOf<SaleDetail?>(null) }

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
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            listOf("Billing", "Orders & Quotes", "History").forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("pos_tab_${label.lowercase().replace(" ", "_").replace("&", "and")}")
                )
            }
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
                            topProducts = quickTopProducts,
                            cartQtyMap = cartLines.associate { it.productId to it.qty },
                            currencySymbol = currencySymbol,
                            heldCount = heldBills.size,
                            onOpenScanner = { showScanner = true },
                            onOpenHeld = { showHeldBills = true },
                            onAddProduct = {
                                haptic.tapLight()
                                vm.addProduct(it, 1.0)
                            },
                            onStepProductQty = { p, delta ->
                                val cur = cartLines.firstOrNull { it.productId == p.id }?.qty ?: 0.0
                                val next = cur + delta
                                if (next <= 0.0) vm.removeLine(p.id) else vm.updateLineQty(p.id, next)
                            },
                            modifier = Modifier.weight(1.35f).fillMaxHeight()
                        )
                        VerticalDivider()
                        CartPanel(
                            cartTotals = cartTotals,
                            selectedCustomer = selectedCustomer,
                            customerPoints = selectedCustomer?.let { customerPointsMap[it.id] },
                            loyaltyConfig = loyaltyConfig,
                            taxInclusive = taxInclusive,
                            invoiceDiscValue = invoiceDiscValue,
                            currencySymbol = currencySymbol,
                            onPickCustomer = { showCustomerPicker = true },
                            onEditLine = { editingLine = it },
                            onStepQty = { line, delta -> vm.updateLineQty(line.productId, line.qty + delta) },
                            onRemoveLine = { vm.removeLine(it.productId) },
                            onOpenDiscount = { showDiscountDialog = true },
                            onHold = { showHoldNoteDialog = true },
                            onClear = vm::clearCart,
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
                            topProducts = quickTopProducts,
                            cartQtyMap = cartLines.associate { it.productId to it.qty },
                            currencySymbol = currencySymbol,
                            heldCount = heldBills.size,
                            onOpenScanner = { showScanner = true },
                            onOpenHeld = { showHeldBills = true },
                            onAddProduct = {
                                haptic.tapLight()
                                vm.addProduct(it, 1.0)
                            },
                            onStepProductQty = { p, delta ->
                                val cur = cartLines.firstOrNull { it.productId == p.id }?.qty ?: 0.0
                                val next = cur + delta
                                if (next <= 0.0) vm.removeLine(p.id) else vm.updateLineQty(p.id, next)
                            },
                            bottomExtraPadding = if (cartLines.isNotEmpty()) 84.dp else 16.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                        FloatingViewBillBar(
                            visible = cartLines.isNotEmpty(),
                            itemCount = cartLines.sumOf { it.qty.toInt().coerceAtLeast(1) },
                            totalFormatted = fmtMoney(currencySymbol, cartTotals.grandTotal),
                            label = if (selectedCustomer != null) "View bill · ${selectedCustomer!!.name}" else "View bill",
                            onClick = { showCartModal = true },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("pos_mobile_cart_bar")
                        )
                    }
                }
            }

            1 -> OrdersAndQuotesList(
                docs = quotesAndOrders,
                currencySymbol = currencySymbol,
                onView = { vm.openReceipt(it.id) },
                onMarkDelivered = { doc ->
                    vm.updateOrderStatus(branchId, actor, doc.id, "DELIVERED") { res ->
                        res.onSuccess { onShowMessage("${doc.invoiceNo} marked delivered") }
                            .onFailure { onShowMessage(it.message ?: "Update failed") }
                    }
                },
                onConvert = { convertSource = it },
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
                        selectedCustomer = selectedCustomer,
                        customerPoints = selectedCustomer?.let { customerPointsMap[it.id] },
                        loyaltyConfig = loyaltyConfig,
                        taxInclusive = taxInclusive,
                        invoiceDiscValue = invoiceDiscValue,
                        currencySymbol = currencySymbol,
                        onPickCustomer = { showCustomerPicker = true },
                        onEditLine = { editingLine = it },
                        onStepQty = { line, delta -> vm.updateLineQty(line.productId, line.qty + delta) },
                        onRemoveLine = { vm.removeLine(it.productId) },
                        onOpenDiscount = { showDiscountDialog = true },
                        onHold = {
                            showCartModal = false
                            showHoldNoteDialog = true
                        },
                        onClear = vm::clearCart,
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
                vm.updateLineDetails(line.productId, q, p, dt, dv)
                editingLine = null
            },
            onRemove = {
                vm.removeLine(line.productId)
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
            onConfirmWithNote = { docType, payments, overrideCredit, redeemPts, splitNote ->
                vm.checkout(branchId, branchCode, actor, docType, payments, overrideCredit, redeemPts, splitNote) { res ->
                    res.onSuccess {
                        showCheckout = false
                        onShowMessage("${it.detail.sale.invoiceNo} saved!")
                    }.onFailure {
                        onShowMessage(it.message ?: "Checkout failed.")
                    }
                }
            },
            onConfirm = { docType, payments, overrideCredit, redeemPts ->
                vm.checkout(branchId, branchCode, actor, docType, payments, overrideCredit, redeemPts) { res ->
                    res.onSuccess {
                        showCheckout = false
                        onShowMessage("${it.detail.sale.invoiceNo} saved!")
                    }.onFailure {
                        onShowMessage(it.message ?: "Checkout failed.")
                    }
                }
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
            onConfirm = { _, payments, overrideCredit, _ ->
                vm.convertToInvoice(branchId, branchCode, actor, doc.id, payments, overrideCredit) { res ->
                    res.onSuccess {
                        convertSource = null
                        onShowMessage("Converted to ${it.detail.sale.invoiceNo}")
                    }.onFailure {
                        onShowMessage(it.message ?: "Conversion failed.")
                    }
                }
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
    topProducts: List<ProductEntity> = emptyList(),
    cartQtyMap: Map<String, Double>,
    currencySymbol: String,
    heldCount: Int,
    onOpenScanner: () -> Unit,
    onOpenHeld: () -> Unit,
    onAddProduct: (ProductEntity) -> Unit,
    onStepProductQty: (ProductEntity, Double) -> Unit,
    modifier: Modifier = Modifier,
    bottomExtraPadding: androidx.compose.ui.unit.Dp = 16.dp
) {
    val semantics = LocalNexusSemanticColors.current
    val reducedMotion = rememberReducedMotion()
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NexusTabTitle(
            title = "Sell",
            modifier = Modifier.staggeredEntrance(0, reducedMotion),
            trailing = {
                Surface(
                    onClick = onOpenHeld,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantics.borderSubtle),
                    modifier = Modifier.height(48.dp).testTag("pos_held_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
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
        )

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NexusTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                label = "Search item or barcode",
                infoTitle = "POS Search & Scan",
                infoText = "Type a product name, SKU, or barcode—or press Search/Enter after using a hardware scanner to add the matching item straight to the cart.",
                infoExample = "Milk, SKU-102, or 8901234567890",
                leadingIcon = Icons.Rounded.Search,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitScanCode(searchQuery) }),
                inputTestTag = "pos_search_input",
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onOpenScanner,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantics.borderSubtle),
                modifier = Modifier.size(52.dp).testTag("pos_scan_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.QrCodeScanner,
                        contentDescription = "Scan barcode",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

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
                        text = "Quick Add · Frequent",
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
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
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
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = bottomExtraPadding),
                modifier = Modifier.weight(1f)
            ) {
                items(products, key = { it.id }) { p ->
                    val qtyInCart = cartQtyMap[p.id] ?: 0.0
                    val isOut = p.stockQty <= 0.0
                    Surface(
                        onClick = { if (!isOut) onAddProduct(p) },
                        enabled = !isOut,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (qtyInCart > 0.0) 1.5.dp else 1.dp,
                            color = if (qtyInCart > 0.0) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else semantics.borderSubtle
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("pos_product_${p.sku}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProductCategoryGlyph(category = p.categoryName)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isOut) 0.55f else 1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isOut) "Out of stock" else "${trimPosQty(p.stockQty)} ${p.unit} left · ${p.categoryName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        isOut -> MaterialTheme.colorScheme.error
                                        p.stockQty <= p.minStock -> semantics.warning
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (qtyInCart > 0.0) {
                                NexusInlinePillStepper(
                                    qtyLabel = trimPosQty(qtyInCart),
                                    productName = p.name,
                                    onDecrement = { onStepProductQty(p, -1.0) },
                                    onIncrement = { onStepProductQty(p, 1.0) }
                                )
                            } else {
                                Text(
                                    text = fmtMoney(currencySymbol, p.sellingPrice),
                                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                    color = if (isOut) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartPanel(
    cartTotals: CartTotals,
    selectedCustomer: CustomerEntity?,
    customerPoints: CustomerPointsSummary? = null,
    loyaltyConfig: LoyaltyConfigEntity? = null,
    taxInclusive: Boolean,
    invoiceDiscValue: Double,
    currencySymbol: String,
    onPickCustomer: () -> Unit,
    onEditLine: (CartLine) -> Unit,
    onStepQty: (CartLine, Double) -> Unit,
    onRemoveLine: (CartLine) -> Unit,
    onOpenDiscount: () -> Unit,
    onHold: () -> Unit,
    onClear: () -> Unit,
    onCheckout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Customer selector chip
        Surface(
            onClick = onPickCustomer,
            shape = MaterialTheme.shapes.small,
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
                Text("Tap products or scan barcode to build a bill.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(cartTotals.lines, key = { it.source.productId }) { cl ->
                    val line = cl.source
                    Surface(
                        onClick = { onEditLine(line) },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(line.productName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(
                                    text = fmtMoney(currencySymbol, cl.lineTotal),
                                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${fmtMoney(currencySymbol, line.unitPrice)}/${line.unit}" +
                                        if (cl.totalDiscountAmount > 0.0) " · Disc -${fmtMoney(currencySymbol, cl.totalDiscountAmount)}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onStepQty(line, -1.0) }) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(18.dp))
                                    }
                                    Text(trimPosQty(line.qty), style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle))
                                    IconButton(onClick = { onStepQty(line, 1.0) }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onRemoveLine(line) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(fmtMoney(currencySymbol, cartTotals.subtotal), style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle))
        }
        if (cartTotals.discountTotal > 0.0) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Discounts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Text("-${fmtMoney(currencySymbol, cartTotals.discountTotal)}", style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle), color = MaterialTheme.colorScheme.primary)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Tax (${if (taxInclusive) "Incl." else "Excl."})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(fmtMoney(currencySymbol, cartTotals.taxTotal), style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Grand Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = fmtMoney(currencySymbol, cartTotals.grandTotal),
                style = MaterialTheme.typography.headlineSmall.merge(TabularNumberStyle),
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

        Button(
            onClick = onCheckout,
            enabled = cartTotals.lines.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pos_checkout_button")
        ) {
            Text("Charge ${fmtMoney(currencySymbol, cartTotals.grandTotal)}")
        }
    }
}

@Composable
private fun OrdersAndQuotesList(
    docs: List<SaleEntity>,
    currencySymbol: String,
    onView: (SaleEntity) -> Unit,
    onMarkDelivered: (SaleEntity) -> Unit,
    onConvert: (SaleEntity) -> Unit,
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
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${doc.invoiceNo} · ${doc.docType.replace("_", " ")}", style = MaterialTheme.typography.titleSmall)
                            Text("${doc.customerName} · ${fmt.format(Date(doc.createdAtMs))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(fmtMoney(currencySymbol, doc.grandTotal), style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(doc.status, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onView(doc) }) { Text("View / PDF") }
                        if (doc.docType == "SALES_ORDER" && doc.status == "OPEN") {
                            TextButton(onClick = { onMarkDelivered(doc) }) { Text("Mark Delivered") }
                        }
                        if (doc.status != "CONVERTED") {
                            Button(onClick = { onConvert(doc) }) { Text("Convert to Invoice") }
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
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inv.invoiceNo, style = MaterialTheme.typography.titleSmall)
                                Text("${inv.customerName} · ${inv.cashierName} · ${fmt.format(Date(inv.createdAtMs))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(inv.paymentSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(fmtMoney(currencySymbol, inv.grandTotal), style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                                val isReturned = inv.status == "RETURNED" || inv.status == "PARTIAL_RETURN"
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isReturned) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = inv.status.replace("_", " "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isReturned) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            if (canReturn && (inv.status == "COMPLETED" || inv.status == "PARTIAL_RETURN")) {
                                TextButton(onClick = { onOpenReturn(inv) }) {
                                    Icon(Icons.Rounded.Undo, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Return", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
