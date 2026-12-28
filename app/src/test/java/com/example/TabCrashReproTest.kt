package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.CustomerRepository
import com.example.core.data.FinanceRepository
import com.example.core.data.InventoryRepository
import com.example.core.data.LoyaltyRepository
import com.example.core.data.OperationsRepository
import com.example.core.data.PosRepository
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.config.FeatureFlags
import com.example.core.datastore.AppPreferences
import com.example.ui.screens.CustomersHubScreen
import com.example.ui.screens.FinanceHubScreen
import com.example.ui.screens.HelpHubScreen
import com.example.ui.screens.LoyaltyHubScreen
import com.example.ui.screens.OperationsHubScreen
import com.example.ui.screens.PosHubScreen
import com.example.ui.screens.StockHubScreen
import com.example.ui.theme.RetailCoreTheme
import com.example.ui.viewmodel.CustomerViewModel
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.LoyaltyViewModel
import com.example.ui.viewmodel.OperationsViewModel
import com.example.ui.viewmodel.PosViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TabCrashReproTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: RetailCoreDatabase
    private val activeViewModels = mutableListOf<ViewModel>()
    private val org = OrganisationEntity(
        id = "org_1",
        ownerUid = "local_device_owner",
        businessName = "Test Store",
        businessType = "GROCERY",
        currencyCode = "INR",
        taxScheme = "GST",
        createdAtMs = 1L,
        updatedAtMs = 1L
    )
    private val branch = BranchEntity(
        id = "br_1",
        orgId = "org_1",
        branchCode = "BR01",
        name = "Main",
        createdAtMs = 1L,
        updatedAtMs = 1L
    )
    private val owner = EmployeeEntity(
        id = "emp_1",
        orgId = "org_1",
        branchId = "br_1",
        displayName = "Owner",
        role = "OWNER",
        pinSalt = "s",
        pinHash = "h",
        active = true,
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    @Before
    fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        activeViewModels.forEach { it.viewModelScope.cancel() }
        activeViewModels.clear()
        db.close()
    }

    private fun wrapLocalized(base: Context, langCode: String): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(langCode))
        val localizedRes = base.createConfigurationContext(config).resources
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = localizedRes
        }
    }

    @Test
    fun stockHubAndAllSubTabsRenderWithLocalizedContextWrapper() {
        val invVm = InventoryViewModel(InventoryRepository(db), org.id).also(activeViewModels::add)
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "en")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    StockHubScreen(invVm, org, branch, owner) {}
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stock_tab_movements").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stock_tab_suppliers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stock_tab_po_&_grn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stock_tab_products").performClick()
        composeRule.onNodeWithTag("stock_add_product_fab").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun customersHubAndAllSubTabsRenderWithLocalizedContextWrapper() {
        val custVm = CustomerViewModel(CustomerRepository(db), org.id).also(activeViewModels::add)
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "hi")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    CustomersHubScreen(custVm, org, branch, owner) {}
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customers_tab_ageing").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customers_tab_reminders").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customers_tab_directory").performClick()
        composeRule.onNodeWithTag("customers_add_fab").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun posHubAndAllSubTabsRenderWithLocalizedContextWrapper() {
        val posVm = PosViewModel(
            posRepo = PosRepository(db),
            invRepo = InventoryRepository(db),
            custRepo = CustomerRepository(db),
            orgId = org.id
        ).also(activeViewModels::add)
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "gu")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    PosHubScreen(posVm, org, branch, owner, onShowMessage = {})
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_tab_orders_and_quotes").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_tab_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_tab_billing").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun loyaltyHubAndAllSubTabsRenderWithLocalizedContextWrapper() {
        val loyVm = LoyaltyViewModel(
            loyaltyRepo = LoyaltyRepository(db),
            custRepo = CustomerRepository(db),
            orgId = org.id
        ).also(activeViewModels::add)
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "en")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    LoyaltyHubScreen(loyVm, org, branch, owner, onShowMessage = {}, onBack = {})
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loyalty_tab_ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loyalty_tab_rewards").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loyalty_tab_rules").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loyalty_tab_cards").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun financeHubAndAllSubTabsRenderWithLocalizedContextWrapper() {
        val finVm = FinanceViewModel(
            repo = FinanceRepository(db),
            orgId = org.id,
            branchId = branch.id
        ).also(activeViewModels::add)
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "en")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    FinanceHubScreen(finVm, org, owner, onShowMessage = {}, onBack = {})
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("finance_tab_insights").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("finance_tab_expenses").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("finance_tab_cash").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("finance_tab_analytics").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun operationsHubAndAllSubTabsRenderWithLocalizedContextWrapper() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val opsVm = OperationsViewModel(
            opsRepo = OperationsRepository(db, AppPreferences(ctx)),
            invRepo = InventoryRepository(db),
            orgId = org.id
        ).also(activeViewModels::add)
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "en")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    OperationsHubScreen(
                        vm = opsVm,
                        org = org,
                        activeBranch = branch,
                        actor = owner,
                        isLocalOnly = true,
                        isOnline = false,
                        cloudProvider = "Local Storage Only",
                        onTriggerManualSync = {},
                        onShowMessage = {},
                        onBack = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ops_tab_sync_quota").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ops_tab_backups").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ops_tab_pharmacy").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ops_tab_branches").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun helpHubAndFieldInfoDialogRenderWithLocalizedContextWrapper() {
        composeRule.setContent {
            val localized = wrapLocalized(LocalContext.current, "en")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration
            ) {
                RetailCoreTheme {
                    HelpHubScreen(
                        featureFlags = FeatureFlags(),
                        onOpenHome = {},
                        onOpenPos = {},
                        onOpenStock = {},
                        onOpenCustomers = {},
                        onOpenRestaurant = {},
                        onOpenLoyalty = {},
                        onOpenFinance = {},
                        onOpenFeatures = {},
                        onOpenOperations = {},
                        onOpenSettings = {},
                        onOpenStaff = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("help_cat_pos_dining").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("help_cat_all").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("info_search_help").performClick()
        composeRule.waitForIdle()
    }
}
