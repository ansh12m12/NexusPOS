package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.FinanceRepository
import com.example.core.data.ReportPeriod
import com.example.core.database.BranchEntity
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SaleEntity
import com.example.core.database.SaleItemEntity
import com.example.core.database.SalePaymentEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6FinanceAndReportsTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var financeRepo: FinanceRepository

    private val orgId = "org_fin"
    private val branchId = "br_fin"
    private val owner = EmployeeEntityProxy("emp_owner", "Owner", "OWNER")
    private val manager = EmployeeEntityProxy("emp_mgr", "Manager", "MANAGER")
    private val cashier = EmployeeEntityProxy("emp_cash", "Cashier", "CASHIER")

    @Before
    fun setup() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.organisationDao().upsert(
            OrganisationEntity(
                id = orgId,
                ownerUid = "local_device_owner",
                businessName = "NexusPOS Store",
                businessType = "GROCERY",
                currencyCode = "INR",
                taxScheme = "GST",
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
        )
        db.branchDao().upsert(
            BranchEntity(
                id = branchId,
                orgId = orgId,
                branchCode = "BR01",
                name = "Main Branch",
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
        )
        financeRepo = FinanceRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun expenseRbacAllowsManagerAndOwnerButRestrictsDeleteToOwner() = runTest {
        // Cashier blocked from recording expenses
        val cashierAttempt = financeRepo.recordExpense(
            orgId = orgId,
            branchId = branchId,
            actor = cashier,
            category = "SUPPLIES",
            title = "Paper bags",
            amount = 120.0,
            paymentMode = "CASH"
        )
        assertTrue(cashierAttempt.isFailure)

        // Manager can record an expense
        val recorded = financeRepo.recordExpense(
            orgId = orgId,
            branchId = branchId,
            actor = manager,
            category = "UTILITIES",
            title = "Electricity bill",
            amount = 450.0,
            paymentMode = "UPI"
        ).getOrThrow()
        assertEquals("UTILITIES", recorded.category)
        assertEquals(450.0, recorded.amount, 0.001)

        // Manager cannot delete an expense (Owner / MANAGE_SETTINGS only)
        assertTrue(financeRepo.deleteExpense(orgId, branchId, manager, recorded.id).isFailure)

        // Owner can delete the expense
        assertTrue(financeRepo.deleteExpense(orgId, branchId, owner, recorded.id).isSuccess)
    }

    @Test
    fun cashDrawerReconciliationComputesExpectedCashAndVariance() = runTest {
        val openAt = System.currentTimeMillis() - 3_600_000L
        val txAt = openAt + 60_000L

        // Cashier blocked from opening cash drawer
        assertTrue(financeRepo.openCashDrawer(orgId, branchId, cashier, 500.0, nowMs = openAt).isFailure)

        // Open drawer with float 500
        val session = financeRepo.openCashDrawer(orgId, branchId, manager, 500.0, "Morning shift", openAt).getOrThrow()
        assertEquals("OPEN", session.status)

        // Second open drawer on same branch blocked
        assertTrue(financeRepo.openCashDrawer(orgId, branchId, owner, 200.0, nowMs = txAt).isFailure)

        // Seed cash sale 200 + cash refund -50
        db.saleDao().insertSale(
            SaleEntity(
                id = "sale_1",
                orgId = orgId,
                branchId = branchId,
                invoiceNo = "BR01-2026-000001",
                status = "PARTIAL_RETURN",
                cashierId = cashier.id,
                cashierName = cashier.displayName,
                subtotal = 200.0,
                taxTotal = 0.0,
                grandTotal = 200.0,
                costTotal = 120.0,
                paidTotal = 200.0,
                createdAtMs = txAt,
                updatedAtMs = txAt
            )
        )
        db.saleDao().insertPayments(
            listOf(
                SalePaymentEntity(
                    id = "pay_1",
                    saleId = "sale_1",
                    orgId = orgId,
                    branchId = branchId,
                    method = "CASH",
                    amount = 200.0,
                    createdAtMs = txAt
                ),
                SalePaymentEntity(
                    id = "pay_2",
                    saleId = "sale_1",
                    orgId = orgId,
                    branchId = branchId,
                    method = "CASH",
                    amount = -50.0,
                    reference = "Return",
                    createdAtMs = txAt + 1000L
                )
            )
        )

        // Seed cash credit collection 100
        db.creditLedgerDao().append(
            CreditLedgerEntity(
                id = "cl_1",
                idempotencyKey = "pay_cl_1",
                orgId = orgId,
                branchId = branchId,
                customerId = "cust_1",
                customerName = "Rohan",
                entryType = "PAYMENT",
                debit = 0.0,
                credit = 100.0,
                paymentMode = "CASH",
                employeeId = manager.id,
                employeeName = manager.displayName,
                createdAtMs = txAt + 2000L
            )
        )

        // Record cash expense 40
        financeRepo.recordExpense(
            orgId = orgId,
            branchId = branchId,
            actor = manager,
            category = "SUPPLIES",
            title = "Tea & snacks",
            amount = 40.0,
            paymentMode = "CASH",
            incurredAtMs = txAt + 3000L
        ).getOrThrow()

        // Non-cash expense should NOT reduce expected cash in drawer
        financeRepo.recordExpense(
            orgId = orgId,
            branchId = branchId,
            actor = manager,
            category = "UTILITIES",
            title = "Internet",
            amount = 999.0,
            paymentMode = "UPI",
            incurredAtMs = txAt + 4000L
        ).getOrThrow()

        // Expected = 500 + 200 - 50 + 100 - 40 = 710
        val live = financeRepo.computeLiveCashSnapshot(session)
        assertEquals(200.0, live.cashSales, 0.001)
        assertEquals(50.0, live.cashRefunds, 0.001)
        assertEquals(100.0, live.cashCollections, 0.001)
        assertEquals(40.0, live.cashExpenses, 0.001)
        assertEquals(710.0, live.expectedCash, 0.001)

        // Close with counted 700 -> variance -10.0 (SHORT)
        val closed = financeRepo.closeCashDrawer(orgId, branchId, manager, 700.0, "Short 10", txAt + 5000L).getOrThrow()
        assertEquals("CLOSED", closed.status)
        assertEquals(710.0, closed.expectedCash, 0.001)
        assertEquals(700.0, closed.countedCash, 0.001)
        assertEquals(-10.0, closed.variance, 0.001)
    }

    @Test
    fun analyticsAndCsvComputeNetProfitTopProductsAndSplits() = runTest {
        val now = System.currentTimeMillis()
        val saleTime = now - 2 * 3_600_000L

        db.saleDao().insertSale(
            SaleEntity(
                id = "sale_a",
                orgId = orgId,
                branchId = branchId,
                invoiceNo = "BR01-2026-000101",
                status = "COMPLETED",
                cashierId = owner.id,
                cashierName = owner.displayName,
                subtotal = 1000.0,
                taxTotal = 180.0,
                grandTotal = 1180.0,
                costTotal = 600.0,
                paidTotal = 1180.0,
                createdAtMs = saleTime,
                updatedAtMs = saleTime
            )
        )
        db.saleDao().insertItems(
            listOf(
                SaleItemEntity(
                    id = "item_a",
                    saleId = "sale_a",
                    productId = "p_rice",
                    productName = "Basmati Rice 5kg",
                    qty = 2.0,
                    unitCostSnapshot = 300.0,
                    unitPriceSnapshot = 500.0,
                    taxAmount = 180.0,
                    lineTotal = 1180.0
                )
            )
        )
        db.saleDao().insertPayments(
            listOf(
                SalePaymentEntity(
                    id = "p_a1",
                    saleId = "sale_a",
                    orgId = orgId,
                    branchId = branchId,
                    method = "UPI",
                    amount = 700.0,
                    createdAtMs = saleTime
                ),
                SalePaymentEntity(
                    id = "p_a2",
                    saleId = "sale_a",
                    orgId = orgId,
                    branchId = branchId,
                    method = "CASH",
                    amount = 480.0,
                    createdAtMs = saleTime
                )
            )
        )

        financeRepo.recordExpense(
            orgId = orgId,
            branchId = branchId,
            actor = owner,
            category = "RENT",
            title = "Shop rent share",
            amount = 150.0,
            paymentMode = "BANK",
            incurredAtMs = saleTime
        ).getOrThrow()

        val snap = financeRepo.loadAnalytics(orgId, ReportPeriod.WEEK, nowMs = now)
        // Gross sales 1180, tax 180, cost 600 => grossProfit = 400; expenses = 150 => netProfit = 250
        assertEquals(1180.0, snap.metrics.grossSales, 0.001)
        assertEquals(400.0, snap.metrics.grossProfit, 0.001)
        assertEquals(150.0, snap.totalExpenses, 0.001)
        assertEquals(250.0, snap.netProfit, 0.001)
        assertEquals(1, snap.topProducts.size)
        assertEquals("Basmati Rice 5kg", snap.topProducts.first().productName)
        assertEquals(2, snap.paymentSplits.size)

        val csv = financeRepo.exportAnalyticsCsv(snap)
        assertTrue(csv.contains("Net Profit,250.0"))
        // Top products report tax-exclusive Net Revenue (1180 - 180 tax = 1000) to match P&L
        assertTrue(csv.contains("Basmati Rice 5kg,2.0,1000.0"))
        assertTrue(csv.contains("RENT,150.0"))
    }
}
