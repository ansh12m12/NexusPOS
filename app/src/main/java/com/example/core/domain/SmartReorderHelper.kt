package com.example.core.domain

import com.example.core.data.PoLineDraft
import com.example.core.database.ProductEntity
import kotlin.math.ceil

/**
 * Pure helper identifying products that need restocking based on minStock thresholds and
 * AureusERP-inspired product tags (`Reorder Soon`, `Fast Mover`, `Bestseller`).
 */
object SmartReorderHelper {
    private val PRIORITY_TAGS = setOf("reorder soon", "fast mover", "bestseller")

    fun isReorderCandidate(product: ProductEntity): Boolean {
        val belowOrAtMin = product.stockQty <= product.minStock || product.stockQty <= 0.0
        val taggedReorderSoon = ProductTagHelper.matchesTag(product.tags, "Reorder Soon")
        return belowOrAtMin || taggedReorderSoon
    }

    fun isHighPriority(product: ProductEntity): Boolean {
        if (product.stockQty < 0.0) return true
        val tags = ProductTagHelper.parse(product.tags).map { it.lowercase() }
        return tags.any { it in PRIORITY_TAGS }
    }

    fun suggestedOrderQty(product: ProductEntity): Double {
        val target = when {
            product.maxStock > product.minStock -> product.maxStock
            product.minStock > 0.0 -> product.minStock * 2.0
            else -> 10.0
        }
        val deficit = target - product.stockQty.coerceAtLeast(0.0)
        val oversoldBuffer = if (product.stockQty < 0.0) -product.stockQty else 0.0
        return ceil((deficit + oversoldBuffer).coerceAtLeast(1.0))
    }

    fun buildReorderPoLines(products: List<ProductEntity>): List<PoLineDraft> =
        products
            .filter { isReorderCandidate(it) }
            .sortedWith(compareByDescending<ProductEntity> { isHighPriority(it) }.thenBy { it.stockQty })
            .map { p ->
                PoLineDraft(
                    productId = p.id,
                    productName = p.name,
                    orderedQty = suggestedOrderQty(p),
                    unitCost = p.purchasePrice.coerceAtLeast(0.0),
                    uom = p.unit
                )
            }
}
