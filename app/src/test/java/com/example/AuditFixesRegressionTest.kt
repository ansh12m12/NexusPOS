package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.cloud.CloudSaleBundle
import com.example.core.cloud.CloudSyncBackend
import com.example.core.cloud.MultiDeviceSyncEngine
import com.example.core.cloud.RemoteHeldBillRecord
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.PosRepository
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.HeldBillEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SaleEntity
import com.example.core.database.SaleItemEntity
import com.example.core.database.SalePaymentEntity
import com.example.core.database.StockMovementEntity
import com.example.core.datastore.AppPreferences
import com.example.core.domain.DomainEvent
import com.example.core.domain.DomainEventBus
import com.example.core.util.NexusFormatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesRegressionTest {

    private lateinit var context: Context
    private lateinit var db: RetailCoreDatabase
    private lateinit var prefs: AppPreferences
    private lateinit var eventBus: DomainEventBus
    private lateinit var cloud: AuditFakeCloud
    private lateinit var engine: MultiDeviceSyncEngine
    private lateinit var posRepo: PosRepository

    private val orgId = "org_fix"
    private val branchId = "br_fix"
    private val owner = EmployeeEntityProxy(id = "emp_1", displayName = "Owner", role = "OWNER")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = AppPreferences(context)
        eventBus = DomainEventBus()
        cloud = AuditFakeCloud()
        engine = MultiDeviceSyncEngine(db = db, cloud = cloud, prefs = prefs, eventBus = eventBus)
        posRepo = PosRepository(db = db, eventBus = eventBus)
    }

    @After
    fun tearDown() {
        engine.stop()
        db.close()
    }

    @Test
    fun cancelSaleDocument_splitUpiAndCredit_reversesExactOriginalMethodsAndLedger() = runBlocking {
        db.productDao().insert(
            ProductEntity(
                id = "p_1",
                orgId = orgId,
                name = "Rice Bag",
                sku = "RB-1",
                sellingPrice = 500.0,
                purchasePrice = 350.0,
                stockQty = 8.0,
                createdAtMs = 1_000L,
                updatedAtMs = 1_000L
            )
        )
        db.customerDao().insert(
            CustomerEntity(
                id = "c_1",
                orgId = orgId,
                name = "Asha Patel",
                customerCode = "CUST-1",
                createdAtMs = 1_000L,
                updatedAtMs = 1_000L
            )
        )
        db.saleDao().insertSale(
            SaleEntity(
                id = "sale_split",
                orgId = orgId,
                branchId = branchId,
                invoiceNo = "INV-1001",
                docType = "INVOICE",
                status = "COMPLETED",
                customerId = "c_1",
                customerName = "Asha Patel",
                cashierId = owner.id,
                cashierName = owner.displayName,
                subtotal = 1000.0,
                grandTotal = 1000.0,
                costTotal = 700.0,
                paidTotal = 400.0,
                creditTotal = 600.0,
                docstatus = 1,
                createdAtMs = 2_000L,
                updatedAtMs = 2_000L
            )
        )
        db.saleDao().insertItems(
            listOf(
                SaleItemEntity(
                    id = "si_1",
                    saleId = "sale_split",
                    productId = "p_1",
                    productName = "Rice Bag",
                    sku = "RB-1",
                    qty = 2.0,
                    unitCostSnapshot = 350.0,
                    unitPriceSnapshot = 500.0,
                    lineTotal = 1000.0
                )
            )
        )
        db.saleDao().insertPayments(
            listOf(
                SalePaymentEntity(
                    id = "pay_upi",
                    saleId = "sale_split",
                    orgId = orgId,
                    branchId = branchId,
                    method = "UPI",
                    amount = 400.0,
                    createdAtMs = 2_000L
                ),
                SalePaymentEntity(
                    id = "pay_cr",
                    saleId = "sale_split",
                    orgId = orgId,
                    branchId = branchId,
                    method = "CREDIT",
                    amount = 600.0,
                    createdAtMs = 2_000L
                )
            )
        )
        db.creditLedgerDao().append(
            CreditLedgerEntity(
                id = "cl_orig",
                idempotencyKey = "k_orig",
                orgId = orgId,
                branchId = branchId,
                customerId = "c_1",
                customerName = "Asha Patel",
                entryType = "CREDIT_SALE",
                refId = "INV-1001",
                debit = 600.0,
                credit = 0.0,
                billSaleId = "sale_split",
                billInvoiceNo = "INV-1001",
                employeeId = owner.id,
                employeeName = owner.displayName,
                createdAtMs = 2_000L
            )
        )

        val result = posRepo.cancelSaleDocument(
            orgId = orgId,
            branchId = branchId,
            actor = owner,
            saleId = "sale_split",
            reason = "Customer cancelled order",
            nowMs = 5_000L
        )
        assertTrue(result.isSuccess)

        val payments = db.saleDao().getPaymentsForSale("sale_split")
        val netByMethod = payments.groupBy { it.method }.mapValues { (_, list) -> list.sumOf { it.amount } }
        assertEquals(0.0, netByMethod["UPI"] ?: -1.0, 0.001)
        assertEquals(0.0, netByMethod["CREDIT"] ?: -1.0, 0.001)
        assertTrue("Unexpected CASH refund created", !netByMethod.containsKey("CASH"))

        val customerBalance = db.creditLedgerDao().getCustomerBalance(orgId, "c_1")
        assertEquals(0.0, customerBalance, 0.001)
        assertEquals(10.0, db.productDao().getById("p_1")!!.stockQty, 0.001)
    }

    @Test
    fun heldBillUpdateMeta_bumpsUpdatedAtMs_andDeltaQueryFindsOldBill() = runBlocking {
        val oldBill = HeldBillEntity(
            id = "hold_old",
            orgId = orgId,
            branchId = branchId,
            label = "Original",
            cartJson = "[]",
            cashierName = "Owner",
            createdAtMs = 1_000L,
            updatedAtMs = 1_000L
        )
        db.heldBillDao().upsert(oldBill)
        assertTrue(db.heldBillDao().getChangedSince(orgId, 50_000L).isEmpty())

        posRepo.updateHeldBillMeta("hold_old", "Renamed Table", "Urgent")
        val updated = db.heldBillDao().getById("hold_old")!!
        assertEquals("Renamed Table", updated.label)
        assertEquals("Urgent", updated.notes)
        assertTrue(updated.updatedAtMs > 50_000L)
        assertEquals(listOf("hold_old"), db.heldBillDao().getChangedSince(orgId, 50_000L).map { it.id })
    }

    @Test
    fun migration16To17_backfillsUpdatedAtMsFromCreatedAtMs() {
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(16) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `held_bills` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `org_id` TEXT NOT NULL,
                            `branch_id` TEXT NOT NULL,
                            `label` TEXT NOT NULL,
                            `customer_id` TEXT NOT NULL,
                            `customer_name` TEXT NOT NULL,
                            `cart_json` TEXT NOT NULL,
                            `discount_type` TEXT NOT NULL,
                            `discount_value` REAL NOT NULL,
                            `tax_inclusive` INTEGER NOT NULL,
                            `notes` TEXT NOT NULL,
                            `cashier_name` TEXT NOT NULL,
                            `created_at_ms` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO `held_bills`
                        VALUES ('h1','org_1','br_1','Table 1','','Walk-in','[]','FIXED',0.0,0,'','Bob',123456)
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqlite = helper.writableDatabase
        RetailCoreDatabase.MIGRATION_16_17.migrate(sqlite)

        val cursor = sqlite.query("SELECT updated_at_ms FROM held_bills WHERE id = 'h1'")
        assertTrue(cursor.moveToFirst())
        assertEquals(123456L, cursor.getLong(0))
        cursor.close()
        sqlite.close()
    }

    @Test
    fun syncEngine_poReceivedFiltersByPoNumber_andSaleReturnedPushesRefundLedgerAndInvoiceMovements() = runBlocking {
        engine.startRealtime(orgId)
        delay(50)

        db.stockMovementDao().append(
            StockMovementEntity(
                id = "mv_po_match",
                idempotencyKey = "k_po_match",
                orgId = orgId,
                branchId = branchId,
                productId = "p_1",
                productName = "Rice",
                refType = "PURCHASE_GRN",
                refId = "PO-2027-001",
                qtyDelta = 5.0,
                balanceAfter = 15.0,
                employeeId = owner.id,
                employeeName = owner.displayName,
                createdAtMs = 1_000L
            )
        )
        db.stockMovementDao().append(
            StockMovementEntity(
                id = "mv_po_other",
                idempotencyKey = "k_po_other",
                orgId = orgId,
                branchId = branchId,
                productId = "p_1",
                productName = "Rice",
                refType = "PURCHASE_GRN",
                refId = "PO-OTHER-999",
                qtyDelta = 2.0,
                balanceAfter = 17.0,
                employeeId = owner.id,
                employeeName = owner.displayName,
                createdAtMs = 1_500L
            )
        )
        db.saleDao().insertSale(
            SaleEntity(
                id = "sale_ret",
                orgId = orgId,
                branchId = branchId,
                invoiceNo = "INV-2002",
                customerId = "c_1",
                customerName = "Asha",
                cashierId = owner.id,
                cashierName = owner.displayName,
                grandTotal = 100.0,
                creditTotal = 100.0,
                status = "RETURNED",
                createdAtMs = 2_000L,
                updatedAtMs = 3_000L
            )
        )
        db.stockMovementDao().append(
            StockMovementEntity(
                id = "mv_ret_inv",
                idempotencyKey = "k_ret_inv",
                orgId = orgId,
                branchId = branchId,
                productId = "p_1",
                productName = "Rice",
                refType = "SALE_RETURN",
                refId = "INV-2002",
                qtyDelta = 1.0,
                balanceAfter = 18.0,
                employeeId = owner.id,
                employeeName = owner.displayName,
                createdAtMs = 3_000L
            )
        )
        db.creditLedgerDao().append(
            CreditLedgerEntity(
                id = "cl_refund",
                idempotencyKey = "k_refund",
                orgId = orgId,
                branchId = branchId,
                customerId = "c_1",
                customerName = "Asha",
                entryType = "REFUND",
                refId = "INV-2002",
                debit = 0.0,
                credit = 100.0,
                billSaleId = "sale_ret",
                billInvoiceNo = "INV-2002",
                employeeId = owner.id,
                employeeName = owner.displayName,
                createdAtMs = 3_000L
            )
        )

        eventBus.emit(DomainEvent.PoReceived(orgId = orgId, poId = "po_1", poNumber = "PO-2027-001"))
        waitUntil { cloud.pushedMovementIds.contains("mv_po_match") }
        delay(80)
        assertTrue("PO sync should only push matching movement", !cloud.pushedMovementIds.contains("mv_po_other"))

        eventBus.emit(
            DomainEvent.SaleReturned(
                orgId = orgId,
                saleId = "sale_ret",
                invoiceNo = "INV-2002",
                refundAmount = 100.0,
                refundMethod = "CREDIT_LEDGER",
                reason = "Damaged"
            )
        )
        waitUntil {
            cloud.pushedLedgerIds.contains("cl_refund") &&
                cloud.pushedMovementIds.contains("mv_ret_inv")
        }
        assertTrue(cloud.pushedLedgerIds.contains("cl_refund"))
        assertTrue(cloud.pushedMovementIds.contains("mv_ret_inv"))
    }

    @Test
    fun groupByDateHeader_separatesSameDayAcrossYears() {
        val now = Calendar.getInstance().apply { set(2027, Calendar.JANUARY, 1, 12, 0, 0) }.timeInMillis
        val yesterday = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 31, 18, 0, 0) }.timeInMillis
        val lastYearSameDay = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 1, 12, 0, 0) }.timeInMillis

        val grouped = NexusFormatters.groupByDateHeader(listOf(now, yesterday, lastYearSameDay), nowMs = now) { it }
        assertEquals(3, grouped.size)
        assertEquals("Today", grouped[0].first)
        assertEquals("Yesterday", grouped[1].first)
        assertEquals(NexusFormatters.formatDateFull(lastYearSameDay), grouped[2].first)
    }

    private suspend fun waitUntil(timeoutMs: Long = 2_000L, predicate: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!predicate() && System.currentTimeMillis() - start < timeoutMs) {
            delay(20)
        }
    }
}

private class AuditFakeCloud : CloudSyncBackend {
    override val providerName: String = "AuditFake"
    val pushedMovementIds: MutableList<String> = Collections.synchronizedList(mutableListOf())
    val pushedLedgerIds: MutableList<String> = Collections.synchronizedList(mutableListOf())
    val pushedSaleIds: MutableList<String> = Collections.synchronizedList(mutableListOf())

    override suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String) = Result.success(Unit)
    override suspend fun upsertBranch(branch: BranchEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String) = Result.success(Unit)
    override suspend fun fetchUserOrgId(userId: String) = Result.success<String?>(null)

    override suspend fun pushStockMovement(movement: StockMovementEntity): Result<Unit> {
        pushedMovementIds.add(movement.id)
        return Result.success(Unit)
    }

    override suspend fun pushCreditLedgerEntry(entry: CreditLedgerEntity): Result<Unit> {
        pushedLedgerIds.add(entry.id)
        return Result.success(Unit)
    }

    override suspend fun pushSale(bundle: CloudSaleBundle): Result<Unit> {
        pushedSaleIds.add(bundle.sale.id)
        return Result.success(Unit)
    }

    override suspend fun pushHeldBill(record: RemoteHeldBillRecord) = Result.success(Unit)
}
