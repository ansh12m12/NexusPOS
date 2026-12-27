package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.automation.MessageDispatcher
import com.example.core.automation.OverdueChargeCalculator
import com.example.core.automation.RestockMessageFormatter
import com.example.core.automation.UpiLinkBuilder
import com.example.core.config.AutomationSettings
import com.example.core.config.OverdueChargeMode
import com.example.core.config.ReminderTone
import com.example.core.data.CustomerRepository
import com.example.core.data.EmployeeEntityProxy
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SupplierEntity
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
class Phase1AutomationTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var repo: CustomerRepository
    private val owner = EmployeeEntityProxy(id = "emp_1", displayName = "Owner", role = "OWNER")
    private val dayMs = 86_400_000L

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = CustomerRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun upiLinkBuilderFormatsAndValidatesProperly() {
        assertFalse(UpiLinkBuilder.isValidVpa("invalid-vpa"))
        assertFalse(UpiLinkBuilder.isValidVpa("bad @upi"))
        assertFalse(UpiLinkBuilder.isValidVpa("a@b"))
        assertTrue(UpiLinkBuilder.isValidVpa("sharma.mart@okaxis"))

        val uri = UpiLinkBuilder.buildPayUri(
            vpa = "sharma.mart@okaxis",
            payeeName = "Sharma Fresh Mart",
            amount = 1250.5,
            currencyCode = "INR",
            note = "Khata CUST-0001"
        )
        assertTrue(uri.startsWith("upi://pay?pa=sharma.mart@okaxis"))
        assertFalse(uri.contains("%40"))
        assertTrue(uri.contains("&pn=Sharma%20Fresh%20Mart"))
        assertTrue(uri.contains("&am=1250.50"))
        assertTrue(uri.contains("&cu=INR"))
        assertTrue(uri.contains("&tn=Khata%20CUST-0001"))

        val intent = UpiLinkBuilder.buildPaymentIntent(uri)
        assertEquals(android.content.Intent.ACTION_VIEW, intent.action)
        assertEquals("upi", intent.data?.scheme)
        assertEquals("pay", intent.data?.host)
        assertEquals("sharma.mart@okaxis", intent.data?.getQueryParameter("pa"))

        assertEquals("", UpiLinkBuilder.buildPayUri("bad", "Store", 100.0))
        assertEquals("", UpiLinkBuilder.buildPayUri("shop@okaxis", "Store", 0.0))
    }

    @Test
    fun internationalPhoneDigitsNormalizedForWhatsApp() {
        assertEquals("919876543210", MessageDispatcher.formatInternationalDigits("9876543210", "91"))
        assertEquals("919876543210", MessageDispatcher.formatInternationalDigits("+91 98765-43210", "91"))
        assertEquals("919876543210", MessageDispatcher.formatInternationalDigits("09876543210", "91"))
        assertEquals("14155550199", MessageDispatcher.formatInternationalDigits("+1 (415) 555-0199", "91"))
    }

    @Test
    fun automationSettingsRoundTripAndTemplateRendering() {
        val orig = AutomationSettings(
            upiVpa = "nexus@okicici",
            upiPayeeName = "Nexus Store",
            overdueEnabled = true,
            overdueMode = OverdueChargeMode.BOTH,
            overdueFlatFee = 75.0,
            overduePercentRate = 2.5,
            overdueGraceDays = 5,
            overdueCycleDays = 30,
            overdueMaxCap = 400.0,
            reminderCooldownHours = 12
        )
        val restored = AutomationSettings.fromSettings(orig.toSettingEntries("org_1"))
        assertEquals(orig.upiVpa, restored.upiVpa)
        assertEquals(orig.overdueEnabled, restored.overdueEnabled)
        assertEquals(orig.overdueMode, restored.overdueMode)
        assertEquals(orig.overdueFlatFee, restored.overdueFlatFee, 0.001)
        assertEquals(orig.overduePercentRate, restored.overduePercentRate, 0.001)
        assertEquals(orig.overdueGraceDays, restored.overdueGraceDays)
        assertEquals(orig.overdueMaxCap, restored.overdueMaxCap, 0.001)
        assertEquals(orig.reminderCooldownHours, restored.reminderCooldownHours)

        val msg = restored.renderReminderMessage(
            tone = ReminderTone.POLITE,
            shopName = "Nexus Store",
            customerName = "Rohan",
            currencySymbol = "₹",
            amountDue = 500.0,
            dueDateText = "5d overdue",
            upiLink = "upi://pay?pa=nexus@okicici"
        )
        assertTrue(msg.contains("Rohan"))
        assertTrue(msg.contains("₹500.00"))
        assertTrue(msg.contains("upi://pay?pa=nexus@okicici"))
    }

    @Test
    fun overdueChargeCalculatorHandlesFlatPercentGraceAndCap() {
        val now = 1_700_000_000_000L
        val cust = CustomerEntity(
            id = "c1", orgId = "org_1", customerCode = "CUST-0001", name = "Asha",
            phone = "9876543210", overdueChargeEnabled = true, createdAtMs = now - 30 * dayMs, updatedAtMs = now
        )
        val entries = listOf(
            CreditLedgerEntity(
                id = "e1", idempotencyKey = "k1", orgId = "org_1", branchId = "b1",
                customerId = "c1", customerName = "Asha", entryType = "SALE_CREDIT",
                debit = 10_000.0, credit = 0.0, dueDateMs = now - 10 * dayMs,
                employeeId = "emp_1", employeeName = "Owner", createdAtMs = now - 25 * dayMs
            ),
            CreditLedgerEntity(
                id = "e2", idempotencyKey = "k2", orgId = "org_1", branchId = "b1",
                customerId = "c1", customerName = "Asha", entryType = "PAYMENT",
                debit = 0.0, credit = 2_000.0, dueDateMs = 0L,
                employeeId = "emp_1", employeeName = "Owner", createdAtMs = now - 5 * dayMs
            )
        )

        // Grace = 12 days -> 10d past due is still inside grace window
        val graceSettings = AutomationSettings(overdueEnabled = true, overdueGraceDays = 12, overdueFlatFee = 50.0, overduePercentRate = 2.0)
        val inGrace = OverdueChargeCalculator.previewForCustomer(cust, entries, graceSettings, nowMs = now)
        assertEquals(0.0, inGrace.eligibleOverdueAmount, 0.001)
        assertFalse(inGrace.canPost)

        // Grace = 3 days -> eligible = 8000, flat=50 + 2% of 8000 (160) = 210
        val bothSettings = AutomationSettings(
            overdueEnabled = true, overdueMode = OverdueChargeMode.BOTH,
            overdueFlatFee = 50.0, overduePercentRate = 2.0, overdueGraceDays = 3, overdueMaxCap = 0.0
        )
        val bothPreview = OverdueChargeCalculator.previewForCustomer(cust, entries, bothSettings, nowMs = now)
        assertEquals(8000.0, bothPreview.eligibleOverdueAmount, 0.001)
        assertEquals(50.0, bothPreview.flatComponent, 0.001)
        assertEquals(160.0, bothPreview.percentComponent, 0.001)
        assertEquals(210.0, bothPreview.cappedTotal, 0.001)
        assertTrue(bothPreview.canPost)

        // Cap at 150
        val cappedPreview = OverdueChargeCalculator.previewForCustomer(
            cust, entries, bothSettings.copy(overdueMaxCap = 150.0), nowMs = now
        )
        assertTrue(cappedPreview.wasCapped)
        assertEquals(150.0, cappedPreview.cappedTotal, 0.001)

        // Exempt customer
        val exemptPreview = OverdueChargeCalculator.previewForCustomer(
            cust.copy(overdueChargeEnabled = false), entries, bothSettings, nowMs = now
        )
        assertTrue(exemptPreview.isExemptByCustomerToggle)
        assertFalse(exemptPreview.canPost)
    }

    @Test
    fun batchOverduePostingIsAtomicAndBlocksDuplicateCycle() = runBlocking {
        val now = System.currentTimeMillis()
        val c1 = CustomerEntity(
            id = "c1", orgId = "org_1", customerCode = "CUST-0001", name = "Meera",
            phone = "9876543210", overdueChargeEnabled = true, createdAtMs = now - 30 * dayMs, updatedAtMs = now
        )
        val c2 = CustomerEntity(
            id = "c2", orgId = "org_1", customerCode = "CUST-0002", name = "VIP Raj",
            phone = "9876543211", overdueChargeEnabled = false, createdAtMs = now - 30 * dayMs, updatedAtMs = now
        )
        db.customerDao().insert(c1)
        db.customerDao().insert(c2)
        db.creditLedgerDao().append(
            CreditLedgerEntity(
                id = "l1", idempotencyKey = "sale_1", orgId = "org_1", branchId = "b1",
                customerId = "c1", customerName = "Meera", entryType = "SALE_CREDIT",
                debit = 1000.0, credit = 0.0, dueDateMs = now - 15 * dayMs,
                employeeId = "emp_1", employeeName = "Owner", createdAtMs = now - 30 * dayMs
            )
        )
        val settings = AutomationSettings(overdueEnabled = true, overdueMode = OverdueChargeMode.BOTH, overdueFlatFee = 50.0, overduePercentRate = 5.0, overdueGraceDays = 3)
        val entries = db.creditLedgerDao().getByCustomerAsc("org_1", "c1")
        val p1 = OverdueChargeCalculator.previewForCustomer(c1, entries, settings, nowMs = now)
        val p2 = OverdueChargeCalculator.previewForCustomer(c2, emptyList(), settings, nowMs = now)

        val first = repo.postOverdueChargesBatch("org_1", "b1", owner, listOf(p1, p2), "₹", createdAtMs = now).getOrThrow()
        assertEquals(1, first.postedCount)
        assertEquals(1, first.skippedCount)
        assertEquals(100.0, first.totalCharged, 0.001) // 50 flat + 5% of 1000
        assertEquals(1100.0, repo.getCustomerBalance("org_1", "c1"), 0.001)

        // Second attempt in same cycle must be skipped idempotently!
        val second = repo.postOverdueChargesBatch("org_1", "b1", owner, listOf(p1), "₹", createdAtMs = now).getOrThrow()
        assertEquals(0, second.postedCount)
        assertEquals(1, second.skippedCount)
        assertEquals(1100.0, repo.getCustomerBalance("org_1", "c1"), 0.001)
    }

    @Test
    fun restockMessageFormatterGroupsLowStockBySupplier() {
        val sup1 = SupplierEntity(id = "s1", orgId = "org_1", name = "Metro Wholesale", phone = "9998887776", createdAtMs = 1L, updatedAtMs = 1L)
        val pLow1 = ProductEntity(id = "p1", orgId = "org_1", name = "Sugar 1kg", sku = "SUG-1", supplierId = "s1", stockQty = 2.0, minStock = 10.0, purchasePrice = 42.0, unit = "PKT", createdAtMs = 1L, updatedAtMs = 1L)
        val pLowUnassigned = ProductEntity(id = "p2", orgId = "org_1", name = "Salt 1kg", sku = "SLT-1", supplierId = "", stockQty = 0.0, minStock = 5.0, purchasePrice = 20.0, unit = "PKT", createdAtMs = 1L, updatedAtMs = 1L)
        val pHealthy = ProductEntity(id = "p3", orgId = "org_1", name = "Rice 5kg", sku = "RIC-5", supplierId = "s1", stockQty = 50.0, minStock = 10.0, purchasePrice = 300.0, unit = "BAG", createdAtMs = 1L, updatedAtMs = 1L)

        val groups = RestockMessageFormatter.buildLowStockGroups(listOf(pLow1, pLowUnassigned, pHealthy), listOf(sup1))
        assertEquals(2, groups.size)
        assertEquals("Metro Wholesale", groups[0].displayName)
        assertEquals(18.0, groups[0].lines[0].orderQty, 0.001) // 2*10 - 2
        assertEquals("Unassigned Supplier", groups[1].displayName)
        assertEquals(10.0, groups[1].lines[0].orderQty, 0.001) // 2*5 - 0

        val msg = RestockMessageFormatter.formatMessage(
            shopName = "Sharma Mart",
            supplierName = "Metro Wholesale",
            lines = groups[0].lines,
            currencySymbol = "₹",
            includeEstimatedCost = true,
            deliveryNote = "Morning slot"
        )
        assertTrue(msg.contains("Sugar 1kg (SUG-1) — 18 PKT"))
        assertTrue(msg.contains("Est. Total: ₹756.00"))
        assertTrue(msg.contains("Note: Morning slot"))
    }
}
