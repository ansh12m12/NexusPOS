package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.core.util.NexusFormatters
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.ChartRange
import com.example.ui.components.CookbookMarqueeChip
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.InsetSectionHeader
import com.example.ui.components.InteractiveRevenueChartCard
import com.example.ui.components.MoneyKind
import com.example.ui.components.SpringPullToRefreshBox
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.aggregateRevenueBuckets
import com.example.ui.components.moneyColorFor
import com.example.ui.components.moneyContainerFor
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle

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
    val semantics = LocalNexusSemanticColors.current
    val role = EmployeeRole.fromRaw(employee.role)
    val canSeeProfit = RbacPolicy.hasPermission(role, Permission.VIEW_COST_AND_PROFIT)
    val canViewCost = canSeeProfit || RbacPolicy.hasPermission(role, Permission.VIEW_COST_ONLY)
    val canReconcile = RbacPolicy.hasPermission(role, Permission.CASH_RECONCILIATION)
    val canSeeAudit = RbacPolicy.hasPermission(role, Permission.VIEW_AUDIT_LOGS)
    val canManageSettings = RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS)
    val canManageStaff = RbacPolicy.hasPermission(role, Permission.MANAGE_STAFF_AND_ROLES)

    var showCustomize by remember { mutableStateOf(false) }
    var chartRange by remember { mutableStateOf(ChartRange.WEEK) }
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(650)
            isRefreshing = false
        }
    }
    val weeklyBuckets = remember(invoices) {
        aggregateRevenueBuckets(invoices, ChartRange.WEEK)
    }
    val weeklySparkPoints = remember(weeklyBuckets) {
        weeklyBuckets.map { it.revenue }
    }
    val chartPoints = remember(invoices, chartRange, weeklyBuckets) {
        if (chartRange == ChartRange.WEEK) weeklyBuckets
        else aggregateRevenueBuckets(invoices, chartRange)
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

    SpringPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { isRefreshing = true },
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 10.dp,
                bottom = 84.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Compact Executive Header
            item(key = "header", contentType = "dashboard_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = org.businessName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = "${branch?.name ?: "Main Branch"} · ${role.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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

            // 2. Today's Pulse Hero + Primary "New Bill" Action
            if ("sales" !in hiddenWidgets) {
                item(key = "hero", contentType = "dashboard_hero") {
                    DashboardHeroCard(
                        employeeName = employee.displayName,
                        todaySales = todaySales,
                        productCount = valuation.productCount,
                        loyaltyToday = loyaltyToday,
                        paymentSplits = paymentSplits,
                        weeklySparkPoints = weeklySparkPoints,
                        currencySymbol = currencySymbol,
                        todayExpensesTotal = todayExpensesTotal,
                        onNewBillClick = onNavigatePos
                    )
                }
            }

            // 2b. Live Alert Ticker (shown only when real operational alerts exist)
            val tickerAlerts = buildList {
                if (valuation.outOfStockCount > 0) add("${valuation.outOfStockCount} out of stock")
                if (valuation.lowStockCount > 0) add("${valuation.lowStockCount} low stock")
                if (expiringCount > 0) add("$expiringCount expiring soon")
                if (overdueCustomerCount > 0) add("$overdueCustomerCount overdue khata")
                if (pendingSyncCount > 0) add("$pendingSyncCount pending cloud sync")
            }
            if (tickerAlerts.isNotEmpty()) {
                item(key = "alert_ticker", contentType = "dashboard_alert_ticker") {
                    CookbookMarqueeChip(
                        text = "Needs attention: ${tickerAlerts.joinToString("  ·  ")}",
                        icon = Icons.Rounded.WarningAmber,
                        accentColor = if (valuation.outOfStockCount > 0 || overdueCustomerCount > 0) semantics.expense else semantics.warning,
                        onClick = {
                            when {
                                valuation.outOfStockCount > 0 || valuation.lowStockCount > 0 || expiringCount > 0 -> onNavigateStock()
                                overdueCustomerCount > 0 -> (onOpenOverdueKhata ?: onNavigateCustomers)()
                                else -> onSyncClick()
                            }
                        },
                        modifier = Modifier.testTag("dashboard_alert_marquee")
                    )
                }
            }

            // 3. Actionable Exceptions Only (no 4 empty boxes when counts are 0)
            item(key = "attention", contentType = "dashboard_attention") {
                DashboardAttentionStrip(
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

            // 4. Tighter 2x2 Key Metrics Grid (Monekin tonal badges + ezBookkeeping color-coded amounts)
            if ("profit" !in hiddenWidgets || "credit" !in hiddenWidgets || "stock" !in hiddenWidgets) {
                item(key = "kpis", contentType = "dashboard_kpis") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if ("profit" !in hiddenWidgets || "credit" !in hiddenWidgets) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if ("profit" !in hiddenWidgets) {
                                    if (canSeeProfit) {
                                        val netToday = todaySales.grossProfit - todayExpensesTotal
                                        val profitKind = if (netToday < 0.0) MoneyKind.EXPENSE else MoneyKind.INCOME
                                        val profitSubtitle = when {
                                            todayExpensesTotal > 0.0 -> "Net ${NexusFormatters.formatMoneyWhole(currencySymbol, netToday)}"
                                            todaySales.billCount > 0 -> "View insights"
                                            else -> "No sales yet"
                                        }
                                        DashboardKpiTile(
                                            title = stringResource(R.string.dash_gross_profit),
                                            value = NexusFormatters.formatMoney(currencySymbol, todaySales.grossProfit),
                                            subtitle = profitSubtitle,
                                            icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                            kind = profitKind,
                                            valueColored = todaySales.grossProfit != 0.0 || netToday < 0.0,
                                            onClick = if (canReconcile && featureFlags.financeReports) onNavigateInsights else onNavigateFinance,
                                            modifier = Modifier.weight(1f).testTag("kpi_profit_card")
                                        )
                                    } else {
                                        DashboardKpiTile(
                                            title = stringResource(R.string.dash_gross_profit),
                                            value = "Hidden",
                                            subtitle = "Role-restricted",
                                            icon = Icons.Rounded.Lock,
                                            kind = MoneyKind.DEFAULT,
                                            valueColored = false,
                                            modifier = Modifier.weight(1f).testTag("kpi_profit_card")
                                        )
                                    }
                                }
                                if ("credit" !in hiddenWidgets) {
                                    val creditKind = if (overdueCustomerCount > 0) MoneyKind.EXPENSE else MoneyKind.NEUTRAL
                                    DashboardKpiTile(
                                        title = stringResource(R.string.dash_receivables),
                                        value = NexusFormatters.formatMoney(currencySymbol, totalReceivables),
                                        subtitle = if (overdueCustomerCount > 0) "$overdueCustomerCount overdue" else "Collect dues",
                                        icon = Icons.Rounded.AccountBalanceWallet,
                                        kind = creditKind,
                                        valueColored = overdueCustomerCount > 0,
                                        onClick = if (featureFlags.creditLedger) onNavigateCustomers else null,
                                        modifier = Modifier.weight(1f).testTag("kpi_receivables_card")
                                    )
                                }
                            }
                        }
                        if ("stock" !in hiddenWidgets) {
                            val stockAlerts = valuation.lowStockCount + valuation.outOfStockCount + expiringCount + overdueCustomerCount
                            val totalAlerts = stockAlerts + pendingSyncCount
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                DashboardKpiTile(
                                    title = stringResource(R.string.dash_inventory_val),
                                    value = if (canViewCost) {
                                        NexusFormatters.formatMoney(currencySymbol, valuation.totalValue)
                                    } else {
                                        "${valuation.productCount} SKUs"
                                    },
                                    subtitle = if (canViewCost) {
                                        "Payables ${NexusFormatters.formatMoneyWhole(currencySymbol, totalPayables)}"
                                    } else {
                                        "Open stock"
                                    },
                                    icon = Icons.Rounded.Inventory2,
                                    kind = MoneyKind.NEUTRAL,
                                    valueColored = false,
                                    onClick = onNavigateStock,
                                    modifier = Modifier.weight(1f).testTag("kpi_stock_card")
                                )
                                DashboardKpiTile(
                                    title = stringResource(R.string.dash_alerts),
                                    value = if (totalAlerts > 0) "$totalAlerts Alerts" else "All Clear",
                                    subtitle = if (stockAlerts > 0) {
                                        "${valuation.lowStockCount + valuation.outOfStockCount} stock · $expiringCount exp"
                                    } else if (org.pharmacyMode) {
                                        "Pharmacy ON"
                                    } else {
                                        "Tax: ${org.taxScheme}"
                                    },
                                    icon = if (totalAlerts > 0) Icons.Rounded.WarningAmber else Icons.Rounded.AdminPanelSettings,
                                    kind = if (totalAlerts > 0) MoneyKind.WARNING else MoneyKind.INCOME,
                                    valueColored = totalAlerts > 0,
                                    onClick = if (stockAlerts > 0) onNavigateStock else onSyncClick,
                                    modifier = Modifier.weight(1f).testTag("kpi_alerts_card")
                                )
                            }
                        }
                    }
                }
            }

            // 5. Revenue Trend Chart
            if ("sales" !in hiddenWidgets) {
                item(key = "chart", contentType = "dashboard_chart") {
                    InteractiveRevenueChartCard(
                        range = chartRange,
                        onRangeChange = { chartRange = it },
                        points = chartPoints,
                        currencyCode = currencySymbol,
                        onEmptyCtaClick = onNavigatePos
                    )
                }
            }

            // 6. Clean Uniform Quick Actions Row (restrained primary/neutral tint, no rainbow)
            item(key = "quick_actions", contentType = "dashboard_quick_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InsetSectionHeader(stringResource(R.string.dash_quick_actions))
                    val actionTint = MaterialTheme.colorScheme.primary
                    val actionBg = MaterialTheme.colorScheme.primaryContainer
                    val utilityTint = MaterialTheme.colorScheme.onSurfaceVariant
                    val utilityBg = semantics.tonalSurface
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        QuickActionTile(
                            label = "POS Bill",
                            icon = Icons.Rounded.PointOfSale,
                            iconTint = actionTint,
                            iconContainer = actionBg,
                            onClick = onNavigatePos,
                            modifier = Modifier.testTag("quick_pos_tile")
                        )
                        QuickActionTile(
                            label = "Stock",
                            icon = Icons.Rounded.Inventory2,
                            iconTint = actionTint,
                            iconContainer = actionBg,
                            onClick = onNavigateStock,
                            modifier = Modifier.testTag("quick_stock_tile")
                        )
                        if (featureFlags.creditLedger) {
                            QuickActionTile(
                                label = "Khata",
                                icon = Icons.Rounded.AccountBalanceWallet,
                                iconTint = actionTint,
                                iconContainer = actionBg,
                                onClick = onNavigateCustomers,
                                modifier = Modifier.testTag("quick_customers_tile")
                            )
                        }
                        if (canReconcile && featureFlags.financeReports) {
                            QuickActionTile(
                                label = "Reports",
                                icon = Icons.Rounded.Assessment,
                                iconTint = actionTint,
                                iconContainer = actionBg,
                                onClick = onNavigateFinance,
                                modifier = Modifier.testTag("quick_reports_tile")
                            )
                            QuickActionTile(
                                label = "Insights",
                                icon = Icons.Rounded.AutoAwesome,
                                iconTint = actionTint,
                                iconContainer = actionBg,
                                onClick = onNavigateInsights,
                                modifier = Modifier.testTag("quick_insights_tile")
                            )
                        }
                        if (featureFlags.restaurantMode) {
                            QuickActionTile(
                                label = "Tables",
                                icon = Icons.Rounded.Restaurant,
                                iconTint = actionTint,
                                iconContainer = actionBg,
                                onClick = onNavigateRestaurant,
                                modifier = Modifier.testTag("quick_restaurant_tile")
                            )
                        }
                        if (featureFlags.loyalty) {
                            QuickActionTile(
                                label = "Loyalty",
                                icon = Icons.Rounded.QrCode2,
                                iconTint = actionTint,
                                iconContainer = actionBg,
                                onClick = onNavigateLoyalty,
                                modifier = Modifier.testTag("quick_loyalty_tile")
                            )
                        }
                        QuickActionTile(
                            label = "Sync",
                            icon = Icons.Rounded.CloudSync,
                            iconTint = utilityTint,
                            iconContainer = utilityBg,
                            onClick = onSyncClick,
                            modifier = Modifier.testTag("quick_sync_tile")
                        )
                        if (canManageStaff) {
                            QuickActionTile(
                                label = "Staff",
                                icon = Icons.Rounded.Group,
                                iconTint = utilityTint,
                                iconContainer = utilityBg,
                                onClick = onNavigateStaff,
                                modifier = Modifier.testTag("quick_staff_tile")
                            )
                        }
                        if (canSeeAudit) {
                            QuickActionTile(
                                label = "Audit",
                                icon = Icons.Rounded.History,
                                iconTint = utilityTint,
                                iconContainer = utilityBg,
                                onClick = onNavigateAudit,
                                modifier = Modifier.testTag("quick_audit_tile")
                            )
                        }
                        if (canManageSettings) {
                            QuickActionTile(
                                label = "Modules",
                                icon = Icons.Rounded.Tune,
                                iconTint = utilityTint,
                                iconContainer = utilityBg,
                                onClick = onNavigateFeatures,
                                modifier = Modifier.testTag("quick_features_tile")
                            )
                            QuickActionTile(
                                label = "Settings",
                                icon = Icons.Rounded.Settings,
                                iconTint = utilityTint,
                                iconContainer = utilityBg,
                                onClick = onNavigateSettings,
                                modifier = Modifier.testTag("quick_settings_tile")
                            )
                        }
                    }
                }
            }

            // 7. Date-Grouped Recent Activity Feed
            if ("activity" !in hiddenWidgets) {
                item(key = "activity", contentType = "dashboard_activity") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        InsetSectionHeader(
                            title = stringResource(R.string.dash_recent_activity),
                            actionText = if (canSeeAudit) "View All" else null,
                            onActionClick = if (canSeeAudit) onNavigateAudit else null
                        )
                        if (auditLogs.isEmpty()) {
                            InsetSectionCard {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryIconBadge(
                                        icon = Icons.Rounded.PointOfSale,
                                        tint = MaterialTheme.colorScheme.primary,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        size = 34.dp,
                                        iconSize = 18.dp,
                                        cornerRadius = 10.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = stringResource(R.string.dash_no_transactions),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            DashboardActivityGroup(entries = auditLogs.take(5))
                        }
                    }
                }
            }
        }
        }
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

/**
 * Clean borderless KPI card relying on tonal separation, crisp hierarchy,
 * and semantic color strictly on meaningful figures/alerts.
 */
@Composable
private fun DashboardKpiTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    kind: MoneyKind,
    valueColored: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val semantics = LocalNexusSemanticColors.current
    val accent = moneyColorFor(kind)
    val isUrgent = kind == MoneyKind.EXPENSE && valueColored
    val valueColor = if (valueColored && kind != MoneyKind.DEFAULT) accent else MaterialTheme.colorScheme.onSurface
    val iconTint = when {
        isUrgent -> semantics.expense
        valueColored && kind == MoneyKind.INCOME -> semantics.income
        valueColored && kind == MoneyKind.WARNING -> semantics.warning
        else -> MaterialTheme.colorScheme.primary
    }
    val iconBg = when {
        isUrgent -> semantics.expenseContainer
        valueColored && kind == MoneyKind.INCOME -> semantics.incomeContainer
        valueColored && kind == MoneyKind.WARNING -> semantics.warningContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val cardBg = if (isUrgent) {
        semantics.expenseContainer.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    val inner: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle creative diagonal corner glow behind the KPI icon
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .height(48.dp)
                    .width(64.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            colors = listOf(iconBg.copy(alpha = 0.55f), Color.Transparent)
                        )
                    )
            )
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    CategoryIconBadge(
                        icon = icon,
                        contentDescription = title,
                        tint = iconTint,
                        containerColor = iconBg,
                        size = 28.dp,
                        iconSize = 15.dp,
                        cornerRadius = 9.dp
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUrgent) semantics.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Sleek bottom accent pill bar for urgent or highlighted metrics (zero border boxes)
            if (valueColored && kind != MoneyKind.DEFAULT) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = 0.dp)
                        .width(34.dp)
                        .height(3.dp)
                        .background(
                            color = iconTint.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
                        )
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(NexusRadius.lg),
            color = cardBg,
            shadowElevation = if (isUrgent) 2.dp else 1.dp,
            modifier = modifier
        ) {
            inner()
        }
    } else {
        Surface(
            shape = RoundedCornerShape(NexusRadius.lg),
            color = cardBg,
            shadowElevation = if (isUrgent) 2.dp else 1.dp,
            modifier = modifier
        ) {
            inner()
        }
    }
}
