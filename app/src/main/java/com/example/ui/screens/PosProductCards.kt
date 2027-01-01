package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.data.WeightUnitHelper
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.MotionSpec
import com.example.ui.components.NexusInlinePillStepper
import com.example.ui.components.ProductCategoryGlyph
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle

/**
 * Shared POS catalog product card for Grid view with inline expandable variant chips.
 * Zero/negative-stock items and variants remain 1-tap sellable.
 */
@Composable
fun PosProductGridCard(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    qtyInCart: Double,
    cartQtyByVariantId: Map<String, Double>,
    isExpanded: Boolean,
    currencySymbol: String,
    onTapParent: () -> Unit,
    onSelectVariant: (ProductVariantEntity) -> Unit,
    onDecrement: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    val isWeighted = remember(product.unit, product.sellByWeight) {
        WeightUnitHelper.isWeightedProduct(product.unit, product.sellByWeight)
    }
    val isUnstocked = product.stockQty <= 0.0
    val stockHint = remember(product.stockQty, product.unit) {
        when {
            product.stockQty < 0.0 -> "${WeightUnitHelper.formatQtyWithUnit(product.stockQty, product.unit)} · Rec"
            product.stockQty == 0.0 -> "0 · Sell"
            else -> WeightUnitHelper.formatQtyWithUnit(product.stockQty, product.unit)
        }
    }
    val priceLabel = remember(currencySymbol, product.sellingPrice, isWeighted, product.unit) {
        fmtMoney(currencySymbol, product.sellingPrice) + if (isWeighted) "/${WeightUnitHelper.shortUnitLabel(product.unit)}" else ""
    }
    val cardModifier = modifier
        .fillMaxWidth()
        .let { if (variants.isNotEmpty()) it.animateContentSize(animationSpec = MotionSpec.foldSpring()) else it }
        .testTag("pos_product_${product.sku}")

    Surface(
        onClick = onTapParent,
        shape = RoundedCornerShape(NexusRadius.lg),
        color = when {
            isExpanded -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            qtyInCart > 0.0 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
            else -> MaterialTheme.colorScheme.surface
        },
        shadowElevation = if (isExpanded || qtyInCart > 0.0) 4.dp else 1.dp,
        modifier = cardModifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                ProductCategoryGlyph(category = product.categoryName, size = 30.dp)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (qtyInCart > 0.0) {
                        if (onDecrement != null && variants.isEmpty()) {
                            Surface(
                                onClick = onDecrement,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(26.dp)
                                    .testTag("pos_grid_dec_${product.sku.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "Remove one ${product.name}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(5.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = WeightUnitHelper.friendlyWeightDisplay(qtyInCart, product.unit),
                                style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (variants.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = if (isExpanded) MaterialTheme.colorScheme.primary else semantics.tonalSurface,
                            modifier = Modifier.testTag("pos_variant_toggle_${product.sku.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val badgeTint = if (isExpanded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(11.dp), tint = badgeTint)
                                Text(
                                    text = "${variants.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeTint,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (isExpanded) "Collapse variants" else "Expand variants",
                                    modifier = Modifier.size(13.dp),
                                    tint = badgeTint
                                )
                            }
                        }
                    } else if (isWeighted && qtyInCart <= 0.0) {
                        Surface(
                            shape = CircleShape,
                            color = semantics.neutralContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.Scale, contentDescription = null, modifier = Modifier.size(11.dp), tint = semantics.neutral)
                                Text(
                                    text = WeightUnitHelper.shortUnitLabel(product.unit),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantics.neutral,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = product.name,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                minLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = priceLabel,
                    style = MaterialTheme.typography.titleSmall.merge(MonoTabularStyle),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = stockHint,
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                    color = if (isUnstocked || product.stockQty <= product.minStock) semantics.warning
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            AnimatedVisibility(
                visible = isExpanded && variants.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                InlineVariantChipRow(
                    product = product,
                    variants = variants,
                    cartQtyByVariantId = cartQtyByVariantId,
                    currencySymbol = currencySymbol,
                    onSelectVariant = onSelectVariant
                )
            }
        }
    }
}

/**
 * Shared POS catalog product card for List view with inline expandable variant chips.
 */
@Composable
fun PosProductListCard(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    qtyInCart: Double,
    cartQtyByVariantId: Map<String, Double>,
    isExpanded: Boolean,
    currencySymbol: String,
    onTapParent: () -> Unit,
    onStepQty: (Double) -> Unit,
    onSelectVariant: (ProductVariantEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    val isWeighted = remember(product.unit, product.sellByWeight) {
        WeightUnitHelper.isWeightedProduct(product.unit, product.sellByWeight)
    }
    val isUnstocked = product.stockQty <= 0.0
    val sub = remember(product.stockQty, product.unit, variants.size, isWeighted, product.categoryName) {
        buildString {
            append(
                when {
                    product.stockQty < 0.0 -> "${WeightUnitHelper.formatQtyWithUnit(product.stockQty, product.unit)} · Unstocked (sellable)"
                    product.stockQty == 0.0 -> "0 ${WeightUnitHelper.shortUnitLabel(product.unit)} · Unstocked (sellable)"
                    else -> "${WeightUnitHelper.formatQtyWithUnit(product.stockQty, product.unit)} left"
                }
            )
            if (variants.isNotEmpty()) append(" · ${variants.size} variants")
            else if (isWeighted) append(" · By weight")
            if (product.categoryName.isNotBlank()) append(" · ${product.categoryName}")
        }
    }
    val priceLabel = remember(currencySymbol, product.sellingPrice, isWeighted, product.unit) {
        fmtMoney(currencySymbol, product.sellingPrice) + if (isWeighted) "/${WeightUnitHelper.shortUnitLabel(product.unit)}" else ""
    }
    val cardModifier = modifier
        .fillMaxWidth()
        .let { if (variants.isNotEmpty()) it.animateContentSize(animationSpec = MotionSpec.foldSpring()) else it }
        .testTag("pos_product_${product.sku}")

    Surface(
        onClick = onTapParent,
        shape = RoundedCornerShape(NexusRadius.md),
        color = when {
            isExpanded -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
            qtyInCart > 0.0 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
            else -> MaterialTheme.colorScheme.surface
        },
        shadowElevation = if (isExpanded || qtyInCart > 0.0) 3.dp else 1.dp,
        modifier = cardModifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProductCategoryGlyph(category = product.categoryName, size = 34.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUnstocked || product.stockQty <= product.minStock) semantics.warning
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (qtyInCart > 0.0 && variants.isEmpty()) {
                    NexusInlinePillStepper(
                        qtyLabel = if (isWeighted) WeightUnitHelper.friendlyWeightDisplay(qtyInCart, product.unit) else trimPosQty(qtyInCart),
                        productName = product.name,
                        onDecrement = { onStepQty(-1.0) },
                        onIncrement = { onStepQty(1.0) }
                    )
                } else if (variants.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = if (isExpanded) MaterialTheme.colorScheme.primary else semantics.tonalSurface,
                        modifier = Modifier.testTag("pos_variant_toggle_${product.sku.lowercase()}")
                    ) {
                        val tint = if (isExpanded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isExpanded) "Hide" else "Variants",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = tint
                            )
                            Icon(
                                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse variants" else "Expand variants",
                                tint = tint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = priceLabel,
                        style = MaterialTheme.typography.titleSmall.merge(MonoTabularStyle).copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
            AnimatedVisibility(
                visible = isExpanded && variants.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    InlineVariantChipRow(
                        product = product,
                        variants = variants,
                        cartQtyByVariantId = cartQtyByVariantId,
                        currencySymbol = currencySymbol,
                        onSelectVariant = onSelectVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineVariantChipRow(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    cartQtyByVariantId: Map<String, Double>,
    currencySymbol: String,
    onSelectVariant: (ProductVariantEntity) -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
        Text(
            text = "Tap a variant to add",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            variants.forEach { variant ->
                val inCart = cartQtyByVariantId[variant.id] ?: 0.0
                val vUnit = variant.unit.ifBlank { product.unit }
                val isWeighted = WeightUnitHelper.isWeightedProduct(vUnit, product.sellByWeight)
                val isUnstocked = variant.stockQty <= 0.0
                Surface(
                    onClick = { onSelectVariant(variant) },
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = if (inCart > 0.0) MaterialTheme.colorScheme.primaryContainer
                    else semantics.tonalSurface,
                    shadowElevation = if (inCart > 0.0) 2.dp else 0.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("pos_inline_variant_${variant.sku.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = variant.variantName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (inCart > 0.0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            val variantPriceText = remember(currencySymbol, variant.sellingPrice, isWeighted, vUnit, isUnstocked) {
                                buildString {
                                    append(fmtMoney(currencySymbol, variant.sellingPrice))
                                    if (isWeighted) append("/${WeightUnitHelper.shortUnitLabel(vUnit)}")
                                    if (isUnstocked) append(" · 0")
                                }
                            }
                            Text(
                                text = variantPriceText,
                                style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                                color = if (isUnstocked) semantics.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        if (inCart > 0.0) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "×${WeightUnitHelper.formatQty(inCart)}",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add ${variant.variantName}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
