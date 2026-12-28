package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.automation.CreditSmsAttempt
import com.example.core.automation.CreditSmsDispatcher
import com.example.core.automation.RestockLine
import com.example.core.automation.RestockMessageFormatter
import com.example.core.config.AutomationSettings
import com.example.core.config.DockFunctionId
import com.example.core.config.SavedFilterPreset
import com.example.core.data.AgeingBuckets
import com.example.core.data.AnalyticsSnapshot
import com.example.core.data.LOCAL_ONLY_OWNER_UID
import com.example.core.data.ReportPeriod
import com.example.core.data.SaleDetail
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.ExpenseCategoryTotal
import com.example.core.database.OrganisationEntity
import com.example.core.database.PaymentSplitSummary
import com.example.core.database.PeriodSalesMetrics
import com.example.core.database.ProductEntity
import com.example.core.database.SaleEntity
import com.example.core.database.SaleItemEntity
import com.example.core.database.SalePaymentEntity
import com.example.core.database.SupplierEntity
import com.example.core.database.TopProductStat
import com.example.core.hardware.BluetoothThermalPrinterHelper
import com.example.core.hardware.CustomerStatementPdfGenerator
import com.example.core.hardware.InvoicePdfGenerator
import com.example.core.hardware.ReportPdfGenerator
import com.example.core.util.NexusFormatters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.ByteArrayOutputStream
import java.io.OutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4ValidationReliabilityTest {

    private val ctx: Context by lazy { ApplicationProvider.getApplicationContext() }

    private val org = OrganisationEntity(
        id = "org_p4",
        ownerUid = LOCAL_ONLY_OWNER_UID,
        businessName = "Phase4 Store",
        businessType = "GENERAL_RETAIL",
        currencyCode = "INR",
        taxScheme = "GST",
        defaultLanguage = "en",
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    private val customer = CustomerEntity(
        id = "cust_p4",
        orgId = org.id,
        customerCode = "C001",
        name = "Asha",
        phone = "9876543210",
        autoCreditSmsEnabled = true,
        status = "ACTIVE",
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    @Test
    fun creditSmsDispatcher_skipsNonFiniteAmounts() = runTest {
        val settings = AutomationSettings(autoCreditSmsEnabled = true, upiVpa = "shop@upi")
        val attempt = CreditSmsDispatcher.maybeDispatchAfterCreditPurchase(
            context = ctx,
            org = org,
            customer = customer,
            settings = settings,
            invoiceNo = "INV-1",
            billTotal = Double.NaN,
            creditAmount = 500.0,
            newTotalBalance = 500.0,
            onLogReminder = { _, _, _, _, _, _, _ -> "rem_1" },
            onUpdateStatus = { _, _, _ -> },
            onShowMessage = {}
        )
        assertTrue(attempt is CreditSmsAttempt.Skipped)
    }

    @Test
    fun restockFormatter_handlesNonFiniteNumbersSafely() {
        val badProduct = ProductEntity(
            id = "p_bad", orgId = org.id, sku = "SKU-B", barcode = "SKU-B", name = "Flour",
            categoryName = "Grocery", brandName = "", purchasePrice = Double.NaN, sellingPrice = 50.0,
            wholesalePrice = 45.0, mrp = 55.0, taxRatePercent = 0.0, hsnCode = "", unit = "KG",
            stockQty = Double.NaN, minStock = Double.POSITIVE_INFINITY, maxStock = 20.0,
            status = "ACTIVE", createdAtMs = 1L, updatedAtMs = 1L
        )
        val sup = SupplierEntity(
            id = "sup_1", orgId = org.id, name = "Mill Co", phone = "9999988888",
            createdAtMs = 1L, updatedAtMs = 1L
        )
        assertTrue(RestockMessageFormatter.suggestQty(badProduct).isFinite())
        val groups = RestockMessageFormatter.buildLowStockGroups(listOf(badProduct), listOf(sup))
        assertEquals(1, groups.size)
        val line = RestockLine(badProduct, Double.NaN)
        assertEquals(0.0, line.estimatedCost, 0.0)
        val msg = RestockMessageFormatter.formatMessage(
            shopName = "Shop",
            supplierName = "Mill Co",
            lines = listOf(line, RestockLine(badProduct, 4.0)),
            currencySymbol = "₹",
            includeEstimatedCost = true,
            nowMs = 1_700_000_000_000L
        )
        assertFalse(msg.contains("NaN"))
        assertTrue(msg.contains("4 KG"))
    }

    @Test
    fun dockConfigAndSavedFilterPresets_normalizeInputs() {
        val initial = listOf("home", "pos", "stock", "customers")
        assertEquals(
            listOf("pos", "home", "stock", "customers"),
            DockFunctionId.move(initial, " POS ", -1)
        )
        assertEquals(
            listOf("home", "stock", "customers"),
            DockFunctionId.unpin(initial, "POS")
        )

        val decoded = SavedFilterPreset.decodeList(
            """[{"id":"  f1  ","scope":"STOCK","name":"Low","filterKey":"   "}]"""
        )
        assertEquals(1, decoded.size)
        assertEquals("f1", decoded[0].id)
        assertEquals("ALL", decoded[0].filterKey)
    }

    @Test
    fun nexusFormatters_doesNotSaturateHugeDoublesToLongMax() {
        val huge = 1e25
        assertNotEquals(Long.MAX_VALUE.toString(), NexusFormatters.formatQty(huge))
        assertNotEquals(Long.MAX_VALUE.toString(), NexusFormatters.formatQty1(huge))
        assertEquals("2", NexusFormatters.formatQty(2.0))
        assertEquals("1.50", NexusFormatters.formatQty(1.5))
        assertEquals("1.5", NexusFormatters.formatQty1(1.5))
    }

    @Test
    @Config(sdk = [36], shadows = [FakePdfDocumentShadow::class])
    fun pdfGenerators_handleNonFiniteValuesAndLongMultiPageContent() {
        FakePdfDocumentShadow.reset()
        val entries = (1..50).map { i ->
            CreditLedgerEntity(
                id = "cl_$i", idempotencyKey = "k_$i", orgId = org.id, branchId = "br_1",
                customerId = customer.id, customerName = customer.name, entryType = "SALE_CREDIT",
                debit = if (i == 1) Double.NaN else 100.0, credit = 0.0,
                employeeId = "e1", employeeName = "Owner", createdAtMs = 1_700_000_000_000L + i * 1000L
            )
        }
        val stmtOut = ByteArrayOutputStream()
        CustomerStatementPdfGenerator.writeStatementPdf(
            outputStream = stmtOut,
            org = org,
            customer = customer,
            entriesAsc = entries,
            ageing = AgeingBuckets(100.0, 0.0, 0.0, 0.0),
            currencySymbol = "₹"
        )
        assertTrue(stmtOut.size() > 0)
        assertTrue(FakePdfDocumentShadow.lastPagesStarted >= 2)
        assertTrue(FakePdfDocumentShadow.lastClosed)
        assertFalse(FakePdfDocumentShadow.drawnText.any { it.contains("NaN") || it.contains("Infinity") })

        FakePdfDocumentShadow.reset()

        val snap = AnalyticsSnapshot(
            period = ReportPeriod.MONTH,
            metrics = PeriodSalesMetrics(billCount = 5, grossSales = 5000.0, taxTotal = 250.0, discountTotal = 100.0, costTotal = 3000.0),
            totalExpenses = 500.0,
            expenseCategories = (1..30).map { ExpenseCategoryTotal("EXP_$it", 50.0) },
            paymentSplits = (1..45).map { PaymentSplitSummary("MODE_$it", 100.0) },
            topProducts = (1..12).map { TopProductStat("p_$it", "Product $it", 2.0, 200.0) },
            trend = emptyList()
        )
        val reportOut = ByteArrayOutputStream()
        ReportPdfGenerator.writeReportPdf(reportOut, org, snap, "₹")
        assertTrue(reportOut.size() > 0)
        assertTrue(FakePdfDocumentShadow.lastClosed)
        assertTrue(FakePdfDocumentShadow.drawnText.any { it.contains("...and ") })

        FakePdfDocumentShadow.reset()
        val sale = SaleEntity(
            id = "s_1", orgId = org.id, branchId = "br_1", invoiceNo = "INV-LONG-1",
            subtotal = 3500.0, discountTotal = 0.0, taxTotal = 175.0, grandTotal = 3675.0,
            cashierId = "e1", cashierName = "Owner", createdAtMs = 1_700_000_000_000L, updatedAtMs = 1_700_000_000_000L
        )
        val items = (1..38).map { i ->
            SaleItemEntity(
                id = "si_$i", saleId = sale.id, productId = "p_$i", productName = "Item $i",
                sku = "SKU-$i", unit = "PCS", qty = 1.0, unitPriceSnapshot = 100.0,
                unitCostSnapshot = 60.0, discountAmount = 0.0, taxRatePercent = 5.0,
                taxAmount = 5.0, lineTotal = 105.0
            )
        }
        val invOut = ByteArrayOutputStream()
        InvoicePdfGenerator.writeInvoicePdf(
            invOut,
            org,
            SaleDetail(
                sale,
                items,
                listOf(
                    SalePaymentEntity(
                        id = "sp_1",
                        saleId = sale.id,
                        orgId = org.id,
                        branchId = "br_1",
                        method = "CASH",
                        amount = 3675.0,
                        createdAtMs = 1L
                    )
                )
            ),
            "₹"
        )
        assertTrue(invOut.size() > 0)
        assertTrue(FakePdfDocumentShadow.lastPagesStarted >= 2)
        assertTrue(FakePdfDocumentShadow.lastClosed)
    }

    @Test
    fun bluetoothPrintRaw_rejectsBlankAddress() = runTest {
        val result = BluetoothThermalPrinterHelper.printRaw(ctx, "   ", byteArrayOf(0x1B, 0x40))
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }
}

@Implements(PdfDocument::class)
class FakePdfDocumentShadow {
    private var pagesStarted = 0
    private var closed = false

    @Implementation
    protected fun __constructor__() {
        pagesStarted = 0
        closed = false
    }

    @Implementation
    protected fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        check(!closed) { "document is closed!" }
        pagesStarted++
        lastPagesStarted = pagesStarted
        val recordingCanvas = object : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) {
            override fun drawText(text: String, x: Float, y: Float, paint: android.graphics.Paint) {
                drawnText.add(text)
            }
        }
        val ctor = PdfDocument.Page::class.java.getDeclaredConstructor(Canvas::class.java, PdfDocument.PageInfo::class.java)
        ctor.isAccessible = true
        return ctor.newInstance(recordingCanvas, pageInfo)
    }

    @Implementation
    protected fun finishPage(page: PdfDocument.Page) {
        check(!closed) { "document is closed!" }
    }

    @Implementation
    protected fun writeTo(out: OutputStream) {
        check(!closed) { "document is closed!" }
        out.write("%PDF-1.4\n%%EOF\n".toByteArray())
    }

    @Implementation
    protected fun close() {
        closed = true
        lastClosed = true
    }

    companion object {
        var lastPagesStarted: Int = 0
        var lastClosed: Boolean = false
        val drawnText: MutableList<String> = mutableListOf()

        fun reset() {
            lastPagesStarted = 0
            lastClosed = false
            drawnText.clear()
        }
    }
}
