package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import com.example.ui.components.NexusCardSkeleton
import com.example.ui.components.NexusListRowSkeleton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.automation.MessageDispatcher
import com.example.core.data.BusinessInsightsSnapshot
import com.example.core.data.BusinessIntelligenceEngine
import com.example.core.data.CategoryMarginRow
import com.example.core.data.DeadStockItem
import com.example.core.data.InsightAlertSeverity
import com.example.core.data.PeakHourBucket
import com.example.core.data.PeriodDelta
import com.example.core.data.ReceivablesAgingBucket
import com.example.core.data.ReorderForecastItem
import com.example.core.data.ReorderRisk
import com.example.core.data.ReportPeriod
import com.example.core.data.SmartAlert
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.TabularNumberStyle
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun BusinessInsightsTab(
    period: ReportPeriod,
    snapshot: BusinessInsightsSnapshot?,
    businessName: String,
    ownerPhone: String,
    defaultCountryCode: String,
    canSeeProfit: Boolean,
    currencySymbol: String,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("finance_insights_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                ReportPeriod.entries.forEach { p ->
                    FilterChip(
                        selected = period == p,
                        onClick = { onSelectPeriod(p) },
                        label = { Text(p.shortLabel) },
                        modifier = Modifier.testTag("insights_period_${p.shortLabel.lowercase()}")
                    )
                }
            }
        }

        if (snapshot == null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NexusCardSkeleton(height = 148.dp)
                    NexusCardSkeleton(height = 112.dp)
                    repeat(3) {
                        NexusListRowSkeleton(showAvatar = true)
                    }
                }
            }
            return@LazyColumn
        }

        // Daily Owner Digest hero card
        item {
            DailyDigestCard(
                digestText = snapshot.dailyDigestText,
                onWhatsApp = {
                    val ok = MessageDispatcher.openWhatsApp(
                        context = context,
                        phone = ownerPhone,
                        message = snapshot.dailyDigestText,
                        defaultCountryCode = defaultCountryCode
                    )
                    if (!ok) {
                        MessageDispatcher.openShareSheet(context, snapshot.dailyDigestText, "Share Owner Digest")
                    }
                },
                onShare = {
                    MessageDispatcher.openShareSheet(context, snapshot.dailyDigestText, "Share Owner Digest")
                },
                onCopy = {
                    clipboard.setText(AnnotatedString(snapshot.dailyDigestText))
                    onShowMessage("Daily digest copied to clipboard")
                }
            )
        }

        // Period-over-Period Growth Deltas
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Growth vs Previous Period", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DeltaKpiCard(
                        delta = snapshot.revenueDelta,
                        valueText = fmtMoney(currencySymbol, snapshot.revenueDelta.currentValue),
                        prevText = "Prev ${fmtMoney(currencySymbol, snapshot.revenueDelta.previousValue)}",
                        modifier = Modifier.weight(1f)
                    )
                    DeltaKpiCard(
                        delta = snapshot.billsDelta,
                        valueText = snapshot.currentMetrics.billCount.toString(),
                        prevText = "Prev ${snapshot.previousMetrics.billCount}",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DeltaKpiCard(
                        delta = snapshot.aovDelta,
                        valueText = fmtMoney(currencySymbol, snapshot.aovDelta.currentValue),
                        prevText = "Prev ${fmtMoney(currencySymbol, snapshot.aovDelta.previousValue)}",
                        modifier = Modifier.weight(1f)
                    )
                    if (canSeeProfit) {
                        DeltaKpiCard(
                            delta = snapshot.netProfitDelta,
                            valueText = fmtMoney(currencySymbol, snapshot.netProfitDelta.currentValue),
                            prevText = "Prev ${fmtMoney(currencySymbol, snapshot.netProfitDelta.previousValue)}",
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Net Profit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Hidden", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Manager/Owner only", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Smart Alerts
        if (snapshot.alerts.isNotEmpty()) {
            item {
                Text("Smart Alerts", style = MaterialTheme.typography.titleSmall)
            }
            items(
                items = snapshot.alerts,
                key = { "${it.severity.name}_${it.title}_${it.detail}" },
                contentType = { "smart_alert" }
            ) { alert ->
                SmartAlertCard(alert = alert)
            }
        }

        // Peak Hours Activity
        item {
            PeakHoursCard(
                buckets = snapshot.peakHours,
                busiestLabel = snapshot.busiestBlockLabel,
                currencySymbol = currencySymbol
            )
        }

        // Category Margin Breakdown
        if (snapshot.categoryMargins.isNotEmpty()) {
            item {
                CategoryMarginsCard(
                    rows = snapshot.categoryMargins,
                    canSeeProfit = canSeeProfit,
                    currencySymbol = currencySymbol
                )
            }
        }

        // Smart Reorder Forecast
        item {
            ReorderForecastCard(
                items = snapshot.reorderForecast,
                canSeeProfit = canSeeProfit,
                currencySymbol = currencySymbol,
                onShareRestock = {
                    val text = BusinessIntelligenceEngine.formatRestockShareText(
                        businessName = businessName,
                        items = snapshot.reorderForecast.take(25),
                        currencySymbol = currencySymbol
                    )
                    MessageDispatcher.openShareSheet(context, text, "Share Smart Restock List")
                }
            )
        }

        // Dead / Slow-Moving Stock
        if (snapshot.deadStock.isNotEmpty()) {
            item {
                DeadStockCard(
                    items = snapshot.deadStock,
                    totalCapital = snapshot.deadStockCapital,
                    canSeeProfit = canSeeProfit,
                    currencySymbol = currencySymbol
                )
            }
        }

        // Receivables Aging
        if (snapshot.totalReceivables > 0.01) {
            item {
                ReceivablesAgingCard(
                    buckets = snapshot.receivablesAging,
                    totalReceivables = snapshot.totalReceivables,
                    currencySymbol = currencySymbol
                )
            }
        }
    }
}

@Composable
private fun DailyDigestCard(
    digestText: String,
    onWhatsApp: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Owner Daily Digest",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = digestText,
                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onWhatsApp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("digest_whatsapp_button")
                ) {
                    Text("WhatsApp", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("digest_share_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("digest_copy_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy digest", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun DeltaKpiCard(
    delta: PeriodDelta,
    valueText: String,
    prevText: String,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    val badgeColor = if (delta.isImproving) semantics.success else MaterialTheme.colorScheme.error
    val badgeContainer = if (delta.isImproving) semantics.successContainer else MaterialTheme.colorScheme.errorContainer
    val pctText = delta.deltaPercent?.let {
        val sign = if (it >= 0.0) "+" else ""
        "$sign${com.example.core.util.NexusFormatters.formatDecimal1(it)}%"
    } ?: if (delta.currentValue > 0.0) "New" else "0%"

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(delta.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(shape = RoundedCornerShape(50), color = badgeContainer) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = if (delta.isImproving) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(pctText, style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle), color = badgeColor, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Text(valueText, style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(prevText, style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun SmartAlertCard(alert: SmartAlert) {
    val semantics = LocalNexusSemanticColors.current
    val (bg, fg, icon) = when (alert.severity) {
        InsightAlertSeverity.CRITICAL -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.error, Icons.Rounded.WarningAmber)
        InsightAlertSeverity.WARNING -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.tertiary, Icons.Rounded.WarningAmber)
        InsightAlertSeverity.INFO -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.secondary, Icons.Rounded.Info)
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = bg.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(alert.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(alert.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (alert.actionHint.isNotBlank()) {
                    Text(alert.actionHint, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun PeakHoursCard(
    buckets: List<PeakHourBucket>,
    busiestLabel: String,
    currencySymbol: String
) {
    val barColor = MaterialTheme.colorScheme.primary
    val peakColor = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxRev = (buckets.maxOfOrNull { if (it.revenue.isFinite()) it.revenue else 0.0 } ?: 1.0).coerceAtLeast(1.0)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalNexusSemanticColors.current.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Peak Billing Hours", style = MaterialTheme.typography.titleSmall)
                }
                Text("Peak: $busiestLabel", style = MaterialTheme.typography.labelSmall, color = peakColor, fontWeight = FontWeight.SemiBold)
            }
            if (buckets.all { it.revenue <= 0.0 }) {
                Text("No billing timestamps in this period yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Canvas(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                    val count = buckets.size.coerceAtLeast(1)
                    val gap = 6f
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(6f)
                    buckets.forEachIndexed { idx, bucket ->
                        val left = idx * (barW + gap)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        val safeRev = if (bucket.revenue.isFinite()) bucket.revenue.coerceAtLeast(0.0) else 0.0
                        if (safeRev > 0.0) {
                            val h = ((safeRev / maxRev) * size.height).toFloat().coerceIn(6f, size.height)
                            drawRoundRect(
                                color = if (bucket.isPeak) peakColor else barColor,
                                topLeft = Offset(left, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("12a", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("8a", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("2p", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("8p", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("12a", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val topBlock = buckets.maxByOrNull { it.revenue }
                if (topBlock != null && topBlock.revenue > 0.0) {
                    Text(
                        text = "Busiest slot ${topBlock.label}: ${topBlock.billCount} bill(s) · ${fmtMoney(currencySymbol, topBlock.revenue)}",
                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryMarginsCard(
    rows: List<CategoryMarginRow>,
    canSeeProfit: Boolean,
    currencySymbol: String
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalNexusSemanticColors.current.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (canSeeProfit) "Category Margin & Profit" else "Category Revenue Share",
                style = MaterialTheme.typography.titleSmall
            )
            rows.take(8).forEach { row ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(row.category, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(
                            text = if (canSeeProfit) {
                                "${fmtMoney(currencySymbol, row.revenue)} · ${com.example.core.util.NexusFormatters.formatDecimal1(row.marginPercent)}% margin"
                            } else {
                                "${fmtMoney(currencySymbol, row.revenue)} (${com.example.core.util.NexusFormatters.formatDecimal0(row.sharePercent)}%)"
                            },
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (row.sharePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                    if (canSeeProfit) {
                        Text(
                            text = "Profit ${fmtMoney(currencySymbol, row.grossProfit)} · ${trimPosQty(row.unitsSold)} units sold",
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReorderForecastCard(
    items: List<ReorderForecastItem>,
    canSeeProfit: Boolean,
    currencySymbol: String,
    onShareRestock: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Smart Reorder Forecast", style = MaterialTheme.typography.titleSmall)
                }
                if (items.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onShareRestock,
                        modifier = Modifier.testTag("insights_share_restock_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share List")
                    }
                }
            }
            if (items.isEmpty()) {
                Text("All active SKUs have healthy stock cover based on 30-day sales velocity.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("Suggested quantities target 14 days of sales cover (30-day run rate).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                items.take(8).forEach { item ->
                    val isUrgent = item.risk == ReorderRisk.CRITICAL
                    val badgeBg = if (isUrgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer
                    val badgeFg = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                    val daysText = when (val d = item.daysRemaining) {
                        null -> "Below min"
                        0.0 -> "OUT"
                        else -> "${com.example.core.util.NexusFormatters.formatDecimal1(d)}d left"
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "Stock ${trimPosQty(item.currentStock)} · Burn ${com.example.core.util.NexusFormatters.formatDecimal1(item.avgDailySales)}/d · Order ${trimPosQty(item.suggestedOrderQty)} ${item.unit}" +
                                    if (canSeeProfit && item.estimatedCost > 0.0) " (${fmtMoney(currencySymbol, item.estimatedCost)})" else "",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(shape = RoundedCornerShape(50), color = badgeBg) {
                            Text(daysText, style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle), color = badgeFg, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeadStockCard(
    items: List<DeadStockItem>,
    totalCapital: Double,
    canSeeProfit: Boolean,
    currencySymbol: String
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalNexusSemanticColors.current.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Slow & Dead Stock (30d)", style = MaterialTheme.typography.titleSmall)
                if (canSeeProfit) {
                    Text(fmtMoney(currencySymbol, totalCapital), style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle), color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                }
            }
            items.take(6).forEach { item ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${item.productName} (${trimPosQty(item.stockQty)} ${item.unit})", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        text = if (canSeeProfit) fmtMoney(currencySymbol, item.tiedUpValue) else "${trimPosQty(item.soldLast30Days)} sold",
                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceivablesAgingCard(
    buckets: List<ReceivablesAgingBucket>,
    totalReceivables: Double,
    currencySymbol: String
) {
    val safeTotal = (if (totalReceivables.isFinite()) totalReceivables else 0.0).coerceAtLeast(1.0)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalNexusSemanticColors.current.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Khata Receivables Aging", style = MaterialTheme.typography.titleSmall)
                Text(fmtMoney(currencySymbol, totalReceivables), style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
            }
            buckets.forEach { b ->
                val safeAmt = if (b.amount.isFinite()) abs(b.amount) else 0.0
                val frac = (safeAmt / safeTotal).toFloat().coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${b.label} (${b.customerCount} acct)", style = MaterialTheme.typography.bodySmall)
                        Text(fmtMoney(currencySymbol, b.amount), style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle))
                    }
                    LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(6.dp))
                }
            }
        }
    }
}
