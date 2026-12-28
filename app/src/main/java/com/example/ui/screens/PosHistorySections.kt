package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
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
import com.example.core.database.CashierSalesSummary
import com.example.core.database.SaleEntity
import com.example.core.domain.DocStatus
import com.example.ui.components.AmendedFromHint
import com.example.ui.components.DocStatusBadge
import com.example.ui.components.FoldingActionCard
import com.example.ui.components.MorphingFilterTriggerButton
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.TabularNumberStyle
import com.example.core.util.NexusFormatters
import java.util.Date
import java.util.Locale

@Composable
internal fun PosDocFilterStrip(
    selectedFilter: String,
    matchingCount: Int,
    totalCount: Int,
    activePresetName: String? = null,
    onOpenFilters: () -> Unit,
    onClearFilter: () -> Unit
) {
    val label = when (selectedFilter) {
        "DRAFT" -> "Draft"
        "SUBMITTED" -> "Submitted"
        "CANCELLED" -> "Cancelled"
        else -> "All"
    }
    val activeCount = if (selectedFilter != "ALL") 1 else 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MorphingFilterTriggerButton(
            activeCount = activeCount,
            onClick = onOpenFilters,
            modifier = Modifier.testTag("pos_doc_filter_trigger")
        )
        if (activeCount > 0 || activePresetName != null) {
            InputChip(
                selected = true,
                onClick = onClearFilter,
                label = {
                    Text(
                        activePresetName ?: label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear filter", modifier = Modifier.size(16.dp))
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pos_doc_active_filter_chip")
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "$matchingCount of $totalCount",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun OrdersAndQuotesList(
    docs: List<SaleEntity>,
    currencySymbol: String,
    canCancel: Boolean = true,
    onView: (SaleEntity) -> Unit,
    onMarkDelivered: (SaleEntity) -> Unit,
    onConvert: (SaleEntity) -> Unit,
    onCancelDoc: (SaleEntity) -> Unit = {},
    onAmendDoc: (SaleEntity) -> Unit = {},
    onOpenTimeline: ((SaleEntity) -> Unit)? = null,
    onResetFilter: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (docs.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "No quotations or sales orders match this view.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onResetFilter != null) {
                    TextButton(
                        onClick = onResetFilter,
                        modifier = Modifier.testTag("quotes_reset_filter_button")
                    ) {
                        Text("Reset Filter")
                    }
                }
            }
        }
        return
    }
    var expandedDocId by remember { mutableStateOf<String?>(null) }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(docs, key = { it.id }, contentType = { "quote_order_doc" }) { doc ->
            val docState = DocStatus.fromCode(doc.docstatus)
            val isExpanded = expandedDocId == doc.id
            FoldingActionCard(
                expanded = isExpanded,
                onToggleExpanded = {
                    expandedDocId = if (isExpanded) null else doc.id
                },
                modifier = Modifier.testTag("quote_fold_card_${doc.invoiceNo}"),
                headerContent = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${doc.invoiceNo} · ${doc.docType.replace("_", " ")}", style = MaterialTheme.typography.titleSmall)
                            Text("${doc.customerName} · ${NexusFormatters.formatDateTimeShort(doc.createdAtMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmendedFromHint(doc.amendedFrom)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(fmtMoney(currencySymbol, doc.grandTotal), style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                            DocStatusBadge(docstatus = doc.docstatus)
                        }
                    }
                },
                expandedContent = {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { onView(doc) }) { Text("View / PDF") }
                        if (onOpenTimeline != null) {
                            TextButton(
                                onClick = { onOpenTimeline(doc) },
                                modifier = Modifier.testTag("quote_notes_${doc.invoiceNo}")
                            ) {
                                Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Notes")
                            }
                        }
                        if (doc.docType == "SALES_ORDER" && doc.status == "OPEN" && docState != DocStatus.CANCELLED) {
                            TextButton(onClick = { onMarkDelivered(doc) }) { Text("Mark Delivered") }
                        }
                        if (doc.status != "CONVERTED" && docState != DocStatus.CANCELLED) {
                            Button(onClick = { onConvert(doc) }) { Text("Convert to Invoice") }
                        }
                        if (canCancel && docState == DocStatus.SUBMITTED && doc.status != "CONVERTED") {
                            TextButton(onClick = { onCancelDoc(doc) }) {
                                Text("Cancel", color = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (docState == DocStatus.CANCELLED) {
                            OutlinedButton(onClick = { onAmendDoc(doc) }) {
                                Text("Amend")
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
internal fun InvoicesHistoryList(
    invoices: List<SaleEntity>,
    cashierSummaries: List<CashierSalesSummary>,
    canReturn: Boolean,
    currencySymbol: String,
    onViewReceipt: (SaleEntity) -> Unit,
    onRepeatInvoice: (SaleEntity) -> Unit,
    onOpenReturn: (SaleEntity) -> Unit,
    onCancelDoc: (SaleEntity) -> Unit = {},
    onAmendDoc: (SaleEntity) -> Unit = {},
    onOpenTimeline: ((SaleEntity) -> Unit)? = null,
    onResetFilter: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expandedInvId by remember { mutableStateOf<String?>(null) }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (cashierSummaries.isNotEmpty()) {
            item(key = "cashier_summary_header") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Today by Cashier", style = MaterialTheme.typography.titleSmall)
                        cashierSummaries.forEach { cs ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${cs.cashierName} (${cs.billCount} bills)", style = MaterialTheme.typography.bodySmall)
                                Text(fmtMoney(currencySymbol, cs.totalSales), style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        if (invoices.isEmpty()) {
            item(key = "empty_invoices") {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "No invoices match this view.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (onResetFilter != null) {
                            TextButton(
                                onClick = onResetFilter,
                                modifier = Modifier.testTag("invoices_reset_filter_button")
                            ) {
                                Text("Reset Filter")
                            }
                        }
                    }
                }
            }
        } else {
            items(invoices, key = { it.id }, contentType = { "invoice_row" }) { inv ->
                val docState = DocStatus.fromCode(inv.docstatus)
                val isExpanded = expandedInvId == inv.id
                FoldingActionCard(
                    expanded = isExpanded,
                    onToggleExpanded = {
                        expandedInvId = if (isExpanded) null else inv.id
                    },
                    modifier = Modifier.testTag("invoice_fold_card_${inv.invoiceNo}"),
                    headerContent = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(inv.invoiceNo, style = MaterialTheme.typography.titleSmall)
                                Text("${inv.customerName} · ${inv.cashierName} · ${NexusFormatters.formatDateTimeShort(inv.createdAtMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(inv.paymentSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (inv.appliedPricingRuleSummary.isNotBlank()) {
                                    Text(
                                        "Promo: ${inv.appliedPricingRuleSummary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LocalNexusSemanticColors.current.success,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                AmendedFromHint(inv.amendedFrom)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(fmtMoney(currencySymbol, inv.grandTotal), style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                                DocStatusBadge(docstatus = inv.docstatus)
                            }
                        }
                    },
                    expandedContent = {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(onClick = { onViewReceipt(inv) }) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Receipt")
                            }
                            TextButton(
                                onClick = { onRepeatInvoice(inv) },
                                modifier = Modifier.testTag("invoice_repeat_${inv.invoiceNo}")
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Repeat")
                            }
                            if (onOpenTimeline != null) {
                                TextButton(
                                    onClick = { onOpenTimeline(inv) },
                                    modifier = Modifier.testTag("invoice_notes_${inv.invoiceNo}")
                                ) {
                                    Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Notes")
                                }
                            }
                            if (canReturn && docState == DocStatus.SUBMITTED && (inv.status == "COMPLETED" || inv.status == "PARTIAL_RETURN")) {
                                TextButton(onClick = { onOpenReturn(inv) }) {
                                    Icon(Icons.Rounded.Undo, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Return", color = MaterialTheme.colorScheme.error)
                                }
                                TextButton(onClick = { onCancelDoc(inv) }) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (docState == DocStatus.CANCELLED) {
                                OutlinedButton(onClick = { onAmendDoc(inv) }) {
                                    Text("Amend")
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}
