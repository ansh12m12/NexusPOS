package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import android.widget.Toast
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.automation.UpiLinkBuilder
import com.example.core.config.AutomationSettings
import com.example.core.data.BillSplitCalculator
import com.example.core.data.BillSplitMode
import com.example.core.data.ComputedLine
import com.example.core.data.GuestSplitShare
import com.example.core.data.PaymentTenderInput
import com.example.core.data.round2
import com.example.core.security.LoyaltyQrEngine
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormInfoPill
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusSegmentedControl
import com.example.ui.components.NexusStatusTag
import com.example.ui.components.NexusTagTone
import com.example.ui.components.NexusTextField
import com.example.ui.components.SplitMeterBar
import com.example.ui.components.confirmTick
import com.example.ui.components.tapLight
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import java.util.Locale
import kotlin.math.abs

/**
 * Full-page interactive Bill Split sheet supporting Equal, By Items, and Custom splits.
 * Reconciles minor-unit rounding and outputs aggregated payment tenders + audit summary note.
 */
@Composable
fun BillSplitSheet(
    totalAmount: Double,
    cartLines: List<ComputedLine>,
    currencySymbol: String,
    currencyCode: String,
    orgName: String,
    automationSettings: AutomationSettings,
    hasCustomerSelected: Boolean,
    onApplySplit: (payments: List<PaymentTenderInput>, summaryNote: String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val semantics = LocalNexusSemanticColors.current
    val availableModes = remember(cartLines) {
        if (cartLines.isNotEmpty()) {
            listOf(
                BillSplitMode.EQUAL to "Equal",
                BillSplitMode.BY_ITEM to "By Items",
                BillSplitMode.CUSTOM to "Custom"
            )
        } else {
            listOf(
                BillSplitMode.EQUAL to "Equal",
                BillSplitMode.CUSTOM to "Custom"
            )
        }
    }

    var mode by remember { mutableStateOf(BillSplitMode.EQUAL) }
    var guestCount by remember { mutableIntStateOf(2) }
    val guestMethods = remember { mutableStateMapOf<Int, String>() }
    val guestPaid = remember { mutableStateMapOf<Int, Boolean>() }
    val customAmounts = remember(totalAmount) {
        mutableStateMapOf<Int, String>().apply {
            val eq = BillSplitCalculator.splitEqual(totalAmount, 2)
            eq.forEachIndexed { idx, amt -> put(idx + 1, com.example.core.util.NexusFormatters.formatDecimal2(amt)) }
        }
    }
    val itemAssignments = remember(cartLines) {
        mutableStateMapOf<String, Int>().apply {
            cartLines.forEachIndexed { idx, cl -> put(cl.source.lineKey, (idx % 2) + 1) }
        }
    }
    var qrPreviewGuest by remember { mutableStateOf<GuestSplitShare?>(null) }

    fun syncCustomAmountsForCount(newCount: Int) {
        val eq = BillSplitCalculator.splitEqual(totalAmount, newCount)
        customAmounts.clear()
        eq.forEachIndexed { idx, amt -> customAmounts[idx + 1] = com.example.core.util.NexusFormatters.formatDecimal2(amt) }
        itemAssignments.keys.toList().forEach { key ->
            val current = itemAssignments[key] ?: 1
            if (current > newCount) itemAssignments[key] = 1
        }
    }

    val itemSplitResult = remember(mode, cartLines, totalAmount, guestCount, itemAssignments.toMap()) {
        BillSplitCalculator.splitByWholeItem(cartLines, totalAmount, guestCount, itemAssignments)
    }

    val equalAmounts = remember(totalAmount, guestCount) {
        BillSplitCalculator.splitEqual(totalAmount, guestCount)
    }

    val shares = (1..guestCount).map { guestIdx ->
        val amt = when (mode) {
            BillSplitMode.EQUAL -> equalAmounts.getOrElse(guestIdx - 1) { 0.0 }
            BillSplitMode.BY_ITEM -> itemSplitResult.perGuestAmounts.getOrElse(guestIdx - 1) { 0.0 }
            BillSplitMode.CUSTOM -> parseNonNegativeFiniteAmount(customAmounts[guestIdx])
        }
        GuestSplitShare(
            guestIndex = guestIdx,
            label = "Guest $guestIdx",
            amount = round2(amt),
            method = guestMethods[guestIdx] ?: "CASH",
            paid = guestPaid[guestIdx] ?: false
        )
    }

    val allocatedTotal = round2(shares.sumOf { it.amount })
    val diff = round2(totalAmount - allocatedTotal)
    val balanced = BillSplitCalculator.isBalanced(shares.map { it.amount }, totalAmount)
    val creditWithoutCustomer = !hasCustomerSelected && shares.any { it.method == "CREDIT" && it.amount > 0.0 }
    val canApply = balanced && allocatedTotal > 0.0 && !creditWithoutCustomer &&
        (mode != BillSplitMode.BY_ITEM || itemSplitResult.isFullyAssigned)

    val methodOptions = remember(hasCustomerSelected) {
        if (hasCustomerSelected) listOf("CASH", "UPI", "BANK", "CREDIT")
        else listOf("CASH", "UPI", "BANK")
    }

    FullPageFormScaffold(
        title = "Split Bill",
        subtitle = "Total ${fmtMoney(currencySymbol, totalAmount)} across $guestCount guests",
        onBackClick = onDismiss,
        topBarTestTag = "split_bill_back_button",
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = when {
                        creditWithoutCustomer -> semantics.expenseContainer
                        balanced -> semantics.incomeContainer
                        else -> semantics.warningContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val statusColor = when {
                            creditWithoutCustomer -> semantics.expense
                            balanced -> semantics.income
                            else -> semantics.warning
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    creditWithoutCustomer -> "Attach customer for Credit"
                                    balanced -> "All shares matched"
                                    diff > 0.0 -> "Remaining to assign"
                                    else -> "Over-allocated by"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor
                            )
                            Text(
                                text = if (balanced) fmtMoney(currencySymbol, allocatedTotal) else fmtMoney(currencySymbol, abs(diff)),
                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                        SplitMeterBar(
                            incomeValue = allocatedTotal.coerceAtMost(totalAmount),
                            expenseValue = (diff).coerceAtLeast(0.0),
                            neutralValue = if (diff < 0.0) abs(diff) else 0.0,
                            height = 5.dp
                        )
                    }
                }

                NexusPrimaryButton(
                    text = "Apply Split to Checkout",
                    enabled = canApply,
                    height = 52.dp,
                    onClick = {
                        haptic.confirmTick()
                        val tenders = BillSplitCalculator.aggregateTenders(shares)
                        val note = BillSplitCalculator.formatSplitSummaryNote(mode, shares, currencySymbol)
                        onApplySplit(tenders, note)
                    },
                    modifier = Modifier.testTag("split_apply_button")
                )
            }
        }
    ) {
        FormSectionCard(
            icon = Icons.Rounded.CallSplit,
            title = "Split Method & Guests",
            subtitle = "Choose equal division, item assignment, or custom amounts",
            headerTrailing = {
                FormInfoPill(
                    label = "Bill",
                    value = fmtMoney(currencySymbol, totalAmount)
                )
            }
        ) {
            NexusSegmentedControl(
                options = availableModes,
                selectedOption = mode,
                onSelect = { mode = it },
                testTagPrefix = "split_mode"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Number of Guests", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (guestCount > 2) {
                                    haptic.tapLight()
                                    guestCount--
                                    syncCustomAmountsForCount(guestCount)
                                }
                            },
                            enabled = guestCount > 2,
                            modifier = Modifier.size(48.dp).testTag("split_guests_dec")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Fewer guests", modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = "$guestCount",
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = {
                                if (guestCount < 12) {
                                    haptic.tapLight()
                                    guestCount++
                                    syncCustomAmountsForCount(guestCount)
                                }
                            },
                            enabled = guestCount < 12,
                            modifier = Modifier.size(48.dp).testTag("split_guests_inc")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "More guests", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (mode == BillSplitMode.BY_ITEM && cartLines.isNotEmpty()) {
            FormSectionCard(
                icon = Icons.Rounded.ReceiptLong,
                title = "Assign Items to Guests",
                subtitle = "Tap a guest chip on each line item"
            ) {
                if (!itemSplitResult.isFullyAssigned) {
                    DuplicateWarningBadge(
                        message = "Unassigned amount: ${fmtMoney(currencySymbol, itemSplitResult.unassignedTotal)}",
                        isError = true
                    )
                }
                cartLines.forEach { cl ->
                    val line = cl.source
                    val assigned = itemAssignments[line.lineKey] ?: 1
                    val lineTitle = if (line.variantName.isNotBlank()) "${line.productName} · ${line.variantName}" else line.productName
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lineTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${trimPosQty(line.qty)} ${line.unit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = fmtMoney(currencySymbol, cl.lineTotal),
                                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                (1..guestCount).forEach { g ->
                                    FilterChip(
                                        selected = assigned == g,
                                        onClick = {
                                            haptic.tapLight()
                                            itemAssignments[line.lineKey] = g
                                        },
                                        label = { Text("G$g") },
                                        modifier = Modifier.testTag("split_assign_${line.sku.ifBlank { line.productId }}_g$g")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FormSectionCard(
            icon = Icons.Rounded.CheckCircle,
            title = "Guest Shares & Payment Modes",
            subtitle = if (automationSettings.hasValidUpi) "Tap QR on any guest to collect exact share via UPI" else "Configure Store UPI ID in Settings to show per-guest QR"
        ) {
            shares.forEach { share ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = share.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (share.paid) {
                                    NexusStatusTag(label = "Paid", tone = NexusTagTone.SUCCESS)
                                }
                            }
                            if (mode != BillSplitMode.CUSTOM) {
                                Text(
                                    text = fmtMoney(currencySymbol, share.amount),
                                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (mode == BillSplitMode.CUSTOM) {
                            val focusManager = LocalFocusManager.current
                            NexusTextField(
                                value = customAmounts[share.guestIndex].orEmpty(),
                                onValueChange = {
                                    customAmounts[share.guestIndex] = com.example.core.util.NexusFormatters.sanitizeDecimalInput(it, maxDecimals = 2)
                                },
                                label = "${share.label} Amount ($currencySymbol)",
                                infoText = "Exact share to collect from ${share.label}. All guest shares must match the bill total.",
                                infoExample = com.example.core.util.NexusFormatters.formatDecimal2(totalAmount / guestCount),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                showClearButton = false,
                                inputTestTag = "split_custom_amt_g${share.guestIndex}",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            methodOptions.forEach { method ->
                                FilterChip(
                                    selected = share.method == method,
                                    onClick = {
                                        haptic.tapLight()
                                        guestMethods[share.guestIndex] = method
                                    },
                                    label = { Text(method) },
                                    shape = CircleShape
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = share.paid,
                                onClick = {
                                    haptic.confirmTick()
                                    guestPaid[share.guestIndex] = !share.paid
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(if (share.paid) "Collected" else "Mark Collected") },
                                shape = CircleShape
                            )
                            if (automationSettings.hasValidUpi && share.amount > 0.0) {
                                OutlinedButton(
                                    onClick = { qrPreviewGuest = share },
                                    shape = CircleShape,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("UPI QR")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    qrPreviewGuest?.let { guest ->
        val uri = remember(guest, automationSettings, currencyCode, orgName) {
            UpiLinkBuilder.buildPayUri(
                vpa = automationSettings.upiVpa,
                payeeName = automationSettings.upiPayeeName.ifBlank { orgName },
                amount = guest.amount,
                currencyCode = currencyCode,
                note = "Split ${guest.label}"
            )
        }
        AlertDialog(
            onDismissRequest = { qrPreviewGuest = null },
            title = { Text("${guest.label} · ${fmtMoney(currencySymbol, guest.amount)}") },
            text = {
                LiveUpiQrCard(
                    upiLink = uri,
                    vpa = automationSettings.upiVpa,
                    amountLabel = fmtMoney(currencySymbol, guest.amount),
                    onMarkPaid = {
                        guestMethods[guest.guestIndex] = "UPI"
                        guestPaid[guest.guestIndex] = true
                        qrPreviewGuest = null
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { qrPreviewGuest = null }) { Text("Close") }
            }
        )
    }
}

/**
 * Reusable live scannable UPI QR card for Checkout and Guest Split dialogs.
 * Renders black-on-white for reliable scanning across GPay, PhonePe, Paytm, and BHIM.
 */
@Composable
fun LiveUpiQrCard(
    upiLink: String,
    vpa: String,
    amountLabel: String,
    modifier: Modifier = Modifier,
    onShowMessage: ((String) -> Unit)? = null,
    onMarkPaid: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val qrBitmap = remember(upiLink) {
        if (upiLink.isNotBlank()) LoyaltyQrEngine.generateQrBitmap(upiLink, 420) else null
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (qrBitmap != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White
            ) {
                Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "UPI Payment QR Code for $amountLabel",
                        modifier = Modifier.size(180.dp)
                    )
                }
            }
        }
        Text(
            text = "Scan or tap below to pay · $amountLabel",
            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = vpa,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (upiLink.isNotBlank()) {
            Button(
                onClick = {
                    UpiLinkBuilder.openPaymentApp(context, upiLink)
                        .onFailure { err ->
                            val msg = err.message ?: "No UPI payment app found on this device."
                            if (onShowMessage != null) onShowMessage(msg)
                            else Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("upi_open_payment_app_button")
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Payment App")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (upiLink.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(upiLink))
                        onShowMessage?.invoke("UPI payment link copied")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("upi_copy_link_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Link")
                }
            }
            if (onMarkPaid != null) {
                Button(
                    onClick = onMarkPaid,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("upi_mark_paid_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mark Paid")
                }
            }
        }
    }
}

/**
 * Fast dialog allowing cashiers to attach a quick label/table/customer tag when holding a bill.
 */
@Composable
fun HoldBillNoteDialog(
    defaultLabel: String,
    defaultNote: String = "",
    itemCount: Int = 0,
    cartTotal: Double = 0.0,
    customerName: String = "Walk-in Customer",
    currencySymbol: String = "₹",
    onHold: (label: String, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val style = com.example.ui.theme.LocalNexusStyleTokens.current
    var label by remember(defaultLabel) { mutableStateOf(defaultLabel) }
    var note by remember(defaultNote) { mutableStateOf(defaultNote) }
    val presets = listOf("Counter Hold", "Adding More", "Table Wait", "Call Back", "Price Check", "Wallet Forgot")

    com.example.ui.components.NexusFormDialog(
        title = "Hold Current Bill",
        subtitle = "Park this cart and serve the next customer.",
        icon = Icons.Rounded.PauseCircleOutline,
        confirmLabel = "Hold Bill",
        confirmTestTag = "hold_bill_confirm_button",
        onDismiss = onDismiss,
        onConfirm = { onHold(label.trim(), note.trim()) }
    ) {
        if (itemCount > 0) {
            Surface(
                shape = RoundedCornerShape(style.cornerMd),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = customerName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$itemCount ${if (itemCount == 1) "item" else "items"} ready to park",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, cartTotal),
                        style = TabularNumberStyle.merge(MaterialTheme.typography.titleSmall).copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        NexusTextField(
            value = label,
            onValueChange = { label = it },
            label = "Hold label",
            placeholder = "e.g. Blue shirt customer",
            infoText = "Short tag so you can spot this bill quickly inside Held Bills.",
            infoExample = "Table 4 · Adding milk",
            inputTestTag = "hold_bill_label_input",
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            presets.forEach { preset ->
                val selected = label == preset
                FilterChip(
                    selected = selected,
                    onClick = { label = preset },
                    label = { Text(preset, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(NexusRadius.pill),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    border = null,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }
        NexusTextField(
            value = note,
            onValueChange = { note = it },
            label = "Note (optional)",
            placeholder = "Extra reminder for later...",
            singleLine = false,
            minLines = 2,
            inputTestTag = "hold_bill_note_input",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

