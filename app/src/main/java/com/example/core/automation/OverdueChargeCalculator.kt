package com.example.core.automation

import com.example.core.config.AutomationSettings
import com.example.core.config.OverdueChargeMode
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.util.NexusFormatters
import kotlin.math.round

data class OverdueChargePreview(
    val customer: CustomerEntity,
    val eligibleOverdueAmount: Double,
    val daysPastDue: Int,
    val flatComponent: Double,
    val percentComponent: Double,
    val rawTotal: Double,
    val cappedTotal: Double,
    val wasCapped: Boolean,
    val cycleKey: String,
    val idempotencyKey: String,
    val alreadyChargedThisCycle: Boolean,
    val isExemptByCustomerToggle: Boolean
) {
    val canPost: Boolean
        get() = !isExemptByCustomerToggle && !alreadyChargedThisCycle && cappedTotal > 0.01
}

/**
 * Pure FIFO overdue late-fee calculator respecting grace days, flat fee,
 * percentage rate, optional maximum cap, per-customer opt-out, and cycle idempotency.
 */
object OverdueChargeCalculator {
    private const val DAY_MS = 86_400_000L

    fun buildCycleKey(nowMs: Long = System.currentTimeMillis(), cycleDays: Int = 30): String {
        return if (cycleDays in 28..31) {
            NexusFormatters.formatYearMonth(nowMs)
        } else {
            val safeDays = cycleDays.coerceAtLeast(1).toLong()
            val bucket = nowMs / (safeDays * DAY_MS)
            "C${safeDays}D-$bucket"
        }
    }

    fun buildIdempotencyKey(customerId: String, cycleKey: String): String =
        "OVERDUE:$customerId:$cycleKey"

    fun computeEligibleOverdue(
        entriesAsc: List<CreditLedgerEntity>,
        graceDays: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Double, Int> {
        var remainingCredit = entriesAsc.sumOf {
            if (it.credit.isFinite() && it.credit > 0.0) it.credit else 0.0
        }
        var eligible = 0.0
        var maxDaysPastDue = 0
        val graceMs = graceDays.coerceAtLeast(0).toLong() * DAY_MS

        for (e in entriesAsc) {
            if (!e.debit.isFinite() || e.debit <= 0.0) continue
            val covered = minOf(e.debit, remainingCredit)
            remainingCredit -= covered
            val open = e.debit - covered
            if (open <= 0.0001) continue

            // Exclude existing overdue charge entries from compounding on themselves.
            if (e.entryType == "OVERDUE_CHARGE") continue

            if (e.dueDateMs > 0L && nowMs > e.dueDateMs + graceMs) {
                eligible += open
                val pastDays = ((nowMs - e.dueDateMs) / DAY_MS).toInt().coerceAtLeast(0)
                if (pastDays > maxDaysPastDue) maxDaysPastDue = pastDays
            }
        }
        return round2(eligible) to maxDaysPastDue
    }

    fun previewForCustomer(
        customer: CustomerEntity,
        entriesAsc: List<CreditLedgerEntity>,
        settings: AutomationSettings,
        nowMs: Long = System.currentTimeMillis(),
        existingIdempotencyKeys: Set<String> = emptySet()
    ): OverdueChargePreview {
        val (eligible, daysPastDue) = computeEligibleOverdue(
            entriesAsc = entriesAsc,
            graceDays = settings.overdueGraceDays,
            nowMs = nowMs
        )
        val cycleKey = buildCycleKey(nowMs, settings.overdueCycleDays)
        val idemKey = buildIdempotencyKey(customer.id, cycleKey)
        val alreadyCharged = idemKey in existingIdempotencyKeys ||
            entriesAsc.any { it.idempotencyKey == idemKey }

        if (eligible <= 0.01) {
            return OverdueChargePreview(
                customer = customer,
                eligibleOverdueAmount = 0.0,
                daysPastDue = 0,
                flatComponent = 0.0,
                percentComponent = 0.0,
                rawTotal = 0.0,
                cappedTotal = 0.0,
                wasCapped = false,
                cycleKey = cycleKey,
                idempotencyKey = idemKey,
                alreadyChargedThisCycle = alreadyCharged,
                isExemptByCustomerToggle = !customer.overdueChargeEnabled
            )
        }

        val safeFlatFee = if (settings.overdueFlatFee.isFinite() && settings.overdueFlatFee > 0.0) settings.overdueFlatFee else 0.0
        val safeRate = if (settings.overduePercentRate.isFinite()) settings.overduePercentRate.coerceIn(0.0, 100.0) else 0.0
        val safeCap = if (settings.overdueMaxCap.isFinite() && settings.overdueMaxCap > 0.0) settings.overdueMaxCap else 0.0
        val flat = when (settings.overdueMode) {
            OverdueChargeMode.FLAT, OverdueChargeMode.BOTH -> safeFlatFee
            OverdueChargeMode.PERCENT -> 0.0
        }
        val pct = when (settings.overdueMode) {
            OverdueChargeMode.PERCENT, OverdueChargeMode.BOTH ->
                round2(eligible * (safeRate / 100.0))
            OverdueChargeMode.FLAT -> 0.0
        }
        val raw = round2(flat + pct)
        val cap = safeCap
        val capped = if (cap > 0.0 && raw > cap) round2(cap) else raw

        return OverdueChargePreview(
            customer = customer,
            eligibleOverdueAmount = eligible,
            daysPastDue = daysPastDue,
            flatComponent = round2(flat),
            percentComponent = pct,
            rawTotal = raw,
            cappedTotal = capped,
            wasCapped = cap > 0.0 && raw > cap,
            cycleKey = cycleKey,
            idempotencyKey = idemKey,
            alreadyChargedThisCycle = alreadyCharged,
            isExemptByCustomerToggle = !customer.overdueChargeEnabled
        )
    }

    private fun round2(value: Double): Double =
        if (!value.isFinite()) 0.0 else round(value * 100.0) / 100.0
}
