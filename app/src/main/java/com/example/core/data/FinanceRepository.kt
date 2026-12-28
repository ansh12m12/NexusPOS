package com.example.core.data

import androidx.room.withTransaction
import com.example.core.database.AuditLogEntity
import com.example.core.database.CashDrawerSessionEntity
import com.example.core.database.ExpenseCategoryTotal
import com.example.core.database.ExpenseEntity
import com.example.core.database.PaymentSplitSummary
import com.example.core.database.PeriodSalesMetrics
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.TopProductStat
import com.example.core.domain.ValidationGuards
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import com.example.core.util.NexusFormatters
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ReportPeriod(val label: String, val shortLabel: String) {
    TODAY("Today", "Today"),
    WEEK("Last 7 Days", "7D"),
    MONTH("Last 30 Days", "30D"),
    YEAR("Last 12 Months", "1Y");

    fun startTimestampMs(nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return when (this) {
            TODAY -> cal.timeInMillis
            WEEK -> cal.apply { add(Calendar.DAY_OF_YEAR, -6) }.timeInMillis
            MONTH -> cal.apply { add(Calendar.DAY_OF_YEAR, -29) }.timeInMillis
            YEAR -> cal.apply { add(Calendar.DAY_OF_YEAR, -364) }.timeInMillis
        }
    }
}

data class TrendBucket(
    val label: String,
    val amount: Double
)

data class LiveCashSnapshot(
    val openingFloat: Double,
    val cashSales: Double,
    val cashRefunds: Double,
    val cashCollections: Double,
    val cashExpenses: Double
) {
    val expectedCash: Double
        get() = round2(openingFloat + cashSales - cashRefunds + cashCollections - cashExpenses)
}

data class AnalyticsSnapshot(
    val period: ReportPeriod,
    val metrics: PeriodSalesMetrics,
    val totalExpenses: Double,
    val expenseCategories: List<ExpenseCategoryTotal>,
    val paymentSplits: List<PaymentSplitSummary>,
    val topProducts: List<TopProductStat>,
    val trend: List<TrendBucket>
) {
    val netProfit: Double get() = round2(metrics.grossProfit - totalExpenses)
}

class FinanceRepository(private val db: RetailCoreDatabase) {

    fun observeExpenses(orgId: String): Flow<List<ExpenseEntity>> =
        db.expenseDao().observeAll(orgId)

    fun observeTodayExpensesTotal(orgId: String): Flow<Double> =
        db.expenseDao().observeTotalSince(orgId, PosRepository.startOfTodayMs())

    fun observeDrawerSessions(orgId: String): Flow<List<CashDrawerSessionEntity>> =
        db.cashDrawerDao().observeSessions(orgId)

    fun observeOpenDrawer(orgId: String, branchId: String): Flow<CashDrawerSessionEntity?> =
        db.cashDrawerDao().observeOpenSession(orgId, branchId)

    suspend fun recordExpense(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        category: String,
        title: String,
        amount: Double,
        paymentMode: String,
        vendorName: String = "",
        referenceNo: String = "",
        note: String = "",
        incurredAtMs: Long = System.currentTimeMillis()
    ): Result<ExpenseEntity> = runGuarded {
        requirePermission(actor.role, Permission.CASH_RECONCILIATION)
        val cleanTitle = title.trim()
        require(cleanTitle.length >= 2) { "Enter a short expense title." }
        ValidationGuards.requireFinitePositive(amount, "Expense amount")
        val now = System.currentTimeMillis()
        val entity = ExpenseEntity(
            id = "exp_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            orgId = orgId,
            branchId = branchId,
            category = category.uppercase(),
            title = cleanTitle,
            amount = round2(amount),
            paymentMode = paymentMode.uppercase(),
            vendorName = vendorName.trim(),
            referenceNo = referenceNo.trim(),
            note = note.trim(),
            employeeId = actor.id,
            employeeName = actor.displayName,
            incurredAtMs = incurredAtMs,
            createdAtMs = now
        )
        db.withTransaction {
            db.expenseDao().insert(entity)
            appendAudit(
                orgId, branchId, actor, "EXPENSE_RECORDED", "EXPENSE", entity.id,
                "${entity.category}: ${entity.title} (${entity.amount} via ${entity.paymentMode})", now
            )
        }
        entity
    }

    suspend fun deleteExpense(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        expenseId: String
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.MANAGE_SETTINGS)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = db.expenseDao().getById(expenseId) ?: error("Expense not found.")
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Expense")
            db.expenseDao().deleteById(expenseId)
            appendAudit(
                orgId, branchId, actor, "EXPENSE_DELETED", "EXPENSE", expenseId,
                "Removed ${existing.category}: ${existing.title} (${existing.amount})", now
            )
        }
    }

    suspend fun openCashDrawer(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        openingFloat: Double,
        notes: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): Result<CashDrawerSessionEntity> = runGuarded {
        requirePermission(actor.role, Permission.CASH_RECONCILIATION)
        ValidationGuards.requireFiniteNonNegative(openingFloat, "Opening float")
        db.withTransaction {
            check(db.cashDrawerDao().getOpenSession(orgId, branchId) == null) {
                "A cash drawer session is already open on this branch."
            }
            val session = CashDrawerSessionEntity(
                id = "cdr_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = orgId,
                branchId = branchId,
                status = "OPEN",
                openingFloat = round2(openingFloat),
                expectedCash = round2(openingFloat),
                openedBy = actor.displayName,
                notes = notes.trim(),
                openedAtMs = nowMs
            )
            db.cashDrawerDao().insert(session)
            appendAudit(orgId, branchId, actor, "DRAWER_OPENED", "CASH_DRAWER", session.id, "Opened float ${session.openingFloat}", nowMs)
            session
        }
    }

    suspend fun computeLiveCashSnapshot(session: CashDrawerSessionEntity): LiveCashSnapshot {
        val sales = db.cashDrawerDao().sumCashSalesSince(session.orgId, session.branchId, session.openedAtMs)
        val refunds = db.cashDrawerDao().sumCashRefundsSince(session.orgId, session.branchId, session.openedAtMs)
        val collections = db.cashDrawerDao().sumCashCreditCollectionsSince(session.orgId, session.branchId, session.openedAtMs)
        val expenses = db.expenseDao().getCashExpensesSince(session.orgId, session.branchId, session.openedAtMs)
        return LiveCashSnapshot(
            openingFloat = session.openingFloat,
            cashSales = round2(sales),
            cashRefunds = round2(refunds),
            cashCollections = round2(collections),
            cashExpenses = round2(expenses)
        )
    }

    suspend fun closeCashDrawer(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        countedCash: Double,
        notes: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): Result<CashDrawerSessionEntity> = runGuarded {
        requirePermission(actor.role, Permission.CASH_RECONCILIATION)
        ValidationGuards.requireFiniteNonNegative(countedCash, "Counted cash")
        db.withTransaction {
            val open = db.cashDrawerDao().getOpenSession(orgId, branchId)
                ?: error("No open cash drawer session found.")
            val snap = computeLiveCashSnapshot(open)
            val expected = snap.expectedCash
            val variance = round2(countedCash - expected)
            val closed = open.copy(
                status = "CLOSED",
                cashSales = snap.cashSales,
                cashRefunds = snap.cashRefunds,
                cashCollections = snap.cashCollections,
                cashExpenses = snap.cashExpenses,
                expectedCash = expected,
                countedCash = round2(countedCash),
                variance = variance,
                closedBy = actor.displayName,
                notes = listOf(open.notes, notes.trim()).filter { it.isNotBlank() }.joinToString(" | "),
                closedAtMs = nowMs
            )
            db.cashDrawerDao().update(closed)
            appendAudit(
                orgId, branchId, actor, "DRAWER_CLOSED", "CASH_DRAWER", closed.id,
                "Expected $expected, Counted ${closed.countedCash}, Variance $variance", nowMs
            )
            closed
        }
    }

    suspend fun loadAnalytics(orgId: String, period: ReportPeriod, nowMs: Long = System.currentTimeMillis()): AnalyticsSnapshot {
        val startMs = period.startTimestampMs(nowMs)
        val metrics = db.cashDrawerDao().getSalesMetricsSince(orgId, startMs)
        val totalExpenses = round2(db.expenseDao().getTotalSince(orgId, startMs))
        val expCats = db.expenseDao().getCategoryTotalsSince(orgId, startMs)
        val splits = db.cashDrawerDao().getPaymentSplitsSince(orgId, startMs)
        val topProducts = db.cashDrawerDao().getTopProductsSince(orgId, startMs, 10)
        val salesAsc = db.cashDrawerDao().getSalesSinceAsc(orgId, startMs)

        val buckets = linkedMapOf<String, Double>()
        for (s in salesAsc) {
            val key = when (period) {
                ReportPeriod.TODAY -> NexusFormatters.formatHourBucket(s.createdAtMs)
                ReportPeriod.WEEK -> NexusFormatters.formatDayOfWeek(s.createdAtMs)
                ReportPeriod.MONTH -> NexusFormatters.formatDayMonthUs(s.createdAtMs)
                ReportPeriod.YEAR -> NexusFormatters.formatMonthShort(s.createdAtMs)
            }
            buckets[key] = round2((buckets[key] ?: 0.0) + s.grandTotal)
        }
        val trend = buckets.entries.map { TrendBucket(it.key, it.value) }

        return AnalyticsSnapshot(
            period = period,
            metrics = metrics,
            totalExpenses = totalExpenses,
            expenseCategories = expCats,
            paymentSplits = splits,
            topProducts = topProducts,
            trend = trend
        )
    }

    suspend fun loadInsights(
        orgId: String,
        businessName: String,
        period: ReportPeriod,
        currencySymbol: String,
        includeProfit: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): BusinessInsightsSnapshot {
        val windowStartMs = period.startTimestampMs(nowMs)
        val durationMs = (nowMs - windowStartMs).coerceAtLeast(BusinessIntelligenceEngine.DAY_MS)
        val prevStartMs = windowStartMs - durationMs
        val last30StartMs = nowMs - (BusinessIntelligenceEngine.VELOCITY_WINDOW_DAYS * BusinessIntelligenceEngine.DAY_MS)

        val currentMetrics = db.cashDrawerDao().getSalesMetricsSince(orgId, windowStartMs)
        val previousMetrics = db.cashDrawerDao().getSalesMetricsBetween(orgId, prevStartMs, windowStartMs)
        val currentExpenses = round2(db.expenseDao().getTotalSince(orgId, windowStartMs))
        val previousExpenses = round2(db.expenseDao().getTotalBetween(orgId, prevStartMs, windowStartMs))
        val periodSales = db.cashDrawerDao().getSalesSinceAsc(orgId, windowStartMs)
        val periodLineRows = db.cashDrawerDao().getSalesLineRowsSince(orgId, windowStartMs)
        val last30LineRows = if (last30StartMs >= windowStartMs) {
            periodLineRows
        } else {
            db.cashDrawerDao().getSalesLineRowsSince(orgId, last30StartMs)
        }
        val products = db.productDao().getAllActive(orgId)
        val customers = db.customerDao().getAllActive(orgId)
        val creditEntries = db.creditLedgerDao().getAllAsc(orgId)

        return BusinessIntelligenceEngine.compute(
            businessName = businessName,
            period = period,
            currencySymbol = currencySymbol,
            nowMs = nowMs,
            currentMetrics = currentMetrics,
            previousMetrics = previousMetrics,
            currentExpenses = currentExpenses,
            previousExpenses = previousExpenses,
            periodSales = periodSales,
            periodLineRows = periodLineRows,
            last30DaysLineRows = last30LineRows,
            products = products,
            customers = customers,
            creditEntriesAsc = creditEntries,
            includeProfit = includeProfit
        )
    }

    fun exportAnalyticsCsv(snap: AnalyticsSnapshot): String {
        val sb = StringBuilder()
        sb.appendLine("Period,${snap.period.label}")
        sb.appendLine("Gross Sales,${round2(snap.metrics.grossSales)}")
        sb.appendLine("Tax Total,${round2(snap.metrics.taxTotal)}")
        sb.appendLine("Cost of Goods,${round2(snap.metrics.costTotal)}")
        sb.appendLine("Gross Profit,${round2(snap.metrics.grossProfit)}")
        sb.appendLine("Expenses,${round2(snap.totalExpenses)}")
        sb.appendLine("Net Profit,${snap.netProfit}")
        sb.appendLine("Bill Count,${snap.metrics.billCount}")
        sb.appendLine()
        sb.appendLine("Payment Method,Amount")
        snap.paymentSplits.forEach { sb.appendLine("${csvEsc(it.method)},${round2(it.total)}") }
        sb.appendLine()
        sb.appendLine("Top Product,Qty Sold,Revenue")
        snap.topProducts.forEach {
            sb.appendLine("${csvEsc(it.productName)},${round2(it.qtySold)},${round2(it.revenue)}")
        }
        sb.appendLine()
        sb.appendLine("Expense Category,Amount")
        snap.expenseCategories.forEach { sb.appendLine("${csvEsc(it.category)},${round2(it.total)}") }
        return sb.toString()
    }

    private fun csvEsc(raw: String): String =
        if (raw.contains(',') || raw.contains('"') || raw.contains('\n')) "\"${raw.replace("\"", "\"\"")}\"" else raw

    private suspend fun appendAudit(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        action: String,
        entityType: String,
        entityId: String,
        details: String,
        now: Long
    ) {
        db.auditLogDao().append(
            AuditLogEntity(
                id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                idempotencyKey = ValidationGuards.uniqueAuditKey(action, entityId, now),
                orgId = orgId,
                branchId = branchId,
                employeeId = actor.id,
                employeeName = actor.displayName,
                action = action,
                entityType = entityType,
                entityId = entityId,
                details = details,
                syncState = "LOCAL",
                createdAtMs = now
            )
        )
    }

    private fun requirePermission(roleRaw: String, perm: Permission) {
        val role = EmployeeRole.fromRaw(roleRaw)
        check(RbacPolicy.hasPermission(role, perm)) {
            "Role ${role.label} does not have permission for this action."
        }
    }

    private suspend fun <T> runGuarded(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
