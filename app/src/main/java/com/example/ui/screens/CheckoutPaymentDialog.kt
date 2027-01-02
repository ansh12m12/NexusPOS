package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle

/**
 * Shared reactive state holder for checkout payment flows (used by both the
 * full-page wide checkout dialog and the unified mobile 85% cart+checkout drawer).
 */
@Stable
internal class CheckoutPaymentState(
    val normalizedInitialMethod: String,
    val initialAmount: String,
    val amounts: SnapshotStateMap<String, String>
) {
    var activeSingleMethod by mutableStateOf<String?>(normalizedInitialMethod)
    var docType by mutableStateOf("INVOICE")
    var redeemPointsText by mutableStateOf("")
    var overrideCredit by mutableStateOf(false)
    var showDiscardConfirm by mutableStateOf(false)
    var showSplitSheet by mutableStateOf(false)
    var showUpiQr by mutableStateOf(false)
    var appliedSplitNote by mutableStateOf("")

    fun resetForMethod(method: String, targetAmount: Double, openUpiQrIfValid: Boolean) {
        val clean = method.uppercase().takeIf { it in PAYMENT_METHODS } ?: "CASH"
        appliedSplitNote = ""
        activeSingleMethod = clean
        amounts.keys.forEach { amounts[it] = "" }
        amounts[clean] = NexusFormatters.formatDecimal2(targetAmount)
        showUpiQr = clean == "UPI" && openUpiQrIfValid
    }

    fun syncSingleAmount(effectiveTotal: Double) {
        val single = activeSingleMethod ?: return
        amounts.keys.forEach { amounts[it] = "" }
        amounts[single] = NexusFormatters.formatDecimal2(effectiveTotal)
    }

    fun resetCustomerScopedState() {
        overrideCredit = false
        redeemPointsText = ""
    }

    companion object {
        val PAYMENT_METHODS = setOf("CASH", "UPI", "BANK", "CREDIT")
    }
}

@Composable
internal fun rememberCheckoutPaymentState(
    grandTotal: Double,
    initialPaymentMethod: String,
    hasValidUpi: Boolean,
    selectedCustomerId: String?
): CheckoutPaymentState {
    val normalizedInitialMethod = remember(initialPaymentMethod) {
        val m = initialPaymentMethod.uppercase()
        if (m in CheckoutPaymentState.PAYMENT_METHODS) m else "CASH"
    }
    val initialAmount = remember(grandTotal) { NexusFormatters.formatDecimal2(grandTotal) }
    val state = remember(normalizedInitialMethod) {
        val map = mutableStateMapOf(
            "CASH" to if (normalizedInitialMethod == "CASH") initialAmount else "",
            "UPI" to if (normalizedInitialMethod == "UPI") initialAmount else "",
            "BANK" to if (normalizedInitialMethod == "BANK") initialAmount else "",
            "CREDIT" to if (normalizedInitialMethod == "CREDIT") initialAmount else ""
        )
        CheckoutPaymentState(
            normalizedInitialMethod = normalizedInitialMethod,
            initialAmount = initialAmount,
            amounts = map
        ).apply {
            showUpiQr = normalizedInitialMethod == "UPI" && hasValidUpi
        }
    }

    LaunchedEffect(selectedCustomerId) {
        state.resetCustomerScopedState()
    }

    return state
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
    isSubmitting: Boolean = false,
    initialPaymentMethod: String = "CASH",
    customers: List<CustomerEntity> = emptyList(),
    customerBalances: Map<String, Double> = emptyMap(),
    onSelectCustomer: ((CustomerEntity?) -> Unit)? = null,
    onQuickCreateCustomer: ((String) -> Unit)? = null,
    onConfirm: (docType: String, payments: List<PaymentTenderInput>, allowCreditOverride: Boolean, redeemPointsCount: Int, extraNote: String) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberCheckoutPaymentState(
        grandTotal = grandTotal,
        initialPaymentMethod = initialPaymentMethod,
        hasValidUpi = automationSettings.hasValidUpi,
        selectedCustomerId = selectedCustomer?.id
    )
    val metrics = rememberCheckoutMetrics(state, grandTotal, selectedCustomer, customerBalance, minRedeemPoints, maxRedeemablePoints, pointValue, canOverrideCreditLimit)
    LaunchedEffect(metrics.effectiveTotal) {
        state.syncSingleAmount(metrics.effectiveTotal)
    }

    val isDirty = state.docType != "INVOICE" ||
        state.redeemPointsText.isNotBlank() ||
        state.overrideCredit ||
        state.amounts[state.normalizedInitialMethod] != state.initialAmount ||
        CheckoutPaymentState.PAYMENT_METHODS
            .filter { it != state.normalizedInitialMethod }
            .any { state.amounts[it].orEmpty().isNotBlank() }

    fun attemptBack() {
        if (isDirty) state.showDiscardConfirm = true else onDismiss()
    }

    FullPageFormScaffold(
        title = stringResource(if (metrics.isInvoice) R.string.checkout_title else R.string.checkout_save_document),
        subtitle = selectedCustomer?.let { "${it.name} · Due ${fmtMoney(currencySymbol, customerBalance)}" } ?: stringResource(R.string.checkout_walk_in),
        onBackClick = ::attemptBack,
        topBarTestTag = "checkout_back_button",
        bottomBar = {
            CheckoutPaymentBottomBar(
                metrics = metrics,
                docType = state.docType,
                currencySymbol = currencySymbol,
                isSubmitting = isSubmitting,
                onConfirm = {
                    if (isSubmitting) return@CheckoutPaymentBottomBar
                    onConfirm(state.docType, metrics.parsedPayments, state.overrideCredit, metrics.validRedeem, state.appliedSplitNote)
                }
            )
        }
    ) {
        CheckoutPaymentSections(
            state = state,
            metrics = metrics,
            grandTotal = grandTotal,
            selectedCustomer = selectedCustomer,
            customerBalance = customerBalance,
            canOverrideCreditLimit = canOverrideCreditLimit,
            allowDocumentModeSwitch = allowDocumentModeSwitch,
            currencySymbol = currencySymbol,
            availablePoints = availablePoints,
            minRedeemPoints = minRedeemPoints,
            maxRedeemablePoints = maxRedeemablePoints,
            pointValue = pointValue,
            automationSettings = automationSettings,
            orgName = orgName,
            currencyCode = currencyCode,
            onOpenUpiSettings = onOpenUpiSettings,
            onShowMessage = onShowMessage,
            customers = customers,
            customerBalances = customerBalances,
            onSelectCustomer = onSelectCustomer,
            onQuickCreateCustomer = onQuickCreateCustomer
        )
    }

    CheckoutAuxDialogs(
        state = state,
        effectiveTotal = metrics.effectiveTotal,
        cartLines = cartLines,
        currencySymbol = currencySymbol,
        currencyCode = currencyCode,
        orgName = orgName,
        automationSettings = automationSettings,
        hasCustomerSelected = selectedCustomer != null,
        onDiscard = onDismiss
    )
}

internal data class CheckoutMetrics(
    val validRedeem: Int,
    val loyaltyDiscount: Double,
    val effectiveTotal: Double,
    val parsedPayments: List<PaymentTenderInput>,
    val totalEntered: Double,
    val rawCashEntered: Double,
    val overpayment: Double,
    val nonCashExceedsTotal: Boolean,
    val balanceRemaining: Double,
    val creditAmt: Double,
    val projectedCreditDue: Double,
    val exceedsLimit: Boolean,
    val creditNeedsCustomer: Boolean,
    val isInvoice: Boolean,
    val canSubmit: Boolean
)

@Composable
internal fun rememberCheckoutMetrics(
    state: CheckoutPaymentState,
    grandTotal: Double,
    selectedCustomer: CustomerEntity?,
    customerBalance: Double,
    minRedeemPoints: Int,
    maxRedeemablePoints: Int,
    pointValue: Double,
    canOverrideCreditLimit: Boolean
): CheckoutMetrics {
    val metrics by remember(
        state,
        grandTotal,
        selectedCustomer,
        customerBalance,
        minRedeemPoints,
        maxRedeemablePoints,
        pointValue,
        canOverrideCreditLimit
    ) {
        derivedStateOf {
            computeCheckoutMetrics(
                state = state,
                grandTotal = grandTotal,
                selectedCustomer = selectedCustomer,
                customerBalance = customerBalance,
                minRedeemPoints = minRedeemPoints,
                maxRedeemablePoints = maxRedeemablePoints,
                pointValue = pointValue,
                canOverrideCreditLimit = canOverrideCreditLimit
            )
        }
    }
    return metrics
}

internal fun computeCheckoutMetrics(
    state: CheckoutPaymentState,
    grandTotal: Double,
    selectedCustomer: CustomerEntity?,
    customerBalance: Double,
    minRedeemPoints: Int,
    maxRedeemablePoints: Int,
    pointValue: Double,
    canOverrideCreditLimit: Boolean
): CheckoutMetrics {
    val requestedRedeem = (state.redeemPointsText.toIntOrNull() ?: 0).coerceIn(0, maxRedeemablePoints)
    val validRedeem = if (requestedRedeem >= minRedeemPoints) requestedRedeem else 0
    val loyaltyDiscount = round2(validRedeem * pointValue)
    val effectiveTotal = round2((grandTotal - loyaltyDiscount).coerceAtLeast(0.0))

    val parsedPayments = state.amounts.entries.mapNotNull { (method, raw) ->
        val amt = parseNonNegativeFiniteAmount(raw)
        if (amt > 0.0001) PaymentTenderInput(method = method, amount = round2(amt)) else null
    }
    val totalEntered = round2(parsedPayments.sumOf { it.amount })
    val rawCashEntered = round2(parsedPayments.filter { it.method == "CASH" }.sumOf { it.amount })
    val overpayment = round2((totalEntered - effectiveTotal).coerceAtLeast(0.0))
    val nonCashExceedsTotal = overpayment > 0.009 && rawCashEntered + 0.01 < overpayment
    val balanceRemaining = round2(effectiveTotal - totalEntered)
    val creditAmt = parsedPayments.filter { it.method == "CREDIT" }.sumOf { it.amount }
    val projectedCreditDue = round2(customerBalance + creditAmt)
    val exceedsLimit = selectedCustomer != null && selectedCustomer.creditLimit > 0.0 && creditAmt > 0.0 && projectedCreditDue > selectedCustomer.creditLimit
    val creditNeedsCustomer = creditAmt > 0.0 && selectedCustomer == null

    val isInvoice = state.docType == "INVOICE"
    val canSubmit = if (!isInvoice) true else {
        totalEntered + 0.01 >= effectiveTotal &&
            !nonCashExceedsTotal &&
            !creditNeedsCustomer &&
            (!exceedsLimit || (state.overrideCredit && canOverrideCreditLimit))
    }

    return CheckoutMetrics(
        validRedeem = validRedeem,
        loyaltyDiscount = loyaltyDiscount,
        effectiveTotal = effectiveTotal,
        parsedPayments = parsedPayments,
        totalEntered = totalEntered,
        rawCashEntered = rawCashEntered,
        overpayment = overpayment,
        nonCashExceedsTotal = nonCashExceedsTotal,
        balanceRemaining = balanceRemaining,
        creditAmt = creditAmt,
        projectedCreditDue = projectedCreditDue,
        exceedsLimit = exceedsLimit,
        creditNeedsCustomer = creditNeedsCustomer,
        isInvoice = isInvoice,
        canSubmit = canSubmit
    )
}

@Composable
internal fun CheckoutPaymentBottomBar(
    metrics: CheckoutMetrics,
    docType: String,
    currencySymbol: String,
    isSubmitting: Boolean,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (metrics.isInvoice) {
            val statusBg = when {
                metrics.balanceRemaining > 0.01 || metrics.nonCashExceedsTotal -> semantics.expenseContainer
                metrics.balanceRemaining < -0.01 -> MaterialTheme.colorScheme.primaryContainer
                else -> semantics.incomeContainer
            }
            val statusFg = when {
                metrics.balanceRemaining > 0.01 || metrics.nonCashExceedsTotal -> semantics.expense
                metrics.balanceRemaining < -0.01 -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> semantics.income
            }
            Surface(
                shape = RoundedCornerShape(NexusRadius.md),
                color = statusBg,
                modifier = Modifier.fillMaxWidth().testTag("checkout_payment_status_banner")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                metrics.nonCashExceedsTotal -> "Non-cash exceeds total by"
                                metrics.balanceRemaining > 0.01 -> stringResource(R.string.checkout_remaining_due)
                                metrics.balanceRemaining < -0.01 -> stringResource(R.string.checkout_cash_change)
                                else -> stringResource(R.string.checkout_exact_matched)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = statusFg
                        )
                        Text(
                            text = fmtMoney(currencySymbol, kotlin.math.abs(metrics.balanceRemaining)),
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = statusFg
                        )
                    }
                    SplitMeterBar(
                        incomeValue = if (metrics.nonCashExceedsTotal) 0.0 else metrics.totalEntered.coerceAtMost(metrics.effectiveTotal),
                        expenseValue = when {
                            metrics.nonCashExceedsTotal -> metrics.overpayment
                            else -> metrics.balanceRemaining.coerceAtLeast(0.0)
                        },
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
                    text = fmtMoney(currencySymbol, metrics.effectiveTotal),
                    style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            NexusPrimaryButton(
                text = when {
                    isSubmitting -> stringResource(R.string.checkout_saving)
                    !metrics.isInvoice && docType == "QUOTATION" -> "Save Quotation"
                    !metrics.isInvoice -> "Save Order"
                    metrics.creditAmt > 0.009 && metrics.creditAmt + 0.01 >= metrics.effectiveTotal -> "Bill on Credit"
                    metrics.creditAmt > 0.009 -> "Complete Split + Credit"
                    else -> stringResource(R.string.checkout_complete_sale)
                },
                enabled = metrics.canSubmit && !isSubmitting,
                fullWidth = false,
                height = 52.dp,
                onClick = onConfirm,
                modifier = Modifier.testTag("checkout_confirm_button")
            )
        }
    }
}

@Composable
internal fun CheckoutPaymentSections(
    state: CheckoutPaymentState,
    metrics: CheckoutMetrics,
    grandTotal: Double,
    selectedCustomer: CustomerEntity?,
    customerBalance: Double,
    canOverrideCreditLimit: Boolean,
    allowDocumentModeSwitch: Boolean,
    currencySymbol: String,
    availablePoints: Int,
    minRedeemPoints: Int,
    maxRedeemablePoints: Int,
    pointValue: Double,
    automationSettings: AutomationSettings,
    orgName: String,
    currencyCode: String,
    onOpenUpiSettings: (() -> Unit)?,
    onShowMessage: (String) -> Unit,
    customers: List<CustomerEntity>,
    customerBalances: Map<String, Double>,
    onSelectCustomer: ((CustomerEntity?) -> Unit)?,
    onQuickCreateCustomer: ((String) -> Unit)?,
    cartSummarySlot: (@Composable ColumnScope.() -> Unit)? = null
) {
    val semantics = LocalNexusSemanticColors.current
    val focusManager = LocalFocusManager.current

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
                    highlightForCredit = metrics.creditNeedsCustomer,
                    autoFocusOnEdit = true,
                    placeholder = "Walk-in · Search customer for Credit / Loyalty",
                    searchTestTag = "checkout_customer_search",
                    dropdownTestTag = "checkout_customer_dropdown",
                    clearTestTag = "checkout_customer_clear"
                )
                if (metrics.loyaltyDiscount > 0.0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FormInfoPill(
                            label = "Loyalty",
                            value = "-${fmtMoney(currencySymbol, metrics.loyaltyDiscount)}",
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
                    if (metrics.loyaltyDiscount > 0.0) {
                        FormInfoPill(
                            label = "Loyalty",
                            value = "-${fmtMoney(currencySymbol, metrics.loyaltyDiscount)}",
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
                            selected = state.docType == id,
                            onClick = { state.docType = id },
                            label = { Text(label) },
                            shape = CircleShape
                        )
                    }
                }
            }
            if (!metrics.isInvoice) {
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

    if (cartSummarySlot != null) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cartSummarySlot()
        }
    }

    if (metrics.isInvoice) {
        if (selectedCustomer != null && maxRedeemablePoints >= minRedeemPoints) {
            FormSectionCard(
                icon = Icons.Rounded.CardGiftcard,
                title = "Loyalty Redemption",
                subtitle = "$availablePoints pts available · max $maxRedeemablePoints redeemable",
                accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                accentContent = MaterialTheme.colorScheme.onSecondaryContainer,
                headerTrailing = {
                    TextButton(onClick = {
                        state.redeemPointsText = maxRedeemablePoints.toString()
                        val disc = round2(maxRedeemablePoints * pointValue)
                        val net = round2((grandTotal - disc).coerceAtLeast(0.0))
                        val targetMode = state.activeSingleMethod ?: "CASH"
                        state.resetForMethod(targetMode, net, openUpiQrIfValid = false)
                    }) { Text("Redeem Max", fontWeight = FontWeight.SemiBold) }
                }
            ) {
                NexusTextField(
                    value = state.redeemPointsText,
                    onValueChange = { raw ->
                        val cleaned = NexusFormatters.sanitizeIntegerInput(raw, maxLength = 7)
                        state.redeemPointsText = cleaned
                        val pts = (cleaned.toIntOrNull() ?: 0).coerceIn(0, maxRedeemablePoints)
                        val vPts = if (pts >= minRedeemPoints) pts else 0
                        val net = round2((grandTotal - round2(vPts * pointValue)).coerceAtLeast(0.0))
                        val targetMode = state.activeSingleMethod ?: "CASH"
                        state.resetForMethod(targetMode, net, openUpiQrIfValid = false)
                    },
                    label = "Points to redeem (disc: ${fmtMoney(currencySymbol, metrics.loyaltyDiscount)})",
                    infoTitle = "Redeem Loyalty Points",
                    infoText = "Enter how many points to convert into an instant bill discount. Minimum $minRedeemPoints pts, maximum $maxRedeemablePoints pts for this bill.",
                    infoExample = "$maxRedeemablePoints",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        val upiEntered = parseNonNegativeFiniteAmount(state.amounts["UPI"])
        val cashEntered = parseNonNegativeFiniteAmount(state.amounts["CASH"])
        val otherNonCashEntered = round2(
            listOf("UPI", "BANK", "CREDIT")
                .sumOf { parseNonNegativeFiniteAmount(state.amounts[it]) }
        )
        val isSplitMode = otherNonCashEntered > 0.009 || state.appliedSplitNote.isNotBlank()
        val cashTarget = round2((metrics.effectiveTotal - otherNonCashEntered).coerceAtLeast(0.0))
        val cashChangeDue = if (metrics.nonCashExceedsTotal) 0.0 else round2((cashEntered - cashTarget).coerceAtLeast(0.0))
        val qrTargetAmount = if (upiEntered > 0.0) upiEntered else metrics.effectiveTotal
        val suggestedCash = remember(cashTarget, metrics.effectiveTotal) {
            BillSplitCalculator.suggestCashTenders(if (cashTarget > 0.0) cashTarget else metrics.effectiveTotal)
        }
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

        fun applyQuickSplit(modeA: String, modeB: String, labelA: String, labelB: String) {
            val halfA = round2(metrics.effectiveTotal / 2.0)
            val halfB = round2((metrics.effectiveTotal - halfA).coerceAtLeast(0.0))
            state.activeSingleMethod = null
            state.amounts.keys.forEach { state.amounts[it] = "" }
            state.amounts[modeA] = NexusFormatters.formatDecimal2(halfA)
            state.amounts[modeB] = NexusFormatters.formatDecimal2(halfB)
            state.appliedSplitNote = "50/50 Split · $labelA ${fmtMoney(currencySymbol, halfA)} + $labelB ${fmtMoney(currencySymbol, halfB)}"
        }

        fun applyCashAmount(value: Double, keepOtherModes: Boolean) {
            val clean = round2(value.coerceAtLeast(0.0))
            if (keepOtherModes) {
                state.activeSingleMethod = null
                state.amounts["CASH"] = if (clean > 0.0) NexusFormatters.formatDecimal2(clean) else ""
            } else {
                state.resetForMethod("CASH", clean, openUpiQrIfValid = false)
            }
        }

        FormSectionCard(
            icon = Icons.Rounded.AccountBalanceWallet,
            title = "Quick Tenders & Split Payments",
            subtitle = if (state.appliedSplitNote.isNotBlank()) "Split applied · ready to complete" else "Pay with one tap or combine multiple payment modes",
            headerTrailing = {
                OutlinedButton(
                    onClick = { state.showSplitSheet = true },
                    modifier = Modifier.height(48.dp).testTag("checkout_split_bill_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Split")
                }
            }
        ) {
            if (state.appliedSplitNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = lerp(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.secondaryContainer, 0.9f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.appliedSplitNote,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { state.resetForMethod("CASH", metrics.effectiveTotal, openUpiQrIfValid = false) },
                            modifier = Modifier.testTag("checkout_clear_split_button")
                        ) {
                            Text("Reset", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val quickModes = listOf(
                    Triple("CASH", "Cash", Icons.Rounded.Payments),
                    Triple("UPI", "UPI", Icons.Rounded.QrCode2),
                    Triple("CREDIT", stringResource(R.string.checkout_credit_label), Icons.Rounded.AccountBalanceWallet)
                )
                quickModes.forEach { (m, label, icon) ->
                    val isSelected = state.activeSingleMethod == m && state.appliedSplitNote.isBlank()
                    val rawContainer = when {
                        isSelected && m == "CREDIT" -> semantics.warningContainer
                        isSelected && m == "CASH" -> semantics.incomeContainer
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        else -> semantics.tonalSurface
                    }
                    val container = if (isSelected) lerp(MaterialTheme.colorScheme.surface, rawContainer, 0.92f) else rawContainer
                    val content = when {
                        isSelected && m == "CREDIT" -> semantics.warning
                        isSelected && m == "CASH" -> semantics.income
                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val borderColor = when {
                        isSelected && m == "CREDIT" -> semantics.warning.copy(alpha = 0.7f)
                        isSelected && m == "CASH" -> semantics.income.copy(alpha = 0.7f)
                        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        else -> semantics.borderSubtle.copy(alpha = 0.55f)
                    }
                    Surface(
                        onClick = {
                            state.resetForMethod(m, metrics.effectiveTotal, openUpiQrIfValid = automationSettings.hasValidUpi)
                        },
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = container,
                        border = BorderStroke(if (isSelected) 1.5.dp else 0.75.dp, borderColor),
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

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Quick Split (50 / 50)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    val splitPresets = buildList {
                        add(Triple("CASH" to "UPI", "Cash + UPI", "split_preset_cash_upi"))
                        add(Triple("CASH" to "BANK", "Cash + Bank", "split_preset_cash_bank"))
                        if (selectedCustomer != null) {
                            add(Triple("CASH" to "CREDIT", "Cash + Credit", "split_preset_cash_credit"))
                        }
                        add(Triple("UPI" to "BANK", "UPI + Bank", "split_preset_upi_bank"))
                    }
                    splitPresets.forEach { (pair, label, tag) ->
                        val (mA, mB) = pair
                        val isActive = state.appliedSplitNote.startsWith("50/50 Split ·") &&
                            parseNonNegativeFiniteAmount(state.amounts[mA]) > 0.0 &&
                            parseNonNegativeFiniteAmount(state.amounts[mB]) > 0.0
                        Surface(
                            onClick = {
                                val labelA = pair.first.lowercase().replaceFirstChar { it.uppercase() }
                                val labelB = pair.second.lowercase().replaceFirstChar { it.uppercase() }
                                applyQuickSplit(mA, mB, labelA, labelB)
                            },
                            shape = CircleShape,
                            color = if (isActive) lerp(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primaryContainer, 0.88f)
                            else semantics.tonalSurface,
                            border = BorderStroke(
                                if (isActive) 1.5.dp else 0.75.dp,
                                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else semantics.borderSubtle.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.height(48.dp).testTag(tag)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.CallSplit,
                                    contentDescription = null,
                                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(NexusRadius.md),
                color = lerp(MaterialTheme.colorScheme.surface, semantics.incomeContainer, 0.35f),
                border = BorderStroke(1.dp, semantics.income.copy(alpha = 0.32f)),
                modifier = Modifier.fillMaxWidth().testTag("checkout_cash_tender_panel")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (otherNonCashEntered > 0.009) {
                                "Cash Share (${fmtMoney(currencySymbol, cashTarget)} due)"
                            } else {
                                "Quick Cash Received"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = semantics.income,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (cashChangeDue > 0.01) {
                            Surface(
                                shape = CircleShape,
                                color = semantics.incomeContainer
                            ) {
                                Text(
                                    text = "Change ${fmtMoney(currencySymbol, cashChangeDue)}",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = semantics.income,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        val exactLabel = if (otherNonCashEntered > 0.009) {
                            "Exact ${fmtMoney(currencySymbol, cashTarget)}"
                        } else {
                            "Exact Cash"
                        }
                        FilterChip(
                            selected = cashTarget > 0.0 && kotlin.math.abs(cashEntered - cashTarget) < 0.01,
                            onClick = { applyCashAmount(cashTarget, keepOtherModes = isSplitMode) },
                            label = { Text(exactLabel, maxLines = 1) },
                            shape = CircleShape,
                            modifier = Modifier.testTag("cash_chip_exact")
                        )
                        suggestedCash.forEach { noteAmt ->
                            FilterChip(
                                selected = kotlin.math.abs(cashEntered - noteAmt) < 0.01 && noteAmt > 0.0,
                                onClick = { applyCashAmount(noteAmt, keepOtherModes = isSplitMode) },
                                label = {
                                    Text(
                                        "$currencySymbol${if (noteAmt % 1.0 == 0.0) noteAmt.toLong() else NexusFormatters.formatDecimal0(noteAmt)}",
                                        style = MaterialTheme.typography.labelMedium.merge(MonoTabularStyle)
                                    )
                                },
                                shape = CircleShape
                            )
                        }
                        listOf(50.0, 100.0, 500.0).forEach { bump ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    applyCashAmount(cashEntered + bump, keepOtherModes = otherNonCashEntered > 0.009)
                                },
                                label = {
                                    Text(
                                        "+$currencySymbol${bump.toLong()}",
                                        style = MaterialTheme.typography.labelMedium.merge(MonoTabularStyle)
                                    )
                                },
                                shape = CircleShape
                            )
                        }
                    }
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
                        onClick = { state.showUpiQr = !state.showUpiQr },
                        modifier = Modifier.testTag("checkout_toggle_upi_qr")
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (state.showUpiQr || upiEntered > 0.0) "Hide QR" else "Show QR")
                    }
                }
                if (state.showUpiQr || upiEntered > 0.0) {
                    LiveUpiQrCard(
                        upiLink = liveUpiLink,
                        vpa = automationSettings.upiVpa,
                        amountLabel = fmtMoney(currencySymbol, qrTargetAmount),
                        onShowMessage = onShowMessage,
                        onMarkPaid = {
                            state.appliedSplitNote = ""
                            state.amounts["UPI"] = NexusFormatters.formatDecimal2(qrTargetAmount)
                            if (qrTargetAmount >= metrics.effectiveTotal - 0.005) {
                                state.activeSingleMethod = "UPI"
                                listOf("CASH", "BANK", "CREDIT").forEach { state.amounts[it] = "" }
                            } else {
                                state.activeSingleMethod = null
                            }
                            state.showUpiQr = false
                        }
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = lerp(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant, 0.6f),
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

            if (metrics.creditAmt > 0.009 && selectedCustomer != null && !metrics.exceedsLimit) {
                val remainingLimit = if (selectedCustomer.creditLimit > 0.0) {
                    round2((selectedCustomer.creditLimit - metrics.projectedCreditDue).coerceAtLeast(0.0))
                } else null
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = lerp(MaterialTheme.colorScheme.surface, semantics.warningContainer, 0.78f),
                    border = BorderStroke(1.dp, semantics.warning.copy(alpha = 0.35f)),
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
                            text = "${fmtMoney(currencySymbol, customerBalance)} → ${fmtMoney(currencySymbol, metrics.projectedCreditDue)}",
                            style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = semantics.warning
                        )
                    }
                }
            }

            val tenderRows = listOf(
                Triple("CASH", "Cash", Icons.Rounded.Payments),
                Triple("UPI", "UPI", Icons.Rounded.QrCode2),
                Triple("BANK", "Bank Transfer", Icons.Rounded.AccountBalance),
                Triple("CREDIT", "Customer Credit", Icons.Rounded.AccountBalanceWallet)
            )
            tenderRows.forEach { (key, label, icon) ->
                val currentRaw = state.amounts[key].orEmpty()
                val currentVal = parseNonNegativeFiniteAmount(currentRaw)
                val isActive = currentVal > 0.009
                val canFillRemaining = metrics.balanceRemaining > 0.01
                val accentFg = when (key) {
                    "CASH" -> semantics.income
                    "CREDIT" -> semantics.warning
                    else -> MaterialTheme.colorScheme.primary
                }
                val accentBg = when (key) {
                    "CASH" -> semantics.incomeContainer
                    "CREDIT" -> semantics.warningContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                Surface(
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = if (isActive) lerp(MaterialTheme.colorScheme.surface, accentBg, 0.3f)
                    else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (isActive) 1.dp else 0.75.dp,
                        if (isActive) accentFg.copy(alpha = 0.45f) else semantics.borderSubtle.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) accentBg else semantics.tonalSurface,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isActive) accentFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        NexusTextField(
                            value = currentRaw,
                            onValueChange = {
                                state.activeSingleMethod = null
                                state.appliedSplitNote = ""
                                state.amounts[key] = NexusFormatters.sanitizeDecimalInput(it, maxDecimals = 2)
                            },
                            label = "$label ($currencySymbol)",
                            infoTitle = "$label Payment",
                            infoText = when (key) {
                                "CASH" -> "Physical cash handed over by the customer. Enter more than the total to see exact change to return."
                                "CREDIT" -> "Unpaid amount posted to the selected customer's Khata credit ledger."
                                else -> "Amount collected via $label. Combine multiple fields to split a bill across payment methods."
                            },
                            infoExample = NexusFormatters.formatDecimal2(metrics.effectiveTotal),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            inputTestTag = "pay_input_${key.lowercase()}",
                            modifier = Modifier.weight(1f)
                        )
                        if (canFillRemaining) {
                            val nextAmt = round2(currentVal + metrics.balanceRemaining)
                            Surface(
                                onClick = {
                                    state.activeSingleMethod = null
                                    state.appliedSplitNote = ""
                                    state.amounts[key] = NexusFormatters.formatDecimal2(nextAmt)
                                    if (key == "UPI" && automationSettings.hasValidUpi) {
                                        state.showUpiQr = true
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
                                        text = fmtMoney(currencySymbol, metrics.balanceRemaining),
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
                                    state.activeSingleMethod = null
                                    state.appliedSplitNote = ""
                                    state.amounts[key] = ""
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

        if (metrics.creditNeedsCustomer) {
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
        } else if (metrics.exceedsLimit && selectedCustomer != null) {
            FormSectionCard(
                icon = Icons.Rounded.WarningAmber,
                title = "Credit Limit Guard",
                subtitle = "Projected balance exceeds configured Khata limit",
                accentContainer = MaterialTheme.colorScheme.errorContainer,
                accentContent = MaterialTheme.colorScheme.onErrorContainer
            ) {
                DuplicateWarningBadge(
                    message = "Limit ${fmtMoney(currencySymbol, selectedCustomer.creditLimit)} · Projected ${fmtMoney(currencySymbol, metrics.projectedCreditDue)}",
                    isError = true
                )
                if (canOverrideCreditLimit) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = state.overrideCredit, onCheckedChange = { state.overrideCredit = it })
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

@Composable
internal fun CheckoutAuxDialogs(
    state: CheckoutPaymentState,
    effectiveTotal: Double,
    cartLines: List<ComputedLine>,
    currencySymbol: String,
    currencyCode: String,
    orgName: String,
    automationSettings: AutomationSettings,
    hasCustomerSelected: Boolean,
    onDiscard: () -> Unit
) {
    if (state.showSplitSheet) {
        BillSplitSheet(
            totalAmount = effectiveTotal,
            cartLines = cartLines,
            currencySymbol = currencySymbol,
            currencyCode = currencyCode,
            orgName = orgName,
            automationSettings = automationSettings,
            hasCustomerSelected = hasCustomerSelected,
            onApplySplit = { tenders, summaryNote ->
                state.activeSingleMethod = null
                state.amounts.keys.forEach { state.amounts[it] = "" }
                mergeSplitTenderAmounts(tenders).forEach { (method, total) ->
                    state.amounts[method] = NexusFormatters.formatDecimal2(total)
                }
                state.appliedSplitNote = summaryNote
                state.showSplitSheet = false
            },
            onDismiss = { state.showSplitSheet = false }
        )
    }

    if (state.showDiscardConfirm) {
        UnsavedChangesDialog(
            onKeepEditing = { state.showDiscardConfirm = false },
            onDiscard = {
                state.showDiscardConfirm = false
                onDiscard()
            }
        )
    }
}

internal fun parseNonNegativeFiniteAmount(raw: String?): Double {
    val parsed = raw?.trim()?.toDoubleOrNull() ?: return 0.0
    return if (parsed.isFinite() && parsed >= 0.0) parsed else 0.0
}

internal fun mergeSplitTenderAmounts(tenders: List<PaymentTenderInput>): Map<String, Double> {
    val merged = linkedMapOf<String, Double>()
    for (t in tenders) {
        if (!t.amount.isFinite() || t.amount <= 0.0001) continue
        val key = t.method.uppercase().ifBlank { "CASH" }
        merged[key] = round2((merged[key] ?: 0.0) + t.amount)
    }
    return merged
}
