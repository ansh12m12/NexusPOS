package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.FeatureFlags
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.InventoryValuationSummary
import com.example.core.database.LoyaltyTodaySummary
import com.example.core.database.OrganisationEntity
import com.example.core.database.PaymentSplitSummary
import com.example.core.database.SaleEntity
import com.example.core.database.TodaySalesSummary
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AnimatedCountBadge
import com.example.ui.components.AnimatedTabularNumber
import com.example.ui.components.ChartRange
import com.example.ui.components.CircularMenuAction
import com.example.ui.components.CircularQuickMenu
import com.example.ui.components.InteractiveRevenueChartCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MiniSparkline
import com.example.ui.components.RoleChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.aggregateRevenueBuckets
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.springPressScale
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.TabularNumberStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val widgetCatalog = listOf(
    "sales" to "Today's Sales",
    "profit" to "Gross Profit (Manager/Owner)",
    "credit" to "Customer Credit Outstanding",
    "stock" to "Inventory Value & Alerts",
    "activity" to "Recent Audit Activity"
)

@Composable
fun DashboardScreen(
    org: OrganisationEntity,
    branch: BranchEntity?,
    employee: EmployeeEntity,
    auditLogs: List<AuditLogEntity>,
    valuation: InventoryValuationSummary = InventoryValuationSummary(0.0, 0, 0, 0),
    todaySales: TodaySalesSummary = TodaySalesSummary(),
    paymentSplits: List<PaymentSplitSummary> = emptyList(),
    loyaltyToday: LoyaltyTodaySummary = LoyaltyTodaySummary(),
    todayExpensesTotal: Double = 0.0,
    totalPayables: Double = 0.0,
    totalReceivables: Double = 0.0,
    overdueCustomerCount: Int = 0,
    expiringCount: Int = 0,
    isOnline: Boolean,
    pendingSyncCount: Int,
    hiddenWidgets: Set<String>,
    onToggleWidget: (String, Boolean) -> Unit,
    onSyncClick: () -> Unit,
    onLockClick: () -> Unit,
    onNavigatePos: () -> Unit = {},
    onNavigateStock: () -> Unit = {},
    onNavigateCustomers: () -> Unit = {},
    onNavigateLoyalty: () -> Unit = {},
    onNavigateFinance: () -> Unit = {},
    onNavigateInsights: () -> Unit = onNavigateFinance,
    onNavigateRestaurant: () -> Unit = {},
    onNavigateFeatures: () -> Unit = {},
    onNavigateSettings: () -> Unit,
    onNavigateAudit: () -> Unit,
    onNavigateStaff: () -> Unit,
    isLocalOnly: Boolean = false,
    invoices: List<SaleEntity> = emptyList(),
    featureFlags: FeatureFlags = FeatureFlags(),
    draftDocsCount: Int = 0,
    draftPosCount: Int = 0,
    oversoldCount: Int = 0,
    openFollowUpsCount: Int = 0,
    reorderCount: Int = 0,
    onOpenDraftDocs: (() -> Unit)? = null,
    onOpenOverdueKhata: (() -> Unit)? = null,
    onOpenOversoldStock: (() -> Unit)? = null,
    onOpenFollowUps: (() -> Unit)? = null,
    onOpenReorderStock: (() -> Unit)? = null,
    onNavigateHelp: () -> Unit = {}
) {
    val role = EmployeeRole.fromRaw(employee.role)
    val canSeeProfit = RbacPolicy.hasPermission(role, Permission.VIEW_COST_AND_PROFIT)
    val canViewCost = canSeeProfit || RbacPolicy.hasPermission(role, Permission.VIEW_COST_ONLY)
    val canReconcile = RbacPolicy.hasPermission(role, Permission.CASH_RECONCILIATION)
    val canSeeAudit = RbacPolicy.hasPermission(role, Permission.VIEW_AUDIT_LOGS)
    val canManageSettings = RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS)
    val canManageStaff = RbacPolicy.hasPermission(role, Permission.MANAGE_STAFF_AND_ROLES)
    var showCustomize by remember { mutableStateOf(false) }
    var chartRange by remember { mutableStateOf(ChartRange.WEEK) }
    val weeklySparkPoints = remember(invoices) {
        aggregateRevenueBuckets(invoices, ChartRange.WEEK).map { it.revenue }
    }
    val chartPoints = remember(invoices, chartRange) {
        aggregateRevenueBuckets(invoices, chartRange)
    }

    val currencySymbol = remember(org.currencyCode) {
        when (org.currencyCode) {
            "INR" -> "₹"
            "USD" -> "$"
            "EUR" -> "€"
            "GBP" -> "£"
            "AED" -> "AED "
            else -> "${org.currencyCode} "
        }
    }

    val timeFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = org.businessName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${branch?.name ?: "Main Branch"} (${branch?.branchCode ?: "BR01"})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            RoleChip(role)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SyncStatusPill(
                            isOnline = isOnline,
                            pendingCount = pendingSyncCount,
                            isLocalOnly = isLocalOnly,
                            onClick = onSyncClick,
                            modifier = Modifier.testTag("dashboard_sync_pill")
                        )
                        IconButton(
                            onClick = { showCustomize = true },
                            modifier = Modifier.testTag("dashboard_customize_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DashboardCustomize,
                                contentDescription = stringResource(R.string.dash_customize),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onLockClick,
                            modifier = Modifier.testTag("dashboard_lock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = stringResource(R.string.menu_lock),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Hero Summary Card
            if ("sales" !in hiddenWidgets) {
                item {
                    val reducedMotion = rememberReducedMotion()
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(0, reducedMotion)
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.84f)
                                        )
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.dash_today_sales),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = "Active: ${employee.displayName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    AnimatedTabularNumber(
                                        targetValue = todaySales.grossSales,
                                        formatter = { amt -> "$currencySymbol${String.format(Locale.getDefault(), "%,.2f", amt)}" },
                                        style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    MiniSparkline(
                                        values = weeklySparkPoints,
                                        lineColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
                                        modifier = Modifier
                                            .width(96.dp)
                                            .height(38.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${todaySales.billCount} bill(s) today · ${valuation.productCount} SKUs live" +
                                        if (loyaltyToday.issuedToday > 0 || loyaltyToday.redeemedToday > 0)
                                            " · Loyalty +${loyaltyToday.issuedToday}/-${loyaltyToday.redeemedToday} pts"
                                        else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f)
                                )
                                if (paymentSplits.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        paymentSplits.filter { kotlin.math.abs(it.total) > 0.01 }.forEach { sp ->
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "${sp.method}: $currencySymbol${String.format(Locale.getDefault(), "%.0f", sp.total)}",
                                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Tappable 2x2 KPI Metric Grid (strictly RBAC-aware; real live zero baselines, never fake revenue)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        if ("profit" !in hiddenWidgets) {
                            if (canSeeProfit) {
                                val netToday = todaySales.grossProfit - todayExpensesTotal
                                val profitSubtitle = when {
                                    todayExpensesTotal > 0.0 -> "Net $currencySymbol${String.format(Locale.getDefault(), "%.0f", netToday)} · Exp $currencySymbol${String.format(Locale.getDefault(), "%.0f", todayExpensesTotal)}"
                                    todaySales.billCount > 0 -> "Tap for insights →"
                                    else -> "No sales billed yet"
                                }
                                KpiMetricCard(
                                    title = stringResource(R.string.dash_gross_profit),
                                    value = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", todaySales.grossProfit)}",
                                    subtitle = profitSubtitle,
                                    icon = Icons.Rounded.TrendingUp,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    onClick = if (canReconcile && featureFlags.financeReports) onNavigateInsights else onNavigateFinance,
                                    modifier = Modifier.weight(1f).testTag("kpi_profit_card")
                                )
                            } else {
                                KpiMetricCard(
                                    title = stringResource(R.string.dash_gross_profit),
                                    value = "Hidden",
                                    subtitle = "Role-restricted",
                                    icon = Icons.Rounded.Lock,
                                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.weight(1f).testTag("kpi_profit_card")
                                )
                            }
                        }
                        if ("credit" !in hiddenWidgets) {
                            KpiMetricCard(
                                title = stringResource(R.string.dash_receivables),
                                value = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", totalReceivables)}",
                                subtitle = if (overdueCustomerCount > 0) "$overdueCustomerCount overdue · Tap to collect" else "Open Khata ledger →",
                                icon = Icons.Rounded.AccountBalanceWallet,
                                accentColor = if (overdueCustomerCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                containerColor = if (overdueCustomerCount > 0) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant,
                                onClick = if (featureFlags.creditLedger) onNavigateCustomers else null,
                                modifier = Modifier.weight(1f).testTag("kpi_receivables_card")
                            )
                        }
                    }
                    if ("stock" !in hiddenWidgets) {
                        val stockAlerts = valuation.lowStockCount + valuation.outOfStockCount + expiringCount + overdueCustomerCount
                        val totalAlerts = stockAlerts + pendingSyncCount
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiMetricCard(
                                title = stringResource(R.string.dash_inventory_val),
                                value = if (canViewCost) {
                                    "$currencySymbol${String.format(Locale.getDefault(), "%.2f", valuation.totalValue)}"
                                } else {
                                    "${valuation.productCount} SKUs"
                                },
                                subtitle = if (canViewCost) {
                                    "Payables $currencySymbol${String.format(Locale.getDefault(), "%.0f", totalPayables)} · Open →"
                                } else {
                                    "Manage stock →"
                                },
                                icon = Icons.Rounded.Inventory2,
                                accentColor = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                onClick = onNavigateStock,
                                modifier = Modifier.weight(1f).testTag("kpi_stock_card")
                            )
                            KpiMetricCard(
                                title = stringResource(R.string.dash_alerts),
                                value = if (totalAlerts > 0) "$totalAlerts Alerts" else "All Clear",
                                subtitle = if (stockAlerts > 0) {
                                    "${valuation.lowStockCount + valuation.outOfStockCount} stock · $expiringCount exp · $overdueCustomerCount due"
                                } else if (org.pharmacyMode) {
                                    "Pharmacy mode ON"
                                } else {
                                    "Tax: ${org.taxScheme}"
                                },
                                icon = if (totalAlerts > 0) Icons.Rounded.WarningAmber else Icons.Rounded.AdminPanelSettings,
                                accentColor = if (totalAlerts > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                containerColor = if (totalAlerts > 0) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                onClick = if (stockAlerts > 0) onNavigateStock else onSyncClick,
                                modifier = Modifier.weight(1f).testTag("kpi_alerts_card")
                            )
                        }
                    }
                }
            }

            // AureusERP-inspired Actionable Overview Queue Cards
            if (draftDocsCount + draftPosCount + overdueCustomerCount + oversoldCount + openFollowUpsCount + reorderCount > 0 ||
                onOpenFollowUps != null
            ) {
                item {
                    ActionQueuesSection(
                        draftDocsTotal = draftDocsCount + draftPosCount,
                        draftDocsSubtitle = if (draftPosCount > 0) "$draftDocsCount sales · $draftPosCount PO" else "Quotes & orders waiting",
                        overdueKhataCount = overdueCustomerCount,
                        oversoldCount = oversoldCount,
                        openFollowUpsCount = openFollowUpsCount,
                        reorderCount = reorderCount,
                        onOpenDraftDocs = onOpenDraftDocs ?: onNavigatePos,
                        onOpenOverdueKhata = onOpenOverdueKhata ?: onNavigateCustomers,
                        onOpenOversoldStock = onOpenOversoldStock ?: onNavigateStock,
                        onOpenFollowUps = onOpenFollowUps,
                        onOpenReorderStock = onOpenReorderStock
                    )
                }
            }

            // Interactive D/W/M/Y Revenue Chart
            if ("sales" !in hiddenWidgets) {
                item {
                    InteractiveRevenueChartCard(
                        range = chartRange,
                        onRangeChange = { chartRange = it },
                        points = chartPoints,
                        currencyCode = currencySymbol,
                        onEmptyCtaClick = onNavigatePos
                    )
                }
            }

            // Quick Actions (Every button performs a real Phase 1 action!)
            item {
                SectionHeader(stringResource(R.string.dash_quick_actions))
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    QuickActionTile(
                        label = "POS Bill",
                        icon = Icons.Rounded.PointOfSale,
                        onClick = onNavigatePos,
                        modifier = Modifier
                            .width(88.dp)
                            .testTag("quick_pos_tile")
                    )
                    if (featureFlags.restaurantMode) {
                        QuickActionTile(
                            label = "Tables & KDS",
                            icon = Icons.Rounded.Restaurant,
                            onClick = onNavigateRestaurant,
                            modifier = Modifier
                                .width(98.dp)
                                .testTag("quick_restaurant_tile")
                        )
                    }
                    QuickActionTile(
                        label = "Stock",
                        icon = Icons.Rounded.Inventory2,
                        onClick = onNavigateStock,
                        modifier = Modifier
                            .width(88.dp)
                            .testTag("quick_stock_tile")
                    )
                    if (featureFlags.creditLedger) {
                        QuickActionTile(
                            label = "Credit",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            onClick = onNavigateCustomers,
                            modifier = Modifier
                                .width(88.dp)
                                .testTag("quick_customers_tile")
                        )
                    }
                    if (featureFlags.loyalty) {
                        QuickActionTile(
                            label = "Loyalty",
                            icon = Icons.Rounded.QrCode2,
                            onClick = onNavigateLoyalty,
                            modifier = Modifier
                                .width(88.dp)
                                .testTag("quick_loyalty_tile")
                        )
                    }
                    if (canReconcile && featureFlags.financeReports) {
                        QuickActionTile(
                            label = "Reports",
                            icon = Icons.Rounded.Assessment,
                            onClick = onNavigateFinance,
                            modifier = Modifier
                                .width(88.dp)
                                .testTag("quick_reports_tile")
                        )
                        QuickActionTile(
                            label = "Insights",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = onNavigateInsights,
                            modifier = Modifier
                                .width(88.dp)
                                .testTag("quick_insights_tile")
                        )
                    }
                    QuickActionTile(
                        label = "Sync",
                        icon = Icons.Rounded.CloudSync,
                        onClick = onSyncClick,
                        modifier = Modifier
                            .width(88.dp)
                            .testTag("quick_sync_tile")
                    )
                    if (canManageStaff) {
                        QuickActionTile(
                            label = "Staff",
                            icon = Icons.Rounded.Group,
                            onClick = onNavigateStaff,
                            modifier = Modifier
                                .width(88.dp)
                                .testTag("quick_staff_tile")
                        )
                    }
                    if (canSeeAudit) {
                        QuickActionTile(
                            label = "Audit",
                            icon = Icons.Rounded.History,
                            onClick = onNavigateAudit,
                            modifier = Modifier
                                .width(88.dp)
                                .testTag("quick_audit_tile")
                        )
                    }
                    if (canManageSettings) {
                        QuickActionTile(
                            label = "Modules",
                            icon = Icons.Rounded.Tune,
                            onClick = onNavigateFeatures,
                            modifier = Modifier
                                .width(88.dp)
                                .testTag("quick_features_tile")
                        )
                        QuickActionTile(
                            label = "Settings",
                            icon = Icons.Rounded.Settings,
                            onClick = onNavigateSettings,
                            modifier = Modifier
                                .width(88.dp)
                                .testTag("quick_settings_tile")
                        )
                    }
                }
            }

            // Live Activity from Append-Only Audit Log
            if ("activity" !in hiddenWidgets) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.dash_recent_activity),
                        actionText = if (canSeeAudit) "View All" else null,
                        onActionClick = if (canSeeAudit) onNavigateAudit else null
                    )
                }

                if (auditLogs.isEmpty()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PointOfSale,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.dash_no_transactions),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(auditLogs.take(5), key = { it.id }) { entry ->
                        AuditRowCard(entry = entry, formattedTime = timeFormat.format(Date(entry.createdAtMs)))
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }

        // Ramotion-inspired radial quick-action menu FAB
        val radialActions = remember(onNavigatePos, onNavigateStock, onNavigateCustomers, onOpenFollowUps, featureFlags.creditLedger) {
            buildList {
                add(CircularMenuAction("pos", "POS", Icons.Rounded.PointOfSale, onNavigatePos))
                add(CircularMenuAction("stock", "Stock", Icons.Rounded.Inventory2, onNavigateStock))
                if (featureFlags.creditLedger) {
                    add(CircularMenuAction("khata", "Khata", Icons.Rounded.AccountBalanceWallet, onNavigateCustomers))
                }
                if (onOpenFollowUps != null) {
                    add(CircularMenuAction("followups", "Follow-up", Icons.Rounded.Event, onOpenFollowUps))
                }
            }
        }
        CircularQuickMenu(
            actions = radialActions,
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showCustomize) {
        AlertDialog(
            onDismissRequest = { showCustomize = false },
            title = { Text(stringResource(R.string.dash_customize)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    widgetCatalog.forEach { (key, label) ->
                        val visible = key !in hiddenWidgets
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = visible,
                                onCheckedChange = { onToggleWidget(key, it) }
                            )
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomize = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .height(74.dp)
            .springPressScale(interaction, reducedMotion, pressedScale = 0.95f)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
fun AuditRowCard(entry: AuditLogEntity, formattedTime: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = entry.action,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.action.replace("_", " "),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (entry.syncState == "SYNCED") MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = if (entry.syncState == "SYNCED") "Synced" else "Local",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entry.syncState == "SYNCED") MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(entry.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${entry.employeeName} · $formattedTime",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ActionQueuesSection(
    draftDocsTotal: Int,
    draftDocsSubtitle: String,
    overdueKhataCount: Int,
    oversoldCount: Int,
    openFollowUpsCount: Int,
    reorderCount: Int = 0,
    onOpenDraftDocs: () -> Unit,
    onOpenOverdueKhata: () -> Unit,
    onOpenOversoldStock: () -> Unit,
    onOpenFollowUps: (() -> Unit)?,
    onOpenReorderStock: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader("Action Queues")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ActionQueueCard(
                label = "Drafts to Submit",
                count = draftDocsTotal,
                subtitle = if (draftDocsTotal > 0) draftDocsSubtitle else "All submitted",
                icon = Icons.Rounded.Description,
                urgent = draftDocsTotal > 0,
                onClick = onOpenDraftDocs,
                modifier = Modifier.weight(1f).testTag("action_queue_drafts")
            )
            ActionQueueCard(
                label = "Overdue Khata",
                count = overdueKhataCount,
                subtitle = if (overdueKhataCount > 0) "Tap to filter due" else "No overdue dues",
                icon = Icons.Rounded.AccountBalanceWallet,
                urgent = overdueKhataCount > 0,
                onClick = onOpenOverdueKhata,
                modifier = Modifier.weight(1f).testTag("action_queue_overdue_khata")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ActionQueueCard(
                label = "Oversold SKUs",
                count = oversoldCount,
                subtitle = if (oversoldCount > 0) "Negative stock" else "Stock reconciled",
                icon = Icons.Rounded.WarningAmber,
                urgent = oversoldCount > 0,
                onClick = onOpenOversoldStock,
                modifier = Modifier.weight(1f).testTag("action_queue_oversold")
            )
            ActionQueueCard(
                label = "Follow-ups",
                count = openFollowUpsCount,
                subtitle = if (openFollowUpsCount > 0) "Tap to mark done" else "Tap to view queue",
                icon = Icons.Rounded.Event,
                urgent = openFollowUpsCount > 0,
                onClick = onOpenFollowUps ?: {},
                enabled = onOpenFollowUps != null,
                modifier = Modifier.weight(1f).testTag("action_queue_followups")
            )
        }
        if (reorderCount > 0 && onOpenReorderStock != null) {
            ActionQueueCard(
                label = "Smart Reorder Ready",
                count = reorderCount,
                subtitle = "Low or #reorder items — tap to draft PO",
                icon = Icons.Rounded.Inventory2,
                urgent = true,
                onClick = onOpenReorderStock,
                modifier = Modifier.fillMaxWidth().testTag("action_queue_reorder")
            )
        }
    }
}

@Composable
private fun ActionQueueCard(
    label: String,
    count: Int,
    subtitle: String,
    icon: ImageVector,
    urgent: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val accent = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val bg = if (urgent) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(
            1.dp,
            if (urgent) MaterialTheme.colorScheme.error.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.springPressScale(interaction, reducedMotion, pressedScale = 0.96f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.14f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.padding(7.dp).size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                AnimatedCountBadge(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    fontWeight = FontWeight.Bold,
                    color = if (urgent) accent else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

