package com.example.core.domain

import androidx.compose.runtime.Immutable
import com.example.core.config.NegativeStockPolicy
import com.example.core.data.WeightUnitHelper

@Immutable
data class StockDemandItem(
    val productId: String,
    val variantId: String = "",
    val displayName: String,
    val baseUnit: String,
    val availableBaseQty: Double,
    val requestedBaseQty: Double
)

@Immutable
data class StockShortfall(
    val productId: String,
    val variantId: String,
    val displayName: String,
    val baseUnit: String,
    val availableBaseQty: Double,
    val requestedBaseQty: Double,
    val projectedBalance: Double
) {
    fun toSummaryLine(): String {
        val avail = WeightUnitHelper.formatQtyWithUnit(availableBaseQty, baseUnit)
        val need = WeightUnitHelper.formatQtyWithUnit(requestedBaseQty, baseUnit)
        val proj = WeightUnitHelper.formatQtyWithUnit(projectedBalance, baseUnit)
        return "$displayName: On hand $avail, needed $need (balance $proj)"
    }
}

sealed interface NegativeStockCheckResult {
    data object Clear : NegativeStockCheckResult
    data class AllowWithOversoldNote(val shortfalls: List<StockShortfall>) : NegativeStockCheckResult
    data class RequireConfirm(val shortfalls: List<StockShortfall>) : NegativeStockCheckResult
    data class Block(val shortfalls: List<StockShortfall>) : NegativeStockCheckResult
}

/**
 * Shared guard evaluating projected stock balances across multiple cart/document lines
 * (correctly aggregating duplicate product lines using different UOMs before comparing).
 */
object NegativeStockGuard {

    fun evaluate(
        policy: NegativeStockPolicy,
        demands: List<StockDemandItem>
    ): NegativeStockCheckResult {
        if (demands.isEmpty()) return NegativeStockCheckResult.Clear

        // Aggregate total demand per (productId, variantId) so BOX + PCS lines combine accurately.
        val grouped = demands.groupBy { it.productId to it.variantId }
        val shortfalls = mutableListOf<StockShortfall>()
        for ((key, items) in grouped) {
            val totalRequested = WeightUnitHelper.round3(
                items.sumOf { if (it.requestedBaseQty.isFinite()) it.requestedBaseQty.coerceAtLeast(0.0) else 0.0 }
            )
            val first = items.first()
            val available = if (first.availableBaseQty.isFinite()) first.availableBaseQty else 0.0
            val projected = WeightUnitHelper.round3(available - totalRequested)
            if (projected < -0.0005) {
                shortfalls.add(
                    StockShortfall(
                        productId = key.first,
                        variantId = key.second,
                        displayName = first.displayName,
                        baseUnit = first.baseUnit,
                        availableBaseQty = available,
                        requestedBaseQty = totalRequested,
                        projectedBalance = projected
                    )
                )
            }
        }

        if (shortfalls.isEmpty()) return NegativeStockCheckResult.Clear
        return when (policy) {
            NegativeStockPolicy.ALLOW -> NegativeStockCheckResult.AllowWithOversoldNote(shortfalls)
            NegativeStockPolicy.WARN -> NegativeStockCheckResult.RequireConfirm(shortfalls)
            NegativeStockPolicy.BLOCK -> NegativeStockCheckResult.Block(shortfalls)
        }
    }
}
