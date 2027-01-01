package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.cloud.CloudSyncBackend
import com.example.core.data.CartLine
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.DiscountType
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.InventoryRepository
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PoLineDraft
import com.example.core.data.PosRepository
import com.example.core.data.ProductInput
import com.example.core.data.RetailCoreRepository
import com.example.core.data.SupplierInput
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SupplierEntity
import com.example.core.database.SyncQueueEntity
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.CustomerFormDraft
import com.example.core.datastore.ProductFormDraft
import com.example.core.security.EncryptedBackupEngine
import com.example.ui.screens.CheckoutPaymentDialog
import com.example.ui.screens.CreatePoDialog
import com.example.ui.screens.CustomerEditorDialog
import com.example.ui.screens.ProductEditorDialog
import com.example.ui.theme.RetailCoreTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

private class FakeCloudSyncBackend : CloudSyncBackend {
    override val providerName: String = "fake"
    val pushedAuditIds = mutableListOf<String>()

    override suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
    override suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
    override suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String): Result<Unit> = Result.success(Unit)
    override suspend fun upsertBranch(branch: BranchEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
    override suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String): Result<Unit> {
        pushedAuditIds.add(entry.id)
        return Result.success(Unit)
    }
    override suspend fun fetchUserOrgId(userId: String): Result<String?> = Result.success(null)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataIntegrityAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var ctx: Context
    private lateinit var db: RetailCoreDatabase
    private lateinit var prefs: AppPreferences
    private lateinit var invRepo: InventoryRepository
    private lateinit var custRepo: CustomerRepository
    private lateinit var posRepo: PosRepository

    private val orgId = "org_audit"
    private val branchId = "br_audit"
    private val owner = EmployeeEntity(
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
    private val ownerProxy = EmployeeEntityProxy(owner.id, owner.displayName, owner.role)

    private fun prodInput(
        existingId: String? = null,
        name: String,
        sku: String,
        barcode: String = "",
        purchasePrice: Double = 0.0,
        sellingPrice: Double = 10.0,
        openingStock: Double = 0.0
    ) = ProductInput(
        existingId = existingId,
        name = name,
        sku = sku,
        barcode = barcode,
        imageUri = "",
        categoryName = "General",
        brandName = "",
        supplierId = "",
        description = "",
        purchasePrice = purchasePrice,
        sellingPrice = sellingPrice,
        wholesalePrice = 0.0,
        mrp = sellingPrice,
        taxRatePercent = 0.0,
        hsnCode = "",
        unit = "PCS",
        minStock = 5.0,
        maxStock = 500.0,
        openingStock = openingStock,
        batchNumber = "",
        expiryDateMs = 0L,
        serialNumber = "",
        variantSummary = ""
    )

    private fun supInput(
        name: String,
        phone: String = "",
        gstin: String = ""
    ) = SupplierInput(
        name = name,
        contactPerson = "",
        phone = phone,
        email = "",
        address = "",
        gstin = gstin,
        category = "General",
        creditTermsDays = 15,
        openingBalance = 0.0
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
        posRepo = PosRepository(db)

        db.organisationDao().upsert(
            OrganisationEntity(
                id = orgId,
                ownerUid = "local_device_owner",
                businessName = "Audit Mart",
                businessType = "RETAIL",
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
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun wrapLocalized(base: Context, langCode: String): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(langCode))
        val localizedRes = base.createConfigurationContext(config).resources
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = localizedRes
        }
    }

    @Test
    fun encryptedBackupRestoresOverPopulatedDbIncludingPriceHistoryAndRejectsCrossOrg() = runTest {
        val prod = invRepo.saveProduct(
            orgId, branchId, owner,
            prodInput(
                name = "Basmati Rice",
                sku = "RICE-1",
                barcode = "890001",
                purchasePrice = 100.0,
                sellingPrice = 130.0,
                openingStock = 20.0
            )
        ).getOrThrow()

        // Change price to create a price_history row (ON DELETE RESTRICT on products)
        invRepo.saveProduct(
            orgId, branchId, owner,
            prodInput(
                existingId = prod.id,
                name = "Basmati Rice",
                sku = "RICE-1",
                barcode = "890001",
                purchasePrice = 105.0,
                sellingPrice = 140.0
            )
        ).getOrThrow()

        val sup = invRepo.saveSupplier(
            orgId, branchId, owner,
            supInput(name = "GrainCo", phone = "9876543210")
        ).getOrThrow()

        val po = invRepo.createPurchaseOrder(
            orgId, branchId, "BR01", owner, sup,
            listOf(PoLineDraft(prod.id, prod.name, 5.0, 105.0)),
            "Weekly"
        ).getOrThrow()

        val sale = posRepo.completeSale(
            orgId = orgId,
            branchId = branchId,
            branchCode = "BR01",
            actor = ownerProxy,
            cartLines = listOf(
                CartLine(
                    productId = prod.id,
                    productName = prod.name,
                    sku = prod.sku,
                    qty = 2.0,
                    unitCost = 105.0,
                    unitPrice = 140.0
                )
            ),
            docType = "INVOICE",
            customerId = "",
            customerName = "Walk-in",
            invoiceDiscountType = DiscountType.FIXED,
            invoiceDiscountValue = 0.0,
            taxInclusive = false,
            payments = listOf(PaymentTenderInput("CASH", 280.0)),
            allowCreditOverride = false,
            notes = ""
        ).getOrThrow()

        val (tables, count) = EncryptedBackupEngine.dumpOrgTables(db.openHelper.writableDatabase, orgId)
        val (encrypted, _) = EncryptedBackupEngine.encrypt(orgId, tables, count, "AuditPass#2026")
        val decrypted = EncryptedBackupEngine.decryptAndVerify(encrypted, "AuditPass#2026")

        // Cross-org guard must fail with SecurityException
        val crossOrgError = runCatching {
            EncryptedBackupEngine.restoreOrgTables(
                db.openHelper.writableDatabase,
                decrypted,
                expectedOrgId = "org_other"
            )
        }.exceptionOrNull()
        assertTrue(crossOrgError is SecurityException)

        // Restore directly over populated DB (must delete child -> parent, insert parent -> child)
        EncryptedBackupEngine.restoreOrgTables(
            db.openHelper.writableDatabase,
            decrypted,
            expectedOrgId = orgId
        )
        assertNotNull(db.productDao().getById(prod.id))
        assertEquals(1, db.purchaseOrderDao().getItems(po.id).size)
        assertEquals(1, db.saleDao().getItemsForSale(sale.detail.sale.id).size)
        assertEquals(1, db.saleDao().getPaymentsForSale(sale.detail.sale.id).size)
        assertTrue(db.productDao().observePriceHistory(prod.id).first().isNotEmpty())
    }

    @Test
    fun duplicateValidationEnforcedForProductCustomerAndSupplier() = runTest {
        val p1 = invRepo.saveProduct(
            orgId, branchId, owner,
            prodInput(name = "Milk 1L", sku = "MILK-1L", barcode = "1234567890", sellingPrice = 60.0)
        ).getOrThrow()
        invRepo.archiveProduct(orgId, branchId, owner, p1).getOrThrow()

        // Archived product SKU still blocks duplicate creation
        val dupSku = invRepo.saveProduct(
            orgId, branchId, owner,
            prodInput(name = "Milk Duplicate", sku = "milk-1l", barcode = "999999", sellingPrice = 65.0)
        )
        assertTrue(dupSku.isFailure)

        // Active product barcode blocks duplicate active barcode
        invRepo.saveProduct(
            orgId, branchId, owner,
            prodInput(name = "Tea 250g", sku = "TEA-250", barcode = "555000111", sellingPrice = 120.0)
        ).getOrThrow()
        val dupBarcode = invRepo.saveProduct(
            orgId, branchId, owner,
            prodInput(name = "Tea Copy", sku = "TEA-251", barcode = "555000111", sellingPrice = 125.0)
        )
        assertTrue(dupBarcode.isFailure)

        // Customer normalized phone & customer code checks
        val c1 = custRepo.saveCustomer(
            orgId, branchId, ownerProxy,
            CustomerInput(customerCode = "CUST-VIP1", name = "Asha Patel", phone = "+91 98765 43210")
        ).getOrThrow()
        assertEquals("CUST-VIP1", c1.customerCode)

        val dupPhone = custRepo.saveCustomer(
            orgId, branchId, ownerProxy,
            CustomerInput(name = "Duplicate Phone", phone = "919876543210")
        )
        assertTrue(dupPhone.isFailure)

        custRepo.archiveCustomer(orgId, branchId, ownerProxy, c1).getOrThrow()
        val dupCode = custRepo.saveCustomer(
            orgId, branchId, ownerProxy,
            CustomerInput(customerCode = "cust-vip1", name = "Duplicate Code", phone = "9999988888")
        )
        assertTrue(dupCode.isFailure)

        // Supplier normalized phone & GSTIN checks
        invRepo.saveSupplier(
            orgId, branchId, owner,
            supInput(name = "Metro Supply", phone = "+91 98200 11223", gstin = "27AABCM1234F1Z2")
        ).getOrThrow()
        assertTrue(
            invRepo.saveSupplier(
                orgId, branchId, owner,
                supInput(name = "Metro 2", phone = "919820011223")
            ).isFailure
        )
        assertTrue(
            invRepo.saveSupplier(
                orgId, branchId, owner,
                supInput(name = "Metro 3", phone = "9111111111", gstin = "27aabcm1234f1z2")
            ).isFailure
        )
    }

    @Test
    fun purchaseOrderEditRemoveCancelAndPostReceiveGuardWorkAtomically() = runTest {
        val p1 = invRepo.saveProduct(
            orgId, branchId, owner,
            prodInput(name = "Sugar 1kg", sku = "SUG-1", purchasePrice = 40.0, sellingPrice = 50.0)
        ).getOrThrow()
        val p2 = invRepo.saveProduct(
            orgId, branchId, owner,
            prodInput(name = "Oil 1L", sku = "OIL-1", purchasePrice = 120.0, sellingPrice = 145.0)
        ).getOrThrow()
        val sup = invRepo.saveSupplier(
            orgId, branchId, owner,
            supInput(name = "Prime Wholesale")
        ).getOrThrow()

        val po = invRepo.createPurchaseOrder(
            orgId, branchId, "BR01", owner, sup,
            listOf(
                PoLineDraft(p1.id, p1.name, 10.0, 40.0),
                PoLineDraft(p2.id, p2.name, 5.0, 120.0)
            ),
            "Initial"
        ).getOrThrow()
        assertEquals(1000.0, po.totalAmount, 0.01)

        // Update: remove p2, increase p1 qty & revise cost
        val updated = invRepo.updatePurchaseOrder(
            orgId, branchId, owner, po.id, sup,
            listOf(PoLineDraft(p1.id, p1.name, 12.0, 42.5)),
            "Revised"
        ).getOrThrow()
        assertEquals(510.0, updated.totalAmount, 0.01)
        assertEquals(1, invRepo.getPoItems(po.id).size)

        // Receive GRN then confirm edits/cancel are rejected
        invRepo.receivePurchaseOrder(orgId, branchId, owner, po.id).getOrThrow()
        assertTrue(
            invRepo.updatePurchaseOrder(
                orgId, branchId, owner, po.id, sup,
                listOf(PoLineDraft(p1.id, p1.name, 2.0, 42.5)),
                "Too late"
            ).isFailure
        )
        assertTrue(invRepo.cancelPurchaseOrder(orgId, branchId, owner, po.id).isFailure)

        // Cancel an open ORDERED PO
        val po2 = invRepo.createPurchaseOrder(
            orgId, branchId, "BR01", owner, sup,
            listOf(PoLineDraft(p2.id, p2.name, 3.0, 120.0)),
            "Draft order"
        ).getOrThrow()
        invRepo.cancelPurchaseOrder(orgId, branchId, owner, po2.id, "Vendor out of stock").getOrThrow()
        assertEquals("CANCELLED", db.purchaseOrderDao().getById(po2.id)?.status)
    }

    @Test
    fun convertDocPreventsDoubleConversionAndPartialReturnUpdatesTotals() = runTest {
        val prod = invRepo.saveProduct(
            orgId, branchId, owner,
            prodInput(name = "Coffee Jar", sku = "COF-1", purchasePrice = 100.0, sellingPrice = 200.0, openingStock = 10.0)
        ).getOrThrow()
        val cust = custRepo.saveCustomer(
            orgId, branchId, ownerProxy,
            CustomerInput(name = "Kiran", phone = "9000011111", creditLimit = 5000.0)
        ).getOrThrow()

        val quote = posRepo.completeSale(
            orgId = orgId,
            branchId = branchId,
            branchCode = "BR01",
            actor = ownerProxy,
            cartLines = listOf(CartLine(prod.id, prod.name, prod.sku, qty = 2.0, unitCost = 100.0, unitPrice = 200.0)),
            docType = "QUOTATION",
            customerId = cust.id,
            customerName = cust.name,
            invoiceDiscountType = DiscountType.FIXED,
            invoiceDiscountValue = 40.0,
            taxInclusive = false,
            payments = emptyList(),
            allowCreditOverride = false,
            notes = ""
        ).getOrThrow()

        val inv1 = posRepo.convertDocToInvoice(
            orgId, branchId, "BR01", ownerProxy, quote.detail.sale.id,
            listOf(PaymentTenderInput("CASH", 180.0), PaymentTenderInput("CREDIT", 180.0)),
            allowCreditOverride = false
        ).getOrThrow()
        // Second conversion must fail atomically
        val secondTry = posRepo.convertDocToInvoice(
            orgId, branchId, "BR01", ownerProxy, quote.detail.sale.id,
            listOf(PaymentTenderInput("CASH", 360.0)),
            allowCreditOverride = false
        )
        assertTrue(secondTry.isFailure)

        // Return 1 of 2 units (50% partial return) against the 180 CASH paid bucket
        val itemId = inv1.detail.items.first().id
        posRepo.returnOrVoidSale(
            orgId, branchId, ownerProxy, inv1.detail.sale.id,
            mapOf(itemId to 1.0),
            "CASH",
            "Damaged seal"
        ).getOrThrow()

        val afterPartial = db.saleDao().getSaleById(inv1.detail.sale.id)!!
        assertEquals("PARTIAL_RETURN", afterPartial.status)
        assertEquals(20.0, afterPartial.discountTotal, 0.01)
        assertEquals(180.0, afterPartial.grandTotal, 0.01)
        assertEquals(0.0, afterPartial.paidTotal, 0.01)
        assertEquals(180.0, afterPartial.creditTotal, 0.01)

        // Refunding the credit remainder in CASH must be rejected (paidTotal is already 0)
        val overCash = posRepo.returnOrVoidSale(
            orgId, branchId, ownerProxy, inv1.detail.sale.id,
            mapOf(itemId to 1.0),
            "CASH",
            "Attempt cash over-refund"
        )
        assertTrue(overCash.isFailure)

        // Return remaining unit to CREDIT_LEDGER (full return)
        posRepo.returnOrVoidSale(
            orgId, branchId, ownerProxy, inv1.detail.sale.id,
            mapOf(itemId to 1.0),
            "CREDIT_LEDGER",
            "Refund rest"
        ).getOrThrow()
        val afterFull = db.saleDao().getSaleById(inv1.detail.sale.id)!!
        assertEquals("RETURNED", afterFull.status)
        assertEquals(0.0, afterFull.discountTotal, 0.01)
        assertEquals(0.0, afterFull.paidTotal, 0.01)
        assertEquals(0.0, afterFull.creditTotal, 0.01)
    }

    @Test
    fun retryPendingSyncDrainsQueuedAuditLogs() = runTest {
        val fakeCloud = FakeCloudSyncBackend()
        val coreRepo = RetailCoreRepository(db, fakeCloud, prefs)
        val cloudOrgId = "org_cloud"
        db.organisationDao().upsert(
            OrganisationEntity(
                id = cloudOrgId,
                ownerUid = "google_uid_123",
                businessName = "Cloud Mart",
                businessType = "RETAIL",
                currencyCode = "INR",
                taxScheme = "GST",
                syncState = "SYNCED",
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
        )
        val log = AuditLogEntity(
            id = "aud_test_1",
            idempotencyKey = "idem_aud_1",
            orgId = cloudOrgId,
            branchId = branchId,
            employeeId = owner.id,
            employeeName = owner.displayName,
            action = "TEST_ACTION",
            entityType = "PRODUCT",
            entityId = "p1",
            details = "Queued audit",
            syncState = "QUEUED",
            createdAtMs = 10L
        )
        db.auditLogDao().append(log)
        db.syncQueueDao().enqueue(
            SyncQueueEntity(
                id = "sq_aud_1",
                idempotencyKey = "idem_sq_aud_1",
                orgId = cloudOrgId,
                entityType = "AUDIT_LOG",
                entityId = log.id,
                operation = "UPSERT",
                payloadJson = "{}",
                status = "PENDING",
                nextRetryMs = 0L,
                createdAtMs = 10L
            )
        )

        val drained = coreRepo.retryPendingSync(cloudOrgId, owner, branchId).getOrThrow()
        assertEquals(1, drained)
        assertTrue(fakeCloud.pushedAuditIds.contains(log.id))
        assertEquals("SYNCED", db.auditLogDao().getById(log.id)?.syncState)
    }

    @Test
    fun productAndCustomerDraftsRoundTripAndClear() = runTest {
        val pDraft = ProductFormDraft(name = "Draft Cookie", sku = "CK-1", sellingPrice = "25.0")
        prefs.saveProductDraft(orgId, pDraft)
        assertEquals("Draft Cookie", prefs.loadProductDraft(orgId)?.name)
        prefs.clearProductDraft(orgId)
        assertNull(prefs.loadProductDraft(orgId))

        val cDraft = CustomerFormDraft(name = "Draft Buyer", phone = "9876543210", segment = "VIP")
        prefs.saveCustomerDraft(orgId, cDraft)
        assertEquals("VIP", prefs.loadCustomerDraft(orgId)?.segment)
        prefs.clearCustomerDraft(orgId)
        assertNull(prefs.loadCustomerDraft(orgId))
    }

    @Test
    fun productFullPageRendersCleanly() {
        val prod = ProductEntity(
            id = "p_ui", orgId = orgId, name = "Widget", sku = "WID-1",
            purchasePrice = 50.0, sellingPrice = 80.0, stockQty = 10.0,
            createdAtMs = 1L, updatedAtMs = 1L
        )
        val sup = SupplierEntity(
            id = "s_ui", orgId = orgId, name = "Vendor A",
            createdAtMs = 1L, updatedAtMs = 1L
        )
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "en")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    ProductEditorDialog(
                        existing = null,
                        suppliers = listOf(sup),
                        pharmacyMode = false,
                        canEditCost = true,
                        onSave = {},
                        onDismiss = {},
                        existingProducts = listOf(prod),
                        orgId = "",
                        currencySymbol = "₹"
                    )
                }
            }
        }
        composeRule.onNodeWithTag("save_product_button").assertExists()
    }

    @Test
    fun customerFullPageRendersCleanly() {
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "en")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    CustomerEditorDialog(
                        existing = null,
                        canEditLimit = true,
                        onSave = {},
                        onDismiss = {},
                        orgId = "",
                        currencySymbol = "₹"
                    )
                }
            }
        }
        composeRule.onNodeWithTag("save_customer_button").assertExists()
    }

    @Test
    fun checkoutFullPageRendersCleanly() {
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "en")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    CheckoutPaymentDialog(
                        grandTotal = 250.0,
                        selectedCustomer = null,
                        customerBalance = 0.0,
                        canOverrideCreditLimit = true,
                        currencySymbol = "₹",
                        onConfirm = { _, _, _, _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("checkout_confirm_button").assertExists()
    }

    @Test
    fun poFullPageRendersCleanly() {
        val sup = SupplierEntity(
            id = "s_ui", orgId = orgId, name = "Vendor A",
            createdAtMs = 1L, updatedAtMs = 1L
        )
        val prod = ProductEntity(
            id = "p_ui", orgId = orgId, name = "Widget", sku = "WID-1",
            purchasePrice = 50.0, sellingPrice = 80.0, stockQty = 10.0,
            createdAtMs = 1L, updatedAtMs = 1L
        )
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "en")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    CreatePoDialog(
                        suppliers = listOf(sup),
                        products = listOf(prod),
                        currencySymbol = "₹",
                        onDismiss = {},
                        onCreate = { _, _, _ -> }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("save_po_button").assertExists()
    }
}
