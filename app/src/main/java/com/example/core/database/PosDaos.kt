package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class TodaySalesSummary(
    @ColumnInfo(name = "gross_sales") val grossSales: Double = 0.0,
    @ColumnInfo(name = "tax_total") val taxTotal: Double = 0.0,
    @ColumnInfo(name = "cost_total") val costTotal: Double = 0.0,
    @ColumnInfo(name = "discount_total") val discountTotal: Double = 0.0,
    @ColumnInfo(name = "bill_count") val billCount: Int = 0
) {
    val grossProfit: Double get() = (grossSales - taxTotal) - costTotal
}

data class PaymentSplitSummary(
    val method: String,
    val total: Double
)

data class CashierSalesSummary(
    @ColumnInfo(name = "cashier_id") val cashierId: String,
    @ColumnInfo(name = "cashier_name") val cashierName: String,
    @ColumnInfo(name = "bill_count") val billCount: Int,
    @ColumnInfo(name = "total_sales") val totalSales: Double
)

@Dao
interface SaleDao {
    @Query("SELECT * FROM sales WHERE org_id = :orgId AND doc_type = 'INVOICE' ORDER BY created_at_ms DESC LIMIT :limit")
    fun observeInvoices(orgId: String, limit: Int = 200): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE org_id = :orgId AND doc_type IN ('QUOTATION', 'SALES_ORDER') ORDER BY created_at_ms DESC")
    fun observeQuotesAndOrders(orgId: String): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE org_id = :orgId AND customer_id = :customerId AND doc_type = 'INVOICE' ORDER BY created_at_ms DESC")
    fun observeByCustomer(orgId: String, customerId: String): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE id = :saleId LIMIT 1")
    suspend fun getSaleById(saleId: String): SaleEntity?

    @Query("SELECT * FROM sales WHERE org_id = :orgId AND invoice_no = :invoiceNo LIMIT 1")
    suspend fun getSaleByInvoiceNo(orgId: String, invoiceNo: String): SaleEntity?

    @Query("SELECT * FROM sale_items WHERE sale_id = :saleId ORDER BY id ASC")
    suspend fun getItemsForSale(saleId: String): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items WHERE sale_id IN (:saleIds) ORDER BY sale_id ASC, id ASC")
    suspend fun getItemsForSales(saleIds: List<String>): List<SaleItemEntity>

    @Query("SELECT * FROM sale_payments WHERE sale_id = :saleId ORDER BY created_at_ms ASC")
    suspend fun getPaymentsForSale(saleId: String): List<SalePaymentEntity>

    @Query("SELECT * FROM sale_payments WHERE sale_id IN (:saleIds) ORDER BY sale_id ASC, created_at_ms ASC")
    suspend fun getPaymentsForSales(saleIds: List<String>): List<SalePaymentEntity>

    @Query("""
        SELECT COUNT(*) FROM sales
        WHERE org_id = :orgId AND branch_id = :branchId AND doc_type = :docType
          AND invoice_no LIKE :prefix || '%'
    """)
    suspend fun countDocsWithPrefix(orgId: String, branchId: String, docType: String, prefix: String): Int

    @Query("""
        SELECT invoice_no FROM sales
        WHERE org_id = :orgId AND branch_id = :branchId AND doc_type = :docType
          AND invoice_no LIKE :prefix || '%'
    """)
    suspend fun getDocNumbersWithPrefix(orgId: String, branchId: String, docType: String, prefix: String): List<String>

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
    fun observeTodaySummary(orgId: String, startMs: Long): Flow<TodaySalesSummary>

    @Query("""
        SELECT method, COALESCE(SUM(amount), 0.0) AS total
        FROM sale_payments
        WHERE org_id = :orgId AND created_at_ms >= :startMs
        GROUP BY method
    """)
    fun observeTodayPaymentSplits(orgId: String, startMs: Long): Flow<List<PaymentSplitSummary>>

    @Query("""
        SELECT cashier_id, cashier_name, COUNT(*) AS bill_count, COALESCE(SUM(grand_total), 0.0) AS total_sales
        FROM sales
        WHERE org_id = :orgId AND doc_type = 'INVOICE'
          AND status IN ('COMPLETED', 'PARTIAL_RETURN')
          AND created_at_ms >= :startMs
        GROUP BY cashier_id, cashier_name
        ORDER BY total_sales DESC
    """)
    fun observeTodayCashierSummaries(orgId: String, startMs: Long): Flow<List<CashierSalesSummary>>

    @Query("""
        SELECT si.product_id
        FROM sale_items si
        INNER JOIN sales s ON s.id = si.sale_id
        WHERE s.org_id = :orgId
          AND s.doc_type = 'INVOICE'
          AND s.status IN ('COMPLETED', 'PARTIAL_RETURN')
        GROUP BY si.product_id
        ORDER BY SUM(si.qty) DESC
        LIMIT :limit
    """)
    fun observeRecentTopProductIds(orgId: String, limit: Int = 10): Flow<List<String>>

    @Query("SELECT * FROM sales WHERE org_id = :orgId ORDER BY updated_at_ms ASC")
    suspend fun getAllForSync(orgId: String): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE org_id = :orgId AND updated_at_ms >= :sinceMs ORDER BY updated_at_ms ASC")
    suspend fun getChangedSince(orgId: String, sinceMs: Long): List<SaleEntity>

    @Query("SELECT COUNT(*) FROM sales WHERE org_id = :orgId")
    suspend fun countByOrg(orgId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSale(sale: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSaleFromSync(sale: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<SaleItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItemsFromSync(items: List<SaleItemEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayments(payments: List<SalePaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaymentsFromSync(payments: List<SalePaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: SalePaymentEntity)

    @Query("UPDATE sales SET status = :status, updated_at_ms = :updatedAtMs WHERE id = :saleId")
    suspend fun updateSaleStatus(saleId: String, status: String, updatedAtMs: Long)

    @Query("UPDATE sales SET status = :status, docstatus = :docstatus, updated_at_ms = :updatedAtMs WHERE id = :saleId")
    suspend fun updateSaleLifecycle(saleId: String, status: String, docstatus: Int, updatedAtMs: Long)

    @Query("SELECT * FROM sales WHERE ref_sale_id = :sourceSaleId AND docstatus = 1 ORDER BY created_at_ms DESC")
    suspend fun findSubmittedChildren(sourceSaleId: String): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE amended_from = :originalSaleId ORDER BY created_at_ms DESC LIMIT 1")
    suspend fun findAmendmentOf(originalSaleId: String): SaleEntity?

    @Query("SELECT * FROM sales WHERE org_id = :orgId AND ref_sale_id = :sourceSaleId")
    suspend fun findByRefSaleId(orgId: String, sourceSaleId: String): List<SaleEntity>

    @Query("""
        UPDATE sales
        SET status = :status,
            discount_total = :discountTotal,
            grand_total = :grandTotal,
            tax_total = :taxTotal,
            cost_total = :costTotal,
            paid_total = :paidTotal,
            credit_total = :creditTotal,
            updated_at_ms = :updatedAtMs
        WHERE id = :saleId
    """)
    suspend fun updateSaleAfterReturn(
        saleId: String,
        status: String,
        discountTotal: Double,
        grandTotal: Double,
        taxTotal: Double,
        costTotal: Double,
        paidTotal: Double,
        creditTotal: Double,
        updatedAtMs: Long
    )

    @Query("UPDATE sale_items SET returned_qty = :returnedQty WHERE id = :itemId")
    suspend fun updateItemReturnedQty(itemId: String, returnedQty: Double)
}

@Dao
interface HeldBillDao {
    @Query("SELECT * FROM held_bills WHERE org_id = :orgId ORDER BY created_at_ms DESC")
    fun observeAll(orgId: String): Flow<List<HeldBillEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bill: HeldBillEntity)

    @Query("DELETE FROM held_bills WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE held_bills SET label = :label, notes = :notes, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateMeta(id: String, label: String, notes: String, updatedAtMs: Long)

    @Query("SELECT * FROM held_bills WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): HeldBillEntity?

    @Query("SELECT * FROM held_bills WHERE org_id = :orgId ORDER BY created_at_ms DESC")
    suspend fun getAllForOrg(orgId: String): List<HeldBillEntity>

    @Query("SELECT * FROM held_bills WHERE org_id = :orgId AND updated_at_ms >= :sinceMs ORDER BY updated_at_ms ASC")
    suspend fun getChangedSince(orgId: String, sinceMs: Long): List<HeldBillEntity>

    @Query("DELETE FROM held_bills WHERE org_id = :orgId")
    suspend fun deleteAllForOrg(orgId: String)
}
