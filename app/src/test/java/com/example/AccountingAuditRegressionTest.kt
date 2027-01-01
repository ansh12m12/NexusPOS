package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.BusinessIntelligenceEngine
import com.example.core.data.CartLine
import com.example.core.data.CreditAgeingCalculator
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.FinanceRepository
import com.example.core.data.GrnLineInput
import com.example.core.data.InventoryRepository
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PoLineDraft
import com.example.core.data.PosRepository
import com.example.core.data.ProductInput
import com.example.core.data.ProductVariantDraft
import com.example.core.data.PurchaseReturnLineInput
import com.example.core.data.ReportPeriod
import com.example.core.data.SupplierAgeingCalculator
import com.example.core.data.SupplierInput
import com.example.core.data.computeWeightedAverageCost
import com.example.core.database.BranchEntity
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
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
class AccountingAuditRegressionTest {

    private lateinit var ctx: Context
    private lateinit var db: RetailCoreDatabase
    private lateinit var invRepo: InventoryRepository
    private lateinit var custRepo: CustomerRepository
    private lateinit var posRepo: PosRepository
    private lateinit var financeRepo: FinanceRepository

    private val orgId = "org_audit"
    private val branchId = "br_audit_1"
    private val ownerEntity = EmployeeEntity(
        id = "emp_owner",
        orgId = orgId,
        branchId = branchId,
        displayName = "Owner",
        role = "OWNER",
        pinSalt = "s",
        pinHash = "h",
        active = true,
        createdAtMs = 1L,
        updatedAtMs = 1L
    )
    private val owner = EmployeeEntityProxy("emp_owner", "Owner", "OWNER")

    @Before
    fun setUp() = runTest {
        ctx = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        invRepo = InventoryRepository(db)
        custRepo = CustomerRepository(db)
        posRepo = PosRepository(db)
        financeRepo = FinanceRepository(db)

        db.organisationDao().upsert(
            OrganisationEntity(
                id = orgId,
                ownerUid = "local_owner",
                businessName = "Audit Mart",
                businessType = "GENERAL",
                currencyCode = "INR",
                taxScheme = "GST",
                pharmacyMode = false,
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
        )
        db.branchDao().upsert(
            BranchEntity(
                id = branchId,
                orgId = orgId,
                branchCode = "BR01",
                name = "Main Store",
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun migrationV17ToV18AddsCashMovementsAndAccountingColumns() {
        val dbName = "migration_v17_v18_test.db"
        ctx.deleteDatabase(dbName)
        val config = SupportSQLiteOpenHelper.Configuration.builder(ctx)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(17) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `cash_drawer_sessions` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `purchase_orders` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `purchase_order_items` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `credit_ledger` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `supplier_ledger` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqlite = helper.writableDatabase

        RetailCoreDatabase.MIGRATION_17_18.migrate(sqlite)

        fun cols(table: String): Set<String> {
            val out = mutableSetOf<String>()
            sqlite.query("PRAGMA table_info(`$table`)").use { c ->
                while (c.moveToNext()) out.add(c.getString(1))
            }
            return out
        }

        val tables = mutableSetOf<String>()
        sqlite.query("SELECT name FROM sqlite_master WHERE type='table'").use { c ->
            while (c.moveToNext()) tables.add(c.getString(0))
        }
        assertTrue("cash_drawer_movements" in tables)
        assertTrue(cols("cash_drawer_sessions").containsAll(listOf("cash_supplier_payments", "cash_in", "cash_out")))
        assertTrue(cols("purchase_orders").containsAll(listOf("supplier_invoice_no", "tax_amount", "discount_amount")))
        assertTrue(cols("purchase_order_items").containsAll(listOf("variant_id", "variant_name")))
        assertTrue(cols("credit_ledger").contains("reference_no"))
        assertTrue(cols("supplier_ledger").containsAll(listOf("po_number", "reference_no", "due_date_ms")))

        helper.close()
        ctx.deleteDatabase(dbName)
    }

    @Test
    fun taxExclusiveCategoryMarginMatchesPnlGrossProfit() = runTest {
        val prod = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            ProductInput(
                name = "Olive Oil 1L", sku = "OO-1L", barcode = "", imageUri = "",
                categoryName = "Grocery", brandName = "Pure", supplierId = "", description = "",
                purchasePrice = 60.0, sellingPrice = 100.0, wholesalePrice = 95.0, mrp = 120.0,
                taxRatePercent = 18.0, hsnCode = "", unit = "PCS", minStock = 2.0, maxStock = 50.0,
                openingStock = 10.0, batchNumber = "", expiryDateMs = 0L, serialNumber = "", variantSummary = ""
            )
        ).getOrThrow()

        posRepo.completeSale(
            orgId = orgId,
            branchId = branchId,
            branchCode = "BR01",
            actor = owner,
            cartLines = listOf(
                CartLine(
                    productId = prod.id, productName = prod.name, sku = prod.sku,
                    unit = prod.unit, qty = 2.0, unitCost = 60.0, unitPrice = 100.0,
                    taxRatePercent = 18.0
                )
            ),
            customerId = "",
            customerName = "Walk-in",
            payments = listOf(PaymentTenderInput("CASH", 236.0))
        ).getOrThrow()

        val analytics = financeRepo.loadAnalytics(orgId, ReportPeriod.TODAY)
        val insights = financeRepo.loadInsights(orgId, "Audit Mart", ReportPeriod.TODAY, "₹")
        val grocery = insights.categoryMargins.firstOrNull { it.category == "Grocery" }
        assertNotNull(grocery)
        // Tax-exclusive net revenue = 200.0, COGS = 120.0, Gross Profit = 80.0
        assertEquals(200.0, grocery!!.revenue, 0.01)
        assertEquals(80.0, grocery.grossProfit, 0.01)
        assertEquals(analytics.metrics.grossProfit, grocery.grossProfit, 0.01)
    }

    @Test
    fun returnEnforcesPaidVsCreditTenderBucketCaps() = runTest {
        val prod = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            ProductInput(
                name = "Espresso Beans", sku = "EB-1", barcode = "", imageUri = "",
                categoryName = "Coffee", brandName = "Roast", supplierId = "", description = "",
                purchasePrice = 50.0, sellingPrice = 100.0, wholesalePrice = 90.0, mrp = 100.0,
                taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 1.0, maxStock = 50.0,
                openingStock = 10.0, batchNumber = "", expiryDateMs = 0L, serialNumber = "", variantSummary = ""
            )
        ).getOrThrow()
        val customer = custRepo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Rohan Shah", phone = "9900011223", creditLimit = 500.0)
        ).getOrThrow()

        val checkout = posRepo.completeSale(
            orgId = orgId,
            branchId = branchId,
            branchCode = "BR01",
            actor = owner,
            cartLines = listOf(
                CartLine(
                    productId = prod.id, productName = prod.name, sku = prod.sku,
                    unit = prod.unit, qty = 2.0, unitCost = 50.0, unitPrice = 100.0,
                    taxRatePercent = 0.0
                )
            ),
            customerId = customer.id,
            customerName = customer.name,
            payments = listOf(
                PaymentTenderInput("CASH", 120.0),
                PaymentTenderInput("CREDIT", 80.0)
            )
        ).getOrThrow()

        val sale = checkout.detail.sale
        val line = checkout.detail.items.first()

        // Try to refund 200 to CASH when only 120 was paid in non-credit tenders -> rejected
        val badCashRefund = posRepo.returnOrVoidSale(
            orgId = orgId,
            branchId = branchId,
            actor = owner,
            saleId = sale.id,
            returnQtysByItemId = mapOf(line.id to 2.0),
            refundMethod = "CASH",
            reason = "Damaged"
        )
        assertTrue("Expected refund exceeding paid bucket to fail", badCashRefund.isFailure)

        // Try to refund 100 to CREDIT_LEDGER when only 80 was billed on credit -> rejected
        val badCreditRefund = posRepo.returnOrVoidSale(
            orgId = orgId,
            branchId = branchId,
            actor = owner,
            saleId = sale.id,
            returnQtysByItemId = mapOf(line.id to 1.0),
            refundMethod = "CREDIT_LEDGER",
            reason = "Damaged"
        )
        assertTrue("Expected refund exceeding credit bucket to fail", badCreditRefund.isFailure)

        // Partial refund within paid bucket (100 CASH <= 120 paid) succeeds
        val okCashRefund = posRepo.returnOrVoidSale(
            orgId = orgId,
            branchId = branchId,
            actor = owner,
            saleId = sale.id,
            returnQtysByItemId = mapOf(line.id to 1.0),
            refundMethod = "CASH",
            reason = "Partial return"
        )
        assertTrue("Expected cash refund within paid bucket to succeed: ${okCashRefund.exceptionOrNull()}", okCashRefund.isSuccess)
        val afterFirst = db.saleDao().getSaleById(sale.id)!!
        assertEquals(20.0, afterFirst.paidTotal, 0.01)
        assertEquals(80.0, afterFirst.creditTotal, 0.01)

        // Remaining 100 cannot be refunded solely to CREDIT_LEDGER (only 80 credit left)
        val badSecondCredit = posRepo.returnOrVoidSale(
            orgId = orgId,
            branchId = branchId,
            actor = owner,
            saleId = sale.id,
            returnQtysByItemId = mapOf(line.id to 1.0),
            refundMethod = "CREDIT_LEDGER",
            reason = "Second return"
        )
        assertTrue("Expected second credit refund exceeding remaining credit to fail", badSecondCredit.isFailure)

        // Partial return of 0.8 qty (80.0) to CREDIT_LEDGER succeeds, then 0.2 qty (20.0) to CASH succeeds
        val okCredit = posRepo.returnOrVoidSale(
            orgId = orgId,
            branchId = branchId,
            actor = owner,
            saleId = sale.id,
            returnQtysByItemId = mapOf(line.id to 0.8),
            refundMethod = "CREDIT_LEDGER",
            reason = "Credit portion return"
        )
        assertTrue("Expected matching credit refund to succeed: ${okCredit.exceptionOrNull()}", okCredit.isSuccess)
        val okFinalCash = posRepo.returnOrVoidSale(
            orgId = orgId,
            branchId = branchId,
            actor = owner,
            saleId = sale.id,
            returnQtysByItemId = mapOf(line.id to 0.2),
            refundMethod = "CASH",
            reason = "Paid portion return"
        )
        assertTrue("Expected final cash refund to succeed: ${okFinalCash.exceptionOrNull()}", okFinalCash.isSuccess)
        val afterAll = db.saleDao().getSaleById(sale.id)!!
        assertEquals("RETURNED", afterAll.status)
        assertEquals(0.0, afterAll.paidTotal, 0.01)
        assertEquals(0.0, afterAll.creditTotal, 0.01)
    }

    @Test
    fun cashDrawerReconcilesReversedKhataSupplierPaymentMovementsAndBackdatedExpense() = runTest {
        val openedAt = System.currentTimeMillis() - 60_000L
        val session = financeRepo.openCashDrawer(orgId, branchId, owner, openingFloat = 1000.0, notes = "Shift", nowMs = openedAt).getOrThrow()

        val customer = custRepo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Asha Verma", phone = "9811122334", creditLimit = 1000.0, openingBalance = 500.0)
        ).getOrThrow()

        // Collect 200 cash, then reverse it -> net cash collection = 0
        custRepo.recordPayment(orgId, branchId, owner, customer.id, 200.0, "CASH", note = "Part pay", createdAtMs = openedAt + 10_000L).getOrThrow()
        val payEntry = db.creditLedgerDao().getAllAsc(orgId).first { it.entryType == "PAYMENT" }
        custRepo.reverseLedgerEntry(orgId, branchId, owner, payEntry.id, "Entered wrong mode").getOrThrow()

        // Collect 150 cash (kept)
        custRepo.recordPayment(orgId, branchId, owner, customer.id, 150.0, "CASH", note = "Correct pay", createdAtMs = openedAt + 20_000L).getOrThrow()

        // Cash supplier payment 120
        val supplier = invRepo.saveSupplier(
            orgId, branchId, ownerEntity,
            SupplierInput(
                name = "Metro Foods", contactPerson = "Raj", phone = "9000011122",
                email = "", address = "", gstin = "", category = "Grocery",
                creditTermsDays = 15, openingBalance = 300.0
            )
        ).getOrThrow()
        invRepo.recordSupplierPayment(
            orgId, branchId, ownerEntity, supplier, 120.0, "CASH", "Cash settle",
            createdAtMs = openedAt + 25_000L
        ).getOrThrow()

        // Manual Cash In 300, Cash Out 50
        financeRepo.recordDrawerMovement(orgId, branchId, owner, "CASH_IN", 300.0, "Change float", nowMs = openedAt + 30_000L).getOrThrow()
        financeRepo.recordDrawerMovement(orgId, branchId, owner, "CASH_OUT", 50.0, "Courier drop", nowMs = openedAt + 35_000L).getOrThrow()

        // Backdated cash expense entered during this open drawer shift (created_at_ms >= openedAt)
        val threeDaysAgo = openedAt - 3 * 86_400_000L
        financeRepo.recordExpense(
            orgId, branchId, owner, "SUPPLIES", "Old milk bill paid from till", 80.0, "CASH",
            incurredAtMs = threeDaysAgo
        ).getOrThrow()

        // Expected: 1000 + 150 (khata) - 120 (supplier) + 300 (in) - 50 (out) - 80 (backdated cash expense) = 1200
        val live = financeRepo.computeLiveCashSnapshot(session)
        assertEquals(150.0, live.cashCollections, 0.01)
        assertEquals(120.0, live.cashSupplierPayments, 0.01)
        assertEquals(300.0, live.cashIn, 0.01)
        assertEquals(50.0, live.cashOut, 0.01)
        assertEquals(80.0, live.cashExpenses, 0.01)
        assertEquals(1200.0, live.expectedCash, 0.01)

        val closed = financeRepo.closeCashDrawer(orgId, branchId, owner, 1200.0, "Exact").getOrThrow()
        assertEquals(0.0, closed.variance, 0.01)
    }

    @Test
    fun analyticsIncludesWriteOffLossKhataCollectionsCsvAndUniqueLabels() = runTest {
        val prod = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            ProductInput(
                name = "Yogurt Cup", sku = "YG-1", barcode = "", imageUri = "",
                categoryName = "Dairy", brandName = "Fresh", supplierId = "", description = "",
                purchasePrice = 40.0, sellingPrice = 100.0, wholesalePrice = 90.0, mrp = 100.0,
                taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 1.0, maxStock = 50.0,
                openingStock = 10.0, batchNumber = "", expiryDateMs = 0L, serialNumber = "", variantSummary = ""
            )
        ).getOrThrow()

        posRepo.completeSale(
            orgId = orgId, branchId = branchId, branchCode = "BR01", actor = owner,
            cartLines = listOf(
                CartLine(
                    productId = prod.id, productName = prod.name, sku = prod.sku,
                    unit = prod.unit, qty = 2.0, unitCost = 40.0, unitPrice = 100.0,
                    taxRatePercent = 0.0
                )
            ),
            customerId = "", customerName = "Walk-in",
            payments = listOf(PaymentTenderInput("CASH", 200.0))
        ).getOrThrow()

        // Write off 1 unit damaged -> loss = 40.0
        invRepo.adjustStock(orgId, branchId, ownerEntity, prod.id, "DAMAGE", -1.0, "Broken seal").getOrThrow()
        // Expense 25.0
        financeRepo.recordExpense(orgId, branchId, owner, "OTHER", "Bags", 25.0, "CASH").getOrThrow()
        // Khata collection 90.0 via UPI
        val customer = custRepo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Meera", phone = "9123456780", openingBalance = 200.0)
        ).getOrThrow()
        custRepo.recordPayment(orgId, branchId, owner, customer.id, 90.0, "UPI", note = "GPay").getOrThrow()

        val analytics = financeRepo.loadAnalytics(orgId, ReportPeriod.TODAY)
        // Gross profit = 200 - 80 = 120; Net profit = 120 - 25 (exp) - 40 (write-off) = 55
        assertEquals(120.0, analytics.metrics.grossProfit, 0.01)
        assertEquals(40.0, analytics.writeOffLoss, 0.01)
        assertEquals(55.0, analytics.netProfit, 0.01)
        assertEquals(90.0, analytics.totalKhataCollected, 0.01)

        val insights = financeRepo.loadInsights(orgId, "Audit Mart", ReportPeriod.TODAY, "₹")
        assertEquals(55.0, insights.netProfitDelta.currentValue, 0.01)

        val csv = financeRepo.exportAnalyticsCsv(analytics)
        assertTrue(csv.contains("Discount Total,"))
        assertTrue(csv.contains("Write-off Loss,40.0"))
        assertTrue(csv.contains("Khata Collection Method,Amount"))
        assertTrue(csv.contains("Net Revenue"))

        // Verify collision-free trend labels across distinct days/months
        val weekAnalytics = financeRepo.loadAnalytics(orgId, ReportPeriod.WEEK)
        val weekKeys = weekAnalytics.trend.map { it.label }
        assertEquals(weekKeys.size, weekKeys.toSet().size)
        val yearAnalytics = financeRepo.loadAnalytics(orgId, ReportPeriod.YEAR)
        val yearKeys = yearAnalytics.trend.map { it.label }
        assertEquals(yearKeys.size, yearKeys.toSet().size)
    }

    @Test
    fun customerAgeingNetsReversalsUsesDueDateAndGuardsArchivedAccounts() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val entries = listOf(
            CreditLedgerEntity(
                id = "cl_1", idempotencyKey = "k1", orgId = orgId, branchId = branchId,
                customerId = "c1", customerName = "Test Cust", entryType = "CREDIT_SALE", debit = 300.0, credit = 0.0,
                dueDateMs = now - 5 * dayMs, employeeId = owner.id, employeeName = owner.displayName, createdAtMs = now - 20 * dayMs
            ),
            CreditLedgerEntity(
                id = "cl_2", idempotencyKey = "k2", orgId = orgId, branchId = branchId,
                customerId = "c1", customerName = "Test Cust", entryType = "CREDIT_SALE", debit = 200.0, credit = 0.0,
                dueDateMs = now + 10 * dayMs, employeeId = owner.id, employeeName = owner.displayName, createdAtMs = now - 2 * dayMs
            ),
            // Reversed old credit sale shouldn't inflate overdue
            CreditLedgerEntity(
                id = "cl_rev", idempotencyKey = "k3", orgId = orgId, branchId = branchId,
                customerId = "c1", customerName = "Test Cust", entryType = "REVERSAL", refId = "cl_1", debit = 0.0, credit = 300.0,
                employeeId = owner.id, employeeName = owner.displayName, createdAtMs = now - 1 * dayMs
            )
        )
        val ageing = CreditAgeingCalculator.compute(entries, now)
        assertEquals(200.0, ageing.totalOutstanding, 0.01)
        assertEquals(0.0, ageing.overdueTotal, 0.01)

        // Mutually exclusive opening due & opening advance rejected
        val badBoth = custRepo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Both Fail", phone = "9876500001", openingBalance = 100.0, openingAdvance = 50.0)
        )
        assertTrue(badBoth.isFailure)

        // Opening advance creates negative balance (store owes customer)
        val advCust = custRepo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Advance Cust", phone = "9876500002", openingAdvance = 250.0, creditLimit = 500.0)
        ).getOrThrow()
        assertEquals(-250.0, db.creditLedgerDao().getCustomerBalance(orgId, advCust.id), 0.01)

        // Settle advance then archive -> credit sale blocked until restored
        custRepo.recordAdjustment(orgId, branchId, owner, advCust.id, "REFUND", isDebit = true, amount = 250.0, note = "Refund advance").getOrThrow()
        custRepo.archiveCustomer(orgId, branchId, owner, advCust).getOrThrow()
        val blockedSale = custRepo.recordCreditSale(orgId, branchId, owner, advCust.id, 100.0, "INV-X", note = "Blocked")
        assertTrue(blockedSale.isFailure)

        custRepo.restoreCustomer(orgId, branchId, owner, advCust.id).getOrThrow()
        val okSale = custRepo.recordCreditSale(orgId, branchId, owner, advCust.id, 100.0, "INV-Y", note = "Restored")
        assertTrue(okSale.isSuccess)
    }

    @Test
    fun partialGrnVariantWeightedAvgCostPriceHistoryAndPurchaseReturn() = runTest {
        assertEquals(110.0, computeWeightedAverageCost(10.0, 100.0, 10.0, 120.0), 0.01)

        val prod = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            ProductInput(
                name = "Cotton Tee", sku = "TEE-P", barcode = "", imageUri = "",
                categoryName = "Apparel", brandName = "Basic", supplierId = "", description = "",
                purchasePrice = 100.0, sellingPrice = 250.0, wholesalePrice = 220.0, mrp = 300.0,
                taxRatePercent = 5.0, hsnCode = "", unit = "PCS", minStock = 2.0, maxStock = 100.0,
                openingStock = 0.0, batchNumber = "", expiryDateMs = 0L, serialNumber = "", variantSummary = "",
                variants = listOf(
                    ProductVariantDraft(variantName = "M", sku = "TEE-M", purchasePrice = 100.0, sellingPrice = 250.0, mrp = 300.0, stockQty = 10.0),
                    ProductVariantDraft(variantName = "L", sku = "TEE-L", purchasePrice = 100.0, sellingPrice = 250.0, mrp = 300.0, stockQty = 5.0)
                )
            )
        ).getOrThrow()
        val vM = db.productVariantDao().getActiveForProduct(prod.id).first { it.variantName == "M" }

        val supplier = invRepo.saveSupplier(
            orgId, branchId, ownerEntity,
            SupplierInput(
                name = "Textile Hub", contactPerson = "Kiran", phone = "9888877766",
                email = "hi@textile.test", address = "Surat", gstin = "24ABCDE1234F1Z5",
                category = "Apparel", creditTermsDays = 30, openingBalance = 0.0
            )
        ).getOrThrow()

        val po = invRepo.createPurchaseOrder(
            orgId, branchId, "BR01", ownerEntity, supplier,
            lines = listOf(
                PoLineDraft(
                    productId = prod.id, productName = prod.name, orderedQty = 10.0, unitCost = 140.0,
                    batchNumber = "LOT-1", variantId = vM.id, variantName = vM.variantName
                )
            ),
            notes = "Restock",
            supplierInvoiceNo = "SUP-INV-1",
            taxAmount = 70.0,
            discountAmount = 20.0
        ).getOrThrow()
        assertEquals(1450.0, po.totalAmount, 0.01)

        val poItem = db.purchaseOrderDao().getItems(po.id).first()
        // Partial GRN: receive 4 of 10 at actual cost 140
        invRepo.receivePurchaseOrder(
            orgId, branchId, ownerEntity, po.id,
            receiptLines = listOf(GrnLineInput(poItem.id, receivedQty = 4.0, unitCost = 140.0, batchNumber = "LOT-1A")),
            supplierInvoiceNo = "SUP-INV-1A"
        ).getOrThrow()

        val poAfter = db.purchaseOrderDao().getById(po.id)!!
        assertEquals("PARTIAL", poAfter.status)
        val vMAfter = db.productVariantDao().getById(vM.id)!!
        assertEquals(14.0, vMAfter.stockQty, 0.01)
        // Weighted avg for vM: (10*100 + 4*140)/14 = 1560/14 = 111.43
        assertEquals(111.43, vMAfter.purchasePrice, 0.01)
        // Parent stock = sum of variants = 14 + 5 = 19
        assertEquals(19.0, db.productDao().getById(prod.id)!!.stockQty, 0.01)
        assertTrue(db.productDao().observePriceHistory(prod.id).first().isNotEmpty())

        // Partial GRN: 4 of 10 units = 560 + 40% of (tax 70 - disc 20) = 580.0
        assertEquals(580.0, db.supplierDao().getSupplierBalance(orgId, supplier.id), 0.01)

        // FIFO payment allocation & reversal recalculation
        invRepo.recordSupplierPayment(orgId, branchId, ownerEntity, supplier, 580.0, "BANK", "Part pay").getOrThrow()
        assertEquals(580.0, db.purchaseOrderDao().getById(po.id)!!.paidAmount, 0.01)
        val payLedger = db.supplierDao().getLedgerBySupplierAsc(orgId, supplier.id).first { it.entryType == "PAYMENT" }
        invRepo.reverseSupplierLedgerEntry(orgId, branchId, ownerEntity, payLedger.id, "Bounced NEFT").getOrThrow()
        assertEquals(0.0, db.purchaseOrderDao().getById(po.id)!!.paidAmount, 0.01)

        // Complete remaining 6 of 10 units -> cumulative GRN payable must equal PO total 1450.0
        invRepo.receivePurchaseOrder(
            orgId, branchId, ownerEntity, po.id,
            receiptLines = listOf(GrnLineInput(poItem.id, receivedQty = 6.0, unitCost = 140.0, batchNumber = "LOT-1B")),
            supplierInvoiceNo = "SUP-INV-1B"
        ).getOrThrow()
        assertEquals("RECEIVED", db.purchaseOrderDao().getById(po.id)!!.status)
        assertEquals(1450.0, db.supplierDao().getSupplierBalance(orgId, supplier.id), 0.01)

        // Purchase return reduces variant + parent stock & supplier balance
        invRepo.recordPurchaseReturn(
            orgId, branchId, ownerEntity, supplier,
            lines = listOf(PurchaseReturnLineInput(prod.id, variantId = vM.id, qty = 2.0, unitCost = 140.0)),
            reason = "Stitching defect",
            poNumber = po.poNumber
        ).getOrThrow()
        assertEquals(18.0, db.productVariantDao().getById(vM.id)!!.stockQty, 0.01)
        assertEquals(23.0, db.productDao().getById(prod.id)!!.stockQty, 0.01)
        // Balance: 1450 (full GRN incl. tax-disc) - 280 (return) = 1170
        assertEquals(1170.0, db.supplierDao().getSupplierBalance(orgId, supplier.id), 0.01)
    }

    @Test
    fun backupIncludesDrawerMovementsMultiPoReversalAndNonPaymentReversalExcluded() = runTest {
        assertTrue(
            "cash_drawer_movements must be in backup ORG_SCOPED_TABLES",
            "cash_drawer_movements" in com.example.core.security.EncryptedBackupEngine.ORG_SCOPED_TABLES
        )

        // Reversing a non-payment credit ADJUSTMENT with paymentMode=CASH must NOT reduce drawer cash collections
        val openedAt = System.currentTimeMillis() - 60_000L
        val session = financeRepo.openCashDrawer(orgId, branchId, owner, openingFloat = 500.0, notes = "Test", nowMs = openedAt).getOrThrow()
        val cust = custRepo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Dev", phone = "9777766655", openingBalance = 400.0)
        ).getOrThrow()
        custRepo.recordAdjustment(orgId, branchId, owner, cust.id, "ADJUSTMENT", isDebit = false, amount = 100.0, note = "Goodwill", paymentMode = "CASH").getOrThrow()
        val adjEntry = db.creditLedgerDao().getAllAsc(orgId).first { it.entryType == "ADJUSTMENT" }
        custRepo.reverseLedgerEntry(orgId, branchId, owner, adjEntry.id, "Undo goodwill").getOrThrow()

        val live = financeRepo.computeLiveCashSnapshot(session)
        assertEquals(0.0, live.cashCollections, 0.01)
        assertEquals(500.0, live.expectedCash, 0.01)

        // Multi-PO FIFO payment reversal rolls back paidAmount on BOTH POs
        val prod = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            ProductInput(
                name = "Tea Box", sku = "TEA-1", barcode = "", imageUri = "",
                categoryName = "Beverage", brandName = "Z", supplierId = "", description = "",
                purchasePrice = 100.0, sellingPrice = 150.0, wholesalePrice = 140.0, mrp = 160.0,
                taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 1.0, maxStock = 50.0,
                openingStock = 0.0, batchNumber = "", expiryDateMs = 0L, serialNumber = "", variantSummary = ""
            )
        ).getOrThrow()
        val sup = invRepo.saveSupplier(
            orgId, branchId, ownerEntity,
            SupplierInput(
                name = "Leaf Co", contactPerson = "R", phone = "9666655544",
                email = "", address = "", gstin = "", category = "Beverage",
                creditTermsDays = 15, openingBalance = 0.0
            )
        ).getOrThrow()
        val po1 = invRepo.createPurchaseOrder(
            orgId, branchId, "BR01", ownerEntity, sup,
            listOf(PoLineDraft(prod.id, prod.name, 3.0, 100.0)), "PO1"
        ).getOrThrow()
        val po2 = invRepo.createPurchaseOrder(
            orgId, branchId, "BR01", ownerEntity, sup,
            listOf(PoLineDraft(prod.id, prod.name, 2.0, 100.0)), "PO2"
        ).getOrThrow()
        invRepo.recordSupplierPayment(orgId, branchId, ownerEntity, sup, 450.0, "BANK", "Combined").getOrThrow()
        assertEquals(300.0, db.purchaseOrderDao().getById(po1.id)!!.paidAmount, 0.01)
        assertEquals(150.0, db.purchaseOrderDao().getById(po2.id)!!.paidAmount, 0.01)

        val payRow = db.supplierDao().getLedgerBySupplierAsc(orgId, sup.id).first { it.entryType == "PAYMENT" }
        invRepo.reverseSupplierLedgerEntry(orgId, branchId, ownerEntity, payRow.id, "Reversed combined").getOrThrow()
        assertEquals(0.0, db.purchaseOrderDao().getById(po1.id)!!.paidAmount, 0.01)
        assertEquals(0.0, db.purchaseOrderDao().getById(po2.id)!!.paidAmount, 0.01)
    }

    @Test
    fun supplierArchiveRestoreDuplicateGuardAndAgeingWork() = runTest {
        val sup = invRepo.saveSupplier(
            orgId, branchId, ownerEntity,
            SupplierInput(
                name = "Fresh Dairy", contactPerson = "A", phone = "9012345678",
                email = "", address = "", gstin = "27AABCU9603R1ZM",
                category = "Dairy", creditTermsDays = 10, openingBalance = 0.0
            )
        ).getOrThrow()

        // Duplicate phone/GSTIN blocked
        val dupPhone = invRepo.saveSupplier(
            orgId, branchId, ownerEntity,
            SupplierInput(
                name = "Other Dairy", contactPerson = "B", phone = "9012345678",
                email = "", address = "", gstin = "", category = "Dairy",
                creditTermsDays = 10, openingBalance = 0.0
            )
        )
        assertTrue(dupPhone.isFailure)

        // Archive & restore
        invRepo.archiveSupplier(orgId, branchId, ownerEntity, sup).getOrThrow()
        assertTrue(db.supplierDao().getAllByOrg(orgId).first { it.id == sup.id }.status == "ARCHIVED")
        invRepo.restoreSupplier(orgId, branchId, ownerEntity, sup.id).getOrThrow()
        assertTrue(db.supplierDao().getAllByOrg(orgId).first { it.id == sup.id }.status == "ACTIVE")

        // Supplier ageing computes balance & overdue summary
        val entries = db.supplierDao().getLedgerBySupplierAsc(orgId, sup.id)
        val (_, map) = SupplierAgeingCalculator.computePerSupplier(listOf(sup), entries)
        assertTrue(map.isEmpty() || map[sup.id]?.overdueAmount == 0.0)
    }

    @Test
    fun duplicateVariantSkuNonZeroVariantRemovalAndCsvDetailedImport() = runTest {
        // Duplicate variant SKU rejected
        val dupVar = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            ProductInput(
                name = "Cap", sku = "CAP-P", barcode = "", imageUri = "",
                categoryName = "Acc", brandName = "X", supplierId = "", description = "",
                purchasePrice = 50.0, sellingPrice = 100.0, wholesalePrice = 90.0, mrp = 100.0,
                taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 1.0, maxStock = 50.0,
                openingStock = 0.0, batchNumber = "", expiryDateMs = 0L, serialNumber = "", variantSummary = "",
                variants = listOf(
                    ProductVariantDraft(variantName = "Red", sku = "SAME-SKU", purchasePrice = 50.0, sellingPrice = 100.0),
                    ProductVariantDraft(variantName = "Blue", sku = "SAME-SKU", purchasePrice = 50.0, sellingPrice = 100.0)
                )
            )
        )
        assertTrue(dupVar.isFailure)

        // Create product with 1 non-zero variant, then attempt saving with variant removed -> blocked
        val saved = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            ProductInput(
                name = "Bottle", sku = "BTL-P", barcode = "", imageUri = "",
                categoryName = "Home", brandName = "X", supplierId = "", description = "",
                purchasePrice = 50.0, sellingPrice = 100.0, wholesalePrice = 90.0, mrp = 100.0,
                taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 1.0, maxStock = 50.0,
                openingStock = 0.0, batchNumber = "", expiryDateMs = 0L, serialNumber = "", variantSummary = "",
                variants = listOf(
                    ProductVariantDraft(variantName = "500ml", sku = "BTL-500", purchasePrice = 50.0, sellingPrice = 100.0, stockQty = 5.0)
                )
            )
        ).getOrThrow()

        val removeStocked = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            ProductInput(
                existingId = saved.id,
                name = "Bottle", sku = "BTL-P", barcode = "", imageUri = "",
                categoryName = "Home", brandName = "X", supplierId = "", description = "",
                purchasePrice = 50.0, sellingPrice = 100.0, wholesalePrice = 90.0, mrp = 100.0,
                taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 1.0, maxStock = 50.0,
                openingStock = 0.0, batchNumber = "", expiryDateMs = 0L, serialNumber = "", variantSummary = "",
                variants = emptyList()
            )
        )
        assertTrue(removeStocked.isFailure)

        // CSV detailed import reports imported, skipped, and reasons
        val csv = """
            name,sku,barcode,category,brand,purchase_price,selling_price,mrp,tax_rate,unit,hsn,min_stock,opening_stock
            Good Item,CSV-1,,General,Brand,10,20,25,5,PCS,,2,5
            Bad Row,BTL-P,,General,Brand,10,20,25,5,PCS,,2,5
            Short,SH
        """.trimIndent()
        val res = invRepo.importProductsCsvDetailed(orgId, branchId, ownerEntity, csv).getOrThrow()
        assertEquals(1, res.imported)
        assertEquals(2, res.skipped)
        assertTrue(res.reasons.isNotEmpty())
    }
}
