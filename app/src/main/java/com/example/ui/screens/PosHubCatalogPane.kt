package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.data.WeightUnitHelper
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.ui.components.CeramicComboboxSearch
import com.example.ui.components.NexusTabTitle
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.TabularNumberStyle

@Composable
internal fun FastExpressCheckoutBar(
    itemCount: Int,
    totalFormatted: String,
    customerName: String?,
    onExpressCash: () -> Unit,
    onExpressUpi: () -> Unit,
    onOpenBill: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onOpenBill,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "$itemCount item${if (itemCount == 1) "" else "s"}" + (customerName?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = totalFormatted,
                        style = MaterialTheme.typography.titleMedium.merge(MonoTabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = onExpressCash,
                shape = RoundedCornerShape(14.dp),
                color = semantics.success,
                modifier = Modifier.height(48.dp).testTag("pos_express_cash_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Payments,
                        contentDescription = "Instant cash checkout",
                        tint = semantics.onSuccess,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Cash",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = semantics.onSuccess
                    )
                }
            }
            Surface(
                onClick = onExpressUpi,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.height(48.dp).testTag("pos_express_upi_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.QrCode2,
                        contentDescription = "Instant UPI checkout",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "UPI",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
internal fun CatalogPane(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSubmitScanCode: (String) -> Unit,
    categories: List<String>,
    selectedCategory: String,
    onCategorySelect: (String) -> Unit,
    products: List<ProductEntity>,
    variantsByProductId: Map<String, List<ProductVariantEntity>> = emptyMap(),
    topProducts: List<ProductEntity> = emptyList(),
    cartQtyMap: Map<String, Double>,
    cartQtyByVariantId: Map<String, Double> = emptyMap(),
    expandedProductId: String? = null,
    currencySymbol: String,
    heldCount: Int,
    isGridView: Boolean = true,
    onToggleGridView: () -> Unit = {},
    isWide: Boolean = false,
    onOpenScanner: () -> Unit,
    onOpenHeld: () -> Unit,
    onAddProduct: (ProductEntity) -> Unit,
    onSelectVariant: (ProductEntity, ProductVariantEntity) -> Unit = { _, _ -> },
    onStepProductQty: (ProductEntity, Double) -> Unit,
    modifier: Modifier = Modifier,
    bottomExtraPadding: Dp = 16.dp
) {
    val semantics = LocalNexusSemanticColors.current
    val reducedMotion = rememberReducedMotion()
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NexusTabTitle(
            title = "Sell",
            modifier = Modifier.staggeredEntrance(0, reducedMotion),
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onToggleGridView,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantics.borderSubtle),
                        modifier = Modifier.size(48.dp).testTag("pos_view_toggle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isGridView) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenHeld,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantics.borderSubtle),
                        modifier = Modifier.height(48.dp).testTag("pos_held_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.PauseCircleOutline,
                                contentDescription = "Held bills",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (heldCount > 0) "$heldCount held" else "Held",
                                style = TabularNumberStyle.merge(MaterialTheme.typography.labelLarge),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        )

        CeramicComboboxSearch(
            query = searchQuery,
            onQueryChange = onSearchChange,
            placeholder = "Search item, SKU, or scan barcode",
            suggestions = products,
            itemKey = { it.id },
            itemTitle = { it.name },
            itemSubtitle = { p ->
                val stockTxt = WeightUnitHelper.formatQtyWithUnit(p.stockQty, p.unit)
                val extra = when {
                    variantsByProductId[p.id]?.isNotEmpty() == true -> " · ${variantsByProductId[p.id]!!.size} variants"
                    WeightUnitHelper.isWeightedProduct(p.unit, p.sellByWeight) -> " · By weight"
                    else -> ""
                }
                val stockLabel = if (p.stockQty <= 0.0) "$stockTxt (sellable)" else "$stockTxt left"
                "${p.categoryName} · $stockLabel$extra"
            },
            itemTrailing = { p -> "+ ${fmtMoney(currencySymbol, p.sellingPrice)}" },
            onSelect = { product ->
                onAddProduct(product)
                onSearchChange("")
            },
            onScanBarcode = onOpenScanner,
            onSearchAction = { onSubmitScanCode(searchQuery) },
            searchTestTag = "pos_search_input",
            scanTestTag = "pos_scan_button"
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = selectedCategory == "ALL",
                onClick = { onCategorySelect("ALL") },
                label = { Text("All") },
                shape = RoundedCornerShape(50)
            )
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onCategorySelect(cat) },
                    label = { Text(cat) },
                    shape = RoundedCornerShape(50)
                )
            }
        }

        if (searchQuery.isBlank() && selectedCategory == "ALL" && topProducts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.FlashOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Quick Add · Tap to Bill",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    topProducts.forEach { tp ->
                        val qty = cartQtyMap[tp.id] ?: 0.0
                        Surface(
                            onClick = { onAddProduct(tp) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (qty > 0.0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (qty > 0.0) MaterialTheme.colorScheme.primary else semantics.borderSubtle
                            ),
                            modifier = Modifier.height(48.dp).testTag("pos_quick_add_${tp.sku}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tp.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (qty > 0.0) "×${trimPosQty(qty)}" else fmtMoney(currencySymbol, tp.sellingPrice),
                                    style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                                    color = if (qty > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (products.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (searchQuery.isBlank()) "No products found. Add items in the Stock tab." else "No item matches \"$searchQuery\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isWide) 3 else 2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomExtraPadding),
                modifier = Modifier.weight(1f)
            ) {
                items(
                    items = products,
                    key = { it.id },
                    contentType = { "pos_product_grid" },
                    span = { p ->
                        if (p.id == expandedProductId && !variantsByProductId[p.id].isNullOrEmpty()) {
                            GridItemSpan(maxLineSpan)
                        } else {
                            GridItemSpan(1)
                        }
                    }
                ) { p ->
                    val variants = variantsByProductId[p.id].orEmpty()
                    PosProductGridCard(
                        product = p,
                        variants = variants,
                        qtyInCart = cartQtyMap[p.id] ?: 0.0,
                        cartQtyByVariantId = cartQtyByVariantId,
                        isExpanded = p.id == expandedProductId && variants.isNotEmpty(),
                        currencySymbol = currencySymbol,
                        onTapParent = { onAddProduct(p) },
                        onSelectVariant = { v -> onSelectVariant(p, v) }
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = bottomExtraPadding),
                modifier = Modifier.weight(1f)
            ) {
                items(products, key = { it.id }, contentType = { "pos_product_list" }) { p ->
                    val variants = variantsByProductId[p.id].orEmpty()
                    PosProductListCard(
                        product = p,
                        variants = variants,
                        qtyInCart = cartQtyMap[p.id] ?: 0.0,
                        cartQtyByVariantId = cartQtyByVariantId,
                        isExpanded = p.id == expandedProductId && variants.isNotEmpty(),
                        currencySymbol = currencySymbol,
                        onTapParent = { onAddProduct(p) },
                        onStepQty = { delta -> onStepProductQty(p, delta) },
                        onSelectVariant = { v -> onSelectVariant(p, v) }
                    )
                }
            }
        }
    }
}
