package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.database.AuditLogEntity
import com.example.core.database.LoyaltyTodaySummary
import com.example.core.database.PaymentSplitSummary
import com.example.core.database.TodaySalesSummary
import com.example.core.util.NexusFormatters
import com.example.ui.components.AnimatedTabularNumber
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CookbookCircularGauge
import com.example.ui.components.DateGroupHeader
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.MiniSparkline
import com.example.ui.components.MoneyKind
import com.example.ui.components.SplitMeterBar
import com.example.ui.components.TonalSummaryCard
import com.example.ui.components.moneyColorFor
import com.example.ui.components.moneyContainerFor
import com.example.ui.theme.EbkExpenseDark
import com.example.ui.theme.EbkIncomeDark
import com.example.ui.theme.EbkNeutralDark
import com.example.ui.theme.EbkPrimaryDeepDark
import com.example.ui.theme.EbkPrimaryDeepLight
import com.example.ui.theme.EbkPrimaryLight
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.LocalNexusStyleTokens
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.adaptiveHeroGradient
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun DashboardHeroCard(
    employeeName: String,
    todaySales: TodaySalesSummary,
    productCount: Int,
    loyaltyToday: LoyaltyTodaySummary,
    paymentSplits: List<PaymentSplitSummary>,
    weeklySparkPoints: List<Double>,
    currencySymbol: String,
    onNewBillClick: () -> Unit,
    modifier: Modifier = Modifier,
    todayExpensesTotal: Double = 0.0
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val style = LocalNexusStyleTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val heroGradient = adaptiveHeroGradient(primary, isDark)
    val heroInk = Color.White
    val heroMuted = Color.White.copy(alpha = 0.80f)
    val heroPillBg = Color.White.copy(alpha = 0.16f)
    val heroCtaBg = if (isDark) primary else MaterialTheme.colorScheme.surface
    val heroCtaInk = if (isDark) MaterialTheme.colorScheme.onPrimary else heroGradient.first()

    val activeSplits = remember(paymentSplits) {
        paymentSplits.filter { abs(it.total) > 0.01 }
    }
    val creditTotal = remember(activeSplits) {
        activeSplits
            .filter {
                it.method.contains("CREDIT", ignoreCase = true) ||
                    it.method.contains("KHATA", ignoreCase = true)
            }
            .sumOf { it.total.coerceAtLeast(0.0) }
    }
    val collectedTotal = remember(todaySales.grossSales, creditTotal) {
        (todaySales.grossSales - creditTotal).coerceAtLeast(0.0)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.cornerXl))
            .background(Brush.linearGradient(heroGradient))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Eyebrow + active cashier chip (no border soup)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.dash_today_sales),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = heroMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(heroPillBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = employeeName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = heroInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Bold hero figure + crisp sparkline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AnimatedTabularNumber(
                        targetValue = todaySales.grossSales,
                        formatter = { amt -> NexusFormatters.formatMoneyGrouped(currencySymbol, amt) },
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 31.sp,
                            lineHeight = 36.sp,
                            letterSpacing = (-0.6).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = heroInk
                    )
                    Spacer(Modifier.height(4.dp))
                    val billsText = if (todaySales.billCount == 1) "1 bill today" else "${todaySales.billCount} bills today"
                    val loyaltySuffix = if (loyaltyToday.issuedToday > 0 || loyaltyToday.redeemedToday > 0) {
                        " · +${loyaltyToday.issuedToday}/-${loyaltyToday.redeemedToday} pts"
                    } else ""
                    Text(
                        text = "$billsText · $productCount SKUs$loyaltySuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = heroMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                MiniSparkline(
                    values = weeklySparkPoints,
                    lineColor = EbkIncomeDark,
                    modifier = Modifier
                        .width(82.dp)
                        .height(34.dp)
                )
            }

            // Clean translucent meter bar on cobalt hero
            if (collectedTotal > 0.0 || todayExpensesTotal > 0.0 || creditTotal > 0.0) {
                val safeTotal = (collectedTotal + todayExpensesTotal + creditTotal).coerceAtLeast(1.0)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (collectedTotal > 0.0) {
                            Box(
                                Modifier
                                    .weight((collectedTotal / safeTotal).toFloat().coerceAtLeast(0.03f))
                                    .height(5.dp)
                                    .background(EbkIncomeDark)
                            )
                        }
                        if (todayExpensesTotal > 0.0) {
                            Box(
                                Modifier
                                    .weight((todayExpensesTotal / safeTotal).toFloat().coerceAtLeast(0.03f))
                                    .height(5.dp)
                                    .background(EbkExpenseDark)
                            )
                        }
                        if (creditTotal > 0.0) {
                            Box(
                                Modifier
                                    .weight((creditTotal / safeTotal).toFloat().coerceAtLeast(0.03f))
                                    .height(5.dp)
                                    .background(EbkNeutralDark)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (collectedTotal > 0.0) {
                                MeterLegendDot(
                                    label = "In ${NexusFormatters.formatMoneyWhole(currencySymbol, collectedTotal)}",
                                    color = EbkIncomeDark,
                                    textColor = heroInk.copy(alpha = 0.92f)
                                )
                            }
                            if (todayExpensesTotal > 0.0) {
                                MeterLegendDot(
                                    label = "Out ${NexusFormatters.formatMoneyWhole(currencySymbol, todayExpensesTotal)}",
                                    color = EbkExpenseDark,
                                    textColor = heroInk.copy(alpha = 0.92f)
                                )
                            }
                            if (creditTotal > 0.0) {
                                MeterLegendDot(
                                    label = "Credit ${NexusFormatters.formatMoneyWhole(currencySymbol, creditTotal)}",
                                    color = EbkNeutralDark,
                                    textColor = heroInk.copy(alpha = 0.92f)
                                )
                            }
                        }
                        if (todaySales.grossSales > 0.0) {
                            Spacer(Modifier.width(8.dp))
                            CookbookCircularGauge(
                                progress = (collectedTotal / todaySales.grossSales).toFloat().coerceIn(0f, 1f),
                                size = 40.dp,
                                strokeWidth = 3.5.dp,
                                trackColor = Color.White.copy(alpha = 0.22f),
                                progressColor = EbkIncomeDark,
                                labelColor = heroInk
                            )
                        }
                    }
                }
            }

            // Payment splits + crisp high-contrast New Bill CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeSplits.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        activeSplits.forEach { sp ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(NexusRadius.sm))
                                    .background(heroPillBg)
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "${sp.method} ${NexusFormatters.formatMoneyWhole(currencySymbol, sp.total)}",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Medium),
                                    color = heroInk,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Ready for billing",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = heroMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    onClick = onNewBillClick,
                    shape = RoundedCornerShape(style.cornerMd),
                    color = heroCtaBg,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dashboard_new_bill_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = heroCtaInk,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "New Bill",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = heroCtaInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeterLegendDot(
    label: String,
    color: Color,
    textColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Medium),
            color = textColor,
            maxLines = 1
        )
    }
}

private data class AttentionItem(
    val testTag: String,
    val label: String,
    val subtitle: String,
    val count: Int,
    val icon: ImageVector,
    val kind: MoneyKind,
    val onClick: () -> Unit
)

/**
 * Calm inset exceptions card: renders ONLY non-zero actionable items with
 * tinted category badges and hairline dividers. When clear, renders a single
 * quiet "All caught up" row.
 */
@Composable
internal fun DashboardAttentionStrip(
    draftDocsTotal: Int,
    draftDocsSubtitle: String,
    overdueKhataCount: Int,
    oversoldCount: Int,
    openFollowUpsCount: Int,
    reorderCount: Int,
    onOpenDraftDocs: () -> Unit,
    onOpenOverdueKhata: () -> Unit,
    onOpenOversoldStock: () -> Unit,
    onOpenFollowUps: (() -> Unit)?,
    onOpenReorderStock: (() -> Unit)?
) {
    val semantics = LocalNexusSemanticColors.current
    val items = buildList {
        if (overdueKhataCount > 0) {
            add(
                AttentionItem(
                    testTag = "action_queue_overdue_khata",
                    label = "Overdue Khata",
                    subtitle = "Tap to review and collect dues",
                    count = overdueKhataCount,
                    icon = Icons.Rounded.AccountBalanceWallet,
                    kind = MoneyKind.EXPENSE,
                    onClick = onOpenOverdueKhata
                )
            )
        }
        if (oversoldCount > 0) {
            add(
                AttentionItem(
                    testTag = "action_queue_oversold",
                    label = "Oversold SKUs",
                    subtitle = "Negative stock needs adjustment",
                    count = oversoldCount,
                    icon = Icons.Rounded.WarningAmber,
                    kind = MoneyKind.EXPENSE,
                    onClick = onOpenOversoldStock
                )
            )
        }
        if (draftDocsTotal > 0) {
            add(
                AttentionItem(
                    testTag = "action_queue_drafts",
                    label = "Drafts waiting",
                    subtitle = draftDocsSubtitle,
                    count = draftDocsTotal,
                    icon = Icons.Rounded.Description,
                    kind = MoneyKind.WARNING,
                    onClick = onOpenDraftDocs
                )
            )
        }
        if (openFollowUpsCount > 0 && onOpenFollowUps != null) {
            add(
                AttentionItem(
                    testTag = "action_queue_followups",
                    label = "Open follow-ups",
                    subtitle = "Due reminders to complete",
                    count = openFollowUpsCount,
                    icon = Icons.Rounded.Event,
                    kind = MoneyKind.NEUTRAL,
                    onClick = onOpenFollowUps
                )
            )
        }
        if (reorderCount > 0 && onOpenReorderStock != null) {
            add(
                AttentionItem(
                    testTag = "action_queue_reorder",
                    label = "Reorder ready",
                    subtitle = "Low stock items ready for PO",
                    count = reorderCount,
                    icon = Icons.Rounded.Inventory2,
                    kind = MoneyKind.WARNING,
                    onClick = onOpenReorderStock
                )
            )
        }
    }

    if (items.isEmpty()) {
        InsetSectionCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CategoryIconBadge(
                    icon = Icons.Rounded.CheckCircleOutline,
                    tint = semantics.income,
                    containerColor = semantics.incomeContainer,
                    size = 30.dp,
                    iconSize = 17.dp,
                    cornerRadius = 9.dp
                )
                Text(
                    text = "All caught up — no urgent store alerts",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (onOpenFollowUps != null) {
                    TextButton(
                        onClick = onOpenFollowUps,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("action_queue_followups")
                    ) {
                        Text("Follow-ups", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        return
    }

    InsetSectionCard {
        items.forEachIndexed { idx, item ->
            val accent = moneyColorFor(item.kind)
            val badgeBg = moneyContainerFor(item.kind)

            Surface(
                onClick = item.onClick,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag(item.testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryIconBadge(
                        icon = item.icon,
                        contentDescription = item.label,
                        tint = accent,
                        containerColor = badgeBg,
                        size = 34.dp,
                        iconSize = 18.dp,
                        cornerRadius = 10.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = badgeBg
                    ) {
                        Text(
                            text = item.count.toString(),
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (idx < items.lastIndex) {
                InsetRowDivider(startIndent = 58.dp)
            }
        }
    }
}

/**
 * Clean borderless rounded quick action tile with restrained primary-tinted icon.
 */
@Composable
internal fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconContainer: Color = MaterialTheme.colorScheme.primaryContainer
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(NexusRadius.md),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 10.dp, end = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * ezBookkeeping-style date-grouped activity feed with color-coded category badges
 * and hairline inset dividers.
 */
@Composable
internal fun DashboardActivityGroup(
    entries: List<AuditLogEntity>
) {
    val grouped = remember(entries) {
        val now = Calendar.getInstance()
        val todayKey = dayKey(now)
        val yesterdayCal = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = dayKey(yesterdayCal)
        val dateFormat = SimpleDateFormat("EEE, d MMM", Locale.getDefault())

        entries
            .groupBy { entry ->
                val cal = Calendar.getInstance().apply { timeInMillis = entry.createdAtMs }
                when (dayKey(cal)) {
                    todayKey -> "Today"
                    yesterdayKey -> "Yesterday"
                    else -> dateFormat.format(Date(entry.createdAtMs))
                }
            }
            .entries
            .toList()
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        grouped.forEach { (dateLabel, dayEntries) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DateGroupHeader(
                    dateLabel = dateLabel,
                    summaryText = if (dayEntries.size == 1) "1 event" else "${dayEntries.size} events",
                    summaryKind = MoneyKind.DEFAULT
                )
                InsetSectionCard {
                    dayEntries.forEachIndexed { idx, entry ->
                        val formattedTime = remember(entry.createdAtMs) {
                            NexusFormatters.formatDateTimeShort(entry.createdAtMs)
                        }
                        AuditRowContent(
                            entry = entry,
                            formattedTime = formattedTime
                        )
                        if (idx < dayEntries.lastIndex) {
                            InsetRowDivider(startIndent = 56.dp)
                        }
                    }
                }
            }
        }
    }
}

private fun dayKey(cal: Calendar): Int =
    cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)

private fun auditKindFor(action: String): MoneyKind {
    val upper = action.uppercase(Locale.ROOT)
    return when {
        upper.contains("SALE") ||
            upper.contains("PAYMENT") ||
            upper.contains("COLLECT") ||
            upper.contains("INVOICE") ||
            upper.contains("RECEIVE") -> MoneyKind.INCOME

        upper.contains("EXPENSE") ||
            upper.contains("RETURN") ||
            upper.contains("REFUND") ||
            upper.contains("VOID") ||
            upper.contains("DELETE") -> MoneyKind.EXPENSE

        else -> MoneyKind.NEUTRAL
    }
}

private fun auditIconFor(kind: MoneyKind): ImageVector = when (kind) {
    MoneyKind.INCOME -> Icons.Rounded.ArrowDownward
    MoneyKind.EXPENSE -> Icons.Rounded.ArrowUpward
    else -> Icons.Rounded.SwapHoriz
}

@Composable
private fun AuditRowContent(entry: AuditLogEntity, formattedTime: String) {
    val semantics = LocalNexusSemanticColors.current
    val kind = remember(entry.action) { auditKindFor(entry.action) }
    val badgeTint = moneyColorFor(kind)
    val badgeBg = moneyContainerFor(kind)
    val icon = auditIconFor(kind)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIconBadge(
            icon = icon,
            contentDescription = entry.action,
            tint = badgeTint,
            containerColor = badgeBg,
            size = 34.dp,
            iconSize = 17.dp,
            cornerRadius = 10.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.action.replace("_", " "),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (entry.syncState == "SYNCED") semantics.incomeContainer
                            else semantics.warningContainer
                        )
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (entry.syncState == "SYNCED") "Synced" else "Local",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (entry.syncState == "SYNCED") semantics.onIncomeContainer
                        else semantics.onWarningContainer
                    )
                }
            }
            Text(
                text = entry.details,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${entry.employeeName} · $formattedTime",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AuditRowCard(entry: AuditLogEntity, formattedTime: String) {
    InsetSectionCard {
        AuditRowContent(entry = entry, formattedTime = formattedTime)
    }
}
