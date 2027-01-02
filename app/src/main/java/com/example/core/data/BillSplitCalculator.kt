package com.example.core.data

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToLong

enum class BillSplitMode(val label: String) {
    EQUAL("Equal"),
    BY_ITEM("By Items"),
    CUSTOM("Custom")
}

data class GuestSplitShare(
    val guestIndex: Int, // 1-based
    val label: String = "Guest $guestIndex",
    val amount: Double,
    val method: String = "CASH",
    val paid: Boolean = false
)

data class ItemSplitResult(
    val perGuestAmounts: List<Double>,
    val assignedTotal: Double,
    val unassignedTotal: Double
) {
    val isFullyAssigned: Boolean get() = unassignedTotal <= 0.01
}

/**
 * Pure domain calculator for Wave 2 checkout speed & bill splitting.
 * Uses integer-minor-unit math (paise/cents) so split shares reconcile to the exact grand total.
 */
object BillSplitCalculator {

    private fun toMinor(amount: Double): Long =
        if (!amount.isFinite() || amount <= 0.0) 0L else (amount * 100.0).roundToLong()
    private fun fromMinor(minor: Long): Double = minor / 100.0

    /**
     * Splits [total] equally across [guestCount] guests.
     * Remainder cents are distributed one each to the first guests so the sum equals [total] exactly.
     */
    fun splitEqual(total: Double, guestCount: Int): List<Double> {
        val count = guestCount.coerceIn(1, 20)
        val totalMinor = toMinor(total)
        val base = totalMinor / count
        val remainder = (totalMinor % count).toInt()
        return List(count) { idx ->
            val extra = if (idx < remainder) 1L else 0L
            fromMinor(base + extra)
        }
    }

    /**
     * Splits [lines] across [guestCount] guests using [assignments] (productId -> 1-based guest index).
     * When [overrideGrandTotal] differs slightly from the sum of lines (e.g. loyalty points redemption),
     * shares are scaled pro-rata and reconciled to exact minor units.
     */
    fun splitByWholeItem(
        lines: List<ComputedLine>,
        effectiveGrandTotal: Double,
        guestCount: Int,
        assignments: Map<String, Int>
    ): ItemSplitResult {
        val count = guestCount.coerceIn(1, 20)
        val rawBuckets = DoubleArray(count)
        var assignedRaw = 0.0
        var unassignedRaw = 0.0

        val safeGrand = if (effectiveGrandTotal.isFinite() && effectiveGrandTotal > 0.0) effectiveGrandTotal else 0.0
        val lineSum = lines.sumOf { if (it.lineTotal.isFinite() && it.lineTotal > 0.0) it.lineTotal else 0.0 }
        val scale = if (lineSum > 0.0001) {
            (safeGrand / lineSum).coerceIn(0.0, 1.0)
        } else 1.0

        for (line in lines) {
            val safeLine = if (line.lineTotal.isFinite() && line.lineTotal > 0.0) line.lineTotal else 0.0
            val lineShare = safeLine * scale
            val guestIdx = assignments[line.source.lineKey] ?: assignments[line.source.productId]
            if (guestIdx != null && guestIdx in 1..count) {
                rawBuckets[guestIdx - 1] += lineShare
                assignedRaw += lineShare
            } else {
                unassignedRaw += lineShare
            }
        }

        val perGuestMinor = LongArray(count) { i -> toMinor(rawBuckets[i]) }
        val assignedMinor = perGuestMinor.sum()
        val effectiveMinor = toMinor(effectiveGrandTotal)

        // When every line is assigned, absorb rounding delta into the first non-zero guest bucket.
        if (unassignedRaw <= 0.01 && assignedMinor != effectiveMinor) {
            val targetIdx = perGuestMinor.indexOfFirst { it > 0L }.takeIf { it >= 0 } ?: 0
            val diff = effectiveMinor - assignedMinor
            perGuestMinor[targetIdx] = (perGuestMinor[targetIdx] + diff).coerceAtLeast(0L)
        }

        val finalAssigned = fromMinor(perGuestMinor.sum())
        val finalUnassigned = round2((effectiveGrandTotal - finalAssigned).coerceAtLeast(0.0))
        return ItemSplitResult(
            perGuestAmounts = perGuestMinor.map(::fromMinor),
            assignedTotal = finalAssigned,
            unassignedTotal = if (finalUnassigned <= 0.01) 0.0 else finalUnassigned
        )
    }

    /**
     * Aggregates per-guest shares into combined [PaymentTenderInput] entries grouped by method.
     */
    fun aggregateTenders(shares: List<GuestSplitShare>): List<PaymentTenderInput> {
        val grouped = linkedMapOf<String, Long>()
        for (share in shares) {
            val minor = toMinor(share.amount)
            if (minor <= 0L) continue
            val method = share.method.uppercase().ifBlank { "CASH" }
            grouped[method] = (grouped[method] ?: 0L) + minor
        }
        return grouped.map { (method, minor) ->
            PaymentTenderInput(method = method, amount = fromMinor(minor))
        }
    }

    /**
     * Returns true when the entered guest amounts cover [expectedTotal] within 1 minor unit.
     */
    fun isBalanced(amounts: List<Double>, expectedTotal: Double): Boolean {
        val enteredMinor = amounts.sumOf(::toMinor)
        val expectedMinor = toMinor(expectedTotal)
        return kotlin.math.abs(enteredMinor - expectedMinor) <= 1L
    }

    /**
     * Generates a compact receipt/audit note summarizing how the bill was split.
     */
    fun formatSplitSummaryNote(
        mode: BillSplitMode,
        shares: List<GuestSplitShare>,
        currencySymbol: String
    ): String {
        val nonZero = shares.filter { it.amount > 0.009 }
        if (nonZero.isEmpty()) return ""
        val parts = nonZero.joinToString(" · ") { s ->
            "G${s.guestIndex} ${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, s.amount)} ${s.method.uppercase()}"
        }
        return "Split (${mode.label} ×${nonZero.size}): $parts"
    }

    /**
     * Suggests up to 4 practical rounded cash denominations >= [total] (excluding exact total)
     * so cashiers can tap a customer's note in one click.
     */
    fun suggestCashTenders(total: Double): List<Double> {
        if (!total.isFinite() || total <= 0.0) return emptyList()
        val exactMinor = toMinor(total)
        val steps = listOf(10, 20, 50, 100, 200, 500, 1000, 2000)
        val results = linkedSetOf<Double>()
        for (step in steps) {
            val rounded = ceil(total / step) * step
            if (toMinor(rounded) > exactMinor) {
                results.add(round2(rounded))
            }
            if (results.size >= 4) break
        }
        return results.toList()
    }
}
