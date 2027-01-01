package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.AssignmentReturn
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.PurchaseReturnLineInput
import com.example.core.data.SupplierAgeingSummary
import com.example.core.data.SupplierInput
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.PurchaseOrderEntity
import com.example.core.database.PurchaseOrderItemEntity
import com.example.core.database.SupplierEntity
import com.example.core.database.SupplierLedgerEntity
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.CeramicComboboxSearch
import com.example.ui.components.CollapsibleFormSection
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusFormDialog
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusTextField
import com.example.ui.theme.EbkPrimaryDeepDark
import com.example.ui.theme.EbkPrimaryDeepLight
import com.example.ui.theme.EbkPrimaryLight
import com.example.ui.theme.adaptiveHeroGradient
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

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
    onSendRestock: (String?) -> Unit = {},
    archivedSuppliers: List<SupplierEntity> = emptyList(),
    ageingMap: Map<String, SupplierAgeingSummary> = emptyMap(),
    products: List<ProductEntity> = emptyList(),
    variantsByProductId: Map<String, List<ProductVariantEntity>> = emptyMap(),
    onArchiveSupplier: (SupplierEntity) -> Unit = {},
    onRestoreSupplier: (String) -> Unit = {},
    onReverseLedgerEntry: (entryId: String, reason: String) -> Unit = { _, _ -> },
    onRecordPurchaseReturn: (
        supplier: SupplierEntity,
        lines: List<PurchaseReturnLineInput>,
        reason: String,
        poNumber: String,
        refNo: String
    ) -> Unit = { _, _, _, _, _ -> }
) {
    val semantics = LocalNexusSemanticColors.current
    val scope = rememberCoroutineScope()

    var showAdd by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var archiveConfirmTarget by remember { mutableStateOf<SupplierEntity?>(null) }
    var returnTarget by remember { mutableStateOf<SupplierEntity?>(null) }
    var showArchived by remember { mutableStateOf(false) }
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

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val heroGradient = adaptiveHeroGradient(MaterialTheme.colorScheme.primary, isDark)
    val heroCtaTint = heroGradient.first()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Royal-cobalt gradient Payable Hero Summary Card
        Surface(
            shape = RoundedCornerShape(NexusRadius.xl),
            color = Color.Transparent,
            shadowElevation = if (isDark) 2.dp else 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(heroGradient))
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(136.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                                center = Offset(250f, -10f),
                                radius = 240f
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "TOTAL PAYABLE · SUPPLIERS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.7.sp
                                ),
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = fmtLedgerMoney(currencySymbol, totalPayable),
                                style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle).copy(
                                    fontSize = 31.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(NexusRadius.pill),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = if (totalPayable > 0.01) "● $owingCount owing" else "● All settled",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (totalPayable > 0.01) Color(0xFFFECDD3) else Color(0xFFA7F3D0),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Text(
                        text = "${suppliers.size} vendor${if (suppliers.size == 1) "" else "s"} registered",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.74f)
                    )
                    if (canEdit) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(NexusRadius.pill),
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(NexusRadius.pill))
                                    .clickable(role = Role.Button) { onSendRestock(null) }
                                    .testTag("suppliers_restock_list_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Restock List", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(NexusRadius.pill),
                                color = Color.White,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(NexusRadius.pill))
                                    .clickable(role = Role.Button) { showAdd = true }
                                    .testTag("suppliers_add_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = heroCtaTint, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Add Supplier", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = heroCtaTint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Smart combobox search + capsule filters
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
                    CapsuleFilterChip(
                        label = label,
                        selected = filterMode == key,
                        onClick = { filterMode = key }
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
            InsetSectionCard {
                filteredSuppliers.forEachIndexed { idx, sup ->
                    val due = balances[sup.id] ?: 0.0
                    val stripColor = when {
                        due > 0.01 -> semantics.expense
                        due < -0.01 -> semantics.income
                        else -> Color.Transparent
                    }
                    Surface(
                        onClick = { ledgerSupplier = sup },
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("supplier_card_${sup.name.lowercase().replace(" ", "_")}")
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            if (stripColor != Color.Transparent) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .fillMaxHeight()
                                        .background(stripColor)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NexusInitialAvatar(name = sup.name, size = 44.dp)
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
                                            val supAgeing = ageingMap[sup.id]
                                            Surface(shape = RoundedCornerShape(NexusRadius.pill), color = semantics.tonalSurface) {
                                                Text(
                                                    text = "${sup.creditTermsDays}d",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (supAgeing != null && supAgeing.overdueAmount > 0.01) {
                                                Surface(shape = RoundedCornerShape(NexusRadius.pill), color = semantics.expenseContainer) {
                                                    Text(
                                                        text = "Overdue ${fmtLedgerMoney(currencySymbol, supAgeing.overdueAmount)}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = semantics.expense,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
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
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        if (due in -0.01..0.01) {
                                            Surface(shape = RoundedCornerShape(NexusRadius.pill), color = semantics.incomeContainer) {
                                                Text(
                                                    text = "● Settled",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = semantics.income,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = if (due < -0.01) "Advance" else "You'll give",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            MoneyAmountText(
                                                amount = kotlin.math.abs(due),
                                                currencySymbol = currencySymbol,
                                                kind = if (due < -0.01) MoneyKind.INCOME else MoneyKind.EXPENSE,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SupplierPillAction(
                                        label = "Ledger Chat",
                                        icon = Icons.AutoMirrored.Rounded.Chat,
                                        bg = semantics.tonalSurface,
                                        fg = MaterialTheme.colorScheme.onSurface,
                                        onClick = { ledgerSupplier = sup }
                                    )
                                    if (canEdit) {
                                        SupplierPillAction(
                                            label = "Debit",
                                            icon = Icons.Rounded.AddCard,
                                            bg = semantics.expenseContainer,
                                            fg = semantics.expense,
                                            onClick = { manualEntryTarget = sup to true }
                                        )
                                        SupplierPillAction(
                                            label = "Pay",
                                            icon = Icons.Rounded.Payments,
                                            bg = semantics.incomeContainer,
                                            fg = semantics.income,
                                            onClick = { manualEntryTarget = sup to false }
                                        )
                                        if (products.isNotEmpty()) {
                                            SupplierPillAction(
                                                label = "Return",
                                                icon = Icons.AutoMirrored.Rounded.AssignmentReturn,
                                                bg = semantics.warningContainer,
                                                fg = semantics.warning,
                                                onClick = { returnTarget = sup }
                                            )
                                        }
                                        SupplierPillAction(
                                            label = "Edit",
                                            icon = Icons.Rounded.Edit,
                                            bg = semantics.tonalSurface,
                                            fg = MaterialTheme.colorScheme.onSurface,
                                            onClick = { editingSupplier = sup }
                                        )
                                        if (kotlin.math.abs(due) < 0.01) {
                                            SupplierPillAction(
                                                label = "Archive",
                                                icon = Icons.Rounded.Archive,
                                                bg = semantics.tonalSurface,
                                                fg = MaterialTheme.colorScheme.onSurfaceVariant,
                                                onClick = { archiveConfirmTarget = sup }
                                            )
                                        }
                                    }
                                    SupplierPillAction(
                                        label = "Restock",
                                        icon = Icons.Rounded.Inventory,
                                        bg = MaterialTheme.colorScheme.primaryContainer,
                                        fg = MaterialTheme.colorScheme.onPrimaryContainer,
                                        onClick = { onSendRestock(sup.id) }
                                    )
                                }
                            }
                        }
                    }
                    if (idx < filteredSuppliers.lastIndex) {
                        InsetRowDivider(startIndent = 70.dp, endIndent = 14.dp)
                    }
                }
            }
        }
        if (archivedSuppliers.isNotEmpty()) {
            CollapsibleFormSection(
                icon = Icons.Rounded.Archive,
                title = "Archived Suppliers (${archivedSuppliers.size})",
                summary = "Restore previously archived vendors",
                expanded = showArchived,
                onToggle = { showArchived = !showArchived }
            ) {
                archivedSuppliers.forEach { sup ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sup.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (sup.phone.isNotBlank()) {
                                Text(sup.phone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (canEdit) {
                            TextButton(onClick = { onRestoreSupplier(sup.id) }) {
                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Restore")
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(84.dp))
    }

    if (showAdd || editingSupplier != null) {
        val target = editingSupplier
        AddSupplierDialog(
            existing = target,
            onDismiss = {
                showAdd = false
                editingSupplier = null
            },
            onSave = {
                showAdd = false
                editingSupplier = null
                onSaveSupplier(it)
            }
        )
    }

    archiveConfirmTarget?.let { sup ->
        AlertDialog(
            onDismissRequest = { archiveConfirmTarget = null },
            title = { Text("Archive Supplier?") },
            text = { Text("Archive '${sup.name}'? Their past PO and ledger history stay preserved, and you can restore them anytime.") },
            confirmButton = {
                Button(onClick = {
                    archiveConfirmTarget = null
                    onArchiveSupplier(sup)
                }) { Text("Archive") }
            },
            dismissButton = { TextButton(onClick = { archiveConfirmTarget = null }) { Text("Cancel") } }
        )
    }

    returnTarget?.let { sup ->
        PurchaseReturnDialog(
            supplier = sup,
            products = products,
            variantsByProductId = variantsByProductId,
            currencySymbol = currencySymbol,
            onConfirm = { lines, reason, poNum, refNo ->
                returnTarget = null
                onRecordPurchaseReturn(sup, lines, reason, poNum, refNo)
            },
            onDismiss = { returnTarget = null }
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
            onReverseEntry = onReverseLedgerEntry,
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
private fun AddSupplierDialog(
    existing: SupplierEntity? = null,
    onDismiss: () -> Unit,
    onSave: (SupplierInput) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember(existing) { mutableStateOf(existing?.phone.orEmpty()) }
    var contact by remember(existing) { mutableStateOf(existing?.contactPerson.orEmpty()) }
    var email by remember(existing) { mutableStateOf(existing?.email.orEmpty()) }
    var address by remember(existing) { mutableStateOf(existing?.address.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category?.ifBlank { "General" } ?: "General") }
    var gstin by remember(existing) { mutableStateOf(existing?.gstin.orEmpty()) }
    var terms by remember(existing) { mutableStateOf(existing?.creditTermsDays?.toString() ?: "15") }
    var opening by remember(existing) { mutableStateOf("0") }
    var showMore by remember(existing) { mutableStateOf(existing != null) }
    var error by remember { mutableStateOf<String?>(null) }

    NexusFormDialog(
        title = if (existing == null) "Add Supplier" else "Edit Supplier",
        subtitle = if (existing == null) "Only name is needed to get started" else "Update vendor contact and credit terms",
        icon = Icons.Rounded.Inventory,
        confirmLabel = if (existing == null) "Save Supplier" else "Update Supplier",
        errorMessage = error,
        onConfirm = {
            val parsedTerms = terms.trim().ifBlank { "0" }.toIntOrNull()
            val parsedOpening = opening.trim().ifBlank { "0" }.toDoubleOrNull()
            when {
                name.trim().length < 2 -> error = "Enter supplier name (at least 2 characters)."
                parsedTerms == null || parsedTerms !in 0..365 -> error = "Credit days must be a number between 0 and 365."
                existing == null && (parsedOpening == null || parsedOpening < 0.0) -> error = "Opening due must be a valid non-negative number."
                else -> onSave(
                    SupplierInput(
                        existingId = existing?.id,
                        name = name,
                        contactPerson = contact,
                        phone = phone,
                        email = email,
                        address = address,
                        gstin = gstin,
                        category = category.trim().ifBlank { "General" },
                        creditTermsDays = parsedTerms,
                        openingBalance = if (existing == null) (parsedOpening ?: 0.0) else 0.0
                    )
                )
            }
        },
        onDismiss = onDismiss
    ) {
        NexusTextField(
            name, { name = it; error = null },
            label = "Supplier Name *",
            infoText = "Vendor or distributor company name for purchase orders and payables.",
            infoExample = "Metro Wholesale Distributors",
            modifier = Modifier.fillMaxWidth()
        )
        NexusTextField(
            phone, { phone = it },
            label = "Mobile Number",
            placeholder = "Optional",
            infoText = "Supplier phone number for placing reorders and payment confirmations.",
            infoExample = "+91 98200 11223",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )
        val extraCount = listOf(contact, email, address, gstin).count { it.isNotBlank() } +
            (if (existing == null && (opening.toDoubleOrNull() ?: 0.0) > 0.0) 1 else 0)
        CollapsibleFormSection(
            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
            title = "More Details (Optional)",
            summary = if (extraCount > 0) "$extraCount filled · ${terms.ifBlank { "15" }}d terms" else "Contact, email, address, GSTIN, category & terms",
            expanded = showMore,
            onToggle = { showMore = !showMore }
        ) {
            NexusTextField(
                contact, { contact = it },
                label = "Contact Person",
                infoText = "Account rep or sales manager name for quick follow-ups.",
                infoExample = "Suresh Kumar",
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    category, { category = it },
                    label = "Category",
                    infoText = "Vendor category such as Grocery, Dairy, or Electronics.",
                    infoExample = "Wholesale",
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    email, { email = it },
                    label = "Email",
                    infoText = "Optional vendor email for POs and statements.",
                    infoExample = "orders@vendor.com",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.weight(1f)
                )
            }
            NexusTextField(
                address, { address = it },
                label = "Address",
                infoText = "Optional warehouse or office address.",
                infoExample = "Plot 14, MIDC Industrial Area",
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                gstin, { gstin = it.uppercase() },
                label = "GSTIN / Tax ID",
                infoText = "Supplier tax ID printed on purchase orders.",
                infoExample = "27AABCM1234F1Z2",
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    terms, { terms = it.take(3); error = null },
                    label = "Credit Days",
                    infoText = "Standard days allowed before payment is due (0–365).",
                    infoExample = "15",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                if (existing == null) {
                    NexusTextField(
                        opening, { opening = it; error = null },
                        label = "Opening Due",
                        infoText = "Existing unpaid balance carried over.",
                        infoExample = "5000.00",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (existing != null) {
                Text(
                    "Opening payable balance is locked after creation. Use the supplier ledger to post adjustments.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PurchaseReturnDialog(
    supplier: SupplierEntity,
    products: List<ProductEntity>,
    variantsByProductId: Map<String, List<ProductVariantEntity>>,
    currencySymbol: String,
    onConfirm: (lines: List<PurchaseReturnLineInput>, reason: String, poNumber: String, refNo: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedProduct by remember(products) { mutableStateOf(products.firstOrNull()) }
    val variants = selectedProduct?.let { variantsByProductId[it.id].orEmpty() }.orEmpty()
    var selectedVariant by remember(selectedProduct?.id, variants) { mutableStateOf(variants.firstOrNull()) }
    var qtyText by remember { mutableStateOf("1") }
    var costText by remember(selectedProduct?.id, selectedVariant?.id) {
        val c = selectedVariant?.purchasePrice ?: selectedProduct?.purchasePrice ?: 0.0
        mutableStateOf(com.example.core.util.NexusFormatters.formatDecimal2(c))
    }
    var poNumber by remember { mutableStateOf("") }
    var refNo by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    val availableStock = selectedVariant?.stockQty ?: selectedProduct?.stockQty ?: 0.0
    val qty = qtyText.toDoubleOrNull()
    val cost = costText.toDoubleOrNull()
    val qtyError = when {
        qtyText.isBlank() -> null
        qty == null || qty <= 0.0 -> "Enter a positive quantity."
        qty > availableStock + 0.0001 -> "Exceeds available stock (${com.example.core.util.NexusFormatters.formatQty(availableStock)})."
        else -> null
    }
    val totalValue = if (qty != null && qty > 0.0 && cost != null && cost >= 0.0) qty * cost else 0.0

    NexusFormDialog(
        title = "Purchase Return / Debit Note",
        subtitle = supplier.name,
        icon = Icons.AutoMirrored.Rounded.AssignmentReturn,
        confirmLabel = "Post Return",
        confirmEnabled = selectedProduct != null && qtyError == null && (qty ?: 0.0) > 0.0 && (cost ?: -1.0) >= 0.0 && reason.trim().length >= 2,
        onConfirm = {
            val prod = selectedProduct ?: return@NexusFormDialog
            onConfirm(
                listOf(
                    PurchaseReturnLineInput(
                        productId = prod.id,
                        variantId = selectedVariant?.id.orEmpty(),
                        qty = qty ?: 0.0,
                        unitCost = cost ?: 0.0,
                        batchNumber = prod.batchNumber
                    )
                ),
                reason,
                poNumber,
                refNo
            )
        },
        onDismiss = onDismiss
    ) {
        Text("Product", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            products.take(25).forEach { p ->
                CapsuleFilterChip(
                    label = p.name,
                    selected = selectedProduct?.id == p.id,
                    onClick = { selectedProduct = p }
                )
            }
        }
        if (variants.isNotEmpty()) {
            Text("Variant", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                variants.forEach { v ->
                    CapsuleFilterChip(
                        label = "${v.variantName} (${com.example.core.util.NexusFormatters.formatQty(v.stockQty)})",
                        selected = selectedVariant?.id == v.id,
                        onClick = { selectedVariant = v }
                    )
                }
            }
        }
        Text(
            "Available stock: ${com.example.core.util.NexusFormatters.formatQty(availableStock)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NexusTextField(
                qtyText, { qtyText = it },
                label = "Return Qty *",
                infoText = "Quantity returned back to supplier.",
                infoExample = "2",
                isError = qtyError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            NexusTextField(
                costText, { costText = it },
                label = "Unit Cost ($currencySymbol)",
                infoText = "Debit note credit per returned unit.",
                infoExample = "120.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }
        if (qtyError != null) {
            Text(qtyError, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        if (totalValue > 0.0) {
            Text(
                "Debit note credit: ${fmtLedgerMoney(currencySymbol, totalValue)}",
                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NexusTextField(
                poNumber, { poNumber = it.uppercase() },
                label = "PO # (optional)",
                infoText = "Original purchase order reference if known.",
                infoExample = "PO-BR01-0001",
                modifier = Modifier.weight(1f)
            )
            NexusTextField(
                refNo, { refNo = it.uppercase() },
                label = "Debit Note #",
                infoText = "Optional debit note reference number.",
                infoExample = "DN-204",
                modifier = Modifier.weight(1f)
            )
        }
        NexusTextField(
            reason, { reason = it },
            label = "Reason *",
            infoText = "Required audit reason for returning goods.",
            infoExample = "Damaged batch received",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SupplierPaymentDialog(
    supplier: SupplierEntity,
    currentDue: Double,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onPay: (Double, String, String) -> Unit
) {
    var amount by remember { mutableStateOf(if (currentDue > 0) com.example.core.util.NexusFormatters.formatDecimal2(currentDue) else "") }
    var mode by remember { mutableStateOf("UPI") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    NexusFormDialog(
        title = "Pay Supplier",
        subtitle = supplier.name,
        icon = Icons.Rounded.Payments,
        confirmLabel = "Post Payment",
        errorMessage = error,
        onConfirm = {
            val amt = amount.toDoubleOrNull()
            if (amt == null || amt <= 0) error = "Enter a valid amount."
            else onPay(amt, mode, note)
        },
        onDismiss = onDismiss
    ) {
        Surface(
            shape = RoundedCornerShape(NexusRadius.md),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Current payable: ${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, currentDue)}",
                style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
        NexusTextField(
            amount, { amount = it; error = null },
            label = "Payment Amount *",
            infoText = "Amount paid to this supplier. Immediately reduces your payable balance.",
            infoExample = "2500.00",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("UPI", "CASH", "BANK", "CARD").forEach { m ->
                CapsuleFilterChip(label = m, selected = mode == m, onClick = { mode = m })
            }
        }
        NexusTextField(
            note, { note = it },
            label = "Reference / Note",
            placeholder = "Optional",
            infoText = "Optional NEFT/UPI UTR number or invoice reference.",
            infoExample = "NEFT-8829104",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun SupplierLedgerDialog(
    supplier: SupplierEntity,
    currencySymbol: String,
    canEdit: Boolean = true,
    ledgerFlow: Flow<List<SupplierLedgerEntity>>,
    onAddDebitClick: () -> Unit = {},
    onAddCreditClick: () -> Unit = {},
    onReverseEntry: (entryId: String, reason: String) -> Unit = { _, _ -> },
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
    val reversedEntryIds = remember(rawEntries) {
        rawEntries.filter { it.entryType == "REVERSAL" && it.refId.isNotBlank() }.map { it.refId }.toSet()
    }

    val listItems: List<LedgerTimelineItem<SupplierLedgerEntity>> = remember(entriesWithBalance, currencySymbol) {
        val grouped = linkedMapOf<String, MutableList<Pair<SupplierLedgerEntity, Double>>>()
        for (pair in entriesWithBalance) {
            val hdr = formatLedgerDateHeader(pair.first.createdAtMs)
            grouped.getOrPut(hdr) { mutableListOf() }.add(pair)
        }
        buildList {
            for ((hdr, dayPairs) in grouped) {
                val netDay = dayPairs.sumOf { (e, _) -> e.debit - e.credit }
                val summary = if (kotlin.math.abs(netDay) > 0.01) {
                    val sign = if (netDay > 0) "+" else "−"
                    "$sign${fmtLedgerMoney(currencySymbol, kotlin.math.abs(netDay))}"
                } else null
                val kind = when {
                    netDay > 0.01 -> MoneyKind.EXPENSE
                    netDay < -0.01 -> MoneyKind.INCOME
                    else -> MoneyKind.DEFAULT
                }
                add(LedgerTimelineItem.DateHeader(label = hdr, summaryText = summary, summaryKind = kind))
                for ((entry, running) in dayPairs) {
                    add(LedgerTimelineItem.Entry(key = entry.id, item = entry, runningBalance = running))
                }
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
    var reversingEntry by remember { mutableStateOf<SupplierLedgerEntity?>(null) }
    var reversalReason by remember { mutableStateOf("") }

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
                                MoneyAmountText(
                                    amount = kotlin.math.abs(payableBalance),
                                    currencySymbol = currencySymbol,
                                    kind = if (payableBalance > 0.01) MoneyKind.EXPENSE else MoneyKind.INCOME,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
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
                                    Icons.AutoMirrored.Rounded.ReceiptLong,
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
                                is LedgerTimelineItem.DateHeader -> LedgerChatDateChip(
                                    label = timelineItem.label,
                                    summaryText = timelineItem.summaryText,
                                    summaryKind = timelineItem.summaryKind
                                )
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
                                        onReverseClick = if (canEdit && entry.entryType != "REVERSAL" && entry.id !in reversedEntryIds) {
                                            {
                                                reversalReason = ""
                                                reversingEntry = entry
                                            }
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
                                    containerColor = semantics.expense,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(NexusRadius.md),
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
                                    containerColor = semantics.income,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(NexusRadius.md),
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

    reversingEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { reversingEntry = null },
            title = { Text("Reverse ${entry.entryType.replace("_", " ")}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "An offsetting REVERSAL entry will be appended to keep the supplier ledger immutable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NexusTextField(
                        value = reversalReason,
                        onValueChange = { reversalReason = it },
                        label = "Reason *",
                        infoText = "Required audit reason for reversing this supplier ledger entry.",
                        infoExample = "Duplicate payment posted",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = reversalReason.trim().length >= 3,
                    onClick = {
                        val target = entry
                        val r = reversalReason.trim()
                        reversingEntry = null
                        onReverseEntry(target.id, r)
                    }
                ) { Text("Reverse Entry") }
            },
            dismissButton = {
                TextButton(onClick = { reversingEntry = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SupplierPillAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(NexusRadius.pill),
        color = bg,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(NexusRadius.pill))
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun EmptyHintCard(message: String) {
    Surface(
        shape = RoundedCornerShape(NexusRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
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
