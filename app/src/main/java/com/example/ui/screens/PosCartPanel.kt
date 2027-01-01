package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.data.CartLine
import com.example.core.data.CartTotals
import com.example.core.data.LoyaltyTierCalculator
import com.example.core.data.WeightUnitHelper
import com.example.core.database.CustomerEntity
import com.example.core.database.CustomerPointsSummary
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.database.ProductEntity
import com.example.core.domain.PricingEvaluationResult
import com.example.core.domain.UomConversionHelper
import com.example.core.domain.UomLookupIndex
import com.example.core.domain.UomOption
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CookbookGradientButton
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle

@Composable
internal fun CartPanel(
    cartTotals: CartTotals,
    productsById: Map<String, ProductEntity> = emptyMap(),
    uomIndex: UomLookupIndex = UomLookupIndex.EMPTY,
    pricingEval: PricingEvaluationResult = PricingEvaluationResult.NONE,
    selectedCustomer: CustomerEntity?,
    customerPoints: CustomerPointsSummary? = null,
    loyaltyConfig: LoyaltyConfigEntity? = null,
    taxInclusive: Boolean,
    invoiceDiscValue: Double,
    currencySymbol: String,
    onPickCustomer: () -> Unit,
    onEditLine: (CartLine) -> Unit,
    onSwitchLineUom: (CartLine, UomOption) -> Unit = { _, _ -> },
    onOpenPromoBreakdown: () -> Unit = {},
    onStepQty: (CartLine, Double) -> Unit,
    onRemoveLine: (CartLine) -> Unit,
    onOpenDiscount: () -> Unit,
    onHold: () -> Unit,
    onClear: () -> Unit,
    onExpressCash: () -> Unit = {},
    onExpressUpi: () -> Unit = {},
    onExpressCredit: () -> Unit = {},
    onCheckout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    Column(modifier = modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Customer selector tonal pill (Monekin style)
        Surface(
            onClick = onPickCustomer,
            shape = RoundedCornerShape(NexusRadius.lg),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth().testTag("pos_customer_picker_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CategoryIconBadge(
                    icon = Icons.Rounded.PersonAdd,
                    contentDescription = "Select customer",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    size = 32.dp,
                    iconSize = 17.dp,
                    cornerRadius = 10.dp
                )
                val tierText = if (customerPoints != null && loyaltyConfig != null) {
                    val tier = LoyaltyTierCalculator.evaluate(customerPoints.lifetimeEarned, loyaltyConfig)
                    " · ${tier.tier.label} (${customerPoints.balance} pts)"
                } else ""
                Text(
                    text = selectedCustomer?.let { "${it.name}$tierText" } ?: "Walk-in Customer (Tap to attach)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (cartTotals.lines.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconBadge(
                        icon = Icons.Rounded.ShoppingCart,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = semantics.tonalSurface,
                        size = 48.dp,
                        iconSize = 24.dp,
                        cornerRadius = 16.dp
                    )
                    Text(
                        "Tap products or scan barcode to build a bill.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // ezBookkeeping-style grouped inset ledger card for cart line items
            InsetSectionCard(modifier = Modifier.weight(1f)) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(cartTotals.lines, key = { _, cl -> cl.source.lineKey }) { idx, cl ->
                        val line = cl.source
                        val willOversell = line.maxAvailableStock - line.qty < 0.0
                        val isWeighted = line.sellByWeight || WeightUnitHelper.isWeightOrVolumeUnit(line.unit)
                        val unitShort = WeightUnitHelper.shortUnitLabel(line.unit)
                        val qtyLabel = if (isWeighted) {
                            WeightUnitHelper.friendlyWeightDisplay(line.qty, line.unit)
                        } else {
                            WeightUnitHelper.formatQty(line.qty)
                        }
                        Surface(
                            onClick = { onEditLine(line) },
                            color = if (willOversell) semantics.warningContainer.copy(alpha = 0.45f) else Color.Transparent,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = line.displayTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = fmtMoney(currencySymbol, cl.lineTotal),
                                        style = MaterialTheme.typography.titleSmall.merge(MonoTabularStyle),
                                        fontWeight = FontWeight.Bold,
                                        color = if (line.isFreeItem) semantics.income else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${fmtMoney(currencySymbol, line.unitPrice)}/$unitShort" +
                                            if (cl.totalDiscountAmount > 0.0) " · Disc -${fmtMoney(currencySymbol, cl.totalDiscountAmount)}" else "",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = if (cl.totalDiscountAmount > 0.0) semantics.income else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onStepQty(line, -1.0) }) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(18.dp))
                                        }
                                        Text(
                                            text = qtyLabel,
                                            style = MaterialTheme.typography.labelLarge.merge(MonoTabularStyle),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        IconButton(onClick = { onStepQty(line, 1.0) }) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onRemoveLine(line) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item", tint = semantics.expense, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                val parentProduct = productsById[line.productId]
                                val uomOptions = if (!line.isFreeItem && parentProduct != null && line.variantId.isBlank()) {
                                    uomIndex.optionsForProduct(
                                        productId = parentProduct.id,
                                        baseUnit = parentProduct.unit,
                                        baseSellingPrice = parentProduct.sellingPrice,
                                        basePurchasePrice = parentProduct.purchasePrice
                                    )
                                } else emptyList()
                                if (line.isFreeItem || line.appliedRuleTitle.isNotBlank() || uomOptions.size > 1) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (line.isFreeItem) {
                                            Surface(
                                                shape = CircleShape,
                                                color = semantics.incomeContainer
                                            ) {
                                                Text(
                                                    text = "FREE · ${line.appliedRuleTitle}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = semantics.income,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (line.appliedRuleTitle.isNotBlank()) {
                                            Surface(
                                                onClick = onOpenPromoBreakdown,
                                                shape = CircleShape,
                                                color = semantics.incomeContainer
                                            ) {
                                                Text(
                                                    text = "Promo: ${line.appliedRuleTitle}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = semantics.income,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (uomOptions.size > 1) {
                                            uomOptions.forEach { opt ->
                                                val isCurrent = line.unit.equals(opt.uom, true)
                                                Surface(
                                                    onClick = { if (!isCurrent) onSwitchLineUom(line, opt) },
                                                    shape = CircleShape,
                                                    color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else semantics.tonalSurface,
                                                    modifier = Modifier.testTag("cart_uom_chip_${opt.uom.lowercase()}")
                                                ) {
                                                    Text(
                                                        text = WeightUnitHelper.shortUnitLabel(opt.uom).uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (kotlin.math.abs(line.conversionFactor - 1.0) > 0.0001) {
                                    Text(
                                        text = UomConversionHelper.formatConversionHint(line.qty, line.unit, line.conversionFactor, line.baseUnit),
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                if (willOversell && !line.isFreeItem) {
                                    Text(
                                        text = "Unrecorded stock · reconcile later",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantics.warning,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        if (idx < cartTotals.lines.lastIndex) {
                            InsetRowDivider(startIndent = 12.dp, endIndent = 12.dp)
                        }
                    }
                }
            }
        }

        if (pricingEval.hasPromos) {
            Surface(
                onClick = onOpenPromoBreakdown,
                shape = CircleShape,
                color = semantics.incomeContainer,
                modifier = Modifier.fillMaxWidth().testTag("cart_promo_summary_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Rounded.LocalOffer,
                            contentDescription = "Applied promotions",
                            tint = semantics.income,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Promo Applied: ${pricingEval.summaryLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = semantics.income,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "-${fmtMoney(currencySymbol, pricingEval.totalSavings)}",
                        style = MaterialTheme.typography.labelMedium.merge(MonoTabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = semantics.income
                    )
                }
            }
        }

        // Totals grouped inset summary card
        InsetSectionCard {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(fmtMoney(currencySymbol, cartTotals.subtotal), style = MaterialTheme.typography.bodySmall.merge(MonoTabularStyle))
                }
                if (cartTotals.discountTotal > 0.0) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Discounts", style = MaterialTheme.typography.bodySmall, color = semantics.income)
                        Text("-${fmtMoney(currencySymbol, cartTotals.discountTotal)}", style = MaterialTheme.typography.bodySmall.merge(MonoTabularStyle), color = semantics.income, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tax (${if (taxInclusive) "Incl." else "Excl."})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(fmtMoney(currencySymbol, cartTotals.taxTotal), style = MaterialTheme.typography.bodySmall.merge(MonoTabularStyle))
                }
                InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp, modifier = Modifier.padding(vertical = 2.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Grand Total", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = fmtMoney(currencySymbol, cartTotals.grandTotal),
                        style = MaterialTheme.typography.headlineSmall.merge(MonoTabularStyle),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onOpenDiscount, shape = RoundedCornerShape(NexusRadius.md), modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (invoiceDiscValue > 0.0) "Disc*" else "Disc", maxLines = 1)
            }
            OutlinedButton(onClick = onHold, enabled = cartTotals.lines.isNotEmpty(), shape = RoundedCornerShape(NexusRadius.md), modifier = Modifier.weight(1f)) {
                Text("Hold", maxLines = 1)
            }
            TextButton(onClick = onClear, enabled = cartTotals.lines.isNotEmpty()) {
                Text("Clear", color = semantics.expense)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            val hasItems = cartTotals.lines.isNotEmpty()
            Surface(
                onClick = onExpressCash,
                enabled = hasItems,
                shape = RoundedCornerShape(NexusRadius.md),
                color = if (hasItems) semantics.incomeContainer else semantics.tonalSurface,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("pos_panel_express_cash")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Payments,
                        contentDescription = "Quick Cash Checkout",
                        tint = if (hasItems) semantics.income else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Cash",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (hasItems) semantics.income else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = onExpressUpi,
                enabled = hasItems,
                shape = RoundedCornerShape(NexusRadius.md),
                color = if (hasItems) MaterialTheme.colorScheme.primaryContainer else semantics.tonalSurface,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("pos_panel_express_upi")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.QrCode2,
                        contentDescription = "Quick UPI Checkout",
                        tint = if (hasItems) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "UPI",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (hasItems) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = onExpressCredit,
                enabled = hasItems,
                shape = RoundedCornerShape(NexusRadius.md),
                color = if (hasItems) semantics.warningContainer else semantics.tonalSurface,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("pos_panel_express_credit")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.AccountBalanceWallet,
                        contentDescription = "Quick Credit Checkout",
                        tint = if (hasItems) semantics.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Credit",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (hasItems) semantics.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        CookbookGradientButton(
            text = "Charge / Split ${fmtMoney(currencySymbol, cartTotals.grandTotal)}",
            onClick = onCheckout,
            enabled = cartTotals.lines.isNotEmpty(),
            leadingIcon = Icons.Rounded.Payments,
            height = 50.dp,
            modifier = Modifier.testTag("pos_checkout_button")
        )
    }
}
