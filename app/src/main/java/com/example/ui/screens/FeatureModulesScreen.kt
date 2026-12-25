package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RoomService
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TableRestaurant
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.config.BusinessPreset
import com.example.core.config.FeatureFlags
import com.example.core.database.EmployeeEntity
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.components.confirmTick
import com.example.ui.components.tapLight

@Composable
fun FeatureModulesScreen(
    actor: EmployeeEntity,
    flags: FeatureFlags,
    onUpdateFlags: (FeatureFlags) -> Unit,
    onApplyPreset: (BusinessPreset) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val haptic = LocalHapticFeedback.current
    val role = EmployeeRole.fromRaw(actor.role)
    val canManage = RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("features_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Features & Modules",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        "Toggle unwanted features off to keep NexusPOS fast & focused",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(100),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        "${flags.activeModuleCount} ON",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (!canManage) {
                AccessRestrictedCard("Only Owners or authorized Managers can configure business feature modules.")
                return@Column
            }

            // One-tap presets
            Text(
                "Quick Business Presets",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BusinessPreset.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { preset ->
                            val presetFlags = FeatureFlags.forPreset(preset)
                            val isActive = presetFlags == flags
                            Surface(
                                onClick = {
                                    haptic.confirmTick()
                                    onApplyPreset(preset)
                                },
                                shape = MaterialTheme.shapes.medium,
                                color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isActive) 1.5.dp else 1.dp,
                                    color = if (isActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("preset_${preset.id.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            preset.title,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isActive) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "Active preset",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        preset.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            // Restaurant Suite card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (flags.restaurantMode) 1.5.dp else 1.dp,
                    color = if (flags.restaurantMode) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    ModuleSwitchRow(
                        icon = Icons.Rounded.Restaurant,
                        title = "Restaurant & Cafe Mode",
                        subtitle = "Enable dine-in tables, KOT kitchen queue, modifiers, order types & tips",
                        checked = flags.restaurantMode,
                        onCheckedChange = {
                            haptic.confirmTick()
                            onUpdateFlags(flags.copy(restaurantMode = it))
                        },
                        testTag = "toggle_restaurant_mode"
                    )
                    AnimatedVisibility(visible = flags.restaurantMode) {
                        Column(
                            modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ModuleSwitchRow(
                                icon = Icons.Rounded.TableRestaurant,
                                title = "Tables & Floor Zones",
                                subtitle = "Live occupancy grid, guest counts & timers",
                                checked = flags.restTables,
                                onCheckedChange = {
                                    haptic.tapLight()
                                    onUpdateFlags(flags.copy(restTables = it))
                                },
                                testTag = "toggle_rest_tables"
                            )
                            ModuleSwitchRow(
                                icon = Icons.Rounded.ReceiptLong,
                                title = "KOT & Kitchen Display (KDS)",
                                subtitle = "Send delta rounds & track prep status by station",
                                checked = flags.restKot,
                                onCheckedChange = {
                                    haptic.tapLight()
                                    onUpdateFlags(flags.copy(restKot = it))
                                },
                                testTag = "toggle_rest_kot"
                            )
                            ModuleSwitchRow(
                                icon = Icons.Rounded.Tune,
                                title = "Menu Modifiers & Add-Ons",
                                subtitle = "Sizes, spice levels, extras & kitchen notes",
                                checked = flags.restModifiers,
                                onCheckedChange = {
                                    haptic.tapLight()
                                    onUpdateFlags(flags.copy(restModifiers = it))
                                },
                                testTag = "toggle_rest_modifiers"
                            )
                            ModuleSwitchRow(
                                icon = Icons.Rounded.Fastfood,
                                title = "Dine-In / Takeaway / Delivery",
                                subtitle = "Switch order service type right inside POS",
                                checked = flags.restOrderTypes,
                                onCheckedChange = {
                                    haptic.tapLight()
                                    onUpdateFlags(flags.copy(restOrderTypes = it))
                                },
                                testTag = "toggle_rest_order_types"
                            )
                            ModuleSwitchRow(
                                icon = Icons.Rounded.CallSplit,
                                title = "Split Bill & Table Transfer",
                                subtitle = "Move or merge active tables and split checks",
                                checked = flags.restSplitTransfer,
                                onCheckedChange = {
                                    haptic.tapLight()
                                    onUpdateFlags(flags.copy(restSplitTransfer = it))
                                },
                                testTag = "toggle_rest_split"
                            )
                            ModuleSwitchRow(
                                icon = Icons.Rounded.VolunteerActivism,
                                title = "Service Charge & Tips",
                                subtitle = "Optional percentage charge and staff tip at checkout",
                                checked = flags.restServiceTip,
                                onCheckedChange = {
                                    haptic.tapLight()
                                    onUpdateFlags(flags.copy(restServiceTip = it))
                                },
                                testTag = "toggle_rest_tip"
                            )
                        }
                    }
                }
            }

            // Core Retail Modules card
            Text(
                "Retail & Back-Office Modules",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    ModuleSwitchRow(
                        icon = Icons.Rounded.LocalShipping,
                        title = "Suppliers & Purchase Orders",
                        subtitle = "Vendor ledger, POs & GRN stock receiving",
                        checked = flags.suppliersPo,
                        onCheckedChange = {
                            haptic.tapLight()
                            onUpdateFlags(flags.copy(suppliersPo = it))
                        },
                        testTag = "toggle_suppliers_po"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ModuleSwitchRow(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "Customer Credit Ledger",
                        subtitle = "Khata dues, credit limits & payment reminders",
                        checked = flags.creditLedger,
                        onCheckedChange = {
                            haptic.tapLight()
                            onUpdateFlags(flags.copy(creditLedger = it))
                        },
                        testTag = "toggle_credit_ledger"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ModuleSwitchRow(
                        icon = Icons.Rounded.QrCode2,
                        title = "QR Loyalty & Rewards",
                        subtitle = "HMAC-signed membership cards, tiers & points",
                        checked = flags.loyalty,
                        onCheckedChange = {
                            haptic.tapLight()
                            onUpdateFlags(flags.copy(loyalty = it))
                        },
                        testTag = "toggle_loyalty"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ModuleSwitchRow(
                        icon = Icons.Rounded.Assessment,
                        title = "Expenses, Cash Drawer & Reports",
                        subtitle = "P&L analytics, operating expenses & shift counts",
                        checked = flags.financeReports,
                        onCheckedChange = {
                            haptic.tapLight()
                            onUpdateFlags(flags.copy(financeReports = it))
                        },
                        testTag = "toggle_finance"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ModuleSwitchRow(
                        icon = Icons.Rounded.Storefront,
                        title = "Multi-Branch & Transfers",
                        subtitle = "Stock transfers across outlets & conflict desk",
                        checked = flags.multiBranch,
                        onCheckedChange = {
                            haptic.tapLight()
                            onUpdateFlags(flags.copy(multiBranch = it))
                        },
                        testTag = "toggle_multi_branch"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ModuleSwitchRow(
                        icon = Icons.Rounded.Medication,
                        title = "Pharmacy Mode (Rx)",
                        subtitle = "Batch/expiry alerts & Schedule H/Rx dispense log",
                        checked = flags.pharmacyMode,
                        onCheckedChange = {
                            haptic.tapLight()
                            onUpdateFlags(flags.copy(pharmacyMode = it))
                        },
                        testTag = "toggle_pharmacy"
                    )
                }
            }

            // Reassurance footer
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        "Safe toggle guarantee: turning a module off only hides its UI—all historical orders, tables, points, and invoices stay safely stored and backed up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ModuleSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
