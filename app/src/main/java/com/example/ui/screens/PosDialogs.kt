package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.data.CartLine
import com.example.core.data.DiscountType
import com.example.core.data.WeightUnitHelper
import com.example.core.data.round2
import com.example.core.database.CustomerEntity
import com.example.core.domain.PricingEvaluationResult
import com.example.core.util.NexusFormatters
import com.example.ui.components.FluidValueSlider
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.InsetSectionHeader
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle

@Composable
fun CartLineEditDialog(
    line: CartLine,
    currencySymbol: String,
    onSave: (Double, Double, DiscountType, Double) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val focusManager = LocalFocusManager.current
    val stepDelta = remember(line.unit, line.sellByWeight) {
        WeightUnitHelper.stepperDelta(line.unit, line.sellByWeight)
    }
    var qtyText by remember(line) { mutableStateOf(trimPosQty(line.qty)) }
    var priceText by remember(line) { mutableStateOf(NexusFormatters.formatDecimal2(line.unitPrice)) }
    var discType by remember(line) { mutableStateOf(line.discountType) }
    var discText by remember(line) {
        mutableStateOf(if (line.discountValue > 0.0) NexusFormatters.formatDecimal2(line.discountValue) else "")
    }

    val previewQty = qtyText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: line.qty
    val previewPrice = priceText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: line.unitPrice
    val previewDiscRaw = discText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val previewGross = round2(previewQty * previewPrice)
    val previewDisc = when (discType) {
        DiscountType.FIXED -> previewDiscRaw.coerceIn(0.0, previewGross)
        DiscountType.PERCENT -> round2(previewGross * (previewDiscRaw.coerceIn(0.0, 100.0) / 100.0))
    }
    val previewNet = round2((previewGross - previewDisc).coerceAtLeast(0.0))
    val effectiveUnitPrice = if (previewQty > 0.0) round2(previewNet / previewQty) else previewPrice
    val isBelowCost = line.unitCost > 0.0 && effectiveUnitPrice + 0.001 < line.unitCost

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(line.displayTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = if (isBelowCost) semantics.warningContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth().testTag("line_edit_preview_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Line Total (${trimPosQty(previewQty)} ${line.unit})",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isBelowCost) semantics.warning else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = fmtMoney(currencySymbol, previewNet),
                                style = MaterialTheme.typography.titleMedium.merge(MonoTabularStyle),
                                fontWeight = FontWeight.Bold,
                                color = if (isBelowCost) semantics.warning else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (previewDisc > 0.0) {
                            Text(
                                text = "Gross ${fmtMoney(currencySymbol, previewGross)} · Disc -${fmtMoney(currencySymbol, previewDisc)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = semantics.income
                            )
                        }
                        if (isBelowCost) {
                            Text(
                                text = "Below cost (${fmtMoney(currencySymbol, line.unitCost)}/${line.unit})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = semantics.warning
                            )
                        }
                    }
                }
                Text(
                    text = if (line.maxAvailableStock <= 0.0) {
                        "Stock: ${trimPosQty(line.maxAvailableStock)} ${line.unit} (unstocked — sale allowed) · Tax: ${trimPosQty(line.taxRatePercent)}%"
                    } else {
                        "Available: ${trimPosQty(line.maxAvailableStock)} ${line.unit} · Tax: ${trimPosQty(line.taxRatePercent)}%"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = {
                            val next = WeightUnitHelper.round3((previewQty - stepDelta).coerceAtLeast(stepDelta))
                            qtyText = trimPosQty(next)
                        },
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = semantics.tonalSurface,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease quantity",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(13.dp)
                        )
                    }
                    NexusTextField(
                        value = qtyText,
                        onValueChange = { qtyText = NexusFormatters.sanitizeDecimalInput(it, maxDecimals = 3) },
                        label = "Qty (${line.unit})",
                        infoText = "Number of units to bill. Decimals (up to 3 digits) are supported for weight or volume items.",
                        infoExample = "1.5",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = {
                            val next = WeightUnitHelper.round3(previewQty + stepDelta)
                            qtyText = trimPosQty(next)
                        },
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = semantics.tonalSurface,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Increase quantity",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(13.dp)
                        )
                    }
                }
                NexusTextField(
                    value = priceText,
                    onValueChange = { priceText = NexusFormatters.sanitizeDecimalInput(it, maxDecimals = 2) },
                    label = "Unit Selling Price ($currencySymbol)",
                    infoText = "Override the per-unit price for this bill only. Requires Manager/Owner override permission if changed.",
                    infoExample = "95.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = discType == DiscountType.FIXED,
                        onClick = { discType = DiscountType.FIXED },
                        label = { Text("Fixed $currencySymbol") },
                        shape = CircleShape
                    )
                    FilterChip(
                        selected = discType == DiscountType.PERCENT,
                        onClick = { discType = DiscountType.PERCENT },
                        label = { Text("Percent %") },
                        shape = CircleShape
                    )
                }
                if (discType == DiscountType.PERCENT) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf(0, 5, 10, 15, 20).forEach { pct ->
                            val isSel = (discText.toDoubleOrNull() ?: 0.0) == pct.toDouble()
                            FilterChip(
                                selected = isSel,
                                onClick = { discText = if (pct == 0) "" else pct.toString() },
                                label = { Text("$pct%") },
                                shape = CircleShape
                            )
                        }
                    }
                    val pctVal = (discText.toFloatOrNull() ?: 0f).coerceIn(0f, 50f)
                    FluidValueSlider(
                        value = pctVal,
                        onValueChange = { next ->
                            discText = if (next <= 0f) "" else NexusFormatters.formatDecimal0(next.toDouble())
                        },
                        valueRange = 0f..50f,
                        step = 1f,
                        labelFormatter = { "${it.toInt()}%" }
                    )
                }
                NexusTextField(
                    value = discText,
                    onValueChange = { discText = NexusFormatters.sanitizeDecimalInput(it, maxDecimals = 2) },
                    label = "Item Discount (${if (discType == DiscountType.PERCENT) "%" else currencySymbol})",
                    infoText = "Discount applied only to this line item, as either a flat amount or percentage.",
                    infoExample = if (discType == DiscountType.PERCENT) "10" else "20.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onRemove) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
        confirmButton = {
            Button(
                shape = CircleShape,
                onClick = {
                    val q = qtyText.toDoubleOrNull()?.takeIf { it.isFinite() } ?: line.qty
                    val p = priceText.toDoubleOrNull()?.takeIf { it.isFinite() } ?: line.unitPrice
                    val d = discText.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
                    onSave(q, p, discType, d)
                }
            ) { Text("Update") }
        }
    )
}

@Composable
fun InvoiceDiscountDialog(
    currentType: DiscountType,
    currentValue: Double,
    taxInclusive: Boolean,
    notes: String,
    currencySymbol: String,
    currentSubtotal: Double = 0.0,
    onApply: (DiscountType, Double, Boolean, String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val focusManager = LocalFocusManager.current
    var discType by remember { mutableStateOf(currentType) }
    var discText by remember {
        mutableStateOf(if (currentValue > 0.0) NexusFormatters.formatDecimal2(currentValue) else "")
    }
    var inclusive by remember { mutableStateOf(taxInclusive) }
    var noteText by remember { mutableStateOf(notes) }

    val rawDisc = discText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val estDiscount = if (currentSubtotal > 0.0) {
        when (discType) {
            DiscountType.FIXED -> rawDisc.coerceIn(0.0, currentSubtotal)
            DiscountType.PERCENT -> round2(currentSubtotal * (rawDisc.coerceIn(0.0, 100.0) / 100.0))
        }
    } else 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bill Discount & Tax Mode") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentSubtotal > 0.0 && estDiscount > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = semantics.incomeContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Estimated savings",
                                style = MaterialTheme.typography.labelMedium,
                                color = semantics.income
                            )
                            Text(
                                text = "-${fmtMoney(currencySymbol, estDiscount)}",
                                style = MaterialTheme.typography.titleSmall.merge(MonoTabularStyle),
                                fontWeight = FontWeight.Bold,
                                color = semantics.income
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = discType == DiscountType.FIXED,
                        onClick = { discType = DiscountType.FIXED },
                        label = { Text("Fixed $currencySymbol") },
                        shape = CircleShape
                    )
                    FilterChip(
                        selected = discType == DiscountType.PERCENT,
                        onClick = { discType = DiscountType.PERCENT },
                        label = { Text("Percent %") },
                        shape = CircleShape
                    )
                }
                if (discType == DiscountType.PERCENT) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf(0, 5, 10, 15, 20).forEach { pct ->
                            val isSel = (discText.toDoubleOrNull() ?: 0.0) == pct.toDouble()
                            FilterChip(
                                selected = isSel,
                                onClick = { discText = if (pct == 0) "" else pct.toString() },
                                label = { Text("$pct%") },
                                shape = CircleShape
                            )
                        }
                    }
                    val pctVal = (discText.toFloatOrNull() ?: 0f).coerceIn(0f, 50f)
                    FluidValueSlider(
                        value = pctVal,
                        onValueChange = { next ->
                            discText = if (next <= 0f) "" else NexusFormatters.formatDecimal0(next.toDouble())
                        },
                        valueRange = 0f..50f,
                        step = 1f,
                        labelFormatter = { "${it.toInt()}%" }
                    )
                }
                NexusTextField(
                    value = discText,
                    onValueChange = { discText = NexusFormatters.sanitizeDecimalInput(it, maxDecimals = 2) },
                    label = "Invoice Discount",
                    infoText = "Discount applied across the entire invoice subtotal, as a fixed amount or percentage.",
                    infoExample = if (discType == DiscountType.PERCENT) "5" else "50.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tax-Inclusive Prices", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Extract GST/tax inside MRP instead of adding on top",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = inclusive, onCheckedChange = { inclusive = it })
                }
                NexusTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = "Invoice Note / Delivery Info",
                    infoText = "Optional note printed at the bottom of the receipt (delivery instructions, warranty, or table remarks).",
                    infoExample = "Deliver to side gate after 6 PM",
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                shape = CircleShape,
                onClick = { onApply(discType, discText.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0, inclusive, noteText) }
            ) {
                Text("Apply")
            }
        }
    )
}

@Composable
fun CustomerPickerDialog(
    customers: List<CustomerEntity>,
    balances: Map<String, Double>,
    currencySymbol: String,
    onSelect: (CustomerEntity?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(customers, query) {
        if (query.isBlank()) customers
        else customers.filter {
            it.name.contains(query, true) ||
                it.phone.contains(query, true) ||
                it.customerCode.contains(query, true) ||
                it.companyName.contains(query, true) ||
                it.identityTitle.contains(query, true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Search name, company, title, or phone",
                    infoTitle = "Find Customer",
                    infoText = "Quickly attach a customer by name, company, internal identity title, code, or phone.",
                    infoExample = "Priya or 98765",
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onSelect(null) },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Walk-in Customer (No Account)") }
                if (filtered.isNotEmpty()) {
                    InsetSectionCard {
                        LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                            itemsIndexed(filtered, key = { _, c -> c.id }) { idx, c ->
                                val due = balances[c.id] ?: 0.0
                                Surface(
                                    onClick = { onSelect(c) },
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        NexusInitialAvatar(
                                            name = c.name,
                                            photoPath = c.photoPath,
                                            size = 36.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (c.identityTitle.isNotBlank()) "${c.name} (${c.identityTitle})" else c.name,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            val subParts = listOfNotNull(
                                                c.companyName.takeIf { it.isNotBlank() },
                                                c.customerCode,
                                                c.phone.ifBlank { "No phone" }
                                            )
                                            Text(
                                                subParts.joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        MoneyAmountText(
                                            amount = due,
                                            currencySymbol = currencySymbol,
                                            kind = if (due > 0.0) MoneyKind.EXPENSE else MoneyKind.INCOME,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                                if (idx < filtered.lastIndex) {
                                    InsetRowDivider(startIndent = 58.dp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

internal fun fmtMoney(symbol: String, value: Double): String =
    NexusFormatters.formatMoney(symbol, value)

internal fun trimPosQty(qty: Double): String =
    WeightUnitHelper.formatQty(qty)

@Composable
fun PromoBreakdownDialog(
    evaluation: PricingEvaluationResult,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pricing Rules Breakdown") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = semantics.incomeContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Total Promo Savings",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = semantics.income
                        )
                        Text(
                            fmtMoney(currencySymbol, evaluation.totalSavings),
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = semantics.income
                        )
                    }
                }
                if (evaluation.appliedRules.isNotEmpty()) {
                    InsetSectionHeader("Applied (${evaluation.appliedRules.size})")
                    InsetSectionCard {
                        evaluation.appliedRules.forEachIndexed { idx, rule ->
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        rule.title + if (rule.stacked) " (Stacked)" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        "-${fmtMoney(currencySymbol, rule.savingsAmount)}",
                                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                                        fontWeight = FontWeight.Bold,
                                        color = semantics.income
                                    )
                                }
                                Text(
                                    "${rule.scopeLabel} · ${rule.detail}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (idx < evaluation.appliedRules.lastIndex) {
                                InsetRowDivider(startIndent = 12.dp)
                            }
                        }
                    }
                }
                if (evaluation.skippedRules.isNotEmpty()) {
                    InsetSectionHeader("Skipped (${evaluation.skippedRules.size})")
                    InsetSectionCard {
                        evaluation.skippedRules.forEachIndexed { idx, skip ->
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(skip.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(skip.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (idx < evaluation.skippedRules.lastIndex) {
                                InsetRowDivider(startIndent = 12.dp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close")
            }
        }
    )
}
