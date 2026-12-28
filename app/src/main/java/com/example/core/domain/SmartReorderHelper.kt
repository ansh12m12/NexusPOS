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

    private fun safeFinite(v: Double): Double = if (v.isFinite()) v else 0.0

    fun isReorderCandidate(product: ProductEntity): Boolean {
        val stock = safeFinite(product.stockQty)
        val minStock = safeFinite(product.minStock).coerceAtLeast(0.0)
        val belowOrAtMin = stock <= minStock || stock <= 0.0
        val taggedReorderSoon = ProductTagHelper.matchesTag(product.tags, "Reorder Soon")
        return belowOrAtMin || taggedReorderSoon
    }

    fun isHighPriority(product: ProductEntity): Boolean {
        if (safeFinite(product.stockQty) < 0.0) return true
        val tags = ProductTagHelper.parse(product.tags).map { it.lowercase() }
        return tags.any { it in PRIORITY_TAGS }
    }

    fun suggestedOrderQty(product: ProductEntity): Double {
        val stock = safeFinite(product.stockQty)
        val minStock = safeFinite(product.minStock).coerceAtLeast(0.0)
        val maxStock = safeFinite(product.maxStock).coerceAtLeast(0.0)
        val target = when {
            maxStock > minStock -> maxStock
            minStock > 0.0 -> minStock * 2.0
            else -> 10.0
        }
        val deficit = target - stock.coerceAtLeast(0.0)
        val oversoldBuffer = if (stock < 0.0) -stock else 0.0
        return ceil((deficit + oversoldBuffer).coerceAtLeast(1.0))
    }

    fun buildReorderPoLines(products: List<ProductEntity>): List<PoLineDraft> =
        products
            .filter { isReorderCandidate(it) }
            .sortedWith(compareByDescending<ProductEntity> { isHighPriority(it) }.thenBy { safeFinite(it.stockQty) })
            .map { p ->
                PoLineDraft(
                    productId = p.id,
                    productName = p.name,
                    orderedQty = suggestedOrderQty(p),
                    unitCost = safeFinite(p.purchasePrice).coerceAtLeast(0.0),
                    uom = p.unit
                )
            }
}
