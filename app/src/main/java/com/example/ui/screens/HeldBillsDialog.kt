package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.data.CartJsonCodec
import com.example.core.data.CartTotals
import com.example.core.data.DiscountType
import com.example.core.data.HeldBillResumeMode
import com.example.core.data.PosPricingEngine
import com.example.core.data.WeightUnitHelper
import com.example.core.database.HeldBillEntity
import com.example.core.util.NexusFormatters
import com.example.ui.components.NexusFormDialog
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.LocalNexusStyleTokens
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlin.math.abs

private enum class HeldBillSort(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    HIGHEST("Highest")
}

private data class HeldBillPreview(
    val bill: HeldBillEntity,
    val totals: CartTotals,
    val itemCount: Int,
    val unitCountLabel: String,
    val discountBadge: String?,
    val searchableText: String
)

private fun buildHeldBillPreview(bill: HeldBillEntity, currencySymbol: String): HeldBillPreview {
    val lines = CartJsonCodec.decode(bill.cartJson)
    val discType = DiscountType.fromRaw(bill.discountType)
    val totals = PosPricingEngine.compute(
        lines = lines,
        invoiceDiscountType = discType,
        invoiceDiscountValue = bill.discountValue,
        taxInclusive = bill.taxInclusive
    )
    val totalQty = lines.sumOf { it.qty }
    val unitLabel = if (abs(totalQty - totalQty.toInt()) < 0.001) {
        val n = totalQty.toInt()
        if (n == 1) "1 unit" else "$n units"
    } else {
        "${WeightUnitHelper.formatQty(totalQty)} units"
    }
    val discountBadge = when {
        bill.discountValue <= 0.001 -> null
        discType == DiscountType.PERCENT -> "${WeightUnitHelper.formatQty(bill.discountValue)}% off"
        else -> "${NexusFormatters.formatMoney(currencySymbol, bill.discountValue)} off"
    }
    val searchable = buildString {
        append(bill.label).append(' ')
        append(bill.customerName).append(' ')
        append(bill.notes).append(' ')
        append(bill.cashierName).append(' ')
        lines.forEach { append(it.displayTitle).append(' ') }
    }.lowercase()
    return HeldBillPreview(
        bill = bill,
        totals = totals,
        itemCount = lines.size,
        unitCountLabel = unitLabel,
        discountBadge = discountBadge,
        searchableText = searchable
    )
}

private fun formatRelativeHoldAge(createdAtMs: Long, nowMs: Long): Pair<String, Boolean> {
    val diffMs = (nowMs - createdAtMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    val isStale = hours >= 2L
    val label = when {
        minutes < 1L -> "Just now"
        minutes < 60L -> "${minutes}m ago"
        hours < 24L -> {
            val remMin = minutes % 60L
            if (remMin == 0L) "${hours}h ago" else "${hours}h ${remMin}m"
        }
        days == 1L -> "Yesterday"
        else -> "${days}d ago"
    }
    return label to isStale
}

@Composable
fun HeldBillsDialog(
    bills: List<HeldBillEntity>,
    currencySymbol: String = "₹",
    activeCartItemCount: Int = 0,
    activeCartTotal: Double = 0.0,
    canSwapCart: Boolean = true,
    onResume: (HeldBillEntity, HeldBillResumeMode) -> Unit,
    onUpdateMeta: (id: String, label: String, notes: String) -> Unit = { _, _, _ -> },
    onHoldCurrentCart: (() -> Unit)? = null,
    onClearAll: (() -> Unit)? = null,
    onDiscard: (HeldBillEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val style = LocalNexusStyleTokens.current
    val nowMs = remember(bills.size) { System.currentTimeMillis() }

    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(HeldBillSort.NEWEST) }
    var expandedBillId by remember { mutableStateOf<String?>(null) }
    var pendingDiscardBill by remember { mutableStateOf<HeldBillEntity?>(null) }
    var pendingEditBill by remember { mutableStateOf<HeldBillEntity?>(null) }
    var pendingConflictBill by remember { mutableStateOf<HeldBillEntity?>(null) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    val previews = remember(bills, currencySymbol) {
        bills.map { buildHeldBillPreview(it, currencySymbol) }
    }
    val totalParkedAmount = remember(previews) {
        previews.sumOf { it.totals.grandTotal }
    }
    val filteredPreviews = remember(previews, searchQuery, sortOrder) {
        val q = searchQuery.trim().lowercase()
        val matched = if (q.isEmpty()) previews else previews.filter { it.searchableText.contains(q) }
        when (sortOrder) {
            HeldBillSort.NEWEST -> matched.sortedByDescending { it.bill.createdAtMs }
            HeldBillSort.OLDEST -> matched.sortedBy { it.bill.createdAtMs }
            HeldBillSort.HIGHEST -> matched.sortedByDescending { it.totals.grandTotal }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(style.cornerXl.coerceAtLeast(22.dp)),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .heightIn(max = 720.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(style.cornerMd),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PauseCircleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Held Bills (${bills.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (bills.isEmpty()) {
                                    "Park & resume customer baskets"
                                } else {
                                    "${NexusFormatters.formatMoney(currencySymbol, totalParkedAmount)} parked total"
                                },
                                style = TabularNumberStyle.merge(MaterialTheme.typography.bodySmall),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Active cart quick-hold banner
                    if (activeCartItemCount > 0 && onHoldCurrentCart != null) {
                        Surface(
                            shape = RoundedCornerShape(style.cornerMd),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddShoppingCart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Active cart ($activeCartItemCount ${if (activeCartItemCount == 1) "item" else "items"})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = NexusFormatters.formatMoney(currencySymbol, activeCartTotal),
                                        style = TabularNumberStyle.merge(MaterialTheme.typography.bodySmall),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                                TextButton(
                                    onClick = onHoldCurrentCart,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("held_bills_park_current_button")
                                ) {
                                    Text(
                                        text = "Hold It",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    // Search & Sort controls (shown when 2+ bills)
                    if (bills.size >= 2) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NexusTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = "Search label, customer, or item",
                                leadingIcon = Icons.Rounded.Search,
                                inputTestTag = "held_bills_search_input",
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HeldBillSort.entries.forEach { option ->
                                    val selected = sortOrder == option
                                    FilterChip(
                                        selected = selected,
                                        onClick = { sortOrder = option },
                                        label = {
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            )
                                        },
                                        shape = RoundedCornerShape(NexusRadius.pill),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        border = null,
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    )
                                }
                                if (onClearAll != null) {
                                    TextButton(
                                        onClick = { showClearAllConfirm = true },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("held_bills_clear_all_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteSweep,
                                            contentDescription = null,
                                            tint = semantics.expense,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Clear all",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = semantics.expense
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    // Body list or empty state
                    if (bills.isEmpty()) {
                        HeldBillsEmptyState(
                            hasActiveCart = activeCartItemCount > 0 && onHoldCurrentCart != null,
                            onHoldCurrentCart = onHoldCurrentCart
                        )
                    } else if (filteredPreviews.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "No held bills match \"$searchQuery\"",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Reset search")
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredPreviews, key = { it.bill.id }) { preview ->
                                val isExpanded = expandedBillId == preview.bill.id
                                HeldBillCard(
                                    preview = preview,
                                    nowMs = nowMs,
                                    currencySymbol = currencySymbol,
                                    isExpanded = isExpanded,
                                    onToggleExpand = {
                                        expandedBillId = if (isExpanded) null else preview.bill.id
                                    },
                                    onEdit = { pendingEditBill = preview.bill },
                                    onDiscard = { pendingDiscardBill = preview.bill },
                                    onResume = {
                                        if (activeCartItemCount > 0) {
                                            pendingConflictBill = preview.bill
                                        } else {
                                            onResume(preview.bill, HeldBillResumeMode.REPLACE)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    // Footer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (bills.isNotEmpty()) "Tap a bill to preview items" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Close", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    // Resume Conflict Dialog (when active cart has items)
    pendingConflictBill?.let { target ->
        val preview = remember(target, currencySymbol) { buildHeldBillPreview(target, currencySymbol) }
        NexusFormDialog(
            title = "Active Cart Has Items",
            subtitle = "Choose how to handle your current basket before resuming \"${target.label}\".",
            icon = Icons.Rounded.SwapHoriz,
            confirmLabel = if (canSwapCart) "Hold Current & Resume" else "Replace Cart",
            dismissLabel = "Cancel",
            onDismiss = { pendingConflictBill = null },
            onConfirm = {
                pendingConflictBill = null
                onResume(target, if (canSwapCart) HeldBillResumeMode.SWAP else HeldBillResumeMode.REPLACE)
            },
            confirmTestTag = "held_bill_conflict_primary_button"
        ) {
            Surface(
                shape = RoundedCornerShape(style.cornerMd),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Current cart", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "$activeCartItemCount ${if (activeCartItemCount == 1) "item" else "items"} · ${NexusFormatters.formatMoney(currencySymbol, activeCartTotal)}",
                            style = TabularNumberStyle.merge(MaterialTheme.typography.bodyMedium),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                        Text("Resuming", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${preview.itemCount} ${if (preview.itemCount == 1) "item" else "items"} · ${NexusFormatters.formatMoney(currencySymbol, preview.totals.grandTotal)}",
                            style = TabularNumberStyle.merge(MaterialTheme.typography.bodyMedium),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (canSwapCart) {
                ResumeOptionRow(
                    icon = Icons.Rounded.SwapHoriz,
                    title = "Swap (Recommended)",
                    subtitle = "Automatically parks your current cart and loads \"${target.label}\". Nothing is lost.",
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        pendingConflictBill = null
                        onResume(target, HeldBillResumeMode.SWAP)
                    },
                    testTag = "held_bill_conflict_swap_button"
                )
            }
            ResumeOptionRow(
                icon = Icons.Rounded.MergeType,
                title = "Merge into Current Cart",
                subtitle = "Combines items from \"${target.label}\" with your active cart.",
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    pendingConflictBill = null
                    onResume(target, HeldBillResumeMode.MERGE)
                },
                testTag = "held_bill_conflict_merge_button"
            )
            ResumeOptionRow(
                icon = Icons.Rounded.Restore,
                title = "Replace Current Cart",
                subtitle = "Discards the unsaved items currently in your cart.",
                containerColor = semantics.expenseContainer.copy(alpha = 0.65f),
                contentColor = semantics.onExpenseContainer,
                onClick = {
                    pendingConflictBill = null
                    onResume(target, HeldBillResumeMode.REPLACE)
                },
                testTag = "held_bill_conflict_replace_button"
            )
        }
    }

    // Rename / Edit Note Dialog
    pendingEditBill?.let { target ->
        var editLabel by remember(target.id) { mutableStateOf(target.label) }
        var editNotes by remember(target.id) { mutableStateOf(target.notes) }
        NexusFormDialog(
            title = "Edit Held Bill",
            subtitle = "Update the label or note without changing items.",
            icon = Icons.Outlined.Edit,
            confirmLabel = "Save",
            confirmEnabled = editLabel.isNotBlank(),
            onDismiss = { pendingEditBill = null },
            onConfirm = {
                onUpdateMeta(target.id, editLabel.trim(), editNotes.trim())
                pendingEditBill = null
            },
            confirmTestTag = "held_bill_edit_save_button"
        ) {
            NexusTextField(
                value = editLabel,
                onValueChange = { editLabel = it },
                label = "Hold label",
                inputTestTag = "held_bill_edit_label_input",
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = editNotes,
                onValueChange = { editNotes = it },
                label = "Note (optional)",
                singleLine = false,
                minLines = 2,
                inputTestTag = "held_bill_edit_notes_input",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // Discard single bill confirmation
    pendingDiscardBill?.let { target ->
        NexusFormDialog(
            title = stringResource(R.string.held_bill_discard_title),
            icon = Icons.Outlined.DeleteOutline,
            iconContainerColor = semantics.expenseContainer,
            iconContentColor = semantics.onExpenseContainer,
            confirmLabel = stringResource(R.string.held_bill_discard),
            dismissLabel = stringResource(R.string.held_bill_keep),
            destructive = true,
            confirmTestTag = "confirm_discard_held_bill_button",
            onDismiss = { pendingDiscardBill = null },
            onConfirm = {
                pendingDiscardBill = null
                onDiscard(target)
            }
        ) {
            Text(
                text = stringResource(R.string.held_bill_discard_body, target.label, target.customerName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // Clear all held bills confirmation
    if (showClearAllConfirm && onClearAll != null) {
        NexusFormDialog(
            title = "Clear all ${bills.size} held bills?",
            icon = Icons.Rounded.DeleteSweep,
            iconContainerColor = semantics.expenseContainer,
            iconContentColor = semantics.onExpenseContainer,
            confirmLabel = "Clear All",
            dismissLabel = "Keep",
            destructive = true,
            confirmTestTag = "confirm_clear_all_held_bills_button",
            onDismiss = { showClearAllConfirm = false },
            onConfirm = {
                showClearAllConfirm = false
                onClearAll()
            }
        ) {
            Text(
                text = "This permanently removes all ${bills.size} parked baskets (${NexusFormatters.formatMoney(currencySymbol, totalParkedAmount)}) from this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HeldBillCard(
    preview: HeldBillPreview,
    nowMs: Long,
    currencySymbol: String,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onDiscard: () -> Unit,
    onResume: () -> Unit
) {
    val bill = preview.bill
    val semantics = LocalNexusSemanticColors.current
    val style = LocalNexusStyleTokens.current
    val (ageText, isStale) = remember(bill.createdAtMs, nowMs) {
        formatRelativeHoldAge(bill.createdAtMs, nowMs)
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "held_bill_chevron"
    )

    Surface(
        shape = RoundedCornerShape(style.cornerLg),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Tappable header section to toggle item preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onToggleExpand)
                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = bill.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(NexusRadius.pill),
                                color = if (isStale) semantics.warningContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isStale) Icons.Rounded.WarningAmber else Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = if (isStale) semantics.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = ageText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isStale) semantics.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = NexusFormatters.formatDateTimeShort(bill.createdAtMs),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = NexusFormatters.formatMoney(currencySymbol, preview.totals.grandTotal),
                            style = TabularNumberStyle.merge(MaterialTheme.typography.titleSmall).copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${preview.itemCount} ${if (preview.itemCount == 1) "item" else "items"} · ${preview.unitCountLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Meta tags row (customer, cashier, discount)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeldMetaPill(
                        icon = Icons.Rounded.PersonOutline,
                        text = bill.customerName
                    )
                    if (bill.cashierName.isNotBlank()) {
                        HeldMetaPill(text = "By ${bill.cashierName}")
                    }
                    preview.discountBadge?.let { disc ->
                        HeldMetaPill(
                            icon = Icons.Rounded.LocalOffer,
                            text = disc,
                            containerColor = semantics.incomeContainer,
                            contentColor = semantics.onIncomeContainer
                        )
                    }
                    if (bill.taxInclusive) {
                        HeldMetaPill(text = "Tax incl.")
                    }
                }

                if (bill.notes.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.StickyNote2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = bill.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Expandable line items preview
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(style.cornerMd),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        preview.totals.lines.forEachIndexed { idx, line ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${WeightUnitHelper.formatQty(line.source.qty)}×",
                                    style = TabularNumberStyle.merge(MaterialTheme.typography.labelMedium).copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = line.source.displayTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = NexusFormatters.formatMoney(currencySymbol, line.lineTotal),
                                    style = TabularNumberStyle.merge(MaterialTheme.typography.bodySmall).copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (idx < preview.totals.lines.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
                        }
                        if (preview.totals.discountTotal > 0.005 || preview.totals.taxTotal > 0.005) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val summaryParts = buildList {
                                    if (preview.totals.discountTotal > 0.005) {
                                        add("Disc -${NexusFormatters.formatMoney(currencySymbol, preview.totals.discountTotal)}")
                                    }
                                    if (preview.totals.taxTotal > 0.005) {
                                        add("Tax ${NexusFormatters.formatMoney(currencySymbol, preview.totals.taxTotal)}")
                                    }
                                }.joinToString(" · ")
                                Text(
                                    text = summaryParts,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = NexusFormatters.formatMoney(currencySymbol, preview.totals.grandTotal),
                                    style = TabularNumberStyle.merge(MaterialTheme.typography.labelSmall).copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Action row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 10.dp, top = 2.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(role = Role.Button, onClick = onToggleExpand)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isExpanded) "Hide items" else "View items",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse items" else "Expand items",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(chevronRotation)
                    )
                }

                Spacer(Modifier.weight(1f))

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("held_bill_edit_${bill.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit label or note",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDiscard,
                    modifier = Modifier.testTag("held_bill_discard_${bill.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Discard bill",
                        tint = semantics.expense,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(NexusRadius.pill),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("held_bill_resume_${bill.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Resume",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun HeldMetaPill(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        shape = RoundedCornerShape(NexusRadius.pill),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeldBillsEmptyState(
    hasActiveCart: Boolean,
    onHoldCurrentCart: (() -> Unit)?
) {
    val style = LocalNexusStyleTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(style.cornerLg),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PauseCircleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Text(
            text = "No held bills",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Park a customer's basket to serve the next shopper, then resume it anytime.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (hasActiveCart && onHoldCurrentCart != null) {
            Spacer(Modifier.height(4.dp))
            NexusPrimaryButton(
                text = "Hold Current Bill",
                onClick = onHoldCurrentCart,
                height = 48.dp,
                fullWidth = false,
                modifier = Modifier.testTag("held_bills_empty_hold_button")
            )
        }
    }
}

@Composable
private fun ResumeOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val style = LocalNexusStyleTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(style.cornerMd),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}
