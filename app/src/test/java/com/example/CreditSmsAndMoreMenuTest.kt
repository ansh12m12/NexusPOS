package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.config.AutomationSettings
import com.example.core.config.CreditSmsPreset
import com.example.core.config.FeatureFlags
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.EmployeeEntityProxy
import com.example.core.database.CustomerEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.datastore.CustomerFormDraft
import com.example.ui.screens.CreditSmsBatchDialog
import com.example.ui.screens.CustomerCreditSmsDialog
import com.example.ui.screens.MoreSideDrawerOverlay
import com.example.ui.screens.SmsPresetEditorSheet
import com.example.ui.theme.RetailCoreTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CreditSmsAndMoreMenuTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: RetailCoreDatabase
    private lateinit var repo: CustomerRepository
    private val orgId = "org_sms_test"
    private val branchId = "br_main"
    private val owner = EmployeeEntityProxy("emp_owner", "Owner", "OWNER")

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            RetailCoreDatabase::class.java
        ).allowMainThreadQueries().build()
        repo = CustomerRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun automationSettings_creditSmsPresetsRoundTripAndRules() {
        val original = AutomationSettings(
            upiVpa = "shop@okaxis",
            autoCreditSmsEnabled = true,
            autoCreditSmsOnPartial = false,
            autoCreditSmsManualKhata = false,
            autoCreditSmsIncludeUpi = true,
            autoCreditSmsMinAmount = 250.0,
            defaultCreditSmsPresetId = CreditSmsPreset.HINGLISH.id,
            receiptFooterNote = "No cash refunds.",
            posDefaultTaxInclusive = true,
            posLowStockThreshold = 12,
            khataDefaultDueDays = 21,
            restaurantDefaultGuests = 4
        ).withCreditPresetTemplate(
            CreditSmsPreset.CUSTOM,
            "Custom {customer}: {credit_amount} on {invoice}, bal {balance}.{upi_link}"
        )

        val restored = AutomationSettings.fromSettings(original.toSettingEntries(orgId))
        assertTrue(restored.autoCreditSmsEnabled)
        assertFalse(restored.autoCreditSmsOnPartial)
        assertFalse(restored.autoCreditSmsManualKhata)
        assertEquals(250.0, restored.autoCreditSmsMinAmount, 0.001)
        assertEquals(CreditSmsPreset.HINGLISH, restored.defaultCreditSmsPreset)
        assertEquals("No cash refunds.", restored.receiptFooterNote)
        assertTrue(restored.posDefaultTaxInclusive)
        assertEquals(12, restored.posLowStockThreshold)
        assertEquals(21, restored.khataDefaultDueDays)
        assertEquals(4, restored.restaurantDefaultGuests)

        // Rule gating
        assertFalse(restored.shouldAutoSendCreditSms(creditAmount = 500.0, billTotal = 500.0, customerEnabled = false, customerPhone = "9876543210"))
        assertFalse(restored.shouldAutoSendCreditSms(creditAmount = 100.0, billTotal = 100.0, customerEnabled = true, customerPhone = "9876543210"))
        assertFalse(restored.shouldAutoSendCreditSms(creditAmount = 300.0, billTotal = 600.0, customerEnabled = true, customerPhone = "9876543210"))
        assertFalse(restored.shouldAutoSendCreditSms(creditAmount = 500.0, billTotal = 500.0, customerEnabled = true, customerPhone = "9876543210", isManualKhataEntry = true))
        assertFalse(restored.shouldAutoSendCreditSms(creditAmount = 500.0, billTotal = 500.0, customerEnabled = true, customerPhone = "123"))
        assertTrue(restored.shouldAutoSendCreditSms(creditAmount = 500.0, billTotal = 500.0, customerEnabled = true, customerPhone = "9876543210"))

        // Preset resolution & rendering
        val msgDefault = restored.renderCreditPurchaseMessage(
            presetId = "",
            shopName = "Metro Mart",
            customerName = "Rohan",
            currencySymbol = "₹",
            invoiceNo = "INV-7",
            billTotal = 500.0,
            creditAmount = 500.0,
            totalBalance = 900.0,
            dueDateText = "10 Jan 2027",
            upiLink = "upi://pay?pa=shop@okaxis&am=900.00"
        )
        assertTrue(msgDefault.contains("Namaste Rohan ji"))
        assertTrue(msgDefault.contains("Pay UPI:"))

        val msgCustom = restored.renderCreditPurchaseMessage(
            presetId = CreditSmsPreset.CUSTOM.id,
            shopName = "Metro Mart",
            customerName = "Anita",
            currencySymbol = "₹",
            invoiceNo = "INV-9",
            billTotal = 400.0,
            creditAmount = 300.0,
            totalBalance = 600.0,
            dueDateText = "12 Jan 2027",
            upiLink = ""
        )
        assertTrue(msgCustom.startsWith("Custom Anita:"))
    }

    @Test
    fun customerRepository_individualAndBatchCreditSmsPrefsAndDraftRoundTrip() = runBlocking {
        val c1 = repo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Asha", phone = "9000000001", autoCreditSmsEnabled = true, creditSmsPresetId = "friendly")
        ).getOrThrow()
        val c2 = repo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Vikram", phone = "9000000002", autoCreditSmsEnabled = true, creditSmsPresetId = "")
        ).getOrThrow()

        // Individual update
        repo.updateCustomerCreditSmsPrefs(orgId, branchId, owner, c1.id, autoSmsEnabled = false, presetId = "formal").getOrThrow()
        var after = repo.observeCustomers(orgId).first().associateBy { it.id }
        assertFalse(after.getValue(c1.id).autoCreditSmsEnabled)
        assertEquals("formal", after.getValue(c1.id).creditSmsPresetId)
        assertTrue(after.getValue(c2.id).autoCreditSmsEnabled)

        // Batch update subset (keep toggle = null, assign hinglish preset)
        repo.batchUpdateCreditSmsPrefs(orgId, branchId, owner, listOf(c1.id, c2.id), autoSmsEnabled = true, presetId = "hinglish").getOrThrow()
        after = repo.observeCustomers(orgId).first().associateBy { it.id }
        assertTrue(after.getValue(c1.id).autoCreditSmsEnabled)
        assertEquals("hinglish", after.getValue(c1.id).creditSmsPresetId)
        assertTrue(after.getValue(c2.id).autoCreditSmsEnabled)
        assertEquals("hinglish", after.getValue(c2.id).creditSmsPresetId)

        // Disable all
        repo.setAutoCreditSmsForAll(orgId, branchId, owner, enabled = false).getOrThrow()
        after = repo.observeCustomers(orgId).first().associateBy { it.id }
        assertFalse(after.getValue(c1.id).autoCreditSmsEnabled)
        assertFalse(after.getValue(c2.id).autoCreditSmsEnabled)

        // Draft round-trip
        val draft = CustomerFormDraft(autoCreditSmsEnabled = false, creditSmsPresetId = "formal")
        assertTrue(draft.hasContent())
        val decoded = CustomerFormDraft.fromJson(draft.toJson())
        assertEquals(false, decoded?.autoCreditSmsEnabled)
        assertEquals("formal", decoded?.creditSmsPresetId)
    }

    @Test
    fun moreMenu_displaysAllUnpinnedEnabledMajorFeatures() {
        composeRule.setContent {
            RetailCoreTheme(darkTheme = false) {
                MoreSideDrawerOverlay(
                    visible = true,
                    featureFlags = FeatureFlags(
                        creditLedger = true,
                        restaurantMode = true,
                        financeReports = true,
                        loyalty = true
                    ),
                    // Only POS is pinned; every other enabled major feature must appear in More!
                    pinnedDockIds = setOf("pos"),
                    onDismiss = {},
                    onOpenRestaurant = {},
                    onOpenSuppliers = {},
                    onOpenReports = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithTag("drawer_home_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_pos_item").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_stock_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_customers_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_suppliers_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_restaurant_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_finance_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_loyalty_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_settings_item").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun customerCreditSmsDialog_allowsToggleAndPresetSelection() {
        val sampleCust = CustomerEntity(
            id = "c1", orgId = orgId, customerCode = "CUST-1", name = "Meera",
            phone = "9876500001", autoCreditSmsEnabled = true, creditSmsPresetId = "",
            createdAtMs = 1L, updatedAtMs = 1L
        )
        var savedEnabled = true
        var savedPreset = ""

        composeRule.setContent {
            RetailCoreTheme(darkTheme = false) {
                CustomerCreditSmsDialog(
                    customer = sampleCust,
                    shopName = "Metro Mart",
                    currencySymbol = "₹",
                    settings = AutomationSettings(autoCreditSmsEnabled = true),
                    onSave = { en, p ->
                        savedEnabled = en
                        savedPreset = p
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("profile_auto_credit_sms_switch").performClick()
        composeRule.onNodeWithTag("profile_sms_preset_friendly").performScrollTo().performClick()
        composeRule.onNodeWithTag("profile_save_credit_sms_button").performClick()
        assertFalse(savedEnabled)
        assertEquals("friendly", savedPreset)
    }

    @Test
    fun creditSmsBatchDialog_allowsBatchToggleAndPresetAssignment() {
        val sampleCust = CustomerEntity(
            id = "c1", orgId = orgId, customerCode = "CUST-1", name = "Meera",
            phone = "9876500001", autoCreditSmsEnabled = true, creditSmsPresetId = "",
            createdAtMs = 1L, updatedAtMs = 1L
        )
        var batchIds: List<String> = emptyList()
        var batchEnabled: Boolean? = null
        var batchPreset: String? = null
        composeRule.setContent {
            RetailCoreTheme(darkTheme = false) {
                CreditSmsBatchDialog(
                    allCustomers = listOf(sampleCust),
                    filteredCustomers = listOf(sampleCust),
                    balances = mapOf("c1" to 400.0),
                    shopName = "Metro Mart",
                    currencySymbol = "₹",
                    settings = AutomationSettings(autoCreditSmsEnabled = true),
                    onApplyBatch = { ids, en, p ->
                        batchIds = ids
                        batchEnabled = en
                        batchPreset = p
                    },
                    onOpenSettings = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("batch_sms_toggle_disable").performClick()
        composeRule.onNodeWithTag("batch_sms_preset_hinglish").performScrollTo().performClick()
        composeRule.onNodeWithTag("batch_sms_apply_button").performClick()
        assertEquals(listOf("c1"), batchIds)
        assertEquals(false, batchEnabled)
        assertEquals("hinglish", batchPreset)
    }

    @Test
    fun customerCompanyAndIdentityTitle_persistAndNeverLeakIntoSms() = runBlocking {
        // Auto credit sale balance SMS is enabled by default
        assertTrue(AutomationSettings().autoCreditSmsEnabled)
        assertTrue(AutomationSettings.fromSettings(emptyList()).autoCreditSmsEnabled)

        val saved = repo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(
                name = "Rohan Desai",
                companyName = "Apex Textiles",
                identityTitle = "Blue Bike Main Rd",
                phone = "9876500111"
            )
        ).getOrThrow()
        assertEquals("Apex Textiles", saved.companyName)
        assertEquals("Blue Bike Main Rd", saved.identityTitle)

        // Draft round-trip
        val draft = CustomerFormDraft(companyName = "Apex Textiles", identityTitle = "Blue Bike Main Rd")
        assertTrue(draft.hasContent())
        val decoded = CustomerFormDraft.fromJson(draft.toJson())
        assertEquals("Apex Textiles", decoded?.companyName)
        assertEquals("Blue Bike Main Rd", decoded?.identityTitle)

        // Custom preset CRUD & strict stripping of internal identity tokens
        val withCustom = AutomationSettings()
            .addOrUpdateCustomPreset(
                id = null,
                label = "VIP Monthly",
                template = "Hi {customer} ({company}) {identity_title}{identity}, bal: {balance}"
            )
        val created = withCustom.customCreditSmsPresets.single()
        assertEquals("VIP Monthly", created.label)
        assertFalse(created.template.contains("identity", ignoreCase = true))

        val rendered = withCustom.renderCreditPurchaseMessage(
            presetId = created.id,
            shopName = "Metro Mart",
            customerName = saved.name,
            customerCompany = saved.companyName,
            currencySymbol = "₹",
            invoiceNo = "INV-1",
            billTotal = 1000.0,
            creditAmount = 600.0,
            totalBalance = 1400.0,
            dueDateText = "15 Jan 2027",
            upiLink = ""
        )
        assertTrue(rendered.contains("Apex Textiles"))
        assertFalse(rendered.contains("Blue Bike"))
        assertFalse(rendered.contains("identity", ignoreCase = true))

        // Delete custom preset resets default fallback
        val defaulted = withCustom.copy(defaultCreditSmsPresetId = created.id)
        val afterDelete = defaulted.deleteCustomPreset(created.id)
        assertTrue(afterDelete.customCreditSmsPresets.isEmpty())
        assertEquals(CreditSmsPreset.STANDARD.id, afterDelete.defaultCreditSmsPresetId)
    }

    @Test
    fun automationSettings_individualMessagingServiceTogglesRoundTrip() {
        val original = AutomationSettings(
            autoCreditSmsEnabled = false,
            smsRemindersEnabled = false,
            smsPaymentReceiptEnabled = true,
            whatsappServiceEnabled = false,
            smsManualComposerEnabled = false,
            shareSheetServiceEnabled = false
        )
        val restored = AutomationSettings.fromSettings(original.toSettingEntries(orgId))
        assertFalse(restored.autoCreditSmsEnabled)
        assertFalse(restored.smsRemindersEnabled)
        assertTrue(restored.smsPaymentReceiptEnabled)
        assertFalse(restored.whatsappServiceEnabled)
        assertFalse(restored.smsManualComposerEnabled)
        assertFalse(restored.shareSheetServiceEnabled)
    }

    @Test
    fun smsPresetEditorSheet_createsCustomPresetAndSaves() {
        var savedSettings: AutomationSettings? = null
        composeRule.setContent {
            RetailCoreTheme(darkTheme = false) {
                SmsPresetEditorSheet(
                    businessName = "Metro Mart",
                    currencyCode = "INR",
                    currencySymbol = "₹",
                    current = AutomationSettings(),
                    onSave = { savedSettings = it },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("sms_editor_new_preset_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("sms_editor_new_name_input").performScrollTo().performTextReplacement("Wholesale Net30")
        composeRule.onNodeWithTag("sms_editor_create_preset_confirm").performScrollTo().performClick()
        composeRule.onNodeWithTag("sms_preset_editor_save_all_button").performClick()

        val result = savedSettings
        assertTrue(result != null)
        assertTrue(result!!.customCreditSmsPresets.any { it.label == "Wholesale Net30" })
    }
}
