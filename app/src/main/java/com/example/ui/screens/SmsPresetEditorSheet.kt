package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.automation.UpiLinkBuilder
import com.example.core.config.AutomationSettings
import com.example.core.config.CreditSmsPreset
import com.example.core.config.ReminderTone
import com.example.core.config.SmsPresetOption
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusSegmentedControl
import com.example.ui.components.NexusStatusTag
import com.example.ui.components.NexusTagTone
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors

private enum class SmsEditorTab(val label: String) {
    CREDIT_SALE("Credit Sale"),
    REMINDERS_RECEIPT("Reminder & Receipt")
}

private enum class OtherTemplateKind(val label: String) {
    POLITE("Polite"),
    FIRM("Firm"),
    OVERDUE("Overdue"),
    RECEIPT("Receipt")
}

private val creditSaleTokens = listOf(
    "{customer}",
    "{company}",
    "{shop}",
    "{invoice}",
    "{bill_total}",
    "{credit_amount}",
    "{balance}",
    "{due_date}",
    "{upi_link}"
)

private val reminderTokens = listOf(
    "{customer}",
    "{company}",
    "{shop}",
    "{amount}",
    "{due_date}",
    "{upi_link}"
)

private val receiptTokens = listOf(
    "{customer}",
    "{company}",
    "{shop}",
    "{amount}",
    "{mode}",
    "{remaining}"
)

/**
 * Full-screen SMS Preset Editor System allowing merchants to customize built-in presets,
 * create/rename/delete custom named presets, edit reminder/receipt templates, insert
 * placeholder chips, and inspect live previews. Identity Title is strictly excluded.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmsPresetEditorSheet(
    businessName: String,
    currencyCode: String,
    currencySymbol: String,
    current: AutomationSettings,
    onSave: (AutomationSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    var draft by remember(current) { mutableStateOf(current) }
    var activeTab by remember { mutableStateOf(SmsEditorTab.CREDIT_SALE) }

    val presetOptions = remember(draft) { draft.allCreditSmsPresetOptions() }
    var selectedPresetId by remember(current) {
        mutableStateOf(draft.resolveCreditSmsPresetOption(draft.defaultCreditSmsPresetId).id)
    }
    val selectedOption: SmsPresetOption = remember(presetOptions, selectedPresetId) {
        presetOptions.firstOrNull { it.id.equals(selectedPresetId, ignoreCase = true) }
            ?: presetOptions.first()
    }

    var presetLabelInput by remember(selectedOption.id, selectedOption.label) {
        mutableStateOf(selectedOption.label)
    }
    var presetTemplateInput by remember(selectedOption.id) {
        mutableStateOf(selectedOption.template)
    }

    var otherKind by remember { mutableStateOf(OtherTemplateKind.POLITE) }
    var otherTemplateInput by remember(otherKind) {
        mutableStateOf(
            when (otherKind) {
                OtherTemplateKind.POLITE -> draft.templatePolite
                OtherTemplateKind.FIRM -> draft.templateFirm
                OtherTemplateKind.OVERDUE -> draft.templateOverdue
                OtherTemplateKind.RECEIPT -> draft.templateReceipt
            }
        )
    }

    var showNewPresetDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }
    var newPresetTemplate by remember {
        mutableStateOf(
            "Hi {customer}, {credit_amount} added at {shop} (Bill {invoice}). Updated balance: {balance}.{upi_link}"
        )
    }
    var pendingDeleteOption by remember { mutableStateOf<SmsPresetOption?>(null) }
    var statusNote by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {

        val sampleUpi = remember(draft.upiVpa, draft.upiPayeeName, businessName, currencyCode) {
            if (draft.hasValidUpi) {
                UpiLinkBuilder.buildPayUri(
                    vpa = draft.upiVpa,
                    payeeName = draft.upiPayeeName.ifBlank { businessName },
                    amount = 1450.0,
                    currencyCode = currencyCode,
                    note = "INV-1042"
                )
            } else {
                "upi://pay?pa=shop@upi&pn=${businessName.ifBlank { "Store" }}&am=1450.00&cu=$currencyCode"
            }
        }

        fun applyCurrentCreditPresetToDraft(): AutomationSettings {
            val cleaned = AutomationSettings.stripInternalTokens(presetTemplateInput)
            val builtIn = CreditSmsPreset.findExact(selectedOption.id)
            return if (builtIn != null) {
                draft.withCreditPresetTemplate(builtIn, cleaned)
            } else {
                draft.addOrUpdateCustomPreset(
                    id = selectedOption.id,
                    label = presetLabelInput.ifBlank { selectedOption.label },
                    template = cleaned
                )
            }
        }

        fun applyCurrentOtherTemplateToDraft(): AutomationSettings {
            val cleaned = AutomationSettings.stripInternalTokens(otherTemplateInput).trim()
            return when (otherKind) {
                OtherTemplateKind.POLITE -> draft.copy(templatePolite = cleaned.ifBlank { AutomationSettings.DEFAULT_POLITE_TEMPLATE })
                OtherTemplateKind.FIRM -> draft.copy(templateFirm = cleaned.ifBlank { AutomationSettings.DEFAULT_FIRM_TEMPLATE })
                OtherTemplateKind.OVERDUE -> draft.copy(templateOverdue = cleaned.ifBlank { AutomationSettings.DEFAULT_OVERDUE_TEMPLATE })
                OtherTemplateKind.RECEIPT -> draft.copy(templateReceipt = cleaned.ifBlank { AutomationSettings.DEFAULT_RECEIPT_TEMPLATE })
            }
        }

        fun commitActiveDraft(): AutomationSettings = when (activeTab) {
            SmsEditorTab.CREDIT_SALE -> applyCurrentCreditPresetToDraft()
            SmsEditorTab.REMINDERS_RECEIPT -> applyCurrentOtherTemplateToDraft()
        }

        val liveCreditPreview = remember(presetTemplateInput, draft, businessName, currencySymbol, sampleUpi, selectedOption.id) {
            val temp = AutomationSettings.stripInternalTokens(presetTemplateInput).let { cleaned ->
                val builtIn = CreditSmsPreset.findExact(selectedOption.id)
                if (builtIn != null) draft.withCreditPresetTemplate(builtIn, cleaned)
                else draft.addOrUpdateCustomPreset(selectedOption.id, presetLabelInput.ifBlank { selectedOption.label }, cleaned)
            }
            temp.renderCreditPurchaseMessage(
                presetId = selectedOption.id,
                shopName = businessName.ifBlank { "Nexus Mart" },
                customerName = "Rohan",
                customerCompany = "Apex Textiles",
                currencySymbol = currencySymbol,
                invoiceNo = "INV-1042",
                billTotal = 1200.0,
                creditAmount = 800.0,
                totalBalance = 1450.0,
                dueDateText = "15 Jan 2027",
                upiLink = sampleUpi
            )
        }

        val liveOtherPreview = remember(otherTemplateInput, otherKind, draft, businessName, currencySymbol, sampleUpi) {
            val cleaned = AutomationSettings.stripInternalTokens(otherTemplateInput)
            when (otherKind) {
                OtherTemplateKind.POLITE -> draft.copy(templatePolite = cleaned.ifBlank { AutomationSettings.DEFAULT_POLITE_TEMPLATE })
                    .renderReminderMessage(ReminderTone.POLITE, businessName.ifBlank { "Nexus Mart" }, "Rohan", currencySymbol, 1450.0, "Due soon", sampleUpi, "Apex Textiles")
                OtherTemplateKind.FIRM -> draft.copy(templateFirm = cleaned.ifBlank { AutomationSettings.DEFAULT_FIRM_TEMPLATE })
                    .renderReminderMessage(ReminderTone.FIRM, businessName.ifBlank { "Nexus Mart" }, "Rohan", currencySymbol, 1450.0, "Due soon", sampleUpi, "Apex Textiles")
                OtherTemplateKind.OVERDUE -> draft.copy(templateOverdue = cleaned.ifBlank { AutomationSettings.DEFAULT_OVERDUE_TEMPLATE })
                    .renderReminderMessage(ReminderTone.OVERDUE, businessName.ifBlank { "Nexus Mart" }, "Rohan", currencySymbol, 1450.0, "7d overdue", sampleUpi, "Apex Textiles")
                OtherTemplateKind.RECEIPT -> draft.copy(templateReceipt = cleaned.ifBlank { AutomationSettings.DEFAULT_RECEIPT_TEMPLATE })
                    .renderReceiptMessage(businessName.ifBlank { "Nexus Mart" }, "Rohan", currencySymbol, 500.0, "UPI", 950.0, "Apex Textiles")
            }
        }

        FullPageFormScaffold(
            title = "SMS Preset Editor",
            subtitle = "Create, customize, and preview credit, reminder & receipt messages",
            onBackClick = onDismiss,
            topBarTestTag = "sms_preset_editor_back_button",
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(0.8f)
                            .heightIn(min = 48.dp)
                            .testTag("sms_preset_editor_cancel_button")
                    ) {
                        Text("Close")
                    }
                    NexusPrimaryButton(
                        text = "Save All Presets",
                        fullWidth = false,
                        height = 48.dp,
                        leadingIcon = Icons.Rounded.Save,
                        onClick = {
                            val updated = commitActiveDraft()
                            draft = updated
                            onSave(updated)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("sms_preset_editor_save_all_button")
                    )
                }
            }
        ) {
            NexusSegmentedControl(
                options = SmsEditorTab.entries.map { it to it.label },
                selectedOption = activeTab,
                onSelect = { next ->
                    draft = commitActiveDraft()
                    activeTab = next
                    if (next == SmsEditorTab.REMINDERS_RECEIPT) {
                        otherTemplateInput = when (otherKind) {
                            OtherTemplateKind.POLITE -> draft.templatePolite
                            OtherTemplateKind.FIRM -> draft.templateFirm
                            OtherTemplateKind.OVERDUE -> draft.templateOverdue
                            OtherTemplateKind.RECEIPT -> draft.templateReceipt
                        }
                    } else {
                        presetTemplateInput = draft.resolveCreditSmsPresetOption(selectedPresetId).template
                    }
                },
                testTagPrefix = "sms_editor_tab"
            )

            // Privacy guarantee banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, semantics.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Identity Title is strictly internal and is never sent in any SMS, WhatsApp, or shared message.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            if (statusNote != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantics.success.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = semantics.success, modifier = Modifier.size(16.dp))
                        Text(statusNote!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            if (activeTab == SmsEditorTab.CREDIT_SALE) {
                FormSectionCard(
                    icon = Icons.Rounded.Sms,
                    title = "Credit Sale Presets (${presetOptions.size})",
                    subtitle = "Built-in templates + your own custom named presets"
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        presetOptions.forEach { option ->
                            val isDefault = draft.defaultCreditSmsPresetId.equals(option.id, ignoreCase = true)
                            FilterChip(
                                selected = selectedOption.id.equals(option.id, ignoreCase = true),
                                onClick = {
                                    draft = applyCurrentCreditPresetToDraft()
                                    selectedPresetId = option.id
                                    presetLabelInput = option.label
                                    presetTemplateInput = draft.resolveCreditSmsPresetOption(option.id).template
                                    statusNote = null
                                },
                                leadingIcon = if (isDefault) {
                                    {
                                        Icon(
                                            Icons.Rounded.Star,
                                            contentDescription = "Default preset",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                label = {
                                    Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                modifier = Modifier.testTag("sms_editor_preset_${option.id}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            enabled = draft.customCreditSmsPresets.size < AutomationSettings.MAX_CUSTOM_PRESETS,
                            onClick = {
                                draft = applyCurrentCreditPresetToDraft()
                                newPresetName = ""
                                newPresetTemplate = "Hi {customer}, {credit_amount} added at {shop} (Bill {invoice}). Updated balance: {balance}.{upi_link}"
                                showNewPresetDialog = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("sms_editor_new_preset_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Preset", maxLines = 1)
                        }
                        if (!draft.defaultCreditSmsPresetId.equals(selectedOption.id, ignoreCase = true)) {
                            OutlinedButton(
                                onClick = {
                                    draft = applyCurrentCreditPresetToDraft()
                                        .copy(defaultCreditSmsPresetId = selectedOption.id)
                                    statusNote = "'${presetLabelInput.ifBlank { selectedOption.label }}' set as Store Default."
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("sms_editor_set_default_button")
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Set Default", maxLines = 1)
                            }
                        }
                    }

                    if (showNewPresetDialog) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Create Custom SMS Preset",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                NexusTextField(
                                    value = newPresetName,
                                    onValueChange = { newPresetName = it.take(40) },
                                    label = "Preset Name *",
                                    infoText = "Short name to identify this preset in Settings and Customer profiles.",
                                    infoExample = "Wholesale Net-30",
                                    inputTestTag = "sms_editor_new_name_input",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                NexusTextField(
                                    value = newPresetTemplate,
                                    onValueChange = { newPresetTemplate = it.take(640) },
                                    label = "SMS Template *",
                                    infoText = "Use tags like {customer}, {company}, {credit_amount}, {balance}, {due_date}, {upi_link}.",
                                    infoExample = "Bill {invoice}: {credit_amount} due. Total: {balance}.",
                                    singleLine = false,
                                    maxLines = 4,
                                    inputTestTag = "sms_editor_new_template_input",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { showNewPresetDialog = false }) {
                                        Text("Cancel")
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        enabled = newPresetName.trim().isNotEmpty() && newPresetTemplate.trim().isNotEmpty(),
                                        onClick = {
                                            val beforeIds = draft.customCreditSmsPresets.map { it.id }.toSet()
                                            val updated = draft.addOrUpdateCustomPreset(
                                                id = null,
                                                label = newPresetName.trim(),
                                                template = newPresetTemplate.trim()
                                            )
                                            draft = updated
                                            val created = updated.customCreditSmsPresets.firstOrNull { it.id !in beforeIds }
                                            if (created != null) {
                                                selectedPresetId = created.id
                                                presetLabelInput = created.label
                                                presetTemplateInput = created.template
                                                statusNote = "Created preset '${created.label}'. Tap Save All Presets to keep."
                                            }
                                            showNewPresetDialog = false
                                        },
                                        modifier = Modifier.testTag("sms_editor_create_preset_confirm")
                                    ) {
                                        Text("Create")
                                    }
                                }
                            }
                        }
                    }

                    pendingDeleteOption?.let { target ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Delete '${target.label}'?",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "Customers assigned to this preset will automatically fall back to your Store Default preset.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { pendingDeleteOption = null }) { Text("Cancel") }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        onClick = {
                                            val updated = draft.deleteCustomPreset(target.id)
                                            draft = updated
                                            val fallback = updated.resolveCreditSmsPresetOption(updated.defaultCreditSmsPresetId)
                                            selectedPresetId = fallback.id
                                            presetLabelInput = fallback.label
                                            presetTemplateInput = fallback.template
                                            statusNote = "Deleted preset '${target.label}'."
                                            pendingDeleteOption = null
                                        },
                                        modifier = Modifier.testTag("sms_editor_confirm_delete_button")
                                    ) {
                                        Text("Delete")
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (selectedOption.isBuiltIn) "Built-in Preset" else "Custom Preset",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (draft.defaultCreditSmsPresetId.equals(selectedOption.id, ignoreCase = true)) {
                                NexusStatusTag("Default", NexusTagTone.SUCCESS)
                            }
                        }
                        if (selectedOption.isBuiltIn) {
                            val builtIn = CreditSmsPreset.findExact(selectedOption.id)
                            TextButton(
                                onClick = {
                                    if (builtIn != null) {
                                        presetTemplateInput = builtIn.defaultTemplate
                                        draft = draft.withCreditPresetTemplate(builtIn, builtIn.defaultTemplate)
                                        statusNote = "Reset '${builtIn.label}' to default template."
                                    }
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                                modifier = Modifier.testTag("sms_editor_reset_builtin_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                        } else {
                            TextButton(
                                onClick = { pendingDeleteOption = selectedOption },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("sms_editor_delete_preset_button")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete")
                            }
                        }
                    }

                    if (!selectedOption.isBuiltIn) {
                        NexusTextField(
                            value = presetLabelInput,
                            onValueChange = { presetLabelInput = it.take(40) },
                            label = "Preset Name *",
                            infoText = "Short name displayed when choosing SMS presets for customers or store defaults.",
                            infoExample = "VIP Monthly",
                            inputTestTag = "sms_editor_preset_name_input",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    NexusTextField(
                        value = presetTemplateInput,
                        onValueChange = { presetTemplateInput = it.take(640) },
                        label = "Message Template",
                        infoText = "Tap any tag chip below to insert it. Internal Identity Title is never allowed.",
                        infoExample = CreditSmsPreset.STANDARD.defaultTemplate,
                        singleLine = false,
                        maxLines = 5,
                        inputTestTag = "sms_editor_template_input",
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Tap to insert tag",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        creditSaleTokens.forEach { token ->
                            AssistChip(
                                onClick = {
                                    val sep = if (presetTemplateInput.isEmpty() || presetTemplateInput.endsWith(" ")) "" else " "
                                    presetTemplateInput = (presetTemplateInput + sep + token).take(640)
                                },
                                label = { Text(token, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("sms_editor_chip_${token.trim('{', '}')}")
                            )
                        }
                    }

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
                                text = "Live Preview (Sample: Rohan · Apex Textiles)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = liveCreditPreview,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("sms_editor_live_preview")
                            )
                        }
                    }
                }
            } else {
                FormSectionCard(
                    icon = Icons.Rounded.Sms,
                    title = "Reminder & Receipt Templates",
                    subtitle = "Used for Khata payment reminders and payment-collected thank-you receipts"
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OtherTemplateKind.entries.forEach { kind ->
                            FilterChip(
                                selected = otherKind == kind,
                                onClick = {
                                    draft = applyCurrentOtherTemplateToDraft()
                                    otherKind = kind
                                    otherTemplateInput = when (kind) {
                                        OtherTemplateKind.POLITE -> draft.templatePolite
                                        OtherTemplateKind.FIRM -> draft.templateFirm
                                        OtherTemplateKind.OVERDUE -> draft.templateOverdue
                                        OtherTemplateKind.RECEIPT -> draft.templateReceipt
                                    }
                                    statusNote = null
                                },
                                label = { Text(kind.label) },
                                modifier = Modifier.testTag("sms_editor_other_${kind.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${otherKind.label} Template",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = {
                                val def = when (otherKind) {
                                    OtherTemplateKind.POLITE -> AutomationSettings.DEFAULT_POLITE_TEMPLATE
                                    OtherTemplateKind.FIRM -> AutomationSettings.DEFAULT_FIRM_TEMPLATE
                                    OtherTemplateKind.OVERDUE -> AutomationSettings.DEFAULT_OVERDUE_TEMPLATE
                                    OtherTemplateKind.RECEIPT -> AutomationSettings.DEFAULT_RECEIPT_TEMPLATE
                                }
                                otherTemplateInput = def
                                draft = applyCurrentOtherTemplateToDraft()
                                statusNote = "Reset '${otherKind.label}' to default template."
                            },
                            modifier = Modifier.testTag("sms_editor_reset_other_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }

                    NexusTextField(
                        value = otherTemplateInput,
                        onValueChange = { otherTemplateInput = it.take(640) },
                        label = "${otherKind.label} Message",
                        infoText = "Tap any tag chip below to insert it. Internal Identity Title is never allowed.",
                        infoExample = AutomationSettings.DEFAULT_POLITE_TEMPLATE,
                        singleLine = false,
                        maxLines = 5,
                        inputTestTag = "sms_editor_other_template_input",
                        modifier = Modifier.fillMaxWidth()
                    )

                    val chips = if (otherKind == OtherTemplateKind.RECEIPT) receiptTokens else reminderTokens
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        chips.forEach { token ->
                            AssistChip(
                                onClick = {
                                    val sep = if (otherTemplateInput.isEmpty() || otherTemplateInput.endsWith(" ")) "" else " "
                                    otherTemplateInput = (otherTemplateInput + sep + token).take(640)
                                },
                                label = { Text(token, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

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
                                text = "Live Preview (${otherKind.label})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = liveOtherPreview,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("sms_editor_other_preview")
                            )
                        }
                    }
                }
            }
        }
    }
}
