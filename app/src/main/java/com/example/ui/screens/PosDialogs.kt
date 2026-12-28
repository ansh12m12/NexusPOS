package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.automation.MessageDispatcher
import com.example.core.automation.UpiLinkBuilder
import com.example.core.config.AutomationSettings
import com.example.core.data.BillSplitCalculator
import com.example.core.data.CartLine
import com.example.core.data.ComputedLine
import com.example.core.data.DiscountType
import com.example.core.data.PaymentTenderInput
import com.example.core.data.SaleDetail
import com.example.core.data.round2
import com.example.core.database.CustomerEntity
import com.example.core.database.HeldBillEntity
import com.example.core.database.OrganisationEntity
import com.example.core.hardware.BluetoothThermalPrinterHelper
import com.example.core.hardware.InvoicePdfGenerator
import com.example.core.hardware.PairedPrinterDevice
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormInfoPill
import com.example.ui.components.FormSectionCard
import com.example.ui.components.ThermalReceiptPaperCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.components.UnsavedChangesDialog
import com.example.core.hardware.ThermalReceiptFormatter
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CartLineEditDialog(
    line: CartLine,
    currencySymbol: String,
    onSave: (Double, Double, DiscountType, Double) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var qtyText by remember(line) { mutableStateOf(trimPosQty(line.qty)) }
    var priceText by remember(line) { mutableStateOf(String.format(Locale.US, "%.2f", line.unitPrice)) }
    var discType by remember(line) { mutableStateOf(line.discountType) }
    var discText by remember(line) { mutableStateOf(if (line.discountValue > 0.0) String.format(Locale.US, "%.2f", line.discountValue) else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(line.displayTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (line.maxAvailableStock <= 0.0) {
                        "Stock: ${trimPosQty(line.maxAvailableStock)} ${line.unit} (unstocked — sale allowed) · Tax: ${trimPosQty(line.taxRatePercent)}%"
                    } else {
                        "Available: ${trimPosQty(line.maxAvailableStock)} ${line.unit} · Tax: ${trimPosQty(line.taxRatePercent)}%"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NexusTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = "Quantity (${line.unit})",
                    infoText = "Number of units to bill. Decimals (up to 3 digits) are supported for weight or volume items.",
                    infoExample = "1.5",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = "Unit Selling Price ($currencySymbol)",
                    infoText = "Override the per-unit price for this bill only. Requires Manager/Owner override permission if changed.",
                    infoExample = "95.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = discType == DiscountType.FIXED,
                        onClick = { discType = DiscountType.FIXED },
                        label = { Text("Fixed $currencySymbol") }
                    )
                    FilterChip(
                        selected = discType == DiscountType.PERCENT,
                        onClick = { discType = DiscountType.PERCENT },
                        label = { Text("Percent %") }
                    )
                }
                if (discType == DiscountType.PERCENT) {
                    val pctVal = (discText.toFloatOrNull() ?: 0f).coerceIn(0f, 50f)
                    com.example.ui.components.FluidValueSlider(
                        value = pctVal,
                        onValueChange = { next ->
                            discText = if (next <= 0f) "" else String.format(Locale.US, "%.0f", next)
                        },
                        valueRange = 0f..50f,
                        step = 1f,
                        labelFormatter = { "${it.toInt()}%" }
                    )
                }
                NexusTextField(
                    value = discText,
                    onValueChange = { discText = it },
                    label = "Item Discount (${if (discType == DiscountType.PERCENT) "%" else currencySymbol})",
                    infoText = "Discount applied only to this line item, as either a flat amount or percentage.",
                    infoExample = if (discType == DiscountType.PERCENT) "10" else "20.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                onClick = {
                    val q = qtyText.toDoubleOrNull() ?: line.qty
                    val p = priceText.toDoubleOrNull() ?: line.unitPrice
                    val d = discText.toDoubleOrNull() ?: 0.0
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
    onApply: (DiscountType, Double, Boolean, String) -> Unit,
    onDismiss: () -> Unit
) {
    var discType by remember { mutableStateOf(currentType) }
    var discText by remember { mutableStateOf(if (currentValue > 0.0) String.format(Locale.US, "%.2f", currentValue) else "") }
    var inclusive by remember { mutableStateOf(taxInclusive) }
    var noteText by remember { mutableStateOf(notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bill Discount & Tax Mode") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = discType == DiscountType.FIXED,
                        onClick = { discType = DiscountType.FIXED },
                        label = { Text("Fixed $currencySymbol") }
                    )
                    FilterChip(
                        selected = discType == DiscountType.PERCENT,
                        onClick = { discType = DiscountType.PERCENT },
                        label = { Text("Percent %") }
                    )
                }
                if (discType == DiscountType.PERCENT) {
                    val pctVal = (discText.toFloatOrNull() ?: 0f).coerceIn(0f, 50f)
                    com.example.ui.components.FluidValueSlider(
                        value = pctVal,
                        onValueChange = { next ->
                            discText = if (next <= 0f) "" else String.format(Locale.US, "%.0f", next)
                        },
                        valueRange = 0f..50f,
                        step = 1f,
                        labelFormatter = { "${it.toInt()}%" }
                    )
                }
                NexusTextField(
                    value = discText,
                    onValueChange = { discText = it },
                    label = "Invoice Discount",
                    infoText = "Discount applied across the entire invoice subtotal, as a fixed amount or percentage.",
                    infoExample = if (discType == DiscountType.PERCENT) "5" else "50.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tax-Inclusive Prices", style = MaterialTheme.typography.bodyMedium)
                        Text("Extract GST/tax inside MRP instead of adding on top", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Button(onClick = { onApply(discType, discText.toDoubleOrNull() ?: 0.0, inclusive, noteText) }) {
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
            it.name.contains(query, true) || it.phone.contains(query, true) || it.customerCode.contains(query, true)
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
                    label = "Search name, phone, or code",
                    infoTitle = "Find Customer",
                    infoText = "Quickly attach a customer to earn loyalty points, apply their default discount, or bill on Credit (Khata).",
                    infoExample = "Priya or 98765",
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onSelect(null) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Walk-in Customer (No Account)") }
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.id }) { c ->
                        val due = balances[c.id] ?: 0.0
                        Surface(
                            onClick = { onSelect(c) },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                com.example.ui.components.NexusInitialAvatar(
                                    name = c.name,
                                    photoPath = c.photoPath,
                                    size = 36.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${c.customerCode} · ${c.phone.ifBlank { "No phone" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = "Due ${fmtMoney(currencySymbol, due)}",
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                    color = if (due > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun CheckoutPaymentDialog(
    grandTotal: Double,
    selectedCustomer: CustomerEntity?,
    customerBalance: Double,
    canOverrideCreditLimit: Boolean,
    allowDocumentModeSwitch: Boolean = true,
    currencySymbol: String,
    availablePoints: Int = 0,
    minRedeemPoints: Int = 10,
    maxRedeemablePoints: Int = 0,
    pointValue: Double = 1.0,
    automationSettings: AutomationSettings = AutomationSettings(),
    orgName: String = "",
    currencyCode: String = "INR",
    cartLines: List<ComputedLine> = emptyList(),
    onOpenUpiSettings: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit = {},
    onConfirmWithNote: ((docType: String, payments: List<PaymentTenderInput>, allowCreditOverride: Boolean, redeemPointsCount: Int, extraNote: String) -> Unit)? = null,
    onConfirm: (docType: String, payments: List<PaymentTenderInput>, allowCreditOverride: Boolean, redeemPointsCount: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val initialCash = remember(grandTotal) { String.format(Locale.US, "%.2f", grandTotal) }
    var docType by remember { mutableStateOf("INVOICE") }
    var redeemPointsText by remember { mutableStateOf("") }
    val requestedRedeem = (redeemPointsText.toIntOrNull() ?: 0).coerceIn(0, maxRedeemablePoints)
    val validRedeem = if (requestedRedeem >= minRedeemPoints) requestedRedeem else 0
    val loyaltyDiscount = round2(validRedeem * pointValue)
    val effectiveTotal = round2((grandTotal - loyaltyDiscount).coerceAtLeast(0.0))

    val amounts = remember(grandTotal) {
        mutableStateMapOf(
            "CASH" to initialCash,
            "UPI" to "",
            "CARD" to "",
            "BANK" to "",
            "CREDIT" to ""
        )
    }
    var overrideCredit by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showSplitSheet by remember { mutableStateOf(false) }
    var showUpiQr by remember { mutableStateOf(false) }
    var appliedSplitNote by remember { mutableStateOf("") }

    val parsedPayments = amounts.entries.mapNotNull { (method, raw) ->
        val amt = raw.toDoubleOrNull() ?: 0.0
        if (amt > 0.0001) PaymentTenderInput(method = method, amount = round2(amt)) else null
    }
    val totalEntered = round2(parsedPayments.sumOf { it.amount })
    val balanceRemaining = round2(effectiveTotal - totalEntered)
    val creditAmt = parsedPayments.filter { it.method == "CREDIT" }.sumOf { it.amount }
    val projectedCreditDue = round2(customerBalance + creditAmt)
    val exceedsLimit = selectedCustomer != null && selectedCustomer.creditLimit > 0.0 && creditAmt > 0.0 && projectedCreditDue > selectedCustomer.creditLimit
    val creditNeedsCustomer = creditAmt > 0.0 && selectedCustomer == null

    val isInvoice = docType == "INVOICE"
    val canSubmit = if (!isInvoice) true else {
        totalEntered + 0.01 >= effectiveTotal &&
            !creditNeedsCustomer &&
            (!exceedsLimit || (overrideCredit && canOverrideCreditLimit))
    }

    val isDirty = docType != "INVOICE" ||
        redeemPointsText.isNotBlank() ||
        overrideCredit ||
        amounts["CASH"] != initialCash ||
        listOf("UPI", "CARD", "BANK", "CREDIT").any { amounts[it].orEmpty().isNotBlank() }

    fun attemptBack() {
        if (isDirty) showDiscardConfirm = true else onDismiss()
    }

    FullPageFormScaffold(
        title = if (isInvoice) "Checkout & Payment" else "Save Document",
        subtitle = selectedCustomer?.let { "${it.name} · Due ${fmtMoney(currencySymbol, customerBalance)}" } ?: "Walk-in Customer",
        onBackClick = ::attemptBack,
        topBarTestTag = "checkout_back_button",
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isInvoice) {
                    val statusBg = when {
                        balanceRemaining > 0.01 -> MaterialTheme.colorScheme.errorContainer
                        balanceRemaining < -0.01 -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    }
                    val statusFg = when {
                        balanceRemaining > 0.01 -> MaterialTheme.colorScheme.onErrorContainer
                        balanceRemaining < -0.01 -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = statusBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    balanceRemaining > 0.01 -> "Remaining Due"
                                    balanceRemaining < -0.01 -> "Cash Change to Return"
                                    else -> "Exact Amount Matched"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = statusFg
                            )
                            Text(
                                text = fmtMoney(currencySymbol, kotlin.math.abs(balanceRemaining)),
                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = statusFg
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Payable",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = fmtMoney(currencySymbol, effectiveTotal),
                            style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    NexusPrimaryButton(
                        text = if (isInvoice) "Complete Sale" else "Save Document",
                        enabled = canSubmit,
                        fullWidth = false,
                        height = 52.dp,
                        onClick = {
                            if (onConfirmWithNote != null) {
                                onConfirmWithNote(docType, parsedPayments, overrideCredit, validRedeem, appliedSplitNote)
                            } else {
                                onConfirm(docType, parsedPayments, overrideCredit, validRedeem)
                            }
                        },
                        modifier = Modifier.testTag("checkout_confirm_button")
                    )
                }
            }
        }
    ) {
        // Section 1: Order & Customer Summary
        FormSectionCard(
            icon = Icons.Rounded.ReceiptLong,
            title = "Order & Customer Summary",
            subtitle = "Choose document type and confirm total payable",
            headerTrailing = {
                FormInfoPill(
                    label = "Total",
                    value = fmtMoney(currencySymbol, effectiveTotal)
                )
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedCustomer?.name ?: "Walk-in Customer",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (selectedCustomer != null) {
                            "${selectedCustomer.customerCode} · Current Due ${fmtMoney(currencySymbol, customerBalance)}"
                        } else "Attach a customer to bill on Khata credit or redeem points.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (loyaltyDiscount > 0.0) {
                    FormInfoPill(
                        label = "Loyalty",
                        value = "-${fmtMoney(currencySymbol, loyaltyDiscount)}",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            if (allowDocumentModeSwitch) {
                Text("Document Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf("INVOICE" to "Invoice", "QUOTATION" to "Quotation", "SALES_ORDER" to "Sales Order").forEach { (id, label) ->
                        FilterChip(
                            selected = docType == id,
                            onClick = { docType = id },
                            label = { Text(label) }
                        )
                    }
                }
            }
            if (!isInvoice) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Quotations and Sales Orders do not deduct stock or charge credit until converted into an Invoice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (isInvoice) {
            // Section 2: Loyalty Redemption (conditional)
            if (selectedCustomer != null && maxRedeemablePoints >= minRedeemPoints) {
                FormSectionCard(
                    icon = Icons.Rounded.CardGiftcard,
                    title = "Loyalty Redemption",
                    subtitle = "$availablePoints pts available · max $maxRedeemablePoints redeemable",
                    accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                    accentContent = MaterialTheme.colorScheme.onSecondaryContainer,
                    headerTrailing = {
                        TextButton(onClick = {
                            redeemPointsText = maxRedeemablePoints.toString()
                            val disc = round2(maxRedeemablePoints * pointValue)
                            val net = round2((grandTotal - disc).coerceAtLeast(0.0))
                            amounts.keys.forEach { amounts[it] = "" }
                            amounts["CASH"] = String.format(Locale.US, "%.2f", net)
                        }) { Text("Redeem Max", fontWeight = FontWeight.SemiBold) }
                    }
                ) {
                    NexusTextField(
                        value = redeemPointsText,
                        onValueChange = { raw ->
                            redeemPointsText = raw.filter { it.isDigit() }
                            val pts = (redeemPointsText.toIntOrNull() ?: 0).coerceIn(0, maxRedeemablePoints)
                            val vPts = if (pts >= minRedeemPoints) pts else 0
                            val net = round2((grandTotal - round2(vPts * pointValue)).coerceAtLeast(0.0))
                            amounts.keys.forEach { amounts[it] = "" }
                            amounts["CASH"] = String.format(Locale.US, "%.2f", net)
                        },
                        label = "Points to redeem (disc: ${fmtMoney(currencySymbol, loyaltyDiscount)})",
                        infoTitle = "Redeem Loyalty Points",
                        infoText = "Enter how many points to convert into an instant bill discount. Minimum $minRedeemPoints pts, maximum $maxRedeemablePoints pts for this bill.",
                        infoExample = "$maxRedeemablePoints",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Section 3: Quick Tenders & Split Payments
            val upiEntered = amounts["UPI"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val qrTargetAmount = if (upiEntered > 0.0) upiEntered else effectiveTotal
            val suggestedCash = remember(effectiveTotal) { BillSplitCalculator.suggestCashTenders(effectiveTotal) }
            val liveUpiLink = remember(automationSettings, qrTargetAmount, currencyCode, orgName) {
                if (automationSettings.hasValidUpi && qrTargetAmount > 0.0) {
                    UpiLinkBuilder.buildPayUri(
                        vpa = automationSettings.upiVpa,
                        payeeName = automationSettings.upiPayeeName.ifBlank { orgName },
                        amount = qrTargetAmount,
                        currencyCode = currencyCode,
                        note = "POS Bill"
                    )
                } else ""
            }

            FormSectionCard(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = "Quick Tenders & Split Payments",
                subtitle = if (appliedSplitNote.isNotBlank()) "Split applied · ready to complete" else "Pay with one tap or combine multiple payment modes",
                headerTrailing = {
                    OutlinedButton(
                        onClick = { showSplitSheet = true },
                        modifier = Modifier.height(48.dp).testTag("checkout_split_bill_button")
                    ) {
                        Icon(Icons.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Split")
                    }
                }
            ) {
                if (appliedSplitNote.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = appliedSplitNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf("CASH", "UPI", "CARD", "CREDIT").forEach { m ->
                        OutlinedButton(
                            onClick = {
                                appliedSplitNote = ""
                                amounts.keys.forEach { amounts[it] = "" }
                                amounts[m] = String.format(Locale.US, "%.2f", effectiveTotal)
                                if (m == "UPI" && automationSettings.hasValidUpi) {
                                    showUpiQr = true
                                }
                            },
                            modifier = Modifier.height(48.dp).testTag("quick_tender_${m.lowercase()}")
                        ) { Text("All $m") }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = amounts["CASH"] == String.format(Locale.US, "%.2f", effectiveTotal),
                        onClick = {
                            appliedSplitNote = ""
                            amounts.keys.forEach { amounts[it] = "" }
                            amounts["CASH"] = String.format(Locale.US, "%.2f", effectiveTotal)
                        },
                        label = { Text("Exact Cash") }
                    )
                    suggestedCash.forEach { noteAmt ->
                        FilterChip(
                            selected = amounts["CASH"] == String.format(Locale.US, "%.2f", noteAmt),
                            onClick = {
                                appliedSplitNote = ""
                                amounts.keys.forEach { amounts[it] = "" }
                                amounts["CASH"] = String.format(Locale.US, "%.2f", noteAmt)
                            },
                            label = { Text("$currencySymbol${if (noteAmt % 1.0 == 0.0) noteAmt.toLong() else String.format(Locale.US, "%.0f", noteAmt)}") }
                        )
                    }
                }

                if (automationSettings.hasValidUpi && liveUpiLink.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "UPI QR (${fmtMoney(currencySymbol, qrTargetAmount)})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = { showUpiQr = !showUpiQr },
                            modifier = Modifier.testTag("checkout_toggle_upi_qr")
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (showUpiQr || upiEntered > 0.0) "Hide QR" else "Show QR")
                        }
                    }
                    if (showUpiQr || upiEntered > 0.0) {
                        LiveUpiQrCard(
                            upiLink = liveUpiLink,
                            vpa = automationSettings.upiVpa,
                            amountLabel = fmtMoney(currencySymbol, qrTargetAmount),
                            onShowMessage = onShowMessage,
                            onMarkPaid = {
                                amounts["UPI"] = String.format(Locale.US, "%.2f", qrTargetAmount)
                                if (qrTargetAmount >= effectiveTotal) {
                                    listOf("CASH", "CARD", "BANK", "CREDIT").forEach { amounts[it] = "" }
                                }
                                showUpiQr = false
                            }
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Add your Store UPI ID in Settings to generate live QR codes and open payment apps.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (onOpenUpiSettings != null) {
                                OutlinedButton(
                                    onClick = onOpenUpiSettings,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("checkout_configure_upi_button")
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add UPI")
                                }
                            }
                        }
                    }
                }

                listOf(
                    "CASH" to "Cash",
                    "UPI" to "UPI",
                    "CARD" to "Card",
                    "BANK" to "Bank Transfer",
                    "CREDIT" to "Customer Credit"
                ).forEach { (key, label) ->
                    NexusTextField(
                        value = amounts[key].orEmpty(),
                        onValueChange = { amounts[key] = it },
                        label = "$label ($currencySymbol)",
                        infoTitle = "$label Payment",
                        infoText = when (key) {
                            "CASH" -> "Physical cash handed over by the customer. Enter more than the total to see exact change to return."
                            "CREDIT" -> "Unpaid amount posted to the selected customer's Khata credit ledger."
                            else -> "Amount collected via $label. Combine multiple fields to split a bill across payment methods."
                        },
                        infoExample = String.format(Locale.US, "%.2f", effectiveTotal),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        inputTestTag = "pay_input_${key.lowercase()}",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Section 4: Credit Limit Guard (conditional)
            if (creditNeedsCustomer) {
                FormSectionCard(
                    icon = Icons.Rounded.WarningAmber,
                    title = "Credit Limit Guard",
                    subtitle = "Customer required for credit billing",
                    accentContainer = MaterialTheme.colorScheme.errorContainer,
                    accentContent = MaterialTheme.colorScheme.onErrorContainer
                ) {
                    DuplicateWarningBadge(
                        message = "Attach a customer before billing any amount on Khata credit.",
                        isError = true
                    )
                }
            } else if (exceedsLimit) {
                FormSectionCard(
                    icon = Icons.Rounded.WarningAmber,
                    title = "Credit Limit Guard",
                    subtitle = "Projected balance exceeds configured Khata limit",
                    accentContainer = MaterialTheme.colorScheme.errorContainer,
                    accentContent = MaterialTheme.colorScheme.onErrorContainer
                ) {
                    DuplicateWarningBadge(
                        message = "Limit ${fmtMoney(currencySymbol, selectedCustomer!!.creditLimit)} · Projected ${fmtMoney(currencySymbol, projectedCreditDue)}",
                        isError = true
                    )
                    if (canOverrideCreditLimit) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = overrideCredit, onCheckedChange = { overrideCredit = it })
                            Text(
                                "Approve credit limit override (Manager / Owner)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        Text(
                            "Ask a Manager or Owner to approve this credit limit override.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showSplitSheet) {
        BillSplitSheet(
            totalAmount = effectiveTotal,
            cartLines = cartLines,
            currencySymbol = currencySymbol,
            currencyCode = currencyCode,
            orgName = orgName,
            automationSettings = automationSettings,
            hasCustomerSelected = selectedCustomer != null,
            onApplySplit = { tenders, summaryNote ->
                amounts.keys.forEach { amounts[it] = "" }
                tenders.forEach { t ->
                    amounts[t.method.uppercase()] = String.format(Locale.US, "%.2f", t.amount)
                }
                appliedSplitNote = summaryNote
                showSplitSheet = false
            },
            onDismiss = { showSplitSheet = false }
        )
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
fun HeldBillsDialog(
    bills: List<HeldBillEntity>,
    onResume: (HeldBillEntity) -> Unit,
    onDiscard: (HeldBillEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Held Bills (${bills.size})") },
        text = {
            if (bills.isEmpty()) {
                Text("No held bills on this device.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(bills, key = { it.id }) { b ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(b.label, style = MaterialTheme.typography.titleSmall)
                                    Text("${b.customerName} · ${fmt.format(Date(b.createdAtMs))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onResume(b) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = "Resume bill", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDiscard(b) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Discard bill", tint = MaterialTheme.colorScheme.error)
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

@Composable
fun ReceiptPreviewAndPrintDialog(
    org: OrganisationEntity,
    detail: SaleDetail,
    changeDue: Double,
    currencySymbol: String,
    customerPhone: String = "",
    defaultCountryCode: String = "91",
    upiVpa: String = "",
    footerNote: String = "",
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var widthChars by remember { mutableStateOf(32) } // 32 = 58mm, 48 = 80mm
    var pairedDevices by remember { mutableStateOf<List<PairedPrinterDevice>>(emptyList()) }
    var showPrinterList by remember { mutableStateOf(false) }

    val receiptText = remember(org, detail, currencySymbol, widthChars, footerNote) {
        val base = ThermalReceiptFormatter.formatText(org, detail, currencySymbol, widthChars)
        if (footerNote.isNotBlank()) "$base\n${footerNote.trim()}" else base
    }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        InvoicePdfGenerator.writeInvoicePdf(out, org, detail, currencySymbol)
                    } ?: error("Could not open destination file.")
                }.onSuccess {
                    onShowMessage("Saved PDF invoice ${detail.sale.invoiceNo}")
                }.onFailure {
                    onShowMessage("PDF export failed: ${it.message}")
                }
            }
        }
    }

    val btPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            BluetoothThermalPrinterHelper.listPairedDevices(context)
                .onSuccess { list ->
                    pairedDevices = list
                    showPrinterList = true
                    if (list.isEmpty()) onShowMessage("No paired Bluetooth printers found. Pair one in Android Settings first.")
                }
                .onFailure { onShowMessage(it.message ?: "Bluetooth error.") }
        } else {
            onShowMessage("Bluetooth permission denied. You can still save PDF or share receipt text.")
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Receipt · ${detail.sale.invoiceNo}", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = widthChars == 32, onClick = { widthChars = 32 }, label = { Text("58mm") })
                        FilterChip(selected = widthChars == 48, onClick = { widthChars = 48 }, label = { Text("80mm") })
                    }
                }

                if (changeDue > 0.009) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Change due to customer: ${fmtMoney(currencySymbol, changeDue)}",
                            style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                val qrData = remember(org.businessName, org.currencyCode, detail.sale, upiVpa) {
                    val pendingAmt = if (detail.sale.creditTotal > 0.009) detail.sale.creditTotal else detail.sale.grandTotal
                    val upiUri = if (upiVpa.isNotBlank() && detail.sale.creditTotal > 0.009) {
                        UpiLinkBuilder.buildPayUri(
                            vpa = upiVpa,
                            payeeName = org.businessName,
                            amount = pendingAmt,
                            currencyCode = org.currencyCode,
                            note = detail.sale.invoiceNo
                        )
                    } else ""
                    if (upiUri.isNotBlank()) {
                        upiUri to "Scan to pay ${fmtMoney(currencySymbol, pendingAmt)} via UPI"
                    } else {
                        "NPOS|INV:${detail.sale.invoiceNo}|TOTAL:${"%.2f".format(detail.sale.grandTotal)}|STORE:${org.businessName.take(24)}" to
                            "Invoice ref: ${detail.sale.invoiceNo}"
                    }
                }

                ThermalReceiptPaperCard(
                    receiptText = receiptText,
                    badgeText = if (widthChars == 32) "58mm Thermal" else "80mm Thermal",
                    title = org.businessName.uppercase(),
                    subtitle = detail.sale.invoiceNo,
                    qrPayload = qrData.first,
                    qrCaption = qrData.second,
                    testTag = "receipt_paper_preview"
                )

                if (qrData.first.startsWith("upi://pay?")) {
                    val ctx = LocalContext.current
                    OutlinedButton(
                        onClick = {
                            UpiLinkBuilder.openPaymentApp(ctx, qrData.first)
                                .onFailure { onShowMessage(it.message ?: "No UPI payment app found on this device.") }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("receipt_open_upi_app_button")
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open UPI Payment App")
                    }
                }

                if (showPrinterList && pairedDevices.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Select Paired Thermal Printer:", style = MaterialTheme.typography.labelLarge)
                    pairedDevices.forEach { dev ->
                        Surface(
                            onClick = {
                                scope.launch {
                                    val bytes = ThermalReceiptFormatter.buildEscPosBytes(org, detail, currencySymbol, widthChars)
                                    BluetoothThermalPrinterHelper.printRaw(context, dev.address, bytes)
                                        .onSuccess { onShowMessage("Sent to ${dev.name}") }
                                        .onFailure { onShowMessage(it.message ?: "Print failed") }
                                }
                            },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(dev.name, style = MaterialTheme.typography.bodyMedium)
                                    Text(dev.address, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { pdfLauncher.launch("${detail.sale.invoiceNo}.pdf") },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            if (customerPhone.isNotBlank()) {
                                val opened = MessageDispatcher.openWhatsApp(
                                    context = context,
                                    phone = customerPhone,
                                    defaultCountryCode = defaultCountryCode,
                                    message = receiptText
                                )
                                if (!opened) {
                                    onShowMessage("WhatsApp not available — opening share sheet")
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Invoice ${detail.sale.invoiceNo}")
                                        putExtra(Intent.EXTRA_TEXT, receiptText)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share Receipt"))
                                }
                            } else {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Invoice ${detail.sale.invoiceNo}")
                                    putExtra(Intent.EXTRA_TEXT, receiptText)
                                }
                                context.startActivity(Intent.createChooser(send, "Send via WhatsApp"))
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("receipt_whatsapp_button")
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Invoice ${detail.sale.invoiceNo}")
                                putExtra(Intent.EXTRA_TEXT, receiptText)
                            }
                            context.startActivity(Intent.createChooser(send, "Share Receipt"))
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", maxLines = 1)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !BluetoothThermalPrinterHelper.hasConnectPermission(context)) {
                                btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                BluetoothThermalPrinterHelper.listPairedDevices(context)
                                    .onSuccess { list ->
                                        pairedDevices = list
                                        showPrinterList = true
                                        if (list.isEmpty()) onShowMessage("No paired Bluetooth printers found.")
                                    }
                                    .onFailure { onShowMessage(it.message ?: "Bluetooth unavailable") }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("BT Print")
                    }
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
            }
        }
    }
}

@Composable
fun ReturnSaleDialog(
    detail: SaleDetail,
    currencySymbol: String,
    onConfirm: (Map<String, Double>, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val qtyMap = remember(detail) {
        mutableStateMapOf<String, String>().apply {
            detail.items.forEach {
                val rem = (it.qty - it.returnedQty).coerceAtLeast(0.0)
                put(it.id, if (rem > 0.0) trimPosQty(rem) else "0")
            }
        }
    }
    var refundMethod by remember {
        mutableStateOf(if (detail.sale.creditTotal > 0.0 && detail.sale.customerId.isNotBlank()) "CREDIT_LEDGER" else "CASH")
    }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Return / Void ${detail.sale.invoiceNo}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stock is restored via append-only SALE_RETURN movements.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                detail.items.forEach { item ->
                    val rem = (item.qty - item.returnedQty).coerceAtLeast(0.0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val title = if (item.variantName.isNotBlank()) "${item.productName} (${item.variantName})" else item.productName
                            Text(title, style = MaterialTheme.typography.bodyMedium)
                            Text("Sold ${trimPosQty(item.qty)} ${item.unit} · Rem ${trimPosQty(rem)} · ${fmtMoney(currencySymbol, item.unitPriceSnapshot)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        NexusTextField(
                            value = qtyMap[item.id].orEmpty(),
                            onValueChange = { qtyMap[item.id] = it },
                            label = "Ret",
                            infoTitle = "Return Quantity",
                            infoText = "Units being returned for this line item (cannot exceed remaining returnable quantity: ${trimPosQty(rem)}).",
                            infoExample = "1",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            showClearButton = false,
                            enabled = rem > 0.0,
                            modifier = Modifier.width(120.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    val methods = buildList {
                        add("CASH" to "Cash")
                        add("UPI" to "UPI")
                        add("CARD" to "Card")
                        if (detail.sale.customerId.isNotBlank()) add("CREDIT_LEDGER" to "Credit Ledger")
                    }
                    methods.forEach { (id, label) ->
                        FilterChip(selected = refundMethod == id, onClick = { refundMethod = id }, label = { Text(label) })
                    }
                }
                NexusTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Reason (required for audit log)",
                    infoTitle = "Return Reason",
                    infoText = "Brief mandatory reason saved permanently in the audit log and stock return ledger.",
                    infoExample = "Damaged packaging",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = qtyMap.mapValues { it.value.toDoubleOrNull() ?: 0.0 }
                    onConfirm(parsed, refundMethod, reason)
                },
                enabled = reason.trim().length >= 3
            ) { Text("Confirm Return") }
        }
    )
}

internal fun fmtMoney(symbol: String, value: Double): String =
    "$symbol${String.format(Locale.getDefault(), "%.2f", value)}"

internal fun trimPosQty(qty: Double): String =
    com.example.core.data.WeightUnitHelper.formatQty(qty)

@Composable
fun PromoBreakdownDialog(
    evaluation: com.example.core.domain.PricingEvaluationResult,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    val semantics = com.example.ui.theme.LocalNexusSemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pricing Rules Breakdown") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantics.success.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total Promo Savings", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = semantics.success)
                        Text(
                            fmtMoney(currencySymbol, evaluation.totalSavings),
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = semantics.success
                        )
                    }
                }
                if (evaluation.appliedRules.isNotEmpty()) {
                    Text("Applied (${evaluation.appliedRules.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    evaluation.appliedRules.forEach { rule ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, semantics.success.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                                        color = semantics.success
                                    )
                                }
                                Text("${rule.scopeLabel} · ${rule.detail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (evaluation.skippedRules.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Skipped (${evaluation.skippedRules.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    evaluation.skippedRules.forEach { skip ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(skip.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(skip.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

