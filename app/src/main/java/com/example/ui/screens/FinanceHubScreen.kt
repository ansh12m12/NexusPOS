package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.example.ui.components.NexusTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.AnalyticsSnapshot
import com.example.core.data.ReportPeriod
import com.example.core.data.TrendBucket
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.domain.ValidationGuards
import com.example.core.hardware.ReportPdfGenerator
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.FinanceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.core.util.NexusFormatters
import java.util.Date
import java.util.Locale

private val expenseCategories = listOf("RENT", "UTILITIES", "SALARY", "SUPPLIES", "TRANSPORT", "MAINTENANCE", "MARKETING", "OTHER")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceHubScreen(
    vm: FinanceViewModel,
    org: OrganisationEntity,
    actor: EmployeeEntity,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    initialTab: Int = 0,
    defaultCountryCode: String = "91"
) {
    BackHandler { onBack() }

    val role = EmployeeRole.fromRaw(actor.role)
    val canReconcile = RbacPolicy.hasPermission(role, Permission.CASH_RECONCILIATION)
    val canSeeProfit = RbacPolicy.hasPermission(role, Permission.VIEW_COST_AND_PROFIT)
    val canDeleteExpense = RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS)

    if (!canReconcile) {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            TopAppBar(
                title = { Text("Reports & Finance") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                AccessRestrictedCard(description = "Reports, expenses, and cash drawer reconciliation require Manager or Owner role.")
            }
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val period by vm.selectedPeriod.collectAsStateWithLifecycle()
    val analytics by vm.analytics.collectAsStateWithLifecycle()
    val insights by vm.insights.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val openDrawer by vm.openDrawer.collectAsStateWithLifecycle()
    val liveCash by vm.liveCash.collectAsStateWithLifecycle()
    val sessions by vm.drawerSessions.collectAsStateWithLifecycle()
    val closedSessions = remember(sessions) { sessions.filter { it.status == "CLOSED" } }

    LaunchedEffect(openDrawer) {
        vm.refreshLiveCash(openDrawer)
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

    LaunchedEffect(period, org.businessName, currencySymbol, canSeeProfit) {
        vm.refreshInsights(
            businessName = org.businessName,
            currencySymbol = currencySymbol,
            includeProfit = canSeeProfit
        )
    }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var expenseFilter by remember { mutableStateOf("ALL") }
    var showAddExpense by remember { mutableStateOf(false) }
    var showOpenDrawer by remember { mutableStateOf(false) }
    var showCloseDrawer by remember { mutableStateOf(false) }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val snap = analytics
        if (uri != null && snap != null) {
            scope.launch {
                ValidationGuards.runGuarded {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ReportPdfGenerator.writeReportPdf(out, org, snap, currencySymbol)
                        } ?: error("Cannot write PDF")
                    }
                }.onSuccess { onShowMessage("Saved PDF report (${snap.period.label})") }
                    .onFailure { onShowMessage("PDF export failed: ${it.message}") }
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val snap = analytics
        if (uri != null && snap != null) {
            scope.launch {
                ValidationGuards.runGuarded {
                    val csv = vm.exportCsv(snap)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot write CSV")
                    }
                }.onSuccess { onShowMessage("Exported CSV analytics report") }
                    .onFailure { onShowMessage("CSV export failed: ${it.message}") }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text("Reports, Expenses & Cash") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        vm.refreshAnalytics()
                        vm.refreshInsights(org.businessName, currencySymbol, canSeeProfit)
                        vm.refreshLiveCash(openDrawer)
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh reports")
                    }
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                com.example.ui.components.NexusGliderTabs(
                    items = listOf("Analytics", "Insights", "Expenses", "Cash").map { label ->
                        com.example.ui.components.NexusGliderTabItem(
                            label = label,
                            testTag = "finance_tab_${label.lowercase().replace(" ", "_")}"
                        )
                    },
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )
            }

            when (selectedTab) {
                0 -> AnalyticsTab(
                    period = period,
                    snapshot = analytics,
                    canSeeProfit = canSeeProfit,
                    currencySymbol = currencySymbol,
                    onSelectPeriod = vm::selectPeriod,
                    onExportPdf = { pdfLauncher.launch("nexuspos_report_${period.shortLabel.lowercase()}.pdf") },
                    onExportCsv = { csvLauncher.launch("nexuspos_report_${period.shortLabel.lowercase()}.csv") },
                    modifier = Modifier.weight(1f)
                )

                1 -> BusinessInsightsTab(
                    period = period,
                    snapshot = insights,
                    businessName = org.businessName,
                    ownerPhone = org.phone,
                    defaultCountryCode = defaultCountryCode,
                    canSeeProfit = canSeeProfit,
                    currencySymbol = currencySymbol,
                    onSelectPeriod = vm::selectPeriod,
                    onShowMessage = onShowMessage,
                    modifier = Modifier.weight(1f)
                )

                2 -> {
                    val filtered = remember(expenses, expenseFilter) {
                        if (expenseFilter == "ALL") expenses else expenses.filter { it.category == expenseFilter }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                FilterChip(selected = expenseFilter == "ALL", onClick = { expenseFilter = "ALL" }, label = { Text("All") })
                                expenseCategories.forEach { cat ->
                                    FilterChip(
                                        selected = expenseFilter == cat,
                                        onClick = { expenseFilter = cat },
                                        label = { Text(cat.lowercase().replaceFirstChar { it.uppercase() }) }
                                    )
                                }
                            }
                        }
                        if (filtered.isEmpty()) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            if (expenseFilter == "ALL") "No expenses recorded yet." else "No expenses in this category yet.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedButton(
                                            onClick = { showAddExpense = true },
                                            modifier = Modifier.testTag("finance_empty_add_expense_button")
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Add Expense")
                                        }
                                    }
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }, contentType = { "expense_row" }) { e ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, LocalNexusSemanticColors.current.borderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${e.title} (${e.category})", style = MaterialTheme.typography.titleSmall)
                                            Text("${e.paymentMode} · ${e.employeeName} · ${NexusFormatters.formatDateTimeShort(e.incurredAtMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (e.note.isNotBlank()) Text(e.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(
                                            text = fmtMoney(currencySymbol, e.amount),
                                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (canDeleteExpense) {
                                            IconButton(onClick = {
                                                vm.deleteExpense(actor, e.id) { res ->
                                                    res.onSuccess { onShowMessage("Deleted expense '${e.title}'") }
                                                        .onFailure { onShowMessage(it.message ?: "Delete failed") }
                                                }
                                            }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete expense", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            val open = openDrawer
                            val semantics = LocalNexusSemanticColors.current
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = if (open != null) semantics.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (open != null) semantics.success.copy(alpha = 0.35f) else semantics.borderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = if (open != null) "Cash Drawer OPEN (by ${open.openedBy})" else "Cash Drawer CLOSED",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (open != null && liveCash != null) {
                                        val lc = liveCash!!
                                        Text("Opened: ${NexusFormatters.formatDateTimeShort(open.openedAtMs)}", style = MaterialTheme.typography.bodySmall)
                                        CashRow("Opening Float", fmtMoney(currencySymbol, lc.openingFloat))
                                        CashRow("+ Cash Sales", fmtMoney(currencySymbol, lc.cashSales))
                                        CashRow("+ Credit Collections (Cash)", fmtMoney(currencySymbol, lc.cashCollections))
                                        CashRow("- Cash Refunds", fmtMoney(currencySymbol, lc.cashRefunds))
                                        CashRow("- Cash Expenses", fmtMoney(currencySymbol, lc.cashExpenses))
                                        CashRow("Expected Cash in Drawer", fmtMoney(currencySymbol, lc.expectedCash), bold = true)
                                        Spacer(Modifier.height(6.dp))
                                        Button(onClick = { showCloseDrawer = true }, modifier = Modifier.fillMaxWidth()) {
                                            Text("Close & Reconcile Register")
                                        }
                                    } else {
                                        Text("Open a register session with your starting cash float to track daily over/short variance.", style = MaterialTheme.typography.bodySmall)
                                        Button(onClick = { showOpenDrawer = true }, modifier = Modifier.fillMaxWidth()) {
                                            Icon(Icons.Rounded.PointOfSale, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Open Cash Register")
                                        }
                                    }
                                }
                            }
                        }

                        if (closedSessions.isNotEmpty()) {
                            item { Text("Past Reconciliations", style = MaterialTheme.typography.titleSmall) }
                            items(closedSessions, key = { it.id }, contentType = { "closed_session_row" }) { s ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(NexusFormatters.formatDateTimeShort(s.closedAtMs), style = MaterialTheme.typography.titleSmall)
                                            val shortOrOver = when {
                                                s.variance < -0.01 -> "SHORT ${fmtMoney(currencySymbol, kotlin.math.abs(s.variance))}"
                                                s.variance > 0.01 -> "OVER ${fmtMoney(currencySymbol, s.variance)}"
                                                else -> "BALANCED"
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = if (kotlin.math.abs(s.variance) < 0.01) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                                            ) {
                                                Text(shortOrOver, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                            }
                                        }
                                        Text("Expected ${fmtMoney(currencySymbol, s.expectedCash)} · Counted ${fmtMoney(currencySymbol, s.countedCash)}", style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle))
                                        Text("Closed by ${s.closedBy}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedTab == 2) {
            FloatingActionButton(
                onClick = { showAddExpense = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("finance_add_expense_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add expense")
            }
        }
    }

    if (showAddExpense) {
        AddExpenseDialog(
            currencySymbol = currencySymbol,
            onSave = { cat, title, amt, mode, vendor, note ->
                vm.recordExpense(actor, cat, title, amt, mode, vendor, note) { res ->
                    res.onSuccess {
                        showAddExpense = false
                        onShowMessage("Recorded expense '$title'")
                    }.onFailure { onShowMessage(it.message ?: "Failed") }
                }
            },
            onDismiss = { showAddExpense = false }
        )
    }

    if (showOpenDrawer) {
        SingleAmountDialog(
            title = "Open Cash Register",
            label = "Starting Cash Float ($currencySymbol)",
            confirmLabel = "Open Register",
            onConfirm = { amt, notes ->
                vm.openDrawer(actor, amt, notes) { res ->
                    res.onSuccess {
                        showOpenDrawer = false
                        onShowMessage("Cash register opened")
                    }.onFailure { onShowMessage(it.message ?: "Failed") }
                }
            },
            onDismiss = { showOpenDrawer = false }
        )
    }

    if (showCloseDrawer) {
        SingleAmountDialog(
            title = "Close & Reconcile Register",
            label = "Actual Counted Cash ($currencySymbol)",
            subtitle = liveCash?.let { "Expected cash: ${fmtMoney(currencySymbol, it.expectedCash)}" },
            confirmLabel = "Close Register",
            onConfirm = { amt, notes ->
                vm.closeDrawer(actor, amt, notes) { res ->
                    res.onSuccess {
                        showCloseDrawer = false
                        onShowMessage("Register closed (Variance: ${fmtMoney(currencySymbol, it.variance)})")
                    }.onFailure { onShowMessage(it.message ?: "Failed") }
                }
            },
            onDismiss = { showCloseDrawer = false }
        )
    }
}

@Composable
private fun AnalyticsTab(
    period: ReportPeriod,
    snapshot: AnalyticsSnapshot?,
    canSeeProfit: Boolean,
    currencySymbol: String,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ReportPeriod.entries.forEach { p ->
                    FilterChip(selected = period == p, onClick = { onSelectPeriod(p) }, label = { Text(p.shortLabel) })
                }
            }
        }
        if (snapshot == null) return@LazyColumn

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiMetricCard(
                    title = "Sales (${snapshot.metrics.billCount})",
                    value = fmtMoney(currencySymbol, snapshot.metrics.grossSales),
                    subtitle = "Avg ${fmtMoney(currencySymbol, snapshot.metrics.averageBill)}",
                    icon = Icons.Rounded.PointOfSale,
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Net Profit",
                    value = if (canSeeProfit) fmtMoney(currencySymbol, snapshot.netProfit) else "Hidden",
                    subtitle = if (canSeeProfit) "Exp ${fmtMoney(currencySymbol, snapshot.totalExpenses)}" else "Owner/Manager only",
                    icon = Icons.Rounded.TrendingUp,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onExportPdf, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Export PDF")
                }
                OutlinedButton(onClick = onExportCsv, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Export CSV")
                }
            }
        }

        item {
            SalesTrendBarChart(trend = snapshot.trend, currencySymbol = currencySymbol)
        }

        if (snapshot.paymentSplits.isNotEmpty()) {
            val totalPay = snapshot.paymentSplits
                .sumOf { if (it.total.isFinite()) it.total.coerceAtLeast(0.0) else 0.0 }
                .coerceAtLeast(1.0)
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Payment Mix", style = MaterialTheme.typography.titleSmall)
                        snapshot.paymentSplits.forEach { sp ->
                            val safeTotal = if (sp.total.isFinite()) sp.total.coerceAtLeast(0.0) else 0.0
                            val frac = (safeTotal / totalPay).toFloat().coerceIn(0f, 1f)
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(sp.method, style = MaterialTheme.typography.bodySmall)
                                    Text(fmtMoney(currencySymbol, sp.total), style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle))
                                }
                                LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(6.dp))
                            }
                        }
                    }
                }
            }
        }

        if (snapshot.topProducts.isNotEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Top Selling Products", style = MaterialTheme.typography.titleSmall)
                        snapshot.topProducts.forEach { tp ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${tp.productName} (${trimPosQty(tp.qtySold)})", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(fmtMoney(currencySymbol, tp.revenue), style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SalesTrendBarChart(trend: List<TrendBucket>, currencySymbol: String) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sales Trend", style = MaterialTheme.typography.titleSmall)
            if (trend.isEmpty()) {
                Text("No sales recorded in this period yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val maxVal = trend.maxOf { if (it.amount.isFinite()) it.amount else 0.0 }.coerceAtLeast(1.0)
                Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                    val count = trend.size.coerceAtLeast(1)
                    val gap = 12f
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(8f)
                    trend.forEachIndexed { idx, bucket ->
                        val left = idx * (barW + gap)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        val safeAmt = if (bucket.amount.isFinite()) bucket.amount.coerceAtLeast(0.0) else 0.0
                        val h = ((safeAmt / maxVal) * size.height).toFloat().coerceIn(4f, size.height)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(trend.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Peak ${fmtMoney(currencySymbol, maxVal)}", style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(trend.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun CashRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle), fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun AddExpenseDialog(
    currencySymbol: String,
    onSave: (cat: String, title: String, amount: Double, mode: String, vendor: String, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var category by remember { mutableStateOf("SUPPLIES") }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("CASH") }
    var vendor by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    expenseCategories.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                NexusTextField(value = title, onValueChange = { title = it }, label = "Title", infoText = "Short description of the operating expense shown in P&L reports.", infoExample = "Electricity bill", modifier = Modifier.fillMaxWidth())
                NexusTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "Amount ($currencySymbol)",
                    infoText = "Total expense amount paid out. Deducted from net profit in financial analytics.",
                    infoExample = "1850.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "UPI", "CARD", "BANK").forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                NexusTextField(value = vendor, onValueChange = { vendor = it }, label = "Vendor (optional)", infoText = "Payee, utility provider, or staff name who received this payment.", infoExample = "City Power Co.", modifier = Modifier.fillMaxWidth())
                NexusTextField(value = note, onValueChange = { note = it }, label = "Note (optional)", infoText = "Optional bill number or payment reference for bookkeeping.", infoExample = "Bill #OCT-2026", modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = { onSave(category, title, amountText.toDoubleOrNull() ?: 0.0, mode, vendor, note) },
                enabled = title.trim().length >= 2 && (amountText.toDoubleOrNull() ?: 0.0) > 0.0
            ) { Text("Save") }
        }
    )
}

@Composable
private fun SingleAmountDialog(
    title: String,
    label: String,
    subtitle: String? = null,
    confirmLabel: String,
    onConfirm: (Double, String) -> Unit,
    onDismiss: () -> Unit
) {
    var amtText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                NexusTextField(
                    value = amtText,
                    onValueChange = { amtText = it },
                    label = label,
                    infoText = "Cash amount counted or moved for the drawer shift log.",
                    infoExample = "5000.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(value = notes, onValueChange = { notes = it }, label = "Notes (optional)", infoText = "Optional explanation for any cash-in, cash-out, or drawer variance.", infoExample = "Opening float for morning shift", modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = { onConfirm(amtText.toDoubleOrNull() ?: 0.0, notes) },
                enabled = (amtText.toDoubleOrNull() ?: -1.0) >= 0.0
            ) { Text(confirmLabel) }
        }
    )
}
