package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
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
import com.example.ui.components.FormSectionCard
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors

@Composable
fun CreditSmsSettingsCard(
    businessName: String,
    currencyCode: String,
    currencySymbol: String,
    current: AutomationSettings,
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
    var minAmount by remember(current) {
        mutableStateOf(
            if (current.autoCreditSmsMinAmount > 0.0) current.autoCreditSmsMinAmount.toString() else "0"
        )
    }
    var defaultPreset by remember(current) { mutableStateOf(current.defaultCreditSmsPreset) }
    var editingPreset by remember(current) { mutableStateOf(current.defaultCreditSmsPreset) }
    var workingTemplates by remember(current) {
        mutableStateOf(
            mapOf(
                CreditSmsPreset.STANDARD to current.templateCreditStandard,
                CreditSmsPreset.FRIENDLY to current.templateCreditFriendly,
                CreditSmsPreset.FORMAL to current.templateCreditFormal,
                CreditSmsPreset.HINGLISH to current.templateCreditHinglish,
                CreditSmsPreset.CUSTOM to current.templateCreditCustom
            )
        )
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

    val previewSettings = remember(
        current, enabled, onPartial, onManualKhata, includeUpi, defaultPreset, workingTemplates
    ) {
        current.copy(
            autoCreditSmsEnabled = enabled,
            autoCreditSmsOnPartial = onPartial,
            autoCreditSmsManualKhata = onManualKhata,
            autoCreditSmsIncludeUpi = includeUpi,
            defaultCreditSmsPresetId = defaultPreset.id,
            templateCreditStandard = workingTemplates[CreditSmsPreset.STANDARD].orEmpty()
                .ifBlank { CreditSmsPreset.STANDARD.defaultTemplate },
            templateCreditFriendly = workingTemplates[CreditSmsPreset.FRIENDLY].orEmpty()
                .ifBlank { CreditSmsPreset.FRIENDLY.defaultTemplate },
            templateCreditFormal = workingTemplates[CreditSmsPreset.FORMAL].orEmpty()
                .ifBlank { CreditSmsPreset.FORMAL.defaultTemplate },
            templateCreditHinglish = workingTemplates[CreditSmsPreset.HINGLISH].orEmpty()
                .ifBlank { CreditSmsPreset.HINGLISH.defaultTemplate },
            templateCreditCustom = workingTemplates[CreditSmsPreset.CUSTOM].orEmpty()
                .ifBlank { CreditSmsPreset.CUSTOM.defaultTemplate }
        )
    }

    val livePreview = remember(previewSettings, editingPreset, businessName, currencySymbol, sampleUpi) {
        previewSettings.renderCreditPurchaseMessage(
            presetId = editingPreset.id,
            shopName = businessName.ifBlank { "Nexus Mart" },
            customerName = "Rohan",
            currencySymbol = currencySymbol,
            invoiceNo = "INV-1042",
            billTotal = 1200.0,
            creditAmount = 800.0,
            totalBalance = 1450.0,
            dueDateText = "15 Jan 2027",
            upiLink = sampleUpi
        )
    }

    FormSectionCard(
        icon = Icons.Rounded.Sms,
        title = "Auto Credit SMS & Presets",
        subtitle = "Send SMS automatically after every credit purchase — customizable globally, in batch, or per customer"
    ) {
        // Permission & telephony status banner
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (hasSmsPermission && hasTelephony) {
                semantics.success.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
            },
            border = BorderStroke(
                1.dp,
                if (hasSmsPermission && hasTelephony) semantics.success.copy(alpha = 0.35f)
                else semantics.borderSubtle
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (hasSmsPermission && hasTelephony) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = if (hasSmsPermission && hasTelephony) semantics.success else MaterialTheme.colorScheme.onTertiaryContainer,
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
                            !hasTelephony -> "Background SMS will fail honestly on Wi-Fi-only devices; WhatsApp/Share still work."
                            hasSmsPermission -> "Uses your phone SIM plan directly with real SENT / DELIVERED / FAILED tracking."
                            else -> "Grant permission once to auto-send credit bills silently after checkout."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!hasSmsPermission) {
                    OutlinedButton(
                        onClick = { permissionLauncher.launch(Manifest.permission.SEND_SMS) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_grant_sms_permission_button")
                    ) {
                        Text("Allow")
                    }
                }
            }
        }

        // Master toggle
        CreditSmsSwitchLine(
            title = "Auto-send SMS on credit purchase",
            description = "Master switch. Individual customers can still be turned on/off from Khata or their profile.",
            checked = enabled,
            onCheckedChange = {
                enabled = it
                if (it && !hasSmsPermission) {
                    permissionLauncher.launch(Manifest.permission.SEND_SMS)
                }
            },
            switchTestTag = "settings_auto_credit_sms_switch"
        )
        HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))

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

        Text(
            text = "Default Store SMS Preset",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Used for customers set to 'Store Default'. Pick any preset below to customize its text.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CreditSmsPreset.entries.forEach { preset ->
                FilterChip(
                    selected = defaultPreset == preset,
                    onClick = {
                        defaultPreset = preset
                        editingPreset = preset
                    },
                    label = { Text(preset.label) },
                    modifier = Modifier.testTag("settings_default_sms_preset_${preset.id}")
                )
            }
        }

        // Preset editor selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Editing: ${editingPreset.label}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            TextButton(
                onClick = {
                    workingTemplates = workingTemplates.toMutableMap().apply {
                        put(editingPreset, editingPreset.defaultTemplate)
                    }
                },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier.testTag("settings_reset_sms_preset_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset preset")
            }
        }
        NexusTextField(
            value = workingTemplates[editingPreset].orEmpty(),
            onValueChange = { updated ->
                workingTemplates = workingTemplates.toMutableMap().apply {
                    put(editingPreset, updated)
                }
            },
            label = "${editingPreset.label} Template",
            infoText = "Tags: {customer}, {shop}, {invoice}, {bill_total}, {credit_amount}, {balance}, {due_date}, {upi_link}",
            infoExample = editingPreset.defaultTemplate,
            singleLine = false,
            maxLines = 4,
            inputTestTag = "settings_sms_preset_template_input",
            modifier = Modifier.fillMaxWidth()
        )

        // Live preview box
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, semantics.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Live SMS Preview (${editingPreset.label})",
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

        NexusPrimaryButton(
            text = "Save Credit SMS Settings",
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
