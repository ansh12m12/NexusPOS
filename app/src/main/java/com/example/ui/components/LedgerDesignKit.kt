package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.NexusFormatters
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlin.math.abs

/**
 * Semantic money polarity used across ledgers, dashboards, and summaries
 * (inspired by ezBookkeeping's color-coded amounts and Monekin's soft tonal pills).
 */
enum class MoneyKind {
    INCOME,
    EXPENSE,
    NEUTRAL,
    WARNING,
    DEFAULT
}

@Composable
fun moneyColorFor(kind: MoneyKind): Color {
    val semantics = LocalNexusSemanticColors.current
    return when (kind) {
        MoneyKind.INCOME -> semantics.income
        MoneyKind.EXPENSE -> semantics.expense
        MoneyKind.NEUTRAL -> semantics.neutral
        MoneyKind.WARNING -> semantics.warning
        MoneyKind.DEFAULT -> MaterialTheme.colorScheme.onSurface
    }
}

@Composable
fun moneyContainerFor(kind: MoneyKind): Color {
    val semantics = LocalNexusSemanticColors.current
    return when (kind) {
        MoneyKind.INCOME -> semantics.incomeContainer
        MoneyKind.EXPENSE -> semantics.expenseContainer
        MoneyKind.NEUTRAL -> semantics.neutralContainer
        MoneyKind.WARNING -> semantics.warningContainer
        MoneyKind.DEFAULT -> semantics.tonalSurface
    }
}

/**
 * ezBookkeeping-style muted section label positioned cleanly above an inset grouped card.
 */
@Composable
fun InsetSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!actionText.isNullOrBlank() && onActionClick != null) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(NexusRadius.pill))
                    .clickable(role = Role.Button, onClick = onActionClick)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * ezBookkeeping-style grouped inset card resting cleanly on the tinted canvas
 * without noisy outer borders (tonal separation + optional hairline border).
 */
@Composable
fun InsetSectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = Color.Transparent,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(NexusRadius.lg),
        color = containerColor,
        tonalElevation = NexusElevation.flat,
        shadowElevation = NexusElevation.card,
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

/**
 * Indented hairline divider matching ezBookkeeping inset lists.
 */
@Composable
fun InsetRowDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 56.dp,
    endIndent: Dp = 14.dp
) {
    val semantics = LocalNexusSemanticColors.current
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent, end = endIndent),
        thickness = 0.5.dp,
        color = semantics.borderSubtle.copy(alpha = 0.9f)
    )
}

/**
 * Monekin-style soft-tinted rounded squircle icon badge for list rows and category headers.
 */
@Composable
fun CategoryIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    size: Dp = 36.dp,
    iconSize: Dp = 19.dp,
    cornerRadius: Dp = 11.dp
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Reusable inset list row combining ezBookkeeping's hairline list structure with
 * Monekin's soft-tinted category badge and right-aligned tabular values.
 */
@Composable
fun InsetRowItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = MaterialTheme.colorScheme.primary,
    leadingContainer: Color = MaterialTheme.colorScheme.primaryContainer,
    trailingText: String? = null,
    trailingTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailingContent: (@Composable () -> Unit)? = null,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (leadingIcon != null) {
                CategoryIconBadge(
                    icon = leadingIcon,
                    tint = leadingTint,
                    containerColor = leadingContainer,
                    size = 34.dp,
                    iconSize = 18.dp,
                    cornerRadius = 10.dp
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            when {
                trailingContent != null -> trailingContent()
                !trailingText.isNullOrBlank() -> Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                    color = trailingTextColor,
                    maxLines = 1
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            color = Color.Transparent,
            modifier = modifier.fillMaxWidth()
        ) {
            content()
        }
    } else {
        Box(modifier = modifier.fillMaxWidth()) {
            content()
        }
    }
}

/**
 * Color-coded tabular monetary amount text inspired by ezBookkeeping.
 */
@Composable
fun MoneyAmountText(
    amount: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    kind: MoneyKind = MoneyKind.DEFAULT,
    showSign: Boolean = false,
    wholeOnly: Boolean = false,
    style: TextStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
) {
    val color = moneyColorFor(kind)
    val absAmt = abs(amount)
    val formatted = if (wholeOnly) {
        NexusFormatters.formatMoneyWhole(currencySymbol, absAmt)
    } else {
        NexusFormatters.formatMoney(currencySymbol, absAmt)
    }
    val prefix = when {
        showSign && kind == MoneyKind.INCOME && amount >= 0.0 -> "+"
        showSign && kind == MoneyKind.EXPENSE && absAmt > 0.0 -> "-"
        amount < 0.0 -> "-"
        else -> ""
    }
    Text(
        text = "$prefix$formatted",
        style = style.merge(TabularNumberStyle),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * ezBookkeeping-style date group header placed above ledger rows for the same day,
 * with an optional right-aligned daily net/summary badge.
 */
@Composable
fun DateGroupHeader(
    dateLabel: String,
    modifier: Modifier = Modifier,
    summaryText: String? = null,
    summaryKind: MoneyKind = MoneyKind.DEFAULT
) {
    val semantics = LocalNexusSemanticColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!summaryText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(NexusRadius.pill),
                color = if (summaryKind == MoneyKind.DEFAULT) semantics.tonalSurface else moneyContainerFor(summaryKind)
            ) {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                    color = if (summaryKind == MoneyKind.DEFAULT) MaterialTheme.colorScheme.onSurfaceVariant else moneyColorFor(summaryKind),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * Monekin-style soft tonal summary card for KPI highlights, balance hero headers, and insights.
 */
@Composable
fun TonalSummaryCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    borderColor: Color = Color.Transparent,
    cornerRadius: Dp = NexusRadius.xl,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
        tonalElevation = NexusElevation.flat,
        shadowElevation = NexusElevation.flat,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

/**
 * Monekin-style proportional rounded meter bar visualizing income, expense, and neutral splits.
 */
@Composable
fun SplitMeterBar(
    incomeValue: Double,
    expenseValue: Double,
    modifier: Modifier = Modifier,
    neutralValue: Double = 0.0,
    height: Dp = 7.dp
) {
    val semantics = LocalNexusSemanticColors.current
    val safeIncome = incomeValue.coerceAtLeast(0.0)
    val safeExpense = expenseValue.coerceAtLeast(0.0)
    val safeNeutral = neutralValue.coerceAtLeast(0.0)
    val total = safeIncome + safeExpense + safeNeutral

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(semantics.tonalSurface),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (total <= 0.0) return@Row
        if (safeIncome > 0.0) {
            Box(
                modifier = Modifier
                    .weight((safeIncome / total).toFloat().coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .background(semantics.income)
            )
        }
        if (safeExpense > 0.0) {
            Box(
                modifier = Modifier
                    .weight((safeExpense / total).toFloat().coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .background(semantics.expense)
            )
        }
        if (safeNeutral > 0.0) {
            Box(
                modifier = Modifier
                    .weight((safeNeutral / total).toFloat().coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .background(semantics.neutral)
            )
        }
    }
}

/**
 * Monekin-style full-pill capsule filter chip with guaranteed 48.dp interactive touch target.
 */
@Composable
fun CapsuleFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val semantics = LocalNexusSemanticColors.current
    val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer else semantics.tonalSurface
    val fgColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(NexusRadius.md),
            color = bgColor
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = fgColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = fgColor,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Monekin-style M3 bottom-sheet header with a centered pill drag handle and clean title row.
 */
@Composable
fun DragHandleSheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClose: (() -> Unit)? = null
) {
    val semantics = LocalNexusSemanticColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = 16.dp, end = 8.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(semantics.borderSubtle)
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onClose != null) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
