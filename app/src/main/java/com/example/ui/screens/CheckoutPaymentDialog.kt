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
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.components.PosSmartCustomerSelector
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
    initialPaymentMethod: String = "CASH",
    customers: List<CustomerEntity> = emptyList(),
    customerBalances: Map<String, Double> = emptyMap(),
    onSelectCustomer: ((CustomerEntity?) -> Unit)? = null,
    onQuickCreateCustomer: ((String) -> Unit)? = null,
    onConfirm: (docType: String, payments: List<PaymentTenderInput>, allowCreditOverride: Boolean, redeemPointsCount: Int, extraNote: String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val normalizedInitialMethod = remember(initialPaymentMethod) {
        val m = initialPaymentMethod.uppercase()
        if (m in setOf("CASH", "UPI", "CARD", "BANK", "CREDIT")) m else "CASH"
    }
    var activeSingleMethod by remember(normalizedInitialMethod) { mutableStateOf<String?>(normalizedInitialMethod) }
    val initialAmount = remember(grandTotal) { NexusFormatters.formatDecimal2(grandTotal) }
    var docType by remember { mutableStateOf("INVOICE") }
    var redeemPointsText by remember { mutableStateOf("") }
    val requestedRedeem = (redeemPointsText.toIntOrNull() ?: 0).coerceIn(0, maxRedeemablePoints)
    val validRedeem = if (requestedRedeem >= minRedeemPoints) requestedRedeem else 0
    val loyaltyDiscount = round2(validRedeem * pointValue)
    val effectiveTotal = round2((grandTotal - loyaltyDiscount).coerceAtLeast(0.0))

    val amounts = remember {
        mutableStateMapOf(
            "CASH" to if (normalizedInitialMethod == "CASH") initialAmount else "",
            "UPI" to if (normalizedInitialMethod == "UPI") initialAmount else "",
            "CARD" to if (normalizedInitialMethod == "CARD") initialAmount else "",
            "BANK" to if (normalizedInitialMethod == "BANK") initialAmount else "",
            "CREDIT" to if (normalizedInitialMethod == "CREDIT") initialAmount else ""
        )
    }
    LaunchedEffect(effectiveTotal) {
        val single = activeSingleMethod
        if (single != null) {
            amounts.keys.forEach { amounts[it] = "" }
            amounts[single] = NexusFormatters.formatDecimal2(effectiveTotal)
        }
    }
    var overrideCredit by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showSplitSheet by remember { mutableStateOf(false) }
    var showUpiQr by remember { mutableStateOf(normalizedInitialMethod == "UPI" && automationSettings.hasValidUpi) }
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
        amounts[normalizedInitialMethod] != initialAmount ||
        listOf("CASH", "UPI", "CARD", "BANK", "CREDIT")
            .filter { it != normalizedInitialMethod }
            .any { amounts[it].orEmpty().isNotBlank() }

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
                        text = when {
                            isSubmitting -> stringResource(R.string.checkout_saving)
                            !isInvoice && docType == "QUOTATION" -> "Save Quotation"
                            !isInvoice -> "Save Order"
                            creditAmt > 0.009 && creditAmt + 0.01 >= effectiveTotal -> "Bill on Credit"
                            creditAmt > 0.009 -> "Complete Split + Credit"
                            else -> stringResource(R.string.checkout_complete_sale)
                        },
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
        Surface(
            shape = RoundedCornerShape(NexusRadius.lg),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onSelectCustomer != null) {
                    PosSmartCustomerSelector(
                        customers = customers,
                        balances = customerBalances,
                        selectedCustomer = selectedCustomer,
                        currencySymbol = currencySymbol,
                        onSelectCustomer = onSelectCustomer,
                        onQuickCreateCustomer = onQuickCreateCustomer,
                        highlightForCredit = creditNeedsCustomer,
                        autoFocusOnEdit = true,
                        placeholder = "Walk-in · Search customer for Credit / Loyalty",
                        searchTestTag = "checkout_customer_search",
                        dropdownTestTag = "checkout_customer_dropdown",
                        clearTestTag = "checkout_customer_clear"
                    )
                    if (loyaltyDiscount > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            FormInfoPill(
                                label = "Loyalty",
                                value = "-${fmtMoney(currencySymbol, loyaltyDiscount)}",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                } else {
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
                }
                if (allowDocumentModeSwitch) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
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
                            modifier = Modifier.padding(10.dp)
                        )
                    }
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
                            val targetMode = activeSingleMethod ?: "CASH"
                            activeSingleMethod = targetMode
                            amounts.keys.forEach { amounts[it] = "" }
                            amounts[targetMode] = NexusFormatters.formatDecimal2(net)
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
                            val targetMode = activeSingleMethod ?: "CASH"
                            activeSingleMethod = targetMode
                            amounts.keys.forEach { amounts[it] = "" }
                            amounts[targetMode] = NexusFormatters.formatDecimal2(net)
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
                        Icon(Icons.AutoMirrored.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val quickModes = listOf(
                        Triple("CASH", "Cash", Icons.Rounded.Payments),
                        Triple("UPI", "UPI", Icons.Rounded.QrCode2),
                        Triple("CARD", "Card", Icons.Rounded.CreditCard),
                        Triple("CREDIT", stringResource(R.string.checkout_credit_label), Icons.Rounded.AccountBalanceWallet)
                    )
                    quickModes.forEach { (m, label, icon) ->
                        val isSelected = activeSingleMethod == m && appliedSplitNote.isBlank()
                        val container = when {
                            isSelected && m == "CREDIT" -> semantics.warningContainer
                            isSelected && m == "CASH" -> semantics.incomeContainer
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            else -> semantics.tonalSurface
                        }
                        val content = when {
                            isSelected && m == "CREDIT" -> semantics.warning
                            isSelected && m == "CASH" -> semantics.income
                            isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            onClick = {
                                appliedSplitNote = ""
                                activeSingleMethod = m
                                amounts.keys.forEach { amounts[it] = "" }
                                amounts[m] = NexusFormatters.formatDecimal2(effectiveTotal)
                                if (m == "UPI" && automationSettings.hasValidUpi) {
                                    showUpiQr = true
                                }
                            },
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = container,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("quick_tender_${m.lowercase()}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = content,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = amounts["CASH"] == NexusFormatters.formatDecimal2(effectiveTotal) && activeSingleMethod == "CASH",
                        onClick = {
                            appliedSplitNote = ""
                            activeSingleMethod = "CASH"
                            amounts.keys.forEach { amounts[it] = "" }
                            amounts["CASH"] = NexusFormatters.formatDecimal2(effectiveTotal)
                        },
                        label = { Text("Exact Cash") },
                        shape = CircleShape
                    )
                    suggestedCash.forEach { noteAmt ->
                        FilterChip(
                            selected = amounts["CASH"] == NexusFormatters.formatDecimal2(noteAmt) && activeSingleMethod == "CASH",
                            onClick = {
                                appliedSplitNote = ""
                                activeSingleMethod = "CASH"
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

                if (creditAmt > 0.009 && selectedCustomer != null && !exceedsLimit) {
                    val remainingLimit = if (selectedCustomer.creditLimit > 0.0) {
                        round2((selectedCustomer.creditLimit - projectedCreditDue).coerceAtLeast(0.0))
                    } else null
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantics.warningContainer.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth().testTag("checkout_khata_preview")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Khata Balance Update",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantics.warning
                                )
                                Text(
                                    text = remainingLimit?.let {
                                        "Available limit after sale: ${fmtMoney(currencySymbol, it)}"
                                    } ?: "No credit limit set",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${fmtMoney(currencySymbol, customerBalance)} → ${fmtMoney(currencySymbol, projectedCreditDue)}",
                                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = semantics.warning
                            )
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
                    val currentRaw = amounts[key].orEmpty()
                    val currentVal = currentRaw.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val canFillRemaining = balanceRemaining > 0.01
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NexusTextField(
                                value = currentRaw,
                                onValueChange = {
                                    activeSingleMethod = null
                                    appliedSplitNote = ""
                                    amounts[key] = it
                                },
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
                                modifier = Modifier.weight(1f)
                            )
                            if (canFillRemaining) {
                                val nextAmt = round2(currentVal + balanceRemaining)
                                Surface(
                                    onClick = {
                                        activeSingleMethod = null
                                        appliedSplitNote = ""
                                        amounts[key] = NexusFormatters.formatDecimal2(nextAmt)
                                        if (key == "UPI" && automationSettings.hasValidUpi) {
                                            showUpiQr = true
                                        }
                                    },
                                    shape = RoundedCornerShape(NexusRadius.md),
                                    color = if (key == "CREDIT") semantics.warningContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("fill_remaining_${key.lowercase()}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Fill",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (key == "CREDIT") semantics.warning else MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = fmtMoney(currencySymbol, balanceRemaining),
                                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (key == "CREDIT") semantics.warning else MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else if (currentRaw.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        activeSingleMethod = null
                                        appliedSplitNote = ""
                                        amounts[key] = ""
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("clear_pay_${key.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear $label amount",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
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
                        message = if (onSelectCustomer != null) {
                            "Select a customer in the search box at the top of this screen to bill on Khata credit."
                        } else {
                            "Attach a customer before billing any amount on Khata credit."
                        },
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
                        message = "Limit ${fmtMoney(currencySymbol, selectedCustomer.creditLimit)} · Projected ${fmtMoney(currencySymbol, projectedCreditDue)}",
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
                activeSingleMethod = null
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
