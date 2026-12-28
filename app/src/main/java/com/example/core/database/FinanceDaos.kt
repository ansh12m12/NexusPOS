package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class ExpenseCategoryTotal(
    val category: String,
    val total: Double
)

data class TopProductStat(
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "qty_sold") val qtySold: Double,
    val revenue: Double
)

data class PeriodSalesMetrics(
    @ColumnInfo(name = "gross_sales") val grossSales: Double = 0.0,
    @ColumnInfo(name = "tax_total") val taxTotal: Double = 0.0,
    @ColumnInfo(name = "cost_total") val costTotal: Double = 0.0,
    @ColumnInfo(name = "discount_total") val discountTotal: Double = 0.0,
    @ColumnInfo(name = "bill_count") val billCount: Int = 0
) {
    val grossProfit: Double get() = (grossSales - taxTotal) - costTotal
    val averageBill: Double get() = if (billCount > 0) grossSales / billCount else 0.0
}

data class SaleLineAnalyticsRow(
    @ColumnInfo(name = "sale_id") val saleId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "qty_net") val qtyNet: Double,
    @ColumnInfo(name = "line_revenue") val lineRevenue: Double,
    @ColumnInfo(name = "line_cost") val lineCost: Double,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE org_id = :orgId ORDER BY incurred_at_ms DESC LIMIT :limit")
    fun observeAll(orgId: String, limit: Int = 300): Flow<List<ExpenseEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE org_id = :orgId AND incurred_at_ms >= :startMs")
    fun observeTotalSince(orgId: String, startMs: Long): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE org_id = :orgId AND incurred_at_ms >= :startMs")
    suspend fun getTotalSince(orgId: String, startMs: Long): Double

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE org_id = :orgId AND incurred_at_ms >= :startMs AND incurred_at_ms < :endMs")
    suspend fun getTotalBetween(orgId: String, startMs: Long, endMs: Long): Double

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE org_id = :orgId AND branch_id = :branchId AND payment_mode = 'CASH' AND incurred_at_ms >= :startMs")
    suspend fun getCashExpensesSince(orgId: String, branchId: String, startMs: Long): Double

    @Query("SELECT category, COALESCE(SUM(amount), 0.0) AS total FROM expenses WHERE org_id = :orgId AND incurred_at_ms >= :startMs GROUP BY category ORDER BY total DESC")
    suspend fun getCategoryTotalsSince(orgId: String, startMs: Long): List<ExpenseCategoryTotal>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(expense: ExpenseEntity): Long

    @Query("SELECT * FROM expenses WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    suspend fun getAllForSync(orgId: String): List<ExpenseEntity>

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CashDrawerDao {
    @Query("SELECT * FROM cash_drawer_sessions WHERE org_id = :orgId ORDER BY opened_at_ms DESC LIMIT 60")
    fun observeSessions(orgId: String): Flow<List<CashDrawerSessionEntity>>

    @Query("SELECT * FROM cash_drawer_sessions WHERE org_id = :orgId AND branch_id = :branchId AND status = 'OPEN' LIMIT 1")
    fun observeOpenSession(orgId: String, branchId: String): Flow<CashDrawerSessionEntity?>

    @Query("SELECT * FROM cash_drawer_sessions WHERE org_id = :orgId AND branch_id = :branchId AND status = 'OPEN' LIMIT 1")
    suspend fun getOpenSession(orgId: String, branchId: String): CashDrawerSessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(session: CashDrawerSessionEntity)

    @Update
    suspend fun update(session: CashDrawerSessionEntity)

    @Query("""
        SELECT COALESCE(SUM(amount), 0.0) FROM sale_payments
        WHERE org_id = :orgId AND branch_id = :branchId AND method = 'CASH' AND amount > 0 AND created_at_ms >= :sinceMs
    """)
    suspend fun sumCashSalesSince(orgId: String, branchId: String, sinceMs: Long): Double

    @Query("""
        SELECT COALESCE(SUM(-amount), 0.0) FROM sale_payments
        WHERE org_id = :orgId AND branch_id = :branchId AND method = 'CASH' AND amount < 0 AND created_at_ms >= :sinceMs
    """)
    suspend fun sumCashRefundsSince(orgId: String, branchId: String, sinceMs: Long): Double

    @Query("""
        SELECT COALESCE(SUM(credit), 0.0) FROM credit_ledger
        WHERE org_id = :orgId AND branch_id = :branchId
          AND entry_type IN ('PAYMENT', 'ADVANCE')
          AND payment_mode = 'CASH'
          AND created_at_ms >= :sinceMs
    """)
    suspend fun sumCashCreditCollectionsSince(orgId: String, branchId: String, sinceMs: Long): Double

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN grand_total ELSE 0.0 END), 0.0) AS gross_sales,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN tax_total ELSE 0.0 END), 0.0) AS tax_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN cost_total ELSE 0.0 END), 0.0) AS cost_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN discount_total ELSE 0.0 END), 0.0) AS discount_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN 1 ELSE 0 END), 0) AS bill_count
        FROM sales
        WHERE org_id = :orgId AND doc_type = 'INVOICE' AND created_at_ms >= :startMs
    """)
    suspend fun getSalesMetricsSince(orgId: String, startMs: Long): PeriodSalesMetrics

    @Query("""
        SELECT si.product_id, si.product_name,
               COALESCE(SUM(si.qty - si.returned_qty), 0.0) AS qty_sold,
               COALESCE(SUM(si.line_total * CASE WHEN si.qty > 0 THEN (si.qty - si.returned_qty) / si.qty ELSE 0 END), 0.0) AS revenue
        FROM sale_items si
        INNER JOIN sales s ON s.id = si.sale_id
        WHERE s.org_id = :orgId AND s.doc_type = 'INVOICE'
          AND s.status IN ('COMPLETED', 'PARTIAL_RETURN')
          AND s.created_at_ms >= :startMs
        GROUP BY si.product_id, si.product_name
        HAVING qty_sold > 0
        ORDER BY revenue DESC
        LIMIT :limit
    """)
    suspend fun getTopProductsSince(orgId: String, startMs: Long, limit: Int = 10): List<TopProductStat>

    @Query("""
        SELECT method, COALESCE(SUM(amount), 0.0) AS total
        FROM sale_payments
        WHERE org_id = :orgId AND created_at_ms >= :startMs
        GROUP BY method
    """)
    suspend fun getPaymentSplitsSince(orgId: String, startMs: Long): List<PaymentSplitSummary>

    @Query("""
        SELECT * FROM sales
        WHERE org_id = :orgId AND doc_type = 'INVOICE'
          AND status IN ('COMPLETED', 'PARTIAL_RETURN')
          AND created_at_ms >= :startMs
        ORDER BY created_at_ms ASC
    """)
    suspend fun getSalesSinceAsc(orgId: String, startMs: Long): List<SaleEntity>

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN grand_total ELSE 0.0 END), 0.0) AS gross_sales,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN tax_total ELSE 0.0 END), 0.0) AS tax_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN cost_total ELSE 0.0 END), 0.0) AS cost_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN discount_total ELSE 0.0 END), 0.0) AS discount_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN 1 ELSE 0 END), 0) AS bill_count
        FROM sales
        WHERE org_id = :orgId AND doc_type = 'INVOICE'
          AND created_at_ms >= :startMs AND created_at_ms < :endMs
    """)
    suspend fun getSalesMetricsBetween(orgId: String, startMs: Long, endMs: Long): PeriodSalesMetrics

    @Query("""
        SELECT si.sale_id,
               si.product_id,
               si.product_name,
               (si.qty - si.returned_qty) AS qty_net,
               (si.line_total * CASE WHEN si.qty > 0 THEN (si.qty - si.returned_qty) / si.qty ELSE 0 END) AS line_revenue,
               ((si.qty - si.returned_qty) * si.unit_cost_snapshot) AS line_cost,
               s.created_at_ms
        FROM sale_items si
        INNER JOIN sales s ON s.id = si.sale_id
        WHERE s.org_id = :orgId AND s.doc_type = 'INVOICE'
          AND s.status IN ('COMPLETED', 'PARTIAL_RETURN')
          AND s.created_at_ms >= :startMs
          AND (si.qty - si.returned_qty) > 0
        ORDER BY s.created_at_ms ASC
    """)
    suspend fun getSalesLineRowsSince(orgId: String, startMs: Long): List<SaleLineAnalyticsRow>
}
