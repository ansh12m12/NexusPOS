package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.cloud.CloudSyncBackend
import com.example.core.cloud.CustomerSyncResolver
import com.example.core.cloud.MultiDeviceSyncEngine
import com.example.core.cloud.RemoteExpenseRecord
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.datastore.AppPreferences
import com.example.core.domain.DomainEventBus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomerFinanceSyncTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var prefs: AppPreferences
    private lateinit var eventBus: DomainEventBus
    private lateinit var fakeCloud: FakeCustomerFinanceCloud
    private lateinit var engine: MultiDeviceSyncEngine

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = AppPreferences(context)
        eventBus = DomainEventBus()
        fakeCloud = FakeCustomerFinanceCloud()
        engine = MultiDeviceSyncEngine(db, fakeCloud, prefs, eventBus)
    }

    @After
    fun tearDown() {
        engine.stop()
        db.close()
    }

    @Test
    fun customerMerge_latestUpdatedAtWinsAndPreservesLocalPhoto() {
        val local = sampleCustomer("c_1", name = "Old Name", limit = 1000.0, updatedAtMs = 2000L)
            .copy(photoPath = "/local/avatar.jpg")
        val newerRemote = sampleCustomer("c_1", name = "Priya Updated", limit = 5000.0, updatedAtMs = 3000L)
            .copy(photoPath = "")
        val olderRemote = sampleCustomer("c_1", name = "Stale Name", limit = 500.0, updatedAtMs = 1000L)

        val mergedNew = CustomerSyncResolver.mergeCustomer(local, newerRemote)
        assertEquals("Priya Updated", mergedNew.name)
        assertEquals(5000.0, mergedNew.creditLimit, 0.0001)
        assertEquals("/local/avatar.jpg", mergedNew.photoPath)

        val mergedOld = CustomerSyncResolver.mergeCustomer(local, olderRemote)
        assertEquals("Old Name", mergedOld.name)
        assertEquals(1000.0, mergedOld.creditLimit, 0.0001)
    }

    @Test
    fun khataLedgerSync_deduplicatesAndComputesExactBalance() = runBlocking {
        val creditSale = sampleLedger("l_1", "key_sale_1", debit = 450.0, credit = 0.0, createdAtMs = 100L)
        val partialPay = sampleLedger("l_2", "key_pay_1", debit = 0.0, credit = 200.0, createdAtMs = 200L)
        val dupCreditSale = sampleLedger("l_1_dup", "key_sale_1", debit = 450.0, credit = 0.0, createdAtMs = 250L)

        engine.applyRemoteCreditLedger("org_1", listOf(creditSale, partialPay, dupCreditSale))
        assertEquals(2, db.creditLedgerDao().getAllForSync("org_1").size)
        assertEquals(250.0, db.creditLedgerDao().getCustomerBalance("org_1", "c_1"), 0.0001)

        // Re-delivering batch stays idempotent
        engine.applyRemoteCreditLedger("org_1", listOf(creditSale, partialPay))
        assertEquals(250.0, db.creditLedgerDao().getCustomerBalance("org_1", "c_1"), 0.0001)
    }

    @Test
    fun expenseSync_propagatesOwnerSoftDeleteWithoutWipingUnsyncedLocalExpenses() = runBlocking {
        val localUnsynced = sampleExpense("exp_local", "Sugar Bags", 320.0)
        val sharedExpense = sampleExpense("exp_shared", "Milk Crates", 640.0)
        db.expenseDao().insertIgnore(localUnsynced)
        db.expenseDao().insertIgnore(sharedExpense)

        // Remote marks exp_shared as soft-deleted and introduces exp_remote
        val remoteNew = sampleExpense("exp_remote", "Coffee Cups", 180.0)
        engine.applyRemoteExpenses(
            "org_1",
            listOf(
                RemoteExpenseRecord(sharedExpense, deleted = true),
                RemoteExpenseRecord(remoteNew, deleted = false)
            )
        )

        assertNull(db.expenseDao().getById("exp_shared"))
        assertEquals("Sugar Bags", db.expenseDao().getById("exp_local")?.title)
        assertEquals("Coffee Cups", db.expenseDao().getById("exp_remote")?.title)
    }

    @Test
    fun fullSyncAndRetryQueue_syncsCustomersKhataAndExpensesAndRecoversFromOfflineFailure() = runBlocking {
        val cust = sampleCustomer("c_local", "Aarav", 2000.0, 1000L)
        db.customerDao().upsertFromSync(cust)
        db.creditLedgerDao().insertIgnore(sampleLedger("l_local", "k_l1", debit = 300.0, credit = 0.0, createdAtMs = 100L))
        db.expenseDao().insertIgnore(sampleExpense("e_local", "Gas Cylinder", 950.0))

        fakeCloud.remoteCustomers.value = listOf(sampleCustomer("c_remote", "Meera", 3000.0, 2000L))
        fakeCloud.remoteLedger.value = listOf(sampleLedger("l_remote", "k_r1", debit = 150.0, credit = 0.0, createdAtMs = 150L))
        fakeCloud.remoteExpenses.value = listOf(RemoteExpenseRecord(sampleExpense("e_remote", "Cleaning Spray", 120.0)))

        val res = engine.runFullSync("org_1")
        assertTrue(res.isSuccess)
        assertTrue(fakeCloud.pushedCustomers.containsKey("c_local"))
        assertTrue(fakeCloud.pushedLedger.containsKey("l_local"))
        assertTrue(fakeCloud.pushedExpenses.containsKey("e_local"))
        assertEquals("Meera", db.customerDao().getById("c_remote")?.name)
        assertEquals("Cleaning Spray", db.expenseDao().getById("e_remote")?.title)

        // Simulate offline failure on soft-delete and verify retry queue flushes it
        fakeCloud.failWrites = true
        val delFail = engine.customerFinance.softDeleteExpense("org_1", "e_local")
        assertTrue(delFail.isFailure)
        val queued = db.syncQueueDao().getPendingBatch("org_1", 10)
        assertEquals(1, queued.size)
        assertEquals("EXPENSE_DELETE", queued[0].entityType)

        db.syncQueueDao().updateStatus(queued[0].id, "FAILED", 1, "offline", 0L)
        fakeCloud.failWrites = false
        val flushed = engine.flushRetryQueue("org_1")
        assertEquals(1, flushed)
        assertTrue("e_local" in fakeCloud.deletedExpenses)
    }

    private fun sampleCustomer(id: String, name: String, limit: Double, updatedAtMs: Long) =
        CustomerEntity(
            id = id,
            orgId = "org_1",
            customerCode = "CODE-$id",
            name = name,
            creditLimit = limit,
            createdAtMs = 100L,
            updatedAtMs = updatedAtMs
        )

    private fun sampleLedger(id: String, key: String, debit: Double, credit: Double, createdAtMs: Long) =
        CreditLedgerEntity(
            id = id,
            idempotencyKey = key,
            orgId = "org_1",
            branchId = "br_1",
            customerId = "c_1",
            customerName = "Priya",
            entryType = if (debit > 0) "SALE_CREDIT" else "PAYMENT",
            debit = debit,
            credit = credit,
            employeeId = "emp_1",
            employeeName = "Staff",
            createdAtMs = createdAtMs
        )

    private fun sampleExpense(id: String, title: String, amount: Double) =
        ExpenseEntity(
            id = id,
            orgId = "org_1",
            branchId = "br_1",
            category = "SUPPLIES",
            title = title,
            amount = amount,
            paymentMode = "CASH",
            employeeId = "emp_1",
            employeeName = "Owner",
            incurredAtMs = 1000L,
            createdAtMs = 1000L
        )
}

private class FakeCustomerFinanceCloud : CloudSyncBackend {
    override val providerName: String = "FakeCustomerFinance"
    val pushedCustomers = LinkedHashMap<String, CustomerEntity>()
    val pushedLedger = LinkedHashMap<String, CreditLedgerEntity>()
    val pushedExpenses = LinkedHashMap<String, ExpenseEntity>()
    val deletedExpenses = LinkedHashSet<String>()
    val remoteCustomers = MutableStateFlow<List<CustomerEntity>>(emptyList())
    val remoteLedger = MutableStateFlow<List<CreditLedgerEntity>>(emptyList())
    val remoteExpenses = MutableStateFlow<List<RemoteExpenseRecord>>(emptyList())
    var failWrites = false

    override suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String) = Result.success(Unit)
    override suspend fun upsertBranch(branch: BranchEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun fetchUserOrgId(userId: String) = Result.success<String?>(null)

    override suspend fun pushCustomer(customer: CustomerEntity): Result<Unit> {
        if (failWrites) return Result.failure(IllegalStateException("Offline"))
        pushedCustomers[customer.id] = customer
        return Result.success(Unit)
    }

    override suspend fun pushCreditLedgerEntry(entry: CreditLedgerEntity): Result<Unit> {
        if (failWrites) return Result.failure(IllegalStateException("Offline"))
        pushedLedger[entry.id] = entry
        return Result.success(Unit)
    }

    override suspend fun pushExpense(expense: ExpenseEntity): Result<Unit> {
        if (failWrites) return Result.failure(IllegalStateException("Offline"))
        pushedExpenses[expense.id] = expense
        return Result.success(Unit)
    }

    override suspend fun softDeleteExpense(orgId: String, expenseId: String): Result<Unit> {
        if (failWrites) return Result.failure(IllegalStateException("Offline"))
        deletedExpenses.add(expenseId)
        return Result.success(Unit)
    }

    override suspend fun fetchCustomers(orgId: String) = Result.success(remoteCustomers.value)
    override suspend fun fetchCreditLedger(orgId: String) = Result.success(remoteLedger.value)
    override suspend fun fetchExpenses(orgId: String) = Result.success(remoteExpenses.value)
    override fun observeRemoteCustomers(orgId: String): Flow<List<CustomerEntity>> = remoteCustomers
    override fun observeRemoteCreditLedger(orgId: String): Flow<List<CreditLedgerEntity>> = remoteLedger
    override fun observeRemoteExpenses(orgId: String): Flow<List<RemoteExpenseRecord>> = remoteExpenses
}
