package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.data.WeightUnitHelper
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.ui.components.NexusStatusTag
import com.example.ui.components.NexusTagTone
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.TabularNumberStyle
import java.util.Locale

private val quickAmountPresets = listOf(20.0, 50.0, 100.0, 200.0, 500.0)

/**
 * Fast 1-tap variant picker sheet/dialog. Never disables zero or negative stock variants —
 * unrecorded stock can always be sold and reconciled later in Stock.
 */
@Composable
fun VariantPickerDialog(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    cartQtyByVariantId: Map<String, Double>,
    currencySymbol: String,
    onSelectVariant: (ProductVariantEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantics.borderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("variant_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Style,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Pick a variant to add instantly",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close variant picker")
                    }
                }

                variants.forEach { v ->
                    val inCart = cartQtyByVariantId[v.id] ?: 0.0
                    val unitShort = WeightUnitHelper.shortUnitLabel(v.unit.ifBlank { product.unit })
                    val tone = when {
                        v.stockQty < 0.0 -> NexusTagTone.WARNING
                        v.stockQty == 0.0 -> NexusTagTone.ERROR
                        v.stockQty <= v.minStock -> NexusTagTone.WARNING
                        else -> NexusTagTone.SUCCESS
                    }
                    val stockLabel = when {
                        v.stockQty < 0.0 -> "${WeightUnitHelper.formatQtyWithUnit(v.stockQty, unitShort)} · Unstocked"
                        v.stockQty == 0.0 -> "0 · Sellable"
                        else -> WeightUnitHelper.formatQtyWithUnit(v.stockQty, unitShort)
                    }

                    Surface(
                        onClick = { onSelectVariant(v) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (inCart > 0.0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (inCart > 0.0) 1.5.dp else 1.dp,
                            color = if (inCart > 0.0) MaterialTheme.colorScheme.primary else semantics.borderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("variant_option_${v.sku.ifBlank { v.variantName }.lowercase().replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = v.variantName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NexusStatusTag(label = stockLabel, tone = tone)
                                    if (inCart > 0.0) {
                                        Text(
                                            text = "${WeightUnitHelper.formatQty(inCart)} in bill",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = fmtMoney(currencySymbol, v.sellingPrice),
                                style = MaterialTheme.typography.titleMedium.merge(MonoTabularStyle),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fast weight / volume entry modal for decimal-stocked items.
 * Supports both direct weight presets (100g, 250g, 500g, 1kg, 2kg, 5kg)
 * and reverse price-to-weight entry (e.g. "₹100 worth").
 */
@Composable
fun WeightEntryDialog(
    title: String,
    unit: String,
    unitPrice: Double,
    availableStock: Double,
    currencySymbol: String,
    onAddQty: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val unitShort = WeightUnitHelper.shortUnitLabel(unit)
    val presets = remember(unit) { WeightUnitHelper.weightPresetsForUnit(unit) }

    var byAmountMode by remember { mutableStateOf(false) }
    var weightInput by remember { mutableStateOf(if (presets.isNotEmpty()) WeightUnitHelper.formatQty(presets.firstOrNull { it.qtyInProductUnit == 0.5 || it.qtyInProductUnit == 500.0 }?.qtyInProductUnit ?: presets.first().qtyInProductUnit) else "1") }
    var amountInput by remember { mutableStateOf("100") }

    val resolvedQty = remember(byAmountMode, weightInput, amountInput, unitPrice) {
        if (byAmountMode) {
            WeightUnitHelper.qtyFromAmount(amountInput.toDoubleOrNull() ?: 0.0, unitPrice)
        } else {
            WeightUnitHelper.round3(weightInput.toDoubleOrNull() ?: 0.0)
        }
    }
    val resolvedTotal = remember(resolvedQty, unitPrice, byAmountMode, amountInput) {
        if (byAmountMode) (amountInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        else WeightUnitHelper.priceForQty(resolvedQty, unitPrice)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantics.borderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("weight_entry_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Scale,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${fmtMoney(currencySymbol, unitPrice)} / $unitShort · Stock ${WeightUnitHelper.formatQtyWithUnit(availableStock, unitShort)}",
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close weight entry")
                    }
                }

                // Live big total readout card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, semantics.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Selected Weight",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (resolvedQty > 0.0) WeightUnitHelper.friendlyWeightDisplay(resolvedQty, unit) else "0 $unitShort",
                                style = MaterialTheme.typography.titleLarge.merge(MonoTabularStyle),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Line Total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = fmtMoney(currencySymbol, resolvedTotal),
                                style = MaterialTheme.typography.headlineSmall.merge(MonoTabularStyle),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Mode switch: By Weight vs By Amount
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !byAmountMode,
                        onClick = { byAmountMode = false },
                        label = { Text("By Weight ($unitShort)") },
                        modifier = Modifier.testTag("weight_mode_qty_chip")
                    )
                    FilterChip(
                        selected = byAmountMode,
                        onClick = { byAmountMode = true },
                        label = { Text("By Amount ($currencySymbol)") },
                        modifier = Modifier.testTag("weight_mode_amount_chip")
                    )
                }

                if (!byAmountMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            val active = (weightInput.toDoubleOrNull() ?: -1.0) == preset.qtyInProductUnit
                            FilterChip(
                                selected = active,
                                onClick = { weightInput = WeightUnitHelper.formatQty(preset.qtyInProductUnit) },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("weight_preset_${preset.label.lowercase()}")
                            )
                        }
                    }
                    NexusTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        label = "Custom weight ($unitShort)",
                        infoText = "Supports up to 3 decimal places, e.g. 0.35 for 350g.",
                        infoExample = "0.5",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        inputTestTag = "weight_custom_qty_input",
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickAmountPresets.forEach { amt ->
                            val active = (amountInput.toDoubleOrNull() ?: -1.0) == amt
                            FilterChip(
                                selected = active,
                                onClick = { amountInput = amt.toInt().toString() },
                                label = { Text("$currencySymbol${amt.toInt()}") },
                                modifier = Modifier.testTag("weight_amount_${amt.toInt()}")
                            )
                        }
                    }
                    NexusTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = "Customer budget ($currencySymbol)",
                        infoText = "Auto-calculates exact $unitShort weight from the amount the customer wants to spend.",
                        infoExample = "100",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        inputTestTag = "weight_custom_amount_input",
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (availableStock <= 0.0 || availableStock - resolvedQty < 0.0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantics.warning.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = semantics.warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Stock will go negative — sale is allowed & flagged for Stock reconciliation.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Button(
                    onClick = { if (resolvedQty > 0.0) onAddQty(resolvedQty) },
                    enabled = resolvedQty > 0.0,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("weight_add_to_bill_button")
                ) {
                    Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Add ${WeightUnitHelper.friendlyWeightDisplay(resolvedQty, unit)} · ${fmtMoney(currencySymbol, resolvedTotal)}",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
