package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.BillSplitCalculator
import com.example.core.data.BillSplitMode
import com.example.core.data.CartLine
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.GuestSplitShare
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PosPricingEngine
import com.example.core.data.PosRepository
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Wave2CheckoutAndSplitTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var posRepo: PosRepository
    private val owner = EmployeeEntityProxy(id = "emp_w2", displayName = "Owner", role = "OWNER")

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        posRepo = PosRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun splitEqualReconcilesExactRemainderCents() {
        val threeWay = BillSplitCalculator.splitEqual(100.0, 3)
        assertEquals(listOf(33.34, 33.33, 33.33), threeWay)
        assertEquals(100.0, threeWay.sum(), 0.0001)

        val sevenWay = BillSplitCalculator.splitEqual(1000.0, 7)
        assertEquals(7, sevenWay.size)
        assertEquals(1000.0, sevenWay.sum(), 0.0001)
    }

    @Test
    fun splitByWholeItemHandlesTaxesAndUnassigned() {
        val lines = listOf(
            CartLine(productId = "p1", productName = "Tea", unitPrice = 50.0, qty = 2.0, taxRatePercent = 5.0),
            CartLine(productId = "p2", productName = "Cake", unitPrice = 100.0, qty = 1.0, taxRatePercent = 18.0)
        )
        val totals = PosPricingEngine.compute(lines)
        val partial = BillSplitCalculator.splitByWholeItem(
            lines = totals.lines,
            effectiveGrandTotal = totals.grandTotal,
            guestCount = 2,
            assignments = mapOf("p1" to 1)
        )
        assertFalse(partial.isFullyAssigned)
        assertEquals(118.0, partial.unassignedTotal, 0.01)

        val full = BillSplitCalculator.splitByWholeItem(
            lines = totals.lines,
            effectiveGrandTotal = totals.grandTotal,
            guestCount = 2,
            assignments = mapOf("p1" to 1, "p2" to 2)
        )
        assertTrue(full.isFullyAssigned)
        assertEquals(totals.grandTotal, full.perGuestAmounts.sum(), 0.001)
        assertEquals(105.0, full.perGuestAmounts[0], 0.01)
        assertEquals(118.0, full.perGuestAmounts[1], 0.01)
    }

    @Test
    fun aggregateTendersGroupsMethodsAndFormatsSummaryNote() {
        val shares = listOf(
            GuestSplitShare(guestIndex = 1, amount = 200.0, method = "UPI"),
            GuestSplitShare(guestIndex = 2, amount = 150.0, method = "CASH"),
            GuestSplitShare(guestIndex = 3, amount = 50.0, method = "UPI")
        )
        val tenders = BillSplitCalculator.aggregateTenders(shares)
        assertEquals(2, tenders.size)
        assertEquals(PaymentTenderInput("UPI", 250.0), tenders[0])
        assertEquals(PaymentTenderInput("CASH", 150.0), tenders[1])
        assertTrue(BillSplitCalculator.isBalanced(shares.map { it.amount }, 400.0))
        assertFalse(BillSplitCalculator.isBalanced(shares.map { it.amount }, 450.0))

        val note = BillSplitCalculator.formatSplitSummaryNote(BillSplitMode.EQUAL, shares, "₹")
        assertTrue(note.contains("Split (Equal ×3)"))
        assertTrue(note.contains("G1 ₹200.00 UPI"))
    }

    @Test
    fun suggestCashTendersReturnsPracticalAscendingNotes() {
        val notes = BillSplitCalculator.suggestCashTenders(135.0)
        assertTrue(notes.isNotEmpty())
        assertTrue(notes.all { it > 135.0 })
        assertTrue(notes == notes.sorted())
        assertTrue(notes.size <= 4)
        assertTrue(notes.contains(200.0))
        assertTrue(notes.contains(500.0))
    }

    @Test
    fun observeRecentTopProductIdsRanksBySoldQuantity() = runBlocking {
        val now = System.currentTimeMillis()
        db.productDao().insert(
            ProductEntity(
                id = "p_slow", orgId = "org1", sku = "SKU-S", name = "Slow Item",
                sellingPrice = 100.0, stockQty = 50.0, createdAtMs = now, updatedAtMs = now
            )
        )
        db.productDao().insert(
            ProductEntity(
                id = "p_fast", orgId = "org1", sku = "SKU-F", name = "Fast Item",
                sellingPrice = 20.0, stockQty = 50.0, createdAtMs = now, updatedAtMs = now
            )
        )

        val saleRes = posRepo.completeSale(
            orgId = "org1",
            branchId = "b1",
            branchCode = "BR1",
            actor = owner,
            cartLines = listOf(
                CartLine(productId = "p_slow", productName = "Slow Item", sku = "SKU-S", qty = 1.0, unitPrice = 100.0),
                CartLine(productId = "p_fast", productName = "Fast Item", sku = "SKU-F", qty = 5.0, unitPrice = 20.0)
            ),
            payments = listOf(
                PaymentTenderInput("UPI", 100.0),
                PaymentTenderInput("CASH", 100.0)
            ),
            notes = "Split (Equal ×2): G1 ₹100.00 UPI · G2 ₹100.00 CASH",
            nowMs = now
        )
        assertTrue(saleRes.isSuccess)
        assertTrue(saleRes.getOrThrow().detail.sale.notes.contains("Split (Equal ×2)"))

        val topIds = posRepo.observeRecentTopProductIds("org1", 5).first()
        assertEquals(listOf("p_fast", "p_slow"), topIds)
    }

    @Test
    fun splitByWholeItemDistinguishesVariantsSharingProductId() {
        val smallShirt = CartLine(
            productId = "p_shirt",
            productName = "Cotton Shirt",
            sku = "SHIRT-S",
            unitPrice = 400.0,
            qty = 1.0,
            variantId = "v_s",
            variantName = "Small"
        )
        val largeShirt = CartLine(
            productId = "p_shirt",
            productName = "Cotton Shirt",
            sku = "SHIRT-L",
            unitPrice = 600.0,
            qty = 1.0,
            variantId = "v_l",
            variantName = "Large"
        )
        val totals = PosPricingEngine.compute(listOf(smallShirt, largeShirt))
        val res = BillSplitCalculator.splitByWholeItem(
            lines = totals.lines,
            effectiveGrandTotal = totals.grandTotal,
            guestCount = 2,
            assignments = mapOf(
                smallShirt.lineKey to 1,
                largeShirt.lineKey to 2
            )
        )
        assertTrue(res.isFullyAssigned)
        assertEquals(400.0, res.perGuestAmounts[0], 0.01)
        assertEquals(600.0, res.perGuestAmounts[1], 0.01)
    }

    @Test
    fun mergeSplitTenderAmountsAndFiniteParsingGuardNonFiniteAndDuplicates() {
        assertEquals(0.0, com.example.ui.screens.parseNonNegativeFiniteAmount("Infinity"), 0.0)
        assertEquals(0.0, com.example.ui.screens.parseNonNegativeFiniteAmount("NaN"), 0.0)
        assertEquals(0.0, com.example.ui.screens.parseNonNegativeFiniteAmount("-25.0"), 0.0)
        assertEquals(125.5, com.example.ui.screens.parseNonNegativeFiniteAmount(" 125.50 "), 0.001)

        val merged = com.example.ui.screens.mergeSplitTenderAmounts(
            listOf(
                PaymentTenderInput("UPI", 250.0),
                PaymentTenderInput("upi", 150.25),
                PaymentTenderInput("CASH", Double.POSITIVE_INFINITY),
                PaymentTenderInput("CASH", Double.NaN),
                PaymentTenderInput("BANK", 99.75)
            )
        )
        assertEquals(2, merged.size)
        assertEquals(400.25, merged["UPI"] ?: 0.0, 0.001)
        assertEquals(99.75, merged["BANK"] ?: 0.0, 0.001)
    }

    @Test
    fun posPricingEngineAssignsRoundingRemainderPastTrailingFreeItem() {
        val lines = listOf(
            CartLine(productId = "p1", productName = "A", unitPrice = 100.0, qty = 1.0),
            CartLine(productId = "p2", productName = "B", unitPrice = 100.0, qty = 1.0),
            CartLine(productId = "p3", productName = "C", unitPrice = 100.0, qty = 1.0),
            CartLine(productId = "p_free", productName = "Freebie", unitPrice = 0.0, qty = 1.0, isFreeItem = true)
        )
        val totals = PosPricingEngine.compute(
            lines = lines,
            invoiceDiscountType = com.example.core.data.DiscountType.FIXED,
            invoiceDiscountValue = 10.0
        )
        assertEquals(10.0, totals.invoiceDiscountTotal, 0.001)
        assertEquals(290.0, totals.grandTotal, 0.001)
        assertEquals(0.0, totals.lines.last().invoiceDiscountShare, 0.001)
    }

    @Test
    fun completeSaleRejectsNonFinitePaymentAmountsAndIgnoresZeroFreeReturnPayment() = runBlocking {
        val now = System.currentTimeMillis()
        db.productDao().insert(
            ProductEntity(
                id = "p_paid", orgId = "org1", sku = "PAID-1", name = "Paid Item",
                sellingPrice = 100.0, stockQty = 10.0, createdAtMs = now, updatedAtMs = now
            )
        )
        db.productDao().insert(
            ProductEntity(
                id = "p_gift", orgId = "org1", sku = "GIFT-1", name = "Free Gift",
                sellingPrice = 50.0, stockQty = 10.0, createdAtMs = now, updatedAtMs = now
            )
        )
        val rejected = posRepo.completeSale(
            orgId = "org1",
            branchId = "b1",
            branchCode = "BR1",
            actor = owner,
            cartLines = listOf(CartLine(productId = "p_paid", productName = "Paid Item", sku = "PAID-1", qty = 1.0, unitPrice = 100.0)),
            payments = listOf(PaymentTenderInput("UPI", Double.POSITIVE_INFINITY)),
            nowMs = now
        )
        assertTrue(rejected.isFailure)

        val sale = posRepo.completeSale(
            orgId = "org1",
            branchId = "b1",
            branchCode = "BR1",
            actor = owner,
            cartLines = listOf(
                CartLine(productId = "p_paid", productName = "Paid Item", sku = "PAID-1", qty = 1.0, unitPrice = 100.0),
                CartLine(productId = "p_gift", productName = "Free Gift", sku = "GIFT-1", qty = 1.0, unitPrice = 0.0, isFreeItem = true)
            ),
            payments = listOf(PaymentTenderInput("CASH", 100.0)),
            nowMs = now
        ).getOrThrow()
        val giftItem = sale.detail.items.first { it.isFreeItem }
        val ret = posRepo.returnOrVoidSale(
            orgId = "org1",
            branchId = "b1",
            actor = owner,
            saleId = sale.detail.sale.id,
            returnQtysByItemId = mapOf(giftItem.id to 1.0),
            refundMethod = "CASH",
            reason = "Returned freebie",
            nowMs = now + 1000L
        )
        assertTrue(ret.isSuccess)
        assertEquals(0.0, ret.getOrThrow(), 0.001)
        val paymentsAfter = db.saleDao().getPaymentsForSale(sale.detail.sale.id)
        assertTrue(paymentsAfter.none { it.reference == "RETURN" && it.amount == 0.0 })
    }

    @Test
    fun switchLineUomPreservesVariantPriceAndCost() {
        val invRepo = com.example.core.data.InventoryRepository(db)
        val custRepo = com.example.core.data.CustomerRepository(db)
        val vm = com.example.ui.viewmodel.PosViewModel(posRepo, invRepo, custRepo, "org1")
        val now = System.currentTimeMillis()
        val parent = ProductEntity(
            id = "p_oil", orgId = "org1", sku = "OIL-PARENT", name = "Cooking Oil",
            sellingPrice = 100.0, purchasePrice = 70.0, unit = "BTL", stockQty = 20.0,
            createdAtMs = now, updatedAtMs = now
        )
        val premiumVariant = com.example.core.database.ProductVariantEntity(
            id = "v_prem", productId = "p_oil", orgId = "org1", sku = "OIL-PREM",
            variantName = "Cold Pressed 1L", sellingPrice = 240.0, purchasePrice = 180.0,
            unit = "BTL", stockQty = 10.0, createdAtMs = now, updatedAtMs = now
        )
        vm.addVariant(parent, premiumVariant, 1.0)
        val lineKey = vm.cartLines.value.single().lineKey
        vm.switchLineUom(
            lineKey,
            com.example.core.domain.UomOption(uom = "CASE", conversionFactor = 6.0)
        )
        val updated = vm.cartLines.value.single()
        assertEquals("CASE", updated.unit)
        assertEquals(6.0, updated.conversionFactor, 0.001)
        assertEquals(1440.0, updated.unitPrice, 0.01)
        assertEquals(1080.0, updated.unitCost, 0.01)
    }
}
