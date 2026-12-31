package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.automation.MessageDispatcher
import com.example.core.automation.UpiLinkBuilder
import com.example.core.config.AutomationSettings
import com.example.core.config.CreditSmsPreset
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.FormSectionCard
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius

@Composable
fun CreditSmsSettingsCard(
    businessName: String,
    currencyCode: String,
    currencySymbol: String,
    current: AutomationSettings,
    shopPhone: String = "",
    onSave: (AutomationSettings) -> Unit
) {
    val context = LocalContext.current
    val semantics = LocalNexusSemanticColors.current

    var hasSmsPermission by remember {
        mutableStateOf(MessageDispatcher.hasSendSmsPermission(context))
    }
    val hasTelephony = remember {
        runCatching { MessageDispatcher.hasTelephony(context) }.getOrDefault(false)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSmsPermission = granted
    }

    var enabled by remember(current) { mutableStateOf(current.autoCreditSmsEnabled) }
    var onPartial by remember(current) { mutableStateOf(current.autoCreditSmsOnPartial) }
    var onManualKhata by remember(current) { mutableStateOf(current.autoCreditSmsManualKhata) }
    var includeUpi by remember(current) { mutableStateOf(current.autoCreditSmsIncludeUpi) }
    var smsRemindersEnabled by remember(current) { mutableStateOf(current.smsRemindersEnabled) }
    var smsPaymentReceiptEnabled by remember(current) { mutableStateOf(current.smsPaymentReceiptEnabled) }
    var whatsappServiceEnabled by remember(current) { mutableStateOf(current.whatsappServiceEnabled) }
    var smsManualComposerEnabled by remember(current) { mutableStateOf(current.smsManualComposerEnabled) }
    var shareSheetServiceEnabled by remember(current) { mutableStateOf(current.shareSheetServiceEnabled) }
    var minAmount by remember(current) {
        mutableStateOf(
            if (current.autoCreditSmsMinAmount > 0.0) current.autoCreditSmsMinAmount.toString() else "0"
        )
    }
    var defaultPresetId by remember(current) { mutableStateOf(current.defaultCreditSmsPresetId) }
    var editingPresetId by remember(current) { mutableStateOf(current.defaultCreditSmsPresetId) }
    var workingSettings by remember(current) { mutableStateOf(current) }
    var showPresetEditor by remember { mutableStateOf(false) }

    val presetOptions = remember(workingSettings) { workingSettings.allCreditSmsPresetOptions() }
    val activeEditingOption = remember(presetOptions, editingPresetId) {
        presetOptions.firstOrNull { it.id.equals(editingPresetId, ignoreCase = true) }
            ?: presetOptions.first()
    }
    var editingTemplateText by remember(activeEditingOption.id, workingSettings.customCreditSmsPresetsJson,
        workingSettings.templateCreditStandard, workingSettings.templateCreditFriendly,
        workingSettings.templateCreditFormal, workingSettings.templateCreditHinglish,
        workingSettings.templateCreditCustom
    ) {
        mutableStateOf(activeEditingOption.template)
    }

    val sampleUpi = remember(current.upiVpa, current.upiPayeeName, businessName, currencyCode) {
        if (current.hasValidUpi) {
            UpiLinkBuilder.buildPayUri(
                vpa = current.upiVpa,
                payeeName = current.upiPayeeName.ifBlank { businessName },
                amount = 1450.0,
                currencyCode = currencyCode,
                note = "INV-1042"
            )
        } else {
            "upi://pay?pa=shop@upi&pn=${businessName.ifBlank { "Store" }}&am=1450.00&cu=$currencyCode"
        }
    }

    fun applyQuickTemplate(base: AutomationSettings, targetId: String, text: String): AutomationSettings {
        val cleaned = AutomationSettings.stripInternalTokens(text)
        val builtIn = CreditSmsPreset.findExact(targetId)
        return if (builtIn != null) {
            base.withCreditPresetTemplate(builtIn, cleaned)
        } else {
            val existing = base.customCreditSmsPresets.firstOrNull { it.id.equals(targetId, ignoreCase = true) }
            if (existing != null) {
                base.addOrUpdateCustomPreset(existing.id, existing.label, cleaned)
            } else base
        }
    }

    val previewSettings = remember(
        workingSettings, enabled, onPartial, onManualKhata, includeUpi,
        smsRemindersEnabled, smsPaymentReceiptEnabled, whatsappServiceEnabled,
        smsManualComposerEnabled, shareSheetServiceEnabled,
        defaultPresetId, activeEditingOption.id, editingTemplateText
    ) {
        applyQuickTemplate(
            workingSettings.copy(
                autoCreditSmsEnabled = enabled,
                autoCreditSmsOnPartial = onPartial,
                autoCreditSmsManualKhata = onManualKhata,
                autoCreditSmsIncludeUpi = includeUpi,
                smsRemindersEnabled = smsRemindersEnabled,
                smsPaymentReceiptEnabled = smsPaymentReceiptEnabled,
                whatsappServiceEnabled = whatsappServiceEnabled,
                smsManualComposerEnabled = smsManualComposerEnabled,
                shareSheetServiceEnabled = shareSheetServiceEnabled,
                defaultCreditSmsPresetId = defaultPresetId
            ),
            activeEditingOption.id,
            editingTemplateText
        )
    }

    val livePreview = remember(previewSettings, activeEditingOption.id, businessName, shopPhone, currencySymbol, sampleUpi) {
        previewSettings.renderCreditPurchaseMessage(
            presetId = activeEditingOption.id,
            shopName = businessName.ifBlank { "Nexus Mart" },
            customerName = "Rohan",
            customerCompany = "Apex Textiles",
            currencySymbol = currencySymbol,
            invoiceNo = "INV-1042",
            billTotal = 1200.0,
            creditAmount = 800.0,
            totalBalance = 1450.0,
            dueDateText = "15 Jan 2027",
            upiLink = sampleUpi,
            shopPhone = shopPhone.ifBlank { "+91 98765 43210" },
            customerCode = "CUST-104",
            customerPhone = "9876500111",
            dueDays = 15,
            creditLimit = 15000.0
        )
    }

    FormSectionCard(
        icon = Icons.Rounded.Sms,
        title = "Messaging Services & SMS Presets",
        subtitle = "Control each messaging channel individually and customize your credit balance SMS templates"
    ) {
        // Permission & telephony status banner (left-accented tonal strip)
        val permOk = hasSmsPermission && hasTelephony
        val permAccent = if (permOk) semantics.income else semantics.warning
        Surface(
            shape = RoundedCornerShape(NexusRadius.md),
            color = if (permOk) semantics.incomeContainer else semantics.warningContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(permAccent)
                )
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (permOk) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = permAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                !hasTelephony -> "No cellular SMS radio detected"
                                hasSmsPermission -> "SMS permission granted"
                                else -> "SMS permission required"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                !hasTelephony -> "Background SMS will fail honestly on Wi-Fi-only devices; WhatsApp/Share still work if enabled."
                                hasSmsPermission -> "Uses your phone SIM plan directly with real SENT / DELIVERED / FAILED tracking."
                                else -> "Grant permission once to auto-send credit balance SMS right after checkout."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!hasSmsPermission) {
                        OutlinedButton(
                            onClick = { permissionLauncher.launch(Manifest.permission.SEND_SMS) },
                            shape = RoundedCornerShape(NexusRadius.md),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_grant_sms_permission_button")
                        ) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        Text(
            text = "Messaging Services",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        CreditSmsSwitchLine(
            title = "Auto credit sale balance SMS",
            description = "Automatically sends the updated balance via SMS right after every credit sale. Can also be disabled per customer.",
            checked = enabled,
            onCheckedChange = {
                enabled = it
                if (it && !hasSmsPermission) {
                    permissionLauncher.launch(Manifest.permission.SEND_SMS)
                }
            },
            switchTestTag = "settings_auto_credit_sms_switch"
        )
        CreditSmsSwitchLine(
            title = "Payment reminder SMS",
            description = "Allow sending automatic or batch payment due reminders via SIM SMS.",
            checked = smsRemindersEnabled,
            onCheckedChange = { smsRemindersEnabled = it },
            switchTestTag = "settings_sms_reminders_switch"
        )
        CreditSmsSwitchLine(
            title = "Payment receipt SMS",
            description = "Show SMS option when sending a thank-you receipt after collecting payment.",
            checked = smsPaymentReceiptEnabled,
            onCheckedChange = { smsPaymentReceiptEnabled = it },
            switchTestTag = "settings_sms_receipt_switch"
        )
        CreditSmsSwitchLine(
            title = "WhatsApp messaging",
            description = "Show WhatsApp buttons on payment requests, batch reminders, receipts, and invoices.",
            checked = whatsappServiceEnabled,
            onCheckedChange = { whatsappServiceEnabled = it },
            switchTestTag = "settings_whatsapp_service_switch"
        )
        CreditSmsSwitchLine(
            title = "Manual SMS app fallback",
            description = "Open the phone's SMS app pre-filled when background SMS permission is denied or unavailable.",
            checked = smsManualComposerEnabled,
            onCheckedChange = { smsManualComposerEnabled = it },
            switchTestTag = "settings_sms_fallback_switch"
        )
        CreditSmsSwitchLine(
            title = "System share sheet",
            description = "Allow sharing reminders and receipts through other installed apps.",
            checked = shareSheetServiceEnabled,
            onCheckedChange = { shareSheetServiceEnabled = it },
            switchTestTag = "settings_share_sheet_switch"
        )

        HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))

        Text(
            text = "Credit Sale Auto-SMS Rules",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        CreditSmsSwitchLine(
            title = "Send on partial credit bills",
            description = "Also notify when part of a bill is paid by cash/UPI and the rest goes to Khata.",
            checked = onPartial,
            onCheckedChange = { onPartial = it },
            switchTestTag = "settings_auto_sms_partial_switch"
        )
        CreditSmsSwitchLine(
            title = "Send on manual Khata debits",
            description = "Trigger auto-SMS when adding a manual 'You Gave (Debit)' credit sale in Khata.",
            checked = onManualKhata,
            onCheckedChange = { onManualKhata = it },
            switchTestTag = "settings_auto_sms_manual_switch"
        )
        CreditSmsSwitchLine(
            title = "Include UPI payment link",
            description = "Appends your Store UPI payment link inside credit purchase SMS messages.",
            checked = includeUpi,
            onCheckedChange = { includeUpi = it },
            switchTestTag = "settings_auto_sms_upi_switch"
        )

        NexusTextField(
            value = minAmount,
            onValueChange = { minAmount = it },
            label = "Minimum Credit Amount ($currencySymbol)",
            infoText = "Skip auto-SMS for small credit amounts below this value. Enter 0 to send for every credit bill.",
            infoExample = "100",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            inputTestTag = "settings_auto_sms_min_amount_input",
            modifier = Modifier.fillMaxWidth()
        )

        HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "Default Store SMS Preset",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Used for customers set to 'Store Default'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = { showPresetEditor = true },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings_open_preset_editor_button")
            ) {
                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Preset Editor", maxLines = 1)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presetOptions.forEach { preset ->
                CapsuleFilterChip(
                    label = preset.label,
                    selected = defaultPresetId.equals(preset.id, ignoreCase = true),
                    onClick = {
                        workingSettings = applyQuickTemplate(workingSettings, activeEditingOption.id, editingTemplateText)
                        defaultPresetId = preset.id
                        editingPresetId = preset.id
                        editingTemplateText = workingSettings.resolveCreditSmsPresetOption(preset.id).template
                    },
                    modifier = Modifier.testTag("settings_default_sms_preset_${preset.id}")
                )
            }
        }

        // Quick inline editor for the selected preset
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Editing: ${activeEditingOption.label}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            val builtIn = CreditSmsPreset.findExact(activeEditingOption.id)
            if (builtIn != null) {
                TextButton(
                    onClick = {
                        editingTemplateText = builtIn.defaultTemplate
                        workingSettings = workingSettings.withCreditPresetTemplate(builtIn, builtIn.defaultTemplate)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    modifier = Modifier.testTag("settings_reset_sms_preset_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset preset")
                }
            }
        }
        NexusTextField(
            value = editingTemplateText,
            onValueChange = { editingTemplateText = it.take(640) },
            label = "${activeEditingOption.label} Template",
            infoText = "Supports 20 tags including {customer}, {company}, {customer_code}, {shop}, {shop_phone}, {invoice}, {bill_total}, {paid_now}, {credit_amount}, {prev_balance}, {balance}, {due_date}, {due_days}, {credit_limit}, {available_credit}, {date}, {time}, {upi_id}, {upi_link}. Tap Preset Editor for tap-to-insert chips and the full Tag Guide. Identity Title is private and never sent.",
            infoExample = CreditSmsPreset.STANDARD.defaultTemplate,
            singleLine = false,
            maxLines = 4,
            inputTestTag = "settings_sms_preset_template_input",
            modifier = Modifier.fillMaxWidth()
        )

        // Live preview bubble (borderless left-accented tonal surface)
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
                        .background(MaterialTheme.colorScheme.primary)
                )
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Live SMS Preview (${activeEditingOption.label})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = livePreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("settings_sms_preset_preview")
                    )
                }
            }
        }

        NexusPrimaryButton(
            text = "Save Messaging & SMS Settings",
            leadingIcon = Icons.Rounded.Save,
            onClick = {
                onSave(
                    previewSettings.copy(
                        autoCreditSmsMinAmount = minAmount.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    )
                )
            },
            modifier = Modifier.testTag("settings_save_credit_sms_button")
        )
    }

    if (showPresetEditor) {
        SmsPresetEditorSheet(
            businessName = businessName,
            currencyCode = currencyCode,
            currencySymbol = currencySymbol,
            shopPhone = shopPhone,
            current = previewSettings.copy(
                autoCreditSmsMinAmount = minAmount.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            ),
            onSave = { updated ->
                workingSettings = updated
                defaultPresetId = updated.defaultCreditSmsPresetId
                editingPresetId = updated.defaultCreditSmsPresetId
                editingTemplateText = updated.resolveCreditSmsPresetOption(updated.defaultCreditSmsPresetId).template
                onSave(updated)
            },
            onDismiss = { showPresetEditor = false }
        )
    }
}

@Composable
private fun CreditSmsSwitchLine(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTestTag)
        )
    }
}
