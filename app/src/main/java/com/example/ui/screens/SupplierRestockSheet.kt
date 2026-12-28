package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.automation.MessageDispatcher
import com.example.core.automation.RestockLine
import com.example.core.automation.RestockMessageFormatter
import com.example.core.data.PoLineDraft
import com.example.core.database.ProductEntity
import com.example.core.database.SupplierEntity
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.NexusInlinePillStepper
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusSearchField
import com.example.ui.components.NexusSegmentedControl
import com.example.ui.components.NexusStatusTag
import com.example.ui.components.NexusTagTone
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.TabularNumberStyle
import java.util.Locale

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
                        Text(
                            text = "Est. ${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, estTotal)}",
                            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = activeLines.isNotEmpty(),
                        onClick = {
                            val ok = MessageDispatcher.openShareSheet(context, formattedMessage, "Send Restock List")
                            if (ok) onShowMessage("Opened share menu")
                        },
                        modifier = Modifier.weight(1f).testTag("restock_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", maxLines = 1)
                    }
                    if (activeSupplier != null) {
                        OutlinedButton(
                            enabled = activeLines.isNotEmpty(),
                            onClick = {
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
                            },
                            modifier = Modifier.weight(1f).testTag("restock_create_po_button")
                        ) {
                            Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save PO", maxLines = 1)
                        }
                    }
                    NexusPrimaryButton(
                        text = "WhatsApp",
                        enabled = activeLines.isNotEmpty(),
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
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantics.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = semantics.success)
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
                            FilterChip(
                                selected = selectedGroupId == g.supplierId,
                                onClick = { selectedGroupId = g.supplierId },
                                label = { Text("${g.displayName} (${g.lines.size})") }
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
                        activeGroup.lines.forEach { line ->
                            val included = autoIncludedMap[line.product.id] ?: true
                            val qty = autoQtyMap[line.product.id] ?: line.orderQty
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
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
                                            color = if (line.product.stockQty <= 0.0) MaterialTheme.colorScheme.error else semantics.warning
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
                            FilterChip(
                                selected = manualSupplierId == sup.id,
                                onClick = { manualSupplierId = sup.id },
                                label = { Text(sup.name) }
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
                filteredManualProducts.take(40).forEach { p ->
                    val qty = manualQtyMap[p.id] ?: 0.0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (qty > 0.0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${p.sku} · ${fmtRestockQty(p.stockQty)} ${p.unit}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (p.stockQty <= p.minStock) {
                                        NexusStatusTag("Low", if (p.stockQty <= 0.0) NexusTagTone.ERROR else NexusTagTone.WARNING)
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
                                OutlinedButton(onClick = { manualQtyMap[p.id] = RestockMessageFormatter.suggestQty(p) }) {
                                    Text("+ Add")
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
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, semantics.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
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

private fun fmtRestockQty(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString()
    else com.example.core.util.NexusFormatters.formatDecimal2(value)
