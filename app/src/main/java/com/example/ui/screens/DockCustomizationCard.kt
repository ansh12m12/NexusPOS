package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Loyalty
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Loyalty
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.config.DockFunctionId
import com.example.core.config.FeatureFlags
import com.example.ui.components.FormSectionCard
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.InsetSectionHeader
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusRadius

internal fun DockFunctionId.selectedIcon(): ImageVector = when (this) {
    DockFunctionId.HOME -> Icons.Rounded.Dashboard
    DockFunctionId.POS -> Icons.Rounded.PointOfSale
    DockFunctionId.STOCK -> Icons.Rounded.Inventory2
    DockFunctionId.CUSTOMERS -> Icons.Rounded.People
    DockFunctionId.SUPPLIERS -> Icons.Rounded.LocalShipping
    DockFunctionId.RESTAURANT -> Icons.Rounded.Restaurant
    DockFunctionId.REPORTS -> Icons.Rounded.Assessment
    DockFunctionId.LOYALTY -> Icons.Rounded.Loyalty
}

internal fun DockFunctionId.unselectedIcon(): ImageVector = when (this) {
    DockFunctionId.HOME -> Icons.Outlined.Dashboard
    DockFunctionId.POS -> Icons.Outlined.PointOfSale
    DockFunctionId.STOCK -> Icons.Outlined.Inventory2
    DockFunctionId.CUSTOMERS -> Icons.Outlined.People
    DockFunctionId.SUPPLIERS -> Icons.Outlined.LocalShipping
    DockFunctionId.RESTAURANT -> Icons.Outlined.Restaurant
    DockFunctionId.REPORTS -> Icons.Outlined.Assessment
    DockFunctionId.LOYALTY -> Icons.Outlined.Loyalty
}

@Composable
fun DockCustomizationCard(
    dockItems: List<String>,
    featureFlags: FeatureFlags,
    onUpdateDockItems: (List<String>) -> Unit,
    onResetDefault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    val sanitizedIds = remember(dockItems) { DockFunctionId.sanitize(dockItems) }
    val pinnedFunctions = remember(sanitizedIds, featureFlags) {
        DockFunctionId.resolveVisible(sanitizedIds, featureFlags)
    }
    val availableFunctions = remember(sanitizedIds, featureFlags) {
        DockFunctionId.availableUnpinned(sanitizedIds, featureFlags)
    }
    val isDefault = remember(sanitizedIds) { sanitizedIds == DockFunctionId.DEFAULT_ORDER }
    val canAddMore = sanitizedIds.size < DockFunctionId.MAX_PINNED

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FormSectionCard(
            icon = Icons.Rounded.Dock,
            title = "Bottom Dock Preview",
            subtitle = "Pin up to ${DockFunctionId.MAX_PINNED} major functions. More stays anchored on the right."
        ) {
            Surface(
                color = semantics.dockBackground,
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dock_live_preview")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    pinnedFunctions.forEachIndexed { idx, fn ->
                        val isFirst = idx == 0
                        Surface(
                            color = if (isFirst) semantics.dockActivePill else Color.Transparent,
                            shape = RoundedCornerShape(20.dp),
                            shadowElevation = if (isFirst) 2.dp else 0.dp,
                            modifier = Modifier
                                .height(42.dp)
                                .weight(if (isFirst) 1.5f else 1f)
                                .padding(horizontal = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = if (isFirst) 8.dp else 2.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFirst) fn.selectedIcon() else fn.unselectedIcon(),
                                    contentDescription = null,
                                    tint = if (isFirst) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (isFirst) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = fn.title,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(22.dp)
                            .background(semantics.borderSubtle)
                    )
                    Box(
                        modifier = Modifier
                            .height(42.dp)
                            .weight(0.9f),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "More",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${sanitizedIds.size} of ${DockFunctionId.MAX_PINNED} slots used",
                    style = MaterialTheme.typography.labelMedium.merge(MonoTabularStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = onResetDefault,
                    enabled = !isDefault,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dock_reset_default_button")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset Default")
                }
            }
        }

        // Ordered Pinned List
        InsetSectionHeader(title = "Pinned Order (Left → Right)")
        InsetSectionCard {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                sanitizedIds.forEachIndexed { index, rawId ->
                    val fn = DockFunctionId.fromId(rawId) ?: return@forEachIndexed
                    val availableNow = fn.isAvailableFor(featureFlags)
                    PinnedDockRow(
                        position = index + 1,
                        function = fn,
                        isEnabledModule = availableNow,
                        canMoveUp = index > 0,
                        canMoveDown = index < sanitizedIds.lastIndex,
                        canRemove = sanitizedIds.size > DockFunctionId.MIN_PINNED,
                        onMoveUp = { onUpdateDockItems(DockFunctionId.move(sanitizedIds, fn.id, -1)) },
                        onMoveDown = { onUpdateDockItems(DockFunctionId.move(sanitizedIds, fn.id, 1)) },
                        onRemove = { onUpdateDockItems(DockFunctionId.unpin(sanitizedIds, fn.id)) }
                    )
                    if (index < sanitizedIds.lastIndex) {
                        InsetRowDivider(startIndent = 38.dp, endIndent = 4.dp)
                    }
                }
            }
        }

        // Available unpinned major functions
        InsetSectionHeader(title = "Available to Pin")
        InsetSectionCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!canAddMore && availableFunctions.isNotEmpty()) {
                    Text(
                        text = "All ${DockFunctionId.MAX_PINNED} slots are full. Unpin an item above to add another function here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                if (availableFunctions.isEmpty()) {
                    Text(
                        text = "Every enabled major function is already pinned to your dock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                } else {
                    availableFunctions.forEachIndexed { idx, fn ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = fn.unselectedIcon(),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fn.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = fn.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                onClick = {
                                    if (canAddMore) onUpdateDockItems(DockFunctionId.pin(sanitizedIds, fn.id))
                                },
                                enabled = canAddMore,
                                shape = RoundedCornerShape(NexusRadius.md),
                                color = if (canAddMore) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dock_pin_${fn.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (canAddMore) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "Pin",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (canAddMore) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }
                        if (idx < availableFunctions.lastIndex) {
                            InsetRowDivider(startIndent = 52.dp, endIndent = 4.dp)
                        }
                    }
                }
                Text(
                    text = "Tip: Unpinned pages like Suppliers, Restaurant, or Reports stay one tap away inside the More menu.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun PinnedDockRow(
    position: Int,
    function: DockFunctionId,
    isEnabledModule: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canRemove: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("dock_pinned_row_${function.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = position.toString(),
                    style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Icon(
            imageVector = function.selectedIcon(),
            contentDescription = null,
            tint = if (isEnabledModule) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = function.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isEnabledModule) function.subtitle else "Module currently turned off",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onMoveUp,
            enabled = canMoveUp,
            modifier = Modifier.testTag("dock_move_up_${function.id}")
        ) {
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = "Move ${function.title} left",
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(
            onClick = onMoveDown,
            enabled = canMoveDown,
            modifier = Modifier.testTag("dock_move_down_${function.id}")
        ) {
            Icon(
                Icons.Rounded.ArrowDownward,
                contentDescription = "Move ${function.title} right",
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(
            onClick = onRemove,
            enabled = canRemove,
            modifier = Modifier.testTag("dock_unpin_${function.id}")
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Unpin ${function.title}",
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
