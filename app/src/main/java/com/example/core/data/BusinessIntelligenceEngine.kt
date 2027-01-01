package com.example.core.data

import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.PeriodSalesMetrics
import com.example.core.database.ProductEntity
import com.example.core.database.SaleEntity
import com.example.core.database.SaleLineAnalyticsRow
import com.example.core.util.NexusFormatters
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

enum class ReorderRisk(val label: String) {
    CRITICAL("Urgent"),
    SOON("Soon"),
    OK("Healthy")
}

enum class InsightAlertSeverity {
    CRITICAL,
    WARNING,
    INFO
}

data class PeriodDelta(
    val label: String,
    val currentValue: Double,
    val previousValue: Double,
    val deltaPercent: Double?,
    val isPositiveBetter: Boolean = true
) {
    val isImproving: Boolean
        get() = when {
            deltaPercent == null -> currentValue > previousValue
            isPositiveBetter -> deltaPercent >= 0.0
            else -> deltaPercent <= 0.0
        }
}

data class PeakHourBucket(
    val blockStartHour: Int,
    val label: String,
    val billCount: Int,
    val revenue: Double,
    val isPeak: Boolean
)

data class CategoryMarginRow(
    val category: String,
    val revenue: Double,
    val cost: Double,
    val grossProfit: Double,
    val marginPercent: Double,
    val unitsSold: Double,
    val sharePercent: Double
)

data class ReorderForecastItem(
    val productId: String,
    val productName: String,
    val sku: String,
    val category: String,
    val unit: String,
    val currentStock: Double,
    val soldLast30Days: Double,
    val avgDailySales: Double,
    val daysRemaining: Double?,
    val suggestedOrderQty: Double,
    val estimatedCost: Double,
    val risk: ReorderRisk
)

data class DeadStockItem(
    val productId: String,
    val productName: String,
    val sku: String,
    val category: String,
    val unit: String,
    val stockQty: Double,
    val unitCost: Double,
    val tiedUpValue: Double,
    val soldLast30Days: Double
)

data class ReceivablesAgingBucket(
    val label: String,
    val amount: Double,
    val customerCount: Int
)

data class SmartAlert(
    val severity: InsightAlertSeverity,
    val title: String,
    val detail: String,
    val actionHint: String = ""
)

data class BusinessInsightsSnapshot(
    val period: ReportPeriod,
    val windowStartMs: Long,
    val windowEndMs: Long,
    val previousWindowStartMs: Long,
    val currentMetrics: PeriodSalesMetrics,
    val previousMetrics: PeriodSalesMetrics,
    val currentExpenses: Double,
    val previousExpenses: Double,
    val revenueDelta: PeriodDelta,
    val billsDelta: PeriodDelta,
    val aovDelta: PeriodDelta,
    val netProfitDelta: PeriodDelta,
    val peakHours: List<PeakHourBucket>,
    val busiestBlockLabel: String,
    val categoryMargins: List<CategoryMarginRow>,
    val reorderForecast: List<ReorderForecastItem>,
    val deadStock: List<DeadStockItem>,
    val deadStockCapital: Double,
    val receivablesAging: List<ReceivablesAgingBucket>,
    val totalReceivables: Double,
    val overdueCount: Int,
    val alerts: List<SmartAlert>,
    val dailyDigestText: String
)

/**
 * Pure, deterministic on-device Business Intelligence & forecasting engine.
 * Requires zero schema changes and runs completely offline on-device.
 */
object BusinessIntelligenceEngine {

    const val VELOCITY_WINDOW_DAYS = 30
    const val TARGET_STOCK_COVER_DAYS = 14
    const val DAY_MS = 24L * 60L * 60L * 1000L

    fun compute(
        businessName: String,
        period: ReportPeriod,
        currencySymbol: String,
        nowMs: Long,
        currentMetrics: PeriodSalesMetrics,
        previousMetrics: PeriodSalesMetrics,
        currentExpenses: Double,
        previousExpenses: Double,
        periodSales: List<SaleEntity>,
        periodLineRows: List<SaleLineAnalyticsRow>,
        last30DaysLineRows: List<SaleLineAnalyticsRow>,
        products: List<ProductEntity>,
        customers: List<CustomerEntity>,
        creditEntriesAsc: List<CreditLedgerEntity>,
        includeProfit: Boolean = true,
        writeOffLoss: Double = 0.0
    ): BusinessInsightsSnapshot {
        val windowStartMs = period.startTimestampMs(nowMs)
        val durationMs = (nowMs - windowStartMs).coerceAtLeast(DAY_MS)
        val previousWindowStartMs = windowStartMs - durationMs

        val currentNetProfit = round2(currentMetrics.grossProfit - currentExpenses - writeOffLoss)
        val previousNetProfit = round2(previousMetrics.grossProfit - previousExpenses)

        val revenueDelta = buildDelta("Revenue", currentMetrics.grossSales, previousMetrics.grossSales)
        val billsDelta = buildDelta("Bills", currentMetrics.billCount.toDouble(), previousMetrics.billCount.toDouble())
        val aovDelta = buildDelta("Avg Bill", currentMetrics.averageBill, previousMetrics.averageBill)
        val netProfitDelta = buildDelta("Net Profit", currentNetProfit, previousNetProfit)

        val peakHours = computePeakHours(periodSales)
        val busiestBlock = peakHours.maxByOrNull { it.revenue }?.takeIf { it.revenue > 0.0 }
        val busiestBlockLabel = busiestBlock?.label ?: "No sales yet"

        val productById = products.associateBy { it.id }

        val categoryMargins = computeCategoryMargins(periodLineRows, productById)
        val reorderForecast = computeReorderForecast(products, last30DaysLineRows)
        val deadStock = computeDeadStock(products, last30DaysLineRows)
        val deadStockCapital = round2(deadStock.sumOf { it.tiedUpValue })

        val (agingBuckets, totalReceivables, overdueCount) = computeReceivablesAging(
            customers = customers,
            creditEntriesAsc = creditEntriesAsc,
            nowMs = nowMs
        )

        val alerts = buildSmartAlerts(
            revenueDelta = revenueDelta,
            reorderForecast = reorderForecast,
            deadStock = deadStock,
            deadStockCapital = deadStockCapital,
            overdueCount = overdueCount,
            totalReceivables = totalReceivables,
            currencySymbol = currencySymbol,
            includeProfit = includeProfit,
            currentNetProfit = currentNetProfit
        )

        val dateLabel = NexusFormatters.formatDateFull(nowMs)
        val digest = buildDailyDigest(
            businessName = businessName,
            periodLabel = period.label,
            dateLabel = dateLabel,
            currencySymbol = currencySymbol,
            currentMetrics = currentMetrics,
            revenueDelta = revenueDelta,
            currentExpenses = currentExpenses,
            currentNetProfit = currentNetProfit,
            busiestBlockLabel = busiestBlockLabel,
            topCategory = categoryMargins.firstOrNull(),
            reorderForecast = reorderForecast,
            deadStockCount = deadStock.size,
            deadStockCapital = deadStockCapital,
            overdueCount = overdueCount,
            totalReceivables = totalReceivables,
            includeProfit = includeProfit
        )

        return BusinessInsightsSnapshot(
            period = period,
            windowStartMs = windowStartMs,
            windowEndMs = nowMs,
            previousWindowStartMs = previousWindowStartMs,
            currentMetrics = currentMetrics,
            previousMetrics = previousMetrics,
            currentExpenses = round2(currentExpenses),
            previousExpenses = round2(previousExpenses),
            revenueDelta = revenueDelta,
            billsDelta = billsDelta,
            aovDelta = aovDelta,
            netProfitDelta = netProfitDelta,
            peakHours = peakHours,
            busiestBlockLabel = busiestBlockLabel,
            categoryMargins = categoryMargins,
            reorderForecast = reorderForecast,
            deadStock = deadStock,
            deadStockCapital = deadStockCapital,
            receivablesAging = agingBuckets,
            totalReceivables = totalReceivables,
            overdueCount = overdueCount,
            alerts = alerts,
            dailyDigestText = digest
        )
    }

    private fun safeFinite(v: Double): Double = if (v.isFinite()) v else 0.0

    fun buildDelta(label: String, current: Double, previous: Double, isPositiveBetter: Boolean = true): PeriodDelta {
        val safeCur = safeFinite(current)
        val safePrev = safeFinite(previous)
        val pct = if (abs(safePrev) < 0.005) {
            null
        } else {
            round2(((safeCur - safePrev) / abs(safePrev)) * 100.0)
        }
        return PeriodDelta(
            label = label,
            currentValue = round2(safeCur),
            previousValue = round2(safePrev),
            deltaPercent = pct,
            isPositiveBetter = isPositiveBetter
        )
    }

    fun computePeakHours(sales: List<SaleEntity>): List<PeakHourBucket> {
        val revenueByBlock = DoubleArray(12)
        val billsByBlock = IntArray(12)
        val cal = Calendar.getInstance()

        for (sale in sales) {
            cal.timeInMillis = sale.createdAtMs
            val hour = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
            val blockIdx = hour / 2
            revenueByBlock[blockIdx] += safeFinite(sale.grandTotal)
            billsByBlock[blockIdx] += 1
        }

        val maxRevenue = revenueByBlock.maxOrNull() ?: 0.0
        return (0 until 12).map { idx ->
            val startHour = idx * 2
            val rev = round2(revenueByBlock[idx])
            PeakHourBucket(
                blockStartHour = startHour,
                label = formatHourBlock(startHour),
                billCount = billsByBlock[idx],
                revenue = rev,
                isPeak = maxRevenue > 0.0 && abs(rev - maxRevenue) < 0.01
            )
        }
    }

    fun computeCategoryMargins(
        lineRows: List<SaleLineAnalyticsRow>,
        productById: Map<String, ProductEntity>
    ): List<CategoryMarginRow> {
        if (lineRows.isEmpty()) return emptyList()

        data class Accum(var revenue: Double = 0.0, var cost: Double = 0.0, var units: Double = 0.0)

        val map = linkedMapOf<String, Accum>()
        for (row in lineRows) {
            val qty = safeFinite(row.qtyNet)
            if (qty <= 0.0) continue
            val cat = productById[row.productId]?.categoryName?.trim().orEmpty().ifBlank { "Uncategorized" }
            val acc = map.getOrPut(cat) { Accum() }
            acc.revenue += safeFinite(row.lineRevenue)
            acc.cost += safeFinite(row.lineCost)
            acc.units += qty
        }

        val totalRevenue = map.values.sumOf { it.revenue }.coerceAtLeast(0.0)
        return map.entries.map { (cat, acc) ->
            val rev = round2(acc.revenue)
            val cost = round2(acc.cost)
            val profit = round2(rev - cost)
            val marginPct = if (rev > 0.0) round2((profit / rev) * 100.0) else 0.0
            val sharePct = if (totalRevenue > 0.0) round2((rev / totalRevenue) * 100.0) else 0.0
            CategoryMarginRow(
                category = cat,
                revenue = rev,
                cost = cost,
                grossProfit = profit,
                marginPercent = marginPct,
                unitsSold = round2(acc.units),
                sharePercent = sharePct
            )
        }.sortedByDescending { it.revenue }
    }

    fun computeReorderForecast(
        products: List<ProductEntity>,
        last30DaysLineRows: List<SaleLineAnalyticsRow>,
        targetCoverDays: Int = TARGET_STOCK_COVER_DAYS
    ): List<ReorderForecastItem> {
        val safeCoverDays = targetCoverDays.coerceAtLeast(1)
        val soldByProduct = mutableMapOf<String, Double>()
        for (row in last30DaysLineRows) {
            val qty = safeFinite(row.qtyNet)
            if (qty > 0.0) {
                soldByProduct[row.productId] = (soldByProduct[row.productId] ?: 0.0) + qty
            }
        }

        return products.filter { it.status == "ACTIVE" }.mapNotNull { p ->
            val sold30 = round2(soldByProduct[p.id] ?: 0.0)
            val avgDaily = if (sold30 > 0.0) sold30 / VELOCITY_WINDOW_DAYS.toDouble() else 0.0
            val currentStock = safeFinite(p.stockQty)
            val minStock = safeFinite(p.minStock).coerceAtLeast(0.0)
            val daysLeft = when {
                currentStock <= 0.0 -> 0.0
                avgDaily > 0.0 -> round2(currentStock / avgDaily)
                else -> null
            }

            val belowMin = currentStock <= minStock
            val risk = when {
                currentStock <= 0.0 -> ReorderRisk.CRITICAL
                daysLeft != null && daysLeft <= 3.0 -> ReorderRisk.CRITICAL
                (daysLeft != null && daysLeft <= 7.0) || belowMin -> ReorderRisk.SOON
                else -> ReorderRisk.OK
            }

            if (risk == ReorderRisk.OK) return@mapNotNull null

            val targetStock = maxOf(
                minStock * 2.0,
                avgDaily * safeCoverDays.toDouble()
            ).coerceAtLeast(1.0)
            val rawSuggested = (targetStock - currentStock.coerceAtLeast(0.0)).coerceAtLeast(1.0)
            val suggestedQty = ceil(rawSuggested)
            val estCost = round2(suggestedQty * safeFinite(p.purchasePrice).coerceAtLeast(0.0))

            ReorderForecastItem(
                productId = p.id,
                productName = p.name,
                sku = p.sku,
                category = p.categoryName.ifBlank { "General" },
                unit = p.unit.ifBlank { "PCS" },
                currentStock = round2(currentStock),
                soldLast30Days = sold30,
                avgDailySales = round2(avgDaily),
                daysRemaining = daysLeft,
                suggestedOrderQty = suggestedQty,
                estimatedCost = estCost,
                risk = risk
            )
        }.sortedWith(
            compareBy<ReorderForecastItem> { it.risk.ordinal }
                .thenBy { it.daysRemaining ?: 999.0 }
                .thenByDescending { it.soldLast30Days }
        )
    }

    fun computeDeadStock(
        products: List<ProductEntity>,
        last30DaysLineRows: List<SaleLineAnalyticsRow>,
        slowThresholdUnits: Double = 1.0
    ): List<DeadStockItem> {
        val safeThreshold = safeFinite(slowThresholdUnits).coerceAtLeast(0.0)
        val soldByProduct = mutableMapOf<String, Double>()
        for (row in last30DaysLineRows) {
            val qty = safeFinite(row.qtyNet)
            if (qty > 0.0) {
                soldByProduct[row.productId] = (soldByProduct[row.productId] ?: 0.0) + qty
            }
        }

        return products
            .filter { it.status == "ACTIVE" && safeFinite(it.stockQty) > 0.0 }
            .mapNotNull { p ->
                val sold30 = round2(soldByProduct[p.id] ?: 0.0)
                if (sold30 > safeThreshold) return@mapNotNull null
                val stock = safeFinite(p.stockQty)
                val unitCost = safeFinite(p.purchasePrice).coerceAtLeast(0.0)
                val tiedUp = round2(stock * unitCost)
                DeadStockItem(
                    productId = p.id,
                    productName = p.name,
                    sku = p.sku,
                    category = p.categoryName.ifBlank { "General" },
                    unit = p.unit.ifBlank { "PCS" },
                    stockQty = round2(stock),
                    unitCost = round2(unitCost),
                    tiedUpValue = tiedUp,
                    soldLast30Days = sold30
                )
            }
            .sortedByDescending { it.tiedUpValue }
    }

    fun computeReceivablesAging(
        customers: List<CustomerEntity>,
        creditEntriesAsc: List<CreditLedgerEntity>,
        nowMs: Long
    ): Triple<List<ReceivablesAgingBucket>, Double, Int> {
        val customerById = customers.associateBy { it.id }
        val activeCustomerIds = customers.asSequence().filter { it.status == "ACTIVE" }.map { it.id }.toSet()
        val entriesByCustomer = creditEntriesAsc
            .filter { activeCustomerIds.isEmpty() || it.customerId in activeCustomerIds }
            .groupBy { it.customerId }

        var amt0to7 = 0.0
        var cnt0to7 = 0
        var amt8to30 = 0.0
        var cnt8to30 = 0
        var amt31to60 = 0.0
        var cnt31to60 = 0
        var amt60Plus = 0.0
        var cnt60Plus = 0
        var total = 0.0
        var overdueCount = 0

        for ((custId, rawEntries) in entriesByCustomer) {
            val entries = CreditAgeingCalculator.netReversals(rawEntries)
            val balance = round2(entries.sumOf { safeFinite(it.debit) - safeFinite(it.credit) })
            if (balance <= 0.01) continue
            total += balance

            val custDueDays = (customerById[custId]?.defaultDueDays ?: 30).coerceAtLeast(0)
            val totalCredit = entries.sumOf { safeFinite(it.credit) }
            var remainingCredit = totalCredit
            var oldestUnpaidMs = entries.last().createdAtMs
            var isOverdue = false
            for (e in entries) {
                val debit = safeFinite(e.debit)
                if (debit <= 0.0) continue
                if (remainingCredit >= debit) {
                    remainingCredit -= debit
                } else {
                    if (oldestUnpaidMs == entries.last().createdAtMs && e.createdAtMs <= oldestUnpaidMs) {
                        oldestUnpaidMs = e.createdAtMs
                    }
                    val dueMs = if (e.dueDateMs > 0L) e.dueDateMs else e.createdAtMs + custDueDays * DAY_MS
                    if (nowMs > dueMs) {
                        isOverdue = true
                    }
                    break
                }
            }
            val ageDays = ((nowMs - oldestUnpaidMs).coerceAtLeast(0L) / DAY_MS).toInt()
            if (isOverdue || ageDays > maxOf(custDueDays, 30)) {
                overdueCount += 1
            }

            when {
                ageDays <= 7 -> { amt0to7 += balance; cnt0to7 += 1 }
                ageDays <= 30 -> { amt8to30 += balance; cnt8to30 += 1 }
                ageDays <= 60 -> { amt31to60 += balance; cnt31to60 += 1 }
                else -> { amt60Plus += balance; cnt60Plus += 1 }
            }
        }

        val buckets = listOf(
            ReceivablesAgingBucket("0-7d", round2(amt0to7), cnt0to7),
            ReceivablesAgingBucket("8-30d", round2(amt8to30), cnt8to30),
            ReceivablesAgingBucket("31-60d", round2(amt31to60), cnt31to60),
            ReceivablesAgingBucket("60+d", round2(amt60Plus), cnt60Plus)
        )
        return Triple(buckets, round2(total), overdueCount)
    }

    private fun buildSmartAlerts(
        revenueDelta: PeriodDelta,
        reorderForecast: List<ReorderForecastItem>,
        deadStock: List<DeadStockItem>,
        deadStockCapital: Double,
        overdueCount: Int,
        totalReceivables: Double,
        currencySymbol: String,
        includeProfit: Boolean,
        currentNetProfit: Double
    ): List<SmartAlert> {
        val alerts = mutableListOf<SmartAlert>()
        val urgentCount = reorderForecast.count { it.risk == ReorderRisk.CRITICAL }
        if (urgentCount > 0) {
            val topNames = reorderForecast.filter { it.risk == ReorderRisk.CRITICAL }
                .take(2).joinToString(", ") { it.productName }
            alerts += SmartAlert(
                severity = InsightAlertSeverity.CRITICAL,
                title = "$urgentCount item(s) at stockout risk",
                detail = "Urgent restock needed for $topNames${if (urgentCount > 2) " & more" else ""}.",
                actionHint = "Share restock list below"
            )
        }
        if (overdueCount > 0) {
            alerts += SmartAlert(
                severity = InsightAlertSeverity.WARNING,
                title = "$overdueCount aged khata account(s) (30+ days)",
                detail = "Total pending receivables: $currencySymbol${format2(totalReceivables)}.",
                actionHint = "Review in Khata tab"
            )
        }
        if (includeProfit && currentNetProfit < 0.0) {
            alerts += SmartAlert(
                severity = InsightAlertSeverity.CRITICAL,
                title = "Operating expenses exceed gross profit",
                detail = "Net result is -$currencySymbol${format2(abs(currentNetProfit))} for this period."
            )
        }
        if (deadStock.isNotEmpty() && deadStockCapital > 0.0) {
            alerts += SmartAlert(
                severity = InsightAlertSeverity.INFO,
                title = "${deadStock.size} slow/dead stock SKU(s)",
                detail = "$currencySymbol${format2(deadStockCapital)} tied up in items selling <= 1 unit in 30 days.",
                actionHint = "Consider bundle or clearance"
            )
        }
        if (revenueDelta.deltaPercent != null && revenueDelta.deltaPercent <= -15.0) {
            alerts += SmartAlert(
                severity = InsightAlertSeverity.WARNING,
                title = "Revenue dipped ${format1(abs(revenueDelta.deltaPercent))}% vs prior period",
                detail = "Current $currencySymbol${format2(revenueDelta.currentValue)} vs $currencySymbol${format2(revenueDelta.previousValue)}."
            )
        }
        return alerts
    }

    fun buildDailyDigest(
        businessName: String,
        periodLabel: String,
        dateLabel: String,
        currencySymbol: String,
        currentMetrics: PeriodSalesMetrics,
        revenueDelta: PeriodDelta,
        currentExpenses: Double,
        currentNetProfit: Double,
        busiestBlockLabel: String,
        topCategory: CategoryMarginRow?,
        reorderForecast: List<ReorderForecastItem>,
        deadStockCount: Int,
        deadStockCapital: Double,
        overdueCount: Int,
        totalReceivables: Double,
        includeProfit: Boolean
    ): String {
        val sb = StringBuilder()
        sb.appendLine("$businessName — Owner Digest ($periodLabel)")
        sb.appendLine("Date: $dateLabel")
        sb.appendLine()
        val deltaText = revenueDelta.deltaPercent?.let {
            val sign = if (it >= 0.0) "+" else ""
            " (${sign}${format1(it)}% vs prev)"
        }.orEmpty()
        sb.appendLine("Sales: $currencySymbol${format2(currentMetrics.grossSales)}$deltaText")
        sb.appendLine("Bills: ${currentMetrics.billCount} | Avg Bill: $currencySymbol${format2(currentMetrics.averageBill)}")
        if (includeProfit) {
            sb.appendLine("Expenses: $currencySymbol${format2(currentExpenses)}")
            sb.appendLine("Net Profit: $currencySymbol${format2(currentNetProfit)}")
        }
        if (busiestBlockLabel != "No sales yet") {
            sb.appendLine("Peak Hours: $busiestBlockLabel")
        }
        if (topCategory != null) {
            sb.appendLine("Top Category: ${topCategory.category} ($currencySymbol${format2(topCategory.revenue)})")
        }
        val urgent = reorderForecast.count { it.risk == ReorderRisk.CRITICAL }
        val soon = reorderForecast.count { it.risk == ReorderRisk.SOON }
        if (urgent > 0 || soon > 0) {
            sb.appendLine("Restock Alert: $urgent urgent, $soon soon")
        }
        if (deadStockCount > 0) {
            sb.appendLine("Slow Stock: $deadStockCount SKU(s) ($currencySymbol${format2(deadStockCapital)} tied up)")
        }
        if (totalReceivables > 0.01) {
            sb.appendLine("Khata Due: $currencySymbol${format2(totalReceivables)}${if (overdueCount > 0) " ($overdueCount aged 30d+)" else ""}")
        }
        return sb.toString().trim()
    }

    fun formatRestockShareText(
        businessName: String,
        items: List<ReorderForecastItem>,
        currencySymbol: String
    ): String {
        val sb = StringBuilder()
        sb.appendLine("$businessName — Smart Restock List")
        sb.appendLine()
        items.forEachIndexed { idx, item ->
            val daysLabel = when (val d = item.daysRemaining) {
                null -> "Low stock"
                0.0 -> "OUT OF STOCK"
                else -> "${format1(d)}d left"
            }
            sb.appendLine("${idx + 1}. ${item.productName} [${item.sku}]")
            sb.appendLine("   Order: ${formatQty(item.suggestedOrderQty)} ${item.unit} | Stock: ${formatQty(item.currentStock)} ($daysLabel)")
        }
        val totalEst = items.sumOf { it.estimatedCost }
        if (totalEst > 0.0) {
            sb.appendLine()
            sb.appendLine("Est. Purchase Value: $currencySymbol${format2(totalEst)}")
        }
        return sb.toString().trim()
    }

    private fun formatHourBlock(startHour: Int): String {
        val endHour = (startHour + 2) % 24
        return "${to12HourShort(startHour)}-${to12HourShort(endHour)}"
    }

    private fun to12HourShort(hour: Int): String {
        val h = hour % 24
        return when (h) {
            0 -> "12a"
            12 -> "12p"
            in 1..11 -> "${h}a"
            else -> "${h - 12}p"
        }
    }

    private fun format2(value: Double): String = com.example.core.util.NexusFormatters.formatMoneyGrouped("", value)
    private fun format1(value: Double): String = com.example.core.util.NexusFormatters.formatDecimal1(value)
    private fun formatQty(value: Double): String = com.example.core.util.NexusFormatters.formatQty1(value)
}
