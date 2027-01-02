package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.InventoryRepository
import com.example.core.data.PosRepository
import com.example.core.data.ProductInput
import com.example.core.data.toProxy
import com.example.core.database.BranchEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.datastore.ThemePalette
import com.example.core.security.EmployeeRole
import com.example.ui.components.PosSmartCustomerSelector
import com.example.ui.screens.CheckoutPaymentDialog
import com.example.ui.screens.PosHubScreen
import com.example.ui.theme.RetailCoreTheme
import com.example.ui.viewmodel.PosViewModel
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PosCustomerAndCreditCheckoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun smartCustomerSelector_filtersRanksAndQuickCreates() {
        val customers = listOf(
            CustomerEntity(
                id = "c1", orgId = "org1", customerCode = "CUST-01",
                name = "Priya Sharma", phone = "9876543210",
                creditLimit = 5000.0, createdAtMs = 1L, updatedAtMs = 1L
            ),
            CustomerEntity(
                id = "c2", orgId = "org1", customerCode = "CUST-02",
                name = "Arjun Patel", phone = "9123456789",
                creditLimit = 2000.0, createdAtMs = 2L, updatedAtMs = 2L
            )
        )
        val balances = mapOf("c1" to 450.0, "c2" to 0.0)
        var picked: CustomerEntity? = null
        var quickCreatedQuery: String? = null

        composeRule.setContent {
            var selected by remember { mutableStateOf<CustomerEntity?>(null) }
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                PosSmartCustomerSelector(
                    customers = customers,
                    balances = balances,
                    selectedCustomer = selected,
                    currencySymbol = "₹",
                    onSelectCustomer = {
                        selected = it
                        picked = it
                    },
                    onQuickCreateCustomer = { quickCreatedQuery = it }
                )
            }
        }

        // Opening dropdown with empty query shows existing customers immediately
        composeRule.onNodeWithTag("pos_customer_search_input").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_customer_dropdown").assertIsDisplayed()
        composeRule.onNodeWithText("Priya Sharma").assertIsDisplayed()
        composeRule.onNodeWithText("Arjun Patel").assertIsDisplayed()

        // Smart search by phone selects Priya
        composeRule.onNodeWithTag("pos_customer_search_input").performTextInput("9876")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_customer_option_0").performClick()
        composeRule.waitForIdle()
        assertEquals("c1", picked?.id)
        composeRule.onNodeWithTag("pos_customer_selected_card").assertIsDisplayed()

        // Clear back to Walk-in
        composeRule.onNodeWithTag("pos_customer_clear_button").performClick()
        composeRule.waitForIdle()
        assertNull(picked)

        // Unmatched name exposes one-tap quick create
        composeRule.onNodeWithTag("pos_customer_search_input").performClick()
        composeRule.onNodeWithTag("pos_customer_search_input").performTextInput("Ramesh Verma")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_customer_quick_create_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("Ramesh Verma", quickCreatedQuery)
    }

    @Test
    fun checkoutPaymentDialog_exposesCreditAndInlineCustomerSelection() {
        val cust = CustomerEntity(
            id = "c1", orgId = "org1", customerCode = "CUST-01",
            name = "Priya Sharma", phone = "9876543210",
            creditLimit = 5000.0, createdAtMs = 1L, updatedAtMs = 1L
        )
        var confirmedMethod: String? = null
        var confirmedAmount = 0.0

        composeRule.setContent {
            var selected by remember { mutableStateOf<CustomerEntity?>(null) }
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                CheckoutPaymentDialog(
                    grandTotal = 500.0,
                    selectedCustomer = selected,
                    customerBalance = if (selected != null) 200.0 else 0.0,
                    canOverrideCreditLimit = true,
                    currencySymbol = "₹",
                    initialPaymentMethod = "CREDIT",
                    customers = listOf(cust),
                    customerBalances = mapOf("c1" to 200.0),
                    onSelectCustomer = { selected = it },
                    onConfirm = { _, payments, _, _, _ ->
                        confirmedMethod = payments.firstOrNull()?.method
                        confirmedAmount = payments.firstOrNull()?.amount ?: 0.0
                    },
                    onDismiss = {}
                )
            }
        }

        // Quick tender buttons (Cash, UPI, Credit) are visible after scrolling; Card is removed
        composeRule.onNodeWithTag("quick_tender_cash").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("quick_tender_upi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("quick_tender_card").assertDoesNotExist()
        composeRule.onNodeWithTag("quick_tender_credit").performScrollTo().assertIsDisplayed()

        // Without a customer selected, credit checkout cannot submit
        composeRule.onNodeWithTag("checkout_confirm_button").assertIsNotEnabled()

        // Attaching a customer right inside checkout enables credit submission
        composeRule.onNodeWithTag("checkout_customer_search").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_customer_option_0").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checkout_confirm_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals("CREDIT", confirmedMethod)
        assertEquals(500.0, confirmedAmount, 0.01)
    }

    @Test
    fun checkoutPaymentDialog_blocksNonCashOverpayment() {
        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                CheckoutPaymentDialog(
                    grandTotal = 500.0,
                    selectedCustomer = null,
                    customerBalance = 0.0,
                    canOverrideCreditLimit = false,
                    currencySymbol = "₹",
                    initialPaymentMethod = "UPI",
                    onConfirm = { _, _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        val upiField = composeRule.onNodeWithTag("pay_input_upi")
        upiField.performScrollTo()
        upiField.performTextClearance()
        upiField.performTextInput("600")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Non-cash exceeds total by").assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_confirm_button").assertIsNotEnabled()
    }

    @Test
    fun posHubScreen_showsTopCustomerSelectorAndCreditExpressBar() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        var vm: PosViewModel? = null
        try {
            val orgId = "org_pos_credit"
            val brId = "br_pos_credit"
            val owner = runBlocking {
                db.organisationDao().upsert(
                    OrganisationEntity(
                        id = orgId, ownerUid = "local", businessName = "Corner Shop",
                        businessType = "GENERAL", currencyCode = "INR", taxScheme = "GST",
                        createdAtMs = 1L, updatedAtMs = 1L
                    )
                )
                db.branchDao().upsert(
                    BranchEntity(
                        id = brId, orgId = orgId, branchCode = "BR01", name = "Main",
                        createdAtMs = 1L, updatedAtMs = 1L
                    )
                )
                val emp = EmployeeEntity(
                    id = "emp_1", orgId = orgId, branchId = brId,
                    displayName = "Owner", role = EmployeeRole.OWNER.name,
                    pinSalt = "s", pinHash = "h", active = true,
                    createdAtMs = 1L, updatedAtMs = 1L
                )
                db.employeeDao().upsert(emp)
                emp
            }
            val invRepo = InventoryRepository(db)
            val custRepo = CustomerRepository(db)
            val posRepo = PosRepository(db)
            runBlocking {
                invRepo.saveProduct(
                    orgId, brId, owner,
                    ProductInput(
                        existingId = null, name = "Tea Pack", sku = "TEA-1", barcode = "",
                        imageUri = "", categoryName = "Grocery", brandName = "", supplierId = "",
                        description = "", purchasePrice = 80.0, sellingPrice = 120.0, wholesalePrice = 100.0,
                        mrp = 130.0, taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 2.0,
                        maxStock = 50.0, openingStock = 10.0, batchNumber = "", expiryDateMs = 0L,
                        serialNumber = "", variantSummary = ""
                    )
                ).getOrThrow()
                custRepo.saveCustomer(
                    orgId, brId, owner.toProxy(),
                    CustomerInput(name = "Meera Nair", phone = "9988776655", creditLimit = 3000.0)
                ).getOrThrow()
            }
            val org = runBlocking { db.organisationDao().getById(orgId)!! }
            val branch = runBlocking { db.branchDao().getById(brId)!! }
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
                posVm.products.value.isNotEmpty() && posVm.customers.value.isNotEmpty()
            }
            composeRule.waitForIdle()

            // Top smart search customer selector is immediately visible on POS page
            composeRule.onNodeWithTag("pos_top_customer_search").assertIsDisplayed()

            // Add an item so mobile quick checkout bar appears with Cash, UPI, and Credit
            composeRule.waitUntil(timeoutMillis = 15_000L) {
                composeRule.onAllNodesWithText("Tea Pack").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithText("Tea Pack").onLast().performClick()
            composeRule.waitUntil(timeoutMillis = 10_000L) { posVm.cartLines.value.isNotEmpty() }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("pos_express_cash_button").assertIsDisplayed()
            composeRule.onNodeWithTag("pos_express_upi_button").assertIsDisplayed()
            composeRule.onNodeWithTag("pos_express_credit_button").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            // Tapping Credit with Walk-in opens Checkout pre-selected on Credit
            composeRule.onNodeWithTag("checkout_customer_search").assertIsDisplayed()
            composeRule.onNodeWithTag("quick_tender_credit").performScrollTo().assertIsDisplayed()
            assertNotNull(posVm.products.value.firstOrNull())
        } finally {
            vm?.viewModelScope?.cancel()
            db.close()
        }
    }

    @Test
    fun checkoutPaymentDialog_splitFillAndKhataPreviewWork() {
        val cust = CustomerEntity(
            id = "c1", orgId = "org1", customerCode = "CUST-01",
            name = "Priya Sharma", phone = "9876543210",
            creditLimit = 5000.0, createdAtMs = 1L, updatedAtMs = 1L
        )
        var capturedMethods: Map<String, Double> = emptyMap()

        composeRule.setContent {
            RetailCoreTheme(darkTheme = false, palette = ThemePalette.WARM_CERAMIC) {
                CheckoutPaymentDialog(
                    grandTotal = 1000.0,
                    selectedCustomer = cust,
                    customerBalance = 200.0,
                    canOverrideCreditLimit = true,
                    currencySymbol = "₹",
                    initialPaymentMethod = "CASH",
                    customers = listOf(cust),
                    customerBalances = mapOf("c1" to 200.0),
                    onSelectCustomer = {},
                    onConfirm = { _, payments, _, _, _ ->
                        capturedMethods = payments.associate { it.method to it.amount }
                    },
                    onDismiss = {}
                )
            }
        }

        // Replace Cash 1000 with 600 using clear button, then tap Fill on Credit for remaining 400
        composeRule.onNodeWithTag("clear_pay_cash").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pay_input_cash").performScrollTo().performTextInput("600")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fill_remaining_credit").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Khata balance update preview appears (200 -> 600)
        composeRule.onNodeWithTag("checkout_khata_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_confirm_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(600.0, capturedMethods["CASH"] ?: 0.0, 0.01)
        assertEquals(400.0, capturedMethods["CREDIT"] ?: 0.0, 0.01)
    }
}
