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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.style.TextAlign
import com.example.core.auth.attemptAutoSignIn
import com.example.core.auth.findActivity
import com.example.core.auth.onGoogleSignInClicked
import com.example.core.auth.safeFirebaseAuthOrNull
import com.example.core.auth.signOutGoogle
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import kotlinx.coroutines.delay
import com.example.core.config.DockFunctionId
import com.example.core.data.DiningOrderLine
import com.example.core.data.LOCAL_ONLY_OWNER_UID
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.ThemeMode
import com.example.core.datastore.UserPrefs
import com.example.ui.components.MotionSpec
import com.example.ui.components.NexusNavDestination
import com.example.ui.components.NexusNavigationBar
import com.example.ui.components.NexusNavigationRail
import com.example.core.domain.DocStatus
import com.example.ui.components.OpenFollowUpsQueueSheet
import com.example.ui.components.rememberReducedMotion
import com.example.core.diagnostics.AppErrorLogger
import com.example.core.hardware.SoundFeedback
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import com.example.core.database.OrganisationEntity
import com.example.core.security.EmployeeRole
import com.example.ui.screens.AuditLogScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessProfileEditDialog
import com.example.ui.screens.BusinessSetupScreen
import com.example.ui.screens.BusinessSwitcherDialog
import com.example.ui.screens.CustomersHubScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeleteBusinessTwoStepDialog
import com.example.ui.screens.ErrorLogsScreen
import com.example.ui.screens.FeatureModulesScreen
import com.example.ui.screens.FinanceHubScreen
import com.example.ui.screens.HelpHubScreen
import com.example.ui.screens.LoyaltyHubScreen
import com.example.ui.screens.MoreSideDrawerOverlay
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OperationsHubScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PosHubScreen
import com.example.ui.screens.RestaurantHubScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StaffScreen
import com.example.ui.screens.StockHubScreen
import com.example.ui.screens.selectedIcon
import com.example.ui.screens.unselectedIcon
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
    FEATURES, SUPPLIERS, RESTAURANT, SETTINGS, AUDIT, STAFF, LOYALTY, FINANCE, OPERATIONS, HELP, ERROR_LOGS, PRICING_RULES
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as RetailCoreApp).container
        setContent {
            val prefsState by container.preferences.prefsFlow.collectAsStateWithLifecycle<UserPrefs?>(initialValue = null)
            val loadedPrefs = prefsState
            if (loadedPrefs == null) {
                RetailCoreTheme(darkTheme = isSystemInDarkTheme()) {
                    SplashScreen()
                }
                return@setContent
            }
            val darkTheme = when (loadedPrefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val localizedContext = remember(loadedPrefs.language) {
                val sysLang = resources.configuration.locales.get(0)?.language
                if (sysLang.equals(loadedPrefs.language.code, ignoreCase = true)) {
                    this
                } else {
                    createLocalizedContext(this, loadedPrefs.language)
                }
            }
            LaunchedEffect(loadedPrefs.scanBeepEnabled) {
                SoundFeedback.scanBeepEnabled = loadedPrefs.scanBeepEnabled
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
                    palette = loadedPrefs.themePalette,
                    oledDark = loadedPrefs.oledTrueBlack,
                    uiStyle = loadedPrefs.uiStylePreset
                ) {
                    RetailCoreRoot(
                        prefs = loadedPrefs,
                        onOnboardingDone = {
                            lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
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
    val activityContext = remember(context) { context.findActivity() ?: context }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }
    val firebaseAuth = remember { safeFirebaseAuthOrNull() }

    var currentUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth?.currentUser) }
    var checkedAutoSignIn by remember { mutableStateOf(firebaseAuth == null || firebaseAuth.currentUser != null) }
    val latestLocalOnly by rememberUpdatedState(prefs.localOnlyMode)

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) return@DisposableEffect onDispose {}
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        firebaseAuth.addAuthStateListener(listener)
        onDispose { firebaseAuth.removeAuthStateListener(listener) }
    }

    val app = context.applicationContext as RetailCoreApp

    LaunchedEffect(prefs.onboardingCompleted, prefs.localOnlyMode, firebaseAuth) {
        if (prefs.localOnlyMode || currentUser != null || firebaseAuth == null) {
            checkedAutoSignIn = true
            return@LaunchedEffect
        }
        if (prefs.onboardingCompleted && !checkedAutoSignIn) {
            val timeoutJob = scope.launch {
                delay(2_000L)
                if (!checkedAutoSignIn) checkedAutoSignIn = true
            }
            attemptAutoSignIn(
                context = activityContext,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    timeoutJob.cancel()
                    if (!latestLocalOnly) {
                        currentUser = firebaseAuth.currentUser
                    }
                    checkedAutoSignIn = true
                },
                onUnauthenticated = {
                    timeoutJob.cancel()
                    checkedAutoSignIn = true
                },
                scope = scope
            )
        }
    }

    if (!prefs.onboardingCompleted) {
        OnboardingScreen(onComplete = onOnboardingDone)
        return
    }

    if (!prefs.localOnlyMode && currentUser == null && !checkedAutoSignIn) {
        SplashScreen()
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
                currentUser = firebaseAuth?.currentUser
            },
            onContinueLocalOnly = {
                checkedAutoSignIn = true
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
            signedInUid = user?.uid,
            ownerEmail = user?.email.orEmpty(),
            ownerDisplayName = user?.displayName ?: if (isLocalOnly) "Store Owner" else "",
            onRequestGoogleSignIn = {
                onGoogleSignInClicked(
                    context = activityContext,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                        scope.launch { app.container.preferences.setLocalOnlyMode(false) }
                        currentUser = firebaseAuth?.currentUser
                    },
                    onAuthError = { msg ->
                        AppErrorLogger.logError("AUTH", msg, screenOrAction = "MultiDeviceSyncWizard")
                        android.widget.Toast.makeText(activityContext, msg, android.widget.Toast.LENGTH_LONG).show()
                    },
                    scope = scope
                )
            },
            onSignOutGoogle = {
                app.container.multiDeviceSyncEngine.stop()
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
    signedInUid: String?,
    ownerEmail: String,
    ownerDisplayName: String,
    onRequestGoogleSignIn: () -> Unit,
    onSignOutGoogle: () -> Unit
) {
    val orgLoaded by vm.orgLoaded.collectAsStateWithLifecycle()
    val organisations by vm.organisations.collectAsStateWithLifecycle()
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
    val employeesLoaded by vm.employeesLoaded.collectAsStateWithLifecycle()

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
            onSubmit = { bName, bType, brName, brCode, cur, tax, gstin, phone, addr, oName, oPin, enablePinLock ->
                vm.completeBusinessSetup(bName, bType, brName, brCode, cur, tax, gstin, phone, addr, oName, oPin, enablePinLock)
            }
        )
        return
    }

    val currentStaff = activeEmployee
    if (currentStaff == null) {
        if (!employeesLoaded) {
            SplashScreen()
            return
        }
        val hasActiveEmployee = employees.any { it.active }
        if (!hasActiveEmployee) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.widthIn(max = 380.dp)
                ) {
                    Text(
                        text = "No active staff profile found",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "This store (${currentOrg.businessName}) has no active owner or staff record on this device. Sign out or switch accounts to recover.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onSignOutGoogle) {
                        Text(if (vm.isLocalOnly) "Switch to Sign-In" else "Sign Out")
                    }
                }
            }
            return
        }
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
    val syncEngine = app.container.multiDeviceSyncEngine
    val multiDeviceSyncStatus by syncEngine.status.collectAsStateWithLifecycle()
    LaunchedEffect(currentOrg.id, signedInUid, vm.isLocalOnly) {
        if (!vm.isLocalOnly && !signedInUid.isNullOrBlank()) {
            syncEngine.startIfEnabled(currentOrg.id, signedInUid)
        } else {
            syncEngine.stop()
        }
    }
    DisposableEffect(Unit) {
        onDispose { syncEngine.stop() }
    }

    val inventoryVm: InventoryViewModel = viewModel(
        key = "${vm.ownerUid}_${currentOrg.id}",
        factory = viewModelFactory {
            initializer {
                InventoryViewModel(
                    repo = app.container.inventoryRepository,
                    orgId = currentOrg.id,
                    onProductSaved = { productId ->
                        syncEngine.enqueueAndPushProductIfEnabled(currentOrg.id, productId)
                    },
                    onStockAdjusted = { productId ->
                        syncEngine.pushMovementsForProductIfEnabled(currentOrg.id, productId)
                    }
                )
            }
        }
    )

    val customerVm: CustomerViewModel = viewModel(
        key = "cust_${vm.ownerUid}_${currentOrg.id}",
        factory = viewModelFactory {
            initializer {
                CustomerViewModel(
                    repo = app.container.customerRepository,
                    orgId = currentOrg.id,
                    onCustomerChanged = { customerId ->
                        syncEngine.enqueueAndPushCustomerIfEnabled(currentOrg.id, customerId)
                    },
                    onLedgerChanged = { customerId ->
                        syncEngine.pushLedgerForCustomerIfEnabled(currentOrg.id, customerId)
                    }
                )
            }
        }
    )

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

    val posVm: PosViewModel = viewModel(
        key = "pos_${vm.ownerUid}_${currentOrg.id}",
        factory = viewModelFactory {
            initializer {
                PosViewModel(
                    posRepo = app.container.posRepository,
                    invRepo = app.container.inventoryRepository,
                    custRepo = app.container.customerRepository,
                    orgId = currentOrg.id,
                    loyaltyRepo = app.container.loyaltyRepository,
                    pricingRulesRepo = app.container.pricingRulesRepository,
                    onHeldBillChanged = { billId ->
                        syncEngine.enqueueAndPushHeldBillIfEnabled(currentOrg.id, billId)
                    },
                    onHeldBillRemoved = { billId, status ->
                        syncEngine.enqueueAndTombstoneHeldBillIfEnabled(currentOrg.id, billId, status)
                    }
                )
            }
        }
    )
    // Observe only the boolean emptiness so adding/stepping cart items does not recompose the root shell & dock.
    val posCartIsEmptyFlow = remember(posVm) {
        posVm.cartLines.map { it.isEmpty() }.distinctUntilChanged()
    }
    val posCartIsEmpty by posCartIsEmptyFlow.collectAsStateWithLifecycle(initialValue = true)
    LaunchedEffect(automationSettings.posDefaultTaxInclusive, posCartIsEmpty) {
        if (posCartIsEmpty) {
            posVm.setTaxInclusive(automationSettings.posDefaultTaxInclusive)
        }
    }

    val activeBranchId = branch?.id ?: "default_branch"
    val financeVm: FinanceViewModel = viewModel(
        key = "fin_${vm.ownerUid}_${currentOrg.id}_$activeBranchId",
        factory = viewModelFactory {
            initializer {
                FinanceViewModel(
                    repo = app.container.financeRepository,
                    orgId = currentOrg.id,
                    branchId = activeBranchId,
                    onExpenseRecorded = { expenseId ->
                        syncEngine.enqueueAndPushExpenseIfEnabled(currentOrg.id, expenseId)
                    },
                    onExpenseDeleted = { expenseId ->
                        syncEngine.enqueueAndDeleteExpenseIfEnabled(currentOrg.id, expenseId)
                    }
                )
            }
        }
    )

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

    val visibleTabs = remember(featureFlags.creditLedger, featureFlags.loyalty) {
        buildList {
            add(AppTab.HOME)
            add(AppTab.POS)
            add(AppTab.STOCK)
            if (featureFlags.creditLedger || featureFlags.loyalty) add(AppTab.CUSTOMERS)
            add(AppTab.MORE)
        }
    }

    val pinnedDockFunctions = remember(prefs.dockItems, featureFlags) {
        DockFunctionId.resolveVisible(prefs.dockItems, featureFlags)
    }
    val pinnedDockIdSet = remember(pinnedDockFunctions) {
        pinnedDockFunctions.mapTo(mutableSetOf()) { it.id }
    }

    val navHomeLabel = stringResource(R.string.nav_home)
    val navPosLabel = stringResource(R.string.nav_pos)
    val navStockLabel = stringResource(R.string.nav_stock)
    val navCustomersLabel = stringResource(R.string.nav_customers)
    val navMoreLabel = stringResource(R.string.nav_more)
    val homeBadgeDot = pendingSyncCount > 0 && !vm.isLocalOnly

    val navDestinations = remember(
        pinnedDockFunctions,
        homeBadgeDot,
        navHomeLabel,
        navPosLabel,
        navStockLabel,
        navCustomersLabel,
        navMoreLabel
    ) {
        buildList {
            pinnedDockFunctions.forEach { fn ->
                val localizedLabel = when (fn) {
                    DockFunctionId.HOME -> navHomeLabel
                    DockFunctionId.POS -> navPosLabel
                    DockFunctionId.STOCK -> navStockLabel
                    DockFunctionId.CUSTOMERS -> navCustomersLabel
                    else -> fn.title
                }
                add(
                    NexusNavDestination(
                        id = fn.id,
                        label = localizedLabel,
                        selectedIcon = fn.selectedIcon(),
                        unselectedIcon = fn.unselectedIcon(),
                        badgeDot = (fn == DockFunctionId.HOME && homeBadgeDot)
                    )
                )
            }
            add(
                NexusNavDestination(
                    id = DockFunctionId.MORE_ID,
                    label = navMoreLabel,
                    selectedIcon = AppTab.MORE.selectedIcon,
                    unselectedIcon = AppTab.MORE.unselectedIcon
                )
            )
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var isMoreDrawerOpen by remember { mutableStateOf(false) }
    var overlaySubScreen by remember { mutableStateOf<MoreSubScreen?>(null) }
    var financeInitialTab by remember { mutableIntStateOf(0) }
    var opsInitialTab by remember { mutableIntStateOf(0) }
    var stockInitialTab by remember { mutableIntStateOf(0) }
    var stockInitialTabNonce by remember { mutableIntStateOf(0) }
    var stockInitialFilterMode by remember { mutableStateOf<String?>(null) }
    var stockInitialFilterNonce by remember { mutableIntStateOf(0) }
    var khataInitialFilterMode by remember { mutableStateOf<String?>(null) }
    var khataInitialFilterNonce by remember { mutableIntStateOf(0) }
    var posInitialTab by remember { mutableIntStateOf(0) }
    var posInitialTabNonce by remember { mutableIntStateOf(0) }
    var posInitialDocFilter by remember { mutableStateOf<String?>(null) }
    var showFollowUpsSheet by remember { mutableStateOf(false) }

    var showBusinessSwitcher by remember { mutableStateOf(false) }
    var showAddBusinessScreen by remember { mutableStateOf(false) }
    var showSyncWizard by remember { mutableStateOf(false) }
    var editingBusiness by remember { mutableStateOf<OrganisationEntity?>(null) }
    var deletingBusiness by remember { mutableStateOf<OrganisationEntity?>(null) }

    val isOwnerRole = remember(currentStaff.role) {
        EmployeeRole.fromRaw(currentStaff.role) == EmployeeRole.OWNER
    }

    LaunchedEffect(visibleTabs) {
        if (currentTab !in visibleTabs) {
            currentTab = AppTab.HOME
        }
    }

    val handleTabSelect: (String) -> Unit = remember {
        { route ->
            when (route) {
                DockFunctionId.MORE_ID -> isMoreDrawerOpen = !isMoreDrawerOpen
                DockFunctionId.HOME.id -> {
                    isMoreDrawerOpen = false
                    overlaySubScreen = null
                    currentTab = AppTab.HOME
                }
                DockFunctionId.POS.id -> {
                    isMoreDrawerOpen = false
                    overlaySubScreen = null
                    currentTab = AppTab.POS
                }
                DockFunctionId.STOCK.id -> {
                    isMoreDrawerOpen = false
                    overlaySubScreen = null
                    currentTab = AppTab.STOCK
                }
                DockFunctionId.CUSTOMERS.id -> {
                    isMoreDrawerOpen = false
                    overlaySubScreen = null
                    currentTab = AppTab.CUSTOMERS
                }
                DockFunctionId.SUPPLIERS.id -> {
                    isMoreDrawerOpen = false
                    overlaySubScreen = MoreSubScreen.SUPPLIERS
                }
                DockFunctionId.RESTAURANT.id -> {
                    isMoreDrawerOpen = false
                    overlaySubScreen = MoreSubScreen.RESTAURANT
                }
                DockFunctionId.REPORTS.id -> {
                    isMoreDrawerOpen = false
                    financeInitialTab = 0
                    overlaySubScreen = MoreSubScreen.FINANCE
                }
                DockFunctionId.LOYALTY.id -> {
                    isMoreDrawerOpen = false
                    overlaySubScreen = MoreSubScreen.LOYALTY
                }
            }
        }
    }

    val selectedNavId = remember(isMoreDrawerOpen, overlaySubScreen, currentTab, pinnedDockIdSet) {
        when {
            isMoreDrawerOpen -> DockFunctionId.MORE_ID
            overlaySubScreen == MoreSubScreen.SUPPLIERS && DockFunctionId.SUPPLIERS.id in pinnedDockIdSet ->
                DockFunctionId.SUPPLIERS.id
            overlaySubScreen == MoreSubScreen.RESTAURANT && DockFunctionId.RESTAURANT.id in pinnedDockIdSet ->
                DockFunctionId.RESTAURANT.id
            overlaySubScreen == MoreSubScreen.FINANCE && DockFunctionId.REPORTS.id in pinnedDockIdSet ->
                DockFunctionId.REPORTS.id
            overlaySubScreen == MoreSubScreen.LOYALTY && DockFunctionId.LOYALTY.id in pinnedDockIdSet ->
                DockFunctionId.LOYALTY.id
            overlaySubScreen != null -> DockFunctionId.MORE_ID
            else -> currentTab.route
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
                        selectedId = selectedNavId,
                        onSelect = handleTabSelect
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
                        selectedId = selectedNavId,
                        onSelect = handleTabSelect
                    )
                }

                val reducedMotion = rememberReducedMotion()
                val tabStateHolder = rememberSaveableStateHolder()
                Box(modifier = Modifier.weight(1f)) {
                    // Swap active tab directly to avoid double-composing two full hub screens
                    // with offscreen alpha layers alongside the dock capsule animation.
                    tabStateHolder.SaveableStateProvider(key = currentTab.route) {
                        when (currentTab) {
                                AppTab.HOME -> {
                                    // Scope Dashboard flows here so DB writes only recompose Home when visible.
                                    val valuation by inventoryVm.valuation.collectAsStateWithLifecycle()
                                    val totalPayables by inventoryVm.totalPayables.collectAsStateWithLifecycle()
                                    val expiringProducts by inventoryVm.expiringProducts.collectAsStateWithLifecycle()
                                    val totalReceivables by customerVm.totalReceivables.collectAsStateWithLifecycle()
                                    val overdueCustomerCount by customerVm.overdueCustomerCount.collectAsStateWithLifecycle()
                                    val loyaltyToday by loyaltyVm.todaySummary.collectAsStateWithLifecycle()
                                    val todaySales by posVm.todaySummary.collectAsStateWithLifecycle()
                                    val todayPaymentSplits by posVm.todayPaymentSplits.collectAsStateWithLifecycle()
                                    val todayExpensesTotal by financeVm.todayExpensesTotal.collectAsStateWithLifecycle()
                                    val posInvoices by posVm.invoices.collectAsStateWithLifecycle()
                                    val posQuotesAndOrders by posVm.quotesAndOrders.collectAsStateWithLifecycle()
                                    val oversoldProducts by inventoryVm.oversoldProducts.collectAsStateWithLifecycle()
                                    val allInventoryProducts by inventoryVm.products.collectAsStateWithLifecycle()
                                    val allPurchaseOrders by inventoryVm.purchaseOrders.collectAsStateWithLifecycle()
                                    val openFollowUpsCountFlow = remember(currentOrg.id) {
                                        app.container.activityRepository.observeOpenFollowUpCount(currentOrg.id)
                                    }
                                    val openFollowUpsCount by openFollowUpsCountFlow.collectAsStateWithLifecycle(initialValue = 0)
                                    val reorderCount = remember(allInventoryProducts) {
                                        allInventoryProducts.count { com.example.core.domain.SmartReorderHelper.isReorderCandidate(it) }
                                    }
                                    val draftDocsCount = remember(posQuotesAndOrders) {
                                        posQuotesAndOrders.count { it.docstatus == DocStatus.DRAFT.code }
                                    }
                                    val draftPosCount = remember(allPurchaseOrders) {
                                        allPurchaseOrders.count { it.docstatus == DocStatus.DRAFT.code }
                                    }
                                    DashboardScreen(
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
                                        onNavigateStock = {
                                            stockInitialTab = 0
                                            stockInitialTabNonce++
                                            currentTab = AppTab.STOCK
                                        },
                                        onNavigateCustomers = { currentTab = AppTab.CUSTOMERS },
                                        onNavigateLoyalty = { overlaySubScreen = MoreSubScreen.LOYALTY },
                                        onNavigateFinance = {
                                            financeInitialTab = 0
                                            overlaySubScreen = MoreSubScreen.FINANCE
                                        },
                                        onNavigateInsights = {
                                            financeInitialTab = 1
                                            overlaySubScreen = MoreSubScreen.FINANCE
                                        },
                                        onNavigateRestaurant = { overlaySubScreen = MoreSubScreen.RESTAURANT },
                                        onNavigateFeatures = { overlaySubScreen = MoreSubScreen.FEATURES },
                                        onNavigateSettings = { overlaySubScreen = MoreSubScreen.SETTINGS },
                                        onNavigateAudit = { overlaySubScreen = MoreSubScreen.AUDIT },
                                        onNavigateStaff = { overlaySubScreen = MoreSubScreen.STAFF },
                                        isLocalOnly = vm.isLocalOnly,
                                        invoices = posInvoices,
                                        featureFlags = featureFlags,
                                        draftDocsCount = draftDocsCount,
                                        draftPosCount = draftPosCount,
                                        oversoldCount = oversoldProducts.size,
                                        openFollowUpsCount = openFollowUpsCount,
                                        reorderCount = reorderCount,
                                        onOpenDraftDocs = {
                                            posInitialTab = 1
                                            posInitialDocFilter = "DRAFT"
                                            posInitialTabNonce++
                                            currentTab = AppTab.POS
                                        },
                                        onOpenOverdueKhata = {
                                            khataInitialFilterMode = "OVERDUE"
                                            khataInitialFilterNonce++
                                            currentTab = AppTab.CUSTOMERS
                                        },
                                        onOpenOversoldStock = {
                                            stockInitialTab = 0
                                            stockInitialTabNonce++
                                            stockInitialFilterMode = "OVERSOLD"
                                            stockInitialFilterNonce++
                                            currentTab = AppTab.STOCK
                                        },
                                        onOpenFollowUps = { showFollowUpsSheet = true },
                                        onOpenReorderStock = {
                                            stockInitialTab = 0
                                            stockInitialTabNonce++
                                            stockInitialFilterMode = "REORDER"
                                            stockInitialFilterNonce++
                                            currentTab = AppTab.STOCK
                                        },
                                        onNavigateHelp = { overlaySubScreen = MoreSubScreen.HELP }
                                    )
                                }
                                AppTab.POS -> {
                                    val selectedOrderType by restaurantVm.selectedOrderType.collectAsStateWithLifecycle()
                                    val activeTable by restaurantVm.activeTable.collectAsStateWithLifecycle()
                                    PosHubScreen(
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
                                        onOpenTables = { overlaySubScreen = MoreSubScreen.RESTAURANT },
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
                                        automationSettings = automationSettings,
                                        initialTab = posInitialTab,
                                        initialTabNonce = posInitialTabNonce,
                                        initialDocFilter = posInitialDocFilter,
                                        activityRepo = app.container.activityRepository,
                                        prefs = app.container.preferences,
                                        onOpenSettings = { overlaySubScreen = MoreSubScreen.SETTINGS },
                                        onAutoCreditSms = { customer, invoiceNo, billTotal, creditAmount, previousBalance ->
                                            scope.launch {
                                                val authoritativeBalance = runCatching {
                                                    customerVm.getCustomerBalance(customer.id)
                                                }.getOrElse { previousBalance + creditAmount }
                                                com.example.core.automation.CreditSmsDispatcher.maybeDispatchAfterCreditPurchase(
                                                    context = context,
                                                    org = currentOrg,
                                                    customer = customer,
                                                    settings = automationSettings,
                                                    invoiceNo = invoiceNo,
                                                    billTotal = billTotal,
                                                    creditAmount = creditAmount,
                                                    newTotalBalance = authoritativeBalance,
                                                    isManualKhataEntry = false,
                                                    onLogReminder = { c, amt, msg, ch, upi, st, err ->
                                                        customerVm.recordReminderEntry(c, amt, msg, ch, upi, st, err)?.id
                                                    },
                                                    onUpdateStatus = { id, st, err ->
                                                        customerVm.updateReminderStatusDetailed(id, st, err)
                                                    },
                                                    onShowMessage = { msg ->
                                                        AppErrorLogger.logIfFailureMessage(msg, source = "AUTO_SMS")
                                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                                    }
                                                )
                                            }
                                        }
                                    )
                                }
                                AppTab.CUSTOMERS -> CustomersHubScreen(
                                    vm = customerVm,
                                    org = currentOrg,
                                    branch = branch,
                                    actor = currentStaff,
                                    initialFilterMode = khataInitialFilterMode,
                                    initialFilterNonce = khataInitialFilterNonce,
                                    activityRepo = app.container.activityRepository,
                                    prefs = app.container.preferences,
                                    onShowMessage = { msg ->
                                        AppErrorLogger.logIfFailureMessage(msg, source = "CUSTOMERS")
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    automationSettings = automationSettings,
                                    onOpenSettings = { overlaySubScreen = MoreSubScreen.SETTINGS }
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
                                    defaultCountryCode = automationSettings.defaultCountryCode,
                                    initialTab = stockInitialTab,
                                    initialTabNonce = stockInitialTabNonce,
                                    initialFilterMode = stockInitialFilterMode,
                                    initialFilterNonce = stockInitialFilterNonce,
                                    negativeStockPolicy = automationSettings.negativeStockPolicy,
                                    activityRepo = app.container.activityRepository,
                                    prefs = app.container.preferences
                                )
                                AppTab.MORE -> Box(Modifier.fillMaxSize())
                        }
                    }

                    // Overlay secondary module screens with crisp fast cross-fade
                    AnimatedContent(
                        targetState = overlaySubScreen,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(50)) togetherWith fadeOut(tween(40))
                            } else {
                                fadeIn(tween(120)) togetherWith fadeOut(tween(80))
                            }
                        },
                        label = "overlay_sub_screen"
                    ) { activeOverlay ->
                        when (activeOverlay) {
                            null -> Unit
                        MoreSubScreen.HELP -> {
                            BackHandler { overlaySubScreen = null }
                            HelpHubScreen(
                                featureFlags = featureFlags,
                                onOpenHome = {
                                    overlaySubScreen = null
                                    currentTab = AppTab.HOME
                                },
                                onOpenPos = {
                                    overlaySubScreen = null
                                    currentTab = AppTab.POS
                                },
                                onOpenStock = {
                                    overlaySubScreen = null
                                    stockInitialTab = 0
                                    stockInitialTabNonce++
                                    currentTab = AppTab.STOCK
                                },
                                onOpenCustomers = {
                                    if (AppTab.CUSTOMERS in visibleTabs) {
                                        overlaySubScreen = null
                                        currentTab = AppTab.CUSTOMERS
                                    } else {
                                        overlaySubScreen = MoreSubScreen.FEATURES
                                    }
                                },
                                onOpenRestaurant = { overlaySubScreen = MoreSubScreen.RESTAURANT },
                                onOpenLoyalty = { overlaySubScreen = MoreSubScreen.LOYALTY },
                                onOpenFinance = { overlaySubScreen = MoreSubScreen.FINANCE },
                                onOpenFeatures = { overlaySubScreen = MoreSubScreen.FEATURES },
                                onOpenOperations = { overlaySubScreen = MoreSubScreen.OPERATIONS },
                                onOpenSettings = { overlaySubScreen = MoreSubScreen.SETTINGS },
                                onOpenStaff = { overlaySubScreen = MoreSubScreen.STAFF }
                            )
                        }
                        MoreSubScreen.FEATURES -> FeatureModulesScreen(
                            actor = currentStaff,
                            flags = featureFlags,
                            onUpdateFlags = vm::saveFeatureFlags,
                            onApplyPreset = vm::applyBusinessPreset,
                            onBack = { overlaySubScreen = null }
                        )
                        MoreSubScreen.SUPPLIERS -> StockHubScreen(
                            vm = inventoryVm,
                            org = currentOrg,
                            branch = branch,
                            actor = currentStaff,
                            defaultCountryCode = automationSettings.defaultCountryCode,
                            initialTab = 2,
                            initialTabNonce = 1,
                            suppliersOnlyMode = true,
                            negativeStockPolicy = automationSettings.negativeStockPolicy,
                            activityRepo = app.container.activityRepository,
                            prefs = app.container.preferences,
                            onBack = { overlaySubScreen = null },
                            onShowMessage = { msg ->
                                AppErrorLogger.logIfFailureMessage(msg, source = "SUPPLIERS")
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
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
                                overlaySubScreen = null
                                currentTab = AppTab.POS
                            },
                            onShowMessage = { msg ->
                                AppErrorLogger.logIfFailureMessage(msg, source = "RESTAURANT")
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { overlaySubScreen = null }
                        )
                        MoreSubScreen.OPERATIONS -> {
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
                            OperationsHubScreen(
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
                            onBack = { overlaySubScreen = null },
                            initialTab = opsInitialTab,
                            syncStatus = multiDeviceSyncStatus,
                            onOpenSyncWizard = { showSyncWizard = true },
                            onRunFullSync = {
                                scope.launch {
                                    syncEngine.runDeltaSync(currentOrg.id)
                                        .onSuccess {
                                            val mode = if (it.lastSyncMode == "DELTA") "Delta synced" else "Synced"
                                            snackbarHostState.showSnackbar(
                                                "$mode ${it.lastProductsSynced} items, ${it.lastSalesSynced} sales, ${it.lastHeldBillsSynced} held bills, ${it.lastCustomersSynced} customers, ${it.lastLedgerSynced} khata, ${it.lastExpensesSynced} expenses"
                                            )
                                        }
                                        .onFailure { err ->
                                            snackbarHostState.showSnackbar(err.message ?: "Sync failed")
                                        }
                                }
                            },
                            onCopyShopCode = { code ->
                                com.example.ui.screens.copyShopCodeToClipboard(context, code)
                                scope.launch { snackbarHostState.showSnackbar("Shop code $code copied") }
                            }
                        )
                        }
                        MoreSubScreen.FINANCE -> FinanceHubScreen(
                            vm = financeVm,
                            org = currentOrg,
                            actor = currentStaff,
                            onShowMessage = { msg ->
                                AppErrorLogger.logIfFailureMessage(msg, source = "FINANCE")
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { overlaySubScreen = null },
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
                            onBack = { overlaySubScreen = null }
                        )
                        MoreSubScreen.ERROR_LOGS -> ErrorLogsScreen(
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { overlaySubScreen = null }
                        )
                        MoreSubScreen.SETTINGS -> SettingsScreen(
                            org = currentOrg,
                            employee = currentStaff,
                            themeMode = prefs.themeMode,
                            themePalette = prefs.themePalette,
                            uiStylePreset = prefs.uiStylePreset,
                            oledTrueBlack = prefs.oledTrueBlack,
                            scanBeepEnabled = prefs.scanBeepEnabled,
                            thermalPaperWidthChars = prefs.thermalPaperWidthChars,
                            dockItems = prefs.dockItems,
                            language = prefs.language,
                            onThemeChange = vm::setThemeMode,
                            onPaletteChange = vm::setThemePalette,
                            onUiStyleChange = vm::setUiStylePreset,
                            onOledTrueBlackChange = vm::setOledTrueBlack,
                            onScanBeepChange = vm::setScanBeepEnabled,
                            onThermalPaperWidthChange = vm::setThermalPaperWidthChars,
                            onDockItemsChange = vm::setDockItems,
                            onResetDockItems = vm::resetDockItems,
                            onSave = { bName, gstin, phone, addr, tax, cur, pharm, lang ->
                                vm.saveBusinessSettings(bName, gstin, phone, addr, tax, cur, pharm, lang)
                            },
                            automationSettings = automationSettings,
                            onSaveAutomationSettings = { updated ->
                                vm.saveAutomationSettings(updated)
                            },
                            pinLockEnabled = featureFlags.pinLockEnabled,
                            onTogglePinLock = vm::setPinLockEnabled,
                            onUpdateOwnerPin = { newPin, enableLock -> vm.updateOwnerPin(newPin, enableLock) },
                            businessCount = organisations.size,
                            onOpenBusinessSwitcher = { showBusinessSwitcher = true },
                            onOpenEditBusiness = { editingBusiness = currentOrg },
                            onOpenDeleteBusiness = { deletingBusiness = currentOrg },
                            featureFlags = featureFlags,
                            isLocalOnly = vm.isLocalOnly,
                            errorCount = errorEntries.size,
                            pendingSyncCount = pendingSyncCount,
                            onOpenFeatures = { overlaySubScreen = MoreSubScreen.FEATURES },
                            onOpenStaff = { overlaySubScreen = MoreSubScreen.STAFF },
                            onOpenAudit = { overlaySubScreen = MoreSubScreen.AUDIT },
                            onOpenOperations = {
                                opsInitialTab = 0
                                overlaySubScreen = MoreSubScreen.OPERATIONS
                            },
                            onOpenLoyalty = { overlaySubScreen = MoreSubScreen.LOYALTY },
                            onOpenPricingRules = { overlaySubScreen = MoreSubScreen.PRICING_RULES },
                            onOpenHelp = { overlaySubScreen = MoreSubScreen.HELP },
                            onOpenErrorLogs = { overlaySubScreen = MoreSubScreen.ERROR_LOGS },
                            onLockCounter = { vm.lockCounter() },
                            onSignOut = { onSignOutGoogle() },
                            onBack = { overlaySubScreen = null }
                        )
                        MoreSubScreen.PRICING_RULES -> {
                            val pricingRulesVm: com.example.ui.viewmodel.PricingRulesViewModel = viewModel(
                                key = "prule_${vm.ownerUid}_${currentOrg.id}",
                                factory = viewModelFactory {
                                    initializer {
                                        com.example.ui.viewmodel.PricingRulesViewModel(
                                            rulesRepo = app.container.pricingRulesRepository,
                                            invRepo = app.container.inventoryRepository,
                                            orgId = currentOrg.id
                                        )
                                    }
                                }
                            )
                            com.example.ui.screens.PricingRulesScreen(
                                vm = pricingRulesVm,
                                org = currentOrg,
                                branch = branch,
                                actor = currentStaff,
                                onShowMessage = { msg ->
                                    AppErrorLogger.logIfFailureMessage(msg, source = "PRICING_RULES")
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { overlaySubScreen = null }
                            )
                        }
                        MoreSubScreen.AUDIT -> AuditLogScreen(
                            employee = currentStaff,
                            logs = auditLogs,
                            onBack = { overlaySubScreen = null }
                        )
                        MoreSubScreen.STAFF -> StaffScreen(
                            actor = currentStaff,
                            employees = employees,
                            onAddEmployee = vm::addEmployee,
                            onToggleActive = vm::toggleEmployeeActive,
                            onBack = { overlaySubScreen = null }
                        )
                    }
                    }
                }
            }
        }

        // Compact floating menu triggered by the "More" tab (unpinned main pages + Settings)
        MoreSideDrawerOverlay(
            visible = isMoreDrawerOpen,
            featureFlags = featureFlags,
            activeItemKey = overlaySubScreen?.name ?: currentTab.name,
            pinnedDockIds = pinnedDockIdSet,
            useRailAnchor = useRail,
            onDismiss = { isMoreDrawerOpen = false },
            onOpenHome = {
                isMoreDrawerOpen = false
                overlaySubScreen = null
                currentTab = AppTab.HOME
            },
            onOpenPos = {
                isMoreDrawerOpen = false
                overlaySubScreen = null
                currentTab = AppTab.POS
            },
            onOpenStock = {
                isMoreDrawerOpen = false
                overlaySubScreen = null
                currentTab = AppTab.STOCK
            },
            onOpenCustomers = {
                isMoreDrawerOpen = false
                overlaySubScreen = null
                currentTab = AppTab.CUSTOMERS
            },
            onOpenRestaurant = {
                isMoreDrawerOpen = false
                overlaySubScreen = MoreSubScreen.RESTAURANT
            },
            onOpenSuppliers = {
                isMoreDrawerOpen = false
                overlaySubScreen = MoreSubScreen.SUPPLIERS
            },
            onOpenReports = {
                isMoreDrawerOpen = false
                financeInitialTab = 0
                overlaySubScreen = MoreSubScreen.FINANCE
            },
            onOpenLoyalty = {
                isMoreDrawerOpen = false
                overlaySubScreen = MoreSubScreen.LOYALTY
            },
            onOpenSettings = {
                isMoreDrawerOpen = false
                overlaySubScreen = MoreSubScreen.SETTINGS
            }
        )

        if (showFollowUpsSheet) {
            OpenFollowUpsQueueSheet(
                orgId = currentOrg.id,
                activityRepo = app.container.activityRepository,
                scope = scope,
                onDismiss = { showFollowUpsSheet = false },
                onShowMessage = { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            )
        }

        if (showSyncWizard) {
            com.example.ui.screens.MultiDeviceSyncWizardSheet(
                engine = syncEngine,
                org = currentOrg,
                userUid = signedInUid,
                userEmail = ownerEmail,
                userDisplayName = ownerDisplayName.ifBlank { currentStaff.displayName },
                isLocalOnly = vm.isLocalOnly,
                onRequestGoogleSignIn = onRequestGoogleSignIn,
                onJoinedOrg = { joined ->
                    vm.switchBusiness(joined.id) {
                        overlaySubScreen = null
                        currentTab = AppTab.HOME
                    }
                },
                onShowMessage = { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                onDismiss = { showSyncWizard = false }
            )
        }

        if (showAddBusinessScreen) {
            BackHandler { showAddBusinessScreen = false }
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showAddBusinessScreen = false }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cancel adding business")
                        }
                        Text(
                            text = "Add Another Business",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    HorizontalDivider()
                    Box(modifier = Modifier.weight(1f)) {
                        BusinessSetupScreen(
                            ownerEmail = ownerEmail,
                            defaultOwnerName = ownerDisplayName.ifBlank { currentStaff.displayName },
                            isBusy = busy,
                            errorBanner = feedback?.takeIf { it.isError }?.text,
                            onSubmit = { bName, bType, brName, brCode, cur, tax, gstin, phone, addr, oName, oPin, enablePinLock ->
                                vm.completeBusinessSetup(
                                    businessName = bName,
                                    businessType = bType,
                                    branchName = brName,
                                    branchCode = brCode,
                                    currencyCode = cur,
                                    taxScheme = tax,
                                    gstin = gstin,
                                    phone = phone,
                                    address = addr,
                                    ownerName = oName,
                                    ownerPin = oPin,
                                    enablePinLock = enablePinLock,
                                    onCreated = {
                                        showAddBusinessScreen = false
                                        overlaySubScreen = null
                                        currentTab = AppTab.HOME
                                    }
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (showBusinessSwitcher) {
        BusinessSwitcherDialog(
            organisations = organisations,
            activeOrgId = currentOrg.id,
            isOwner = isOwnerRole,
            isLocalOnly = vm.isLocalOnly,
            onSelectBusiness = { selected ->
                showBusinessSwitcher = false
                if (selected.id != currentOrg.id) {
                    vm.switchBusiness(selected.id) {
                        overlaySubScreen = null
                        currentTab = AppTab.HOME
                    }
                }
            },
            onAddBusiness = {
                showBusinessSwitcher = false
                showAddBusinessScreen = true
            },
            onEditBusiness = { target ->
                showBusinessSwitcher = false
                editingBusiness = target
            },
            onDeleteBusiness = { target ->
                showBusinessSwitcher = false
                deletingBusiness = target
            },
            onDismiss = { showBusinessSwitcher = false }
        )
    }

    editingBusiness?.let { target ->
        BusinessProfileEditDialog(
            org = target,
            onSave = { bName, bType, gstin, phone, addr, tax, cur, pharm, lang ->
                editingBusiness = null
                vm.saveBusinessSettings(
                    businessName = bName,
                    gstin = gstin,
                    phone = phone,
                    address = addr,
                    taxScheme = tax,
                    currencyCode = cur,
                    pharmacyMode = pharm,
                    language = lang,
                    businessType = bType,
                    targetOrg = target
                )
            },
            onDismiss = { editingBusiness = null }
        )
    }

    deletingBusiness?.let { target ->
        DeleteBusinessTwoStepDialog(
            org = target,
            isLocalOnly = vm.isLocalOnly,
            remainingBusinessCount = (organisations.size - 1).coerceAtLeast(0),
            onConfirmDelete = {
                deletingBusiness = null
                vm.deleteBusiness(target) { nextOrgId ->
                    overlaySubScreen = null
                    isMoreDrawerOpen = false
                    if (nextOrgId.isNotEmpty()) {
                        currentTab = AppTab.HOME
                    }
                }
            },
            onDismiss = { deletingBusiness = null }
        )
    }
}
