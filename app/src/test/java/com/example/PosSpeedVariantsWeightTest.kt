package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.CartJsonCodec
import com.example.core.data.CartLine
import com.example.core.data.CustomerRepository
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.InventoryRepository
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PosRepository
import com.example.core.data.ProductInput
import com.example.core.data.ProductVariantDraft
import com.example.core.data.WeightUnitHelper
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.datastore.ThemePalette
import com.example.ui.screens.PosHubScreen
import com.example.ui.screens.PosProductGridCard
import com.example.ui.screens.WeightEntryDialog
import com.example.ui.theme.RetailCoreTheme
import com.example.ui.viewmodel.PosViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PosSpeedVariantsWeightTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun weightUnitHelper_presetsFormattingAndReverseAmountMath() {
        val kgPresets = WeightUnitHelper.weightPresetsForUnit("KG")
        assertEquals("100g", kgPresets.first().label)
        assertEquals(0.1, kgPresets.first().qtyInProductUnit, 0.0001)
        assertEquals("5kg", kgPresets.last().label)
        assertEquals(5.0, kgPresets.last().qtyInProductUnit, 0.0001)

        val lPresets = WeightUnitHelper.weightPresetsForUnit("LITER")
        assertEquals("100ml", lPresets.first().label)
        assertEquals("5L", lPresets.last().label)

        assertEquals("0.5", WeightUnitHelper.formatQty(0.5))
        assertEquals("3", WeightUnitHelper.formatQty(3.0))
        assertEquals("-2", WeightUnitHelper.formatQty(-2.0))
        assertEquals("500g", WeightUnitHelper.friendlyWeightDisplay(0.5, "KG"))
        assertEquals("250ml", WeightUnitHelper.friendlyWeightDisplay(0.25, "LITER"))
        assertEquals("2.5 kg", WeightUnitHelper.friendlyWeightDisplay(2.5, "KG"))

        // Reverse price-to-weight calculation: ₹100 worth of ₹40/kg = 2.5 kg
        assertEquals(2.5, WeightUnitHelper.qtyFromAmount(100.0, 40.0), 0.0001)
        assertEquals(0.0, WeightUnitHelper.qtyFromAmount(100.0, 0.0), 0.0001)
        assertEquals(30.0, WeightUnitHelper.priceForQty(0.75, 40.0), 0.0001)
    }

    @Test
    fun cartJsonCodec_roundTripsVariantsAndWeight_andDecodesLegacyJson() {
        val original = listOf(
            CartLine(
                productId = "p1",
                productName = "Basmati Rice",
                variantId = "v1",
                variantName = "5kg Bag",
                sellByWeight = true,
                sku = "RICE-5KG",
                unit = "KG",
                qty = 1.25,
                unitCost = 80.0,
                unitPrice = 120.0,
                taxRatePercent = 5.0
            )
        )
        val decoded = CartJsonCodec.decode(CartJsonCodec.encode(original))
        assertEquals(1, decoded.size)
        assertEquals("v1", decoded[0].variantId)
        assertEquals("5kg Bag", decoded[0].variantName)
        assertTrue(decoded[0].sellByWeight)
        assertEquals(1.25, decoded[0].qty, 0.0001)
        assertEquals("p1::v1", decoded[0].lineKey)
        assertEquals("Basmati Rice (5kg Bag)", decoded[0].displayTitle)

        // Legacy JSON missing variantId, variantName, sellByWeight
        val legacyJson = """[{"productId":"p_old","productName":"Soap","sku":"SP1","unit":"PCS","qty":2,"unitCost":10,"unitPrice":20,"taxRatePercent":0}]"""
        val legacyDecoded = CartJsonCodec.decode(legacyJson)
        assertEquals(1, legacyDecoded.size)
        assertEquals("", legacyDecoded[0].variantId)
        assertEquals("", legacyDecoded[0].variantName)
        assertFalse(legacyDecoded[0].sellByWeight)
        assertEquals("p_old", legacyDecoded[0].lineKey)
    }

    @Test
    fun zeroStockProduct_saleSucceeds_goesNegativeAndReconciles() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val invRepo = InventoryRepository(db)
            val posRepo = PosRepository(db)
            val orgId = "org_neg"
            val brId = "br_neg"
            val ownerEntity = seedOrgBranchActor(db, orgId, brId)
            val cashier = EmployeeEntityProxy("emp_owner", "Owner", "OWNER")

            val product = invRepo.saveProduct(
                orgId, brId, ownerEntity,
                ProductInput(
                    existingId = null,
                    name = "Loose Sugar",
                    sku = "SUG-KG",
                    barcode = "",
                    imageUri = "",
                    categoryName = "Groceries",
                    brandName = "",
                    supplierId = "",
                    description = "",
                    purchasePrice = 34.0,
                    sellingPrice = 40.0,
                    wholesalePrice = 38.0,
                    mrp = 45.0,
                    taxRatePercent = 0.0,
                    hsnCode = "",
                    unit = "KG",
                    minStock = 2.0,
                    maxStock = 50.0,
                    openingStock = 0.0,
                    batchNumber = "",
                    expiryDateMs = 0L,
                    serialNumber = "",
                    variantSummary = "",
                    sellByWeight = true
                )
            ).getOrThrow()

            // Selling 1.5 kg when stock is 0 MUST succeed (never deny)
            val sale = posRepo.completeSale(
                orgId = orgId,
                branchId = brId,
                branchCode = "BR01",
                actor = cashier,
                cartLines = listOf(
                    CartLine(
                        productId = product.id,
                        productName = product.name,
                        sellByWeight = true,
                        sku = product.sku,
                        unit = "KG",
                        qty = 1.5,
                        unitCost = 34.0,
                        unitPrice = 40.0,
                        taxRatePercent = 0.0
                    )
                ),
                customerId = "",
                customerName = "Walk-in",
                payments = listOf(PaymentTenderInput("CASH", 60.0))
            ).getOrThrow()
            assertEquals(60.0, sale.detail.sale.grandTotal, 0.001)

            val afterSale = db.productDao().getById(product.id)!!
            assertEquals(-1.5, afterSale.stockQty, 0.001)

            val movements = db.stockMovementDao().observeByProduct(product.id).first()
            assertTrue(movements.any { it.note.contains("Oversold", ignoreCase = true) })

            // Reconcile negative stock back to 0 (+1.5 kg)
            val reconciled = invRepo.adjustStock(
                orgId = orgId,
                branchId = brId,
                actor = ownerEntity,
                productId = product.id,
                refType = "ADJUSTMENT",
                qtyDelta = 1.5,
                note = "Reconcile unrecorded opening stock"
            ).getOrThrow()
            assertEquals(0.0, reconciled, 0.001)
            assertEquals(0.0, db.productDao().getById(product.id)!!.stockQty, 0.001)
        } finally {
            db.close()
        }
    }

    @Test
    fun variantSale_deductsVariantAndResyncsParent_andReturnRestoresBoth() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val invRepo = InventoryRepository(db)
            val posRepo = PosRepository(db)
            val orgId = "org_var"
            val brId = "br_var"
            val ownerEntity = seedOrgBranchActor(db, orgId, brId)
            val actor = EmployeeEntityProxy("emp_owner", "Owner", "OWNER")

            val product = invRepo.saveProduct(
                orgId, brId, ownerEntity,
                ProductInput(
                    existingId = null,
                    name = "Cotton Tee",
                    sku = "TEE",
                    barcode = "",
                    imageUri = "",
                    categoryName = "Apparel",
                    brandName = "",
                    supplierId = "",
                    description = "",
                    purchasePrice = 200.0,
                    sellingPrice = 399.0,
                    wholesalePrice = 350.0,
                    mrp = 499.0,
                    taxRatePercent = 0.0,
                    hsnCode = "",
                    unit = "PCS",
                    minStock = 2.0,
                    maxStock = 100.0,
                    openingStock = 0.0,
                    batchNumber = "",
                    expiryDateMs = 0L,
                    serialNumber = "",
                    variantSummary = "",
                    variants = listOf(
                        ProductVariantDraft(variantName = "M", sku = "TEE-M", barcode = "VAR-M", purchasePrice = 200.0, sellingPrice = 399.0, stockQty = 5.0),
                        ProductVariantDraft(variantName = "L", sku = "TEE-L", barcode = "VAR-L", purchasePrice = 210.0, sellingPrice = 429.0, stockQty = 3.0)
                    )
                )
            ).getOrThrow()

            val variants = db.productVariantDao().getActiveForProduct(product.id)
            assertEquals(2, variants.size)
            assertEquals(8.0, db.productDao().getById(product.id)!!.stockQty, 0.001)

            val varM = variants.first { it.variantName == "M" }
            val sale = posRepo.completeSale(
                orgId = orgId,
                branchId = brId,
                branchCode = "BR01",
                actor = actor,
                cartLines = listOf(
                    CartLine(
                        productId = product.id,
                        productName = product.name,
                        variantId = varM.id,
                        variantName = varM.variantName,
                        sku = varM.sku,
                        unit = "PCS",
                        qty = 2.0,
                        unitCost = varM.purchasePrice,
                        unitPrice = varM.sellingPrice,
                        taxRatePercent = 0.0
                    )
                ),
                customerId = "",
                customerName = "Walk-in",
                payments = listOf(PaymentTenderInput("UPI", 798.0))
            ).getOrThrow()

            // Sale item records variant details
            val item = sale.detail.items.single()
            assertEquals(varM.id, item.variantId)
            assertEquals("M", item.variantName)

            // Variant M went 5 -> 3, parent went 8 -> 6
            assertEquals(3.0, db.productVariantDao().getById(varM.id)!!.stockQty, 0.001)
            assertEquals(6.0, db.productDao().getById(product.id)!!.stockQty, 0.001)

            // Return 1x M restores M to 4 and parent to 7
            posRepo.returnOrVoidSale(
                orgId = orgId,
                branchId = brId,
                actor = actor,
                saleId = sale.detail.sale.id,
                returnQtysByItemId = mapOf(item.id to 1.0),
                refundMethod = "UPI",
                reason = "Size exchange"
            ).getOrThrow()

            assertEquals(4.0, db.productVariantDao().getById(varM.id)!!.stockQty, 0.001)
            assertEquals(7.0, db.productDao().getById(product.id)!!.stockQty, 0.001)
        } finally {
            db.close()
        }
    }

    @Test
    fun inlineVariantChip_keepsZeroStockVariantEnabledAndClickable() {
        var picked: ProductVariantEntity? = null
        val product = ProductEntity(
            id = "p_oil", orgId = "org1", name = "Coconut Oil", sku = "OIL", barcode = "",
            imageUri = "", categoryName = "Groceries", brandName = "", supplierId = "",
            description = "", purchasePrice = 100.0, sellingPrice = 150.0, wholesalePrice = 140.0,
            mrp = 160.0, taxRatePercent = 0.0, hsnCode = "", unit = "LITER", stockQty = 0.0,
            minStock = 1.0, maxStock = 50.0, batchNumber = "", expiryDateMs = 0L, serialNumber = "",
            variantSummary = "2 variants", hasVariants = true, createdAtMs = 1L, updatedAtMs = 1L
        )
        val zeroVariant = ProductVariantEntity(
            id = "v_500", orgId = "org1", productId = "p_oil", variantName = "500ml Bottle",
            sku = "OIL-500", barcode = "", purchasePrice = 60.0, sellingPrice = 85.0, mrp = 90.0,
            stockQty = 0.0, minStock = 1.0, unit = "ML", createdAtMs = 1L, updatedAtMs = 1L
        )
        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                PosProductGridCard(
                    product = product,
                    variants = listOf(zeroVariant),
                    qtyInCart = 0.0,
                    cartQtyByVariantId = emptyMap(),
                    isExpanded = true,
                    currencySymbol = "₹",
                    onTapParent = {},
                    onSelectVariant = { picked = it }
                )
            }
        }
        composeRule.onNodeWithTag("pos_inline_variant_oil-500").assertIsDisplayed().assertIsEnabled().performClick()
        assertEquals("v_500", picked?.id)
    }

    @Test
    fun weightEntryDialog_byAmountMode_computesExactWeightAndAddsToBill() {
        var addedQty = -1.0
        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                WeightEntryDialog(
                    title = "Sugar",
                    unit = "KG",
                    unitPrice = 40.0,
                    availableStock = 0.0,
                    currencySymbol = "₹",
                    onAddQty = { addedQty = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("weight_mode_amount_chip").performClick()
        composeRule.onNodeWithTag("weight_amount_100").performClick()
        composeRule.onNodeWithText("2.5 kg").assertIsDisplayed()
        composeRule.onNodeWithTag("weight_add_to_bill_button").performScrollTo().performClick()
        assertEquals(2.5, addedQty, 0.0001)
    }

    @Test
    fun posHubScreen_allowsSellingZeroStockProduct_andShowsGridListToggle() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        var vm: PosViewModel? = null
        try {
            val invRepo = InventoryRepository(db)
            val posRepo = PosRepository(db)
            val custRepo = CustomerRepository(db)
            val orgId = "org_ui"
            val brId = "br_ui"
            val owner = runCatching {
                kotlinx.coroutines.runBlocking { seedOrgBranchActor(db, orgId, brId) }
            }.getOrThrow()
            val savedProduct = kotlinx.coroutines.runBlocking {
                invRepo.saveProduct(
                    orgId, brId, owner,
                    ProductInput(
                        existingId = null, name = "Zero Stock Mug", sku = "MUG-0", barcode = "",
                        imageUri = "", categoryName = "Home", brandName = "", supplierId = "",
                        description = "", purchasePrice = 50.0, sellingPrice = 99.0, wholesalePrice = 80.0,
                        mrp = 120.0, taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 2.0,
                        maxStock = 20.0, openingStock = 0.0, batchNumber = "", expiryDateMs = 0L,
                        serialNumber = "", variantSummary = ""
                    )
                ).getOrThrow()
            }
            assertEquals("Zero Stock Mug", savedProduct.name)
            assertEquals(0.0, savedProduct.stockQty, 0.0001)
            val persistedProduct = kotlinx.coroutines.runBlocking {
                db.productDao().getById(savedProduct.id)
            }
            assertEquals(savedProduct.id, persistedProduct?.id)
            val org = kotlinx.coroutines.runBlocking { db.organisationDao().getById(orgId)!! }
            val branch = kotlinx.coroutines.runBlocking { db.branchDao().getById(brId)!! }
            val posVm = PosViewModel(posRepo, invRepo, custRepo, orgId)
            vm = posVm

            composeRule.setContent {
                RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                    PosHubScreen(
                        vm = posVm,
                        org = org,
                        branch = branch,
                        actor = owner,
                        onShowMessage = {}
                    )
                }
            }

            composeRule.runOnIdle {}
            composeRule.waitUntil(timeoutMillis = 15_000L) {
                posVm.products.value.any { it.id == savedProduct.id }
            }
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 15_000L) {
                composeRule.onAllNodesWithText("Zero Stock Mug").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("pos_view_toggle_button").assertIsDisplayed()
            composeRule.onAllNodesWithText("Zero Stock Mug").onLast().assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 10_000L) {
                posVm.cartLines.value.size == 1
            }
            assertEquals("Zero Stock Mug", posVm.cartLines.value.first().productName)
        } finally {
            vm?.viewModelScope?.cancel()
            db.close()
        }
    }

    private suspend fun seedOrgBranchActor(
        db: RetailCoreDatabase,
        orgId: String,
        branchId: String
    ): EmployeeEntity {
        db.organisationDao().upsert(
            OrganisationEntity(
                id = orgId,
                ownerUid = "local_device_owner",
                businessName = "Test Mart",
                businessType = "GENERAL",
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
        val owner = EmployeeEntity(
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
        db.employeeDao().upsert(owner)
        return owner
    }
}
