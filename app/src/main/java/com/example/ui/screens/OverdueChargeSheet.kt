package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.automation.OverdueChargeCalculator
import com.example.core.automation.OverdueChargePreview
import com.example.core.config.AutomationSettings
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import androidx.compose.ui.draw.clip
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusStatusTag
import com.example.ui.components.NexusTagTone
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import java.util.Locale

@Composable
fun IndividualOverdueChargeDialog(
    preview: OverdueChargePreview,
    settings: AutomationSettings,
    currencySymbol: String,
    canPost: Boolean,
    onToggleExempt: (Boolean) -> Unit,
    onPostCharge: (OverdueChargePreview) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text("Late Fee · ${preview.customer.name}")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = semantics.tonalSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Cycle: ${preview.cycleKey} · ${settings.overdueMode.label}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Eligible overdue (> ${settings.overdueGraceDays}d grace): $currencySymbol${fmtFee(preview.eligibleOverdueAmount)}",
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle)
                        )
                        if (preview.flatComponent > 0.0) {
                            Text("Flat fee: $currencySymbol${fmtFee(preview.flatComponent)}", style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle))
                        }
                        if (preview.percentComponent > 0.0) {
                            Text("Percentage (${settings.overduePercentRate}%): $currencySymbol${fmtFee(preview.percentComponent)}", style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle))
                        }
                        if (preview.wasCapped) {
                            Text(
                                "Capped from $currencySymbol${fmtFee(preview.rawTotal)} to max $currencySymbol${fmtFee(preview.cappedTotal)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantics.warning
                            )
                        }
                        InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Total Late Fee", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            MoneyAmountText(
                                amount = preview.cappedTotal,
                                currencySymbol = currencySymbol,
                                kind = MoneyKind.EXPENSE,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                if (canPost) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Charge late fees on this account", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Turn off to exempt trusted/VIP customers.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = preview.customer.overdueChargeEnabled,
                            onCheckedChange = onToggleExempt
                        )
                    }
                }

                when {
                    preview.isExemptByCustomerToggle -> Text(
                        "This customer is currently exempted from overdue charges.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantics.warning
                    )
                    preview.alreadyChargedThisCycle -> Text(
                        "A late fee was already posted for cycle ${preview.cycleKey}. Duplicate charges are blocked automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantics.success
                    )
                    preview.eligibleOverdueAmount <= 0.01 -> Text(
                        "No balance is past the ${settings.overdueGraceDays}-day grace period yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> Text(
                        "Posts an immutable OVERDUE CHARGE debit entry to the append-only Khata ledger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canPost && preview.canPost,
                onClick = { onPostCharge(preview) },
                modifier = Modifier.testTag("post_single_overdue_button")
            ) {
                Text("Post ${currencySymbol}${fmtFee(preview.cappedTotal)}")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun BatchOverdueChargeSheet(
    customers: List<CustomerEntity>,
    allLedgerAsc: List<CreditLedgerEntity>,
    settings: AutomationSettings,
    currencySymbol: String,
    canOverride: Boolean,
    onToggleCustomerExempt: (CustomerEntity, Boolean) -> Unit,
    onPostBatch: (List<OverdueChargePreview>) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val grouped = remember(allLedgerAsc) {
        allLedgerAsc.groupBy { it.customerId }.mapValues { (_, list) -> list.sortedBy { it.createdAtMs } }
    }
    val previews = remember(customers, grouped, settings) {
        customers.mapNotNull { cust ->
            val entries = grouped[cust.id].orEmpty()
            val prev = OverdueChargeCalculator.previewForCustomer(cust, entries, settings)
            if (prev.eligibleOverdueAmount > 0.01 || prev.alreadyChargedThisCycle) prev else null
        }.sortedWith(compareByDescending<OverdueChargePreview> { it.canPost }.thenByDescending { it.cappedTotal })
    }

    val selectedMap = remember(previews) {
        mutableStateMapOf<String, Boolean>().apply {
            previews.forEach { put(it.customer.id, it.canPost) }
        }
    }

    val selectedPreviews = previews.filter { it.canPost && (selectedMap[it.customer.id] == true) }
    val grandTotal = selectedPreviews.sumOf { it.cappedTotal }

    FullPageFormScaffold(
        title = "Overdue Charges",
        subtitle = "${settings.overdueMode.label} · ${settings.overdueGraceDays}d grace · Cycle ${OverdueChargeCalculator.buildCycleKey(cycleDays = settings.overdueCycleDays)}",
        onBackClick = onDismiss,
        topBarTestTag = "batch_overdue_back_button",
        bottomBar = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "$currencySymbol${fmtFee(grandTotal)}",
                        style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                        fontWeight = FontWeight.Bold,
                        color = if (grandTotal > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "${selectedPreviews.size} customer${if (selectedPreviews.size == 1) "" else "s"} selected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                NexusPrimaryButton(
                    text = "Post Charges",
                    enabled = canOverride && selectedPreviews.isNotEmpty(),
                    fullWidth = false,
                    height = 50.dp,
                    onClick = { onPostBatch(selectedPreviews) },
                    modifier = Modifier.testTag("post_batch_overdue_button")
                )
            }
        }
    ) {
        if (!settings.overdueEnabled) {
            Surface(
                shape = RoundedCornerShape(NexusRadius.lg),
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
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = semantics.warning)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Global overdue policy is turned off", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Configure flat fee, percentage, grace days & cap in Settings first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = onOpenSettings, shape = RoundedCornerShape(NexusRadius.md)) {
                            Icon(Icons.Rounded.Settings, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Setup")
                        }
                    }
                }
            }
        }

        FormSectionCard(
            icon = Icons.Rounded.Gavel,
            title = "Rule Summary",
            subtitle = "Toggle exemptions per customer below; double-charges are blocked per cycle"
        ) {
            Text(
                buildString {
                    append("Flat: $currencySymbol${fmtFee(settings.overdueFlatFee)}")
                    append(" · Rate: ${settings.overduePercentRate}%")
                    append(" · Grace: ${settings.overdueGraceDays}d")
                    if (settings.overdueMaxCap > 0.0) append(" · Cap: $currencySymbol${fmtFee(settings.overdueMaxCap)}")
                },
                style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle),
                fontWeight = FontWeight.Medium
            )
            if (previews.isNotEmpty() && canOverride) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { previews.forEach { if (it.canPost) selectedMap[it.customer.id] = true } }) {
                        Text("Select Eligible")
                    }
                    OutlinedButton(onClick = { previews.forEach { selectedMap[it.customer.id] = false } }) {
                        Text("Clear")
                    }
                }
            }
        }

        if (previews.isEmpty()) {
            InsetSectionCard {
                Text(
                    "No customers have balances past the ${settings.overdueGraceDays}-day grace period right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            InsetSectionCard {
                previews.forEachIndexed { idx, p ->
                    val checked = p.canPost && (selectedMap[p.customer.id] == true)
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        if (p.canPost) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 12.dp)
                                    .clip(CircleShape)
                                    .background(semantics.expense)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = checked,
                                    enabled = p.canPost && canOverride,
                                    onCheckedChange = { selectedMap[p.customer.id] = it }
                                )
                                NexusInitialAvatar(name = p.customer.name, photoPath = p.customer.photoPath, size = 38.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.customer.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "Overdue $currencySymbol${fmtFee(p.eligibleOverdueAmount)} · ${p.daysPastDue}d past due",
                                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    MoneyAmountText(
                                        amount = p.cappedTotal,
                                        currencySymbol = currencySymbol,
                                        kind = if (p.canPost) MoneyKind.EXPENSE else MoneyKind.DEFAULT,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    when {
                                        p.alreadyChargedThisCycle -> NexusStatusTag("Charged", NexusTagTone.SUCCESS)
                                        p.isExemptByCustomerToggle -> NexusStatusTag("Exempt", NexusTagTone.WARNING)
                                        p.wasCapped -> NexusStatusTag("Capped", NexusTagTone.PRIMARY)
                                    }
                                }
                            }
                            if (canOverride) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Apply late fees to this customer",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Switch(
                                        checked = p.customer.overdueChargeEnabled,
                                        onCheckedChange = { onToggleCustomerExempt(p.customer, it) }
                                    )
                                }
                            }
                        }
                    }
                    if (idx < previews.lastIndex) {
                        InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
                    }
                }
            }
        }
    }
}

private fun fmtFee(v: Double): String =
    com.example.core.util.NexusFormatters.formatDecimal2(v)
