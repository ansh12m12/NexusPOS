package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.PoLineDraft
import com.example.core.data.SupplierInput
import com.example.core.database.ProductEntity
import com.example.core.database.PurchaseOrderEntity
import com.example.core.database.PurchaseOrderItemEntity
import com.example.core.database.SupplierEntity
import com.example.core.database.SupplierLedgerEntity
import com.example.core.domain.DocStatus
import com.example.core.domain.UomConversionHelper
import com.example.core.domain.UomLookupIndex
import com.example.ui.components.AmendedFromHint
import com.example.ui.components.CancelDocumentReasonDialog
import com.example.ui.components.CeramicComboboxSearch
import com.example.ui.components.DocStatusBadge
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormInfoPill
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.NexusDestructiveButton
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SuppliersSection(
    suppliers: List<SupplierEntity>,
    balances: Map<String, Double>,
    currencySymbol: String,
    canEdit: Boolean,
    observeLedger: (String) -> Flow<List<SupplierLedgerEntity>>,
    onSaveSupplier: (SupplierInput) -> Unit,
    onRecordPayment: (SupplierEntity, Double, String, String) -> Unit,
    onRecordPaymentDetailed: (
        supplier: SupplierEntity,
        amount: Double,
        mode: String,
        note: String,
        refNo: String,
        entryType: String,
        createdAtMs: Long,
        attachmentPath: String,
        attachmentLabel: String
    ) -> Unit = { sup, amt, mode, note, _, _, _, _, _ -> onRecordPayment(sup, amt, mode, note) },
    onRecordDebitDetailed: (
        supplier: SupplierEntity,
        amount: Double,
        entryType: String,
        refNo: String,
        mode: String,
        note: String,
        createdAtMs: Long,
        attachmentPath: String,
        attachmentLabel: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onLoadPoByRef: suspend (String) -> Pair<PurchaseOrderEntity, List<PurchaseOrderItemEntity>>? = { null },
    onSendRestock: (String?) -> Unit = {}
) {
    val semantics = LocalNexusSemanticColors.current
    val scope = rememberCoroutineScope()

    var showAdd by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") }
    var ledgerSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var manualEntryTarget by remember { mutableStateOf<Pair<SupplierEntity, Boolean>?>(null) } // supplier to initialIsDebit
    var viewingPoDetail by remember { mutableStateOf<Pair<PurchaseOrderEntity, List<PurchaseOrderItemEntity>>?>(null) }

    val totalPayable = remember(suppliers, balances) {
        suppliers.sumOf { (balances[it.id] ?: 0.0).coerceAtLeast(0.0) }
    }
    val owingCount = remember(suppliers, balances) {
        suppliers.count { (balances[it.id] ?: 0.0) > 0.01 }
    }
    val filteredSuppliers = remember(suppliers, searchQuery, filterMode, balances) {
        val q = searchQuery.trim().lowercase()
        suppliers.filter { s ->
            val matchesQ = q.isEmpty() ||
                s.name.lowercase().contains(q) ||
                s.contactPerson.lowercase().contains(q) ||
                s.phone.lowercase().contains(q) ||
                s.category.lowercase().contains(q)
            val due = balances[s.id] ?: 0.0
            val matchesF = when (filterMode) {
                "DUE" -> due > 0.01
                "SETTLED" -> due <= 0.01
                else -> true
            }
            matchesQ && matchesF
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Ceramic Payable Hero Summary Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantics.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Total Payable to Suppliers",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = fmtLedgerMoney(currencySymbol, totalPayable),
                            style = MaterialTheme.typography.headlineMedium.merge(MonoTabularStyle),
                            fontWeight = FontWeight.Bold,
                            color = if (totalPayable > 0.01) MaterialTheme.colorScheme.error else semantics.success
                        )
                        Text(
                            text = "$owingCount owing · ${suppliers.size} vendor${if (suppliers.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            Icons.Rounded.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                if (canEdit) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSendRestock(null) },
                            modifier = Modifier.weight(1f).testTag("suppliers_restock_list_button")
                        ) {
                            Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Restock List", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { showAdd = true },
                            modifier = Modifier.weight(1f).testTag("suppliers_add_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Add Supplier", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Smart combobox search + quick filters
        if (suppliers.isNotEmpty()) {
            CeramicComboboxSearch(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search vendor, contact, or phone",
                suggestions = filteredSuppliers,
                itemKey = { it.id },
                itemTitle = { it.name },
                itemSubtitle = { s ->
                    listOfNotNull(s.contactPerson.takeIf { it.isNotBlank() }, s.phone.takeIf { it.isNotBlank() }).joinToString(" · ")
                },
                itemTrailing = { s ->
                    val d = balances[s.id] ?: 0.0
                    if (d > 0.01) "${fmtLedgerMoney(currencySymbol, d)} due" else "Settled"
                },
                onSelect = { sup -> ledgerSupplier = sup },
                searchTestTag = "suppliers_search_input"
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL" to "All (${suppliers.size})", "DUE" to "Payable ($owingCount)", "SETTLED" to "Settled").forEach { (key, label) ->
                    FilterChip(
                        selected = filterMode == key,
                        onClick = { filterMode = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filteredSuppliers.isEmpty()) {
            EmptyHintCard(
                if (suppliers.isEmpty()) "No suppliers added yet. Register vendors to raise Purchase Orders, track bills, and chat-log credit/debit entries."
                else "No suppliers match your search or filter."
            )
        } else {
            filteredSuppliers.forEach { sup ->
                val due = balances[sup.id] ?: 0.0
                val balColor = when {
                    due > 0.01 -> MaterialTheme.colorScheme.error
                    due < -0.01 -> semantics.success
                    else -> semantics.success
                }
                Surface(
                    onClick = { ledgerSupplier = sup },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantics.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("supplier_card_${sup.name.lowercase().replace(" ", "_")}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NexusInitialAvatar(name = sup.name, size = 46.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = sup.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                                        Text(
                                            text = "${sup.creditTermsDays}d",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = listOfNotNull(
                                        sup.contactPerson.takeIf { it.isNotBlank() },
                                        sup.phone.takeIf { it.isNotBlank() },
                                        sup.category.takeIf { it.isNotBlank() }
                                    ).joinToString(" · ").ifBlank { "Tap to open ledger chat" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                if (due in -0.01..0.01) {
                                    Surface(shape = RoundedCornerShape(50), color = semantics.success.copy(alpha = 0.14f)) {
                                        Text(
                                            text = "Settled",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = semantics.success,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                } else {
                                    Text(
                                        text = if (due < -0.01) "Advance" else "You'll give",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = fmtLedgerMoney(currencySymbol, kotlin.math.abs(due)),
                                        style = MaterialTheme.typography.titleMedium.merge(MonoTabularStyle),
                                        fontWeight = FontWeight.Bold,
                                        color = balColor
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = { ledgerSupplier = sup }) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Ledger Chat")
                            }
                            if (canEdit) {
                                OutlinedButton(onClick = { manualEntryTarget = sup to true }) {
                                    Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Debit")
                                }
                                Button(onClick = { manualEntryTarget = sup to false }) {
                                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Pay")
                                }
                            }
                            OutlinedButton(onClick = { onSendRestock(sup.id) }) {
                                Icon(Icons.Rounded.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Restock")
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(84.dp))
    }

    if (showAdd) {
        AddSupplierDialog(
            onDismiss = { showAdd = false },
            onSave = {
                showAdd = false
                onSaveSupplier(it)
            }
        )
    }

    ledgerSupplier?.let { sup ->
        SupplierLedgerDialog(
            supplier = sup,
            currencySymbol = currencySymbol,
            canEdit = canEdit,
            ledgerFlow = observeLedger(sup.id),
            onAddDebitClick = { manualEntryTarget = sup to true },
            onAddCreditClick = { manualEntryTarget = sup to false },
            onOpenPoBill = { refId ->
                scope.launch {
                    val po = onLoadPoByRef(refId)
                    if (po != null) viewingPoDetail = po
                }
            },
            onDismiss = { ledgerSupplier = null }
        )
    }

    manualEntryTarget?.let { (sup, initialIsDebit) ->
        ManualLedgerEntryDialog(
            partyName = sup.name,
            isSupplier = true,
            initialIsDebit = initialIsDebit,
            currentBalance = balances[sup.id] ?: 0.0,
            currencySymbol = currencySymbol,
            onSubmit = { isDebit, amount, mode, refNo, note, entryType, createdAtMs, attachPath, attachLabel, _ ->
                if (isDebit) {
                    onRecordDebitDetailed(sup, amount, entryType, refNo, mode, note, createdAtMs, attachPath, attachLabel)
                } else {
                    onRecordPaymentDetailed(sup, amount, mode, note, refNo, entryType, createdAtMs, attachPath, attachLabel)
                }
                manualEntryTarget = null
            },
            onDismiss = { manualEntryTarget = null }
        )
    }

    viewingPoDetail?.let { (po, items) ->
        SupplierPoBillDialog(
            po = po,
            items = items,
            currencySymbol = currencySymbol,
            onDismiss = { viewingPoDetail = null }
        )
    }
}

@Composable
fun PurchaseOrdersSection(
    orders: List<PurchaseOrderEntity>,
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    uomIndex: UomLookupIndex = UomLookupIndex.EMPTY,
    currencySymbol: String,
    canEdit: Boolean,
    onCreatePo: (SupplierEntity, List<PoLineDraft>, String) -> Unit,
    onReceivePo: (PurchaseOrderEntity) -> Unit,
    onLoadPoItems: suspend (String) -> List<PurchaseOrderItemEntity> = { emptyList() },
    onUpdatePo: (PurchaseOrderEntity, SupplierEntity, List<PoLineDraft>, String) -> Unit = { _, _, _, _ -> },
    onSubmitPo: (PurchaseOrderEntity) -> Unit = {},
    onCancelPo: (PurchaseOrderEntity, String) -> Unit = { _, _ -> },
    onAmendPo: (PurchaseOrderEntity) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var showCreate by remember { mutableStateOf(false) }
    var editingPo by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    var editingLines by remember { mutableStateOf<List<PoLineDraft>>(emptyList()) }
    var cancelTarget by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canEdit) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = { showCreate = true },
                    enabled = suppliers.isNotEmpty() && products.isNotEmpty(),
                    modifier = Modifier.testTag("new_po_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("New PO")
                }
            }
            if (suppliers.isEmpty() || products.isEmpty()) {
                Text(
                    "Add at least one product and one supplier to raise a Purchase Order.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (orders.isEmpty()) {
            EmptyHintCard("No Purchase Orders yet. Create a PO and receive it as GRN to update stock and supplier payables atomically.")
        } else {
            orders.forEach { po ->
                val docState = DocStatus.fromCode(po.docstatus)
                val isDraft = docState == DocStatus.DRAFT
                val isOrdered = po.status == "ORDERED" && docState == DocStatus.SUBMITTED
                val isOpen = (po.status == "ORDERED" || po.status == "PARTIAL") && docState == DocStatus.SUBMITTED
                val isCancelled = docState == DocStatus.CANCELLED || po.status == "CANCELLED"
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(po.poNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${po.supplierName} · ${dateFmt.format(Date(po.createdAtMs))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AmendedFromHint(po.amendedFrom)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                DocStatusBadge(docstatus = po.docstatus)
                                if (docState == DocStatus.SUBMITTED && po.status != "ORDERED") {
                                    Text(
                                        text = po.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (po.notes.isNotBlank()) {
                            Text(
                                po.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total: $currencySymbol${String.format(Locale.getDefault(), "%.2f", po.totalAmount)}",
                                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (canEdit && (isDraft || isOpen || isCancelled)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isDraft) {
                                    Button(
                                        onClick = { onSubmitPo(po) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("submit_po_${po.poNumber.lowercase()}")
                                    ) {
                                        Text("Submit PO")
                                    }
                                    if (suppliers.isNotEmpty() && products.isNotEmpty()) {
                                        OutlinedButton(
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
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("edit_po_${po.poNumber.lowercase()}")
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit")
                                        }
                                    }
                                }
                                if (isOpen) {
                                    Button(
                                        onClick = { onReceivePo(po) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Inventory, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Receive GRN")
                                    }
                                    if (isOrdered) {
                                        OutlinedButton(
                                            onClick = { cancelTarget = po },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("cancel_po_${po.poNumber.lowercase()}")
                                        ) {
                                            Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Cancel")
                                        }
                                    }
                                }
                                if (isCancelled) {
                                    OutlinedButton(
                                        onClick = { onAmendPo(po) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("amend_po_${po.poNumber.lowercase()}")
                                    ) {
                                        Text("Amend to Draft")
                                    }
                                }
                            }
                        }
                    }
                }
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
private fun AddSupplierDialog(onDismiss: () -> Unit, onSave: (SupplierInput) -> Unit) {
    var name by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var terms by remember { mutableStateOf("15") }
    var opening by remember { mutableStateOf("0") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Supplier") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                NexusTextField(name, { name = it; error = null }, label = "Supplier Name *", infoText = "Vendor or distributor company name for purchase orders and payables.", infoExample = "Metro Wholesale Distributors", modifier = Modifier.fillMaxWidth())
                NexusTextField(contact, { contact = it }, label = "Contact Person", infoText = "Account rep or sales manager name for quick follow-ups.", infoExample = "Suresh Kumar", modifier = Modifier.fillMaxWidth())
                NexusTextField(phone, { phone = it }, label = "Mobile", infoText = "Supplier phone number for placing reorders and payment confirmations.", infoExample = "+91 98200 11223", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                NexusTextField(gstin, { gstin = it.uppercase() }, label = "GSTIN (Optional)", infoText = "Supplier tax ID printed on purchase orders for input tax matching.", infoExample = "27AABCM1234F1Z2", modifier = Modifier.fillMaxWidth())
                NexusTextField(terms, { if (it.all(Char::isDigit)) terms = it }, label = "Credit Days", infoText = "Standard number of days the supplier allows before payment is due.", infoExample = "15", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                NexusTextField(opening, { opening = it }, label = "Opening Due", infoText = "Existing unpaid payable balance carried over from before using NexusPOS.", infoExample = "5000.00", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.trim().length < 2) error = "Enter supplier name."
                else onSave(
                    SupplierInput(
                        name = name, contactPerson = contact, phone = phone, email = "",
                        address = "", gstin = gstin, category = "General",
                        creditTermsDays = terms.toIntOrNull() ?: 0,
                        openingBalance = opening.toDoubleOrNull() ?: 0.0
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SupplierPaymentDialog(
    supplier: SupplierEntity,
    currentDue: Double,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onPay: (Double, String, String) -> Unit
) {
    var amount by remember { mutableStateOf(if (currentDue > 0) String.format(Locale.US, "%.2f", currentDue) else "") }
    var mode by remember { mutableStateOf("UPI") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pay ${supplier.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Current Payable: $currencySymbol${String.format(Locale.getDefault(), "%.2f", currentDue)}")
                NexusTextField(amount, { amount = it; error = null }, label = "Payment Amount", infoText = "Amount paid to this supplier. Immediately reduces your payable balance.", infoExample = "2500.00", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("UPI", "CASH", "BANK", "CARD").forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                NexusTextField(note, { note = it }, label = "Reference / Note", infoText = "Optional NEFT/UPI UTR number or invoice reference for reconciliation.", infoExample = "NEFT-8829104", modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amount.toDoubleOrNull()
                if (amt == null || amt <= 0) error = "Enter a valid amount."
                else onPay(amt, mode, note)
            }) { Text("Post Payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SupplierLedgerDialog(
    supplier: SupplierEntity,
    currencySymbol: String,
    canEdit: Boolean = true,
    ledgerFlow: Flow<List<SupplierLedgerEntity>>,
    onAddDebitClick: () -> Unit = {},
    onAddCreditClick: () -> Unit = {},
    onOpenPoBill: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val rawEntries by ledgerFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val entriesWithBalance = remember(rawEntries) {
        val sorted = rawEntries.sortedWith(compareBy<SupplierLedgerEntity> { it.createdAtMs }.thenBy { it.id })
        var running = 0.0
        sorted.map { e ->
            running += (e.debit - e.credit)
            e to running
        }
    }
    val payableBalance = entriesWithBalance.lastOrNull()?.second ?: 0.0

    val listItems: List<LedgerTimelineItem<SupplierLedgerEntity>> = remember(entriesWithBalance) {
        buildList {
            var lastHeader = ""
            for ((entry, running) in entriesWithBalance) {
                val hdr = formatLedgerDateHeader(entry.createdAtMs)
                if (hdr != lastHeader) {
                    lastHeader = hdr
                    add(LedgerTimelineItem.DateHeader(hdr))
                }
                add(LedgerTimelineItem.Entry(key = entry.id, item = entry, runningBalance = running))
            }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(listItems.size) {
        if (listItems.isNotEmpty()) {
            listState.scrollToItem(listItems.lastIndex)
        }
    }

    var viewingPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("supplier_chat_ledger_screen")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Sticky top header
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(onClick = onDismiss, modifier = Modifier.testTag("supplier_chat_back_button")) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Suppliers")
                            }
                            NexusInitialAvatar(name = supplier.name, size = 42.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = supplier.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        supplier.contactPerson.takeIf { it.isNotBlank() },
                                        supplier.phone.takeIf { it.isNotBlank() },
                                        "${supplier.creditTermsDays}d terms"
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 10.dp)) {
                                Text(
                                    text = when {
                                        payableBalance > 0.01 -> "Payable"
                                        payableBalance < -0.01 -> "Advance"
                                        else -> "Settled"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = fmtLedgerMoney(currencySymbol, kotlin.math.abs(payableBalance)),
                                    style = MaterialTheme.typography.titleSmall.merge(MonoTabularStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = if (payableBalance > 0.01) MaterialTheme.colorScheme.error else semantics.success
                                )
                            }
                        }
                        HorizontalDivider(color = semantics.borderSubtle)
                    }
                }

                // Chronological chat timeline
                if (listItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                            Text(
                                text = "No vendor entries yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Receive a Purchase Order or log a manual Bill/Debit or Payment below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("supplier_chat_ledger_list"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = listItems,
                            key = { it.key }
                        ) { timelineItem ->
                            when (timelineItem) {
                                is LedgerTimelineItem.DateHeader -> LedgerChatDateChip(label = timelineItem.label)
                                is LedgerTimelineItem.Entry -> {
                                    val entry = timelineItem.item
                                    val runBal = timelineItem.runningBalance
                                    val isDebit = entry.debit > 0.0
                                    val isPoBill = entry.entryType == "PURCHASE_INVOICE" && entry.refId.isNotBlank()
                                    LedgerChatBubble(
                                        isDebit = isDebit,
                                        alignEnd = !isDebit, // Supplier bills on left, Your payments on right
                                        entryTypeLabel = when (entry.entryType) {
                                            "PURCHASE_INVOICE" -> "PO Bill"
                                            "MANUAL_BILL" -> "Bill / Debit"
                                            "PAYMENT" -> "Paid"
                                            "ADJUSTMENT" -> "Adjustment"
                                            "OPENING" -> "Opening"
                                            else -> entry.entryType.replace("_", " ")
                                        },
                                        paymentMode = entry.paymentMode,
                                        amount = if (isDebit) entry.debit else entry.credit,
                                        runningBalanceAfter = runBal,
                                        runningBalancePrefix = "Payable",
                                        note = entry.note,
                                        employeeName = entry.employeeName,
                                        createdAtMs = entry.createdAtMs,
                                        currencySymbol = currencySymbol,
                                        attachedBillLabel = if (isPoBill) "PO Bill ${entry.refId}" else "",
                                        attachedBillSubtext = "Tap to view line items",
                                        onOpenAttachedBill = if (isPoBill) {
                                            { onOpenPoBill(entry.refId) }
                                        } else null,
                                        attachmentPath = entry.attachmentPath,
                                        attachmentLabel = entry.attachmentLabel,
                                        onOpenAttachmentPhoto = if (entry.attachmentPath.isNotBlank()) {
                                            { viewingPhoto = entry.attachmentPath to entry.attachmentLabel }
                                        } else null,
                                        testTag = "supplier_ledger_bubble_${entry.entryType.lowercase()}"
                                    )
                                }
                            }
                        }
                    }
                }

                // Sticky bottom Debit / Credit action bar
                if (canEdit) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, semantics.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onAddDebitClick,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("supplier_chat_add_debit_button")
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Bill (Debit)", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = onAddCreditClick,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantics.success,
                                    contentColor = MaterialTheme.colorScheme.surface
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("supplier_chat_add_credit_button")
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("You Paid (Credit)", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    viewingPhoto?.let { (path, label) ->
        LedgerAttachmentViewerDialog(
            path = path,
            label = label,
            onDismiss = { viewingPhoto = null }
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
                            text = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", grandTotal)}",
                            style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${lines.size} line(s) · ${if (totalQty % 1.0 == 0.0) totalQty.toInt() else String.format(Locale.US, "%.2f", totalQty)} units",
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
        // Section 1: Supplier & Reference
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
                    FilterChip(
                        selected = selectedSup.id == sup.id,
                        onClick = { selectedSup = sup },
                        label = { Text(sup.name) }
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

        // Section 2: Add Line Item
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
                        FilterChip(
                            selected = selectedProd.id == p.id,
                            onClick = { selectProduct(p) },
                            label = { Text(p.name) }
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
                        FilterChip(
                            selected = selectedUom.equals(opt.uom, true),
                            onClick = {
                                selectedUom = opt.uom
                                selectedFactor = opt.conversionFactor
                                costText = opt.defaultPurchasePrice.toString()
                            },
                            label = {
                                Text(
                                    if (opt.isBaseUnit) opt.uom
                                    else "${opt.uom} (×${opt.conversionFactor.toInt().takeIf { it.toDouble() == opt.conversionFactor } ?: opt.conversionFactor})"
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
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

        // Section 3: Order Lines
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
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Removed '${removedLine.productName}'",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val insertAt = removedIdx.coerceIn(0, lines.size)
                                lines.add(insertAt, removedLine)
                                lastRemoved = null
                            }
                        ) {
                            Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Undo")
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
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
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
                                            append("$currencySymbol${String.format(Locale.getDefault(), "%.2f", line.unitCost)} / $unitLabel")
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
                                    text = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", line.orderedQty * line.unitCost)}",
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
                                        text = if (line.orderedQty % 1.0 == 0.0) line.orderedQty.toInt().toString() else String.format(Locale.US, "%.2f", line.orderedQty),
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
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
fun EmptyHintCard(message: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp)
        )
    }
}
