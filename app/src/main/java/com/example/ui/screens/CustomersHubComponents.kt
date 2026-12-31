package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.util.NexusFormatters
import com.example.ui.components.AnimatedTabularNumber
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.SplitMeterBar
import com.example.ui.theme.EbkPrimaryDeepDark
import com.example.ui.theme.EbkPrimaryDeepLight
import com.example.ui.theme.EbkPrimaryLight
import com.example.ui.theme.adaptiveHeroGradient
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlin.math.abs

/**
 * Borderless royal-cobalt gradient hero card summarizing total Khata receivables,
 * overdue breakdown via a sleek SplitMeterBar, and quick messaging/fee pill actions.
 */
@Composable
internal fun KhataHeroSummaryCard(
    totalReceivables: Double,
    owingCount: Int,
    currentAmount: Double,
    agingMidAmount: Double,
    overdueAmount: Double,
    currencySymbol: String,
    canOverride: Boolean,
    onBatchRemind: () -> Unit,
    onCreditSms: () -> Unit,
    onOverdueFees: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val gradientColors = adaptiveHeroGradient(MaterialTheme.colorScheme.primary, isDark)
    val heroCtaBg = if (isDark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val heroCtaTint = if (isDark) MaterialTheme.colorScheme.onPrimary else gradientColors.first()
    val heroText = Color.White
    val heroMuted = Color.White.copy(alpha = 0.78f)
    val pillBg = Color.White.copy(alpha = if (isDark) 0.14f else 0.18f)

    Surface(
        shape = RoundedCornerShape(NexusRadius.xl),
        color = Color.Transparent,
        shadowElevation = if (isDark) 2.dp else 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
        ) {
            // Subtle decorative corner glow (zero border!)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(136.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.13f), Color.Transparent)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TOTAL RECEIVABLES",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            ),
                            color = heroMuted
                        )
                        AnimatedTabularNumber(
                            targetValue = totalReceivables,
                            formatter = { amt -> NexusFormatters.formatMoneyGroupedWhole(currencySymbol, amt) },
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 31.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 36.sp
                            ),
                            color = heroText
                        )
                        Text(
                            text = if (owingCount == 0) "All accounts settled" else "To collect from $owingCount customer${if (owingCount == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = heroMuted
                        )
                    }
                    if (overdueAmount > 0.01) {
                        Surface(
                            shape = RoundedCornerShape(NexusRadius.pill),
                            color = Color(0xFFFDA4AF).copy(alpha = 0.24f)
                        ) {
                            Text(
                                text = "● Overdue ${NexusFormatters.formatMoneyWhole(currencySymbol, overdueAmount)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFFFE4E6),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    } else if (totalReceivables <= 0.01) {
                        Surface(
                            shape = RoundedCornerShape(NexusRadius.pill),
                            color = Color(0xFF6EE7B7).copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "● Clear",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFD1FAE5),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Proportional receivables health meter
                if (totalReceivables > 0.01) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                        ) {
                            SplitMeterBar(
                                incomeValue = currentAmount,
                                expenseValue = overdueAmount,
                                neutralValue = agingMidAmount,
                                height = 6.dp
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "0–30d ${NexusFormatters.formatMoneyWhole(currencySymbol, currentAmount)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = heroMuted
                            )
                            Text(
                                text = "31–90d ${NexusFormatters.formatMoneyWhole(currencySymbol, agingMidAmount)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = heroMuted
                            )
                            Text(
                                text = "90+d ${NexusFormatters.formatMoneyWhole(currencySymbol, overdueAmount)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = if (overdueAmount > 0.01) Color(0xFFFFE4E6) else heroMuted,
                                fontWeight = if (overdueAmount > 0.01) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                // Quick action pills inside hero
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroActionPill(
                        label = "Batch Remind",
                        icon = Icons.Rounded.Campaign,
                        containerColor = heroCtaBg,
                        contentColor = heroCtaTint,
                        onClick = onBatchRemind,
                        testTag = "customers_batch_remind_button"
                    )
                    HeroActionPill(
                        label = "Credit SMS",
                        icon = Icons.Rounded.Sms,
                        containerColor = pillBg,
                        contentColor = heroText,
                        onClick = onCreditSms,
                        testTag = "customers_batch_sms_button"
                    )
                    if (canOverride) {
                        HeroActionPill(
                            label = "Overdue Fees",
                            icon = Icons.Rounded.Gavel,
                            containerColor = pillBg,
                            contentColor = heroText,
                            onClick = onOverdueFees,
                            testTag = "customers_overdue_fees_button"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroActionPill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(NexusRadius.md),
            color = containerColor
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Grouped-inset customer directory row inspired by ezBookkeeping & Monekin.
 * Uses a slim left polarity accent strip for overdue accounts instead of card borders,
 * dot-prefixed tonal badges, and right-aligned tabular MoneyAmountText.
 */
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
    onRequestClick: () -> Unit,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(NexusRadius.lg),
    shadowElevation: androidx.compose.ui.unit.Dp = NexusElevation.flat
) {
    val semantics = LocalNexusSemanticColors.current
    val isOverdue = overdueAmount > 0.01
    val isDue = balance > 0.01
    val isAdvance = balance < -0.01

    val previewSnippet = remember(lastEntry, currencySymbol) {
        if (lastEntry == null) {
            "No entries yet · Tap to open ledger"
        } else {
            val prefix = if (lastEntry.debit > 0.0) "Debit +${fmtLedgerMoney(currencySymbol, lastEntry.debit)}"
            else "Credit −${fmtLedgerMoney(currencySymbol, lastEntry.credit)}"
            val billTag = when {
                lastEntry.billInvoiceNo.isNotBlank() -> " · Bill"
                lastEntry.attachmentPath.isNotBlank() -> " · Photo"
                else -> ""
            }
            "$prefix$billTag · ${formatLedgerDateHeader(lastEntry.createdAtMs)}"
        }
    }

    val balanceKind = when {
        isOverdue -> MoneyKind.EXPENSE
        isDue -> MoneyKind.WARNING
        isAdvance -> MoneyKind.INCOME
        else -> MoneyKind.DEFAULT
    }

    Surface(
        onClick = onOpenLedger,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = shadowElevation,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_card_${customer.customerCode}")
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // Subtle slim left accent strip for overdue accounts (replaces borders)
            if (isOverdue) {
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
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexusInitialAvatar(name = customer.name, photoPath = customer.photoPath, size = 44.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                customer.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (customer.identityTitle.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(NexusRadius.pill),
                                    color = semantics.tonalSurface
                                ) {
                                    Text(
                                        customer.identityTitle,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }
                            } else if (!customer.segment.equals("REGULAR", ignoreCase = true)) {
                                Surface(
                                    shape = RoundedCornerShape(NexusRadius.pill),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        customer.segment,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }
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
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (balance in -0.01..0.01) {
                            Surface(
                                shape = RoundedCornerShape(NexusRadius.pill),
                                color = semantics.incomeContainer
                            ) {
                                Text(
                                    text = "● Settled",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = semantics.income,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        } else {
                            Text(
                                text = if (isAdvance) "Advance" else "You'll get",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MoneyAmountText(
                                amount = abs(balance),
                                currencySymbol = currencySymbol,
                                kind = balanceKind,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            if (isOverdue) {
                                Surface(
                                    shape = RoundedCornerShape(NexusRadius.pill),
                                    color = semantics.expenseContainer
                                ) {
                                    Text(
                                        text = "● Overdue",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = semantics.expense,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact borderless tonal quick actions row (48.dp min touch targets)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CustomerRowActionPill(
                        label = "Credit",
                        icon = Icons.Rounded.Payments,
                        containerColor = semantics.incomeContainer,
                        contentColor = semantics.income,
                        onClick = onCollectClick
                    )
                    CustomerRowActionPill(
                        label = "Debit",
                        icon = Icons.Rounded.AddCard,
                        containerColor = semantics.expenseContainer,
                        contentColor = semantics.expense,
                        onClick = onCreditSaleClick
                    )
                    CustomerRowActionPill(
                        label = "Ledger",
                        icon = Icons.Rounded.Chat,
                        containerColor = semantics.tonalSurface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onOpenLedger
                    )
                    if (isDue) {
                        CustomerRowActionPill(
                            label = "Remind",
                            icon = Icons.Rounded.Share,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onRequestClick,
                            testTag = "customer_request_pay_${customer.customerCode}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerRowActionPill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String = ""
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(NexusRadius.md),
            color = containerColor
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(14.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Borderless ageing bucket tile with a slim bottom accent bar scaled to severity.
 */
@Composable
internal fun AgeingBucketTile(
    label: String,
    amount: Double,
    symbol: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val semantics = LocalNexusSemanticColors.current
    val hasAmount = amount > 0.01
    Surface(
        shape = RoundedCornerShape(NexusRadius.md),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = NexusElevation.card,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = NexusFormatters.formatMoneyWhole(symbol, amount),
                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                fontWeight = FontWeight.Bold,
                color = if (hasAmount) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(if (hasAmount) accentColor else semantics.borderSubtle.copy(alpha = 0.6f))
            )
        }
    }
}

/**
 * Borderless KPI tile matching the dashboard's corner radial glow & slim bottom accent bar aesthetic.
 */
@Composable
internal fun KhataAgeingKpiTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    showAccentBar: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(NexusRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = NexusElevation.card,
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle radial corner glow behind icon
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(72.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                    color = if (showAccentBar) accentColor else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showAccentBar) {
                    Spacer(Modifier.height(1.dp))
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }
        }
    }
}

