package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.auth.attemptAutoSignIn
import com.example.core.auth.signOutGoogle
import com.example.core.data.DiningOrderLine
import com.example.core.data.LOCAL_ONLY_OWNER_UID
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.ThemeMode
import com.example.core.datastore.UserPrefs
import com.example.ui.components.MotionSpec
import com.example.ui.components.NexusNavDestination
import com.example.ui.components.NexusNavigationBar
import com.example.ui.components.NexusNavigationRail
import com.example.ui.components.rememberReducedMotion
import com.example.core.diagnostics.AppErrorLogger
import com.example.core.hardware.SoundFeedback
import com.example.ui.screens.AuditLogScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessSetupScreen
import com.example.ui.screens.CustomersHubScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ErrorLogsScreen
import com.example.ui.screens.FeatureModulesScreen
import com.example.ui.screens.FinanceHubScreen
import com.example.ui.screens.HelpHubScreen
import com.example.ui.screens.LoyaltyHubScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OperationsHubScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PosHubScreen
import com.example.ui.screens.RestaurantHubScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StaffScreen
import com.example.ui.screens.StockHubScreen
import com.example.ui.theme.RetailCoreTheme
import com.example.ui.viewmodel.CustomerViewModel
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.LoyaltyViewModel
import com.example.ui.viewmodel.OperationsViewModel
import com.example.ui.viewmodel.PosViewModel
import com.example.ui.viewmodel.RestaurantViewModel
import com.example.ui.viewmodel.RetailCoreViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.util.Locale

private enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    POS("pos", R.string.nav_pos, Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
    STOCK("stock", R.string.nav_stock, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    CUSTOMERS("customers", R.string.nav_customers, Icons.Rounded.People, Icons.Outlined.People),
    MORE("more", R.string.nav_more, Icons.Rounded.MoreHoriz, Icons.Outlined.MoreHoriz)
}

private enum class MoreSubScreen {
    HUB, FEATURES, RESTAURANT, SETTINGS, AUDIT, STAFF, LOYALTY, FINANCE, OPERATIONS, HELP, ERROR_LOGS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as RetailCoreApp).container
        setContent {
            val prefs by container.preferences.prefsFlow.collectAsStateWithLifecycle(initialValue = UserPrefs())
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val localizedContext = remember(prefs.language) {
                createLocalizedContext(this, prefs.language)
            }
            LaunchedEffect(prefs.scanBeepEnabled) {
                SoundFeedback.scanBeepEnabled = prefs.scanBeepEnabled
            }
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalActivityResultRegistryOwner provides this,
                LocalOnBackPressedDispatcherOwner provides this,
                LocalViewModelStoreOwner provides this,
                LocalLifecycleOwner provides this
            ) {
                RetailCoreTheme(
                    darkTheme = darkTheme,
                    palette = prefs.themePalette,
                    oledDark = prefs.oledTrueBlack
                ) {
                    RetailCoreRoot(
                        prefs = prefs,
                        onOnboardingDone = {
                            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                                container.preferences.setOnboardingCompleted(true)
                            }
                        }
                    )
                }
            }
        }
    }
}

private fun createLocalizedContext(base: Context, language: AppLanguage): Context {
    val locale = Locale.forLanguageTag(language.code)
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    val localizedResources = base.createConfigurationContext(config).resources
    return object : ContextWrapper(base) {
        override fun getResources(): Resources = localizedResources
    }
}

@Composable
private fun RetailCoreRoot(
    prefs: UserPrefs,
    onOnboardingDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var checkedAutoSignIn by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val app = context.applicationContext as RetailCoreApp

    LaunchedEffect(prefs.onboardingCompleted, prefs.localOnlyMode) {
        if (prefs.onboardingCompleted && !prefs.localOnlyMode && !checkedAutoSignIn) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    checkedAutoSignIn = true
                },
                onUnauthenticated = { checkedAutoSignIn = true },
                scope = scope
            )
        }
    }

    if (!prefs.onboardingCompleted) {
        OnboardingScreen(onComplete = onOnboardingDone)
        return
    }

    val user = currentUser
    val activeOwnerUid = when {
        user != null -> user.uid
        prefs.localOnlyMode -> LOCAL_ONLY_OWNER_UID
        else -> null
    }

    if (activeOwnerUid == null) {
        AuthScreen(
            onAuthSuccess = {
                scope.launch { app.container.preferences.setLocalOnlyMode(false) }
                currentUser = Firebase.auth.currentUser
            },
            onContinueLocalOnly = {
                scope.launch { app.container.preferences.setLocalOnlyMode(true) }
            }
        )
        return
    }

    val isLocalOnly = activeOwnerUid == LOCAL_ONLY_OWNER_UID

    // Key composition and ViewModel by active owner ID (Google UID or local device ID) to isolate accounts cleanly.
    key(activeOwnerUid) {
        val vm: RetailCoreViewModel = viewModel(
            key = activeOwnerUid,
            factory = viewModelFactory {
                initializer {
                    RetailCoreViewModel(
                        repository = app.container.repository,
                        preferences = app.container.preferences,
                        connectivityMonitor = app.container.connectivityMonitor,
                        ownerUid = activeOwnerUid
                    )
                }
            }
        )
        AuthenticatedRetailCoreShell(
            vm = vm,
            ownerEmail = user?.email.orEmpty(),
            ownerDisplayName = user?.displayName ?: if (isLocalOnly) "Store Owner" else "",
            onSignOutGoogle = {
                if (isLocalOnly) {
                    scope.launch { app.container.preferences.setLocalOnlyMode(false) }
                } else {
                    signOutGoogle(credentialManager, scope) {
                        currentUser = null
                    }
                }
            }
        )
    }
}

@Composable
private fun AuthenticatedRetailCoreShell(
    vm: RetailCoreViewModel,
    ownerEmail: String,
    ownerDisplayName: String,
    onSignOutGoogle: () -> Unit
) {
    val orgLoaded by vm.orgLoaded.collectAsStateWithLifecycle()
    val org by vm.organisation.collectAsStateWithLifecycle()
    val branch by vm.activeBranch.collectAsStateWithLifecycle()
    val employees by vm.employees.collectAsStateWithLifecycle()
    val activeEmployee by vm.activeEmployee.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val pendingSyncCount by vm.pendingSyncCount.collectAsStateWithLifecycle()
    val isOnline by vm.isOnline.collectAsStateWithLifecycle()
    val prefs by vm.userPrefs.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val pinError by vm.pinError.collectAsStateWithLifecycle()
    val feedback by vm.feedback.collectAsStateWithLifecycle()
    val featureFlags by vm.featureFlags.collectAsStateWithLifecycle()
    val settingsLoaded by vm.settingsLoaded.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            if (it.isError) {
                AppErrorLogger.logError(
                    category = "SESSION",
                    message = it.text,
                    screenOrAction = "RetailCoreViewModel"
                )
            }
            snackbarHostState.showSnackbar(it.text)
            vm.clearFeedback()
        }
    }

    if (!orgLoaded || (org != null && !settingsLoaded)) {
        SplashScreen()
        return
    }

    val currentOrg = org
    if (currentOrg == null) {
        BusinessSetupScreen(
            ownerEmail = ownerEmail,
            defaultOwnerName = ownerDisplayName,
            isBusy = busy,
            errorBanner = feedback?.takeIf { it.isError }?.text,
            onSubmit = { bName, bType, brName, brCode, cur, tax, gstin, phone, addr, oName, oPin ->
                vm.completeBusinessSetup(bName, bType, brName, brCode, cur, tax, gstin, phone, addr, oName, oPin)
            }
        )
        return
    }

    val currentStaff = activeEmployee
    if (currentStaff == null) {
        if (!featureFlags.pinLockEnabled) {
            SplashScreen()
            return
        }
        PinLockScreen(
            businessName = currentOrg.businessName,
            employees = employees,
            pinError = pinError,
            onClearError = vm::clearPinError,
            onUnlock = vm::unlockWithPin,
            onSignOutGoogle = onSignOutGoogle,
            isLocalOnly = vm.isLocalOnly
        )
        return
    }

    val context = LocalContext.current
    val app = context.applicationContext as RetailCoreApp
    val scope = rememberCoroutineScope()
    val errorEntries by AppErrorLogger.entries.collectAsStateWithLifecycle()
    val automationSettings by vm.automationSettings.collectAsStateWithLifecycle()
    val inventoryVm: InventoryViewModel = viewModel(
        key = "${vm.ownerUid}_${currentOrg.id}",
        factory = viewModelFactory {
            initializer {
                InventoryViewModel(
                    repo = app.container.inventoryRepository,
                    orgId = currentOrg.id
                )
            }
        }
    )
    val valuation by inventoryVm.valuation.collectAsStateWithLifecycle()
    val totalPayables by inventoryVm.totalPayables.collectAsStateWithLifecycle()
    val expiringProducts by inventoryVm.expiringProducts.collectAsStateWithLifecycle()

    val customerVm: CustomerViewModel = viewModel(
        key = "cust_${vm.ownerUid}_${currentOrg.id}",
        factory = viewModelFactory {
            initializer {
                CustomerViewModel(
                    repo = app.container.customerRepository,
                    orgId = currentOrg.id
                )
            }
        }
    )
    val totalReceivables by customerVm.totalReceivables.collectAsStateWithLifecycle()
    val overdueCustomerCount by customerVm.overdueCustomerCount.collectAsStateWithLifecycle()

    val loyaltyVm: LoyaltyViewModel = viewModel(
        key = "loy_${vm.ownerUid}_${currentOrg.id}",
        factory = viewModelFactory {
            initializer {
                LoyaltyViewModel(
                    loyaltyRepo = app.container.loyaltyRepository,
                    custRepo = app.container.customerRepository,
                    orgId = currentOrg.id
                )
            }
        }
    )
    val loyaltyToday by loyaltyVm.todaySummary.collectAsStateWithLifecycle()

    val posVm: PosViewModel = viewModel(
        key = "pos_${vm.ownerUid}_${currentOrg.id}",
        factory = viewModelFactory {
            initializer {
                PosViewModel(
                    posRepo = app.container.posRepository,
                    invRepo = app.container.inventoryRepository,
                    custRepo = app.container.customerRepository,
                    orgId = currentOrg.id,
                    loyaltyRepo = app.container.loyaltyRepository
                )
            }
        }
    )
    val todaySales by posVm.todaySummary.collectAsStateWithLifecycle()
    val todayPaymentSplits by posVm.todayPaymentSplits.collectAsStateWithLifecycle()

    val activeBranchId = branch?.id ?: "default_branch"
    val financeVm: FinanceViewModel = viewModel(
        key = "fin_${vm.ownerUid}_${currentOrg.id}_$activeBranchId",
        factory = viewModelFactory {
            initializer {
                FinanceViewModel(
                    repo = app.container.financeRepository,
                    orgId = currentOrg.id,
                    branchId = activeBranchId
                )
            }
        }
    )
    val todayExpensesTotal by financeVm.todayExpensesTotal.collectAsStateWithLifecycle()

    val opsVm: OperationsViewModel = viewModel(
        key = "ops_${vm.ownerUid}_${currentOrg.id}",
        factory = viewModelFactory {
            initializer {
                OperationsViewModel(
                    opsRepo = app.container.operationsRepository,
                    invRepo = app.container.inventoryRepository,
                    orgId = currentOrg.id
                )
            }
        }
    )

    val posInvoices by posVm.invoices.collectAsStateWithLifecycle()

    val restaurantVm: RestaurantViewModel = viewModel(
        key = "rest_${vm.ownerUid}_${currentOrg.id}_$activeBranchId",
        factory = viewModelFactory {
            initializer {
                RestaurantViewModel(
                    restaurantRepo = app.container.restaurantRepository,
                    invRepo = app.container.inventoryRepository,
                    orgId = currentOrg.id,
                    branchId = activeBranchId
                )
            }
        }
    )
    val selectedOrderType by restaurantVm.selectedOrderType.collectAsStateWithLifecycle()
    val activeTable by restaurantVm.activeTable.collectAsStateWithLifecycle()

    val visibleTabs = remember(featureFlags.creditLedger, featureFlags.loyalty) {
        buildList {
            add(AppTab.HOME)
            add(AppTab.POS)
            add(AppTab.STOCK)
            if (featureFlags.creditLedger || featureFlags.loyalty) add(AppTab.CUSTOMERS)
            add(AppTab.MORE)
        }
    }

    val navDestinations = visibleTabs.map { tab ->
        NexusNavDestination(
            id = tab.route,
            label = stringResource(tab.labelRes),
            selectedIcon = tab.selectedIcon,
            unselectedIcon = tab.unselectedIcon,
            badgeDot = (tab == AppTab.HOME && pendingSyncCount > 0 && !vm.isLocalOnly)
        )
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var moreSubScreen by remember { mutableStateOf(MoreSubScreen.HUB) }
    var financeInitialTab by remember { mutableStateOf(0) }
    var opsInitialTab by remember { mutableStateOf(0) }

    LaunchedEffect(visibleTabs) {
        if (currentTab !in visibleTabs) {
            currentTab = AppTab.HOME
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NexusNavigationBar(
                        destinations = navDestinations,
                        selectedId = currentTab.route,
                        onSelect = { route ->
                            val tab = AppTab.entries.firstOrNull { it.route == route } ?: return@NexusNavigationBar
                            currentTab = tab
                            if (tab != AppTab.MORE) moreSubScreen = MoreSubScreen.HUB
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NexusNavigationRail(
                        destinations = navDestinations,
                        selectedId = currentTab.route,
                        onSelect = { route ->
                            val tab = AppTab.entries.firstOrNull { it.route == route } ?: return@NexusNavigationRail
                            currentTab = tab
                            if (tab != AppTab.MORE) moreSubScreen = MoreSubScreen.HUB
                        }
                    )
                }

                val reducedMotion = rememberReducedMotion()
                Box(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                            } else {
                                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                (slideInHorizontally(animationSpec = MotionSpec.crispSpring()) { it / 14 * dir } +
                                    fadeIn(tween(180))) togetherWith
                                    (slideOutHorizontally(animationSpec = tween(130)) { -it / 16 * dir } +
                                        fadeOut(tween(120)))
                            }
                        },
                        label = "main_tabs"
                    ) { activeTab ->
                        when (activeTab) {
                            AppTab.HOME -> DashboardScreen(
                                org = currentOrg,
                                branch = branch,
                                employee = currentStaff,
                                auditLogs = auditLogs,
                                valuation = valuation,
                                todaySales = todaySales,
                                paymentSplits = todayPaymentSplits,
                                loyaltyToday = loyaltyToday,
                                todayExpensesTotal = todayExpensesTotal,
                                totalPayables = totalPayables,
                                totalReceivables = totalReceivables,
                                overdueCustomerCount = overdueCustomerCount,
                                expiringCount = expiringProducts.size,
                                isOnline = isOnline,
                                pendingSyncCount = pendingSyncCount,
                                hiddenWidgets = prefs.hiddenDashboardWidgets,
                                onToggleWidget = vm::toggleDashboardWidget,
                                onSyncClick = vm::triggerManualSync,
                                onLockClick = vm::lockCounter,
                                onNavigatePos = { currentTab = AppTab.POS },
                                onNavigateStock = { currentTab = AppTab.STOCK },
                                onNavigateCustomers = { currentTab = AppTab.CUSTOMERS },
                                onNavigateLoyalty = {
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.LOYALTY
                                },
                                onNavigateFinance = {
                                    financeInitialTab = 0
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.FINANCE
                                },
                                onNavigateInsights = {
                                    financeInitialTab = 1
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.FINANCE
                                },
                                onNavigateRestaurant = {
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.RESTAURANT
                                },
                                onNavigateFeatures = {
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.FEATURES
                                },
                                onNavigateSettings = {
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.SETTINGS
                                },
                                onNavigateAudit = {
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.AUDIT
                                },
                                onNavigateStaff = {
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.STAFF
                                },
                                isLocalOnly = vm.isLocalOnly,
                                invoices = posInvoices,
                                featureFlags = featureFlags,
                                onNavigateHelp = {
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.HELP
                                }
                            )
                            AppTab.POS -> PosHubScreen(
                                vm = posVm,
                                org = currentOrg,
                                branch = branch,
                                actor = currentStaff,
                                onShowMessage = { msg ->
                                    AppErrorLogger.logIfFailureMessage(msg, source = "POS")
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                featureFlags = featureFlags,
                                activeTable = activeTable,
                                selectedOrderType = selectedOrderType,
                                onSelectOrderType = restaurantVm::selectOrderType,
                                onOpenTables = {
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.RESTAURANT
                                },
                                onSendKot = { cartLines ->
                                    val lines = cartLines.map { line ->
                                        DiningOrderLine(
                                            productId = line.productId,
                                            productName = line.productName,
                                            unitPrice = line.unitPrice,
                                            qty = line.qty,
                                            taxRatePercent = line.taxRatePercent
                                        )
                                    }
                                    val tbl = activeTable
                                    restaurantVm.dispatchKot(
                                        orderId = tbl?.activeOrderId,
                                        orderType = selectedOrderType,
                                        tableId = tbl?.id.orEmpty(),
                                        tableLabel = tbl?.label ?: selectedOrderType.replace('_', ' '),
                                        guestCount = tbl?.guestCount?.coerceAtLeast(1) ?: 1,
                                        waiterName = currentStaff.displayName,
                                        lines = lines
                                    ) { res ->
                                        res.onSuccess { tickets ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Sent ${tickets.size} KOT ticket(s) to kitchen!")
                                            }
                                        }.onFailure { err ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(err.message ?: "Unable to send KOT")
                                            }
                                        }
                                    }
                                },
                                automationSettings = automationSettings
                            )
                            AppTab.CUSTOMERS -> CustomersHubScreen(
                                vm = customerVm,
                                org = currentOrg,
                                branch = branch,
                                actor = currentStaff,
                                onShowMessage = { msg ->
                                    AppErrorLogger.logIfFailureMessage(msg, source = "CUSTOMERS")
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                automationSettings = automationSettings,
                                onOpenSettings = {
                                    currentTab = AppTab.MORE
                                    moreSubScreen = MoreSubScreen.SETTINGS
                                }
                            )
                            AppTab.STOCK -> StockHubScreen(
                                vm = inventoryVm,
                                org = currentOrg,
                                branch = branch,
                                actor = currentStaff,
                                onShowMessage = { msg ->
                                    AppErrorLogger.logIfFailureMessage(msg, source = "STOCK")
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                defaultCountryCode = automationSettings.defaultCountryCode
                            )
                            AppTab.MORE -> when (moreSubScreen) {
                                MoreSubScreen.HUB -> MoreHubScreen(
                                    org = currentOrg,
                                    branch = branch,
                                    employee = currentStaff,
                                    cloudProvider = vm.cloudProviderName,
                                    isOnline = isOnline,
                                    pendingSyncCount = pendingSyncCount,
                                    themeMode = prefs.themeMode,
                                    themePalette = prefs.themePalette,
                                    oledTrueBlack = prefs.oledTrueBlack,
                                    scanBeepEnabled = prefs.scanBeepEnabled,
                                    language = prefs.language,
                                    onThemeChange = vm::setThemeMode,
                                    onPaletteChange = vm::setThemePalette,
                                    onOledTrueBlackChange = vm::setOledTrueBlack,
                                    onScanBeepChange = vm::setScanBeepEnabled,
                                    onOpenSettings = { moreSubScreen = MoreSubScreen.SETTINGS },
                                    onOpenAudit = { moreSubScreen = MoreSubScreen.AUDIT },
                                    onOpenStaff = { moreSubScreen = MoreSubScreen.STAFF },
                                    onOpenLoyalty = { moreSubScreen = MoreSubScreen.LOYALTY },
                                    onOpenFinance = {
                                        financeInitialTab = 0
                                        moreSubScreen = MoreSubScreen.FINANCE
                                    },
                                    onOpenOperations = {
                                        opsInitialTab = 0
                                        moreSubScreen = MoreSubScreen.OPERATIONS
                                    },
                                    onOpenSyncLogs = {
                                        opsInitialTab = 1
                                        moreSubScreen = MoreSubScreen.OPERATIONS
                                    },
                                    onOpenRestaurant = { moreSubScreen = MoreSubScreen.RESTAURANT },
                                    onOpenFeatures = { moreSubScreen = MoreSubScreen.FEATURES },
                                    onOpenHelp = { moreSubScreen = MoreSubScreen.HELP },
                                    onOpenErrorLogs = { moreSubScreen = MoreSubScreen.ERROR_LOGS },
                                    errorCount = errorEntries.size,
                                    onTriggerSync = vm::triggerManualSync,
                                    onLockCounter = vm::lockCounter,
                                    onTogglePinLock = vm::setPinLockEnabled,
                                    onSignOutGoogle = onSignOutGoogle,
                                    isLocalOnly = vm.isLocalOnly,
                                    featureFlags = featureFlags
                                )
                                MoreSubScreen.HELP -> {
                                    BackHandler { moreSubScreen = MoreSubScreen.HUB }
                                    HelpHubScreen(
                                        featureFlags = featureFlags,
                                        onOpenHome = {
                                            currentTab = AppTab.HOME
                                            moreSubScreen = MoreSubScreen.HUB
                                        },
                                        onOpenPos = {
                                            currentTab = AppTab.POS
                                            moreSubScreen = MoreSubScreen.HUB
                                        },
                                        onOpenStock = {
                                            currentTab = AppTab.STOCK
                                            moreSubScreen = MoreSubScreen.HUB
                                        },
                                        onOpenCustomers = {
                                            if (AppTab.CUSTOMERS in visibleTabs) {
                                                currentTab = AppTab.CUSTOMERS
                                                moreSubScreen = MoreSubScreen.HUB
                                            } else {
                                                moreSubScreen = MoreSubScreen.FEATURES
                                            }
                                        },
                                        onOpenRestaurant = { moreSubScreen = MoreSubScreen.RESTAURANT },
                                        onOpenLoyalty = { moreSubScreen = MoreSubScreen.LOYALTY },
                                        onOpenFinance = { moreSubScreen = MoreSubScreen.FINANCE },
                                        onOpenFeatures = { moreSubScreen = MoreSubScreen.FEATURES },
                                        onOpenOperations = { moreSubScreen = MoreSubScreen.OPERATIONS },
                                        onOpenSettings = { moreSubScreen = MoreSubScreen.SETTINGS },
                                        onOpenStaff = { moreSubScreen = MoreSubScreen.STAFF }
                                    )
                                }
                                MoreSubScreen.FEATURES -> FeatureModulesScreen(
                                    actor = currentStaff,
                                    flags = featureFlags,
                                    onUpdateFlags = vm::saveFeatureFlags,
                                    onApplyPreset = vm::applyBusinessPreset,
                                    onBack = { moreSubScreen = MoreSubScreen.HUB }
                                )
                                MoreSubScreen.RESTAURANT -> RestaurantHubScreen(
                                    vm = restaurantVm,
                                    org = currentOrg,
                                    actor = currentStaff,
                                    flags = featureFlags,
                                    showHint = "restaurant_hub" !in prefs.dismissedHints,
                                    onDismissHint = { vm.dismissHint("restaurant_hub") },
                                    onOpenTableInPos = { table ->
                                        restaurantVm.selectTableForPos(table)
                                        currentTab = AppTab.POS
                                        moreSubScreen = MoreSubScreen.HUB
                                    },
                                    onShowMessage = { msg ->
                                        AppErrorLogger.logIfFailureMessage(msg, source = "RESTAURANT")
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onBack = { moreSubScreen = MoreSubScreen.HUB }
                                )
                                MoreSubScreen.OPERATIONS -> OperationsHubScreen(
                                    vm = opsVm,
                                    org = currentOrg,
                                    activeBranch = branch,
                                    actor = currentStaff,
                                    isLocalOnly = vm.isLocalOnly,
                                    isOnline = isOnline,
                                    cloudProvider = vm.cloudProviderName,
                                    onTriggerManualSync = vm::triggerManualSync,
                                    onShowMessage = { msg ->
                                        AppErrorLogger.logIfFailureMessage(msg, source = "OPERATIONS")
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onBack = { moreSubScreen = MoreSubScreen.HUB },
                                    initialTab = opsInitialTab
                                )
                                MoreSubScreen.FINANCE -> FinanceHubScreen(
                                    vm = financeVm,
                                    org = currentOrg,
                                    actor = currentStaff,
                                    onShowMessage = { msg ->
                                        AppErrorLogger.logIfFailureMessage(msg, source = "FINANCE")
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onBack = { moreSubScreen = MoreSubScreen.HUB },
                                    initialTab = financeInitialTab,
                                    defaultCountryCode = automationSettings.defaultCountryCode
                                )
                                MoreSubScreen.LOYALTY -> LoyaltyHubScreen(
                                    vm = loyaltyVm,
                                    org = currentOrg,
                                    branch = branch,
                                    actor = currentStaff,
                                    onShowMessage = { msg ->
                                        AppErrorLogger.logIfFailureMessage(msg, source = "LOYALTY")
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onBack = { moreSubScreen = MoreSubScreen.HUB }
                                )
                                MoreSubScreen.ERROR_LOGS -> ErrorLogsScreen(
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onBack = { moreSubScreen = MoreSubScreen.HUB }
                                )
                                MoreSubScreen.SETTINGS -> SettingsScreen(
                                    org = currentOrg,
                                    employee = currentStaff,
                                    themeMode = prefs.themeMode,
                                    themePalette = prefs.themePalette,
                                    oledTrueBlack = prefs.oledTrueBlack,
                                    scanBeepEnabled = prefs.scanBeepEnabled,
                                    language = prefs.language,
                                    onThemeChange = vm::setThemeMode,
                                    onPaletteChange = vm::setThemePalette,
                                    onOledTrueBlackChange = vm::setOledTrueBlack,
                                    onScanBeepChange = vm::setScanBeepEnabled,
                                    onSave = { bName, gstin, phone, addr, tax, cur, pharm, lang ->
                                        vm.saveBusinessSettings(bName, gstin, phone, addr, tax, cur, pharm, lang)
                                    },
                                    automationSettings = automationSettings,
                                    onSaveAutomationSettings = { updated ->
                                        vm.saveAutomationSettings(updated)
                                    },
                                    pinLockEnabled = featureFlags.pinLockEnabled,
                                    onTogglePinLock = vm::setPinLockEnabled,
                                    onBack = { moreSubScreen = MoreSubScreen.HUB }
                                )
                                MoreSubScreen.AUDIT -> AuditLogScreen(
                                    employee = currentStaff,
                                    logs = auditLogs,
                                    onBack = { moreSubScreen = MoreSubScreen.HUB }
                                )
                                MoreSubScreen.STAFF -> StaffScreen(
                                    actor = currentStaff,
                                    employees = employees,
                                    onAddEmployee = vm::addEmployee,
                                    onToggleActive = vm::toggleEmployeeActive,
                                    onBack = { moreSubScreen = MoreSubScreen.HUB }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
