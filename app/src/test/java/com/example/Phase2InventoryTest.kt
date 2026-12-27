package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.InventoryRepository
import com.example.core.data.PoLineDraft
import com.example.core.data.ProductInput
import com.example.core.data.SupplierInput
import com.example.core.database.EmployeeEntity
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
class Phase2InventoryTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var repo: InventoryRepository

    private val orgId = "org_test_p2"
    private val branchId = "br_main"
    private val owner = EmployeeEntity(
        id = "emp_owner",
        orgId = orgId,
        branchId = branchId,
        displayName = "Owner",
        role = "OWNER",
        pinSalt = "salt",
        pinHash = "hash",
        active = true,
        createdAtMs = 1L,
        updatedAtMs = 1L
    )
    private val cashier = EmployeeEntity(
        id = "emp_cashier",
        orgId = orgId,
        branchId = branchId,
        displayName = "Cashier",
        role = "CASHIER",
        pinSalt = "salt",
        pinHash = "hash",
        active = true,
        createdAtMs = 2L,
        updatedAtMs = 2L
    )

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = InventoryRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun sampleProduct(
        existingId: String? = null,
        name: String = "Basmati Rice 5kg",
        sku: String = "RICE5KG",
        purchasePrice: Double = 400.0,
        sellingPrice: Double = 520.0,
        openingStock: Double = 10.0,
        minStock: Double = 5.0
    ) = ProductInput(
        existingId = existingId,
        name = name,
        sku = sku,
        barcode = "8901234567890",
        imageUri = "",
        categoryName = "Grains",
        brandName = "IndiaGate",
        supplierId = "",
        description = "",
        purchasePrice = purchasePrice,
        sellingPrice = sellingPrice,
        wholesalePrice = 480.0,
        mrp = 550.0,
        taxRatePercent = 5.0,
        hsnCode = "1006",
        unit = "PCS",
        minStock = minStock,
        maxStock = 100.0,
        openingStock = openingStock,
        batchNumber = "B1",
        expiryDateMs = System.currentTimeMillis() + 15 * 86_400_000L,
        serialNumber = "",
        variantSummary = ""
    )

    @Test
    fun productCrudOpeningStockAndPriceHistoryAreTracked() = runTest {
        val created = repo.saveProduct(orgId, branchId, owner, sampleProduct()).getOrThrow()
        assertEquals(10.0, created.stockQty, 0.001)
        assertEquals(10.0, db.stockMovementDao().sumMovementsForProduct(created.id), 0.001)

        // Update selling price -> price history row created
        val updated = repo.saveProduct(
            orgId,
            branchId,
            owner,
            sampleProduct(existingId = created.id, sellingPrice = 540.0)
        ).getOrThrow()
        assertEquals(540.0, updated.sellingPrice, 0.001)

        val history = db.productDao().observePriceHistory(created.id).first()
        assertEquals(1, history.size)
        assertEquals(520.0, history.first().oldSellingPrice, 0.001)
        assertEquals(540.0, history.first().newSellingPrice, 0.001)

        // Expiring query picks up 15-day expiry
        val expiring = repo.observeExpiringProducts(orgId, 30).first()
        assertEquals(1, expiring.size)
    }

    @Test
    fun stockAdjustmentsPreserveAppendOnlySumInvariantAndClampAtZero() = runTest {
        val p = repo.saveProduct(orgId, branchId, owner, sampleProduct(openingStock = 10.0)).getOrThrow()

        val afterIn = repo.adjustStock(orgId, branchId, owner, p.id, "ADJUSTMENT_IN", 5.0, "Restock").getOrThrow()
        assertEquals(15.0, afterIn, 0.001)

        val afterDmg = repo.adjustStock(orgId, branchId, owner, p.id, "DAMAGE", -4.0, "Torn bag").getOrThrow()
        assertEquals(11.0, afterDmg, 0.001)

        // Trying to deduct more than current balance clamps safely to 0 and records exact delta (-11)
        val afterExp = repo.adjustStock(orgId, branchId, owner, p.id, "EXPIRED", -20.0, "Expired batch").getOrThrow()
        assertEquals(0.0, afterExp, 0.001)

        val latest = db.productDao().getById(p.id)
        assertNotNull(latest)
        assertEquals(0.0, latest!!.stockQty, 0.001)
        assertEquals(latest.stockQty, db.stockMovementDao().sumMovementsForProduct(p.id), 0.001)

        // Further deduction from 0 fails cleanly
        val failAtZero = repo.adjustStock(orgId, branchId, owner, p.id, "DAMAGE", -1.0, "None left")
        assertTrue(failAtZero.isFailure)
    }

    @Test
    fun poGrnAndSupplierLedgerReconcileAtomically() = runTest {
        val product = repo.saveProduct(orgId, branchId, owner, sampleProduct(openingStock = 2.0, purchasePrice = 100.0)).getOrThrow()
        val supplier = repo.saveSupplier(
            orgId,
            branchId,
            owner,
            SupplierInput(
                name = "Agro Wholesale",
                contactPerson = "Suresh",
                phone = "9876543210",
                email = "",
                address = "",
                gstin = "24AAAAA0000A1Z5",
                category = "Grains",
                creditTermsDays = 15,
                openingBalance = 500.0
            )
        ).getOrThrow()

        assertEquals(500.0, db.supplierDao().getSupplierBalance(orgId, supplier.id), 0.001)

        val po = repo.createPurchaseOrder(
            orgId = orgId,
            branchId = branchId,
            branchCode = "BR01",
            actor = owner,
            supplier = supplier,
            lines = listOf(PoLineDraft(product.id, product.name, orderedQty = 8.0, unitCost = 100.0)),
            notes = "Urgent restock"
        ).getOrThrow()
        assertEquals("ORDERED", po.status)
        assertEquals(800.0, po.totalAmount, 0.001)

        // Receive GRN -> stock increases 2 -> 10, supplier payable increases 500 -> 1300
        assertTrue(repo.receivePurchaseOrder(orgId, branchId, owner, po.id).isSuccess)
        val afterProduct = db.productDao().getById(product.id)!!
        assertEquals(10.0, afterProduct.stockQty, 0.001)
        assertEquals(10.0, db.stockMovementDao().sumMovementsForProduct(product.id), 0.001)
        assertEquals(1300.0, db.supplierDao().getSupplierBalance(orgId, supplier.id), 0.001)

        // Receiving twice is blocked
        assertTrue(repo.receivePurchaseOrder(orgId, branchId, owner, po.id).isFailure)

        // Partial payment reduces balance accurately: 1300 - 400 = 900
        assertTrue(repo.recordSupplierPayment(orgId, branchId, owner, supplier, 400.0, "UPI", "UTR123").isSuccess)
        assertEquals(900.0, db.supplierDao().getSupplierBalance(orgId, supplier.id), 0.001)
        assertEquals(900.0, repo.observeTotalPayables(orgId).first(), 0.001)
    }

    @Test
    fun cashierIsBlockedFromCatalogStockAndPoMutations() = runTest {
        assertTrue(repo.saveProduct(orgId, branchId, cashier, sampleProduct()).isFailure)
        val product = repo.saveProduct(orgId, branchId, owner, sampleProduct()).getOrThrow()
        assertTrue(repo.adjustStock(orgId, branchId, cashier, product.id, "DAMAGE", -1.0, "Test").isFailure)
        assertTrue(repo.archiveProduct(orgId, branchId, cashier, product).isFailure)
        assertTrue(
            repo.saveSupplier(
                orgId, branchId, cashier,
                SupplierInput(name = "Blocked Vendor", contactPerson = "", phone = "", email = "", address = "", gstin = "", category = "General", creditTermsDays = 0, openingBalance = 0.0)
            ).isFailure
        )
    }

    @Test
    fun csvExportAndImportRoundTripsQuotedNamesAndSkipsDuplicates() = runTest {
        repo.saveProduct(orgId, branchId, owner, sampleProduct(name = "Tea, Premium Leaf", sku = "TEA01", openingStock = 12.0)).getOrThrow()
        val csv = repo.exportProductsCsv(orgId)
        assertTrue(csv.contains("\"Tea, Premium Leaf\""))

        // Re-importing same CSV skips duplicate SKU
        val dupCount = repo.importProductsCsv(orgId, branchId, owner, csv).getOrThrow()
        assertEquals(0, dupCount)

        // Importing new SKU succeeds with opening stock movement
        val newCsv = """
            name,sku,barcode,category,brand,purchasePrice,sellingPrice,mrp,taxRate,hsn,unit,minStock,stockQty
            "Sugar, Refined 1kg",SUG1KG,890999999,Grocery,SweetCo,42.0,50.0,55.0,5.0,1701,KG,5.0,25.0
        """.trimIndent()
        val imported = repo.importProductsCsv(orgId, branchId, owner, newCsv).getOrThrow()
        assertEquals(1, imported)

        val sugar = repo.findByBarcodeOrSku(orgId, "SUG1KG")
        assertNotNull(sugar)
        assertEquals("Sugar, Refined 1kg", sugar!!.name)
        assertEquals(25.0, sugar.stockQty, 0.001)
        assertEquals(25.0, db.stockMovementDao().sumMovementsForProduct(sugar.id), 0.001)
    }
}
