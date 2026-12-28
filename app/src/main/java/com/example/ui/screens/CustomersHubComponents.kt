package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.util.NexusFormatters
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.TabularNumberStyle

@Composable
internal fun CustomerCard(
    customer: CustomerEntity,
    balance: Double,
    overdueAmount: Double,
    lastEntry: CreditLedgerEntity?,
    currencySymbol: String,
    onOpenLedger: () -> Unit,
    onCollectClick: () -> Unit,
    onCreditSaleClick: () -> Unit,
    onRequestClick: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val balColor = when {
        overdueAmount > 0.01 -> MaterialTheme.colorScheme.error
        balance > 0.01 -> semantics.warning
        else -> semantics.success
    }
    val previewSnippet = remember(lastEntry, currencySymbol) {
        if (lastEntry == null) {
            "No entries yet · Tap to start Khata chat"
        } else {
            val prefix = if (lastEntry.debit > 0.0) "Debit +${fmtLedgerMoney(currencySymbol, lastEntry.debit)}"
            else "Credit −${fmtLedgerMoney(currencySymbol, lastEntry.credit)}"
            val billTag = if (lastEntry.billInvoiceNo.isNotBlank()) " · Bill attached"
            else if (lastEntry.attachmentPath.isNotBlank()) " · Photo attached" else ""
            "$prefix$billTag · ${formatLedgerDateHeader(lastEntry.createdAtMs)}"
        }
    }

    Surface(
        onClick = onOpenLedger,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (overdueAmount > 0.01) MaterialTheme.colorScheme.error.copy(alpha = 0.35f) else semantics.borderSubtle
        ),
        modifier = Modifier.fillMaxWidth().testTag("customer_card_${customer.customerCode}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexusInitialAvatar(name = customer.name, photoPath = customer.photoPath, size = 48.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            customer.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (customer.identityTitle.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    customer.identityTitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                customer.segment,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (customer.companyName.isNotBlank()) {
                        Text(
                            customer.companyName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        previewSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (lastEntry != null && (lastEntry.billInvoiceNo.isNotBlank() || lastEntry.attachmentPath.isNotBlank())) {
                            MaterialTheme.colorScheme.primary
                        } else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (overdueAmount > 0.01) {
                        Text(
                            "Overdue ${fmtLedgerMoney(currencySymbol, overdueAmount)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (balance in -0.01..0.01) {
                        Surface(shape = RoundedCornerShape(50), color = semantics.success.copy(alpha = 0.14f)) {
                            Text(
                                text = "Settled",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantics.success,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        Text(
                            text = if (balance < -0.01) "Advance" else "You'll get",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = fmtLedgerMoney(currencySymbol, kotlin.math.abs(balance)),
                            style = MaterialTheme.typography.titleMedium.merge(MonoTabularStyle),
                            fontWeight = FontWeight.Bold,
                            color = balColor
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onOpenLedger) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Ledger Chat")
                }
                Button(onClick = onCollectClick) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Credit")
                }
                OutlinedButton(onClick = onCreditSaleClick) {
                    Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Debit")
                }
                if (balance > 0.01) {
                    OutlinedButton(
                        onClick = onRequestClick,
                        modifier = Modifier.testTag("customer_request_pay_${customer.customerCode}")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Remind")
                    }
                }
            }
        }
    }
}

@Composable
internal fun AgeingBucketTile(label: String, amount: Double, symbol: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                NexusFormatters.formatMoneyWhole(symbol, amount),
                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
