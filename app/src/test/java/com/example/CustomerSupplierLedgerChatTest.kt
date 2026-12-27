package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.CartLine
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.InventoryRepository
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PoLineDraft
import com.example.core.data.PosRepository
import com.example.core.data.ProductInput
import com.example.core.data.SupplierInput
import com.example.core.database.BranchEntity
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SupplierEntity
import com.example.core.database.SupplierLedgerEntity
import com.example.core.datastore.ThemePalette
import com.example.ui.screens.CustomerProfileLedgerDialog
import com.example.ui.screens.SupplierLedgerDialog
import com.example.ui.theme.RetailCoreTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomerSupplierLedgerChatTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun posCreditSale_attachesBillMetadataToCreditLedger_andLoadsFullSaleDetail() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val invRepo = InventoryRepository(db)
            val custRepo = CustomerRepository(db)
            val posRepo = PosRepository(db)
            val orgId = "org_bill_att"
            val brId = "br_bill_att"
            val ownerEntity = seedOrgBranchActor(db, orgId, brId)
            val owner = EmployeeEntityProxy(ownerEntity.id, ownerEntity.displayName, ownerEntity.role)

            val product = invRepo.saveProduct(
                orgId, brId, ownerEntity,
                ProductInput(
                    existingId = null, name = "Organic Tea 250g", sku = "TEA-250", barcode = "",
                    imageUri = "", categoryName = "Beverages", brandName = "", supplierId = "",
                    description = "", purchasePrice = 120.0, sellingPrice = 200.0, wholesalePrice = 180.0,
                    mrp = 220.0, taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 2.0,
                    maxStock = 50.0, openingStock = 10.0, batchNumber = "", expiryDateMs = 0L,
                    serialNumber = "", variantSummary = ""
                )
            ).getOrThrow()

            val customer = custRepo.saveCustomer(
                orgId, brId, owner,
                CustomerInput(name = "Rohan Mehta", phone = "9876543210", creditLimit = 1000.0)
            ).getOrThrow()

            val saleResult = posRepo.completeSale(
                orgId = orgId,
                branchId = brId,
                branchCode = "BR01",
                actor = owner,
                cartLines = listOf(
                    CartLine(
                        productId = product.id, productName = product.name, sku = product.sku,
                        unit = product.unit, qty = 2.0, unitCost = 120.0, unitPrice = 200.0, taxRatePercent = 0.0
                    )
                ),
                customerId = customer.id,
                customerName = customer.name,
                payments = listOf(
                    PaymentTenderInput("CASH", 100.0),
                    PaymentTenderInput("CREDIT", 300.0)
                )
            ).getOrThrow()

            val ledger = custRepo.getCustomerLedgerAsc(orgId, customer.id)
            assertEquals(1, ledger.size)
            val entry = ledger.single()
            assertEquals(saleResult.detail.sale.id, entry.billSaleId)
            assertEquals(saleResult.detail.sale.invoiceNo, entry.billInvoiceNo)
            assertEquals("POS Bill ${saleResult.detail.sale.invoiceNo}", entry.attachmentLabel)
            assertEquals(300.0, entry.debit, 0.001)

            val loaded = custRepo.loadSaleDetailForLedger(orgId, entry.billSaleId, entry.refId)
            assertNotNull(loaded)
            assertEquals(saleResult.detail.sale.invoiceNo, loaded!!.sale.invoiceNo)
            assertEquals(1, loaded.items.size)
            assertEquals("Organic Tea 250g", loaded.items.single().productName)

            // Fallback lookup via refId (legacy entries with blank billSaleId)
            val legacyLoaded = custRepo.loadSaleDetailForLedger(orgId, "", entry.billInvoiceNo)
            assertNotNull(legacyLoaded)
            assertEquals(saleResult.detail.sale.id, legacyLoaded!!.sale.id)
        } finally {
            db.close()
        }
    }

    @Test
    fun customerManualDebitAndCredit_storeCustomTimestampAndAttachment_sortedChronologically() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val custRepo = CustomerRepository(db)
            val orgId = "org_cust_man"
            val brId = "br_cust_man"
            val ownerEntity = seedOrgBranchActor(db, orgId, brId)
            val owner = EmployeeEntityProxy(ownerEntity.id, ownerEntity.displayName, ownerEntity.role)

            val customer = custRepo.saveCustomer(
                orgId, brId, owner,
                CustomerInput(name = "Anita Verma", phone = "9123456789", creditLimit = 5000.0)
            ).getOrThrow()

            val tEarly = 1_700_000_000_000L
            val tLate = 1_700_086_400_000L

            // Record newer payment first, older debit second to verify sorting
            custRepo.recordPayment(
                orgId = orgId,
                branchId = brId,
                actor = owner,
                customerId = customer.id,
                amount = 250.0,
                paymentMode = "UPI",
                note = "Part payment",
                createdAtMs = tLate,
                attachmentPath = "/private/pay_slip.jpg",
                attachmentLabel = "UPI Screenshot"
            ).getOrThrow()

            custRepo.recordCreditSale(
                orgId = orgId,
                branchId = brId,
                actor = owner,
                customerId = customer.id,
                amount = 600.0,
                invoiceRef = "M-101",
                note = "Manual credit slip",
                createdAtMs = tEarly,
                attachmentPath = "/private/slip.jpg",
                attachmentLabel = "Handwritten bill"
            ).getOrThrow()

            val sorted = custRepo.getCustomerLedgerAsc(orgId, customer.id)
            assertEquals(2, sorted.size)
            assertEquals(tEarly, sorted[0].createdAtMs)
            assertEquals("/private/slip.jpg", sorted[0].attachmentPath)
            assertEquals("Handwritten bill", sorted[0].attachmentLabel)
            assertEquals(tLate, sorted[1].createdAtMs)
            assertEquals("/private/pay_slip.jpg", sorted[1].attachmentPath)
            assertEquals("UPI Screenshot", sorted[1].attachmentLabel)

            assertEquals(350.0, custRepo.getCustomerBalance(orgId, customer.id), 0.001)
        } finally {
            db.close()
        }
    }

    @Test
    fun supplierManualDebitPaymentAndPoBill_reconcileBalanceAndLoadPoItems() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val invRepo = InventoryRepository(db)
            val orgId = "org_sup_chat"
            val brId = "br_sup_chat"
            val ownerEntity = seedOrgBranchActor(db, orgId, brId)

            val product = invRepo.saveProduct(
                orgId, brId, ownerEntity,
                ProductInput(
                    existingId = null, name = "Basmati Rice 5kg", sku = "RICE-5", barcode = "",
                    imageUri = "", categoryName = "Staples", brandName = "", supplierId = "",
                    description = "", purchasePrice = 400.0, sellingPrice = 500.0, wholesalePrice = 470.0,
                    mrp = 520.0, taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 2.0,
                    maxStock = 50.0, openingStock = 5.0, batchNumber = "", expiryDateMs = 0L,
                    serialNumber = "", variantSummary = ""
                )
            ).getOrThrow()

            val supplier = invRepo.saveSupplier(
                orgId, brId, ownerEntity,
                SupplierInput(
                    name = "Metro Distributors",
                    contactPerson = "Suresh",
                    phone = "9988776655",
                    email = "",
                    address = "",
                    gstin = "",
                    category = "Staples",
                    creditTermsDays = 30,
                    openingBalance = 0.0
                )
            ).getOrThrow()

            val po = invRepo.createPurchaseOrder(
                orgId = orgId,
                branchId = brId,
                branchCode = "BR01",
                actor = ownerEntity,
                supplier = supplier,
                lines = listOf(PoLineDraft(product.id, product.name, orderedQty = 4.0, unitCost = 400.0)),
                notes = "Weekly restock"
            ).getOrThrow()
            invRepo.receivePurchaseOrder(orgId, brId, ownerEntity, po.id).getOrThrow()

            invRepo.recordSupplierDebit(
                orgId = orgId,
                branchId = brId,
                actor = ownerEntity,
                supplier = supplier,
                amount = 250.0,
                entryType = "MANUAL_BILL",
                refNo = "FR-22",
                note = "Freight charges",
                attachmentPath = "/private/freight.jpg",
                attachmentLabel = "Freight receipt"
            ).getOrThrow()

            invRepo.recordSupplierPayment(
                orgId = orgId,
                branchId = brId,
                actor = ownerEntity,
                supplier = supplier,
                amount = 1000.0,
                paymentMode = "BANK",
                note = "NEFT part payment",
                attachmentPath = "/private/neft.jpg",
                attachmentLabel = "Bank receipt",
                refNo = "UTR-9001"
            ).getOrThrow()

            // Payable = 1600 (PO) + 250 (debit) - 1000 (payment) = 850
            val balance = db.supplierDao().getSupplierBalance(orgId, supplier.id)
            assertEquals(850.0, balance, 0.001)

            val loadedPo = invRepo.loadPoDetailForLedger(orgId, po.poNumber)
            assertNotNull(loadedPo)
            assertEquals(po.poNumber, loadedPo!!.first.poNumber)
            assertEquals(1, loadedPo.second.size)
            assertEquals("Basmati Rice 5kg", loadedPo.second.single().productName)

            val ledgerRows = db.supplierDao().observeLedger(orgId, supplier.id).first()
            assertTrue(ledgerRows.any { it.attachmentLabel == "PO Bill ${po.poNumber}" })
            assertTrue(ledgerRows.any { it.attachmentPath == "/private/freight.jpg" })
            assertTrue(ledgerRows.any { it.attachmentPath == "/private/neft.jpg" })
        } finally {
            db.close()
        }
    }

    @Test
    fun customerProfileLedgerDialog_showsDateChipsBubblesAttachedBillAndActionButtons() {
        val now = System.currentTimeMillis()
        val yesterday = now - 86_400_000L
        var openedBillEntry: CreditLedgerEntity? = null
        var debitClicked = false
        var creditClicked = false

        val customer = CustomerEntity(
            id = "cus_1", orgId = "org_1", customerCode = "CUST-0001", name = "Priya Sharma",
            phone = "9800001111", email = "", address = "", gstin = "", dobText = "",
            segment = "VIP", creditLimit = 5000.0, defaultDiscountPercent = 0.0, defaultDueDays = 15,
            reminderConsent = true, notes = "", createdAtMs = yesterday, updatedAtMs = now
        )
        val entries = listOf(
            CreditLedgerEntity(
                id = "cl_1", idempotencyKey = "k1", orgId = "org_1", branchId = "br_1",
                customerId = "cus_1", customerName = "Priya Sharma", entryType = "SALE_CREDIT",
                refId = "INV-101", debit = 450.0, credit = 0.0, paymentMode = "CREDIT",
                dueDateMs = now + 86_400_000L, note = "POS sale",
                billSaleId = "sale_101", billInvoiceNo = "INV-101",
                attachmentLabel = "POS Bill INV-101",
                employeeId = "e1", employeeName = "Owner", createdAtMs = yesterday
            ),
            CreditLedgerEntity(
                id = "cl_2", idempotencyKey = "k2", orgId = "org_1", branchId = "br_1",
                customerId = "cus_1", customerName = "Priya Sharma", entryType = "PAYMENT",
                refId = "PAY-1", debit = 0.0, credit = 200.0, paymentMode = "UPI",
                dueDateMs = 0L, note = "Received UPI",
                employeeId = "e1", employeeName = "Owner", createdAtMs = now
            )
        )

        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                CustomerProfileLedgerDialog(
                    customer = customer,
                    currencySymbol = "₹",
                    canOverride = true,
                    ledgerFlow = flowOf(entries),
                    onCreditSaleClick = { debitClicked = true },
                    onPaymentClick = { creditClicked = true },
                    onAdjustClick = {},
                    onEditClick = {},
                    onArchiveClick = {},
                    onExportPdfClick = {},
                    onShareReminderClick = {},
                    onReverseEntry = { _, _ -> },
                    onOpenAttachedBill = { openedBillEntry = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("customer_chat_ledger_screen").assertIsDisplayed()
        // Chat auto-scrolls to newest entry ("Today"); scroll up to inspect "Yesterday" and its attached POS bill
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_chat_ledger_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Yesterday").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_chat_ledger_list").performScrollToIndex(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ledger_bill_attachment_pos_bill_inv-101").assertIsDisplayed().performClick()
        assertEquals("sale_101", openedBillEntry?.billSaleId)

        composeRule.onNodeWithTag("customer_chat_add_debit_button").performClick()
        composeRule.onNodeWithTag("customer_chat_add_credit_button").performClick()
        assertTrue(debitClicked)
        assertTrue(creditClicked)
    }

    @Test
    fun supplierLedgerDialog_showsPoAttachmentAndTriggersOpenAndEntryActions() {
        val now = System.currentTimeMillis()
        var openedPoRef: String? = null
        var addDebitClicked = false
        var addCreditClicked = false

        val supplier = SupplierEntity(
            id = "sup_1", orgId = "org_1", name = "Fresh Farms", contactPerson = "Kiran",
            phone = "9700002222", email = "", address = "", gstin = "", category = "Produce",
            creditTermsDays = 15, createdAtMs = now, updatedAtMs = now
        )
        val entries = listOf(
            SupplierLedgerEntity(
                id = "sl_1", idempotencyKey = "sk1", orgId = "org_1", branchId = "br_1",
                supplierId = "sup_1", entryType = "PURCHASE_INVOICE", refId = "PO-BR01-0001",
                debit = 1200.0, credit = 0.0, paymentMode = "CREDIT", note = "Received PO",
                attachmentLabel = "PO Bill PO-BR01-0001", employeeName = "Owner", createdAtMs = now
            )
        )

        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                SupplierLedgerDialog(
                    supplier = supplier,
                    currencySymbol = "₹",
                    canEdit = true,
                    ledgerFlow = flowOf(entries),
                    onAddDebitClick = { addDebitClicked = true },
                    onAddCreditClick = { addCreditClicked = true },
                    onOpenPoBill = { openedPoRef = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("supplier_chat_ledger_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger_bill_attachment_po_bill_po-br01-0001").assertIsDisplayed().performClick()
        assertEquals("PO-BR01-0001", openedPoRef)

        composeRule.onNodeWithTag("supplier_chat_add_debit_button").performClick()
        composeRule.onNodeWithTag("supplier_chat_add_credit_button").performClick()
        assertTrue(addDebitClicked)
        assertTrue(addCreditClicked)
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
                businessName = "Ledger Test Store",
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
