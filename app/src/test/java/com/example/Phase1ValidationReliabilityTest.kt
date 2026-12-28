package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.cloud.CloudSyncBackend
import com.example.core.data.ActivityRepository
import com.example.core.data.BusinessSetupInput
import com.example.core.data.CartLine
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.DiscountType
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.FinanceRepository
import com.example.core.data.InventoryRepository
import com.example.core.data.LOCAL_ONLY_OWNER_UID
import com.example.core.data.LoyaltyRepository
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PoLineDraft
import com.example.core.data.PosRepository
import com.example.core.data.PricingRuleInput
import com.example.core.data.PricingRulesRepository
import com.example.core.data.ProductInput
import com.example.core.data.ProductUomDraft
import com.example.core.data.RetailCoreRepository
import com.example.core.data.SupplierInput
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.RecordActivityEntity
import com.example.core.datastore.AppPreferences
import com.example.core.domain.DocumentLifecycleController
import com.example.core.domain.StoreContext
import com.example.core.security.EncryptedBackupEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets

private class NoOpCloudBackend : CloudSyncBackend {
    override val providerName: String = "noop"
    override suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
    override suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
    override suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String): Result<Unit> = Result.success(Unit)
    override suspend fun upsertBranch(branch: BranchEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
    override suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
    override suspend fun fetchUserOrgId(userId: String): Result<String?> = Result.success(null)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase1ValidationReliabilityTest {

    private lateinit var ctx: Context
    private lateinit var db: RetailCoreDatabase
    private lateinit var prefs: AppPreferences
    private lateinit var coreRepo: RetailCoreRepository
    private lateinit var invRepo: InventoryRepository
    private lateinit var custRepo: CustomerRepository
    private lateinit var posRepo: PosRepository
    private lateinit var finRepo: FinanceRepository
    private lateinit var loyaltyRepo: LoyaltyRepository
    private lateinit var pricingRepo: PricingRulesRepository
    private lateinit var activityRepo: ActivityRepository

    private val orgA = "org_p1_a"
    private val orgB = "org_p1_b"
    private val branchA = "br_p1_a"
    private val branchB = "br_p1_b"

    private val ownerA = EmployeeEntity(
        id = "emp_a",
        orgId = orgA,
        branchId = branchA,
        displayName = "Owner A",
        role = "OWNER",
        pinSalt = "s",
        pinHash = "h",
        active = true,
        createdAtMs = 1L,
        updatedAtMs = 1L
    )
    private val ownerAProxy = EmployeeEntityProxy(ownerA.id, ownerA.displayName, ownerA.role)

    private val ownerB = EmployeeEntity(
        id = "emp_b",
        orgId = orgB,
        branchId = branchB,
        displayName = "Owner B",
        role = "OWNER",
        pinSalt = "s",
        pinHash = "h",
        active = true,
        createdAtMs = 1L,
        updatedAtMs = 1L
    )
    private val ownerBProxy = EmployeeEntityProxy(ownerB.id, ownerB.displayName, ownerB.role)

    private fun baseOrg(id: String, name: String) = OrganisationEntity(
        id = id,
        ownerUid = LOCAL_ONLY_OWNER_UID,
        businessName = name,
        businessType = "GENERAL_RETAIL",
        currencyCode = "INR",
        taxScheme = "GST",
        gstin = "",
        phone = "",
        address = "",
        defaultLanguage = "en",
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    private fun baseBranch(id: String, orgId: String, code: String) = BranchEntity(
        id = id,
        orgId = orgId,
        branchCode = code,
        name = "Main Branch",
        address = "",
        phone = "",
        active = true,
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    private fun productInput(
        existingId: String? = null,
        name: String = "Rice Bag",
        sku: String = "RICE-1",
        purchasePrice: Double = 50.0,
        sellingPrice: Double = 80.0,
        openingStock: Double = 20.0,
        taxRatePercent: Double = 5.0,
        uoms: List<ProductUomDraft> = emptyList()
    ) = ProductInput(
        existingId = existingId,
        name = name,
        sku = sku,
        barcode = sku,
        imageUri = "",
        categoryName = "Grocery",
        brandName = "",
        supplierId = "",
        description = "",
        purchasePrice = purchasePrice,
        sellingPrice = sellingPrice,
        wholesalePrice = 0.0,
        mrp = sellingPrice,
        taxRatePercent = taxRatePercent,
        hsnCode = "",
        unit = "PCS",
        minStock = 2.0,
        maxStock = 200.0,
        openingStock = openingStock,
        batchNumber = "",
        expiryDateMs = 0L,
        serialNumber = "",
        variantSummary = "",
        uoms = uoms
    )

    @Before
    fun setup() = runTest {
        ctx = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = AppPreferences(ctx)
        coreRepo = RetailCoreRepository(db, NoOpCloudBackend(), prefs)
        invRepo = InventoryRepository(db)
        custRepo = CustomerRepository(db)
        posRepo = PosRepository(db)
        finRepo = FinanceRepository(db)
        loyaltyRepo = LoyaltyRepository(db)
        pricingRepo = PricingRulesRepository(db)
        activityRepo = ActivityRepository(db)

        db.organisationDao().upsert(baseOrg(orgA, "Alpha Store"))
        db.organisationDao().upsert(baseOrg(orgB, "Beta Store"))
        db.branchDao().upsert(baseBranch(branchA, orgA, "A1"))
        db.branchDao().upsert(baseBranch(branchB, orgB, "B1"))
        db.employeeDao().upsert(ownerA)
        db.employeeDao().upsert(ownerB)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun backupRoundTrip_includesV13V14Tables_andHandlesLegacyArchiveAndCorruptInput() = runTest {
        val product = invRepo.saveProduct(
            orgA, branchA, ownerA,
            productInput(
                name = "Sugar",
                sku = "SUG-1",
                uoms = listOf(ProductUomDraft(uom = "BOX", conversionFactor = 10.0, defaultSellingPrice = 750.0))
            )
        ).getOrThrow()

        val rule = pricingRepo.saveRule(
            orgA, branchA, ownerAProxy,
            PricingRuleInput(
                title = "Festive 10%",
                applyOn = "TRANSACTION",
                ruleType = "PERCENT_OFF",
                discountValue = 10.0
            )
        ).getOrThrow()

        val activity = activityRepo.addActivity(
            StoreContext(orgA, branchA, "A1", ownerA),
            RecordActivityEntity.ENTITY_CUSTOMER,
            "cust_1",
            RecordActivityEntity.TYPE_NOTE,
            "Called customer about delivery"
        ).getOrThrow()

        val (tablesJson, count) = EncryptedBackupEngine.dumpOrgTables(db.openHelper.readableDatabase, orgA)
        assertEquals(1, tablesJson.getJSONArray("product_uom_conversions").length())
        assertEquals(1, tablesJson.getJSONArray("pricing_rules").length())
        assertEquals(1, tablesJson.getJSONArray("record_activities").length())

        val (archive, _) = EncryptedBackupEngine.encrypt(orgA, tablesJson, count, "strongPass123!")
        val decrypted = EncryptedBackupEngine.decryptAndVerify(archive, "strongPass123!")

        // Wipe orgA rows and verify v13-v14 tables are gone, then restore into the org shell
        coreRepo.deleteBusiness(db.organisationDao().getById(orgA)!!, ownerA).getOrThrow()
        assertTrue(invRepo.getUomsForProduct(product.id).isEmpty())
        assertTrue(pricingRepo.getActive(orgA).isEmpty())
        assertTrue(activityRepo.observeForRecord(orgA, RecordActivityEntity.ENTITY_CUSTOMER, "cust_1").first().isEmpty())

        db.organisationDao().upsert(baseOrg(orgA, "Alpha Store"))
        EncryptedBackupEngine.restoreOrgTables(db.openHelper.writableDatabase, decrypted, expectedOrgId = orgA)
        db.employeeDao().upsert(ownerA)
        assertEquals(1, invRepo.getUomsForProduct(product.id).size)
        assertEquals(rule.id, pricingRepo.getActive(orgA).single().id)
        assertEquals(activity.id, activityRepo.observeForRecord(orgA, RecordActivityEntity.ENTITY_CUSTOMER, "cust_1").first().single().id)

        // Legacy archive missing v13-v14 keys restores safely
        val legacyJson = JSONObject(tablesJson.toString()).apply {
            remove("product_uom_conversions")
            remove("pricing_rules")
            remove("record_activities")
        }
        val (legacyArchive, _) = EncryptedBackupEngine.encrypt(orgA, legacyJson, count, "strongPass123!")
        val legacyDecrypted = EncryptedBackupEngine.decryptAndVerify(legacyArchive, "strongPass123!")
        EncryptedBackupEngine.restoreOrgTables(db.openHelper.writableDatabase, legacyDecrypted, expectedOrgId = orgA)

        // Corrupt archives fail with clean IllegalArgumentException
        val emptyErr = runCatching { EncryptedBackupEngine.decryptAndVerify(ByteArray(0), "strongPass123!") }.exceptionOrNull()
        assertTrue(emptyErr is IllegalArgumentException)

        val badJsonErr = runCatching {
            EncryptedBackupEngine.decryptAndVerify("not-json".toByteArray(StandardCharsets.UTF_8), "strongPass123!")
        }.exceptionOrNull()
        assertTrue(badJsonErr is IllegalArgumentException)

        val badHeaderErr = runCatching {
            val bad = JSONObject()
                .put("orgId", "")
                .put("recordCount", -1)
                .put("sha256", "short")
                .put("salt", "bad")
                .put("iv", "bad")
                .put("ciphertext", "bad")
            EncryptedBackupEngine.decryptAndVerify(bad.toString().toByteArray(StandardCharsets.UTF_8), "strongPass123!")
        }.exceptionOrNull()
        assertTrue(badHeaderErr is IllegalArgumentException)
    }

    @Test
    fun deleteBusiness_removesV13V14Tables_andKeepsOtherOrgIntact() = runTest {
        val prodA = invRepo.saveProduct(
            orgA, branchA, ownerA,
            productInput(sku = "A-DEL", uoms = listOf(ProductUomDraft(uom = "PACK", conversionFactor = 5.0)))
        ).getOrThrow()
        val prodB = invRepo.saveProduct(
            orgB, branchB, ownerB,
            productInput(sku = "B-KEEP", uoms = listOf(ProductUomDraft(uom = "PACK", conversionFactor = 5.0)))
        ).getOrThrow()

        pricingRepo.saveRule(orgA, branchA, ownerAProxy, PricingRuleInput(title = "Rule A", discountValue = 5.0)).getOrThrow()
        pricingRepo.saveRule(orgB, branchB, ownerBProxy, PricingRuleInput(title = "Rule B", discountValue = 5.0)).getOrThrow()

        activityRepo.addActivity(
            StoreContext(orgA, branchA, "A1", ownerA),
            RecordActivityEntity.ENTITY_CUSTOMER, "cA", RecordActivityEntity.TYPE_NOTE, "Note A"
        ).getOrThrow()
        activityRepo.addActivity(
            StoreContext(orgB, branchB, "B1", ownerB),
            RecordActivityEntity.ENTITY_CUSTOMER, "cB", RecordActivityEntity.TYPE_NOTE, "Note B"
        ).getOrThrow()

        coreRepo.deleteBusiness(db.organisationDao().getById(orgA)!!, ownerA).getOrThrow()

        assertTrue(invRepo.getUomsForProduct(prodA.id).isEmpty())
        assertTrue(pricingRepo.getActive(orgA).isEmpty())
        assertTrue(activityRepo.observeForRecord(orgA, RecordActivityEntity.ENTITY_CUSTOMER, "cA").first().isEmpty())

        assertEquals(1, invRepo.getUomsForProduct(prodB.id).size)
        assertEquals(1, pricingRepo.getActive(orgB).size)
        assertEquals(1, activityRepo.observeForRecord(orgB, RecordActivityEntity.ENTITY_CUSTOMER, "cB").first().size)
    }

    @Test
    fun nonFiniteFloats_rejectedAcrossRepositoriesAndValidators() = runTest {
        assertTrue(invRepo.saveProduct(orgA, branchA, ownerA, productInput(sellingPrice = Double.NaN)).isFailure)
        assertTrue(invRepo.saveProduct(orgA, branchA, ownerA, productInput(purchasePrice = Double.POSITIVE_INFINITY)).isFailure)
        assertTrue(invRepo.saveProduct(orgA, branchA, ownerA, productInput(openingStock = Double.NEGATIVE_INFINITY)).isFailure)

        val prod = invRepo.saveProduct(orgA, branchA, ownerA, productInput(sku = "FIN-1")).getOrThrow()
        assertTrue(invRepo.adjustStock(orgA, branchA, ownerA, prod.id, "MANUAL_ADJUST", Double.NaN, "bad").isFailure)
        assertTrue(invRepo.adjustStock(orgA, branchA, ownerA, prod.id, "MANUAL_ADJUST", Double.POSITIVE_INFINITY, "bad").isFailure)

        assertTrue(custRepo.saveCustomer(orgA, branchA, ownerAProxy, CustomerInput(name = "NaN User", creditLimit = Double.NaN)).isFailure)
        assertTrue(
            invRepo.saveSupplier(
                orgA, branchA, ownerA,
                SupplierInput(
                    name = "Inf Sup",
                    contactPerson = "",
                    phone = "",
                    email = "",
                    address = "",
                    gstin = "",
                    category = "General",
                    creditTermsDays = 15,
                    openingBalance = Double.POSITIVE_INFINITY
                )
            ).isFailure
        )

        val badCart = listOf(CartLine(prod.id, prod.name, qty = Double.NaN, unitPrice = 10.0))
        assertTrue(
            posRepo.completeSale(
                orgA, branchA, "A1", ownerAProxy, badCart,
                payments = listOf(PaymentTenderInput("CASH", 10.0))
            ).isFailure
        )

        assertTrue(finRepo.recordExpense(orgA, branchA, ownerAProxy, "RENT", "Rent", Double.POSITIVE_INFINITY, "CASH").isFailure)
        assertTrue(finRepo.openCashDrawer(orgA, branchA, ownerAProxy, Double.NaN).isFailure)

        val cfg = LoyaltyConfigEntity(
            orgId = orgA,
            spendUnitAmount = Double.POSITIVE_INFINITY,
            hmacSecretB64 = "abc",
            updatedAtMs = 1L
        )
        assertTrue(loyaltyRepo.saveConfig(orgA, branchA, ownerAProxy, cfg).isFailure)

        val ruleErrors = DocumentLifecycleController.validatePricingRuleFields(
            title = "Bad Rule",
            ruleType = "PERCENT_OFF",
            discountValue = Double.NaN,
            freeProductId = "",
            freeQty = Double.POSITIVE_INFINITY,
            validFromMs = 0L,
            validToMs = 0L,
            minQty = Double.NaN,
            minAmount = Double.POSITIVE_INFINITY
        )
        assertTrue(ruleErrors.isNotEmpty())
    }

    @Test
    fun crossOrgAccess_isRejectedAcrossRepositories() = runTest {
        val prodB = invRepo.saveProduct(orgB, branchB, ownerB, productInput(sku = "ORG-B-1")).getOrThrow()
        val custB = custRepo.saveCustomer(orgB, branchB, ownerBProxy, CustomerInput(name = "Cust B", phone = "9999900001")).getOrThrow()
        val saleB = posRepo.completeSale(
            orgB, branchB, "B1", ownerBProxy,
            listOf(CartLine(prodB.id, prodB.name, qty = 2.0, unitPrice = 80.0)),
            payments = listOf(PaymentTenderInput("CASH", 160.0))
        ).getOrThrow().detail.sale
        val expB = finRepo.recordExpense(orgB, branchB, ownerBProxy, "MISC", "Tea", 50.0, "CASH").getOrThrow()

        // Org A tries to mutate Org B records
        assertTrue(invRepo.saveProduct(orgA, branchA, ownerA, productInput(existingId = prodB.id, sku = "ORG-B-1")).isFailure)
        assertTrue(invRepo.adjustStock(orgA, branchA, ownerA, prodB.id, "MANUAL_ADJUST", 1.0, "hijack").isFailure)
        assertTrue(invRepo.archiveProduct(orgA, branchA, ownerA, prodB).isFailure)
        assertTrue(custRepo.recordCreditSale(orgA, branchA, ownerAProxy, custB.id, 100.0, "hijack").isFailure)
        assertTrue(custRepo.recordPayment(orgA, branchA, ownerAProxy, custB.id, 50.0, "CASH", note = "hijack").isFailure)
        assertTrue(
            posRepo.returnOrVoidSale(
                orgA, branchA, ownerAProxy, saleB.id, emptyMap(), "CASH", "hijack"
            ).isFailure
        )
        assertTrue(posRepo.cancelSaleDocument(orgA, branchA, ownerAProxy, saleB.id, "hijack").isFailure)
        assertTrue(finRepo.deleteExpense(orgA, branchA, ownerAProxy, expB.id).isFailure)
    }

    @Test
    fun invoiceAndPoNumbering_handleGapsAndAmendmentSuffixesWithoutCollision() = runTest {
        val prod = invRepo.saveProduct(orgA, branchA, ownerA, productInput(sku = "NUM-1", openingStock = 100.0)).getOrThrow()
        val fixedNow = 1_767_225_600_000L // 2026-01-01 UTC

        val firstSale = posRepo.completeSale(
            orgA, branchA, "A1", ownerAProxy,
            listOf(CartLine(prod.id, prod.name, qty = 1.0, unitPrice = 80.0)),
            payments = listOf(PaymentTenderInput("CASH", 80.0)),
            nowMs = fixedNow
        ).getOrThrow().detail.sale

        // Simulate gap: insert a higher invoice number with -3 amendment suffix directly
        db.saleDao().insertSale(
            firstSale.copy(
                id = "sale_gap_5",
                invoiceNo = "${firstSale.invoiceNo.substringBeforeLast('-')}-000005-3"
            )
        )
        val nextSale = posRepo.completeSale(
            orgA, branchA, "A1", ownerAProxy,
            listOf(CartLine(prod.id, prod.name, qty = 1.0, unitPrice = 80.0)),
            payments = listOf(PaymentTenderInput("CASH", 80.0)),
            nowMs = fixedNow
        ).getOrThrow().detail.sale
        assertTrue(nextSale.invoiceNo.endsWith("-000006"))

        // PO numbering with -10 amendment suffix
        val sup = invRepo.saveSupplier(
            orgA, branchA, ownerA,
            SupplierInput(
                name = "Supply Co",
                contactPerson = "",
                phone = "9876543210",
                email = "",
                address = "",
                gstin = "",
                category = "General",
                creditTermsDays = 15,
                openingBalance = 0.0
            )
        ).getOrThrow()
        val po1 = invRepo.createPurchaseOrder(
            orgA, branchA, "A1", ownerA, sup,
            listOf(PoLineDraft(prod.id, prod.name, 2.0, 50.0)),
            "First PO"
        ).getOrThrow()
        db.purchaseOrderDao().insertPo(
            po1.copy(id = "po_gap_10", poNumber = "PO-A1-0009-10")
        )
        val po2 = invRepo.createPurchaseOrder(
            orgA, branchA, "A1", ownerA, sup,
            listOf(PoLineDraft(prod.id, prod.name, 2.0, 50.0)),
            "Next PO"
        ).getOrThrow()
        assertEquals("PO-A1-0010", po2.poNumber)
    }

    @Test
    fun partialReturnsInSameMs_andDuplicateReversal_andGrnRounding_andAuditKeys() = runTest {
        val prod = invRepo.saveProduct(orgA, branchA, ownerA, productInput(sku = "RET-1", openingStock = 50.0)).getOrThrow()
        val cust = custRepo.saveCustomer(orgA, branchA, ownerAProxy, CustomerInput(name = "Credit Buyer", phone = "9876500002")).getOrThrow()
        val sameMs = 1_767_225_700_000L

        val sale = posRepo.completeSale(
            orgA, branchA, "A1", ownerAProxy,
            listOf(CartLine(prod.id, prod.name, qty = 4.0, unitPrice = 100.0)),
            customerId = cust.id,
            customerName = cust.name,
            payments = listOf(PaymentTenderInput("CREDIT", 400.0)),
            nowMs = sameMs
        ).getOrThrow()
        val itemId = sale.detail.items.single().id

        // Two partial credit returns at the exact same timestamp must both succeed
        posRepo.returnOrVoidSale(orgA, branchA, ownerAProxy, sale.detail.sale.id, mapOf(itemId to 1.0), "CREDIT_LEDGER", "Damaged 1", sameMs).getOrThrow()
        posRepo.returnOrVoidSale(orgA, branchA, ownerAProxy, sale.detail.sale.id, mapOf(itemId to 1.0), "CREDIT_LEDGER", "Damaged 2", sameMs).getOrThrow()
        assertEquals(200.0, db.creditLedgerDao().getCustomerBalance(orgA, cust.id), 0.01)

        // Duplicate reversal returns a clean message instead of raw SQLite constraint abort
        val origEntry = db.creditLedgerDao().getByCustomerAsc(orgA, cust.id).first()
        custRepo.reverseLedgerEntry(orgA, branchA, ownerAProxy, origEntry.id, "First reversal").getOrThrow()
        val dupErr = custRepo.reverseLedgerEntry(orgA, branchA, ownerAProxy, origEntry.id, "Second reversal").exceptionOrNull()
        assertTrue(dupErr?.message?.contains("already been reversed", ignoreCase = true) == true)

        // GRN rounds invoiceTotal to 2 decimals (3 * 0.1 = 0.30000000000000004 in raw IEEE-754)
        val sup = invRepo.saveSupplier(
            orgA, branchA, ownerA,
            SupplierInput(
                name = "Round Sup",
                contactPerson = "",
                phone = "9876511111",
                email = "",
                address = "",
                gstin = "",
                category = "General",
                creditTermsDays = 15,
                openingBalance = 0.0
            )
        ).getOrThrow()
        val po = invRepo.createPurchaseOrder(
            orgA, branchA, "A1", ownerA, sup,
            listOf(PoLineDraft(prod.id, prod.name, 3.0, 0.1)),
            "Rounding test"
        ).getOrThrow()
        invRepo.receivePurchaseOrder(orgA, branchA, ownerA, po.id).getOrThrow()
        val grnLedger = db.supplierDao().observeLedger(orgA, sup.id).first().single { it.entryType == "PURCHASE_INVOICE" }
        assertEquals(0.3, grnLedger.debit, 0.0)

        // Business setup / settings format guards
        assertTrue(
            coreRepo.completeBusinessSetup(
                BusinessSetupInput(
                    ownerUid = LOCAL_ONLY_OWNER_UID,
                    businessName = "Bad Co",
                    businessType = "GENERAL_RETAIL",
                    branchName = "HQ",
                    branchCode = "!",
                    currencyCode = "INR",
                    taxScheme = "GST",
                    gstin = "",
                    phone = "",
                    address = "",
                    ownerName = "Owner",
                    ownerPin = "1234",
                    defaultLanguage = "en"
                )
            ).isFailure
        )
        assertTrue(
            coreRepo.updateBusinessSettings(
                org = db.organisationDao().getById(orgA)!!,
                actor = ownerA,
                branchId = branchA,
                businessName = "Alpha Store",
                gstin = "",
                phone = "",
                address = "",
                taxScheme = "INVALID_TAX",
                currencyCode = "INR",
                pharmacyMode = false,
                languageCode = "en"
            ).isFailure
        )

        // Same-ms audit logs use unique keys and are not silently dropped
        coreRepo.logAuditEvent(orgA, branchA, ownerA, "TEST_EVT", "ORG", orgA, "first")
        coreRepo.logAuditEvent(orgA, branchA, ownerA, "TEST_EVT", "ORG", orgA, "second")
        val logs = db.auditLogDao().observeRecent(orgA, 50).first().filter { it.action == "TEST_EVT" }
        assertEquals(2, logs.size)
        assertNotEquals(logs[0].idempotencyKey, logs[1].idempotencyKey)
    }
}
