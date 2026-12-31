package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.automation.MessageDispatcher
import com.example.core.automation.SmsDispatchResult
import com.example.core.automation.UpiLinkBuilder
import com.example.core.config.AutomationSettings
import com.example.core.config.ReminderTone
import com.example.core.data.CustomerAgeingSummary
import com.example.core.database.CreditReminderEntity
import com.example.core.database.CustomerEntity
import com.example.core.security.LoyaltyQrEngine
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusSegmentedControl
import com.example.ui.components.NexusStatusTag
import com.example.ui.components.NexusTagTone
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.core.util.NexusFormatters
import java.util.Date
import java.util.Locale

@Composable
fun CustomerPaymentRequestSheet(
    customer: CustomerEntity,
    amountDue: Double,
    overdueDays: Int,
    shopName: String,
    shopPhone: String = "",
    currencyCode: String,
    currencySymbol: String,
    settings: AutomationSettings,
    onCheckCooldown: suspend () -> CreditReminderEntity?,
    onLogReminder: suspend (message: String, channel: String, upiLink: String, status: String, error: String) -> String?,
    onUpdateReminderStatus: (reminderId: String, status: String, error: String) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantics = LocalNexusSemanticColors.current

    var tone by remember { mutableStateOf(if (overdueDays > 0) ReminderTone.OVERDUE else ReminderTone.POLITE) }
    var recentReminder by remember { mutableStateOf<CreditReminderEntity?>(null) }

    LaunchedEffect(customer.id) {
        recentReminder = onCheckCooldown()
    }

    val upiLink = remember(settings.upiVpa, settings.upiPayeeName, shopName, amountDue, currencyCode, customer.customerCode) {
        UpiLinkBuilder.buildPayUri(
            vpa = settings.upiVpa,
            payeeName = settings.upiPayeeName.ifBlank { shopName },
            amount = amountDue,
            currencyCode = currencyCode,
            note = "Khata ${customer.customerCode}"
        )
    }

    val qrBitmap = remember(upiLink) {
        if (upiLink.isNotBlank()) LoyaltyQrEngine.generateQrBitmap(upiLink, 380) else null
    }

    val dueLabel = remember(overdueDays) {
        if (overdueDays > 0) "${overdueDays}d overdue" else "Due soon"
    }

    var messageText by remember(tone, upiLink) {
        mutableStateOf(
            settings.renderReminderMessage(
                tone = tone,
                shopName = shopName,
                customerName = customer.name,
                customerCompany = customer.companyName,
                currencySymbol = currencySymbol,
                amountDue = amountDue,
                dueDateText = dueLabel,
                upiLink = upiLink,
                shopPhone = shopPhone,
                customerCode = customer.customerCode,
                customerPhone = customer.phone,
                creditLimit = customer.creditLimit,
                overdueDays = overdueDays
            )
        )
    }

    var sendingSms by remember { mutableStateOf(false) }

    fun executeBackgroundSms() {
        sendingSms = true
        scope.launch {
            val remId = onLogReminder(messageText, "SMS_AUTO", upiLink, "SENDING", "")
            val result = MessageDispatcher.sendSmsBackground(
                context = context,
                phone = customer.phone,
                message = messageText,
                defaultCountryCode = settings.defaultCountryCode,
                onSentResult = { ok, err ->
                    if (remId != null) {
                        onUpdateReminderStatus(remId, if (ok) "SENT" else "FAILED", err)
                    }
                    onShowMessage(if (ok) "SMS sent to ${customer.name}!" else "SMS failed: $err")
                },
                onDelivered = {
                    if (remId != null) onUpdateReminderStatus(remId, "DELIVERED", "")
                }
            )
            sendingSms = false
            when (result) {
                is SmsDispatchResult.Dispatched -> {
                    onShowMessage("Sending background SMS (${result.partCount} part${if (result.partCount == 1) "" else "s"})...")
                    onDismiss()
                }
                is SmsDispatchResult.PermissionRequired -> {
                    if (remId != null) onUpdateReminderStatus(remId, "FAILED", result.message)
                    if (settings.smsManualComposerEnabled) {
                        onShowMessage("Permission denied — opening pre-filled SMS composer.")
                        MessageDispatcher.openSmsComposerFallback(context, customer.phone, messageText)
                    } else {
                        onShowMessage("SMS permission denied. Enable Manual SMS app fallback in Settings to compose manually.")
                    }
                }
                is SmsDispatchResult.NoTelephony -> {
                    if (remId != null) onUpdateReminderStatus(remId, "SHARED", result.message)
                    if (settings.smsManualComposerEnabled) {
                        onShowMessage("No cellular radio — opened SMS / share fallback.")
                        MessageDispatcher.openSmsComposerFallback(context, customer.phone, messageText)
                    } else {
                        onShowMessage("No cellular SMS radio available on this device.")
                    }
                }
                is SmsDispatchResult.Failed -> {
                    if (remId != null) onUpdateReminderStatus(remId, "FAILED", result.reason)
                    onShowMessage("SMS error: ${result.reason}")
                }
            }
        }
    }

    val smsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            executeBackgroundSms()
        } else {
            if (settings.smsManualComposerEnabled) {
                onShowMessage("SMS permission denied — opening SMS app instead.")
                MessageDispatcher.openSmsComposerFallback(context, customer.phone, messageText)
                scope.launch { onLogReminder(messageText, "SMS_INTENT", upiLink, "SHARED", "Permission denied") }
            } else {
                onShowMessage("SMS permission denied.")
                scope.launch { onLogReminder(messageText, "SMS_AUTO", upiLink, "FAILED", "Permission denied") }
            }
        }
    }

    FullPageFormScaffold(
        title = "Payment Request",
        subtitle = "${customer.name} · Due $currencySymbol${fmtReq(amountDue)}",
        onBackClick = onDismiss,
        topBarTestTag = "payment_req_back_button",
        bottomBar = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (settings.shareSheetServiceEnabled) {
                    OutlinedButton(
                        onClick = {
                            MessageDispatcher.openShareSheet(context, messageText, "Send Payment Request")
                            scope.launch { onLogReminder(messageText, "SHARE", upiLink, "SHARED", "") }
                            onDismiss()
                        },
                        modifier = Modifier.weight(0.8f).testTag("payment_req_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share payment request", modifier = Modifier.size(18.dp))
                    }
                }
                if (settings.smsRemindersEnabled) {
                    OutlinedButton(
                        enabled = !sendingSms && customer.phone.filter(Char::isDigit).length >= 6,
                        onClick = {
                            if (MessageDispatcher.hasSendSmsPermission(context)) executeBackgroundSms()
                            else smsPermLauncher.launch(Manifest.permission.SEND_SMS)
                        },
                        modifier = Modifier.weight(1.3f).testTag("payment_req_auto_sms_button")
                    ) {
                        Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (sendingSms) "Sending..." else "Auto SMS", maxLines = 1)
                    }
                }
                if (settings.whatsappServiceEnabled) {
                    NexusPrimaryButton(
                        text = "WhatsApp",
                        fullWidth = false,
                        height = 48.dp,
                        leadingIcon = Icons.Rounded.Chat,
                        onClick = {
                            MessageDispatcher.openWhatsApp(context, customer.phone, messageText, settings.defaultCountryCode)
                            scope.launch { onLogReminder(messageText, "WHATSAPP_INTENT", upiLink, "SHARED", "") }
                            onShowMessage("Opened WhatsApp for ${customer.name}")
                            onDismiss()
                        },
                        modifier = Modifier.weight(1.35f).testTag("payment_req_whatsapp_button")
                    )
                }
                if (!settings.shareSheetServiceEnabled && !settings.smsRemindersEnabled && !settings.whatsappServiceEnabled) {
                    Text(
                        text = "All messaging services are disabled in Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(vertical = 8.dp)
                    )
                    TextButton(onClick = onOpenSettings) {
                        Text("Settings")
                    }
                }
            }
        }
    ) {
        // Recipient Header with slim polarity accent strip (borderless)
        val recipientAccent = if (overdueDays > 0) semantics.expense else semantics.warning
        Surface(
            shape = RoundedCornerShape(NexusRadius.lg),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = NexusElevation.card,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .padding(vertical = 12.dp)
                        .clip(CircleShape)
                        .background(recipientAccent)
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NexusInitialAvatar(name = customer.name, photoPath = customer.photoPath, size = 46.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(customer.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            customer.phone.ifBlank { "No phone number — add mobile for Auto SMS" },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (customer.phone.isBlank()) semantics.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        MoneyAmountText(
                            amount = amountDue,
                            currencySymbol = currencySymbol,
                            kind = if (overdueDays > 0) MoneyKind.EXPENSE else MoneyKind.WARNING,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        NexusStatusTag(
                            label = dueLabel,
                            tone = if (overdueDays > 0) NexusTagTone.ERROR else NexusTagTone.WARNING
                        )
                    }
                }
            }
        }

        // Cooldown Warning (left-accented tonal strip)
        recentReminder?.let { prev ->
            Surface(
                shape = RoundedCornerShape(NexusRadius.md),
                color = semantics.warningContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(semantics.warning)
                    )
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = semantics.warning, modifier = Modifier.size(18.dp))
                        Text(
                            "Already reminded (${prev.status}) on ${NexusFormatters.formatDateTimeShort(prev.createdAtMs)}. Cooldown: ${settings.reminderCooldownHours}h.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Tone & Editable Message
        FormSectionCard(
            icon = Icons.Rounded.Chat,
            title = "Message Tone & Preview",
            subtitle = "Auto SMS sends silently in background with no Enter key needed"
        ) {
            NexusSegmentedControl(
                options = ReminderTone.entries.map { it to it.label },
                selectedOption = tone,
                onSelect = { tone = it },
                testTagPrefix = "payment_req_tone"
            )
            NexusTextField(
                value = messageText,
                onValueChange = { messageText = it },
                label = "Outgoing Message",
                infoText = "You can tweak this text before sending via Auto SMS, WhatsApp, or Share.",
                infoExample = "Please pay before Friday.",
                singleLine = false,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Embedded UPI Link & QR Preview
        FormSectionCard(
            icon = Icons.Rounded.QrCode2,
            title = "UPI Payment Link & QR",
            subtitle = if (upiLink.isNotBlank()) "Customers can scan or tap to pay instantly" else "Add Store UPI ID to embed one-tap payment links"
        ) {
            if (upiLink.isBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "No valid UPI ID configured yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Configure UPI")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (qrBitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = Color.White,
                            shadowElevation = 2.dp
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "UPI payment QR code",
                                modifier = Modifier.size(96.dp).padding(6.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(settings.upiVpa, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            upiLink,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cb?.setPrimaryClip(ClipData.newPlainText("UPI Link", upiLink))
                            onShowMessage("UPI link copied")
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI link", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                OutlinedButton(
                    onClick = {
                        UpiLinkBuilder.openPaymentApp(context, upiLink)
                            .onFailure { onShowMessage(it.message ?: "No UPI app found on this device.") }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_req_open_upi_app_button")
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open in UPI Payment App")
                }
            }
        }
    }
}

private enum class BatchFilter(val label: String) {
    ALL_DUE("All Due"),
    OVERDUE("Overdue Only")
}

private data class BatchItemState(
    val status: String = "IDLE", // IDLE, QUEUED, SENDING, SENT, DELIVERED, SHARED, FAILED, SKIPPED
    val error: String = ""
)

@Composable
fun BatchPaymentRequestSheet(
    customers: List<CustomerEntity>,
    balances: Map<String, Double>,
    ageingMap: Map<String, CustomerAgeingSummary>,
    shopName: String,
    shopPhone: String = "",
    currencyCode: String,
    currencySymbol: String,
    settings: AutomationSettings,
    onCheckCooldown: suspend (String) -> CreditReminderEntity?,
    onLogReminder: suspend (CustomerEntity, Double, String, String, String, String, String) -> String?,
    onUpdateReminderStatus: (String, String, String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantics = LocalNexusSemanticColors.current

    var filter by remember { mutableStateOf(BatchFilter.OVERDUE) }
    var tone by remember { mutableStateOf(ReminderTone.POLITE) }
    var isRunningSms by remember { mutableStateOf(false) }
    var waQueueIndex by remember { mutableIntStateOf(-1) }

    val candidates = remember(customers, balances, ageingMap, filter) {
        customers.filter { c ->
            val due = balances[c.id] ?: 0.0
            val overdue = (ageingMap[c.id]?.overdueAmount ?: 0.0) > 0.01
            due > 0.01 && (filter == BatchFilter.ALL_DUE || overdue)
        }.sortedByDescending { balances[it.id] ?: 0.0 }
    }

    val selectedMap = remember(candidates) {
        mutableStateMapOf<String, Boolean>().apply {
            candidates.forEach { put(it.id, it.phone.filter(Char::isDigit).length >= 6 && it.reminderConsent) }
        }
    }
    val itemStates = remember { mutableStateMapOf<String, BatchItemState>() }

    val selectedList = candidates.filter { selectedMap[it.id] == true }
    val doneCount = selectedList.count {
        itemStates[it.id]?.status in setOf("SENT", "DELIVERED", "SHARED", "FAILED", "SKIPPED")
    }

    fun buildPayload(c: CustomerEntity): Pair<String, String> {
        val due = balances[c.id] ?: 0.0
        val days = ageingMap[c.id]?.oldestOpenAgeDays ?: 0
        val upi = UpiLinkBuilder.buildPayUri(
            vpa = settings.upiVpa,
            payeeName = settings.upiPayeeName.ifBlank { shopName },
            amount = due,
            currencyCode = currencyCode,
            note = "Khata ${c.customerCode}"
        )
        val msg = settings.renderReminderMessage(
            tone = tone,
            shopName = shopName,
            customerName = c.name,
            customerCompany = c.companyName,
            currencySymbol = currencySymbol,
            amountDue = due,
            dueDateText = if (days > 0) "${days}d open" else "due soon",
            upiLink = upi,
            shopPhone = shopPhone,
            customerCode = c.customerCode,
            customerPhone = c.phone,
            creditLimit = c.creditLimit,
            overdueDays = days
        )
        return msg to upi
    }

    fun startBatchSms() {
        if (selectedList.isEmpty() || isRunningSms) return
        isRunningSms = true
        scope.launch {
            selectedList.forEach { itemStates[it.id] = BatchItemState("QUEUED") }
            for (cust in selectedList) {
                val recent = onCheckCooldown(cust.id)
                if (recent != null) {
                    itemStates[cust.id] = BatchItemState("SKIPPED", "Cooldown (${settings.reminderCooldownHours}h)")
                    continue
                }
                val due = balances[cust.id] ?: 0.0
                val (msg, upi) = buildPayload(cust)
                itemStates[cust.id] = BatchItemState("SENDING")
                val remId = onLogReminder(cust, due, msg, "SMS_AUTO", upi, "SENDING", "")

                val res = MessageDispatcher.sendSmsBackground(
                    context = context,
                    phone = cust.phone,
                    message = msg,
                    defaultCountryCode = settings.defaultCountryCode,
                    onSentResult = { ok, err ->
                        itemStates[cust.id] = BatchItemState(if (ok) "SENT" else "FAILED", err)
                        if (remId != null) onUpdateReminderStatus(remId, if (ok) "SENT" else "FAILED", err)
                    },
                    onDelivered = {
                        itemStates[cust.id] = BatchItemState("DELIVERED")
                        if (remId != null) onUpdateReminderStatus(remId, "DELIVERED", "")
                    }
                )
                when (res) {
                    is SmsDispatchResult.Dispatched -> {
                        if (itemStates[cust.id]?.status == "SENDING") {
                            itemStates[cust.id] = BatchItemState("SENT")
                        }
                    }
                    is SmsDispatchResult.PermissionRequired -> {
                        itemStates[cust.id] = BatchItemState("FAILED", "Permission denied")
                        if (remId != null) onUpdateReminderStatus(remId, "FAILED", res.message)
                        break
                    }
                    is SmsDispatchResult.NoTelephony -> {
                        itemStates[cust.id] = BatchItemState("FAILED", "No cellular SMS")
                        if (remId != null) onUpdateReminderStatus(remId, "FAILED", res.message)
                        break
                    }
                    is SmsDispatchResult.Failed -> {
                        itemStates[cust.id] = BatchItemState("FAILED", res.reason)
                        if (remId != null) onUpdateReminderStatus(remId, "FAILED", res.reason)
                    }
                }
                delay(900L) // Safe sequential pacing to prevent carrier throttling
            }
            isRunningSms = false
            onShowMessage("Batch SMS queue finished.")
        }
    }

    val batchSmsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startBatchSms()
        else onShowMessage("SEND_SMS permission is required for silent batch SMS.")
    }

    FullPageFormScaffold(
        title = "Batch Payment Requests",
        subtitle = "Silent background SMS queue or guided WhatsApp sequence",
        onBackClick = onDismiss,
        topBarTestTag = "batch_req_back_button",
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isRunningSms || doneCount > 0) {
                    val progress = if (selectedList.isEmpty()) 0f else (doneCount.toFloat() / selectedList.size.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "$doneCount of ${selectedList.size} processed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (settings.whatsappServiceEnabled) {
                        OutlinedButton(
                            enabled = selectedList.isNotEmpty() && !isRunningSms,
                            onClick = {
                                val nextIdx = if (waQueueIndex + 1 < selectedList.size) waQueueIndex + 1 else 0
                                waQueueIndex = nextIdx
                                val target = selectedList[nextIdx]
                                val (msg, upi) = buildPayload(target)
                                MessageDispatcher.openWhatsApp(context, target.phone, msg, settings.defaultCountryCode)
                                itemStates[target.id] = BatchItemState("SHARED")
                                scope.launch {
                                    onLogReminder(target, balances[target.id] ?: 0.0, msg, "WHATSAPP_INTENT", upi, "SHARED", "")
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("batch_wa_next_button")
                        ) {
                            Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (waQueueIndex >= 0 && waQueueIndex + 1 < selectedList.size) {
                                    "WA Next (${waQueueIndex + 2}/${selectedList.size})"
                                } else "WA Queue",
                                maxLines = 1
                            )
                        }
                    }
                    if (settings.smsRemindersEnabled) {
                        NexusPrimaryButton(
                            text = if (isRunningSms) "Sending..." else "Auto SMS All (${selectedList.size})",
                            enabled = selectedList.isNotEmpty() && !isRunningSms,
                            fullWidth = false,
                            height = 48.dp,
                            leadingIcon = Icons.Rounded.Sms,
                            onClick = {
                                if (MessageDispatcher.hasSendSmsPermission(context)) startBatchSms()
                                else batchSmsPermLauncher.launch(Manifest.permission.SEND_SMS)
                            },
                            modifier = Modifier.weight(1.25f).testTag("batch_auto_sms_button")
                        )
                    }
                    if (!settings.whatsappServiceEnabled && !settings.smsRemindersEnabled) {
                        Text(
                            text = "Reminder SMS and WhatsApp are disabled in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }
    ) {
        FormSectionCard(
            icon = Icons.Rounded.Sms,
            title = "Filter & Tone",
            subtitle = "Cooldown skips customers already reminded in the last ${settings.reminderCooldownHours}h"
        ) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BatchFilter.entries.forEach { f ->
                    CapsuleFilterChip(label = f.label, selected = filter == f, onClick = { filter = f; waQueueIndex = -1 })
                }
            }
            NexusSegmentedControl(
                options = ReminderTone.entries.map { it to it.label },
                selectedOption = tone,
                onSelect = { tone = it },
                testTagPrefix = "batch_tone"
            )
            if (candidates.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { candidates.forEach { if (it.phone.filter(Char::isDigit).length >= 6) selectedMap[it.id] = true } },
                        shape = RoundedCornerShape(NexusRadius.md)
                    ) {
                        Text("Select Valid")
                    }
                    TextButton(
                        onClick = { candidates.forEach { selectedMap[it.id] = false } },
                        shape = RoundedCornerShape(NexusRadius.md)
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        if (candidates.isEmpty()) {
            InsetSectionCard {
                Text(
                    "No customers match this filter right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            InsetSectionCard {
                candidates.forEachIndexed { idx, cust ->
                    val due = balances[cust.id] ?: 0.0
                    val hasPhone = cust.phone.filter(Char::isDigit).length >= 6
                    val state = itemStates[cust.id]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = selectedMap[cust.id] == true,
                            enabled = hasPhone && !isRunningSms,
                            onCheckedChange = { selectedMap[cust.id] = it }
                        )
                        NexusInitialAvatar(name = cust.name, photoPath = cust.photoPath, size = 38.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cust.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (hasPhone) cust.phone else "No valid phone",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasPhone) MaterialTheme.colorScheme.onSurfaceVariant else semantics.expense
                            )
                            if (state != null && state.error.isNotBlank()) {
                                Text(state.error, style = MaterialTheme.typography.labelSmall, color = semantics.expense)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            MoneyAmountText(
                                amount = due,
                                currencySymbol = currencySymbol,
                                kind = MoneyKind.WARNING,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            if (state != null && state.status != "IDLE") {
                                val tagTone = when (state.status) {
                                    "SENT", "DELIVERED", "SHARED" -> NexusTagTone.SUCCESS
                                    "FAILED" -> NexusTagTone.ERROR
                                    "SKIPPED", "SENDING" -> NexusTagTone.WARNING
                                    else -> NexusTagTone.NEUTRAL
                                }
                                NexusStatusTag(state.status, tagTone)
                            }
                        }
                    }
                    if (idx < candidates.lastIndex) {
                        InsetRowDivider(startIndent = 64.dp, endIndent = 14.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentReceiptShareDialog(
    customer: CustomerEntity,
    amountPaid: Double,
    paymentMode: String,
    remainingBalance: Double,
    shopName: String,
    shopPhone: String = "",
    currencySymbol: String,
    settings: AutomationSettings,
    onLogReceipt: (String, String, String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantics = LocalNexusSemanticColors.current
    val message = remember(customer, amountPaid, paymentMode, remainingBalance, shopName, shopPhone, settings) {
        settings.renderReceiptMessage(
            shopName = shopName,
            customerName = customer.name,
            customerCompany = customer.companyName,
            currencySymbol = currencySymbol,
            amountPaid = amountPaid,
            paymentMode = paymentMode,
            remainingBalance = remainingBalance,
            shopPhone = shopPhone,
            customerCode = customer.customerCode,
            customerPhone = customer.phone
        )
    }

    val smsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            MessageDispatcher.sendSmsBackground(context, customer.phone, message, settings.defaultCountryCode)
            onLogReceipt(message, "RECEIPT_SMS", "SENT")
            onShowMessage("Thank-you SMS sent to ${customer.name}")
            onDismiss()
        } else if (settings.smsManualComposerEnabled) {
            MessageDispatcher.openSmsComposerFallback(context, customer.phone, message)
            onLogReceipt(message, "RECEIPT_SMS", "SHARED")
            onDismiss()
        } else {
            onShowMessage("SMS permission denied.")
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = semantics.success)
                Text("Payment Collected!")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Send a quick thank-you receipt to ${customer.name}?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = semantics.tonalSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(semantics.income)
                        )
                        Text(message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (settings.smsPaymentReceiptEnabled) {
                        OutlinedButton(
                            enabled = customer.phone.filter(Char::isDigit).length >= 6,
                            onClick = {
                                if (MessageDispatcher.hasSendSmsPermission(context)) {
                                    MessageDispatcher.sendSmsBackground(context, customer.phone, message, settings.defaultCountryCode)
                                    onLogReceipt(message, "RECEIPT_SMS", "SENT")
                                    onShowMessage("Thank-you SMS sent to ${customer.name}")
                                    onDismiss()
                                } else {
                                    smsPermLauncher.launch(Manifest.permission.SEND_SMS)
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("receipt_dialog_sms_button")
                        ) {
                            Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SMS")
                        }
                    }
                    if (settings.whatsappServiceEnabled) {
                        Button(
                            onClick = {
                                MessageDispatcher.openWhatsApp(context, customer.phone, message, settings.defaultCountryCode)
                                onLogReceipt(message, "RECEIPT_WA", "SHARED")
                                onDismiss()
                            },
                            modifier = Modifier.weight(1.2f).testTag("receipt_dialog_whatsapp_button")
                        ) {
                            Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp")
                        }
                    }
                    if (!settings.smsPaymentReceiptEnabled && !settings.whatsappServiceEnabled) {
                        Text(
                            text = "Receipt SMS and WhatsApp are disabled in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

private fun fmtReq(v: Double): String =
    com.example.core.util.NexusFormatters.formatDecimal2(v)
