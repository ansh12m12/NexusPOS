package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.CartLine
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.DiscountType
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.InventoryRepository
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PosPricingEngine
import com.example.core.data.PosRepository
import com.example.core.data.ProductInput
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.hardware.ThermalReceiptFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4PosTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var invRepo: InventoryRepository
    private lateinit var custRepo: CustomerRepository
    private lateinit var posRepo: PosRepository

    private val orgId = "org_pos"
    private val branchId = "br_pos"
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
    private val cashier = EmployeeEntityProxy("emp_cashier", "Cashier", "CASHIER")

    private val org = OrganisationEntity(
        id = orgId,
        ownerUid = "local_device_owner",
        businessName = "NexusPOS Mart",
        businessType = "GROCERY",
        currencyCode = "INR",
        taxScheme = "GST",
        gstin = "27AABCU9603R1ZM",
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    private fun productInput(
        existingId: String? = null,
        name: String,
        sku: String,
        barcode: String = "",
        purchasePrice: Double,
        sellingPrice: Double,
        taxRatePercent: Double = 0.0,
        unit: String = "PCS",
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
        wholesalePrice = sellingPrice,
        mrp = sellingPrice,
        taxRatePercent = taxRatePercent,
        hsnCode = "",
        unit = unit,
        minStock = 2.0,
        maxStock = 100.0,
        openingStock = openingStock,
        batchNumber = "",
        expiryDateMs = 0L,
        serialNumber = "",
        variantSummary = ""
    )

    @Before
    fun setup() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.organisationDao().upsert(org)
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
        invRepo = InventoryRepository(db)
        custRepo = CustomerRepository(db)
        posRepo = PosRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun pricingEngineHandlesExclusiveAndInclusiveGstAndDiscounts() {
        val line = CartLine(
            productId = "p1",
            productName = "Basmati Rice",
            unit = "KG",
            qty = 2.5,
            unitCost = 80.0,
            unitPrice = 100.0,
            taxRatePercent = 18.0,
            discountType = DiscountType.PERCENT,
            discountValue = 10.0
        )
        val excl = PosPricingEngine.compute(listOf(line), DiscountType.FIXED, 25.0, taxInclusive = false)
        assertEquals(250.0, excl.subtotal, 0.01)
        assertEquals(50.0, excl.discountTotal, 0.01)
        assertEquals(200.0, excl.taxableTotal, 0.01)
        assertEquals(36.0, excl.taxTotal, 0.01)
        assertEquals(18.0, excl.cgstTotal, 0.01)
        assertEquals(18.0, excl.sgstTotal, 0.01)
        assertEquals(236.0, excl.grandTotal, 0.01)
        assertEquals(200.0, excl.costTotal, 0.01)
        assertEquals(0.0, excl.grossProfit, 0.01)

        val incl = PosPricingEngine.compute(
            listOf(CartLine(productId = "p2", productName = "Soap", qty = 1.0, unitCost = 60.0, unitPrice = 118.0, taxRatePercent = 18.0)),
            taxInclusive = true
        )
        assertEquals(118.0, incl.grandTotal, 0.01)
        assertEquals(100.0, incl.taxableTotal, 0.01)
        assertEquals(18.0, incl.taxTotal, 0.01)
        assertEquals(40.0, incl.grossProfit, 0.01)
    }

    @Test
    fun atomicSplitTenderSaleUpdatesStockCreditSnapshotsAndSequentialNumber() = runTest {
        val prod = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            productInput(
                name = "Sugar",
                sku = "SUG-1",
                barcode = "8901234567890",
                purchasePrice = 40.0,
                sellingPrice = 50.0,
                unit = "KG",
                openingStock = 20.0
            )
        ).getOrThrow()

        val cust = custRepo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Ramesh Traders", phone = "9999900000", creditLimit = 500.0)
        ).getOrThrow()

        val result = posRepo.completeSale(
            orgId = orgId,
            branchId = branchId,
            branchCode = "BR01",
            actor = cashier,
            cartLines = listOf(
                CartLine(
                    productId = prod.id,
                    productName = prod.name,
                    sku = prod.sku,
                    unit = prod.unit,
                    qty = 4.0,
                    unitCost = prod.purchasePrice,
                    unitPrice = prod.sellingPrice,
                    taxRatePercent = prod.taxRatePercent
                )
            ),
            customerId = cust.id,
            customerName = cust.name,
            payments = listOf(
                PaymentTenderInput("CASH", 100.0),
                PaymentTenderInput("UPI", 50.0),
                PaymentTenderInput("CREDIT", 100.0)
            )
        ).getOrThrow()

        assertTrue(result.detail.sale.invoiceNo.matches(Regex("BR01-\\d{4}-000001")))
        assertEquals(50.0, result.changeDue, 0.01)
        assertEquals(200.0, result.detail.sale.grandTotal, 0.01)
        assertEquals(100.0, result.detail.sale.paidTotal, 0.01)
        assertEquals(100.0, result.detail.sale.creditTotal, 0.01)

        val updatedProd = db.productDao().getById(prod.id)!!
        assertEquals(16.0, updatedProd.stockQty, 0.001)
        assertEquals(16.0, db.stockMovementDao().sumMovementsForProduct(prod.id), 0.001)

        assertEquals(100.0, custRepo.getCustomerBalance(orgId, cust.id), 0.01)

        invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            productInput(
                existingId = prod.id,
                name = "Sugar Premium",
                sku = "SUG-1",
                purchasePrice = 99.0,
                sellingPrice = 120.0
            )
        ).getOrThrow()
        val fetched = posRepo.getSaleDetail(result.detail.sale.id)!!
        assertEquals(50.0, fetched.items.first().unitPriceSnapshot, 0.01)
        assertEquals(40.0, fetched.items.first().unitCostSnapshot, 0.01)
        assertEquals(160.0, fetched.sale.costTotal, 0.01)

        val r58 = ThermalReceiptFormatter.formatText(org, fetched, "₹", 32)
        val r80 = ThermalReceiptFormatter.formatText(org, fetched, "₹", 48)
        assertTrue(r58.contains("BR01-") && r58.contains("GRAND TOTAL"))
        assertTrue(r80.contains("Ramesh Traders"))
        val escPos = ThermalReceiptFormatter.buildEscPosBytes(org, fetched, "₹", 32)
        assertTrue(escPos.isNotEmpty() && escPos[0] == 0x1B.toByte() && escPos[1] == 0x40.toByte())
    }

    @Test
    fun returnRestoresStockReversesCreditAndBlocksCashier() = runTest {
        val prod = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            productInput(name = "Oil 1L", sku = "OIL-1", purchasePrice = 100.0, sellingPrice = 150.0, openingStock = 10.0)
        ).getOrThrow()
        val cust = custRepo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Sita Store", creditLimit = 1000.0)
        ).getOrThrow()

        val sale = posRepo.completeSale(
            orgId = orgId,
            branchId = branchId,
            branchCode = "BR01",
            actor = owner,
            cartLines = listOf(CartLine(prod.id, prod.name, prod.sku, qty = 2.0, unitCost = 100.0, unitPrice = 150.0)),
            customerId = cust.id,
            customerName = cust.name,
            payments = listOf(PaymentTenderInput("CREDIT", 300.0))
        ).getOrThrow().detail

        val denied = posRepo.returnOrVoidSale(
            orgId, branchId, cashier, sale.sale.id,
            mapOf(sale.items.first().id to 1.0), "CREDIT_LEDGER", "Damaged seal"
        )
        assertTrue(denied.isFailure)

        val refunded = posRepo.returnOrVoidSale(
            orgId, branchId, owner, sale.sale.id,
            mapOf(sale.items.first().id to 1.0), "CREDIT_LEDGER", "Customer changed mind"
        ).getOrThrow()
        assertEquals(150.0, refunded, 0.01)

        val pAfter = db.productDao().getById(prod.id)!!
        assertEquals(9.0, pAfter.stockQty, 0.001)
        assertEquals(9.0, db.stockMovementDao().sumMovementsForProduct(prod.id), 0.001)
        assertEquals(150.0, custRepo.getCustomerBalance(orgId, cust.id), 0.01)
        assertEquals("PARTIAL_RETURN", db.saleDao().getSaleById(sale.sale.id)!!.status)
    }

    @Test
    fun holdBillAndQuotationConversionWorkOffline() = runTest {
        val prod = invRepo.saveProduct(
            orgId, branchId, ownerEntity,
            productInput(name = "Tea 250g", sku = "TEA-1", purchasePrice = 90.0, sellingPrice = 120.0, openingStock = 5.0)
        ).getOrThrow()

        val held = posRepo.holdBill(
            orgId, branchId, cashier, "Counter 1", "", "Walk-in Customer",
            listOf(CartLine(prod.id, prod.name, prod.sku, qty = 2.0, unitCost = 90.0, unitPrice = 120.0)),
            DiscountType.FIXED, 10.0, false, "Wait for wallet"
        ).getOrThrow()
        val decoded = posRepo.decodeHeldBill(held)
        assertEquals(1, decoded.lines.size)
        assertEquals(2.0, decoded.lines.first().qty, 0.001)
        posRepo.deleteHeldBill(held.id)
        assertTrue(posRepo.observeHeldBills(orgId).first().isEmpty())

        val quote = posRepo.completeSale(
            orgId, branchId, "BR01", owner,
            listOf(CartLine(prod.id, prod.name, prod.sku, qty = 2.0, unitCost = 90.0, unitPrice = 120.0)),
            docType = "QUOTATION"
        ).getOrThrow().detail
        assertTrue(quote.sale.invoiceNo.startsWith("QT-"))
        assertEquals(5.0, db.productDao().getById(prod.id)!!.stockQty, 0.001)

        val converted = posRepo.convertDocToInvoice(
            orgId, branchId, "BR01", owner, quote.sale.id,
            listOf(PaymentTenderInput("CASH", 240.0))
        ).getOrThrow().detail
        assertTrue(converted.sale.invoiceNo.startsWith("BR01-"))
        assertEquals(3.0, db.productDao().getById(prod.id)!!.stockQty, 0.001)
        assertEquals("CONVERTED", db.saleDao().getSaleById(quote.sale.id)!!.status)
    }
}
