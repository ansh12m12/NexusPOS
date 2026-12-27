package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.CreditAgeingCalculator
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.EmployeeEntityProxy
import com.example.core.database.RetailCoreDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3CustomerCreditTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var repo: CustomerRepository

    private val orgId = "org_test_p3"
    private val branchId = "br_main"
    private val owner = EmployeeEntityProxy("emp_owner", "Owner", "OWNER")
    private val manager = EmployeeEntityProxy("emp_mgr", "Manager", "MANAGER")
    private val cashier = EmployeeEntityProxy("emp_cashier", "Cashier", "CASHIER")
    private val inventory = EmployeeEntityProxy("emp_inv", "Inventory", "INVENTORY")

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = CustomerRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun scenario2CreditSalePartialPaymentReversalAndStatementBalanceReconcile() = runTest {
        val customer = repo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(
                name = "Priya Sharma",
                phone = "9876543210",
                segment = "VIP",
                creditLimit = 2000.0,
                defaultDueDays = 15,
                openingBalance = 500.0
            )
        ).getOrThrow()

        assertEquals(500.0, repo.getCustomerBalance(orgId, customer.id), 0.001)

        // Credit sale within limit: 500 + 1000 = 1500
        val afterSale = repo.recordCreditSale(
            orgId, branchId, cashier, customer.id, 1000.0, "INV-001"
        ).getOrThrow()
        assertEquals(1500.0, afterSale, 0.001)

        // Exceeding credit limit blocked for Cashier even with override flag
        val blocked = repo.recordCreditSale(
            orgId, branchId, cashier, customer.id, 700.0, "INV-002", allowLimitOverride = true
        )
        assertTrue(blocked.isFailure)

        // Manager CAN override credit limit: 1500 + 700 = 2200
        val overridden = repo.recordCreditSale(
            orgId, branchId, manager, customer.id, 700.0, "INV-002", allowLimitOverride = true
        ).getOrThrow()
        assertEquals(2200.0, overridden, 0.001)

        // Partial payment by Cashier: 2200 - 900 = 1300
        val afterPay = repo.recordPayment(
            orgId, branchId, cashier, customer.id, 900.0, "UPI", isAdvance = false, note = "UTR99"
        ).getOrThrow()
        assertEquals(1300.0, afterPay, 0.001)

        // Strict append-only reversal of the payment restores 2200 without deleting any row
        val entriesBefore = repo.getCustomerLedgerAsc(orgId, customer.id)
        val paymentRow = entriesBefore.first { it.entryType == "PAYMENT" }
        val afterRev = repo.reverseLedgerEntry(orgId, branchId, owner, paymentRow.id, "Bounced UPI ref").getOrThrow()
        assertEquals(2200.0, afterRev, 0.001)

        val entriesAfter = repo.getCustomerLedgerAsc(orgId, customer.id)
        assertEquals(entriesBefore.size + 1, entriesAfter.size)
        assertEquals(2200.0, entriesAfter.sumOf { it.debit - it.credit }, 0.001)
    }

    @Test
    fun fifoAgeingBucketsAndOverdueMatchExactOpenBalance() = runTest {
        val day = 86_400_000L
        val now = 1_800_000_000_000L
        val customer = repo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Ramesh Kirana", creditLimit = 10000.0, defaultDueDays = 10)
        ).getOrThrow()

        // 100 days old debit: 1000 (due 90 days ago)
        repo.recordCreditSale(orgId, branchId, owner, customer.id, 1000.0, "INV-A", dueDaysOverride = 10, createdAtMs = now - 100 * day).getOrThrow()
        // 45 days old debit: 600 (due 35 days ago)
        repo.recordCreditSale(orgId, branchId, owner, customer.id, 600.0, "INV-B", dueDaysOverride = 10, createdAtMs = now - 45 * day).getOrThrow()
        // 10 days old debit: 400 (due in 5 days -> NOT overdue)
        repo.recordCreditSale(orgId, branchId, owner, customer.id, 400.0, "INV-C", dueDaysOverride = 15, createdAtMs = now - 10 * day).getOrThrow()
        // Payment of 1200 settles oldest 1000 + 200 of INV-B
        repo.recordPayment(orgId, branchId, owner, customer.id, 1200.0, "CASH", createdAtMs = now - 2 * day).getOrThrow()

        val entries = repo.getCustomerLedgerAsc(orgId, customer.id)
        val buckets = CreditAgeingCalculator.compute(entries, now)

        assertEquals(0.0, buckets.days90Plus, 0.001)
        assertEquals(400.0, buckets.days31To60, 0.001)
        assertEquals(400.0, buckets.days0To30, 0.001)
        assertEquals(400.0, buckets.overdueTotal, 0.001) // only INV-B remainder is overdue
        assertEquals(800.0, buckets.totalOutstanding, 0.001)
    }

    @Test
    fun rbacArchiveGuardAndCsvRoundTripWorkCorrectly() = runTest {
        // Inventory staff cannot manage customer credit
        assertTrue(repo.saveCustomer(orgId, branchId, inventory, CustomerInput(name = "Blocked")).isFailure)

        val c = repo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Patel, Stores", phone = "9988776655", openingBalance = 200.0)
        ).getOrThrow()

        // Cannot archive with unsettled balance
        assertTrue(repo.archiveCustomer(orgId, branchId, owner, c).isFailure)

        // Settle then archive succeeds
        repo.recordPayment(orgId, branchId, cashier, c.id, 200.0, "CASH").getOrThrow()
        val c2 = repo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Mehta Trading", phone = "9123456789")
        ).getOrThrow()
        assertTrue(repo.archiveCustomer(orgId, branchId, owner, c).isSuccess)

        val csv = repo.exportCustomersCsv(orgId)
        assertTrue(csv.contains("Mehta Trading"))
        assertEquals(0, repo.importCustomersCsv(orgId, branchId, owner, csv).getOrThrow())

        val newCsv = """
            name,customerCode,phone,email,segment,creditLimit,discountPercent,dueDays,gstin,address
            "Desai, Mart",,9000011111,d@example.com,WHOLESALE,5000,2.5,30,24BBB,"Main Rd"
        """.trimIndent()
        assertEquals(1, repo.importCustomersCsv(orgId, branchId, owner, newCsv).getOrThrow())
        val desai = repo.findByCodeOrPhone(orgId, "9000011111")
        assertNotNull(desai)
        assertEquals("Desai, Mart", desai!!.name)
        assertEquals(5000.0, desai.creditLimit, 0.001)

        // Reminder queue stays honest (QUEUED)
        val rem = repo.queueReminder(orgId, c2, 100.0, "Reminder text").getOrThrow()
        assertEquals("QUEUED", rem.status)
        assertEquals(1, repo.observeReminders(orgId).first().size)
    }
}
