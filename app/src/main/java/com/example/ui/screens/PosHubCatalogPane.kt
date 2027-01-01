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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.data.WeightUnitHelper
import com.example.core.database.CustomerEntity
import com.example.core.database.CustomerPointsSummary
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.ui.components.CeramicComboboxSearch
import com.example.ui.components.NexusTabTitle
import com.example.ui.components.PosSmartCustomerSelector
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle

@Composable
internal fun FastExpressCheckoutBar(
    itemCount: Int,
    totalFormatted: String,
    customerName: String?,
    onExpressCash: () -> Unit,
    onExpressUpi: () -> Unit,
    onExpressCredit: () -> Unit = {},
    onOpenBill: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        shape = RoundedCornerShape(NexusRadius.xl),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 14.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Surface(
                onClick = onOpenBill,
                shape = RoundedCornerShape(NexusRadius.md),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "$itemCount item${if (itemCount == 1) "" else "s"}" + (customerName?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = totalFormatted,
                        style = MaterialTheme.typography.titleMedium.merge(MonoTabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                onClick = onExpressCash,
                shape = RoundedCornerShape(NexusRadius.md),
                color = semantics.income,
                modifier = Modifier.height(48.dp).testTag("pos_express_cash_button")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Rounded.Payments,
                        contentDescription = "Instant cash checkout",
                        tint = semantics.onIncome,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Cash",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.Bold,
                        color = semantics.onIncome,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = onExpressUpi,
                shape = RoundedCornerShape(NexusRadius.md),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.height(48.dp).testTag("pos_express_upi_button")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Rounded.QrCode2,
                        contentDescription = "Instant UPI checkout",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "UPI",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = onExpressCredit,
                shape = RoundedCornerShape(NexusRadius.md),
                color = semantics.warningContainer,
                modifier = Modifier.height(48.dp).testTag("pos_express_credit_button")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 9.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Rounded.AccountBalanceWallet,
                        contentDescription = "Credit Khata checkout",
                        tint = semantics.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.checkout_credit_label),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.Bold,
                        color = semantics.warning,
                        maxLines = 1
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
    bottomExtraPadding: Dp = 16.dp,
    customers: List<CustomerEntity> = emptyList(),
    customerBalances: Map<String, Double> = emptyMap(),
    selectedCustomer: CustomerEntity? = null,
    customerPoints: CustomerPointsSummary? = null,
    loyaltyConfig: LoyaltyConfigEntity? = null,
    showCustomerSelector: Boolean = true,
    onSelectCustomer: (CustomerEntity?) -> Unit = {},
    onQuickCreateCustomer: ((String) -> Unit)? = null
) {
    val semantics = LocalNexusSemanticColors.current
    Column(modifier = modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NexusTabTitle(
            title = "Sell",
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onToggleGridView,
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.size(48.dp).testTag("pos_view_toggle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenHeld,
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = if (heldCount > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.height(48.dp).testTag("pos_held_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.PauseCircleOutline,
                                contentDescription = "Held bills",
                                tint = if (heldCount > 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (heldCount > 0) "$heldCount held" else "Held",
                                style = TabularNumberStyle.merge(MaterialTheme.typography.labelLarge).copy(fontWeight = FontWeight.SemiBold),
                                color = if (heldCount > 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        )

        if (showCustomerSelector) {
            PosSmartCustomerSelector(
                customers = customers,
                balances = customerBalances,
                selectedCustomer = selectedCustomer,
                customerPoints = customerPoints,
                loyaltyConfig = loyaltyConfig,
                currencySymbol = currencySymbol,
                onSelectCustomer = onSelectCustomer,
                onQuickCreateCustomer = onQuickCreateCustomer,
                autoFocusOnEdit = true,
                searchTestTag = "pos_top_customer_search",
                dropdownTestTag = "pos_top_customer_dropdown",
                clearTestTag = "pos_top_customer_clear"
            )
        }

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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = semantics.tonalSurface,
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            FilterChip(
                selected = selectedCategory == "ALL",
                onClick = { onCategorySelect("ALL") },
                label = { Text("All") },
                shape = RoundedCornerShape(NexusRadius.md),
                colors = chipColors,
                border = null
            )
            categories.forEach { cat ->
                val isSel = selectedCategory == cat
                FilterChip(
                    selected = isSel,
                    onClick = { onCategorySelect(cat) },
                    label = { Text(cat) },
                    shape = RoundedCornerShape(NexusRadius.md),
                    colors = chipColors,
                    border = null
                )
            }
        }

        if (searchQuery.isBlank() && selectedCategory == "ALL" && topProducts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.FlashOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Quick Add · Tap to Bill",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    topProducts.forEach { tp ->
                        val qty = cartQtyMap[tp.id] ?: 0.0
                        Surface(
                            onClick = { onAddProduct(tp) },
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = if (qty > 0.0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            shadowElevation = if (qty > 0.0) 2.dp else 1.dp,
                            modifier = Modifier.height(48.dp).testTag("pos_quick_add_${tp.sku}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tp.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (qty > 0.0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (qty > 0.0) "×${trimPosQty(qty)}" else fmtMoney(currencySymbol, tp.sellingPrice),
                                    style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle).copy(fontWeight = FontWeight.SemiBold),
                                    color = if (qty > 0.0) MaterialTheme.colorScheme.primary else semantics.income
                                )
                            }
                        }
                    }
                }
            }
        }

        if (products.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        when {
                            searchQuery.isNotBlank() -> "No item matches \"$searchQuery\"."
                            selectedCategory != "ALL" -> "No items in \"$selectedCategory\"."
                            else -> "No products found. Add items in the Stock tab."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (searchQuery.isNotBlank() || selectedCategory != "ALL") {
                        TextButton(
                            onClick = {
                                onSearchChange("")
                                onCategorySelect("ALL")
                            },
                            modifier = Modifier.testTag("pos_clear_catalog_filters")
                        ) {
                            Text("Clear Search & Filters")
                        }
                    }
                }
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isWide) 3 else 2),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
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
                        onSelectVariant = { v -> onSelectVariant(p, v) },
                        onDecrement = if (variants.isEmpty()) ({ onStepProductQty(p, -1.0) }) else null
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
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
