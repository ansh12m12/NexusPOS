package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.config.NegativeStockPolicy
import com.example.core.data.CartLine
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.InventoryRepository
import com.example.core.data.NegativeStockBlockedException
import com.example.core.data.NegativeStockWarningException
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PoLineDraft
import com.example.core.data.PosRepository
import com.example.core.data.PricingRuleInput
import com.example.core.data.PricingRulesRepository
import com.example.core.data.ProductInput
import com.example.core.data.ProductUomDraft
import com.example.core.data.SupplierInput
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.PricingRuleEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductUomConversionEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.domain.DocStatus
import com.example.core.domain.DocumentLifecycleController
import com.example.core.domain.NegativeStockCheckResult
import com.example.core.domain.NegativeStockGuard
import com.example.core.domain.PricingRuleBucketIndex
import com.example.core.domain.PricingRuleEngine
import com.example.core.domain.StockDemandItem
import com.example.core.domain.UomConversionHelper
import com.example.core.domain.UomLookupIndex
import com.example.core.domain.ValidationOutcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ErpNextFeaturesTest {

    @Test
    fun documentLifecycleControllerValidatesTransitionsAndAmendments() {
        assertTrue(DocumentLifecycleController.canEdit(DocStatus.DRAFT))
        assertTrue(DocumentLifecycleController.canSubmit(DocStatus.DRAFT))
        assertTrue(DocumentLifecycleController.canCancel(DocStatus.SUBMITTED, hasActiveDownstreamLinks = false))
        assertTrue(!DocumentLifecycleController.canCancel(DocStatus.SUBMITTED, hasActiveDownstreamLinks = true))
        assertTrue(DocumentLifecycleController.canAmend(DocStatus.CANCELLED))

        val blockedCancel = DocumentLifecycleController.validateCancel(
            DocStatus.SUBMITTED,
            reason = "Wrong qty",
            downstreamLinks = listOf("GRN-01")
        )
        assertTrue(blockedCancel is ValidationOutcome.Block)

        val ref1 = DocumentLifecycleController.buildAmendmentRef("po1", "PO-BR01-0004", 0)
        assertEquals("PO-BR01-0004-1", ref1.nextDocNumber)
        assertEquals(1, ref1.nextSeq)

        val ref2 = DocumentLifecycleController.buildAmendmentRef("po2", ref1.nextDocNumber, ref1.nextSeq)
        assertEquals("PO-BR01-0004-2", ref2.nextDocNumber)
        assertEquals(2, ref2.nextSeq)

        val ruleErrors = DocumentLifecycleController.validatePricingRuleFields(
            title = "A",
            ruleType = "PERCENT_OFF",
            discountValue = 150.0,
            freeProductId = "",
            freeQty = 0.0,
            validFromMs = 200L,
            validToMs = 100L,
            minQty = -1.0,
            minAmount = -5.0
        )
        assertTrue(ruleErrors.size >= 4)
    }

    @Test
    fun uomConversionHelperAndLookupIndexWorkProperly() {
        assertEquals(24.0, UomConversionHelper.toStockQty(2.0, 12.0), 0.001)
        assertEquals(120.0, UomConversionHelper.effectivePrice(10.0, 12.0, 0.0), 0.001)
        assertEquals(110.0, UomConversionHelper.effectivePrice(10.0, 12.0, 110.0), 0.001)
        assertNotNull(UomConversionHelper.validateConversionFactor("BOX", 0.0, "PCS"))
        assertNotNull(UomConversionHelper.validateConversionFactor("PCS", 12.0, "PCS"))
        assertNull(UomConversionHelper.validateConversionFactor("BOX", 12.0, "PCS"))

        val index = UomLookupIndex(
            listOf(
                ProductUomConversionEntity(
                    id = "u1", orgId = "org1", productId = "p1",
                    uom = "BOX", conversionFactor = 12.0,
                    defaultSellingPrice = 110.0, defaultPurchasePrice = 80.0,
                    barcode = "890BOX12"
                )
            )
        )
        assertNotNull(index.findByBarcode("890box12"))
        val opts = index.optionsForProduct("p1", "PCS", 10.0, 7.0)
        assertEquals(2, opts.size)
        assertEquals("BOX", opts[1].uom)
        assertEquals(110.0, opts[1].defaultSellingPrice, 0.001)
    }

    @Test
    fun negativeStockGuardAggregatesMixedUomLines() {
        val demands = listOf(
            StockDemandItem("p1", "", "Cola", "PCS", availableBaseQty = 15.0, requestedBaseQty = 12.0),
            StockDemandItem("p1", "", "Cola", "PCS", availableBaseQty = 15.0, requestedBaseQty = 5.0)
        )
        assertTrue(NegativeStockGuard.evaluate(NegativeStockPolicy.ALLOW, demands) is NegativeStockCheckResult.AllowWithOversoldNote)
        val warn = NegativeStockGuard.evaluate(NegativeStockPolicy.WARN, demands) as NegativeStockCheckResult.RequireConfirm
        assertEquals(-2.0, warn.shortfalls.first().projectedBalance, 0.001)
        val block = NegativeStockGuard.evaluate(NegativeStockPolicy.BLOCK, demands) as NegativeStockCheckResult.Block
        assertEquals(17.0, block.shortfalls.first().requestedBaseQty, 0.001)
    }

    @Test
    fun pricingRuleEngineAppliesPriorityStackingSegmentAndFreeItems() {
        val now = 1_000_000L
        val prod = ProductEntity(
            id = "p_soda", orgId = "org1", name = "Soda", sku = "SD-1", barcode = "",
            imageUri = "", categoryName = "Beverages", brandName = "Fizz", supplierId = "",
            description = "", purchasePrice = 10.0, sellingPrice = 100.0, wholesalePrice = 90.0,
            mrp = 100.0, taxRatePercent = 0.0, hsnCode = "", unit = "PCS", stockQty = 50.0,
            minStock = 5.0, maxStock = 100.0, batchNumber = "", expiryDateMs = 0L,
            serialNumber = "", variantSummary = "", status = "ACTIVE", createdAtMs = 1L, updatedAtMs = 1L
        )
        val archivedFree = prod.copy(id = "p_arch", name = "Old Gift", status = "ARCHIVED")
        val ruleCat = PricingRuleEntity(
            id = "r_cat", orgId = "org1", title = "Bev 5%", applyOn = "CATEGORY",
            targetRefId = "Beverages", targetRefLabel = "Beverages", ruleType = "PERCENT_OFF",
            discountValue = 5.0, priority = 10, allowStacking = false, active = true,
            createdAtMs = 1L, updatedAtMs = 1L
        )
        val ruleItem = PricingRuleEntity(
            id = "r_item", orgId = "org1", title = "Soda 20%", applyOn = "ITEM",
            targetRefId = "p_soda", targetRefLabel = "Soda", ruleType = "PERCENT_OFF",
            discountValue = 20.0, priority = 10, allowStacking = true, active = true,
            createdAtMs = 1L, updatedAtMs = 1L
        )
        val ruleVip = PricingRuleEntity(
            id = "r_vip", orgId = "org1", title = "VIP 10% Bill", applyOn = "TRANSACTION",
            customerSegment = "VIP", ruleType = "PERCENT_OFF",
            discountValue = 10.0, priority = 50, active = true, validFromMs = now - 1000L, validToMs = now + 1000L,
            createdAtMs = 1L, updatedAtMs = 1L
        )
        val ruleFree = PricingRuleEntity(
            id = "r_free", orgId = "org1", title = "Buy 2 Get 1", applyOn = "ITEM",
            targetRefId = "p_soda", targetRefLabel = "Soda", minQty = 2.0,
            ruleType = "FREE_ITEM", freeProductId = "p_soda", freeQty = 1.0,
            priority = 20, allowStacking = true, active = true,
            createdAtMs = 1L, updatedAtMs = 1L
        )
        val ruleArchivedFree = PricingRuleEntity(
            id = "r_arch", orgId = "org1", title = "Dead Gift", applyOn = "ITEM",
            targetRefId = "p_soda", ruleType = "FREE_ITEM", freeProductId = "p_arch", freeQty = 1.0,
            priority = 15, allowStacking = true, active = true,
            createdAtMs = 1L, updatedAtMs = 1L
        )

        val idx = PricingRuleBucketIndex(listOf(ruleCat, ruleItem, ruleVip, ruleFree, ruleArchivedFree))
        val res = PricingRuleEngine.evaluate(
            lines = listOf(CartLine("p_soda", "Soda", unit = "PCS", qty = 2.0, unitPrice = 100.0)),
            ruleIndex = idx,
            productsById = mapOf("p_soda" to prod, "p_arch" to archivedFree),
            customerSegment = "VIP",
            nowMs = now
        )

        // r_free (p20, stackable) + r_item (p10, item beats category, stackable) + r_vip (bill 10%) apply;
        // r_arch skipped (archived free item), r_cat skipped (non-stackable lower specificity than r_item)
        assertEquals(1, res.freeItemGrants.size)
        assertEquals("p_soda", res.freeItemGrants.first().productId)
        assertEquals(1.0, res.freeItemGrants.first().qty, 0.001)
        assertEquals(40.0, res.adjustedLines.first().discountValue, 0.001) // 20% of 200
        assertEquals(16.0, res.billDiscountAmount, 0.001) // 10% of 160
        assertTrue(res.skippedRules.any { it.ruleId == "r_arch" })
        assertTrue(res.skippedRules.any { it.ruleId == "r_cat" })
    }

    @Test
    fun roomIntegrationUomCheckoutNegativeStockAndPoLifecycle() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val invRepo = InventoryRepository(db)
            val posRepo = PosRepository(db)
            val rulesRepo = PricingRulesRepository(db)
            val orgId = "org_erp"
            val brId = "br_erp"
            db.organisationDao().upsert(
                OrganisationEntity(
                    id = orgId, ownerUid = "local", businessName = "Nexus Mart",
                    businessType = "GENERAL", currencyCode = "INR", taxScheme = "GST",
                    pharmacyMode = false, createdAtMs = 1L, updatedAtMs = 1L
                )
            )
            db.branchDao().upsert(
                BranchEntity(
                    id = brId, orgId = orgId, branchCode = "BR01", name = "Main",
                    createdAtMs = 1L, updatedAtMs = 1L
                )
            )
            val ownerEntity = EmployeeEntity(
                id = "e_own", orgId = orgId, branchId = brId, displayName = "Owner",
                role = "OWNER", pinSalt = "s", pinHash = "h", active = true,
                createdAtMs = 1L, updatedAtMs = 1L
            )
            val owner = EmployeeEntityProxy("e_own", "Owner", "OWNER")

            val prod = invRepo.saveProduct(
                orgId, brId, ownerEntity,
                ProductInput(
                    existingId = null, name = "Water Bottle", sku = "WB-1", barcode = "WB1",
                    imageUri = "", categoryName = "Drinks", brandName = "Aqua", supplierId = "",
                    description = "", purchasePrice = 10.0, sellingPrice = 20.0, wholesalePrice = 18.0,
                    mrp = 20.0, taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 5.0,
                    maxStock = 200.0, openingStock = 20.0, batchNumber = "", expiryDateMs = 0L,
                    serialNumber = "", variantSummary = "",
                    uoms = listOf(ProductUomDraft(uom = "BOX", conversionFactor = 12.0, defaultSellingPrice = 220.0, defaultPurchasePrice = 100.0, barcode = "WB-BOX"))
                )
            ).getOrThrow()

            // Save a pricing rule
            val rule = rulesRepo.saveRule(
                orgId, brId, owner,
                PricingRuleInput(title = "Bulk 10%", applyOn = "ITEM", targetRefId = prod.id, targetDisplayName = prod.name, ruleType = "PERCENT_OFF", discountValue = 10.0)
            ).getOrThrow()
            assertEquals("Bulk 10%", rule.title)

            // 1. Negative stock BLOCK: 2 BOX = 24 PCS > 20 PCS available
            val blocked = posRepo.completeSale(
                orgId = orgId, branchId = brId, branchCode = "BR01", actor = owner,
                cartLines = listOf(
                    CartLine(prod.id, prod.name, unit = "BOX", baseUnit = "PCS", qty = 2.0, unitPrice = 220.0, conversionFactor = 12.0)
                ),
                payments = listOf(PaymentTenderInput("CASH", 440.0)),
                negativeStockPolicy = NegativeStockPolicy.BLOCK
            )
            assertTrue(blocked.exceptionOrNull() is NegativeStockBlockedException)

            // 2. Negative stock WARN without confirm throws Warning
            val warned = posRepo.completeSale(
                orgId = orgId, branchId = brId, branchCode = "BR01", actor = owner,
                cartLines = listOf(
                    CartLine(prod.id, prod.name, unit = "BOX", baseUnit = "PCS", qty = 2.0, unitPrice = 220.0, conversionFactor = 12.0)
                ),
                payments = listOf(PaymentTenderInput("CASH", 440.0)),
                negativeStockPolicy = NegativeStockPolicy.WARN,
                confirmNegativeStock = false
            )
            assertTrue(warned.exceptionOrNull() is NegativeStockWarningException)

            // 3. Checkout 1 BOX (12 PCS) succeeds and deducts 12 base PCS (20 -> 8)
            val saleRes = posRepo.completeSale(
                orgId = orgId, branchId = brId, branchCode = "BR01", actor = owner,
                cartLines = listOf(
                    CartLine(prod.id, prod.name, unit = "BOX", baseUnit = "PCS", qty = 1.0, unitPrice = 220.0, conversionFactor = 12.0)
                ),
                payments = listOf(PaymentTenderInput("CASH", 220.0)),
                negativeStockPolicy = NegativeStockPolicy.BLOCK
            ).getOrThrow()
            assertEquals(8.0, db.productDao().getById(prod.id)!!.stockQty, 0.001)

            // 4. Cancel invoice restores 12 base PCS (8 -> 20) & Amend creates DRAFT
            posRepo.cancelSaleDocument(orgId, brId, owner, saleRes.detail.sale.id, "Customer changed mind").getOrThrow()
            assertEquals(20.0, db.productDao().getById(prod.id)!!.stockQty, 0.001)
            val amendedSale = posRepo.amendSaleDocument(orgId, brId, owner, saleRes.detail.sale.id).getOrThrow()
            assertEquals(DocStatus.DRAFT.code, amendedSale.sale.docstatus)
            assertTrue(amendedSale.sale.invoiceNo.endsWith("-1"))

            // 5. PO lifecycle: Create -> Cancel -> Amend -> Submit -> Receive GRN (1 BOX = +12 PCS -> 32)
            val sup = invRepo.saveSupplier(orgId, brId, ownerEntity, SupplierInput(null, "Aqua Dist", "", "", "", "", "", "Drinks", 15, 0.0)).getOrThrow()
            val po = invRepo.createPurchaseOrder(
                orgId, brId, "BR01", ownerEntity, sup,
                listOf(PoLineDraft(prod.id, prod.name, orderedQty = 1.0, unitCost = 100.0, uom = "BOX", conversionFactor = 12.0)),
                notes = "Test PO"
            ).getOrThrow()
            invRepo.cancelPurchaseOrder(orgId, brId, ownerEntity, po.id, "Wrong qty").getOrThrow()
            val amendedPo = invRepo.amendPurchaseOrder(orgId, brId, ownerEntity, po.id).getOrThrow()
            assertEquals(DocStatus.DRAFT.code, amendedPo.docstatus)
            assertTrue(amendedPo.poNumber.endsWith("-1"))
            invRepo.submitDraftPurchaseOrder(orgId, brId, ownerEntity, amendedPo.id).getOrThrow()
            invRepo.receivePurchaseOrder(orgId, brId, ownerEntity, amendedPo.id).getOrThrow()
            assertEquals(32.0, db.productDao().getById(prod.id)!!.stockQty, 0.001)
            // Cancelling a PO after GRN must fail!
            val badCancel = invRepo.cancelPurchaseOrder(orgId, brId, ownerEntity, amendedPo.id, "Try cancel after GRN")
            assertTrue(badCancel.isFailure)

            // 6. Inventory adjustStock Negative Stock Guard (current stock = 32 PCS)
            val adjBlocked = invRepo.adjustStock(
                orgId, brId, ownerEntity, prod.id, "ADJUSTMENT_OUT", -40.0, "Count variance",
                negativeStockPolicy = NegativeStockPolicy.BLOCK
            )
            assertTrue(adjBlocked.exceptionOrNull() is NegativeStockBlockedException)

            val adjWarn = invRepo.adjustStock(
                orgId, brId, ownerEntity, prod.id, "DAMAGE", -40.0, "Flood damage",
                negativeStockPolicy = NegativeStockPolicy.WARN,
                confirmNegativeStock = false
            )
            assertTrue(adjWarn.exceptionOrNull() is NegativeStockWarningException)

            val adjWarnConfirmed = invRepo.adjustStock(
                orgId, brId, ownerEntity, prod.id, "ADJUSTMENT_OUT", -35.0, "Manual write-off",
                negativeStockPolicy = NegativeStockPolicy.WARN,
                confirmNegativeStock = true
            ).getOrThrow()
            assertEquals(-3.0, adjWarnConfirmed, 0.001)
            val lastMv = db.stockMovementDao().sumMovementsForProduct(prod.id)
            assertEquals(-3.0, lastMv, 0.001)
        } finally {
            db.close()
        }
    }
}
