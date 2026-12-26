package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.AutomationSettings
import com.example.core.config.FeatureFlags
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.ThemeMode
import com.example.core.datastore.ThemePalette
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.components.NexusGroupedRow
import com.example.ui.components.NexusGroupedSection
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusSecondaryButton
import com.example.ui.components.NexusSegmentedControl
import com.example.ui.components.NexusStatusTag
import com.example.ui.components.NexusTabTitle
import com.example.ui.components.NexusTagTone
import com.example.ui.components.NexusTextField
import com.example.ui.components.RoleChip
import com.example.ui.components.ThemeSwatchCarousel
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.staggeredEntrance
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.ui.theme.LocalNexusSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MoreHubScreen(
    org: OrganisationEntity,
    branch: BranchEntity?,
    employee: EmployeeEntity,
    cloudProvider: String,
    isOnline: Boolean,
    pendingSyncCount: Int,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themePalette: ThemePalette = ThemePalette.WARM_CERAMIC,
    oledTrueBlack: Boolean = false,
    scanBeepEnabled: Boolean = true,
    language: AppLanguage = AppLanguage.ENGLISH,
    onThemeChange: (ThemeMode) -> Unit = {},
    onPaletteChange: (ThemePalette) -> Unit = {},
    onOledTrueBlackChange: (Boolean) -> Unit = {},
    onScanBeepChange: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenAudit: () -> Unit,
    onOpenStaff: () -> Unit,
    onOpenLoyalty: () -> Unit = {},
    onOpenFinance: () -> Unit = {},
    onOpenOperations: () -> Unit = {},
    onOpenSyncLogs: () -> Unit = onOpenOperations,
    onOpenRestaurant: () -> Unit = {},
    onOpenFeatures: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onOpenErrorLogs: () -> Unit = {},
    errorCount: Int = 0,
    onTriggerSync: () -> Unit,
    onLockCounter: () -> Unit,
    onTogglePinLock: (Boolean) -> Unit = {},
    onSignOutGoogle: () -> Unit,
    isLocalOnly: Boolean = false,
    featureFlags: FeatureFlags = FeatureFlags()
) {
    val semantics = LocalNexusSemanticColors.current
    val reducedMotion = rememberReducedMotion()
    val role = EmployeeRole.fromRaw(employee.role)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            NexusTabTitle(
                title = "More",
                modifier = Modifier.staggeredEntrance(0, reducedMotion)
            )

            // Shop profile section matching reference More screen
            NexusGroupedSection(modifier = Modifier.staggeredEntrance(1, reducedMotion)) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NexusInitialAvatar(name = org.businessName, size = 52.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = org.businessName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${employee.displayName} · ${branch?.name ?: "Main Branch"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        RoleChip(role)
                    }
                    NexusStatusTag(
                        label = when {
                            isLocalOnly -> "Offline"
                            isOnline -> "Online"
                            else -> "Offline"
                        },
                        tone = if (!isLocalOnly && isOnline) NexusTagTone.SUCCESS else NexusTagTone.WARNING
                    )
                }
                if (isLocalOnly) {
                    HorizontalDivider(thickness = 1.dp, color = semantics.borderSubtle)
                    NexusGroupedRow(
                        title = "Link this shop online",
                        subtitle = "Back up and sync across devices",
                        icon = Icons.Rounded.CloudSync,
                        onClick = onSignOutGoogle,
                        showDivider = false,
                        testTag = "more_link_online_item"
                    )
                }
            }

            // Business section
            NexusGroupedSection(
                title = "Business",
                modifier = Modifier.staggeredEntrance(2, reducedMotion)
            ) {
                if (featureFlags.financeReports) {
                    NexusGroupedRow(
                        title = "Reports, Expenses & Cash",
                        subtitle = "P&L analytics & cash drawer",
                        icon = Icons.Rounded.Assessment,
                        onClick = onOpenFinance,
                        showDivider = featureFlags.loyalty || featureFlags.restaurantMode,
                        testTag = "menu_finance_item"
                    )
                }
                if (featureFlags.loyalty) {
                    NexusGroupedRow(
                        title = "QR Membership & Loyalty",
                        subtitle = "Points ledger, tiers & rewards",
                        icon = Icons.Rounded.QrCode2,
                        onClick = onOpenLoyalty,
                        showDivider = featureFlags.restaurantMode,
                        testTag = "menu_loyalty_item"
                    )
                }
                if (featureFlags.restaurantMode) {
                    NexusGroupedRow(
                        title = "Restaurant Suite",
                        subtitle = "Tables, KOT & kitchen display",
                        icon = Icons.Rounded.Restaurant,
                        onClick = onOpenRestaurant,
                        showDivider = false,
                        testTag = "menu_restaurant_item"
                    )
                }
                if (!featureFlags.financeReports && !featureFlags.loyalty && !featureFlags.restaurantMode) {
                    NexusGroupedRow(
                        title = "Enable Business Modules",
                        subtitle = "Turn on Reports, Loyalty or Dining",
                        icon = Icons.Rounded.Tune,
                        onClick = onOpenFeatures,
                        showDivider = false,
                        testTag = "menu_business_modules_empty"
                    )
                }
            }

            // Shop section
            NexusGroupedSection(
                title = "Shop",
                modifier = Modifier.staggeredEntrance(3, reducedMotion)
            ) {
                NexusGroupedRow(
                    title = "Features & Modules",
                    subtitle = "${featureFlags.activeModuleCount} active · Presets & toggles",
                    icon = Icons.Rounded.Tune,
                    onClick = onOpenFeatures,
                    testTag = "menu_features_item"
                )
                NexusGroupedRow(
                    title = stringResource(R.string.menu_settings),
                    subtitle = "Tax (${org.taxScheme}) · Currency (${org.currencyCode})",
                    icon = Icons.Rounded.Settings,
                    onClick = onOpenSettings,
                    testTag = "menu_settings_item"
                )
                NexusGroupedRow(
                    title = stringResource(R.string.menu_staff),
                    subtitle = "PINs, roles & permissions",
                    icon = Icons.Rounded.Group,
                    onClick = onOpenStaff,
                    testTag = "menu_staff_item"
                )
                if (featureFlags.multiBranch || featureFlags.pharmacyMode) {
                    NexusGroupedRow(
                        title = "Branches & Encrypted Backups",
                        subtitle = if (featureFlags.pharmacyMode) "Pharmacy mode ON" else "AES-256 backups & transfers",
                        icon = Icons.Rounded.Storefront,
                        onClick = onOpenOperations,
                        testTag = "menu_operations_item"
                    )
                }
                NexusGroupedRow(
                    title = stringResource(R.string.menu_audit),
                    subtitle = "Security & activity ledger",
                    icon = Icons.Rounded.History,
                    onClick = onOpenAudit,
                    showDivider = false,
                    testTag = "menu_audit_item"
                )
            }

            // App section with inline Appearance & Palette switchers
            NexusGroupedSection(
                title = "App",
                modifier = Modifier.staggeredEntrance(4, reducedMotion)
            ) {
                NexusGroupedRow(
                    title = "Backup and sync",
                    subtitle = if (isLocalOnly) "Local Storage Only" else cloudProvider,
                    trailingValue = if (pendingSyncCount > 0 && !isLocalOnly) "$pendingSyncCount waiting" else null,
                    valueTone = NexusTagTone.WARNING,
                    icon = Icons.Rounded.CloudSync,
                    onClick = onTriggerSync,
                    testTag = "menu_sync_item"
                )
                NexusGroupedRow(
                    title = stringResource(R.string.menu_sync_log),
                    subtitle = stringResource(R.string.menu_sync_log_desc),
                    trailingValue = if (pendingSyncCount > 0) "$pendingSyncCount open" else null,
                    valueTone = NexusTagTone.WARNING,
                    icon = Icons.Rounded.History,
                    onClick = onOpenSyncLogs,
                    testTag = "menu_sync_log_item"
                )
                NexusGroupedRow(
                    title = "Language",
                    trailingValue = language.displayName,
                    icon = Icons.Rounded.Business,
                    onClick = onOpenSettings,
                    testTag = "menu_language_item"
                )
                NexusGroupedRow(
                    title = "Help & Visual Guides",
                    subtitle = "Illustrated tutorials & FAQ",
                    icon = Icons.Rounded.HelpOutline,
                    onClick = onOpenHelp,
                    testTag = "menu_help_item"
                )
                NexusGroupedRow(
                    title = stringResource(R.string.menu_error_logs),
                    subtitle = stringResource(R.string.menu_error_logs_desc),
                    trailingValue = if (errorCount > 0) "$errorCount logged" else null,
                    valueTone = NexusTagTone.WARNING,
                    icon = Icons.Rounded.BugReport,
                    onClick = onOpenErrorLogs,
                    testTag = "menu_error_logs_item"
                )
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    NexusSegmentedControl(
                        options = listOf(
                            ThemeMode.SYSTEM to "Automatic",
                            ThemeMode.LIGHT to "Light",
                            ThemeMode.DARK to "Dark"
                        ),
                        selectedOption = themeMode,
                        onSelect = onThemeChange,
                        testTagPrefix = "more_theme_mode"
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Color Palette",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val previewDark = when (themeMode) {
                        ThemeMode.DARK -> true
                        ThemeMode.LIGHT -> false
                        ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    }
                    ThemeSwatchCarousel(
                        selected = themePalette,
                        darkTheme = previewDark,
                        oledDark = oledTrueBlack,
                        onSelect = onPaletteChange
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_oled_black),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_oled_black_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = oledTrueBlack,
                            onCheckedChange = onOledTrueBlackChange,
                            modifier = Modifier.testTag("more_oled_black_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_scan_beep),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_scan_beep_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = scanBeepEnabled,
                            onCheckedChange = onScanBeepChange,
                            modifier = Modifier.testTag("more_scan_beep_switch")
                        )
                    }
                }
            }

            // Session actions
            NexusGroupedSection(modifier = Modifier.staggeredEntrance(5, reducedMotion)) {
                val canManagePinLock = RbacPolicy.hasPermission(EmployeeRole.fromRaw(employee.role), Permission.MANAGE_SETTINGS)
                if (featureFlags.pinLockEnabled) {
                    NexusGroupedRow(
                        title = stringResource(R.string.menu_lock),
                        subtitle = "Switch staff with PIN",
                        icon = Icons.Rounded.Lock,
                        onClick = onLockCounter,
                        testTag = "menu_lock_item"
                    )
                } else if (canManagePinLock) {
                    NexusGroupedRow(
                        title = "PIN Lock is Off",
                        subtitle = "Tap to turn on staff PIN lock",
                        icon = Icons.Rounded.Lock,
                        onClick = { onTogglePinLock(true) },
                        testTag = "menu_enable_pin_lock_item"
                    )
                }
                NexusGroupedRow(
                    title = if (isLocalOnly) "Sign in with Google" else "Sign out",
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    destructive = !isLocalOnly,
                    onClick = onSignOutGoogle,
                    showDivider = false,
                    testTag = "more_signout_button"
                )
            }

            Text(
                text = "NexusPOS · Offline-first Retail & Restaurant OS",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp)
            )
        }
    }
}

@Composable
private fun HubMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SettingsScreen(
    org: OrganisationEntity,
    employee: EmployeeEntity,
    themeMode: ThemeMode,
    themePalette: ThemePalette = ThemePalette.WARM_CERAMIC,
    oledTrueBlack: Boolean = false,
    scanBeepEnabled: Boolean = true,
    language: AppLanguage,
    onThemeChange: (ThemeMode) -> Unit,
    onPaletteChange: (ThemePalette) -> Unit = {},
    onOledTrueBlackChange: (Boolean) -> Unit = {},
    onScanBeepChange: (Boolean) -> Unit = {},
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
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val role = EmployeeRole.fromRaw(employee.role)
    val canEdit = RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS)

    var businessName by remember(org) { mutableStateOf(org.businessName) }
    var gstin by remember(org) { mutableStateOf(org.gstin) }
    var phone by remember(org) { mutableStateOf(org.phone) }
    var address by remember(org) { mutableStateOf(org.address) }
    var taxScheme by remember(org) { mutableStateOf(org.taxScheme) }
    var currencyCode by remember(org) { mutableStateOf(org.currencyCode) }
    var pharmacyMode by remember(org) { mutableStateOf(org.pharmacyMode) }
    var selectedLang by remember(language) { mutableStateOf(language) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SubScreenHeader(title = stringResource(R.string.settings_title), onBack = onBack)

            // Appearance (available to all roles locally)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, LocalNexusSemanticColors.current.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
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
                    Text("Color Palette", style = MaterialTheme.typography.titleMedium)
                    val settingsPreviewDark = when (themeMode) {
                        ThemeMode.DARK -> true
                        ThemeMode.LIGHT -> false
                        ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    }
                    ThemeSwatchCarousel(
                        selected = themePalette,
                        darkTheme = settingsPreviewDark,
                        oledDark = oledTrueBlack,
                        onSelect = onPaletteChange
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_oled_black), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.settings_oled_black_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = oledTrueBlack,
                            onCheckedChange = onOledTrueBlackChange,
                            modifier = Modifier.testTag("settings_oled_black_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_scan_beep), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.settings_scan_beep_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = scanBeepEnabled,
                            onCheckedChange = onScanBeepChange,
                            modifier = Modifier.testTag("settings_scan_beep_switch")
                        )
                    }
                    Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = selectedLang == lang,
                                onClick = { selectedLang = lang },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                }
            }

            if (!canEdit) {
                AccessRestrictedCard(
                    description = "Store tax, GSTIN, and pharmacy settings require Owner / Admin access."
                )
            } else {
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
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("GST", "VAT", "SALES_TAX", "NONE").forEach { scheme ->
                        FilterChip(
                            selected = taxScheme == scheme,
                            onClick = { taxScheme = scheme },
                            label = { Text(scheme.replace("_", " ")) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("INR", "USD", "EUR", "GBP", "AED").forEach { cur ->
                        FilterChip(
                            selected = currencyCode == cur,
                            onClick = { currencyCode = cur },
                            label = { Text(cur) }
                        )
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Counter PIN Lock", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (pinLockEnabled) {
                                    "Requires a 4–6 digit staff PIN when opening or locking the app."
                                } else {
                                    "Turned off. App opens directly to the owner workspace with no PIN prompt."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = pinLockEnabled,
                            onCheckedChange = onTogglePinLock,
                            modifier = Modifier.testTag("settings_pin_lock_switch")
                        )
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_pharmacy_mode), style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Enables batch/expiry alerts, expired-stock block & Schedule H/H1 dispense register.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = pharmacyMode, onCheckedChange = { pharmacyMode = it })
                    }
                }
                NexusPrimaryButton(
                    text = stringResource(R.string.settings_save),
                    leadingIcon = Icons.Rounded.Save,
                    onClick = {
                        onSave(businessName, gstin, phone, address, taxScheme, currencyCode, pharmacyMode, selectedLang)
                    },
                    modifier = Modifier.testTag("settings_save_button")
                )
                Spacer(Modifier.height(6.dp))
                AutomationSettingsSection(
                    businessName = businessName,
                    currencySymbol = when (currencyCode) {
                        "INR" -> "₹"
                        "USD" -> "$"
                        "EUR" -> "€"
                        "GBP" -> "£"
                        "AED" -> "AED "
                        else -> "$currencyCode "
                    },
                    current = automationSettings,
                    onSave = onSaveAutomationSettings
                )
            }
        }
    }
}

@Composable
fun AuditLogScreen(
    employee: EmployeeEntity,
    logs: List<AuditLogEntity>,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val role = EmployeeRole.fromRaw(employee.role)
    val allowed = RbacPolicy.hasPermission(role, Permission.VIEW_AUDIT_LOGS)
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SubScreenHeader(title = stringResource(R.string.audit_title), onBack = onBack)
            if (!allowed) {
                AccessRestrictedCard()
            } else if (logs.isEmpty()) {
                Text(stringResource(R.string.audit_empty), style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(logs, key = { it.id }) { entry ->
                        AuditRowCard(entry = entry, formattedTime = fmt.format(Date(entry.createdAtMs)))
                    }
                }
            }
        }
    }
}

@Composable
fun StaffScreen(
    actor: EmployeeEntity,
    employees: List<EmployeeEntity>,
    onAddEmployee: (name: String, role: EmployeeRole, phone: String, pin: String) -> Unit,
    onToggleActive: (EmployeeEntity, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val role = EmployeeRole.fromRaw(actor.role)
    val allowed = RbacPolicy.hasPermission(role, Permission.MANAGE_STAFF_AND_ROLES)
    var showAdd by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SubScreenHeader(title = stringResource(R.string.staff_title), onBack = onBack, modifier = Modifier.weight(1f))
                if (allowed) {
                    Button(
                        onClick = { showAdd = true },
                        modifier = Modifier.testTag("staff_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            if (!allowed) {
                AccessRestrictedCard(description = "Managing employee accounts and PINs requires Owner / Admin role.")
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(employees, key = { it.id }) { emp ->
                        val empRole = EmployeeRole.fromRaw(emp.role)
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(emp.displayName, style = MaterialTheme.typography.titleMedium)
                                    if (emp.phone.isNotBlank()) {
                                        Text(emp.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    RoleChip(empRole)
                                }
                                if (empRole != EmployeeRole.OWNER) {
                                    Switch(
                                        checked = emp.active,
                                        onCheckedChange = { onToggleActive(emp, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddEmployeeDialog(
            onDismiss = { showAdd = false },
            onConfirm = { name, empRole, phone, pin ->
                showAdd = false
                onAddEmployee(name, empRole, phone, pin)
            }
        )
    }
}

@Composable
private fun AddEmployeeDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, EmployeeRole, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(EmployeeRole.CASHIER) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.staff_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NexusTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = "Full Name",
                    infoText = "Staff member's display name printed on bills, shift logs, and the lock screen profile selector.",
                    infoExample = "Priya Patel",
                    leadingIcon = Icons.Rounded.Person,
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = phone,
                    onValueChange = { phone = it.take(18) },
                    label = "Phone (Optional)",
                    infoText = "Contact number for staff coordination. Optional and kept private inside your store.",
                    infoExample = "+91 98765 00000",
                    leadingIcon = Icons.Rounded.Phone,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; error = null } },
                    label = "4–6 Digit Counter PIN",
                    infoText = "Unique numeric PIN used by this staff member to unlock the counter and record actions under their role.",
                    infoExample = "4321",
                    leadingIcon = Icons.Rounded.Pin,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(EmployeeRole.MANAGER, EmployeeRole.CASHIER, EmployeeRole.INVENTORY).forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(r.label.substringBefore(" ")) }
                        )
                    }
                }
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.trim().length < 2 -> error = "Enter employee name"
                        pin.length !in 4..6 -> error = "PIN must be 4–6 digits"
                        else -> onConfirm(name, role, phone, pin)
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SubScreenHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("subscreen_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.width(4.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}
