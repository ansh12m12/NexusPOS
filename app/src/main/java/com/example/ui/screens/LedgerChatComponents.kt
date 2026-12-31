package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.automation.LedgerAttachmentStorage
import com.example.core.data.WeightUnitHelper
import com.example.core.database.PurchaseOrderEntity
import com.example.core.database.PurchaseOrderItemEntity
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.DateGroupHeader
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import com.example.core.util.NexusFormatters
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Type-safe timeline row for chronological chat-style customer and supplier ledgers.
 */
sealed interface LedgerTimelineItem<out T> {
    val key: String

    data class DateHeader(
        val label: String,
        val summaryText: String? = null,
        val summaryKind: MoneyKind = MoneyKind.DEFAULT
    ) : LedgerTimelineItem<Nothing> {
        override val key: String = "hdr:$label"
    }

    data class Entry<T>(
        override val key: String,
        val item: T,
        val runningBalance: Double
    ) : LedgerTimelineItem<T>
}

/**
 * Formats a timestamp into a human-friendly chat date group header ("Today", "Yesterday", or "25 Dec 2026").
 */
fun formatLedgerDateHeader(timeMs: Long, nowMs: Long = System.currentTimeMillis()): String =
    NexusFormatters.formatDateHeader(timeMs, nowMs)

fun formatLedgerTimeOnly(timeMs: Long): String =
    NexusFormatters.formatTimeOnly(timeMs)

@Composable
fun LedgerChatDateChip(
    label: String,
    modifier: Modifier = Modifier,
    summaryText: String? = null,
    summaryKind: MoneyKind = MoneyKind.DEFAULT
) {
    if (!summaryText.isNullOrBlank()) {
        DateGroupHeader(
            dateLabel = label,
            summaryText = summaryText,
            summaryKind = summaryKind,
            modifier = modifier.padding(top = 6.dp, bottom = 2.dp)
        )
    } else {
        val semantics = LocalNexusSemanticColors.current
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(NexusRadius.pill),
                color = semantics.tonalSurface
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Borderless elevated chat-style ledger bubble with a slim polarity accent strip
 * and crisp tabular MoneyAmountText (used across Customer Khata and Supplier pages).
 */
@Composable
fun LedgerChatBubble(
    isDebit: Boolean,
    alignEnd: Boolean,
    entryTypeLabel: String,
    paymentMode: String,
    amount: Double,
    runningBalanceAfter: Double,
    runningBalancePrefix: String,
    note: String,
    employeeName: String,
    createdAtMs: Long,
    currencySymbol: String,
    attachedBillLabel: String = "",
    attachedBillSubtext: String = "Tap to view bill",
    onOpenAttachedBill: (() -> Unit)? = null,
    attachmentPath: String = "",
    attachmentLabel: String = "",
    onOpenAttachmentPhoto: (() -> Unit)? = null,
    onReverseClick: (() -> Unit)? = null,
    testTag: String = ""
) {
    val semantics = LocalNexusSemanticColors.current
    val accentColor = if (isDebit) semantics.expense else semantics.income
    val accentContainer = if (isDebit) semantics.expenseContainer else semantics.incomeContainer
    val bubbleShape = RoundedCornerShape(
        topStart = NexusRadius.lg,
        topEnd = NexusRadius.lg,
        bottomStart = if (alignEnd) NexusRadius.lg else 5.dp,
        bottomEnd = if (alignEnd) 5.dp else NexusRadius.lg
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier),
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = bubbleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = NexusElevation.card,
            modifier = Modifier.widthIn(min = 216.dp, max = 312.dp)
        ) {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                if (!alignEnd) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .fillMaxHeight()
                            .padding(vertical = 10.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Header: direction badge + entry type + mode
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(NexusRadius.pill),
                                color = accentContainer
                            ) {
                                Text(
                                    text = "● $entryTypeLabel",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            if (paymentMode.isNotBlank()) {
                                Text(
                                    text = paymentMode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        Icon(
                            imageVector = if (isDebit) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Prominent tabular MoneyAmountText
                    MoneyAmountText(
                        amount = amount,
                        currencySymbol = currencySymbol,
                        kind = if (isDebit) MoneyKind.EXPENSE else MoneyKind.INCOME,
                        showSign = true,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )

                // Note / message body
                if (note.isNotBlank()) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Attached POS Bill / Supplier PO card (clickable)
                if (attachedBillLabel.isNotBlank() && onOpenAttachedBill != null) {
                    Surface(
                        onClick = onOpenAttachedBill,
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = semantics.tonalSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ledger_bill_attachment_${attachedBillLabel.lowercase().replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ReceiptLong,
                                    contentDescription = "Attached bill",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(7.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attachedBillLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = attachedBillSubtext,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Open attached bill",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Attached photo slip thumbnail (clickable)
                if (attachmentPath.isNotBlank() && onOpenAttachmentPhoto != null) {
                    val photoFile = remember(attachmentPath) { File(attachmentPath) }
                    Surface(
                        onClick = onOpenAttachmentPhoto,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ledger_photo_attachment")
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (photoFile.exists()) {
                                AsyncImage(
                                    model = photoFile,
                                    contentDescription = attachmentLabel.ifBlank { "Attached bill photo" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(126.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = attachmentLabel.ifBlank { "View slip" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.surface
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = attachmentLabel.ifBlank { "Attachment saved" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                    // Footer: timestamp, staff, running balance pill, optional reverse action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${formatLedgerTimeOnly(createdAtMs)} · $employeeName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(NexusRadius.xs),
                                color = semantics.tonalSurface
                            ) {
                                Text(
                                    text = "$runningBalancePrefix ${fmtLedgerMoney(currencySymbol, abs(runningBalanceAfter))}" +
                                        if (runningBalanceAfter < -0.01) " Adv" else "",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (onReverseClick != null) {
                            IconButton(onClick = onReverseClick) {
                                Icon(
                                    imageVector = Icons.Rounded.Undo,
                                    contentDescription = "Reverse entry",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                if (alignEnd) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .fillMaxHeight()
                            .padding(vertical = 10.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }
        }
    }
}

/**
 * Unified manual Credit / Debit entry composer dialog for both Customers and Suppliers.
 * Includes date/time picking, payment mode chips, reference/bill #, note, and zero-permission Photo Picker attachment.
 */
@Composable
fun ManualLedgerEntryDialog(
    partyName: String,
    isSupplier: Boolean,
    initialIsDebit: Boolean,
    currentBalance: Double,
    currencySymbol: String,
    creditLimit: Double = 0.0,
    canOverrideLimit: Boolean = true,
    onSubmit: (
        isDebit: Boolean,
        amount: Double,
        mode: String,
        refNo: String,
        note: String,
        entryType: String,
        createdAtMs: Long,
        attachmentPath: String,
        attachmentLabel: String,
        overrideLimit: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantics = LocalNexusSemanticColors.current

    var isDebit by remember { mutableStateOf(initialIsDebit) }
    var amountText by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(if (initialIsDebit) "CREDIT" else "UPI") }
    var refNo by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var isAdvance by remember { mutableStateOf(false) }
    var overrideChecked by remember { mutableStateOf(false) }
    var entryTimestampMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var attachmentPath by remember { mutableStateOf("") }
    var attachmentLabel by remember { mutableStateOf("") }
    var attaching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val attachmentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attaching = true
            scope.launch {
                LedgerAttachmentStorage.saveFromUri(context, uri, partyName.take(12))
                    .onSuccess { path ->
                        attachmentPath = path
                        if (attachmentLabel.isBlank()) {
                            attachmentLabel = if (isDebit) "Bill photo" else "Payment slip"
                        }
                    }
                    .onFailure { error = it.message ?: "Unable to attach image." }
                attaching = false
            }
        }
    }

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val projected = if (isDebit) currentBalance + parsedAmount else currentBalance - parsedAmount
    val exceedsLimit = !isSupplier && isDebit && creditLimit > 0.0 && projected > creditLimit

    fun openDateTimePicker() {
        val cal = Calendar.getInstance().apply { timeInMillis = entryTimestampMs }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                cal.set(Calendar.YEAR, year)
                cal.set(Calendar.MONTH, month)
                cal.set(Calendar.DAY_OF_MONTH, day)
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        cal.set(Calendar.HOUR_OF_DAY, hour)
                        cal.set(Calendar.MINUTE, minute)
                        entryTimestampMs = cal.timeInMillis
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    false
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    val debitTitle = if (isSupplier) "Bill / Debit (+Due)" else "You Gave (Debit)"
    val creditTitle = if (isSupplier) "You Paid (Credit)" else "You Got (Credit)"

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 700.dp)
                .testTag("manual_ledger_entry_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDebit) debitTitle else creditTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isDebit) MaterialTheme.colorScheme.error else semantics.success
                        )
                        Text(
                            text = "$partyName · Current ${fmtLedgerMoney(currencySymbol, abs(currentBalance))}" +
                                if (currentBalance < -0.01) " Adv" else if (currentBalance > 0.01) " Due" else " Settled",
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close dialog")
                    }
                }

                // Segmented Debit / Credit selector inside borderless tonal track
                Surface(
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = semantics.tonalSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth().padding(4.dp)
                    ) {
                        Surface(
                            onClick = {
                                isDebit = true
                                if (mode == "UPI" || mode == "CASH" || mode == "BANK" || mode == "CARD") mode = "CREDIT"
                            },
                            shape = RoundedCornerShape(NexusRadius.sm),
                            color = if (isDebit) semantics.expenseContainer else Color.Transparent,
                            shadowElevation = if (isDebit) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("manual_entry_debit_toggle")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (isDebit) semantics.expense else MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Debit (+)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDebit) semantics.expense else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                isDebit = false
                                if (mode == "CREDIT") mode = "UPI"
                            },
                            shape = RoundedCornerShape(NexusRadius.sm),
                            color = if (!isDebit) semantics.incomeContainer else Color.Transparent,
                            shadowElevation = if (!isDebit) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("manual_entry_credit_toggle")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (!isDebit) semantics.income else MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Credit (−)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!isDebit) semantics.income else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                NexusTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = "Amount ($currencySymbol) *",
                    infoText = if (isDebit) "Adds to the unpaid balance." else "Reduces the unpaid balance.",
                    infoExample = "1250.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    inputTestTag = "manual_entry_amount_input",
                    modifier = Modifier.fillMaxWidth()
                )

                if (!isDebit && currentBalance > 0.01) {
                    val halfBalance = ((currentBalance / 2.0) * 100.0).toLong() / 100.0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CapsuleFilterChip(
                            selected = amountText == NexusFormatters.formatDecimal2(currentBalance),
                            onClick = {
                                amountText = NexusFormatters.formatDecimal2(currentBalance)
                                error = null
                            },
                            label = "Full Due (${fmtLedgerMoney(currencySymbol, currentBalance)})",
                            modifier = Modifier.testTag("manual_entry_full_due_chip")
                        )
                        if (halfBalance > 1.0) {
                            CapsuleFilterChip(
                                selected = amountText == NexusFormatters.formatDecimal2(halfBalance),
                                onClick = {
                                    amountText = NexusFormatters.formatDecimal2(halfBalance)
                                    error = null
                                },
                                label = "Half (${fmtLedgerMoney(currencySymbol, halfBalance)})",
                                modifier = Modifier.testTag("manual_entry_half_due_chip")
                            )
                        }
                    }
                }

                // Payment Mode chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val modes = if (isDebit) listOf("CREDIT", "MANUAL", "ADJUST", "CASH") else listOf("UPI", "CASH", "BANK", "CARD", "ADJUST")
                    modes.forEach { m ->
                        CapsuleFilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = m
                        )
                    }
                }

                if (!isSupplier && !isDebit) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isAdvance, onCheckedChange = { isAdvance = it })
                        Text("Record as advance deposit", style = MaterialTheme.typography.bodySmall)
                    }
                }

                NexusTextField(
                    value = refNo,
                    onValueChange = { refNo = it.uppercase() },
                    label = if (isDebit) "Bill / Invoice # (optional)" else "Receipt / UTR # (optional)",
                    infoText = "Optional bill or transaction reference number.",
                    infoExample = if (isDebit) "BILL-204" else "UTR429081",
                    inputTestTag = "manual_entry_ref_input",
                    modifier = Modifier.fillMaxWidth()
                )

                NexusTextField(
                    value = note,
                    onValueChange = { note = it; error = null },
                    label = "Message / Note",
                    infoText = "Shown inside the transaction bubble.",
                    infoExample = if (isDebit) "Goods delivered on credit" else "Received via PhonePe",
                    inputTestTag = "manual_entry_note_input",
                    modifier = Modifier.fillMaxWidth()
                )

                // Date & Time picker row
                Surface(
                    onClick = ::openDateTimePicker,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_entry_datetime_picker")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = NexusFormatters.formatDateTimeFull(entryTimestampMs),
                                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(Icons.Rounded.Schedule, contentDescription = "Change date and time", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Bill / Slip Photo Attachment Card (zero-permission Photo Picker)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (attachmentPath.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = File(attachmentPath),
                                contentDescription = "Attached photo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attachmentLabel.ifBlank { "Bill attached" },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Saved inside this transaction bubble",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { attachmentPath = ""; attachmentLabel = "" }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove attachment", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !attaching) {
                                    attachmentPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("manual_entry_attach_photo_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (attaching) "Attaching photo…" else "Attach bill / receipt photo",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Optional · stored privately on device",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (exceedsLimit) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Projected due ${fmtLedgerMoney(currencySymbol, projected)} exceeds credit limit (${fmtLedgerMoney(currencySymbol, creditLimit)}).",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (canOverrideLimit) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = overrideChecked, onCheckedChange = { overrideChecked = it })
                                    Text("Approve limit override", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            } else {
                                Text("Manager or Owner approval required.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull()
                        when {
                            amt == null || amt <= 0.0 -> error = "Enter a valid amount greater than zero."
                            exceedsLimit && (!canOverrideLimit || !overrideChecked) -> error = "Credit limit exceeded."
                            else -> {
                                val resolvedType = when {
                                    isSupplier && isDebit && mode == "ADJUST" -> "ADJUSTMENT"
                                    isSupplier && isDebit -> "MANUAL_BILL"
                                    isSupplier && !isDebit && mode == "ADJUST" -> "ADJUSTMENT"
                                    isSupplier -> "PAYMENT"
                                    !isSupplier && isDebit && mode == "ADJUST" -> "ADJUSTMENT"
                                    !isSupplier && isDebit -> "SALE_CREDIT"
                                    !isSupplier && !isDebit && mode == "ADJUST" -> "ADJUSTMENT"
                                    !isSupplier && isAdvance -> "ADVANCE"
                                    else -> "PAYMENT"
                                }
                                onSubmit(
                                    isDebit,
                                    amt,
                                    mode,
                                    refNo,
                                    note,
                                    resolvedType,
                                    entryTimestampMs,
                                    attachmentPath,
                                    attachmentLabel,
                                    overrideChecked
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDebit) semantics.expense else semantics.income,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    shape = RoundedCornerShape(NexusRadius.md),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("manual_entry_submit_button")
                ) {
                    Text(
                        text = if (isDebit) "Post Debit ${if (parsedAmount > 0) fmtLedgerMoney(currencySymbol, parsedAmount) else ""}".trim()
                        else "Post Credit ${if (parsedAmount > 0) fmtLedgerMoney(currencySymbol, parsedAmount) else ""}".trim(),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun LedgerAttachmentViewerDialog(
    path: String,
    label: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.92f))
                .clickable(onClick = onDismiss)
        ) {
            AsyncImage(
                model = File(path),
                contentDescription = label.ifBlank { "Attached bill photo" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
            ) {
                Text(
                    text = label.ifBlank { "Bill Attachment" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 34.dp, end = 12.dp)
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close photo viewer", modifier = Modifier.padding(8.dp))
                }
            }
        }
    }
}

@Composable
fun SupplierPoBillDialog(
    po: PurchaseOrderEntity,
    items: List<PurchaseOrderItemEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = semantics.paperBackground,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .testTag("supplier_po_bill_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = po.poNumber,
                            style = MaterialTheme.typography.titleLarge.merge(MonoTabularStyle),
                            fontWeight = FontWeight.Bold,
                            color = semantics.paperInk
                        )
                        Text(
                            text = "${po.supplierName} · ${NexusFormatters.formatDateTimeFull(po.createdAtMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantics.paperMuted
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(NexusRadius.pill),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "● ${po.status}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                HorizontalDivider(color = semantics.paperMuted.copy(alpha = 0.25f))
                if (items.isEmpty()) {
                    Text(
                        text = "No line items stored for this PO.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantics.paperMuted
                    )
                } else {
                    items.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.productName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = semantics.paperInk
                                )
                                Text(
                                    text = "${WeightUnitHelper.formatQty(item.orderedQty)} × ${fmtLedgerMoney(currencySymbol, item.unitCost)}",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                                    color = semantics.paperMuted
                                )
                            }
                            Text(
                                text = fmtLedgerMoney(currencySymbol, item.orderedQty * item.unitCost),
                                style = MaterialTheme.typography.bodyMedium.merge(MonoTabularStyle),
                                fontWeight = FontWeight.SemiBold,
                                color = semantics.paperInk
                            )
                        }
                    }
                }
                HorizontalDivider(color = semantics.paperMuted.copy(alpha = 0.25f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total Bill", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = semantics.paperInk)
                    Text(
                        text = fmtLedgerMoney(currencySymbol, po.totalAmount),
                        style = MaterialTheme.typography.titleLarge.merge(MonoTabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = semantics.paperInk
                    )
                }
                if (po.notes.isNotBlank()) {
                    Text(
                        text = "Notes: ${po.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantics.paperMuted
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}

fun fmtLedgerMoney(symbol: String, value: Double): String =
    com.example.core.util.NexusFormatters.formatMoneyGrouped(symbol, value)
