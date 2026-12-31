package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.data.WeightUnitHelper
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.StockMovementEntity
import com.example.core.domain.ProductTagHelper
import com.example.core.util.NexusFormatters
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.ProductCategoryGlyph
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle

@Composable
internal fun StockQuickTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(NexusRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = NexusElevation.card,
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun StockKpiTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    showBottomAccent: Boolean = false,
    modifier: Modifier = Modifier
) {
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
                            colors = listOf(accentColor.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = containerColor,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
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
                if (showBottomAccent) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.8f))
                    )
                }
            }
        }
    }
}

@Composable
internal fun ProductCard(
    product: ProductEntity,
    variants: List<ProductVariantEntity> = emptyList(),
    currencySymbol: String,
    canViewCost: Boolean,
    canEdit: Boolean,
    isExpiringSoon: Boolean,
    isFirst: Boolean = true,
    isLast: Boolean = true,
    onLabelClick: () -> Unit,
    onAdjustClick: () -> Unit,
    onEditClick: () -> Unit,
    onArchiveClick: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val isWeighted = WeightUnitHelper.isWeightedProduct(product.unit, product.sellByWeight)
    val isOut = product.stockQty == 0.0
    val isOversold = product.stockQty < 0.0
    val isLow = product.stockQty > 0.0 && product.stockQty <= product.minStock

    val stripColor = when {
        isOut || isOversold -> semantics.expense
        isLow || isExpiringSoon -> semantics.warning
        else -> Color.Transparent
    }
    val pillBg = when {
        isOut || isOversold -> semantics.expenseContainer
        isLow -> semantics.warningContainer
        else -> semantics.incomeContainer
    }
    val pillFg = when {
        isOut || isOversold -> semantics.expense
        isLow -> semantics.warning
        else -> semantics.income
    }
    val tagLabel = when {
        isOversold -> "● ${WeightUnitHelper.formatQtyWithUnit(product.stockQty, product.unit)}"
        isOut -> "● Out"
        else -> "● ${WeightUnitHelper.formatQtyWithUnit(product.stockQty, product.unit)}"
    }

    val rowShape = RoundedCornerShape(
        topStart = if (isFirst) NexusRadius.lg else 0.dp,
        topEnd = if (isFirst) NexusRadius.lg else 0.dp,
        bottomStart = if (isLast) NexusRadius.lg else 0.dp,
        bottomEnd = if (isLast) NexusRadius.lg else 0.dp
    )

    Surface(
        shape = rowShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isFirst || isLast) NexusElevation.card else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_card_${product.sku}")
    ) {
        Column {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                if (stripColor != Color.Transparent) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .fillMaxHeight()
                            .background(stripColor)
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            start = if (stripColor != Color.Transparent) 11.dp else 14.dp,
                            end = 14.dp,
                            top = 12.dp,
                            bottom = 6.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (product.imageUri.isNotBlank()) {
                            AsyncImage(
                                model = Uri.parse(product.imageUri),
                                contentDescription = product.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            ProductCategoryGlyph(category = product.categoryName, size = 46.dp)
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${NexusFormatters.formatMoney(currencySymbol, product.sellingPrice)} / ${WeightUnitHelper.shortUnitLabel(product.unit)} · ${product.sku}",
                                style = TabularNumberStyle.merge(MaterialTheme.typography.labelSmall),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (canViewCost || isExpiringSoon || isWeighted || variants.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    if (canViewCost) {
                                        Text(
                                            text = "Cost ${NexusFormatters.formatMoney(currencySymbol, product.purchasePrice)}",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isWeighted) {
                                        Text(
                                            text = "Weight",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (variants.isNotEmpty()) {
                                        Text(
                                            text = "${variants.size} variants",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = semantics.neutral
                                        )
                                    }
                                    if (isExpiringSoon) {
                                        Text(
                                            text = "Expiring",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = semantics.warning
                                        )
                                    }
                                }
                            }
                        }

                        Surface(shape = RoundedCornerShape(NexusRadius.pill), color = pillBg) {
                            Text(
                                text = tagLabel,
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                                color = pillFg,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val parsedTags = remember(product.tags) { ProductTagHelper.parse(product.tags) }
                    if (parsedTags.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            parsedTags.take(3).forEach { tg ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = semantics.tonalSurface
                                ) {
                                    Text(
                                        text = "#$tg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (parsedTags.size > 3) {
                                Text(
                                    text = "+${parsedTags.size - 3}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProductTonalPillAction(
                            label = "Label",
                            icon = Icons.Rounded.QrCode2,
                            containerColor = semantics.tonalSurface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            onClick = onLabelClick
                        )
                        if (canEdit) {
                            ProductTonalPillAction(
                                label = "Adjust",
                                icon = Icons.Rounded.SwapVert,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                                onClick = onAdjustClick
                            )
                            ProductTonalPillAction(
                                label = "Edit",
                                icon = Icons.Rounded.Edit,
                                containerColor = semantics.tonalSurface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                onClick = onEditClick
                            )
                            IconButton(onClick = onArchiveClick) {
                                Icon(
                                    imageVector = Icons.Rounded.Archive,
                                    contentDescription = "Archive ${product.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (!isLast) {
                InsetRowDivider(startIndent = 72.dp, endIndent = 14.dp)
            }
        }
    }
}

@Composable
private fun ProductTonalPillAction(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(NexusRadius.pill),
            color = containerColor
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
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

@Composable
internal fun MovementRowCard(
    movement: StockMovementEntity,
    formattedTime: String,
    isFirst: Boolean = true,
    isLast: Boolean = true
) {
    val semantics = LocalNexusSemanticColors.current
    val isIn = movement.qtyDelta >= 0.0
    val isOversold = movement.balanceAfter < 0.0
    val title = if (movement.variantName.isNotBlank()) "${movement.productName} (${movement.variantName})" else movement.productName
    val badgeFg = if (isIn) semantics.income else semantics.expense
    val badgeBg = if (isIn) semantics.incomeContainer else semantics.expenseContainer
    val rowShape = RoundedCornerShape(
        topStart = if (isFirst) NexusRadius.lg else 0.dp,
        topEnd = if (isFirst) NexusRadius.lg else 0.dp,
        bottomStart = if (isLast) NexusRadius.lg else 0.dp,
        bottomEnd = if (isLast) NexusRadius.lg else 0.dp
    )

    Surface(
        shape = rowShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isFirst || isLast) NexusElevation.card else 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryIconBadge(
                    icon = if (isIn) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    tint = badgeFg,
                    containerColor = badgeBg,
                    size = 36.dp,
                    iconSize = 18.dp,
                    cornerRadius = 10.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${movement.refType.replace("_", " ")} · ${movement.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOversold) semantics.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${movement.employeeName} · $formattedTime · Bal ${formatQty(movement.balanceAfter)}",
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = (if (isIn) "+" else "") + formatQty(movement.qtyDelta),
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                    color = badgeFg
                )
            }
            if (!isLast) {
                InsetRowDivider(startIndent = 59.dp, endIndent = 14.dp)
            }
        }
    }
}

internal fun formatQty(value: Double): String = WeightUnitHelper.formatQty(value)
