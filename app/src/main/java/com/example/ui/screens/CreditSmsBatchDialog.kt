package com.example.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.config.AutomationSettings
import com.example.core.config.CreditSmsPreset
import com.example.core.database.CustomerEntity
import com.example.ui.theme.LocalNexusSemanticColors

private enum class BatchSmsScope(val label: String) {
    ALL("All"),
    WITH_DUE("With Due"),
    FILTERED("Shown")
}

private enum class BatchSmsToggleAction(val label: String, val value: Boolean?) {
    KEEP("Keep", null),
    ENABLE("Turn On", true),
    DISABLE("Turn Off", false)
}

/**
 * Dialog opened from Khata to batch-enable/disable automatic credit purchase SMS
 * and optionally assign an SMS preset across multiple customers at once.
 */
@Composable
fun CreditSmsBatchDialog(
    allCustomers: List<CustomerEntity>,
    filteredCustomers: List<CustomerEntity>,
    balances: Map<String, Double>,
    shopName: String,
    shopPhone: String = "",
    currencySymbol: String,
    settings: AutomationSettings,
    onApplyBatch: (customerIds: List<String>, enabled: Boolean?, presetId: String?) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    var scope by remember { mutableStateOf(BatchSmsScope.ALL) }
    var toggleAction by remember { mutableStateOf(BatchSmsToggleAction.ENABLE) }
    // null = keep each customer's existing preset, "" = assign Store Default, else preset.id
    var chosenPresetId by remember { mutableStateOf<String?>(null) }

    val targetCustomers = remember(scope, allCustomers, filteredCustomers, balances) {
        when (scope) {
            BatchSmsScope.ALL -> allCustomers
            BatchSmsScope.WITH_DUE -> allCustomers.filter { (balances[it.id] ?: 0.0) > 0.01 }
            BatchSmsScope.FILTERED -> filteredCustomers
        }
    }
    val enabledCount = remember(allCustomers) { allCustomers.count { it.autoCreditSmsEnabled } }

    val previewText = remember(chosenPresetId, settings, shopName, shopPhone, currencySymbol) {
        val previewPresetId = chosenPresetId ?: settings.defaultCreditSmsPresetId
        settings.renderCreditPurchaseMessage(
            presetId = previewPresetId,
            shopName = shopName.ifBlank { "Nexus Mart" },
            customerName = "Customer",
            customerCompany = "Apex Textiles",
            currencySymbol = currencySymbol,
            invoiceNo = "INV-1042",
            billTotal = 900.0,
            creditAmount = 500.0,
            totalBalance = 1200.0,
            dueDateText = "15 Jan 2027",
            upiLink = if (settings.hasValidUpi) "upi://pay?pa=${settings.upiVpa}&am=1200.00" else "",
            shopPhone = shopPhone.ifBlank { "+91 98765 43210" },
            customerCode = "CUST-104",
            customerPhone = "9876500111",
            dueDays = 15,
            creditLimit = 5000.0
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Batch Credit SMS Settings") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (settings.autoCreditSmsEnabled) {
                        semantics.success.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (settings.autoCreditSmsEnabled) {
                                "Store Auto-SMS is ON · $enabledCount/${allCustomers.size} customers enabled"
                            } else {
                                "Store Auto-SMS is currently OFF · $enabledCount/${allCustomers.size} opted in"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!settings.autoCreditSmsEnabled) {
                            TextButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("batch_sms_open_settings_button")
                            ) {
                                Text("Enable in Settings")
                            }
                        }
                    }
                }

                // Quick all-customer shortcuts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = allCustomers.isNotEmpty(),
                        onClick = {
                            onApplyBatch(allCustomers.map { it.id }, true, null)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("batch_sms_enable_all_button")
                    ) {
                        Text("On for All", maxLines = 1)
                    }
                    OutlinedButton(
                        enabled = allCustomers.isNotEmpty(),
                        onClick = {
                            onApplyBatch(allCustomers.map { it.id }, false, null)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("batch_sms_disable_all_button")
                    ) {
                        Text("Off for All", maxLines = 1)
                    }
                }

                HorizontalDivider(color = semantics.borderSubtle)

                Text("1. Apply to customers", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BatchSmsScope.entries.forEach { option ->
                        val count = when (option) {
                            BatchSmsScope.ALL -> allCustomers.size
                            BatchSmsScope.WITH_DUE -> allCustomers.count { (balances[it.id] ?: 0.0) > 0.01 }
                            BatchSmsScope.FILTERED -> filteredCustomers.size
                        }
                        FilterChip(
                            selected = scope == option,
                            onClick = { scope = option },
                            label = { Text("${option.label} ($count)") },
                            modifier = Modifier.testTag("batch_sms_scope_${option.name.lowercase()}")
                        )
                    }
                }

                Text("2. Auto-SMS toggle", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BatchSmsToggleAction.entries.forEach { action ->
                        FilterChip(
                            selected = toggleAction == action,
                            onClick = { toggleAction = action },
                            label = { Text(action.label) },
                            modifier = Modifier.testTag("batch_sms_toggle_${action.name.lowercase()}")
                        )
                    }
                }

                Text("3. SMS Template Preset", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = chosenPresetId == null,
                        onClick = { chosenPresetId = null },
                        label = { Text("Keep Current") }
                    )
                    FilterChip(
                        selected = chosenPresetId == "",
                        onClick = { chosenPresetId = "" },
                        label = { Text("Store Default") }
                    )
                    settings.allCreditSmsPresetOptions().forEach { preset ->
                        FilterChip(
                            selected = chosenPresetId == preset.id,
                            onClick = { chosenPresetId = preset.id },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("batch_sms_preset_${preset.id}")
                        )
                    }
                }

                if (chosenPresetId != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, semantics.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Preview",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(previewText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = targetCustomers.isNotEmpty() && (toggleAction.value != null || chosenPresetId != null),
                onClick = {
                    onApplyBatch(targetCustomers.map { it.id }, toggleAction.value, chosenPresetId)
                    onDismiss()
                },
                modifier = Modifier.testTag("batch_sms_apply_button")
            ) {
                Text("Apply (${targetCustomers.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Quick per-customer dialog opened right inside Customer Profile to toggle Auto Credit SMS
 * and pick which preset template should be used for that customer.
 */
@Composable
fun CustomerCreditSmsDialog(
    customer: CustomerEntity,
    shopName: String,
    currencySymbol: String,
    settings: AutomationSettings,
    onSave: (autoSmsEnabled: Boolean, presetId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    var enabled by remember(customer.id, customer.autoCreditSmsEnabled) {
        mutableStateOf(customer.autoCreditSmsEnabled)
    }
    var presetId by remember(customer.id, customer.creditSmsPresetId) {
        mutableStateOf(customer.creditSmsPresetId)
    }

    val effectivePreset = settings.resolveCreditSmsPresetOption(presetId)
    val previewText = remember(presetId, settings, shopName, currencySymbol, customer.name, customer.companyName) {
        settings.renderCreditPurchaseMessage(
            presetId = presetId,
            shopName = shopName.ifBlank { "Nexus Mart" },
            customerName = customer.name,
            customerCompany = customer.companyName,
            currencySymbol = currencySymbol,
            invoiceNo = "INV-1042",
            billTotal = 900.0,
            creditAmount = 500.0,
            totalBalance = 1200.0,
            dueDateText = "15 Jan 2027",
            upiLink = if (settings.hasValidUpi) "upi://pay?pa=${settings.upiVpa}&am=1200.00" else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Credit SMS for ${customer.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Auto-send balance SMS after credit sale", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            if (settings.autoCreditSmsEnabled) {
                                "Sends the updated balance by SMS after POS or Khata credit sales."
                            } else {
                                "Note: global Auto-SMS is off in Settings."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        modifier = Modifier.testTag("profile_auto_credit_sms_switch")
                    )
                }

                HorizontalDivider(color = semantics.borderSubtle)

                Text(
                    text = "SMS Preset",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = presetId.isBlank(),
                        onClick = { presetId = "" },
                        label = { Text("Default (${settings.resolveCreditSmsPresetLabel(settings.defaultCreditSmsPresetId)})") },
                        modifier = Modifier.testTag("profile_sms_preset_default")
                    )
                    settings.allCreditSmsPresetOptions().forEach { preset ->
                        FilterChip(
                            selected = presetId.equals(preset.id, ignoreCase = true),
                            onClick = { presetId = preset.id },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("profile_sms_preset_${preset.id}")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, semantics.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Preview (${effectivePreset.label})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(previewText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(enabled, presetId)
                    onDismiss()
                },
                modifier = Modifier.testTag("profile_save_credit_sms_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
