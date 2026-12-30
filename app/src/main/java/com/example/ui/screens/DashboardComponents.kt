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
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.AuditLogEntity
import com.example.core.database.LoyaltyTodaySummary
import com.example.core.database.PaymentSplitSummary
import com.example.core.database.TodaySalesSummary
import com.example.core.util.NexusFormatters
import com.example.ui.components.AnimatedTabularNumber
import com.example.ui.components.MiniSparkline
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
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
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = primary,
        shadowElevation = NexusElevation.raised,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            primary,
                            primary.copy(alpha = 0.86f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Eyebrow + active cashier pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.dash_today_sales),
                        style = MaterialTheme.typography.labelMedium,
                        color = onPrimary.copy(alpha = 0.88f)
                    )
                    Surface(
                        shape = RoundedCornerShape(NexusRadius.pill),
                        color = onPrimary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = employeeName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = onPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                // Revenue figure + sparkline
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AnimatedTabularNumber(
                            targetValue = todaySales.grossSales,
                            formatter = { amt -> NexusFormatters.formatMoneyGrouped(currencySymbol, amt) },
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = onPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        val billsText = if (todaySales.billCount == 1) "1 bill today" else "${todaySales.billCount} bills today"
                        val loyaltySuffix = if (loyaltyToday.issuedToday > 0 || loyaltyToday.redeemedToday > 0) {
                            " · +${loyaltyToday.issuedToday}/-${loyaltyToday.redeemedToday} pts"
                        } else ""
                        Text(
                            text = "$billsText · $productCount SKUs$loyaltySuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = onPrimary.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    MiniSparkline(
                        values = weeklySparkPoints,
                        lineColor = onPrimary.copy(alpha = 0.9f),
                        modifier = Modifier
                            .width(76.dp)
                            .height(30.dp)
                    )
                }

                // Compact splits + inline New Bill CTA
                val activeSplits = remember(paymentSplits) {
                    paymentSplits.filter { abs(it.total) > 0.01 }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                Surface(
                                    shape = RoundedCornerShape(NexusRadius.pill),
                                    color = onPrimary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "${sp.method} ${NexusFormatters.formatMoneyWhole(currencySymbol, sp.total)}",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = onPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Ready for billing",
                            style = MaterialTheme.typography.labelSmall,
                            color = onPrimary.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        onClick = onNewBillClick,
                        shape = RoundedCornerShape(NexusRadius.sm),
                        color = onPrimary,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("dashboard_new_bill_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "New Bill",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = primary
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class AttentionItem(
    val testTag: String,
    val label: String,
    val subtitle: String,
    val count: Int,
    val icon: ImageVector,
    val isError: Boolean,
    val onClick: () -> Unit
)

/**
 * Calm exceptions list: renders ONLY non-zero actionable items.
 * When everything is clear, renders a single quiet "All caught up" row.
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
                    isError = true,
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
                    isError = true,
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
                    isError = false,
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
                    isError = false,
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
                    isError = false,
                    onClick = onOpenReorderStock
                )
            )
        }
    }

    if (items.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = semantics.cardElevated,
            border = BorderStroke(1.dp, semantics.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircleOutline,
                    contentDescription = null,
                    tint = semantics.success,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "All caught up — no urgent store alerts",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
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

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = semantics.cardElevated,
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            items.forEachIndexed { idx, item ->
                val accent = if (item.isError) MaterialTheme.colorScheme.error else semantics.warning
                val badgeBg = if (item.isError) MaterialTheme.colorScheme.errorContainer else semantics.warningContainer
                val badgeFg = if (item.isError) MaterialTheme.colorScheme.onErrorContainer else semantics.onWarningContainer

                Surface(
                    onClick = item.onClick,
                    color = semantics.cardElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(item.testTag)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(NexusRadius.xs),
                            color = badgeBg,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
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
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        color = semantics.borderSubtle.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = semantics.cardElevated,
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DashboardActivityGroup(
    entries: List<AuditLogEntity>
) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = semantics.cardElevated,
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            entries.forEachIndexed { idx, entry ->
                val formattedTime = remember(entry.createdAtMs) {
                    NexusFormatters.formatDateTimeShort(entry.createdAtMs)
                }
                AuditRowContent(
                    entry = entry,
                    formattedTime = formattedTime
                )
                if (idx < entries.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        color = semantics.borderSubtle.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditRowContent(entry: AuditLogEntity, formattedTime: String) {
    val semantics = LocalNexusSemanticColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(NexusRadius.xs),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.size(30.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Payments,
                    contentDescription = entry.action,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.action.replace("_", " "),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(NexusRadius.pill))
                        .background(
                            if (entry.syncState == "SYNCED") semantics.successContainer
                            else semantics.warningContainer
                        )
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (entry.syncState == "SYNCED") "Synced" else "Local",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (entry.syncState == "SYNCED") semantics.onSuccessContainer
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
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AuditRowCard(entry: AuditLogEntity, formattedTime: String) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        shape = RoundedCornerShape(NexusRadius.md),
        color = semantics.cardElevated,
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        AuditRowContent(entry = entry, formattedTime = formattedTime)
    }
}
