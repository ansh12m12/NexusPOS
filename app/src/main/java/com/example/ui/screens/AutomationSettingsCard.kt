package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.automation.UpiLinkBuilder
import com.example.core.config.AutomationSettings
import com.example.core.config.OverdueChargeMode
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormSectionCard
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusSegmentedControl
import com.example.ui.components.NexusTextField

@Composable
fun AutomationSettingsSection(
    businessName: String,
    currencySymbol: String,
    current: AutomationSettings,
    onSave: (AutomationSettings) -> Unit,
    showUpiSection: Boolean = true,
    overrideUpiVpa: String? = null,
    overrideUpiPayeeName: String? = null
) {
    var upiVpa by remember(current) { mutableStateOf(current.upiVpa) }
    var upiPayee by remember(current) { mutableStateOf(current.upiPayeeName.ifBlank { businessName }) }
    var countryCode by remember(current) { mutableStateOf(current.defaultCountryCode) }

    var overdueEnabled by remember(current) { mutableStateOf(current.overdueEnabled) }
    var overdueMode by remember(current) { mutableStateOf(current.overdueMode) }
    var flatFee by remember(current) { mutableStateOf(current.overdueFlatFee.toString()) }
    var pctRate by remember(current) { mutableStateOf(current.overduePercentRate.toString()) }
    var graceDays by remember(current) { mutableStateOf(current.overdueGraceDays.toString()) }
    var cycleDays by remember(current) { mutableStateOf(current.overdueCycleDays.toString()) }
    var maxCap by remember(current) { mutableStateOf(current.overdueMaxCap.toString()) }
    var cooldownHrs by remember(current) { mutableStateOf(current.reminderCooldownHours.toString()) }

    var tplPolite by remember(current) { mutableStateOf(current.templatePolite) }
    var tplOverdue by remember(current) { mutableStateOf(current.templateOverdue) }
    var tplReceipt by remember(current) { mutableStateOf(current.templateReceipt) }

    val effectiveUpiVpa = overrideUpiVpa ?: upiVpa
    val effectiveUpiPayee = overrideUpiPayeeName ?: upiPayee
    val upiInvalid = effectiveUpiVpa.isNotBlank() && !UpiLinkBuilder.isValidVpa(effectiveUpiVpa)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (showUpiSection) {
            FormSectionCard(
                icon = Icons.Rounded.QrCode2,
                title = "UPI Payment Links & QR",
                subtitle = "Embed zero-fee payment links inside SMS and WhatsApp reminders"
            ) {
                NexusTextField(
                    value = upiVpa,
                    onValueChange = { upiVpa = it.trim() },
                    label = "Store UPI ID (VPA)",
                    infoText = "Standard UPI ID used to generate upi://pay links and QR codes inside payment requests.",
                    infoExample = "myshop@okaxis",
                    isError = upiInvalid,
                    inputTestTag = "settings_upi_vpa_input",
                    modifier = Modifier.fillMaxWidth()
                )
                if (upiInvalid) {
                    DuplicateWarningBadge(message = "Enter a valid UPI ID containing '@' (example: shop@okhdfcbank).")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    NexusTextField(
                        value = upiPayee,
                        onValueChange = { upiPayee = it },
                        label = "Payee Name",
                        infoText = "Name shown to customers inside GPay/PhonePe/Paytm when they tap your payment link.",
                        infoExample = businessName.ifBlank { "Sharma Mart" },
                        modifier = Modifier.weight(1.6f)
                    )
                    NexusTextField(
                        value = countryCode,
                        onValueChange = { if (it.all(Char::isDigit)) countryCode = it.take(4) },
                        label = "CC (+)",
                        infoText = "Default country dialing code prepended to 10-digit numbers for WhatsApp deep links.",
                        infoExample = "91",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.7f)
                    )
                }
            }
        } else {
            NexusTextField(
                value = countryCode,
                onValueChange = { if (it.all(Char::isDigit)) countryCode = it.take(4) },
                label = "Default Country Dialing Code (+)",
                infoText = "Default country dialing code prepended to 10-digit numbers for WhatsApp deep links.",
                infoExample = "91",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }

        FormSectionCard(
            icon = Icons.Rounded.Gavel,
            title = "Overdue Charge Policy",
            subtitle = "Configure flat fee, percentage rate, grace days, and optional cap",
            accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
            accentContent = MaterialTheme.colorScheme.onTertiaryContainer
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Enable overdue late fees", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Can also be toggled individually per customer in Khata.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = overdueEnabled,
                    onCheckedChange = { overdueEnabled = it },
                    modifier = Modifier.testTag("settings_overdue_enabled_switch")
                )
            }
            NexusSegmentedControl(
                options = OverdueChargeMode.entries.map { it to it.label },
                selectedOption = overdueMode,
                onSelect = { overdueMode = it },
                testTagPrefix = "settings_overdue_mode"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = flatFee,
                    onValueChange = { flatFee = it },
                    label = "Flat Fee ($currencySymbol)",
                    infoText = "Fixed late fee added once per overdue cycle when mode is Flat or Flat + %.",
                    infoExample = "50",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = pctRate,
                    onValueChange = { pctRate = it },
                    label = "Rate (%)",
                    infoText = "Percentage charged on eligible overdue balance past the grace period.",
                    infoExample = "2",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = graceDays,
                    onValueChange = { if (it.all(Char::isDigit)) graceDays = it.take(3) },
                    label = "Grace Days",
                    infoText = "Extra days allowed after invoice due date before late fees apply.",
                    infoExample = "3",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = maxCap,
                    onValueChange = { maxCap = it },
                    label = "Max Cap (0=none)",
                    infoText = "Optional ceiling on the late fee charged to a customer in one cycle.",
                    infoExample = "500",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = cycleDays,
                    onValueChange = { if (it.all(Char::isDigit)) cycleDays = it.take(3) },
                    label = "Cycle Days",
                    infoText = "Minimum days per billing cycle (30 = monthly) to prevent double charging.",
                    infoExample = "30",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = cooldownHrs,
                    onValueChange = { if (it.all(Char::isDigit)) cooldownHrs = it.take(3) },
                    label = "Cooldown (hrs)",
                    infoText = "Warns before sending another reminder to the same customer within this window.",
                    infoExample = "24",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        FormSectionCard(
            icon = Icons.Rounded.AutoAwesome,
            title = "Message Templates",
            subtitle = "Supports {customer}, {company}, {amount}, {prev_balance}, {remaining}, {balance_status}, {due_date}, {overdue_days}, {credit_limit}, {date}, {time}, {shop}, {shop_phone}, {upi_id}, {upi_link}. Use Settings → SMS → Preset Editor for the full tag guide."
        ) {
            NexusTextField(
                value = tplPolite,
                onValueChange = { tplPolite = it },
                label = "Polite Reminder",
                infoText = "Default message used for friendly payment requests.",
                infoExample = AutomationSettings.DEFAULT_POLITE_TEMPLATE,
                singleLine = false,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = tplOverdue,
                onValueChange = { tplOverdue = it },
                label = "Overdue Notice",
                infoText = "Message used for accounts past their due date.",
                infoExample = AutomationSettings.DEFAULT_OVERDUE_TEMPLATE,
                singleLine = false,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = tplReceipt,
                onValueChange = { tplReceipt = it },
                label = "Payment Thank-You Receipt",
                infoText = "Sent after recording a Khata payment collection.",
                infoExample = AutomationSettings.DEFAULT_RECEIPT_TEMPLATE,
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }

        NexusPrimaryButton(
            text = "Save Automation Settings",
            leadingIcon = Icons.Rounded.Save,
            enabled = !upiInvalid,
            onClick = {
                onSave(
                    current.copy(
                        upiVpa = effectiveUpiVpa.trim(),
                        upiPayeeName = effectiveUpiPayee.trim(),
                        defaultCountryCode = countryCode.filter(Char::isDigit).ifBlank { "91" },
                        overdueEnabled = overdueEnabled,
                        overdueMode = overdueMode,
                        overdueFlatFee = flatFee.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 50.0,
                        overduePercentRate = pctRate.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 2.0,
                        overdueGraceDays = graceDays.toIntOrNull()?.coerceAtLeast(0) ?: 3,
                        overdueCycleDays = cycleDays.toIntOrNull()?.coerceAtLeast(1) ?: 30,
                        overdueMaxCap = maxCap.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        reminderCooldownHours = cooldownHrs.toIntOrNull()?.coerceIn(1, 720) ?: 24,
                        templatePolite = tplPolite.trim().ifBlank { AutomationSettings.DEFAULT_POLITE_TEMPLATE },
                        templateOverdue = tplOverdue.trim().ifBlank { AutomationSettings.DEFAULT_OVERDUE_TEMPLATE },
                        templateReceipt = tplReceipt.trim().ifBlank { AutomationSettings.DEFAULT_RECEIPT_TEMPLATE }
                    )
                )
            },
            modifier = Modifier.testTag("settings_save_automation_button")
        )
    }
}
