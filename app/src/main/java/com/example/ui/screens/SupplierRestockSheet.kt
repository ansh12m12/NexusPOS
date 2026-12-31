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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.automation.MessageDispatcher
import com.example.core.automation.RestockLine
import com.example.core.automation.RestockMessageFormatter
import com.example.core.data.PoLineDraft
import com.example.core.database.ProductEntity
import com.example.core.database.SupplierEntity
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusInlinePillStepper
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusSearchField
import com.example.ui.components.NexusSegmentedControl
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius

private enum class RestockMode(val label: String) {
    AUTO_LOW("Auto Low Stock"),
    MANUAL("Manual List")
}

@Composable
fun SupplierRestockSheet(
    shopName: String,
    products: List<ProductEntity>,
    suppliers: List<SupplierEntity>,
    currencySymbol: String,
    defaultCountryCode: String = "91",
    initialSupplierId: String? = null,
    onSaveDraftPo: (SupplierEntity, List<PoLineDraft>, String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantics = LocalNexusSemanticColors.current

    val lowStockGroups = remember(products, suppliers) {
        RestockMessageFormatter.buildLowStockGroups(products, suppliers)
    }

    var mode by remember {
        mutableStateOf(
            if (lowStockGroups.isNotEmpty()) RestockMode.AUTO_LOW else RestockMode.MANUAL
        )
    }
    var selectedGroupId by remember(lowStockGroups, initialSupplierId) {
        mutableStateOf(
            when {
                initialSupplierId != null && lowStockGroups.any { it.supplierId == initialSupplierId } -> initialSupplierId
                else -> lowStockGroups.firstOrNull()?.supplierId ?: RestockMessageFormatter.UNASSIGNED_ID
            }
        )
    }
    var manualSupplierId by remember(suppliers, initialSupplierId) {
        mutableStateOf(initialSupplierId ?: suppliers.firstOrNull()?.id.orEmpty())
    }
    var searchQuery by remember { mutableStateOf("") }
    var includeCost by remember { mutableStateOf(false) }
    var deliveryNote by remember { mutableStateOf("") }

    // Selected quantities keyed by productId
    val autoQtyMap = remember(lowStockGroups) {
        mutableStateMapOf<String, Double>().apply {
            lowStockGroups.forEach { g ->
                g.lines.forEach { line -> put(line.product.id, line.orderQty) }
            }
        }
    }
    val autoIncludedMap = remember(lowStockGroups) {
        mutableStateMapOf<String, Boolean>().apply {
            lowStockGroups.forEach { g ->
                g.lines.forEach { line -> put(line.product.id, true) }
            }
        }
    }
    val manualQtyMap = remember { mutableStateMapOf<String, Double>() }

    val activeSupplier: SupplierEntity? = remember(mode, selectedGroupId, manualSupplierId, suppliers, lowStockGroups) {
        if (mode == RestockMode.AUTO_LOW) {
            lowStockGroups.firstOrNull { it.supplierId == selectedGroupId }?.supplier
        } else {
            suppliers.firstOrNull { it.id == manualSupplierId }
        }
    }

    val activeLines: List<RestockLine> = remember(mode, selectedGroupId, lowStockGroups, products, autoQtyMap.toMap(), autoIncludedMap.toMap(), manualQtyMap.toMap()) {
        if (mode == RestockMode.AUTO_LOW) {
            val group = lowStockGroups.firstOrNull { it.supplierId == selectedGroupId }
            group?.lines.orEmpty().mapNotNull { line ->
                val included = autoIncludedMap[line.product.id] ?: true
                val qty = autoQtyMap[line.product.id] ?: line.orderQty
                if (included && qty > 0.0) RestockLine(line.product, qty) else null
            }
        } else {
            products.mapNotNull { p ->
                val qty = manualQtyMap[p.id] ?: 0.0
                if (qty > 0.0) RestockLine(p, qty) else null
            }
        }
    }

    val formattedMessage = remember(shopName, activeSupplier, activeLines, currencySymbol, includeCost, deliveryNote) {
        RestockMessageFormatter.formatMessage(
            shopName = shopName,
            supplierName = activeSupplier?.name.orEmpty(),
            lines = activeLines,
            currencySymbol = currencySymbol,
            includeEstimatedCost = includeCost,
            deliveryNote = deliveryNote
        )
    }

    val estTotal = remember(activeLines) { activeLines.sumOf { it.estimatedCost } }

    val filteredManualProducts = remember(products, searchQuery) {
        val q = searchQuery.trim().lowercase()
        products.filter {
            it.status == "ACTIVE" && (
                q.isEmpty() ||
                    it.name.lowercase().contains(q) ||
                    it.sku.lowercase().contains(q) ||
                    it.categoryName.lowercase().contains(q)
                )
        }.sortedBy { it.name.lowercase() }
    }

    FullPageFormScaffold(
        title = "Send Restock List",
        subtitle = "Share low-stock or custom order lists to WhatsApp & apps",
        onBackClick = onDismiss,
        topBarTestTag = "restock_back_button",
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${activeLines.size} item${if (activeLines.size == 1) "" else "s"} selected",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (estTotal > 0.0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Est.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MoneyAmountText(
                                amount = estTotal,
                                currencySymbol = currencySymbol,
                                kind = MoneyKind.DEFAULT,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val canAct = activeLines.isNotEmpty()
                    Surface(
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = if (canAct) semantics.tonalSurface else semantics.tonalSurface.copy(alpha = 0.5f),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(NexusRadius.md))
                            .clickable(enabled = canAct, role = Role.Button) {
                                val ok = MessageDispatcher.openShareSheet(context, formattedMessage, "Send Restock List")
                                if (ok) onShowMessage("Opened share menu")
                            }
                            .testTag("restock_share_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canAct) 1f else 0.38f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "Share",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canAct) 1f else 0.38f),
                                maxLines = 1
                            )
                        }
                    }
                    if (activeSupplier != null) {
                        Surface(
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = if (canAct) MaterialTheme.colorScheme.primaryContainer else semantics.tonalSurface.copy(alpha = 0.5f),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(NexusRadius.md))
                                .clickable(enabled = canAct, role = Role.Button) {
                                    val poLines = activeLines.map { line ->
                                        PoLineDraft(
                                            productId = line.product.id,
                                            productName = line.product.name,
                                            orderedQty = line.orderQty,
                                            unitCost = line.product.purchasePrice.coerceAtLeast(0.0)
                                        )
                                    }
                                    onSaveDraftPo(activeSupplier, poLines, deliveryNote.trim().ifBlank { "Created from restock list" })
                                    onDismiss()
                                }
                                .testTag("restock_create_po_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.ShoppingCart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = if (canAct) 1f else 0.38f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "Save PO",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = if (canAct) 1f else 0.38f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    NexusPrimaryButton(
                        text = "WhatsApp",
                        enabled = canAct,
                        fullWidth = false,
                        height = 48.dp,
                        leadingIcon = Icons.Rounded.Chat,
                        onClick = {
                            val ok = MessageDispatcher.openWhatsApp(
                                context = context,
                                phone = activeSupplier?.phone.orEmpty(),
                                message = formattedMessage,
                                defaultCountryCode = defaultCountryCode
                            )
                            if (ok) onShowMessage("Opened WhatsApp restock message")
                        },
                        modifier = Modifier.weight(1.25f).testTag("restock_whatsapp_button")
                    )
                }
            }
        }
    ) {
        NexusSegmentedControl(
            options = RestockMode.entries.map { it to it.label },
            selectedOption = mode,
            onSelect = { mode = it },
            testTagPrefix = "restock_mode"
        )

        if (mode == RestockMode.AUTO_LOW) {
            if (lowStockGroups.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(NexusRadius.lg),
                    color = semantics.incomeContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(semantics.income)
                        )
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = semantics.income)
                            Column {
                                Text("All stock looks healthy!", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "No products are at or below minimum stock. Switch to Manual List to request custom items.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                FormSectionCard(
                    icon = Icons.Rounded.LocalShipping,
                    title = "Supplier Groups",
                    subtitle = "Low-stock items automatically grouped by assigned vendor"
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        lowStockGroups.forEach { g ->
                            CapsuleFilterChip(
                                label = "${g.displayName} (${g.lines.size})",
                                selected = selectedGroupId == g.supplierId,
                                onClick = { selectedGroupId = g.supplierId }
                            )
                        }
                    }
                    val activeGroup = lowStockGroups.firstOrNull { it.supplierId == selectedGroupId }
                    if (activeGroup != null) {
                        if (activeGroup.phone.isNotBlank()) {
                            Text(
                                "WhatsApp / Phone: ${activeGroup.phone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = semantics.tonalSurface.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                activeGroup.lines.forEachIndexed { idx, line ->
                                    val included = autoIncludedMap[line.product.id] ?: true
                                    val qty = autoQtyMap[line.product.id] ?: line.orderQty
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Checkbox(
                                            checked = included,
                                            onCheckedChange = { autoIncludedMap[line.product.id] = it }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                line.product.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "In stock: ${fmtRestockQty(line.product.stockQty)} / min ${fmtRestockQty(line.product.minStock)} ${line.product.unit}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (line.product.stockQty <= 0.0) semantics.expense else semantics.warning
                                            )
                                        }
                                        NexusInlinePillStepper(
                                            qtyLabel = fmtRestockQty(qty),
                                            productName = line.product.name,
                                            onDecrement = {
                                                val next = (qty - 1.0).coerceAtLeast(1.0)
                                                autoQtyMap[line.product.id] = next
                                            },
                                            onIncrement = {
                                                autoQtyMap[line.product.id] = qty + 1.0
                                            }
                                        )
                                    }
                                    if (idx < activeGroup.lines.lastIndex) {
                                        InsetRowDivider(startIndent = 48.dp, endIndent = 12.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            FormSectionCard(
                icon = Icons.Rounded.Inventory2,
                title = "Select Supplier & Items",
                subtitle = "Choose any vendor and tap + to add products to your order"
            ) {
                if (suppliers.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        suppliers.forEach { sup ->
                            CapsuleFilterChip(
                                label = sup.name,
                                selected = manualSupplierId == sup.id,
                                onClick = { manualSupplierId = sup.id }
                            )
                        }
                    }
                }
                NexusSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search items to add...",
                    infoTitle = "Manual Restock List",
                    infoText = "Search any active product and set the quantity to request from the selected supplier.",
                    infoExample = "Cooking Oil",
                    inputTestTag = "restock_search_input",
                    modifier = Modifier.fillMaxWidth()
                )
                val shownManual = filteredManualProducts.take(40)
                if (shownManual.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = semantics.tonalSurface.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            shownManual.forEachIndexed { idx, p ->
                                val qty = manualQtyMap[p.id] ?: 0.0
                                val isLow = p.stockQty <= p.minStock
                                val isOut = p.stockQty <= 0.0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (qty > 0.0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            else androidx.compose.ui.graphics.Color.Transparent
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(p.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${p.sku} · ${fmtRestockQty(p.stockQty)} ${p.unit}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (isLow) {
                                                Surface(
                                                    shape = RoundedCornerShape(NexusRadius.pill),
                                                    color = if (isOut) semantics.expenseContainer else semantics.warningContainer
                                                ) {
                                                    Text(
                                                        text = if (isOut) "● Out" else "● Low",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = if (isOut) semantics.expense else semantics.warning,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (qty > 0.0) {
                                        NexusInlinePillStepper(
                                            qtyLabel = fmtRestockQty(qty),
                                            productName = p.name,
                                            onDecrement = {
                                                val next = qty - 1.0
                                                if (next <= 0.0) manualQtyMap.remove(p.id) else manualQtyMap[p.id] = next
                                            },
                                            onIncrement = { manualQtyMap[p.id] = qty + 1.0 }
                                        )
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(NexusRadius.pill),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .clip(RoundedCornerShape(NexusRadius.pill))
                                                .clickable(role = Role.Button) {
                                                    manualQtyMap[p.id] = RestockMessageFormatter.suggestQty(p)
                                                }
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    "+ Add",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                                if (idx < shownManual.lastIndex) {
                                    InsetRowDivider(startIndent = 12.dp, endIndent = 12.dp)
                                }
                            }
                        }
                    }
                }
            }
        }

        FormSectionCard(
            icon = Icons.Rounded.Chat,
            title = "Message Options & Preview",
            subtitle = "Ready to send straight to WhatsApp or any share app"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Include estimated cost", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Uses product purchase price in the outgoing message", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = includeCost, onCheckedChange = { includeCost = it })
            }
            NexusTextField(
                value = deliveryNote,
                onValueChange = { deliveryNote = it },
                label = "Delivery Note (Optional)",
                infoText = "Optional instructions appended to your supplier message (e.g., preferred delivery window).",
                infoExample = "Deliver before 11 AM tomorrow",
                modifier = Modifier.fillMaxWidth()
            )
            Surface(
                shape = RoundedCornerShape(NexusRadius.md),
                color = semantics.tonalSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .fillMaxHeight()
                            .background(semantics.income)
                    )
                    Text(
                        text = if (activeLines.isEmpty()) "Select at least one product to preview the message." else formattedMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

private fun fmtRestockQty(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString()
    else com.example.core.util.NexusFormatters.formatDecimal2(value)
