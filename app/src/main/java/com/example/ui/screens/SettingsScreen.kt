package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.automation.UpiLinkBuilder
import com.example.core.config.AutomationSettings
import com.example.core.config.DockFunctionId
import com.example.core.config.FeatureFlags
import com.example.core.config.NegativeStockPolicy
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.ThemeMode
import com.example.core.datastore.ThemePalette
import com.example.core.datastore.UiStylePreset
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormSectionCard
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.InsetSectionHeader
import com.example.ui.components.NexusGliderTabItem
import com.example.ui.components.NexusGliderTabs
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusSegmentedControl
import com.example.ui.components.NexusTextField
import com.example.ui.components.ThemeSwatchCarousel
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.styleTokensFor

@Composable
fun SettingsScreen(
    org: OrganisationEntity,
    employee: EmployeeEntity,
    themeMode: ThemeMode,
    themePalette: ThemePalette = ThemePalette.WARM_CERAMIC,
    uiStylePreset: UiStylePreset = UiStylePreset.SOFT_BORDERLESS,
    oledTrueBlack: Boolean = false,
    scanBeepEnabled: Boolean = true,
    thermalPaperWidthChars: Int = 32,
    dockItems: List<String> = DockFunctionId.DEFAULT_ORDER,
    language: AppLanguage,
    onThemeChange: (ThemeMode) -> Unit,
    onPaletteChange: (ThemePalette) -> Unit = {},
    onUiStyleChange: (UiStylePreset) -> Unit = {},
    onOledTrueBlackChange: (Boolean) -> Unit = {},
    onScanBeepChange: (Boolean) -> Unit = {},
    onThermalPaperWidthChange: (Int) -> Unit = {},
    onDockItemsChange: (List<String>) -> Unit = {},
    onResetDockItems: () -> Unit = {},
    onSave: (
        businessName: String,
        gstin: String,
        phone: String,
        address: String,
        taxScheme: String,
        currencyCode: String,
        pharmacyMode: Boolean,
        language: AppLanguage
    ) -> Unit,
    automationSettings: AutomationSettings = AutomationSettings(),
    onSaveAutomationSettings: (AutomationSettings) -> Unit = {},
    pinLockEnabled: Boolean = true,
    onTogglePinLock: (Boolean) -> Unit = {},
    onUpdateOwnerPin: (newPin: String, enableLockAfterSave: Boolean) -> Unit = { _, _ -> },
    businessCount: Int = 1,
    onOpenBusinessSwitcher: () -> Unit = {},
    onOpenEditBusiness: () -> Unit = {},
    onOpenDeleteBusiness: () -> Unit = {},
    featureFlags: FeatureFlags = FeatureFlags(),
    isLocalOnly: Boolean = false,
    errorCount: Int = 0,
    pendingSyncCount: Int = 0,
    onOpenFeatures: () -> Unit = {},
    onOpenStaff: () -> Unit = {},
    onOpenAudit: () -> Unit = {},
    onOpenOperations: () -> Unit = {},
    onOpenLoyalty: () -> Unit = {},
    onOpenPricingRules: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onOpenErrorLogs: () -> Unit = {},
    onLockCounter: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val role = remember(employee.role) { EmployeeRole.fromRaw(employee.role) }
    val canEdit = remember(role) { RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS) }
    val reducedMotion = rememberReducedMotion()
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Store, 1 = Rules, 2 = SMS, 3 = Look, 4 = Admin

    val adminBadgeCount = errorCount + if (!isLocalOnly) pendingSyncCount else 0
    val tabItems = remember(adminBadgeCount) {
        listOf(
            NexusGliderTabItem("Store", testTag = "settings_tab_store"),
            NexusGliderTabItem("Rules", testTag = "settings_tab_rules"),
            NexusGliderTabItem("SMS", testTag = "settings_tab_sms"),
            NexusGliderTabItem("Look", testTag = "settings_tab_appearance"),
            NexusGliderTabItem(
                label = "Admin",
                badgeCount = adminBadgeCount,
                testTag = "settings_tab_admin"
            )
        )
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(activeTab) {
        scrollState.scrollTo(0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SubScreenHeader(title = stringResource(R.string.settings_title), onBack = onBack)

                NexusGliderTabs(
                    items = tabItems,
                    selectedIndex = activeTab,
                    onSelect = { activeTab = it }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val dur = if (reducedMotion) 0 else 150
                    fadeIn(tween(dur)) togetherWith fadeOut(tween(if (reducedMotion) 0 else 90))
                },
                label = "settings_tabs"
            ) { tab ->
                when (tab) {
                    1 -> RulesSettingsTab(
                        org = org,
                        canEdit = canEdit,
                        automationSettings = automationSettings,
                        featureFlags = featureFlags,
                        thermalPaperWidthChars = thermalPaperWidthChars,
                        onThermalPaperWidthChange = onThermalPaperWidthChange,
                        onSaveAutomationSettings = onSaveAutomationSettings,
                        onOpenFeatures = onOpenFeatures,
                        onOpenPricingRules = onOpenPricingRules
                    )

                    2 -> SmsSettingsTab(
                        org = org,
                        canEdit = canEdit,
                        automationSettings = automationSettings,
                        onSaveAutomationSettings = onSaveAutomationSettings
                    )

                    3 -> AppearanceSettingsTab(
                        themeMode = themeMode,
                        themePalette = themePalette,
                        uiStylePreset = uiStylePreset,
                        oledTrueBlack = oledTrueBlack,
                        scanBeepEnabled = scanBeepEnabled,
                        dockItems = dockItems,
                        featureFlags = featureFlags,
                        language = language,
                        onThemeChange = onThemeChange,
                        onPaletteChange = onPaletteChange,
                        onUiStyleChange = onUiStyleChange,
                        onOledTrueBlackChange = onOledTrueBlackChange,
                        onScanBeepChange = onScanBeepChange,
                        onDockItemsChange = onDockItemsChange,
                        onResetDockItems = onResetDockItems,
                        onApplyLanguage = { newLang ->
                            onSave(
                                org.businessName, org.gstin, org.phone, org.address,
                                org.taxScheme, org.currencyCode, org.pharmacyMode, newLang
                            )
                        }
                    )

                    4 -> AdminSettingsTab(
                        featureFlags = featureFlags,
                        isLocalOnly = isLocalOnly,
                        pinLockEnabled = pinLockEnabled,
                        errorCount = errorCount,
                        pendingSyncCount = pendingSyncCount,
                        onOpenFeatures = onOpenFeatures,
                        onOpenOperations = onOpenOperations,
                        onOpenLoyalty = onOpenLoyalty,
                        onOpenStaff = onOpenStaff,
                        onOpenAudit = onOpenAudit,
                        onOpenHelp = onOpenHelp,
                        onOpenErrorLogs = onOpenErrorLogs,
                        onLockCounter = onLockCounter,
                        onSignOut = onSignOut
                    )

                    else -> StoreSettingsTab(
                        org = org,
                        role = role,
                        canEdit = canEdit,
                        ownerHasPin = employee.pinHash.isNotBlank(),
                        language = language,
                        automationSettings = automationSettings,
                        pinLockEnabled = pinLockEnabled,
                        businessCount = businessCount,
                        onTogglePinLock = onTogglePinLock,
                        onUpdateOwnerPin = onUpdateOwnerPin,
                        onSave = onSave,
                        onSaveAutomationSettings = onSaveAutomationSettings,
                        onOpenBusinessSwitcher = onOpenBusinessSwitcher,
                        onOpenEditBusiness = onOpenEditBusiness,
                        onOpenDeleteBusiness = onOpenDeleteBusiness
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun StoreSettingsTab(
    org: OrganisationEntity,
    role: EmployeeRole,
    canEdit: Boolean,
    ownerHasPin: Boolean,
    language: AppLanguage,
    automationSettings: AutomationSettings,
    pinLockEnabled: Boolean,
    businessCount: Int,
    onTogglePinLock: (Boolean) -> Unit,
    onUpdateOwnerPin: (newPin: String, enableLockAfterSave: Boolean) -> Unit,
    onSave: (String, String, String, String, String, String, Boolean, AppLanguage) -> Unit,
    onSaveAutomationSettings: (AutomationSettings) -> Unit,
    onOpenBusinessSwitcher: () -> Unit,
    onOpenEditBusiness: () -> Unit,
    onOpenDeleteBusiness: () -> Unit
) {
    if (!canEdit) {
        AccessRestrictedCard(
            description = "Store tax, GSTIN, UPI, and pharmacy settings require Owner / Admin access."
        )
        return
    }

    val semantics = LocalNexusSemanticColors.current
    var businessName by remember(org) { mutableStateOf(org.businessName) }
    var gstin by remember(org) { mutableStateOf(org.gstin) }
    var phone by remember(org) { mutableStateOf(org.phone) }
    var address by remember(org) { mutableStateOf(org.address) }
    var taxScheme by remember(org) { mutableStateOf(org.taxScheme) }
    var currencyCode by remember(org) { mutableStateOf(org.currencyCode) }
    var pharmacyMode by remember(org) { mutableStateOf(org.pharmacyMode) }
    var upiVpa by remember(automationSettings) { mutableStateOf(automationSettings.upiVpa) }
    var upiPayeeName by remember(automationSettings, org.businessName) {
        mutableStateOf(automationSettings.upiPayeeName.ifBlank { org.businessName })
    }
    var showPinDialog by remember { mutableStateOf(false) }
    var enableLockOnPinSave by remember { mutableStateOf(false) }

    val upiInvalid = upiVpa.isNotBlank() && !UpiLinkBuilder.isValidVpa(upiVpa)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. UPI & Payments
        FormSectionCard(
            icon = Icons.Rounded.QrCode2,
            title = "Store UPI ID & QR Payments",
            subtitle = "Used for POS checkout QR codes, Open Payment App button, and payment reminders"
        ) {
            NexusTextField(
                value = upiVpa,
                onValueChange = { upiVpa = it.trim() },
                label = "Your UPI ID (VPA)",
                infoText = "Enter your personal or merchant UPI ID (GPay, PhonePe, Paytm, BHIM). Example: myshop@okaxis",
                infoExample = "myshop@okaxis",
                isError = upiInvalid,
                leadingIcon = Icons.Rounded.QrCode2,
                inputTestTag = "settings_upi_vpa_input",
                modifier = Modifier.fillMaxWidth()
            )
            if (upiInvalid) {
                DuplicateWarningBadge(message = "Enter a valid UPI ID containing '@' (example: shop@okhdfcbank).")
            }
            NexusTextField(
                value = upiPayeeName,
                onValueChange = { upiPayeeName = it },
                label = "UPI Payee Name",
                infoText = "Name displayed inside GPay, PhonePe, or Paytm when customers pay you.",
                infoExample = businessName.ifBlank { "Sharma Mart" },
                inputTestTag = "settings_upi_payee_input",
                modifier = Modifier.fillMaxWidth()
            )
            NexusPrimaryButton(
                text = "Save UPI ID",
                leadingIcon = Icons.Rounded.Save,
                enabled = !upiInvalid,
                onClick = {
                    onSaveAutomationSettings(
                        automationSettings.copy(
                            upiVpa = upiVpa.trim(),
                            upiPayeeName = upiPayeeName.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("settings_save_upi_button")
            )
        }

        // 2. Business Profile & Tax
        FormSectionCard(
            icon = Icons.Rounded.Storefront,
            title = "Business Profile & Tax",
            subtitle = "Shown on printed bills, PDF invoices, and credit reminders"
        ) {
            NexusTextField(
                value = businessName,
                onValueChange = { businessName = it },
                label = stringResource(R.string.setup_business_name),
                infoText = "Your store or restaurant name displayed on printed bills, PDFs, and dashboard headers.",
                infoExample = "Sharma Fresh Mart",
                leadingIcon = Icons.Rounded.Business,
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = gstin,
                onValueChange = { gstin = it.uppercase().take(32) },
                label = stringResource(R.string.setup_gstin),
                infoText = "Optional tax registration ID (GSTIN / VAT / EIN) included on customer tax invoices.",
                infoExample = "27ABCDE1234F1Z5",
                leadingIcon = Icons.Rounded.ReceiptLong,
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = phone,
                onValueChange = { phone = it.take(18) },
                label = stringResource(R.string.setup_phone),
                infoText = "Store contact number shown on receipts and outgoing payment reminders.",
                infoExample = "+91 98765 43210",
                leadingIcon = Icons.Rounded.Phone,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = address,
                onValueChange = { address = it.take(250) },
                label = stringResource(R.string.setup_address),
                infoText = "Full store street address printed on invoices, credit statements, and purchase orders.",
                infoExample = "12 Market Lane, Near City Plaza",
                leadingIcon = Icons.Rounded.LocationOn,
                singleLine = false,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Tax Scheme",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("GST", "VAT", "SALES_TAX", "NONE").forEach { scheme ->
                    CapsuleFilterChip(
                        label = scheme.replace("_", " "),
                        selected = taxScheme == scheme,
                        onClick = { taxScheme = scheme }
                    )
                }
            }
            Text(
                text = "Currency",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("INR", "USD", "EUR", "GBP", "AED").forEach { cur ->
                    CapsuleFilterChip(
                        label = cur,
                        selected = currencyCode == cur,
                        onClick = { currencyCode = cur }
                    )
                }
            }
        }

        // 3. Counter Security & Modes
        FormSectionCard(
            icon = Icons.Rounded.Security,
            title = "App Lock & Modes",
            subtitle = "Optional staff PIN lock and pharmacy batch compliance"
        ) {
            SettingsSwitchRow(
                title = "App Lock (Staff PIN)",
                description = when {
                    pinLockEnabled -> "Requires a 4–6 digit PIN when opening or locking the app."
                    ownerHasPin -> "Turned off. App opens directly to your workspace."
                    else -> "Turned off. Toggle on to create a PIN and lock the app."
                },
                checked = pinLockEnabled,
                onCheckedChange = { enable ->
                    if (enable && !ownerHasPin) {
                        enableLockOnPinSave = true
                        showPinDialog = true
                    } else {
                        onTogglePinLock(enable)
                    }
                },
                switchTestTag = "settings_pin_lock_switch"
            )
            Surface(
                onClick = {
                    enableLockOnPinSave = false
                    showPinDialog = true
                },
                shape = RoundedCornerShape(NexusRadius.md),
                color = semantics.tonalSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_set_pin_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (ownerHasPin) "Change App Lock PIN" else "Create App Lock PIN",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))
            SettingsSwitchRow(
                title = stringResource(R.string.settings_pharmacy_mode),
                description = "Enables batch/expiry alerts, expired-stock block & Schedule H/H1 dispense register.",
                checked = pharmacyMode,
                onCheckedChange = { pharmacyMode = it }
            )
            Spacer(Modifier.height(2.dp))
            NexusPrimaryButton(
                text = stringResource(R.string.settings_save),
                leadingIcon = Icons.Rounded.Save,
                enabled = !upiInvalid,
                onClick = {
                    onSave(businessName, gstin, phone, address, taxScheme, currencyCode, pharmacyMode, language)
                    if (upiVpa.trim() != automationSettings.upiVpa || upiPayeeName.trim() != automationSettings.upiPayeeName) {
                        onSaveAutomationSettings(
                            automationSettings.copy(
                                upiVpa = upiVpa.trim(),
                                upiPayeeName = upiPayeeName.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("settings_save_button")
            )
        }

        // 4. Business Management (Owner only)
        if (role == EmployeeRole.OWNER) {
            FormSectionCard(
                icon = Icons.Rounded.Business,
                title = "Business Management",
                subtitle = "$businessCount business${if (businessCount == 1) "" else "es"} configured on this workspace"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onOpenBusinessSwitcher,
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = semantics.tonalSurface,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_switch_business_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Switch / Add", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        }
                    }
                    Surface(
                        onClick = onOpenEditBusiness,
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = semantics.tonalSurface,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_edit_business_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Profile", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        }
                    }
                }
                Button(
                    onClick = onOpenDeleteBusiness,
                    shape = RoundedCornerShape(NexusRadius.md),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_delete_business_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete '${org.businessName}'")
                }
            }
        }
    }

    if (showPinDialog) {
        SetAppLockPinDialog(
            title = when {
                enableLockOnPinSave -> "Create PIN to Enable App Lock"
                ownerHasPin -> "Change App Lock PIN"
                else -> "Create App Lock PIN"
            },
            confirmLabel = if (enableLockOnPinSave) "Save & Turn On" else "Save PIN",
            onConfirm = { newPin ->
                showPinDialog = false
                onUpdateOwnerPin(newPin, enableLockOnPinSave)
            },
            onDismiss = { showPinDialog = false }
        )
    }
}

private fun currencySymbolFor(currencyCode: String): String = when (currencyCode) {
    "INR" -> "₹"
    "USD" -> "$"
    "EUR" -> "€"
    "GBP" -> "£"
    "AED" -> "AED "
    else -> "$currencyCode "
}

@Composable
private fun RulesSettingsTab(
    org: OrganisationEntity,
    canEdit: Boolean,
    automationSettings: AutomationSettings,
    featureFlags: FeatureFlags,
    thermalPaperWidthChars: Int,
    onThermalPaperWidthChange: (Int) -> Unit,
    onSaveAutomationSettings: (AutomationSettings) -> Unit,
    onOpenFeatures: () -> Unit,
    onOpenPricingRules: () -> Unit
) {
    if (!canEdit) {
        AccessRestrictedCard(
            description = "POS defaults, stock policies, and overdue fee rules require Owner / Admin access."
        )
        return
    }

    val semantics = LocalNexusSemanticColors.current
    val currencySymbol = remember(org.currencyCode) { currencySymbolFor(org.currencyCode) }
    var showAutomationDetails by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FeaturePreferencesCard(
            featureFlags = featureFlags,
            current = automationSettings,
            thermalPaperWidthChars = thermalPaperWidthChars,
            onThermalPaperWidthChange = onThermalPaperWidthChange,
            onSave = onSaveAutomationSettings,
            onOpenFeatureModules = onOpenFeatures,
            onOpenPricingRules = onOpenPricingRules
        )

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = { showAutomationDetails = !showAutomationDetails },
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("settings_toggle_automation_section")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Overdue Fees & Reminder Templates", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Country code +${automationSettings.defaultCountryCode} · Late fees, cooldown & due templates",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            if (showAutomationDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showAutomationDetails) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showAutomationDetails,
                    enter = expandVertically(tween(180)) + fadeIn(tween(160)),
                    exit = shrinkVertically(tween(140)) + fadeOut(tween(100))
                ) {
                    Box(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                        AutomationSettingsSection(
                            businessName = org.businessName,
                            currencySymbol = currencySymbol,
                            current = automationSettings,
                            onSave = onSaveAutomationSettings,
                            showUpiSection = false,
                            overrideUpiVpa = automationSettings.upiVpa,
                            overrideUpiPayeeName = automationSettings.upiPayeeName.ifBlank { org.businessName }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmsSettingsTab(
    org: OrganisationEntity,
    canEdit: Boolean,
    automationSettings: AutomationSettings,
    onSaveAutomationSettings: (AutomationSettings) -> Unit
) {
    if (!canEdit) {
        AccessRestrictedCard(
            description = "Messaging services, auto balance SMS, and preset templates require Owner / Admin access."
        )
        return
    }

    val currencySymbol = remember(org.currencyCode) { currencySymbolFor(org.currencyCode) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CreditSmsSettingsCard(
            businessName = org.businessName,
            currencyCode = org.currencyCode,
            currencySymbol = currencySymbol,
            current = automationSettings,
            shopPhone = org.phone,
            onSave = onSaveAutomationSettings
        )
    }
}

@Composable
private fun AppearanceSettingsTab(
    themeMode: ThemeMode,
    themePalette: ThemePalette,
    uiStylePreset: UiStylePreset,
    oledTrueBlack: Boolean,
    scanBeepEnabled: Boolean,
    dockItems: List<String>,
    featureFlags: FeatureFlags,
    language: AppLanguage,
    onThemeChange: (ThemeMode) -> Unit,
    onPaletteChange: (ThemePalette) -> Unit,
    onUiStyleChange: (UiStylePreset) -> Unit,
    onOledTrueBlackChange: (Boolean) -> Unit,
    onScanBeepChange: (Boolean) -> Unit,
    onDockItemsChange: (List<String>) -> Unit,
    onResetDockItems: () -> Unit,
    onApplyLanguage: (AppLanguage) -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val previewDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FormSectionCard(
            icon = Icons.Rounded.Palette,
            title = stringResource(R.string.settings_theme),
            subtitle = "12 live color palettes & 4 surface styles"
        ) {
            NexusSegmentedControl(
                options = listOf(
                    ThemeMode.SYSTEM to "Automatic",
                    ThemeMode.LIGHT to "Light",
                    ThemeMode.DARK to "Dark"
                ),
                selectedOption = themeMode,
                onSelect = onThemeChange,
                testTagPrefix = "settings_theme_mode"
            )
            HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))
            Text(
                text = "Color Palette (${ThemePalette.entries.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            ThemeSwatchCarousel(
                selected = themePalette,
                darkTheme = previewDark,
                oledDark = oledTrueBlack,
                onSelect = onPaletteChange
            )
            HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))
            Text(
                text = "Surface Style",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UiStylePreset.entries.forEach { preset ->
                    val tokens = remember(preset) { styleTokensFor(preset) }
                    val isSelected = preset == uiStylePreset
                    Surface(
                        onClick = { onUiStyleChange(preset) },
                        shape = RoundedCornerShape(tokens.cornerMd),
                        color = if (isSelected) {
                            androidx.compose.ui.graphics.lerp(
                                MaterialTheme.colorScheme.surface,
                                MaterialTheme.colorScheme.primaryContainer,
                                0.55f
                            )
                        } else semantics.tonalSurface,
                        shadowElevation = if (isSelected) 3.dp else 1.dp,
                        modifier = Modifier
                            .width(116.dp)
                            .heightIn(min = 78.dp)
                            .testTag("settings_style_${preset.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(tokens.cornerSm),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = tokens.cardElevation,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(if (isSelected) 0.72f else 0.48f)
                                            .height(5.dp)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                                RoundedCornerShape(tokens.cornerSm)
                                            )
                                    )
                                }
                            }
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = preset.tagline,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))
            SettingsSwitchRow(
                title = stringResource(R.string.settings_oled_black),
                description = stringResource(R.string.settings_oled_black_desc),
                checked = oledTrueBlack,
                onCheckedChange = onOledTrueBlackChange,
                switchTestTag = "settings_oled_black_switch"
            )
        }

        DockCustomizationCard(
            dockItems = dockItems,
            featureFlags = featureFlags,
            onUpdateDockItems = onDockItemsChange,
            onResetDefault = onResetDockItems
        )

        FormSectionCard(
            icon = Icons.Rounded.Language,
            title = "Feedback & Language",
            subtitle = "Scanner tone and app display language"
        ) {
            SettingsSwitchRow(
                title = stringResource(R.string.settings_scan_beep),
                description = stringResource(R.string.settings_scan_beep_desc),
                checked = scanBeepEnabled,
                onCheckedChange = onScanBeepChange,
                switchTestTag = "settings_scan_beep_switch"
            )
            HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))
            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    CapsuleFilterChip(
                        label = lang.displayName,
                        selected = language == lang,
                        onClick = { if (lang != language) onApplyLanguage(lang) },
                        modifier = Modifier.testTag("settings_lang_${lang.code}")
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminSettingsTab(
    featureFlags: FeatureFlags,
    isLocalOnly: Boolean,
    pinLockEnabled: Boolean,
    errorCount: Int,
    pendingSyncCount: Int,
    onOpenFeatures: () -> Unit,
    onOpenOperations: () -> Unit,
    onOpenLoyalty: () -> Unit,
    onOpenStaff: () -> Unit,
    onOpenAudit: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenErrorLogs: () -> Unit,
    onLockCounter: () -> Unit,
    onSignOut: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InsetSectionHeader(title = "Modules & Tools")
            InsetSectionCard {
                SettingsLinkRow(
                    icon = Icons.Rounded.Tune,
                    title = "Feature Modules",
                    subtitle = "${featureFlags.activeModuleCount} active · Enable Restaurant, Loyalty & Reports",
                    badge = "● ${featureFlags.activeModuleCount}",
                    onClick = onOpenFeatures,
                    testTag = "settings_link_features"
                )
                InsetRowDivider(startIndent = 60.dp)
                SettingsLinkRow(
                    icon = Icons.Rounded.CloudSync,
                    title = "Sync, Branches & Backups",
                    subtitle = if (pendingSyncCount > 0 && !isLocalOnly) "$pendingSyncCount pending sync" else "Outlets, cloud sync & pharmacy register",
                    badge = if (pendingSyncCount > 0 && !isLocalOnly) "● $pendingSyncCount" else null,
                    onClick = onOpenOperations,
                    testTag = "settings_link_operations"
                )
                if (featureFlags.loyalty) {
                    InsetRowDivider(startIndent = 60.dp)
                    SettingsLinkRow(
                        icon = Icons.Rounded.QrCode2,
                        title = "QR Loyalty",
                        subtitle = "Points, tiers & rewards",
                        onClick = onOpenLoyalty,
                        testTag = "settings_link_loyalty"
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InsetSectionHeader(title = "Security & Support")
            InsetSectionCard {
                SettingsLinkRow(
                    icon = Icons.Rounded.Groups,
                    title = "Staff & PINs",
                    subtitle = "Roles & counter access",
                    onClick = onOpenStaff,
                    testTag = "settings_link_staff"
                )
                InsetRowDivider(startIndent = 60.dp)
                SettingsLinkRow(
                    icon = Icons.Rounded.History,
                    title = "Audit Log",
                    subtitle = "Activity & security trail",
                    onClick = onOpenAudit,
                    testTag = "settings_link_audit"
                )
                InsetRowDivider(startIndent = 60.dp)
                SettingsLinkRow(
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    title = "Help & Guide",
                    subtitle = "Shortcuts & FAQs",
                    onClick = onOpenHelp,
                    testTag = "settings_link_help"
                )
                InsetRowDivider(startIndent = 60.dp)
                SettingsLinkRow(
                    icon = Icons.Rounded.BugReport,
                    title = "Error Logs",
                    subtitle = if (errorCount > 0) "$errorCount recorded" else "Diagnostics & export",
                    badge = if (errorCount > 0) "● $errorCount" else null,
                    isAlertBadge = errorCount > 0,
                    onClick = onOpenErrorLogs,
                    testTag = "settings_link_error_logs"
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (pinLockEnabled) {
                Surface(
                    onClick = onLockCounter,
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = semantics.tonalSurface,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_lock_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Lock",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Button(
                onClick = onSignOut,
                shape = RoundedCornerShape(NexusRadius.md),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_signout_button")
            ) {
                Icon(
                    if (isLocalOnly) Icons.Rounded.Storefront else Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (isLocalOnly) "Sign In" else "Sign Out")
            }
        }

        AboutAppCard()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}

@Composable
private fun SettingsLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    isAlertBadge: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryIconBadge(
                icon = icon,
                tint = MaterialTheme.colorScheme.primary,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                size = 34.dp,
                iconSize = 18.dp,
                cornerRadius = 10.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!badge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(NexusRadius.pill),
                    color = if (isAlertBadge) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = if (isAlertBadge) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FeaturePreferencesCard(
    featureFlags: FeatureFlags,
    current: AutomationSettings,
    thermalPaperWidthChars: Int = 32,
    onThermalPaperWidthChange: (Int) -> Unit = {},
    onSave: (AutomationSettings) -> Unit,
    onOpenFeatureModules: () -> Unit,
    onOpenPricingRules: () -> Unit = {}
) {
    val semantics = LocalNexusSemanticColors.current
    var receiptFooter by remember(current) { mutableStateOf(current.receiptFooterNote) }
    var taxInclusive by remember(current) { mutableStateOf(current.posDefaultTaxInclusive) }
    var lowStockThreshold by remember(current) { mutableStateOf(current.posLowStockThreshold.toString()) }
    var defaultDueDays by remember(current) { mutableStateOf(current.khataDefaultDueDays.toString()) }
    var defaultGuests by remember(current) { mutableStateOf(current.restaurantDefaultGuests.toString()) }
    var negativeStockPolicy by remember(current) { mutableStateOf(current.negativeStockPolicy) }

    FormSectionCard(
        icon = Icons.Rounded.Tune,
        title = "Feature Preferences",
        subtitle = "Default behavior for POS, receipts, stock alerts, Khata & restaurant tables"
    ) {
        SettingsSwitchRow(
            title = "Tax-inclusive POS prices by default",
            description = "Start new billing carts with MRP / tax-inclusive calculations.",
            checked = taxInclusive,
            onCheckedChange = { taxInclusive = it },
            switchTestTag = "settings_default_tax_inclusive_switch"
        )
        HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))
        NexusTextField(
            value = receiptFooter,
            onValueChange = { receiptFooter = it.take(160) },
            label = "Receipt Footer Note",
            infoText = "Short thank-you or return policy line printed on bills and PDF invoices.",
            infoExample = "Goods once sold can be exchanged within 7 days.",
            singleLine = false,
            maxLines = 2,
            inputTestTag = "settings_receipt_footer_input",
            modifier = Modifier.fillMaxWidth()
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_thermal_width_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.settings_thermal_width_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CapsuleFilterChip(
                    label = stringResource(R.string.settings_thermal_58mm),
                    selected = thermalPaperWidthChars == 32,
                    onClick = { onThermalPaperWidthChange(32) },
                    modifier = Modifier.testTag("settings_thermal_58mm_chip")
                )
                CapsuleFilterChip(
                    label = stringResource(R.string.settings_thermal_80mm),
                    selected = thermalPaperWidthChars == 48,
                    onClick = { onThermalPaperWidthChange(48) },
                    modifier = Modifier.testTag("settings_thermal_80mm_chip")
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NexusTextField(
                value = lowStockThreshold,
                onValueChange = { if (it.all(Char::isDigit)) lowStockThreshold = it.take(4) },
                label = "Low Stock Qty",
                infoText = "Default alert threshold when adding products without a custom minimum stock.",
                infoExample = "5",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTestTag = "settings_low_stock_threshold_input",
                modifier = Modifier.weight(1f)
            )
            NexusTextField(
                value = defaultDueDays,
                onValueChange = { if (it.all(Char::isDigit)) defaultDueDays = it.take(3) },
                label = "Khata Due Days",
                infoText = "Default credit period for new customer accounts.",
                infoExample = "15",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTestTag = "settings_default_due_days_input",
                modifier = Modifier.weight(1f)
            )
        }
        if (featureFlags.restaurantMode) {
            NexusTextField(
                value = defaultGuests,
                onValueChange = { if (it.all(Char::isDigit)) defaultGuests = it.take(2) },
                label = "Default Table Guests",
                infoText = "Initial guest count pre-filled when opening a dine-in table.",
                infoExample = "2",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTestTag = "settings_restaurant_guests_input",
                modifier = Modifier.fillMaxWidth()
            )
        }
        HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Negative Stock Policy",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                negativeStockPolicy.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NegativeStockPolicy.entries.forEach { policy ->
                    CapsuleFilterChip(
                        label = policy.label,
                        selected = negativeStockPolicy == policy,
                        onClick = { negativeStockPolicy = policy },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_negative_stock_${policy.name.lowercase()}")
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onOpenFeatureModules,
                shape = RoundedCornerShape(NexusRadius.md),
                color = semantics.tonalSurface,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_store_open_features_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Modules (${featureFlags.activeModuleCount})", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Button(
                onClick = {
                    onSave(
                        current.copy(
                            receiptFooterNote = receiptFooter.trim(),
                            posDefaultTaxInclusive = taxInclusive,
                            posLowStockThreshold = lowStockThreshold.toIntOrNull()?.coerceIn(0, 9999) ?: 5,
                            khataDefaultDueDays = defaultDueDays.toIntOrNull()?.coerceIn(0, 365) ?: 15,
                            restaurantDefaultGuests = defaultGuests.toIntOrNull()?.coerceIn(1, 50) ?: 2,
                            negativeStockPolicy = negativeStockPolicy
                        )
                    )
                },
                shape = RoundedCornerShape(NexusRadius.md),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_save_feature_prefs_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Defaults", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Surface(
            onClick = onOpenPricingRules,
            shape = RoundedCornerShape(NexusRadius.md),
            color = semantics.tonalSurface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_open_pricing_rules_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Manage Pricing Rules & Promos",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun SetAppLockPinDialog(
    title: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    val validLength = pin.length in 4..6 && pin.all(Char::isDigit)
    val matches = pin == confirmPin && validLength
    val mismatch = confirmPin.isNotEmpty() && pin != confirmPin

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose a 4–6 digit numeric PIN to unlock the app and switch staff.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NexusTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                    label = "New PIN (4–6 digits)",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    inputTestTag = "settings_new_pin_input",
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it },
                    label = "Confirm PIN",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    supportingText = if (mismatch) "PINs do not match" else null,
                    isError = mismatch,
                    inputTestTag = "settings_confirm_pin_input",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pin) },
                enabled = matches,
                modifier = Modifier.testTag("settings_save_pin_button")
            ) {
                Text(confirmLabel)
            }
        }
    )
}
