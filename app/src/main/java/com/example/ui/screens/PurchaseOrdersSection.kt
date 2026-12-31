package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.data.PoLineDraft
import com.example.core.database.ProductEntity
import com.example.core.database.PurchaseOrderEntity
import com.example.core.database.PurchaseOrderItemEntity
import com.example.core.database.SupplierEntity
import com.example.core.domain.DocStatus
import com.example.core.domain.UomConversionHelper
import com.example.core.domain.UomLookupIndex
import com.example.core.util.NexusFormatters
import com.example.ui.components.AmendedFromHint
import com.example.ui.components.CancelDocumentReasonDialog
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.DocStatusBadge
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FoldingActionCard
import com.example.ui.components.FormInfoPill
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.MorphingFilterTriggerButton
import com.example.ui.components.NexusDestructiveButton
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.launch

@Composable
fun PurchaseOrdersSection(
    orders: List<PurchaseOrderEntity>,
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    uomIndex: UomLookupIndex = UomLookupIndex.EMPTY,
    currencySymbol: String,
    canEdit: Boolean,
    statusFilterLabel: String = "All",
    activeFilterCount: Int = 0,
    totalOrderCount: Int = orders.size,
    onOpenFilters: (() -> Unit)? = null,
    onClearFilter: (() -> Unit)? = null,
    onCreatePo: (SupplierEntity, List<PoLineDraft>, String) -> Unit,
    onReceivePo: (PurchaseOrderEntity) -> Unit,
    onLoadPoItems: suspend (String) -> List<PurchaseOrderItemEntity> = { emptyList() },
    onUpdatePo: (PurchaseOrderEntity, SupplierEntity, List<PoLineDraft>, String) -> Unit = { _, _, _, _ -> },
    onSubmitPo: (PurchaseOrderEntity) -> Unit = {},
    onCancelPo: (PurchaseOrderEntity, String) -> Unit = { _, _ -> },
    onAmendPo: (PurchaseOrderEntity) -> Unit = {},
    onOpenTimeline: ((PurchaseOrderEntity) -> Unit)? = null
) {
    val semantics = LocalNexusSemanticColors.current
    val scope = rememberCoroutineScope()
    var showCreate by remember { mutableStateOf(false) }
    var editingPo by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    var editingLines by remember { mutableStateOf<List<PoLineDraft>>(emptyList()) }
    var cancelTarget by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    var expandedPoId by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onOpenFilters != null) {
                MorphingFilterTriggerButton(
                    activeCount = activeFilterCount,
                    onClick = onOpenFilters,
                    modifier = Modifier.testTag("po_filter_trigger")
                )
            }
            if (activeFilterCount > 0 && onClearFilter != null) {
                InputChip(
                    selected = true,
                    onClick = onClearFilter,
                    label = { Text(statusFilterLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear filter", modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            } else if (onOpenFilters != null) {
                Text(
                    text = "${orders.size} of $totalOrderCount POs",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            if (activeFilterCount > 0 && onClearFilter != null) {
                Spacer(modifier = Modifier.weight(1f))
            }
            if (canEdit) {
                Button(
                    onClick = { showCreate = true },
                    enabled = suppliers.isNotEmpty() && products.isNotEmpty(),
                    shape = RoundedCornerShape(NexusRadius.md),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("new_po_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New PO")
                }
            }
        }
        if (canEdit && (suppliers.isEmpty() || products.isEmpty())) {
            Text(
                "Add at least one product and one supplier to raise a Purchase Order.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (orders.isEmpty()) {
            EmptyHintCard(
                if (activeFilterCount > 0) "No Purchase Orders match '$statusFilterLabel'."
                else "No Purchase Orders yet. Create a PO and receive it as GRN to update stock and supplier payables atomically."
            )
        } else {
            orders.forEach { po ->
                val docState = DocStatus.fromCode(po.docstatus)
                val isDraft = docState == DocStatus.DRAFT
                val isOrdered = po.status == "ORDERED" && docState == DocStatus.SUBMITTED
                val isOpen = (po.status == "ORDERED" || po.status == "PARTIAL") && docState == DocStatus.SUBMITTED
                val isCancelled = docState == DocStatus.CANCELLED || po.status == "CANCELLED"
                val isExpanded = expandedPoId == po.id
                val statusStripColor = when {
                    isCancelled -> semantics.expense
                    isDraft -> semantics.warning
                    po.status == "RECEIVED" -> semantics.income
                    else -> MaterialTheme.colorScheme.primary
                }
                FoldingActionCard(
                    expanded = isExpanded,
                    onToggleExpanded = {
                        expandedPoId = if (isExpanded) null else po.id
                    },
                    modifier = Modifier.testTag("po_fold_card_${po.poNumber.lowercase()}"),
                    headerContent = {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(statusStripColor)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(po.poNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${po.supplierName} · ${NexusFormatters.formatDateTimeShort(po.createdAtMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Total",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    MoneyAmountText(
                                        amount = po.totalAmount,
                                        currencySymbol = currencySymbol,
                                        kind = if (isCancelled) MoneyKind.DEFAULT else MoneyKind.EXPENSE,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                AmendedFromHint(po.amendedFrom)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                DocStatusBadge(docstatus = po.docstatus)
                                if (docState == DocStatus.SUBMITTED && po.status != "ORDERED") {
                                    val pillBg = if (po.status == "RECEIVED") semantics.incomeContainer else semantics.tonalSurface
                                    val pillFg = if (po.status == "RECEIVED") semantics.income else MaterialTheme.colorScheme.onSurfaceVariant
                                    Surface(shape = RoundedCornerShape(NexusRadius.pill), color = pillBg) {
                                        Text(
                                            text = "● ${po.status}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = pillFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    expandedContent = {
                        if (po.notes.isNotBlank()) {
                            Text(
                                po.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (canEdit && (isDraft || isOpen || isCancelled) || onOpenTimeline != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canEdit && isDraft) {
                                    Button(
                                        onClick = { onSubmitPo(po) },
                                        shape = RoundedCornerShape(NexusRadius.md),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("submit_po_${po.poNumber.lowercase()}")
                                    ) {
                                        Text("Submit PO")
                                    }
                                    if (suppliers.isNotEmpty() && products.isNotEmpty()) {
                                        PoTonalPillAction(
                                            label = "Edit",
                                            icon = Icons.Rounded.Edit,
                                            bg = semantics.tonalSurface,
                                            fg = MaterialTheme.colorScheme.onSurface,
                                            testTag = "edit_po_${po.poNumber.lowercase()}",
                                            onClick = {
                                                scope.launch {
                                                    val rawItems = onLoadPoItems(po.id)
                                                    editingLines = rawItems.map { item ->
                                                        PoLineDraft(
                                                            productId = item.productId,
                                                            productName = item.productName,
                                                            orderedQty = item.orderedQty,
                                                            unitCost = item.unitCost,
                                                            batchNumber = item.batchNumber,
                                                            expiryDateMs = item.expiryDateMs,
                                                            uom = item.uom,
                                                            conversionFactor = if (item.conversionFactor > 0.0) item.conversionFactor else 1.0
                                                        )
                                                    }
                                                    editingPo = po
                                                }
                                            }
                                        )
                                    }
                                }
                                if (canEdit && isOpen) {
                                    Button(
                                        onClick = { onReceivePo(po) },
                                        shape = RoundedCornerShape(NexusRadius.md),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Inventory, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Receive GRN")
                                    }
                                    if (isOrdered) {
                                        PoTonalPillAction(
                                            label = "Cancel",
                                            icon = Icons.Rounded.Cancel,
                                            bg = semantics.expenseContainer,
                                            fg = semantics.expense,
                                            testTag = "cancel_po_${po.poNumber.lowercase()}",
                                            onClick = { cancelTarget = po }
                                        )
                                    }
                                }
                                if (canEdit && isCancelled) {
                                    PoTonalPillAction(
                                        label = "Amend to Draft",
                                        icon = Icons.Rounded.Edit,
                                        bg = MaterialTheme.colorScheme.primaryContainer,
                                        fg = MaterialTheme.colorScheme.onPrimaryContainer,
                                        testTag = "amend_po_${po.poNumber.lowercase()}",
                                        onClick = { onAmendPo(po) }
                                    )
                                }
                                if (onOpenTimeline != null) {
                                    PoTonalPillAction(
                                        label = "Notes",
                                        icon = null,
                                        bg = semantics.tonalSurface,
                                        fg = MaterialTheme.colorScheme.onSurfaceVariant,
                                        testTag = "timeline_po_${po.poNumber.lowercase()}",
                                        onClick = { onOpenTimeline(po) }
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    if (showCreate) {
        CreatePoDialog(
            suppliers = suppliers,
            products = products,
            uomIndex = uomIndex,
            currencySymbol = currencySymbol,
            existingPo = null,
            initialLines = emptyList(),
            onDismiss = { showCreate = false },
            onCreate = { sup, lines, notes ->
                showCreate = false
                onCreatePo(sup, lines, notes)
            }
        )
    }

    editingPo?.let { po ->
        CreatePoDialog(
            suppliers = suppliers,
            products = products,
            uomIndex = uomIndex,
            currencySymbol = currencySymbol,
            existingPo = po,
            initialLines = editingLines,
            onDismiss = { editingPo = null },
            onCreate = { sup, lines, notes ->
                editingPo = null
                onUpdatePo(po, sup, lines, notes)
            },
            onCancelExistingPo = if (DocStatus.fromCode(po.docstatus) == DocStatus.SUBMITTED) {
                {
                    editingPo = null
                    cancelTarget = po
                }
            } else null
        )
    }

    cancelTarget?.let { po ->
        CancelDocumentReasonDialog(
            docNumber = po.poNumber,
            impactDescription = "This marks the purchase order as Cancelled (blocked if GRN stock was already received). You can amend it into a new Draft afterwards.",
            onConfirmCancel = { reason ->
                val target = po
                cancelTarget = null
                onCancelPo(target, reason)
            },
            onDismiss = { cancelTarget = null }
        )
    }
}

@Composable
fun CreatePoDialog(
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    uomIndex: UomLookupIndex = UomLookupIndex.EMPTY,
    currencySymbol: String,
    existingPo: PurchaseOrderEntity? = null,
    initialLines: List<PoLineDraft> = emptyList(),
    onDismiss: () -> Unit,
    onCreate: (SupplierEntity, List<PoLineDraft>, String) -> Unit,
    onCancelExistingPo: (() -> Unit)? = null
) {
    val semantics = LocalNexusSemanticColors.current
    val initialSupplier = remember(existingPo, suppliers) {
        if (existingPo != null) suppliers.firstOrNull { it.id == existingPo.supplierId } ?: suppliers.first()
        else suppliers.first()
    }
    var selectedSup by remember(initialSupplier) { mutableStateOf(initialSupplier) }
    var productSearch by remember { mutableStateOf("") }
    var selectedProd by remember { mutableStateOf(products.first()) }
    var selectedUom by remember(selectedProd) { mutableStateOf(selectedProd.unit.uppercase().ifBlank { "PCS" }) }
    var selectedFactor by remember(selectedProd) { mutableStateOf(1.0) }
    var qtyText by remember { mutableStateOf("10") }
    var costText by remember { mutableStateOf(selectedProd.purchasePrice.toString()) }
    var batchText by remember { mutableStateOf(selectedProd.batchNumber) }
    var expiryDaysText by remember {
        val d = selectedProd.expiryDateMs.takeIf { it > 0L }?.let {
            ((it - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L).toString()
        }.orEmpty()
        mutableStateOf(d)
    }
    var notes by remember(existingPo) { mutableStateOf(existingPo?.notes.orEmpty()) }
    val lines = remember(existingPo, initialLines) {
        mutableStateListOf<PoLineDraft>().apply { addAll(initialLines) }
    }
    var editingLineIndex by remember { mutableStateOf<Int?>(null) }
    var editQtyText by remember { mutableStateOf("") }
    var editCostText by remember { mutableStateOf("") }
    var editBatchText by remember { mutableStateOf("") }
    var editExpiryDaysText by remember { mutableStateOf("") }
    var lastRemoved by remember { mutableStateOf<Pair<Int, PoLineDraft>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val filteredProducts = remember(productSearch, products) {
        val q = productSearch.trim()
        if (q.isBlank()) products
        else products.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.sku.contains(q, ignoreCase = true) ||
                it.barcode.contains(q, ignoreCase = true)
        }
    }

    val totalQty = lines.sumOf { it.orderedQty }
    val grandTotal = lines.sumOf { it.orderedQty * it.unitCost }
    val isDirty = selectedSup.id != initialSupplier.id ||
        notes != existingPo?.notes.orEmpty() ||
        lines.toList() != initialLines

    fun attemptBack() {
        if (isDirty) showDiscardConfirm = true else onDismiss()
    }

    fun selectProduct(p: ProductEntity) {
        selectedProd = p
        selectedUom = p.unit.uppercase().ifBlank { "PCS" }
        selectedFactor = 1.0
        costText = p.purchasePrice.toString()
        batchText = p.batchNumber
        expiryDaysText = p.expiryDateMs.takeIf { it > 0L }?.let {
            ((it - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L).toString()
        }.orEmpty()
    }

    fun addOrMergeLine() {
        val q = qtyText.toDoubleOrNull()
        val c = costText.toDoubleOrNull()
        if (q == null || q <= 0.0) {
            error = "Enter a positive quantity to add."
            return
        }
        if (c == null || c < 0.0) {
            error = "Unit cost cannot be negative."
            return
        }
        error = null
        val expMs = expiryDaysText.toLongOrNull()?.takeIf { it > 0L }?.let {
            System.currentTimeMillis() + it * 86_400_000L
        } ?: selectedProd.expiryDateMs
        val existingIdx = lines.indexOfFirst { it.productId == selectedProd.id && it.uom.equals(selectedUom, true) }
        if (existingIdx >= 0) {
            val prev = lines[existingIdx]
            lines[existingIdx] = prev.copy(
                orderedQty = prev.orderedQty + q,
                unitCost = c,
                batchNumber = batchText.trim().ifBlank { prev.batchNumber },
                expiryDateMs = if (expMs > 0L) expMs else prev.expiryDateMs
            )
        } else {
            lines.add(
                PoLineDraft(
                    productId = selectedProd.id,
                    productName = selectedProd.name,
                    orderedQty = q,
                    unitCost = c,
                    batchNumber = batchText.trim(),
                    expiryDateMs = expMs,
                    uom = selectedUom,
                    conversionFactor = selectedFactor
                )
            )
        }
        lastRemoved = null
    }

    fun startEditLine(index: Int, line: PoLineDraft) {
        if (editingLineIndex == index) {
            editingLineIndex = null
            return
        }
        editingLineIndex = index
        editQtyText = if (line.orderedQty % 1.0 == 0.0) line.orderedQty.toInt().toString() else line.orderedQty.toString()
        editCostText = line.unitCost.toString()
        editBatchText = line.batchNumber
        editExpiryDaysText = line.expiryDateMs.takeIf { it > 0L }?.let {
            ((it - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L).toString()
        }.orEmpty()
    }

    FullPageFormScaffold(
        title = if (existingPo == null) "New Purchase Order" else "Edit ${existingPo.poNumber}",
        subtitle = "${selectedSup.name} · ${lines.size} line(s)",
        onBackClick = ::attemptBack,
        topBarTestTag = "po_form_back_button",
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null) {
                    DuplicateWarningBadge(message = error!!, isError = true)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, grandTotal),
                            style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${lines.size} line(s) · ${com.example.core.util.NexusFormatters.formatQty(totalQty)} units",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    NexusPrimaryButton(
                        text = if (existingPo == null) "Create PO" else "Update PO",
                        fullWidth = false,
                        height = 50.dp,
                        enabled = lines.isNotEmpty(),
                        onClick = {
                            if (lines.isEmpty()) error = "Add at least one product line."
                            else onCreate(selectedSup, lines.toList(), notes)
                        },
                        modifier = Modifier.testTag("save_po_button")
                    )
                }
                if (existingPo != null && onCancelExistingPo != null) {
                    NexusDestructiveButton(
                        text = "Cancel This Purchase Order",
                        onClick = onCancelExistingPo,
                        height = 48.dp,
                        modifier = Modifier.testTag("cancel_existing_po_button")
                    )
                }
            }
        }
    ) {
        FormSectionCard(
            icon = Icons.Rounded.LocalShipping,
            title = "Supplier & Reference",
            subtitle = "Vendor details and optional delivery instructions"
        ) {
            Text("Select Supplier", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suppliers.forEach { sup ->
                    CapsuleFilterChip(
                        label = sup.name,
                        selected = selectedSup.id == sup.id,
                        onClick = { selectedSup = sup }
                    )
                }
            }
            NexusTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Order Notes / Reference",
                infoText = "Optional delivery schedule, PO reference, or packing instructions shared with your team.",
                infoExample = "Urgent weekend restock",
                modifier = Modifier.fillMaxWidth()
            )
        }

        FormSectionCard(
            icon = Icons.Rounded.ShoppingCart,
            title = "Add Line Item",
            subtitle = "Search catalog and add quantities (duplicates merge cleanly)",
            accentContainer = MaterialTheme.colorScheme.secondaryContainer,
            accentContent = MaterialTheme.colorScheme.onSecondaryContainer
        ) {
            NexusTextField(
                value = productSearch,
                onValueChange = { productSearch = it },
                label = "Filter Products",
                infoText = "Quickly narrow down products by name, SKU, or barcode before adding to this order.",
                infoExample = "Rice",
                modifier = Modifier.fillMaxWidth()
            )
            if (filteredProducts.isEmpty()) {
                Text(
                    "No products match '$productSearch'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filteredProducts.take(30).forEach { p ->
                        CapsuleFilterChip(
                            label = p.name,
                            selected = selectedProd.id == p.id,
                            onClick = { selectProduct(p) }
                        )
                    }
                }
            }
            val uomOptions = remember(selectedProd, uomIndex) {
                uomIndex.optionsForProduct(
                    productId = selectedProd.id,
                    baseUnit = selectedProd.unit,
                    baseSellingPrice = selectedProd.sellingPrice,
                    basePurchasePrice = selectedProd.purchasePrice
                )
            }
            if (uomOptions.size > 1) {
                Text("Order Unit (UOM)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uomOptions.forEach { opt ->
                        CapsuleFilterChip(
                            label = if (opt.isBaseUnit) opt.uom
                                else "${opt.uom} (×${opt.conversionFactor.toInt().takeIf { it.toDouble() == opt.conversionFactor } ?: opt.conversionFactor})",
                            selected = selectedUom.equals(opt.uom, true),
                            onClick = {
                                selectedUom = opt.uom
                                selectedFactor = opt.conversionFactor
                                costText = opt.defaultPurchasePrice.toString()
                            }
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; error = null },
                    label = "Qty ($selectedUom) *",
                    infoText = "Quantity to order from the selected supplier. Adding an existing line sums the quantity.",
                    infoExample = "10",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = costText,
                    onValueChange = { costText = it; error = null },
                    label = "Cost / $selectedUom ($currencySymbol)",
                    infoText = "Expected purchase price per $selectedUom for this purchase order.",
                    infoExample = "120.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = batchText,
                    onValueChange = { batchText = it.uppercase() },
                    label = "Batch (Optional)",
                    infoText = "Expected lot or batch code stamped when this PO is received as GRN.",
                    infoExample = "B2501X",
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = expiryDaysText,
                    onValueChange = { if (it.all(Char::isDigit)) expiryDaysText = it.take(4) },
                    label = "Expiry Days",
                    infoText = "Optional days until expiry from today.",
                    infoExample = "180",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            NexusPrimaryButton(
                text = if (lines.any { it.productId == selectedProd.id }) "Add to Existing Line" else "Add Line Item",
                onClick = ::addOrMergeLine,
                height = 48.dp,
                modifier = Modifier.testTag("po_add_line_button")
            )
        }

        FormSectionCard(
            icon = Icons.Rounded.ListAlt,
            title = "Order Lines",
            subtitle = "Adjust quantities, tap Edit for exact cost/batch, or remove lines",
            accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
            accentContent = MaterialTheme.colorScheme.onTertiaryContainer,
            headerTrailing = {
                FormInfoPill(
                    label = "Lines",
                    value = lines.size.toString(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        ) {
            lastRemoved?.let { (removedIdx, removedLine) ->
                Surface(
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Removed '${removedLine.productName}'",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val insertAt = removedIdx.coerceIn(0, lines.size)
                                    lines.add(insertAt, removedLine)
                                    lastRemoved = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Undo")
                            }
                        }
                    }
                }
            }

            if (lines.isEmpty()) {
                Text(
                    "No items added yet. Pick a product above and tap Add Line Item.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                lines.forEachIndexed { idx, line ->
                    val isExpanded = editingLineIndex == idx
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        line.productName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        buildString {
                                            val unitLabel = line.uom.ifBlank { "unit" }
                                            append("${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, line.unitCost)} / $unitLabel")
                                            if (kotlin.math.abs(line.conversionFactor - 1.0) > 0.0001) {
                                                val baseUnit = products.firstOrNull { it.id == line.productId }?.unit ?: "PCS"
                                                append(" · ")
                                                append(UomConversionHelper.formatConversionHint(line.orderedQty, unitLabel, line.conversionFactor, baseUnit))
                                            }
                                            if (line.batchNumber.isNotBlank()) append(" · Batch ${line.batchNumber}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, line.orderedQty * line.unitCost),
                                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val next = (line.orderedQty - 1.0).coerceAtLeast(0.0)
                                            if (next <= 0.0) {
                                                lastRemoved = idx to line
                                                lines.removeAt(idx)
                                                if (editingLineIndex == idx) editingLineIndex = null
                                            } else {
                                                lines[idx] = line.copy(orderedQty = next)
                                            }
                                        },
                                        modifier = Modifier.testTag("po_line_dec_$idx")
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                                    }
                                    Text(
                                        text = com.example.core.util.NexusFormatters.formatQty(line.orderedQty),
                                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                    IconButton(
                                        onClick = { lines[idx] = line.copy(orderedQty = line.orderedQty + 1.0) },
                                        modifier = Modifier.testTag("po_line_inc_$idx")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { startEditLine(idx, line) },
                                        modifier = Modifier.testTag("po_line_edit_$idx")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Edit line details",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            lastRemoved = idx to line
                                            lines.removeAt(idx)
                                            if (editingLineIndex == idx) editingLineIndex = null
                                        },
                                        modifier = Modifier.testTag("po_line_delete_$idx")
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove line",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            if (isExpanded) {
                                InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    NexusTextField(
                                        value = editQtyText,
                                        onValueChange = { editQtyText = it },
                                        label = "Exact Qty",
                                        infoText = "Set an exact decimal or bulk quantity for this line.",
                                        infoExample = "25",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    NexusTextField(
                                        value = editCostText,
                                        onValueChange = { editCostText = it },
                                        label = "Unit Cost",
                                        infoText = "Override the unit cost negotiated with this supplier.",
                                        infoExample = "115.50",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    NexusTextField(
                                        value = editBatchText,
                                        onValueChange = { editBatchText = it.uppercase() },
                                        label = "Batch No",
                                        infoText = "Optional batch number for this order line.",
                                        infoExample = "B2501A",
                                        modifier = Modifier.weight(1f)
                                    )
                                    NexusTextField(
                                        value = editExpiryDaysText,
                                        onValueChange = { if (it.all(Char::isDigit)) editExpiryDaysText = it.take(4) },
                                        label = "Expiry Days",
                                        infoText = "Optional days from today until expiry.",
                                        infoExample = "180",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { editingLineIndex = null }) { Text("Close") }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            val newQty = editQtyText.toDoubleOrNull()
                                            val newCost = editCostText.toDoubleOrNull()
                                            if (newQty == null || newQty <= 0.0 || newCost == null || newCost < 0.0) {
                                                error = "Enter a valid positive quantity and non-negative unit cost."
                                            } else {
                                                error = null
                                                val newExp = editExpiryDaysText.toLongOrNull()?.takeIf { it > 0L }?.let {
                                                    System.currentTimeMillis() + it * 86_400_000L
                                                } ?: 0L
                                                lines[idx] = line.copy(
                                                    orderedQty = newQty,
                                                    unitCost = newCost,
                                                    batchNumber = editBatchText.trim(),
                                                    expiryDateMs = newExp
                                                )
                                                editingLineIndex = null
                                            }
                                        }
                                    ) { Text("Apply") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDiscardConfirm) {
        UnsavedChangesDialog(
            onKeepEditing = { showDiscardConfirm = false },
            onDiscard = {
                showDiscardConfirm = false
                onDismiss()
            }
        )
    }
}

@Composable
private fun PoTonalPillAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    bg: Color,
    fg: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(NexusRadius.pill),
        color = bg,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(NexusRadius.pill))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}
