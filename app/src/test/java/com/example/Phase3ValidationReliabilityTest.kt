package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.automation.CustomerPhotoStorage
import com.example.core.automation.LedgerAttachmentStorage
import com.example.core.config.AutomationSettings
import com.example.core.config.NegativeStockPolicy
import com.example.core.data.BusinessIntelligenceEngine
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.DiningOrderLine
import com.example.core.data.DomainEventTimelineSubscriber
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.InventoryRepository
import com.example.core.data.LOCAL_ONLY_OWNER_UID
import com.example.core.data.LoyaltyRepository
import com.example.core.data.LoyaltyTierCalculator
import com.example.core.data.PricingRuleInput
import com.example.core.data.PricingRulesRepository
import com.example.core.data.ProductInput
import com.example.core.data.QrVerificationResult
import com.example.core.data.WeightUnitHelper
import com.example.core.database.BranchEntity
import com.example.core.database.BusinessSettingEntity
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.LoyaltyCardEntity
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SaleEntity
import com.example.core.database.SaleLineAnalyticsRow
import com.example.core.datastore.ProductFormDraft
import com.example.core.domain.DomainEvent
import com.example.core.domain.DomainEventBus
import com.example.core.domain.NegativeStockCheckResult
import com.example.core.domain.NegativeStockGuard
import com.example.core.domain.SmartReorderHelper
import com.example.core.domain.StockDemandItem
import com.example.core.domain.ValidationGuards
import com.example.core.security.LoyaltyQrEngine
import com.example.core.security.PinHasher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3ValidationReliabilityTest {

    private lateinit var ctx: Context
    private lateinit var db: RetailCoreDatabase
    private lateinit var custRepo: CustomerRepository
    private lateinit var invRepo: InventoryRepository
    private lateinit var loyaltyRepo: LoyaltyRepository
    private lateinit var pricingRepo: PricingRulesRepository

    private val orgA = "org_p3_a"
    private val orgB = "org_p3_b"
    private val branchA = "br_p3_a"
    private val branchB = "br_p3_b"

    private val ownerA = EmployeeEntity(
        id = "emp_p3_a", orgId = orgA, branchId = branchA, displayName = "Owner A",
        role = "OWNER", pinSalt = "s", pinHash = "h", active = true, createdAtMs = 1L, updatedAtMs = 1L
    )
    private val ownerAProxy = EmployeeEntityProxy(ownerA.id, ownerA.displayName, ownerA.role)

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        custRepo = CustomerRepository(db)
        invRepo = InventoryRepository(db)
        loyaltyRepo = LoyaltyRepository(db)
        pricingRepo = PricingRulesRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun seedOrgs() {
        db.organisationDao().upsert(
            OrganisationEntity(
                id = orgA, ownerUid = LOCAL_ONLY_OWNER_UID, businessName = "Store A",
                businessType = "GENERAL_RETAIL", currencyCode = "INR", taxScheme = "GST",
                defaultLanguage = "en", createdAtMs = 1L, updatedAtMs = 1L
            )
        )
        db.organisationDao().upsert(
            OrganisationEntity(
                id = orgB, ownerUid = LOCAL_ONLY_OWNER_UID, businessName = "Store B",
                businessType = "GENERAL_RETAIL", currencyCode = "INR", taxScheme = "GST",
                defaultLanguage = "en", createdAtMs = 1L, updatedAtMs = 1L
            )
        )
        db.branchDao().upsert(
            BranchEntity(id = branchA, orgId = orgA, branchCode = "A1", name = "Main A", active = true, createdAtMs = 1L, updatedAtMs = 1L)
        )
        db.branchDao().upsert(
            BranchEntity(id = branchB, orgId = orgB, branchCode = "B1", name = "Main B", active = true, createdAtMs = 1L, updatedAtMs = 1L)
        )
        db.employeeDao().upsert(ownerA)
    }

    @Test
    fun runGuarded_rethrowsCancellationException_andWrapsRegularFailure() = runTest {
        var cancelled = false
        try {
            ValidationGuards.runGuarded<Unit> {
                throw CancellationException("job cancelled")
            }
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)

        val failure = ValidationGuards.runGuarded<Int> {
            throw IllegalArgumentException("bad input")
        }
        assertTrue(failure.isFailure)
        assertEquals("bad input", failure.exceptionOrNull()?.message)
    }

    @Test
    fun pinHasher_rejectsEmptySalt_andVerifiesValidPin() {
        var threw = false
        try {
            PinHasher.hashPin("1234", "")
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)

        val salt = PinHasher.generateSaltBase64()
        val hash = PinHasher.hashPin("4321", salt)
        assertTrue(PinHasher.verifyPin("4321", salt, hash))
        assertFalse(PinHasher.verifyPin("9999", salt, hash))
    }

    @Test
    fun loyaltyQrEngine_guardsBlankKeysAndInvalidSize() {
        assertFalse(LoyaltyQrEngine.verifyPayload("", "NPOS1.ABC.0123456789abcdef01234567", "abcd"))
        assertFalse(LoyaltyQrEngine.verifyPayload(orgA, "NPOS1.ABC.0123456789abcdef01234567", ""))
        assertNull(LoyaltyQrEngine.generateQrBitmap("NPOS1.ABC.123", sizePx = 0))

        var threw = false
        try {
            LoyaltyQrEngine.signPayload(orgA, "TOK1", "")
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun internalStorageDelete_blocksSiblingPrefixBypass() {
        val realDir = File(ctx.filesDir, "customer_photos").apply { mkdirs() }
        val siblingDir = File(ctx.filesDir, "customer_photos_evil").apply { mkdirs() }
        val realFile = File(realDir, "legit.jpg").apply { writeText("ok") }
        val siblingFile = File(siblingDir, "keep.jpg").apply { writeText("stay") }

        CustomerPhotoStorage.deleteIfInternal(ctx, siblingFile.absolutePath)
        assertTrue(siblingFile.exists())
        CustomerPhotoStorage.deleteIfInternal(ctx, realFile.absolutePath)
        assertFalse(realFile.exists())

        val ledRealDir = File(ctx.filesDir, "ledger_attachments").apply { mkdirs() }
        val ledSiblingDir = File(ctx.filesDir, "ledger_attachments_evil").apply { mkdirs() }
        val ledReal = File(ledRealDir, "bill.jpg").apply { writeText("ok") }
        val ledSibling = File(ledSiblingDir, "keep.jpg").apply { writeText("stay") }

        LedgerAttachmentStorage.deleteIfInternal(ctx, ledSibling.absolutePath)
        assertTrue(ledSibling.exists())
        LedgerAttachmentStorage.deleteIfInternal(ctx, ledReal.absolutePath)
        assertFalse(ledReal.exists())

        siblingFile.delete()
        siblingDir.delete()
        ledSibling.delete()
        ledSiblingDir.delete()
    }

    @Test
    fun domainHelpers_handleNonFiniteValuesSafely() {
        assertEquals(0.0, WeightUnitHelper.round3(Double.NaN), 0.0)
        assertEquals(0.0, WeightUnitHelper.round3(Double.POSITIVE_INFINITY), 0.0)
        assertEquals(0.0, WeightUnitHelper.qtyFromAmount(Double.NaN, 40.0), 0.0)
        assertEquals(0.0, WeightUnitHelper.qtyFromAmount(100.0, Double.POSITIVE_INFINITY), 0.0)
        assertEquals(0.0, WeightUnitHelper.priceForQty(Double.MAX_VALUE, 10.0), 0.0)
        assertEquals("0", WeightUnitHelper.formatQty(Double.NaN))

        val badProduct = ProductEntity(
            id = "p_nan", orgId = orgA, sku = "SKU-NAN", barcode = "SKU-NAN", name = "Bad",
            categoryName = "Gen", brandName = "", purchasePrice = Double.NaN, sellingPrice = 10.0,
            wholesalePrice = 0.0, mrp = 10.0, taxRatePercent = 0.0, hsnCode = "", unit = "PCS",
            stockQty = Double.NaN, minStock = Double.POSITIVE_INFINITY, maxStock = Double.NaN,
            status = "ACTIVE", createdAtMs = 1L, updatedAtMs = 1L
        )
        assertTrue(SmartReorderHelper.suggestedOrderQty(badProduct).isFinite())
        val poLines = SmartReorderHelper.buildReorderPoLines(listOf(badProduct))
        assertTrue(poLines.all { it.unitCost.isFinite() && it.orderedQty.isFinite() })

        val guardRes = NegativeStockGuard.evaluate(
            NegativeStockPolicy.BLOCK,
            listOf(
                StockDemandItem("p1", "", "Sugar", "KG", availableBaseQty = Double.NaN, requestedBaseQty = 2.0)
            )
        )
        assertTrue(guardRes is NegativeStockCheckResult.Block)

        val delta = BusinessIntelligenceEngine.buildDelta("Rev", Double.NaN, Double.POSITIVE_INFINITY)
        assertEquals(0.0, delta.currentValue, 0.0)
        assertEquals(0.0, delta.previousValue, 0.0)
        assertNull(delta.deltaPercent)

        val peak = BusinessIntelligenceEngine.computePeakHours(
            listOf(
                SaleEntity(
                    id = "s1", orgId = orgA, branchId = branchA, invoiceNo = "INV-1",
                    subtotal = 0.0, discountTotal = 0.0, taxTotal = 0.0, grandTotal = Double.NaN,
                    cashierId = "e1", cashierName = "C", createdAtMs = 1_700_000_000_000L, updatedAtMs = 1_700_000_000_000L
                )
            )
        )
        assertTrue(peak.all { it.revenue.isFinite() })

        val margins = BusinessIntelligenceEngine.computeCategoryMargins(
            listOf(SaleLineAnalyticsRow("s1", "p_nan", "Bad", Double.NaN, 100.0, 50.0, 1L)),
            mapOf("p_nan" to badProduct)
        )
        assertTrue(margins.isEmpty())

        val forecast = BusinessIntelligenceEngine.computeReorderForecast(
            listOf(badProduct),
            listOf(SaleLineAnalyticsRow("s1", "p_nan", "Bad", 10.0, 100.0, 50.0, 1L)),
            targetCoverDays = 0
        )
        assertTrue(forecast.all { it.suggestedOrderQty.isFinite() && it.estimatedCost.isFinite() })

        val dead = BusinessIntelligenceEngine.computeDeadStock(
            listOf(badProduct.copy(stockQty = 5.0, purchasePrice = Double.NaN)),
            emptyList(),
            slowThresholdUnits = Double.NaN
        )
        assertTrue(dead.all { it.tiedUpValue.isFinite() })

        val (_, recTotal, _) = BusinessIntelligenceEngine.computeReceivablesAging(
            customers = listOf(
                CustomerEntity(
                    id = "c1", orgId = orgA, customerCode = "C1", name = "Alice", phone = "123456",
                    status = "ACTIVE", createdAtMs = 1L, updatedAtMs = 1L
                )
            ),
            creditEntriesAsc = listOf(
                CreditLedgerEntity(
                    id = "cl1", idempotencyKey = "k1", orgId = orgA, branchId = branchA,
                    customerId = "c1", customerName = "Alice", entryType = "SALE_CREDIT",
                    debit = Double.NaN, credit = 0.0,
                    employeeId = "e1", employeeName = "Owner", createdAtMs = 1L
                )
            ),
            nowMs = 10_000L
        )
        assertTrue(recTotal.isFinite())
    }

    @Test
    fun automationSettingsAndDrafts_rejectNonFinitePersistedNumbers() {
        val settings = AutomationSettings.fromSettings(
            listOf(
                BusinessSettingEntity(orgA, AutomationSettings.KEY_OVERDUE_FLAT, "NaN", 1L),
                BusinessSettingEntity(orgA, AutomationSettings.KEY_OVERDUE_PERCENT, "Infinity", 1L),
                BusinessSettingEntity(orgA, AutomationSettings.KEY_OVERDUE_MAX_CAP, "-Infinity", 1L),
                BusinessSettingEntity(orgA, AutomationSettings.KEY_AUTO_CREDIT_SMS_MIN_AMT, "NaN", 1L)
            )
        )
        assertEquals(50.0, settings.overdueFlatFee, 0.0)
        assertEquals(2.0, settings.overduePercentRate, 0.0)
        assertEquals(0.0, settings.overdueMaxCap, 0.0)
        assertEquals(0.0, settings.autoCreditSmsMinAmount, 0.0)

        val draft = ProductFormDraft.fromJson("""{"name":"Rice","taxRate":140.0}""")
        assertEquals(100.0, draft?.taxRate ?: -1.0, 0.0)

        val cfg = LoyaltyConfigEntity(
            orgId = orgA, enabled = true, spendUnitAmount = 100.0, pointsPerUnit = 1,
            redeemValuePerPoint = 1.0, minRedeemPoints = 10, maxRedeemPercentOfBill = 50.0,
            hmacSecretB64 = LoyaltyQrEngine.generateSecretHex(), updatedAtMs = 1L
        )
        assertEquals(0, LoyaltyTierCalculator.calculateEarnedPoints(Double.NaN, cfg, 2.0))
        assertEquals(5, LoyaltyTierCalculator.calculateEarnedPoints(500.0, cfg, Double.POSITIVE_INFINITY))
        assertEquals(0, LoyaltyTierCalculator.maxRedeemablePoints(100, Double.NaN, cfg))
    }

    @Test
    fun diningOrderLineDecode_sanitizesInvalidNumbersAndBlankIds() {
        val arr = JSONArray().apply {
            put(JSONObject().apply {
                put("productId", "")
                put("productName", "Ghost")
                put("qty", 1.0)
            })
            put(JSONObject().apply {
                put("productId", "p1")
                put("productName", "Tea")
                put("unitPrice", -20.0)
                put("qty", 2.0)
                put("taxRatePercent", 250.0)
                put("modifierDelta", -5.0)
            })
        }
        val decoded = DiningOrderLine.decodeList(arr.toString())
        assertEquals(1, decoded.size)
        assertEquals("p1", decoded[0].productId)
        assertEquals(0.0, decoded[0].unitPrice, 0.0)
        assertEquals(100.0, decoded[0].taxRatePercent, 0.0)
        assertEquals(0.0, decoded[0].modifierDelta, 0.0)
    }

    @Test
    fun loyalty_usesGapSafeCardNumbering_andRejectsCrossOrgCustomerOnVerify() = runTest {
        seedOrgs()
        val custA = custRepo.saveCustomer(orgA, branchA, ownerAProxy, CustomerInput(name = "Alice", phone = "9876500001")).getOrThrow()
        val custB = custRepo.saveCustomer(orgB, branchB, EmployeeEntityProxy("eb", "Owner B", "OWNER"), CustomerInput(name = "Bob", phone = "9876500002")).getOrThrow()

        val card1 = loyaltyRepo.issueOrReissueCard(orgA, branchA, ownerAProxy, custA).getOrThrow()
        assertEquals("MEM-00001-V1", card1.cardNumber)

        // Simulate gap: insert a higher-sequence card directly
        val cfg = loyaltyRepo.ensureConfig(orgA)
        val gapToken = LoyaltyQrEngine.generateTokenId()
        val gapCard = LoyaltyCardEntity(
            id = "lcard_gap", orgId = orgA, customerId = custA.id, customerName = custA.name,
            tokenId = gapToken, cardNumber = "MEM-00010-V2", version = 2, status = "ACTIVE",
            qrPayload = LoyaltyQrEngine.signPayload(orgA, gapToken, cfg.hmacSecretB64), issuedAtMs = 5L
        )
        db.loyaltyCardDao().insert(gapCard)

        val nextCard = loyaltyRepo.issueOrReissueCard(orgA, branchA, ownerAProxy, custA).getOrThrow()
        assertEquals("MEM-00011-V3", nextCard.cardNumber)

        // Tampered cross-org linkage: card in orgA pointing to customer in orgB
        val crossToken = LoyaltyQrEngine.generateTokenId()
        val crossPayload = LoyaltyQrEngine.signPayload(orgA, crossToken, cfg.hmacSecretB64)
        db.loyaltyCardDao().insert(
            LoyaltyCardEntity(
                id = "lcard_cross", orgId = orgA, customerId = custB.id, customerName = custB.name,
                tokenId = crossToken, cardNumber = "MEM-00099-V1", version = 1, status = "ACTIVE",
                qrPayload = crossPayload, issuedAtMs = 9L
            )
        )
        val verified = loyaltyRepo.verifyQrOffline(orgA, crossPayload)
        assertTrue(verified is QrVerificationResult.Invalid)
    }

    @Test
    fun pricingRules_rejectsNonFiniteAndReversedDateWindow() = runTest {
        seedOrgs()
        val nanRule = pricingRepo.saveRule(
            orgA, branchA, ownerAProxy,
            PricingRuleInput(
                title = "Bad NaN",
                applyOn = "TRANSACTION",
                ruleType = "PERCENT_DISCOUNT",
                discountValue = Double.NaN
            )
        )
        assertTrue(nanRule.isFailure)

        val reversed = pricingRepo.saveRule(
            orgA, branchA, ownerAProxy,
            PricingRuleInput(
                title = "Bad Dates",
                applyOn = "TRANSACTION",
                ruleType = "PERCENT_DISCOUNT",
                discountValue = 10.0,
                validFromMs = 5000L,
                validToMs = 1000L
            )
        )
        assertTrue(reversed.isFailure)
    }

    @Test
    fun csvImportExport_skipsInvalidAndDuplicateRows_andEscapesCr() = runTest {
        seedOrgs()
        val csv = """
            name,customerCode,phone,email,segment,creditLimit,discountPercent,dueDays
            Good One,C100,9876543210,a@b.com,REGULAR,1000,10,15
            Dup Code,C100,9876543211,a@b.com,REGULAR,1000,10,15
            Dup Phone,C101,9876543210,a@b.com,REGULAR,1000,10,15
            NaN Limit,C102,9876543212,a@b.com,REGULAR,NaN,10,15
            Bad Disc,C103,9876543213,a@b.com,REGULAR,500,150,15
            Bad Days,C104,9876543214,a@b.com,REGULAR,500,10,-5
        """.trimIndent()
        val imported = custRepo.importCustomersCsv(orgA, branchA, ownerAProxy, csv).getOrThrow()
        assertEquals(1, imported)

        custRepo.saveCustomer(
            orgA, branchA, ownerAProxy,
            CustomerInput(name = "Line\rBreak", phone = "9876509999")
        ).getOrThrow()
        val exportedCust = custRepo.exportCustomersCsv(orgA)
        assertTrue(exportedCust.contains("\"Line\rBreak\""))

        invRepo.saveProduct(
            orgA, branchA, ownerA,
            ProductInput(
                name = "Item\rCR", sku = "SKU-CR", barcode = "SKU-CR", imageUri = "",
                categoryName = "General", brandName = "", supplierId = "", description = "",
                purchasePrice = 10.0, sellingPrice = 20.0, wholesalePrice = 0.0, mrp = 20.0,
                taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 1.0, maxStock = 10.0,
                openingStock = 5.0, batchNumber = "", expiryDateMs = 0L, serialNumber = "", variantSummary = ""
            )
        ).getOrThrow()
        val exportedProd = invRepo.exportProductsCsv(orgA)
        assertTrue(exportedProd.contains("\"Item\rCR\""))
    }

    @Test
    fun timelineSubscriber_formatsDecimalsWithLocaleUs() = runTest {
        seedOrgs()
        val prevLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val subscriber = DomainEventTimelineSubscriber(db, DomainEventBus())
            subscriber.handleEvent(
                DomainEvent.SaleSubmitted(orgA, "sale_1", "INV-1", 123.45),
                nowMs = 1_000L
            )
            val items = db.recordActivityDao().observeForRecord(orgA, "SALE", "sale_1").first()
            assertEquals(1, items.size)
            assertTrue(items[0].summary.contains("123.45"))
        } finally {
            Locale.setDefault(prevLocale)
        }
    }
}
