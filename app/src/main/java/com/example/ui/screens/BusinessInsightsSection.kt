package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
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
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.CookbookBarChart
import com.example.ui.components.CookbookBarEntry
import com.example.ui.components.CookbookChartSlice
import com.example.ui.components.CookbookDonutChart
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.InsetSectionHeader
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusCardSkeleton
import com.example.ui.components.NexusListRowSkeleton
import com.example.ui.theme.EbkPrimaryDeepDark
import com.example.ui.theme.EbkPrimaryDeepLight
import com.example.ui.theme.EbkPrimaryLight
import com.example.ui.theme.adaptiveHeroGradient
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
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
                    CapsuleFilterChip(
                        label = p.shortLabel,
                        selected = period == p,
                        onClick = { onSelectPeriod(p) },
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
                InsetSectionHeader("Growth vs Previous Period")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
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
                            shape = RoundedCornerShape(NexusRadius.lg),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = NexusElevation.card,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Net Profit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Hidden", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("Owner/Manager only", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Smart Alerts
        if (snapshot.alerts.isNotEmpty()) {
            item {
                InsetSectionHeader("Smart Alerts")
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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val gradientColors = adaptiveHeroGradient(MaterialTheme.colorScheme.primary, isDark)
    val heroCtaBg = if (isDark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val heroCtaTint = if (isDark) MaterialTheme.colorScheme.onPrimary else gradientColors.first()
    val pillBg = Color.White.copy(alpha = if (isDark) 0.14f else 0.18f)

    Surface(
        shape = RoundedCornerShape(NexusRadius.xl),
        color = Color.Transparent,
        shadowElevation = if (isDark) 2.dp else 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(132.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.13f), Color.Transparent)
                        )
                    )
            )
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Owner Daily Digest",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
                Text(
                    text = digestText,
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                    color = Color.White.copy(alpha = 0.88f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(role = Role.Button, onClick = onWhatsApp)
                            .testTag("digest_whatsapp_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(shape = RoundedCornerShape(NexusRadius.pill), color = heroCtaBg, modifier = Modifier.fillMaxWidth()) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text("WhatsApp", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = heroCtaTint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(role = Role.Button, onClick = onShare)
                            .testTag("digest_share_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(shape = RoundedCornerShape(NexusRadius.pill), color = pillBg, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Share", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1)
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable(role = Role.Button, onClick = onCopy)
                            .testTag("digest_copy_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(shape = CircleShape, color = pillBg, modifier = Modifier.size(36.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy digest", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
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
    val badgeColor = if (delta.isImproving) semantics.income else semantics.expense
    val badgeContainer = if (delta.isImproving) semantics.incomeContainer else semantics.expenseContainer
    val pctText = delta.deltaPercent?.let {
        val sign = if (it >= 0.0) "+" else ""
        "● $sign${com.example.core.util.NexusFormatters.formatDecimal1(it)}%"
    } ?: if (delta.currentValue > 0.0) "● New" else "● 0%"

    Surface(
        shape = RoundedCornerShape(NexusRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = NexusElevation.card,
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(72.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(badgeColor.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
            )
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        delta.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(shape = RoundedCornerShape(NexusRadius.pill), color = badgeContainer) {
                        Text(
                            pctText,
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                            color = badgeColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    valueText,
                    style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    prevText,
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.72f))
                )
            }
        }
    }
}

@Composable
private fun SmartAlertCard(alert: SmartAlert) {
    val semantics = LocalNexusSemanticColors.current
    val (bg, fg, icon) = when (alert.severity) {
        InsightAlertSeverity.CRITICAL -> Triple(semantics.expenseContainer, semantics.expense, Icons.Rounded.WarningAmber)
        InsightAlertSeverity.WARNING -> Triple(semantics.warningContainer, semantics.warning, Icons.Rounded.WarningAmber)
        InsightAlertSeverity.INFO -> Triple(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f), MaterialTheme.colorScheme.primary, Icons.Rounded.Info)
    }
    Surface(
        shape = RoundedCornerShape(NexusRadius.md),
        color = bg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(fg)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(19.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(alert.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(alert.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (alert.actionHint.isNotBlank()) {
                        Text(alert.actionHint, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.SemiBold)
                    }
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
    val semantics = LocalNexusSemanticColors.current
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    val peakColor = MaterialTheme.colorScheme.primary
    val trackColor = semantics.tonalSurface
    val maxRev = (buckets.maxOfOrNull { if (it.revenue.isFinite()) it.revenue else 0.0 } ?: 1.0).coerceAtLeast(1.0)

    Surface(
        shape = RoundedCornerShape(NexusRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = NexusElevation.card,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Peak Billing Hours", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                }
                Surface(shape = RoundedCornerShape(NexusRadius.pill), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        "Peak $busiestLabel",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            if (buckets.all { it.revenue <= 0.0 }) {
                Text("No billing timestamps in this period yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val barEntries = buckets.mapIndexed { idx, bucket ->
                    val shortLbl = bucket.label
                        .substringBefore("-")
                        .substringBefore(" ")
                        .trim()
                        .let { raw ->
                            if (buckets.size > 8 && idx % 2 != 0 && !bucket.isPeak) "" else raw
                        }
                    CookbookBarEntry(
                        label = bucket.label,
                        shortLabel = shortLbl,
                        value = bucket.revenue,
                        formattedValue = fmtMoney(currencySymbol, bucket.revenue),
                        detail = "${bucket.billCount} bill(s)",
                        isHighlight = bucket.isPeak
                    )
                }
                CookbookBarChart(
                    entries = barEntries,
                    chartHeight = 112.dp,
                    barColor = barColor,
                    highlightColor = peakColor,
                    trackColor = trackColor
                )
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
    val semantics = LocalNexusSemanticColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        InsetSectionHeader(if (canSeeProfit) "Category Margin & Profit" else "Category Revenue Share")
        InsetSectionCard {
            val capped = rows.take(8)
            if (capped.size >= 2) {
                val sliceColors = listOf(
                    MaterialTheme.colorScheme.primary,
                    semantics.income,
                    semantics.warning,
                    Color(0xFF0EA5E9),
                    semantics.expense,
                    Color(0xFF6366F1)
                )
                val topSlices = capped.take(5).mapIndexed { idx, row ->
                    CookbookChartSlice(
                        id = row.category,
                        label = row.category,
                        value = row.revenue,
                        color = sliceColors[idx % sliceColors.size],
                        formattedValue = fmtMoney(currencySymbol, row.revenue)
                    )
                }
                val totalRev = rows.sumOf { it.revenue }
                CookbookDonutChart(
                    slices = topSlices,
                    centerTitle = "Revenue",
                    centerValue = fmtMoney(currencySymbol, totalRev),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                )
                InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
            }
            capped.forEachIndexed { idx, row ->
                val frac = (row.sharePercent / 100.0).toFloat().coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(row.category, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(
                            text = if (canSeeProfit) {
                                "${fmtMoney(currencySymbol, row.revenue)} · ${com.example.core.util.NexusFormatters.formatDecimal1(row.marginPercent)}%"
                            } else {
                                "${fmtMoney(currencySymbol, row.revenue)} (${com.example.core.util.NexusFormatters.formatDecimal0(row.sharePercent)}%)"
                            },
                            style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(semantics.tonalSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac.coerceAtLeast(0.03f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    if (canSeeProfit) {
                        Text(
                            text = "Profit ${fmtMoney(currencySymbol, row.grossProfit)} · ${trimPosQty(row.unitsSold)} units sold",
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (idx < capped.lastIndex) {
                    InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        InsetSectionHeader(
            title = "Smart Reorder Forecast",
            actionText = if (items.isNotEmpty()) "Share List" else null,
            onActionClick = if (items.isNotEmpty()) onShareRestock else null
        )
        InsetSectionCard {
            if (items.isEmpty()) {
                Text(
                    "All active SKUs have healthy stock cover based on 30-day sales velocity.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text("Targeting 14d sales cover", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(role = Role.Button, onClick = onShareRestock)
                            .testTag("insights_share_restock_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(shape = RoundedCornerShape(NexusRadius.pill), color = MaterialTheme.colorScheme.primaryContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Text("Share", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
                val capped = items.take(8)
                capped.forEachIndexed { idx, item ->
                    val isUrgent = item.risk == ReorderRisk.CRITICAL
                    val badgeBg = if (isUrgent) semantics.expenseContainer else semantics.warningContainer
                    val badgeFg = if (isUrgent) semantics.expense else semantics.warning
                    val daysText = when (val d = item.daysRemaining) {
                        null -> "● Below min"
                        0.0 -> "● OUT"
                        else -> "● ${com.example.core.util.NexusFormatters.formatDecimal1(d)}d left"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.productName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "Stock ${trimPosQty(item.currentStock)} · Burn ${com.example.core.util.NexusFormatters.formatDecimal1(item.avgDailySales)}/d · Order ${trimPosQty(item.suggestedOrderQty)} ${item.unit}" +
                                    if (canSeeProfit && item.estimatedCost > 0.0) " (${fmtMoney(currencySymbol, item.estimatedCost)})" else "",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(shape = RoundedCornerShape(NexusRadius.pill), color = badgeBg) {
                            Text(
                                daysText,
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (idx < capped.lastIndex) {
                        InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "SLOW & DEAD STOCK (30D)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (canSeeProfit) {
                MoneyAmountText(
                    amount = totalCapital,
                    currencySymbol = currencySymbol,
                    kind = MoneyKind.WARNING,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
        InsetSectionCard {
            val capped = items.take(6)
            capped.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${item.productName} (${trimPosQty(item.stockQty)} ${item.unit})",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (canSeeProfit) {
                        MoneyAmountText(
                            amount = item.tiedUpValue,
                            currencySymbol = currencySymbol,
                            kind = MoneyKind.DEFAULT,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    } else {
                        Text(
                            text = "${trimPosQty(item.soldLast30Days)} sold",
                            style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (idx < capped.lastIndex) {
                    InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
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
    val semantics = LocalNexusSemanticColors.current
    val safeTotal = (if (totalReceivables.isFinite()) totalReceivables else 0.0).coerceAtLeast(1.0)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "KHATA RECEIVABLES AGING",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MoneyAmountText(
                amount = totalReceivables,
                currencySymbol = currencySymbol,
                kind = MoneyKind.EXPENSE,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
        InsetSectionCard {
            buckets.forEachIndexed { idx, b ->
                val safeAmt = if (b.amount.isFinite()) abs(b.amount) else 0.0
                val frac = (safeAmt / safeTotal).toFloat().coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${b.label} (${b.customerCount} acct)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        MoneyAmountText(
                            amount = b.amount,
                            currencySymbol = currencySymbol,
                            kind = MoneyKind.DEFAULT,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(semantics.tonalSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac.coerceAtLeast(0.03f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(if (idx >= buckets.lastIndex) semantics.expense else MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                if (idx < buckets.lastIndex) {
                    InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
                }
            }
        }
    }
}
