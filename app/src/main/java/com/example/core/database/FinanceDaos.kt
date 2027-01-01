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

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE org_id = :orgId AND (:branchId = '' OR branch_id = :branchId) AND incurred_at_ms >= :startMs")
    suspend fun getTotalSince(orgId: String, startMs: Long, branchId: String = ""): Double

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE org_id = :orgId AND (:branchId = '' OR branch_id = :branchId) AND incurred_at_ms >= :startMs AND incurred_at_ms < :endMs")
    suspend fun getTotalBetween(orgId: String, startMs: Long, endMs: Long, branchId: String = ""): Double

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE org_id = :orgId AND branch_id = :branchId AND payment_mode = 'CASH' AND created_at_ms >= :startMs")
    suspend fun getCashExpensesSince(orgId: String, branchId: String, startMs: Long): Double

    @Query("SELECT category, COALESCE(SUM(amount), 0.0) AS total FROM expenses WHERE org_id = :orgId AND (:branchId = '' OR branch_id = :branchId) AND incurred_at_ms >= :startMs GROUP BY category ORDER BY total DESC")
    suspend fun getCategoryTotalsSince(orgId: String, startMs: Long, branchId: String = ""): List<ExpenseCategoryTotal>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(expense: ExpenseEntity)

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(expense: ExpenseEntity): Long

    @Query("SELECT * FROM expenses WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    suspend fun getAllForSync(orgId: String): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE org_id = :orgId AND created_at_ms >= :sinceMs ORDER BY created_at_ms ASC")
    suspend fun getChangedSince(orgId: String, sinceMs: Long): List<ExpenseEntity>

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CashDrawerDao {
    @Query("SELECT * FROM cash_drawer_sessions WHERE org_id = :orgId AND (:branchId = '' OR branch_id = :branchId) ORDER BY opened_at_ms DESC LIMIT 60")
    fun observeSessions(orgId: String, branchId: String = ""): Flow<List<CashDrawerSessionEntity>>

    @Query("SELECT * FROM cash_drawer_sessions WHERE org_id = :orgId AND branch_id = :branchId AND status = 'OPEN' LIMIT 1")
    fun observeOpenSession(orgId: String, branchId: String): Flow<CashDrawerSessionEntity?>

    @Query("SELECT * FROM cash_drawer_sessions WHERE org_id = :orgId AND branch_id = :branchId AND status = 'OPEN' LIMIT 1")
    suspend fun getOpenSession(orgId: String, branchId: String): CashDrawerSessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(session: CashDrawerSessionEntity)

    @Update
    suspend fun update(session: CashDrawerSessionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMovement(movement: CashDrawerMovementEntity)

    @Query("SELECT * FROM cash_drawer_movements WHERE org_id = :orgId AND session_id = :sessionId ORDER BY created_at_ms DESC")
    fun observeMovementsForSession(orgId: String, sessionId: String): Flow<List<CashDrawerMovementEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM cash_drawer_movements WHERE org_id = :orgId AND session_id = :sessionId AND movement_type = :movementType")
    suspend fun sumMovementsByType(orgId: String, sessionId: String, movementType: String): Double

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
        SELECT COALESCE(SUM(
            CASE
                WHEN entry_type IN ('PAYMENT', 'ADVANCE') THEN credit
                WHEN entry_type = 'REVERSAL' AND debit > 0 AND EXISTS (
                    SELECT 1 FROM credit_ledger orig
                    WHERE orig.id = credit_ledger.ref_id
                      AND orig.entry_type IN ('PAYMENT', 'ADVANCE')
                ) THEN -debit
                ELSE 0.0
            END
        ), 0.0)
        FROM credit_ledger
        WHERE org_id = :orgId AND branch_id = :branchId
          AND UPPER(payment_mode) = 'CASH'
          AND created_at_ms >= :sinceMs
    """)
    suspend fun sumCashCreditCollectionsSince(orgId: String, branchId: String, sinceMs: Long): Double

    @Query("""
        SELECT COALESCE(SUM(
            CASE
                WHEN entry_type IN ('PAYMENT', 'ADVANCE') THEN credit
                WHEN entry_type = 'REVERSAL' AND debit > 0 AND EXISTS (
                    SELECT 1 FROM supplier_ledger orig
                    WHERE orig.id = supplier_ledger.ref_id
                      AND orig.entry_type IN ('PAYMENT', 'ADVANCE')
                ) THEN -debit
                ELSE 0.0
            END
        ), 0.0)
        FROM supplier_ledger
        WHERE org_id = :orgId AND branch_id = :branchId
          AND UPPER(payment_mode) = 'CASH'
          AND created_at_ms >= :sinceMs
    """)
    suspend fun sumCashSupplierPaymentsSince(orgId: String, branchId: String, sinceMs: Long): Double

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN grand_total ELSE 0.0 END), 0.0) AS gross_sales,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN tax_total ELSE 0.0 END), 0.0) AS tax_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN cost_total ELSE 0.0 END), 0.0) AS cost_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN discount_total ELSE 0.0 END), 0.0) AS discount_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN 1 ELSE 0 END), 0) AS bill_count
        FROM sales
        WHERE org_id = :orgId AND (:branchId = '' OR branch_id = :branchId)
          AND doc_type = 'INVOICE' AND created_at_ms >= :startMs
    """)
    suspend fun getSalesMetricsSince(orgId: String, startMs: Long, branchId: String = ""): PeriodSalesMetrics

    @Query("""
        SELECT si.product_id, si.product_name,
               COALESCE(SUM(si.qty - si.returned_qty), 0.0) AS qty_sold,
               COALESCE(SUM((si.line_total - si.tax_amount) * CASE WHEN si.qty > 0 THEN (si.qty - si.returned_qty) / si.qty ELSE 0 END), 0.0) AS revenue
        FROM sale_items si
        INNER JOIN sales s ON s.id = si.sale_id
        WHERE s.org_id = :orgId AND (:branchId = '' OR s.branch_id = :branchId)
          AND s.doc_type = 'INVOICE'
          AND s.status IN ('COMPLETED', 'PARTIAL_RETURN')
          AND s.created_at_ms >= :startMs
        GROUP BY si.product_id, si.product_name
        HAVING qty_sold > 0
        ORDER BY revenue DESC
        LIMIT :limit
    """)
    suspend fun getTopProductsSince(orgId: String, startMs: Long, limit: Int = 10, branchId: String = ""): List<TopProductStat>

    @Query("""
        SELECT method, COALESCE(SUM(amount), 0.0) AS total
        FROM sale_payments
        WHERE org_id = :orgId AND (:branchId = '' OR branch_id = :branchId) AND created_at_ms >= :startMs
        GROUP BY method
    """)
    suspend fun getPaymentSplitsSince(orgId: String, startMs: Long, branchId: String = ""): List<PaymentSplitSummary>

    @Query("""
        SELECT UPPER(payment_mode) AS method,
               COALESCE(SUM(
                   CASE
                       WHEN entry_type IN ('PAYMENT', 'ADVANCE') THEN credit
                       WHEN entry_type = 'REVERSAL' AND debit > 0 AND EXISTS (
                           SELECT 1 FROM credit_ledger orig
                           WHERE orig.id = credit_ledger.ref_id
                             AND orig.entry_type IN ('PAYMENT', 'ADVANCE')
                       ) THEN -debit
                       ELSE 0.0
                   END
               ), 0.0) AS total
        FROM credit_ledger
        WHERE org_id = :orgId AND (:branchId = '' OR branch_id = :branchId)
          AND created_at_ms >= :startMs
          AND entry_type IN ('PAYMENT', 'ADVANCE', 'REVERSAL')
          AND UPPER(payment_mode) IN ('CASH', 'UPI', 'CARD', 'BANK')
        GROUP BY UPPER(payment_mode)
    """)
    suspend fun getCreditCollectionsByModeSince(orgId: String, startMs: Long, branchId: String = ""): List<PaymentSplitSummary>

    @Query("""
        SELECT COALESCE(SUM(ABS(qty_delta) * unit_cost), 0.0)
        FROM stock_movements
        WHERE org_id = :orgId AND (:branchId = '' OR branch_id = :branchId)
          AND ref_type IN ('DAMAGE', 'EXPIRED')
          AND qty_delta < 0
          AND created_at_ms >= :startMs
    """)
    suspend fun sumWriteOffLossSince(orgId: String, startMs: Long, branchId: String = ""): Double

    @Query("""
        SELECT * FROM sales
        WHERE org_id = :orgId AND (:branchId = '' OR branch_id = :branchId)
          AND doc_type = 'INVOICE'
          AND status IN ('COMPLETED', 'PARTIAL_RETURN')
          AND created_at_ms >= :startMs
        ORDER BY created_at_ms ASC
    """)
    suspend fun getSalesSinceAsc(orgId: String, startMs: Long, branchId: String = ""): List<SaleEntity>

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN grand_total ELSE 0.0 END), 0.0) AS gross_sales,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN tax_total ELSE 0.0 END), 0.0) AS tax_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN cost_total ELSE 0.0 END), 0.0) AS cost_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN discount_total ELSE 0.0 END), 0.0) AS discount_total,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED', 'PARTIAL_RETURN') THEN 1 ELSE 0 END), 0) AS bill_count
        FROM sales
        WHERE org_id = :orgId AND (:branchId = '' OR branch_id = :branchId)
          AND doc_type = 'INVOICE'
          AND created_at_ms >= :startMs AND created_at_ms < :endMs
    """)
    suspend fun getSalesMetricsBetween(orgId: String, startMs: Long, endMs: Long, branchId: String = ""): PeriodSalesMetrics

    @Query("""
        SELECT si.sale_id,
               si.product_id,
               si.product_name,
               (si.qty - si.returned_qty) AS qty_net,
               ((si.line_total - si.tax_amount) * CASE WHEN si.qty > 0 THEN (si.qty - si.returned_qty) / si.qty ELSE 0 END) AS line_revenue,
               ((si.qty - si.returned_qty) * si.unit_cost_snapshot) AS line_cost,
               s.created_at_ms
        FROM sale_items si
        INNER JOIN sales s ON s.id = si.sale_id
        WHERE s.org_id = :orgId AND (:branchId = '' OR s.branch_id = :branchId)
          AND s.doc_type = 'INVOICE'
          AND s.status IN ('COMPLETED', 'PARTIAL_RETURN')
          AND s.created_at_ms >= :startMs
          AND (si.qty - si.returned_qty) > 0
        ORDER BY s.created_at_ms ASC
    """)
    suspend fun getSalesLineRowsSince(orgId: String, startMs: Long, branchId: String = ""): List<SaleLineAnalyticsRow>
}
