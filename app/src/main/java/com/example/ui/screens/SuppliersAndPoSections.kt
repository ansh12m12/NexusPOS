package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.PoLineDraft
import com.example.core.data.SupplierInput
import com.example.core.database.ProductEntity
import com.example.core.database.PurchaseOrderEntity
import com.example.core.database.PurchaseOrderItemEntity
import com.example.core.database.SupplierEntity
import com.example.core.database.SupplierLedgerEntity
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormInfoPill
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.NexusDestructiveButton
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.components.UnsavedChangesDialog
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
    onSendRestock: (String?) -> Unit = {}
) {
    var showAdd by remember { mutableStateOf(false) }
    var ledgerSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var paySupplier by remember { mutableStateOf<SupplierEntity?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canEdit) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                OutlinedButton(
                    onClick = { onSendRestock(null) },
                    modifier = Modifier.testTag("suppliers_restock_list_button")
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Restock List")
                }
                Button(onClick = { showAdd = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Supplier")
                }
            }
        }

        if (suppliers.isEmpty()) {
            EmptyHintCard("No suppliers added yet. Register vendors to raise Purchase Orders and track credit payables.")
        } else {
            suppliers.forEach { sup ->
                val due = balances[sup.id] ?: 0.0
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
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sup.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    listOfNotNull(
                                        sup.contactPerson.takeIf { it.isNotBlank() },
                                        sup.phone.takeIf { it.isNotBlank() },
                                        "${sup.creditTermsDays}d terms"
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Payable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", due)}",
                                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = if (due > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = { ledgerSupplier = sup }) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Ledger")
                            }
                            OutlinedButton(onClick = { onSendRestock(sup.id) }) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Restock")
                            }
                            if (canEdit) {
                                Button(onClick = { paySupplier = sup }) {
                                    Icon(Icons.Rounded.Payments, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pay")
                                }
                            }
                        }
                    }
                }
            }
        }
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
            ledgerFlow = observeLedger(sup.id),
            onDismiss = { ledgerSupplier = null }
        )
    }

    paySupplier?.let { sup ->
        SupplierPaymentDialog(
            supplier = sup,
            currentDue = balances[sup.id] ?: 0.0,
            currencySymbol = currencySymbol,
            onDismiss = { paySupplier = null },
            onPay = { amount, mode, note ->
                paySupplier = null
                onRecordPayment(sup, amount, mode, note)
            }
        )
    }
}

@Composable
fun PurchaseOrdersSection(
    orders: List<PurchaseOrderEntity>,
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    currencySymbol: String,
    canEdit: Boolean,
    onCreatePo: (SupplierEntity, List<PoLineDraft>, String) -> Unit,
    onReceivePo: (PurchaseOrderEntity) -> Unit,
    onLoadPoItems: suspend (String) -> List<PurchaseOrderItemEntity> = { emptyList() },
    onUpdatePo: (PurchaseOrderEntity, SupplierEntity, List<PoLineDraft>, String) -> Unit = { _, _, _, _ -> },
    onCancelPo: (PurchaseOrderEntity) -> Unit = {}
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
                val isOrdered = po.status == "ORDERED"
                val isOpen = isOrdered || po.status == "PARTIAL"
                val isCancelled = po.status == "CANCELLED"
                val badgeBg = when {
                    isCancelled -> MaterialTheme.colorScheme.errorContainer
                    isOpen -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val badgeFg = when {
                    isCancelled -> MaterialTheme.colorScheme.onErrorContainer
                    isOpen -> MaterialTheme.colorScheme.onTertiaryContainer
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(po.poNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${po.supplierName} · ${dateFmt.format(Date(po.createdAtMs))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(shape = RoundedCornerShape(50), color = badgeBg) {
                                Text(
                                    po.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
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
                        if (canEdit && isOpen) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(onClick = { onReceivePo(po) }) {
                                    Icon(Icons.Rounded.Inventory, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Receive GRN")
                                }
                                if (isOrdered && suppliers.isNotEmpty() && products.isNotEmpty()) {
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
                                                        expiryDateMs = item.expiryDateMs
                                                    )
                                                }
                                                editingPo = po
                                            }
                                        },
                                        modifier = Modifier.testTag("edit_po_${po.poNumber.lowercase()}")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                    OutlinedButton(
                                        onClick = { cancelTarget = po },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Cancel")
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
            currencySymbol = currencySymbol,
            existingPo = po,
            initialLines = editingLines,
            onDismiss = { editingPo = null },
            onCreate = { sup, lines, notes ->
                editingPo = null
                onUpdatePo(po, sup, lines, notes)
            },
            onCancelExistingPo = {
                editingPo = null
                cancelTarget = po
            }
        )
    }

    cancelTarget?.let { po ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            icon = { Icon(Icons.Rounded.Cancel, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Cancel ${po.poNumber}?") },
            text = { Text("This marks the purchase order as CANCELLED so it can no longer be received into stock.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = po
                        cancelTarget = null
                        onCancelPo(target)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Cancel PO", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("Keep Open") }
            }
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
private fun SupplierLedgerDialog(
    supplier: SupplierEntity,
    currencySymbol: String,
    ledgerFlow: Flow<List<SupplierLedgerEntity>>,
    onDismiss: () -> Unit
) {
    val entries by ledgerFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${supplier.name} · Credit Ledger", style = MaterialTheme.typography.titleLarge)
                if (entries.isEmpty()) {
                    Text("No ledger transactions recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                        items(entries, key = { it.id }) { e ->
                            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(e.entryType.replace("_", " "), style = MaterialTheme.typography.labelLarge)
                                        Text("${e.note} · ${fmt.format(Date(e.createdAtMs))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = if (e.debit > 0) "+$currencySymbol${String.format(Locale.getDefault(), "%.2f", e.debit)}"
                                        else "-$currencySymbol${String.format(Locale.getDefault(), "%.2f", e.credit)}",
                                        style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                        color = if (e.debit > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}

@Composable
fun CreatePoDialog(
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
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
        val existingIdx = lines.indexOfFirst { it.productId == selectedProd.id }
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
                    expiryDateMs = expMs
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; error = null },
                    label = "Qty *",
                    infoText = "Quantity to order from the selected supplier. Adding an existing line sums the quantity.",
                    infoExample = "10",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = costText,
                    onValueChange = { costText = it; error = null },
                    label = "Unit Cost ($currencySymbol)",
                    infoText = "Expected purchase price per unit for this purchase order.",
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
                                            append("$currencySymbol${String.format(Locale.getDefault(), "%.2f", line.unitCost)} / unit")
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
