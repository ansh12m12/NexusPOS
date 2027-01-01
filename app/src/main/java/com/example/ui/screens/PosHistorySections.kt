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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.CashierSalesSummary
import com.example.core.database.SaleEntity
import com.example.core.domain.DocStatus
import com.example.core.util.NexusFormatters
import com.example.ui.components.AmendedFromHint
import com.example.ui.components.DateGroupHeader
import com.example.ui.components.DocStatusBadge
import com.example.ui.components.FoldingActionCard
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetRowItem
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.InsetSectionHeader
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.MorphingFilterTriggerButton
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun saleDayKey(cal: Calendar): Int =
    cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)

private fun groupSalesByDate(sales: List<SaleEntity>): List<Pair<String, List<SaleEntity>>> {
    val now = Calendar.getInstance()
    val todayKey = saleDayKey(now)
    val yesterdayCal = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    val yesterdayKey = saleDayKey(yesterdayCal)
    val dateFormat = SimpleDateFormat("EEE, d MMM", Locale.getDefault())

    return sales
        .groupBy { s ->
            val cal = Calendar.getInstance().apply { timeInMillis = s.createdAtMs }
            when (saleDayKey(cal)) {
                todayKey -> "Today"
                yesterdayKey -> "Yesterday"
                else -> dateFormat.format(Date(s.createdAtMs))
            }
        }
        .entries
        .map { it.key to it.value }
}

private fun saleMoneyKind(doc: SaleEntity): MoneyKind = when (DocStatus.fromCode(doc.docstatus)) {
    DocStatus.CANCELLED -> MoneyKind.EXPENSE
    DocStatus.DRAFT -> MoneyKind.NEUTRAL
    DocStatus.SUBMITTED -> if (doc.status == "PARTIAL_RETURN") MoneyKind.WARNING else MoneyKind.INCOME
}

@Composable
internal fun PosDocFilterStrip(
    selectedFilter: String,
    matchingCount: Int,
    totalCount: Int,
    activePresetName: String? = null,
    searchQuery: String = "",
    onSearchQueryChange: ((String) -> Unit)? = null,
    searchPlaceholder: String = "Search invoice #, customer, or payment",
    onOpenFilters: () -> Unit,
    onClearFilter: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val label = when (selectedFilter) {
        "DRAFT" -> "Draft"
        "SUBMITTED" -> "Submitted"
        "CANCELLED" -> "Cancelled"
        else -> "All"
    }
    val activeCount = if (selectedFilter != "ALL") 1 else 0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (onSearchQueryChange != null) {
            Surface(
                color = semantics.inputResting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = searchPlaceholder,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pos_doc_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                    shape = CircleShape,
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
                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
    val grouped = remember(docs) { groupSalesByDate(docs) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        grouped.forEach { (dateLabel, dayDocs) ->
            val dayTotal = dayDocs
                .filter { DocStatus.fromCode(it.docstatus) != DocStatus.CANCELLED }
                .sumOf { it.grandTotal }
            item(key = "quote_date_$dateLabel", contentType = "date_header") {
                DateGroupHeader(
                    dateLabel = dateLabel,
                    summaryText = "${dayDocs.size} · ${fmtMoney(currencySymbol, dayTotal)}",
                    summaryKind = MoneyKind.NEUTRAL,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(dayDocs, key = { it.id }, contentType = { "quote_order_doc" }) { doc ->
                val docState = DocStatus.fromCode(doc.docstatus)
                val isExpanded = expandedDocId == doc.id
                val kind = saleMoneyKind(doc)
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
                                Text(
                                    "${doc.invoiceNo} · ${doc.docType.replace("_", " ")}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "${doc.customerName} · ${NexusFormatters.formatDateTimeShort(doc.createdAtMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AmendedFromHint(doc.amendedFrom)
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                MoneyAmountText(
                                    amount = doc.grandTotal,
                                    currencySymbol = currencySymbol,
                                    kind = kind,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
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
                                Button(onClick = { onConvert(doc) }, shape = CircleShape) { Text("Convert to Invoice") }
                            }
                            if (canCancel && docState == DocStatus.SUBMITTED && doc.status != "CONVERTED") {
                                TextButton(onClick = { onCancelDoc(doc) }) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (docState == DocStatus.CANCELLED) {
                                OutlinedButton(onClick = { onAmendDoc(doc) }, shape = CircleShape) {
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
    val semantics = LocalNexusSemanticColors.current
    var expandedInvId by remember { mutableStateOf<String?>(null) }
    val grouped = remember(invoices) { groupSalesByDate(invoices) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (cashierSummaries.isNotEmpty()) {
            item(key = "cashier_summary_header", contentType = "cashier_summary") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    InsetSectionHeader("Today by Cashier")
                    InsetSectionCard {
                        cashierSummaries.forEachIndexed { idx, cs ->
                            InsetRowItem(
                                title = cs.cashierName,
                                subtitle = if (cs.billCount == 1) "1 bill" else "${cs.billCount} bills",
                                leadingIcon = Icons.Rounded.Person,
                                leadingTint = semantics.income,
                                leadingContainer = semantics.incomeContainer,
                                trailingContent = {
                                    MoneyAmountText(
                                        amount = cs.totalSales,
                                        currencySymbol = currencySymbol,
                                        kind = MoneyKind.INCOME,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            )
                            if (idx < cashierSummaries.lastIndex) {
                                InsetRowDivider(startIndent = 58.dp)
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
            grouped.forEach { (dateLabel, dayInvoices) ->
                val dayIncome = dayInvoices
                    .filter { DocStatus.fromCode(it.docstatus) != DocStatus.CANCELLED }
                    .sumOf { it.grandTotal }
                item(key = "inv_date_$dateLabel", contentType = "date_header") {
                    DateGroupHeader(
                        dateLabel = dateLabel,
                        summaryText = "${dayInvoices.size} · ${fmtMoney(currencySymbol, dayIncome)}",
                        summaryKind = MoneyKind.INCOME,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(dayInvoices, key = { it.id }, contentType = { "invoice_row" }) { inv ->
                    val docState = DocStatus.fromCode(inv.docstatus)
                    val isExpanded = expandedInvId == inv.id
                    val kind = saleMoneyKind(inv)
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
                                    Text(
                                        inv.invoiceNo,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "${inv.customerName} · ${inv.cashierName} · ${NexusFormatters.formatDateTimeShort(inv.createdAtMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val isCreditInv = inv.creditTotal > 0.009
                                        val isSplitInv = inv.paymentSummary.contains("+")
                                        val badgeLabel = when {
                                            isCreditInv && inv.paidTotal > 0.009 -> "SPLIT + CREDIT"
                                            isCreditInv -> "CREDIT"
                                            isSplitInv -> "SPLIT"
                                            inv.paymentSummary.contains("UPI", true) -> "UPI"
                                            inv.paymentSummary.contains("CARD", true) -> "CARD"
                                            inv.paymentSummary.contains("CASH", true) -> "CASH"
                                            else -> ""
                                        }
                                        if (badgeLabel.isNotBlank()) {
                                            val badgeBg = when {
                                                isCreditInv -> semantics.warningContainer
                                                badgeLabel == "CASH" -> semantics.incomeContainer
                                                else -> MaterialTheme.colorScheme.secondaryContainer
                                            }
                                            val badgeFg = when {
                                                isCreditInv -> semantics.warning
                                                badgeLabel == "CASH" -> semantics.income
                                                else -> MaterialTheme.colorScheme.onSecondaryContainer
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = badgeBg
                                            ) {
                                                Text(
                                                    text = badgeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeFg,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            inv.paymentSummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (inv.appliedPricingRuleSummary.isNotBlank()) {
                                        Text(
                                            "Promo: ${inv.appliedPricingRuleSummary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantics.income,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    AmendedFromHint(inv.amendedFrom)
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    MoneyAmountText(
                                        amount = inv.grandTotal,
                                        currencySymbol = currencySymbol,
                                        kind = kind,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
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
                                        Icon(Icons.Rounded.Undo, contentDescription = null, tint = semantics.expense, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Return", color = semantics.expense)
                                    }
                                    TextButton(onClick = { onCancelDoc(inv) }) {
                                        Text("Cancel", color = semantics.expense)
                                    }
                                }
                                if (docState == DocStatus.CANCELLED) {
                                    OutlinedButton(onClick = { onAmendDoc(inv) }, shape = CircleShape) {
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
}
