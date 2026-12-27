package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.auth.classifyAuthDiagnostic
import com.example.core.auth.isConfigOrReauthBlock
import com.example.core.cloud.CloudSyncBackend
import com.example.core.config.FeatureFlags
import com.example.core.data.BusinessSetupInput
import com.example.core.data.CartLine
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.InventoryRepository
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PoLineDraft
import com.example.core.data.PosRepository
import com.example.core.data.ProductInput
import com.example.core.data.ProductVariantDraft
import com.example.core.data.RetailCoreRepository
import com.example.core.data.SupplierInput
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.ThemeMode
import com.example.core.datastore.ThemePalette
import com.example.ui.screens.DeleteBusinessTwoStepDialog
import com.example.ui.screens.MoreSideDrawerOverlay
import com.example.ui.screens.PosProductGridCard
import com.example.ui.screens.PosProductListCard
import com.example.ui.theme.RetailCoreTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MultiBusinessDrawerAndVariantsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class RecordingFakeCloud : CloudSyncBackend {
        override val providerName: String = "FakeCloud"
        val deletedOrgIds = mutableListOf<String>()

        override suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
        override suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteOrganisation(orgId: String, ownerUid: String): Result<Unit> {
            deletedOrgIds.add(orgId)
            return Result.success(Unit)
        }
        override suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String): Result<Unit> = Result.success(Unit)
        override suspend fun upsertBranch(branch: BranchEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
        override suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String): Result<Unit> = Result.success(Unit)
        override suspend fun fetchUserOrgId(userId: String): Result<String?> = Result.success(null)
    }

    @Test
    fun authDiagnostics_classifiesReauthError16AsConfigMismatch() {
        val err = GetCredentialCancellationException("[16] Account reauth failed.")
        assertTrue(isConfigOrReauthBlock(err))

        val diag = classifyAuthDiagnostic(
            packageName = "com.aistudio.retailcore.mrvkpx",
            sha1 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD",
            error = err
        )
        assertTrue(diag.isConfigMismatch)
        assertTrue(diag.title.contains("reauth", ignoreCase = true))
        assertEquals("com.aistudio.retailcore.mrvkpx", diag.packageName)
        assertEquals("AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD", diag.sha1)
    }

    @Test
    fun multiBusiness_createEditSwitchAndCascadingDelete_preservesOtherBusiness() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = AppPreferences(ctx)
        val fakeCloud = RecordingFakeCloud()
        val repo = RetailCoreRepository(db, fakeCloud, prefs)
        val invRepo = InventoryRepository(db)
        val custRepo = CustomerRepository(db)
        val posRepo = PosRepository(db)

        try {
            val ownerUid = "google_uid_multi_1"
            val biz1 = repo.completeBusinessSetup(
                BusinessSetupInput(
                    ownerUid = ownerUid,
                    businessName = "Alpha Mart",
                    businessType = "GROCERY",
                    branchName = "Main",
                    branchCode = "AL1",
                    currencyCode = "INR",
                    taxScheme = "GST",
                    gstin = "",
                    phone = "9000000001",
                    address = "Road 1",
                    ownerName = "Asha",
                    ownerPin = "1234",
                    defaultLanguage = "en"
                )
            ).getOrThrow()

            val biz2 = repo.completeBusinessSetup(
                BusinessSetupInput(
                    ownerUid = ownerUid,
                    businessName = "Beta Textiles",
                    businessType = "GARMENTS",
                    branchName = "Flagship",
                    branchCode = "BT1",
                    currencyCode = "INR",
                    taxScheme = "GST",
                    gstin = "",
                    phone = "9000000002",
                    address = "Road 2",
                    ownerName = "Asha",
                    ownerPin = "1234",
                    defaultLanguage = "en"
                )
            ).getOrThrow()

            assertEquals(2, repo.observeOrganisations(ownerUid).first().size)

            // Populate records in biz1 including variant, customer, sale, supplier, and PO
            val p1 = invRepo.saveProduct(
                orgId = biz1.org.id,
                branchId = biz1.branch.id,
                actor = biz1.ownerEmployee,
                input = ProductInput(
                    existingId = null, name = "Basmati Rice", sku = "RICE-1", barcode = "",
                    imageUri = "", categoryName = "Staples", brandName = "", supplierId = "",
                    description = "", purchasePrice = 80.0, sellingPrice = 110.0, wholesalePrice = 100.0,
                    mrp = 120.0, taxRatePercent = 0.0, hsnCode = "", unit = "KG", minStock = 1.0,
                    maxStock = 50.0, openingStock = 10.0, batchNumber = "", expiryDateMs = 0L,
                    serialNumber = "", variantSummary = "", sellByWeight = true,
                    variants = listOf(
                        ProductVariantDraft(
                            id = null, variantName = "1 kg Pack", sku = "RICE-1KG", barcode = "",
                            purchasePrice = 80.0, sellingPrice = 110.0, mrp = 120.0, stockQty = 5.0, minStock = 1.0, unit = "KG"
                        )
                    )
                )
            ).getOrThrow()

            val sup1 = invRepo.saveSupplier(
                biz1.org.id, biz1.branch.id, biz1.ownerEmployee,
                SupplierInput(
                    existingId = null, name = "Agro Foods", contactPerson = "Raj", phone = "9111111111",
                    email = "", gstin = "", address = "", category = "Staples", creditTermsDays = 15, openingBalance = 0.0
                )
            ).getOrThrow()

            invRepo.createPurchaseOrder(
                orgId = biz1.org.id,
                branchId = biz1.branch.id,
                branchCode = "AL1",
                actor = biz1.ownerEmployee,
                supplier = sup1,
                lines = listOf(PoLineDraft(p1.id, p1.name, 5.0, 80.0, "")),
                notes = "Test PO"
            ).getOrThrow()

            val actor1 = EmployeeEntityProxy(biz1.ownerEmployee.id, biz1.ownerEmployee.displayName, biz1.ownerEmployee.role)
            val cust1 = custRepo.saveCustomer(biz1.org.id, biz1.branch.id, actor1, CustomerInput(name = "Kiran", phone = "9222222222")).getOrThrow()
            posRepo.completeSale(
                orgId = biz1.org.id, branchId = biz1.branch.id, branchCode = "AL1", actor = actor1,
                cartLines = listOf(CartLine(productId = p1.id, productName = p1.name, sku = p1.sku, unit = "KG", qty = 1.0, unitCost = 80.0, unitPrice = 110.0, taxRatePercent = 0.0)),
                customerId = cust1.id, customerName = cust1.name,
                payments = listOf(PaymentTenderInput("CASH", 110.0)),
                notes = ""
            ).getOrThrow()

            // Populate a product in biz2 to ensure it is untouched
            invRepo.saveProduct(
                orgId = biz2.org.id,
                branchId = biz2.branch.id,
                actor = biz2.ownerEmployee,
                input = ProductInput(
                    existingId = null, name = "Cotton Kurta", sku = "KURTA-M", barcode = "",
                    imageUri = "", categoryName = "Apparel", brandName = "", supplierId = "",
                    description = "", purchasePrice = 300.0, sellingPrice = 599.0, wholesalePrice = 499.0,
                    mrp = 699.0, taxRatePercent = 5.0, hsnCode = "", unit = "PCS", minStock = 2.0,
                    maxStock = 40.0, openingStock = 8.0, batchNumber = "", expiryDateMs = 0L,
                    serialNumber = "", variantSummary = ""
                )
            ).getOrThrow()

            // Edit business type & name on biz2
            val editedBiz2 = repo.updateBusinessSettings(
                org = biz2.org,
                actor = biz2.ownerEmployee,
                branchId = biz2.branch.id,
                businessName = "Beta Apparel House",
                gstin = "",
                phone = "9000000002",
                address = "Road 2",
                taxScheme = "GST",
                currencyCode = "INR",
                pharmacyMode = false,
                languageCode = "en",
                businessType = "WHOLESALE"
            ).getOrThrow()
            assertEquals("Beta Apparel House", editedBiz2.businessName)
            assertEquals("WHOLESALE", editedBiz2.businessType)

            // Switch to biz1, then delete biz1 -> should switch to biz2 and keep biz2 intact
            repo.switchActiveBusiness(ownerUid, biz1.org.id)
            assertEquals(biz1.org.id, repo.observeActiveOrgId(ownerUid).first())

            val nextOrgId = repo.deleteBusiness(biz1.org, biz1.ownerEmployee).getOrThrow()
            assertEquals(biz2.org.id, nextOrgId)
            assertTrue(fakeCloud.deletedOrgIds.contains(biz1.org.id))
            assertNull(db.organisationDao().getById(biz1.org.id))
            assertNotNull(db.organisationDao().getById(biz2.org.id))
            assertEquals(0, db.productDao().observeActive(biz1.org.id).first().size)
            assertEquals(1, db.productDao().observeActive(biz2.org.id).first().size)
            assertEquals(0, db.productVariantDao().observeActiveForProduct(p1.id).first().size)
            assertEquals(0, db.customerDao().observeActive(biz1.org.id).first().size)
            assertEquals(0, db.saleDao().observeInvoices(biz1.org.id).first().size)
            assertEquals(0, db.purchaseOrderDao().observeAll(biz1.org.id).first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun deleteBusinessTwoStepDialog_requiresTwoStepsBeforeConfirming() {
        val org = OrganisationEntity(
            id = "org_del_ui", ownerUid = "u1", businessName = "Sunrise Store",
            businessType = "GROCERY", currencyCode = "INR", taxScheme = "GST",
            createdAtMs = 1000L, updatedAtMs = 1000L
        )
        var confirmed = false

        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.INDIGO_SLATE, oledDark = false) {
                DeleteBusinessTwoStepDialog(
                    org = org,
                    isLocalOnly = true,
                    remainingBusinessCount = 1,
                    onConfirmDelete = { confirmed = true },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("delete_business_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_business_step1_continue_button").performClick()
        assertFalse(confirmed)

        composeRule.onNodeWithText("Final Confirmation").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_business_step2_confirm_button").performClick()
        assertTrue(confirmed)
    }

    @Test
    fun posProductGridCard_inlineVariantChips_expandAndSelectZeroStockVariant() {
        val now = 1000L
        val parent = ProductEntity(
            id = "p_oil", orgId = "o1", name = "Sunflower Oil", sku = "OIL",
            sellingPrice = 150.0, unit = "LTR", stockQty = 0.0, createdAtMs = now, updatedAtMs = now
        )
        val v500 = ProductVariantEntity(
            id = "v_500", orgId = "o1", productId = parent.id, variantName = "500 ml",
            sku = "OIL-500", sellingPrice = 85.0, stockQty = 4.0, unit = "ML", createdAtMs = now, updatedAtMs = now
        )
        val v1L = ProductVariantEntity(
            id = "v_1l", orgId = "o1", productId = parent.id, variantName = "1 Ltr",
            sku = "OIL-1L", sellingPrice = 160.0, stockQty = 0.0, unit = "LTR", createdAtMs = now, updatedAtMs = now
        )
        var selectedVariant: ProductVariantEntity? = null

        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.INDIGO_SLATE, oledDark = false) {
                PosProductGridCard(
                    product = parent,
                    variants = listOf(v500, v1L),
                    qtyInCart = 1.0,
                    cartQtyByVariantId = mapOf(v500.id to 1.0),
                    isExpanded = true,
                    currencySymbol = "₹",
                    onTapParent = {},
                    onSelectVariant = { selectedVariant = it }
                )
            }
        }

        composeRule.onNodeWithTag("pos_inline_variant_oil-500").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_inline_variant_oil-1l").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_inline_variant_oil-1l").performClick()
        assertEquals("v_1l", selectedVariant?.id)
    }

    @Test
    fun posProductListCard_inlineVariantChips_selectVariant() {
        val now = 1000L
        val parent = ProductEntity(
            id = "p_oil", orgId = "o1", name = "Sunflower Oil", sku = "OIL",
            sellingPrice = 150.0, unit = "LTR", stockQty = 0.0, createdAtMs = now, updatedAtMs = now
        )
        val v500 = ProductVariantEntity(
            id = "v_500", orgId = "o1", productId = parent.id, variantName = "500 ml",
            sku = "OIL-500", sellingPrice = 85.0, stockQty = 4.0, unit = "ML", createdAtMs = now, updatedAtMs = now
        )
        val v1L = ProductVariantEntity(
            id = "v_1l", orgId = "o1", productId = parent.id, variantName = "1 Ltr",
            sku = "OIL-1L", sellingPrice = 160.0, stockQty = 0.0, unit = "LTR", createdAtMs = now, updatedAtMs = now
        )
        var selectedVariant: ProductVariantEntity? = null

        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.INDIGO_SLATE, oledDark = false) {
                PosProductListCard(
                    product = parent,
                    variants = listOf(v500, v1L),
                    qtyInCart = 0.0,
                    cartQtyByVariantId = emptyMap(),
                    isExpanded = true,
                    currencySymbol = "₹",
                    onTapParent = {},
                    onStepQty = {},
                    onSelectVariant = { selectedVariant = it }
                )
            }
        }
        composeRule.onNodeWithTag("pos_inline_variant_oil-500").performClick()
        assertEquals("v_500", selectedVariant?.id)
    }

    @Test
    fun moreSideDrawerOverlay_displaysShortcuts_triggersSuppliersAndDismissesOnScrim() {
        val org = OrganisationEntity(
            id = "o_drawer", ownerUid = "u1", businessName = "Metro Mart",
            businessType = "SUPERMARKET", currencyCode = "INR", taxScheme = "GST",
            createdAtMs = 1000L, updatedAtMs = 1000L
        )
        val emp = EmployeeEntity(
            id = "e1", orgId = "o_drawer", branchId = "b1", displayName = "Owner",
            role = "OWNER", pinSalt = "s", pinHash = "h", createdAtMs = 1000L, updatedAtMs = 1000L
        )
        var openedSuppliers = false
        var openedReports = false
        var dismissed = false

        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.INDIGO_SLATE, oledDark = false) {
                MoreSideDrawerOverlay(
                    visible = true,
                    featureFlags = FeatureFlags(restaurantMode = true, financeReports = true),
                    activeItemKey = "SUPPLIERS",
                    onDismiss = { dismissed = true },
                    onOpenRestaurant = {},
                    onOpenSuppliers = { openedSuppliers = true },
                    onOpenReports = { openedReports = true },
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithTag("more_side_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_restaurant_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_suppliers_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_finance_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_settings_item").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("drawer_suppliers_item").performScrollTo().performClick()
        assertTrue(openedSuppliers)
        assertTrue(dismissed)

        dismissed = false
        composeRule.onNodeWithTag("drawer_finance_item").performClick()
        assertTrue(openedReports)
        assertTrue(dismissed)

        dismissed = false
        composeRule.onNodeWithTag("more_drawer_scrim").performClick()
        assertTrue(dismissed)
    }
}
