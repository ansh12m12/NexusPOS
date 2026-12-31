package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.automation.UpiLinkBuilder
import com.example.core.config.AutomationSettings
import com.example.core.data.BillSplitCalculator
import com.example.core.data.ComputedLine
import com.example.core.data.PaymentTenderInput
import com.example.core.data.round2
import com.example.core.database.CustomerEntity
import com.example.core.util.NexusFormatters
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormInfoPill
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.components.SplitMeterBar
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle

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
    isSubmitting: Boolean = false,
    onConfirm: (docType: String, payments: List<PaymentTenderInput>, allowCreditOverride: Boolean, redeemPointsCount: Int, extraNote: String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val initialCash = remember(grandTotal) { NexusFormatters.formatDecimal2(grandTotal) }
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
        title = stringResource(if (isInvoice) R.string.checkout_title else R.string.checkout_save_document),
        subtitle = selectedCustomer?.let { "${it.name} · Due ${fmtMoney(currencySymbol, customerBalance)}" } ?: stringResource(R.string.checkout_walk_in),
        onBackClick = ::attemptBack,
        topBarTestTag = "checkout_back_button",
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isInvoice) {
                    val statusBg = when {
                        balanceRemaining > 0.01 -> semantics.expenseContainer
                        balanceRemaining < -0.01 -> MaterialTheme.colorScheme.primaryContainer
                        else -> semantics.incomeContainer
                    }
                    val statusFg = when {
                        balanceRemaining > 0.01 -> semantics.expense
                        balanceRemaining < -0.01 -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> semantics.income
                    }
                    Surface(
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = statusBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        when {
                                            balanceRemaining > 0.01 -> R.string.checkout_remaining_due
                                            balanceRemaining < -0.01 -> R.string.checkout_cash_change
                                            else -> R.string.checkout_exact_matched
                                        }
                                    ),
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
                            SplitMeterBar(
                                incomeValue = totalEntered.coerceAtMost(effectiveTotal),
                                expenseValue = balanceRemaining.coerceAtLeast(0.0),
                                height = 5.dp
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
                            text = stringResource(R.string.checkout_payable),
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
                        text = stringResource(
                            when {
                                isSubmitting -> R.string.checkout_saving
                                isInvoice -> R.string.checkout_complete_sale
                                else -> R.string.checkout_save_document
                            }
                        ),
                        enabled = canSubmit && !isSubmitting,
                        fullWidth = false,
                        height = 52.dp,
                        onClick = {
                            if (isSubmitting) return@NexusPrimaryButton
                            onConfirm(docType, parsedPayments, overrideCredit, validRedeem, appliedSplitNote)
                        },
                        modifier = Modifier.testTag("checkout_confirm_button")
                    )
                }
            }
        }
    ) {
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
                        text = selectedCustomer?.name ?: stringResource(R.string.checkout_walk_in),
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
                            label = { Text(label) },
                            shape = CircleShape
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
                            amounts["CASH"] = NexusFormatters.formatDecimal2(net)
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
                            amounts["CASH"] = NexusFormatters.formatDecimal2(net)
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
                                amounts[m] = NexusFormatters.formatDecimal2(effectiveTotal)
                                if (m == "UPI" && automationSettings.hasValidUpi) {
                                    showUpiQr = true
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp).testTag("quick_tender_${m.lowercase()}")
                        ) { Text("All $m") }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = amounts["CASH"] == NexusFormatters.formatDecimal2(effectiveTotal),
                        onClick = {
                            appliedSplitNote = ""
                            amounts.keys.forEach { amounts[it] = "" }
                            amounts["CASH"] = NexusFormatters.formatDecimal2(effectiveTotal)
                        },
                        label = { Text("Exact Cash") },
                        shape = CircleShape
                    )
                    suggestedCash.forEach { noteAmt ->
                        FilterChip(
                            selected = amounts["CASH"] == NexusFormatters.formatDecimal2(noteAmt),
                            onClick = {
                                appliedSplitNote = ""
                                amounts.keys.forEach { amounts[it] = "" }
                                amounts["CASH"] = NexusFormatters.formatDecimal2(noteAmt)
                            },
                            label = {
                                Text(
                                    "$currencySymbol${if (noteAmt % 1.0 == 0.0) noteAmt.toLong() else NexusFormatters.formatDecimal0(noteAmt)}"
                                )
                            },
                            shape = CircleShape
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
                                amounts["UPI"] = NexusFormatters.formatDecimal2(qrTargetAmount)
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
                        infoExample = NexusFormatters.formatDecimal2(effectiveTotal),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        inputTestTag = "pay_input_${key.lowercase()}",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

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
                    amounts[t.method.uppercase()] = NexusFormatters.formatDecimal2(t.amount)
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
