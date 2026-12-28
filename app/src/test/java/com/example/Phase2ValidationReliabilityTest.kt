package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.automation.OverdueChargeCalculator
import com.example.core.automation.UpiLinkBuilder
import com.example.core.config.AutomationSettings
import com.example.core.config.OverdueChargeMode
import com.example.core.data.ActivityRepository
import com.example.core.data.AnalyticsSnapshot
import com.example.core.data.BillSplitCalculator
import com.example.core.data.CartJsonCodec
import com.example.core.data.CartLine
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.DiningOrderLine
import com.example.core.data.DiscountType
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.FinanceRepository
import com.example.core.data.InventoryRepository
import com.example.core.data.LOCAL_ONLY_OWNER_UID
import com.example.core.data.LoyaltyRepository
import com.example.core.data.OperationsRepository
import com.example.core.data.PoLineDraft
import com.example.core.data.PosPricingEngine
import com.example.core.data.ProductInput
import com.example.core.data.ProductVariantDraft
import com.example.core.data.ReportPeriod
import com.example.core.data.RestaurantRepository
import com.example.core.data.SupplierInput
import com.example.core.data.round2
import com.example.core.database.BranchEntity
import com.example.core.database.BranchTransferEntity
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.DiningOrderEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.KotTicketEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.PricingRuleEntity
import com.example.core.database.RecordActivityEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.PeriodSalesMetrics
import com.example.core.database.TopProductStat
import com.example.core.datastore.AppPreferences
import com.example.core.domain.PricingRuleEngine
import com.example.core.domain.StoreContext
import com.example.core.domain.UomConversionHelper
import com.example.core.security.EncryptedBackupEngine
import com.example.core.util.NexusFormatters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2ValidationReliabilityTest {

    private lateinit var ctx: Context
    private lateinit var db: RetailCoreDatabase
    private lateinit var prefs: AppPreferences
    private lateinit var invRepo: InventoryRepository
    private lateinit var custRepo: CustomerRepository
    private lateinit var restRepo: RestaurantRepository
    private lateinit var loyaltyRepo: LoyaltyRepository
    private lateinit var opsRepo: OperationsRepository
    private lateinit var finRepo: FinanceRepository
    private lateinit var activityRepo: ActivityRepository

    private val orgA = "org_p2_a"
    private val orgB = "org_p2_b"
    private val branchA1 = "br_p2_a1"
    private val branchA2 = "br_p2_a2"
    private val branchB = "br_p2_b"

    private val ownerA = EmployeeEntity(
        id = "emp_p2_a", orgId = orgA, branchId = branchA1, displayName = "Owner A",
        role = "OWNER", pinSalt = "s", pinHash = "h", active = true, createdAtMs = 1L, updatedAtMs = 1L
    )
    private val ownerAProxy = EmployeeEntityProxy(ownerA.id, ownerA.displayName, ownerA.role)

    private val ownerB = EmployeeEntity(
        id = "emp_p2_b", orgId = orgB, branchId = branchB, displayName = "Owner B",
        role = "OWNER", pinSalt = "s", pinHash = "h", active = true, createdAtMs = 1L, updatedAtMs = 1L
    )
    private val ownerBProxy = EmployeeEntityProxy(ownerB.id, ownerB.displayName, ownerB.role)

    private fun baseOrg(id: String, name: String) = OrganisationEntity(
        id = id, ownerUid = LOCAL_ONLY_OWNER_UID, businessName = name, businessType = "GENERAL_RETAIL",
        currencyCode = "INR", taxScheme = "GST", defaultLanguage = "en", createdAtMs = 1L, updatedAtMs = 1L
    )

    private fun baseBranch(id: String, orgId: String, code: String) = BranchEntity(
        id = id, orgId = orgId, branchCode = code, name = "Branch $code", active = true, createdAtMs = 1L, updatedAtMs = 1L
    )

    private fun prodInput(
        existingId: String? = null,
        name: String = "T-Shirt",
        sku: String = "TSH-1",
        openingStock: Double = 20.0,
        variants: List<ProductVariantDraft> = emptyList()
    ) = ProductInput(
        existingId = existingId, name = name, sku = sku, barcode = sku, imageUri = "",
        categoryName = "Apparel", brandName = "", supplierId = "", description = "",
        purchasePrice = 100.0, sellingPrice = 200.0, wholesalePrice = 180.0, mrp = 250.0,
        taxRatePercent = 5.0, hsnCode = "", unit = "PCS", minStock = 2.0, maxStock = 500.0,
        openingStock = openingStock, batchNumber = "", expiryDateMs = 0L, serialNumber = "",
        variantSummary = "", variants = variants
    )

    @Before
    fun setup() = runTest {
        ctx = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = AppPreferences(ctx)
        invRepo = InventoryRepository(db)
        custRepo = CustomerRepository(db)
        restRepo = RestaurantRepository(db)
        loyaltyRepo = LoyaltyRepository(db)
        opsRepo = OperationsRepository(db, prefs)
        finRepo = FinanceRepository(db)
        activityRepo = ActivityRepository(db)

        db.organisationDao().upsert(baseOrg(orgA, "Store A"))
        db.organisationDao().upsert(baseOrg(orgB, "Store B"))
        db.branchDao().upsert(baseBranch(branchA1, orgA, "A1"))
        db.branchDao().upsert(baseBranch(branchA2, orgA, "A2"))
        db.branchDao().upsert(baseBranch(branchB, orgB, "B1"))
        db.employeeDao().upsert(ownerA)
        db.employeeDao().upsert(ownerB)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun backupRoundTrip_includesProductVariants_andHandlesLegacyMissingVariants() = runTest {
        val product = invRepo.saveProduct(
            orgA, branchA1, ownerA,
            prodInput(
                variants = listOf(
                    ProductVariantDraft(variantName = "Small", sku = "TSH-S", stockQty = 5.0, sellingPrice = 190.0),
                    ProductVariantDraft(variantName = "Large", sku = "TSH-L", stockQty = 8.0, sellingPrice = 210.0)
                )
            )
        ).getOrThrow()

        val (tablesJson, count) = EncryptedBackupEngine.dumpOrgTables(db.openHelper.readableDatabase, orgA)
        assertEquals(2, tablesJson.getJSONArray("product_variants").length())

        val (archive, _) = EncryptedBackupEngine.encrypt(orgA, tablesJson, count, "passWord#99")
        val decrypted = EncryptedBackupEngine.decryptAndVerify(archive, "passWord#99")

        // Delete variants locally, then restore live (with ownerA still in employees table!)
        db.openHelper.writableDatabase.execSQL("DELETE FROM product_variants WHERE org_id = ?", arrayOf(orgA))
        assertTrue(invRepo.getVariantsForProduct(product.id).isEmpty())

        EncryptedBackupEngine.restoreOrgTables(db.openHelper.writableDatabase, decrypted, expectedOrgId = orgA)
        val restored = invRepo.getVariantsForProduct(product.id)
        assertEquals(2, restored.size)
        assertEquals(setOf("Small", "Large"), restored.map { it.variantName }.toSet())

        // Legacy backup without product_variants restores safely
        val legacyJson = JSONObject(tablesJson.toString()).apply { remove("product_variants") }
        val (legacyArchive, _) = EncryptedBackupEngine.encrypt(orgA, legacyJson, count, "passWord#99")
        val legacyDecrypted = EncryptedBackupEngine.decryptAndVerify(legacyArchive, "passWord#99")
        EncryptedBackupEngine.restoreOrgTables(db.openHelper.writableDatabase, legacyDecrypted, expectedOrgId = orgA)
    }

    @Test
    fun restaurant_collisionSafeNumbering_roundedTotals_andCrossOrgGuards() = runTest {
        val tA1 = restRepo.saveTable(orgA, branchA1, "T1", "Main", 4).getOrThrow()
        val tA2 = restRepo.saveTable(orgA, branchA1, "T2", "Main", 4).getOrThrow()
        val tB1 = restRepo.saveTable(orgB, branchB, "T1", "Main", 4).getOrThrow()

        val datePrefix = NexusFormatters.formatOrderDatePrefix(System.currentTimeMillis())
        db.diningOrderDao().upsert(
            DiningOrderEntity(
                id = "ord_gap_10", orgId = orgA, branchId = branchA1,
                orderNo = "ORD-$datePrefix-010", createdAtMs = 1L, updatedAtMs = 1L
            )
        )
        db.kotDao().upsertTicket(
            KotTicketEntity(
                id = "kot_gap_7", orgId = orgA, branchId = branchA1, diningOrderId = "ord_gap_10",
                kotNo = "KOT-$datePrefix-007", orderType = "DINE_IN", tableLabel = "T1",
                station = "KITCHEN", status = "NEW", waiterName = "W", createdAtMs = 1L, updatedAtMs = 1L
            )
        )

        val order = restRepo.openOrGetOrderForTable(orgA, branchA1, tA1.id, 2, "Owner A").getOrThrow()
        assertEquals("ORD-$datePrefix-011", order.orderNo)

        val tickets = restRepo.dispatchKotForOrder(
            orgId = orgA, branchId = branchA1, orderId = order.id,
            orderType = "DINE_IN", tableId = tA1.id, tableLabel = tA1.label,
            guestCount = 2, waiterName = "Owner A",
            lines = listOf(DiningOrderLine(productId = "p1", productName = "Tea", unitPrice = 0.1, qty = 3.0))
        ).getOrThrow()
        assertEquals("KOT-$datePrefix-008", tickets.single().kotNo)

        val updatedOrder = db.diningOrderDao().getById(order.id)!!
        assertEquals(0.3, updatedOrder.subtotal, 0.0)
        assertEquals(0.3, updatedOrder.grandTotal, 0.0)

        // Cross-org checks
        assertTrue(restRepo.saveTable(orgA, branchA1, "T9", "Main", 4, existingId = tB1.id).isFailure)
        assertTrue(restRepo.deleteTable(tB1.id, expectedOrgId = orgA).isFailure)
        assertTrue(restRepo.transferTable(tA1.id, tB1.id).isFailure)
        val orderA2 = restRepo.openOrGetOrderForTable(orgA, branchA1, tA2.id, 2, "Owner A").getOrThrow()
        assertTrue(restRepo.mergeTables(tA1.id, tB1.id).isFailure)
        assertTrue(orderA2.id.isNotBlank())
    }

    @Test
    fun domainCalculators_sanitizeNonFiniteFloats() {
        assertEquals(0.0, round2(Double.NaN), 0.0)
        assertEquals(0.0, round2(Double.POSITIVE_INFINITY), 0.0)

        val totals = PosPricingEngine.compute(
            lines = listOf(
                CartLine("p1", "Bad", qty = Double.NaN, unitPrice = Double.POSITIVE_INFINITY, taxRatePercent = Double.NaN, discountValue = Double.POSITIVE_INFINITY)
            ),
            invoiceDiscountType = DiscountType.PERCENT,
            invoiceDiscountValue = Double.NaN
        )
        assertEquals(0.0, totals.grandTotal, 0.0)
        assertEquals(0.0, totals.taxTotal, 0.0)

        val encoded = JSONArray()
            .put(JSONObject().put("productId", " ").put("qty", 1.0))
            .put(JSONObject().put("productId", "p1").put("qty", -5.0).put("unitPrice", "NaN").put("conversionFactor", 0.0))
            .toString()
        val decoded = CartJsonCodec.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals(1.0, decoded.single().qty, 0.0)
        assertEquals(0.0, decoded.single().unitPrice, 0.0)
        assertEquals(1.0, decoded.single().conversionFactor, 0.0)

        assertEquals(listOf(0.0, 0.0), BillSplitCalculator.splitEqual(Double.NaN, 2))
        assertTrue(BillSplitCalculator.suggestCashTenders(Double.POSITIVE_INFINITY).isEmpty())
        assertEquals(0.0, UomConversionHelper.toStockQty(Double.NaN, 12.0), 0.0)
        assertEquals(0.0, UomConversionHelper.effectivePrice(Double.POSITIVE_INFINITY, 10.0, Double.NaN), 0.0)
        assertEquals("", UpiLinkBuilder.buildPayUri("shop@upi", "Shop", Double.NaN))
        assertEquals("", UpiLinkBuilder.buildPayUri("shop@upi", "Shop", Double.POSITIVE_INFINITY))

        val badRule = PricingRuleEntity(
            id = "r1", orgId = orgA, title = "NaN", discountValue = Double.NaN,
            createdAtMs = 1L, updatedAtMs = 1L
        )
        assertTrue(!PricingRuleEngine.isRuleEligible(badRule, "REGULAR", 1.0, 100.0, 10L))

        val cust = CustomerEntity(
            id = "c1", orgId = orgA, customerCode = "C-001", name = "A", phone = "", createdAtMs = 1L, updatedAtMs = 1L
        )
        val overduePreview = OverdueChargeCalculator.previewForCustomer(
            customer = cust,
            entriesAsc = listOf(
                CreditLedgerEntity(
                    id = "e1", idempotencyKey = "k1", orgId = orgA, branchId = branchA1,
                    customerId = "c1", customerName = "A", entryType = "SALE_CREDIT", refId = "INV1",
                    debit = Double.NaN, credit = 0.0, dueDateMs = 1L,
                    employeeId = ownerA.id, employeeName = ownerA.displayName, createdAtMs = 1L
                )
            ),
            settings = AutomationSettings(
                overdueMode = OverdueChargeMode.BOTH,
                overdueFlatFee = Double.POSITIVE_INFINITY,
                overduePercentRate = Double.NaN,
                overdueMaxCap = Double.NaN
            ),
            nowMs = 999_999_999_999L
        )
        assertEquals(0.0, overduePreview.eligibleOverdueAmount, 0.0)
        assertEquals(0.0, overduePreview.cappedTotal, 0.0)
    }

    @Test
    fun csvImport_poLedgerLookup_transferNumbering_andLoyaltyGuards() = runTest {
        val csv = """
            name,sku,barcode,category,brand,purchasePrice,sellingPrice,mrp,taxRate,hsn,unit,minStock,stockQty
            Valid Item,VAL-1,VAL-1,Gen,,10,20,25,5,,PCS,2,10
            NaN Price,NAN-1,NAN-1,Gen,,10,NaN,25,5,,PCS,2,10
            Inf Stock,INF-1,INF-1,Gen,,10,20,25,5,,PCS,2,Infinity
            Neg Price,NEG-1,NEG-1,Gen,,-5,20,25,5,,PCS,2,10
            Bad Tax,TAX-1,TAX-1,Gen,,10,20,25,150,,PCS,2,10
        """.trimIndent()
        val imported = invRepo.importProductsCsv(orgA, branchA1, ownerA, csv).getOrThrow()
        assertEquals(1, imported)

        // loadPoDetailForLedger must NOT return another org's PO by ID
        val prodB = invRepo.saveProduct(orgB, branchB, ownerB, prodInput(sku = "PB-1")).getOrThrow()
        val supB = invRepo.saveSupplier(
            orgB, branchB, ownerB,
            SupplierInput(
                name = "Sup B", contactPerson = "", phone = "9999900099", email = "",
                address = "", gstin = "", category = "Gen", creditTermsDays = 15, openingBalance = 0.0
            )
        ).getOrThrow()
        val poB = invRepo.createPurchaseOrder(
            orgB, branchB, "B1", ownerB, supB, listOf(PoLineDraft(prodB.id, prodB.name, 1.0, 10.0)), "B PO"
        ).getOrThrow()
        assertNull(invRepo.loadPoDetailForLedger(orgA, poB.id))

        // Branch transfer numbering handles gaps
        val prodA = invRepo.saveProduct(orgA, branchA1, ownerA, prodInput(sku = "PA-1", openingStock = 20.0)).getOrThrow()
        db.branchTransferDao().insert(
            BranchTransferEntity(
                id = "trf_gap", orgId = orgA, transferNo = "TR-A1-00009",
                fromBranchId = branchA1, fromBranchName = "A1", toBranchId = branchA2, toBranchName = "A2",
                productId = prodA.id, productName = prodA.name, sku = prodA.sku, qty = 1.0,
                unitCost = 100.0, employeeId = ownerA.id, employeeName = ownerA.displayName, createdAtMs = 1L
            )
        )
        val tr = opsRepo.transferStockBetweenBranches(orgA, ownerAProxy, branchA1, branchA2, prodA.id, 2.0).getOrThrow()
        assertEquals("TR-A1-00010", tr.transferNo)

        // Loyalty: same-ms return reversals and adjustments succeed with unique keys, NaN rejected, cross-org rejected
        val custA = custRepo.saveCustomer(orgA, branchA1, ownerAProxy, CustomerInput(name = "Loyal A", phone = "9876500111")).getOrThrow()
        val custB = custRepo.saveCustomer(orgB, branchB, ownerBProxy, CustomerInput(name = "Loyal B", phone = "9876500222")).getOrThrow()
        loyaltyRepo.earnPointsForSale(orgA, branchA1, ownerAProxy, custA.id, custA.name, 1000.0, "INV-1").getOrThrow()

        val sameMs = 1_767_300_000_000L
        assertTrue(loyaltyRepo.reversePointsForReturn(orgA, branchA1, ownerAProxy, custA.id, custA.name, "INV-1", Double.NaN, sameMs).isFailure)
        loyaltyRepo.reversePointsForReturn(orgA, branchA1, ownerAProxy, custA.id, custA.name, "INV-1", 100.0, sameMs).getOrThrow()
        loyaltyRepo.reversePointsForReturn(orgA, branchA1, ownerAProxy, custA.id, custA.name, "INV-1", 100.0, sameMs).getOrThrow()
        loyaltyRepo.adjustPoints(orgA, branchA1, ownerAProxy, custA, 5, "bonus 1").getOrThrow()
        loyaltyRepo.adjustPoints(orgA, branchA1, ownerAProxy, custA, 5, "bonus 2").getOrThrow()

        val entries = db.loyaltyLedgerDao().getByCustomerAsc(orgA, custA.id)
        assertEquals(5, entries.size)
        assertEquals(5, entries.map { it.idempotencyKey }.toSet().size)

        assertTrue(loyaltyRepo.issueOrReissueCard(orgA, branchA1, ownerAProxy, custB).isFailure)
        assertTrue(loyaltyRepo.adjustPoints(orgA, branchA1, ownerAProxy, custB, 5, "hijack").isFailure)

        // Pharmacy cross-org check
        assertTrue(
            opsRepo.logPharmacyDispense(orgA, branchA1, ownerAProxy, prodB, "H", "B1", 0L, "Dr X", "RX1").isFailure
        )

        // Activity delete cross-org check
        val actA = activityRepo.addActivity(
            StoreContext(orgA, branchA1, "A1", ownerA),
            RecordActivityEntity.ENTITY_CUSTOMER, custA.id, RecordActivityEntity.TYPE_NOTE, "note"
        ).getOrThrow()
        assertTrue(activityRepo.deleteActivity(actA.id, expectedOrgId = orgB).isFailure)
        assertTrue(activityRepo.deleteActivity(actA.id, expectedOrgId = orgA).isSuccess)

        // Analytics CSV escaping preserves quotes & commas
        val csvOut = finRepo.exportAnalyticsCsv(
            AnalyticsSnapshot(
                period = ReportPeriod.TODAY,
                metrics = PeriodSalesMetrics(grossSales = 100.0, taxTotal = 5.0, costTotal = 50.0, billCount = 1),
                totalExpenses = 10.0,
                expenseCategories = emptyList(),
                paymentSplits = emptyList(),
                topProducts = listOf(TopProductStat("p1", "Coffee, \"Dark Roast\"", 2.0, 100.0)),
                trend = emptyList()
            )
        )
        assertTrue(csvOut.contains("\"Coffee, \"\"Dark Roast\"\"\",2.0,100.0"))
        assertNotEquals("", csvOut)
        assertTrue(invRepo.observeProducts(orgA).first().any { it.sku == "VAL-1" })
    }
}
