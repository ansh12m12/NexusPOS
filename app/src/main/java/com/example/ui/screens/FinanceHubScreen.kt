package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.AnalyticsSnapshot
import com.example.core.data.ReportPeriod
import com.example.core.data.TrendBucket
import com.example.core.database.EmployeeEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.OrganisationEntity
import com.example.core.domain.ValidationGuards
import com.example.core.hardware.ReportPdfGenerator
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.core.util.NexusFormatters
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.components.AnimatedTabularNumber
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CollapsibleFormSection
import com.example.ui.components.CookbookChartSlice
import com.example.ui.components.CookbookDonutChart
import com.example.ui.components.DateGroupHeader
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.InsetSectionHeader
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusFormDialog
import com.example.ui.components.NexusTextField
import com.example.ui.components.SplitMeterBar
import com.example.ui.theme.EbkPrimaryDeepDark
import com.example.ui.theme.EbkPrimaryDeepLight
import com.example.ui.theme.EbkPrimaryLight
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.adaptiveHeroGradient
import com.example.ui.viewmodel.FinanceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private val expenseCategories = listOf("RENT", "UTILITIES", "SALARY", "SUPPLIES", "TRANSPORT", "MAINTENANCE", "MARKETING", "OTHER")

private fun expenseCategoryIcon(category: String): ImageVector = when (category.uppercase()) {
    "RENT" -> Icons.Rounded.Home
    "UTILITIES" -> Icons.Rounded.Bolt
    "SALARY" -> Icons.Rounded.Groups
    "SUPPLIES" -> Icons.Rounded.Inventory2
    "TRANSPORT" -> Icons.Rounded.LocalShipping
    "MAINTENANCE" -> Icons.Rounded.Handyman
    "MARKETING" -> Icons.Rounded.Campaign
    else -> Icons.Rounded.Category
}

private sealed interface ExpenseTimelineRow {
    val key: String
    data class DayHeader(val dateLabel: String, val totalAmount: Double) : ExpenseTimelineRow {
        override val key: String = "exp_hdr:$dateLabel"
    }
    data class Entry(
        val expense: ExpenseEntity,
        val isFirst: Boolean,
        val isLast: Boolean
    ) : ExpenseTimelineRow {
        override val key: String = expense.id
    }
}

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
    val selectedBranchId by vm.selectedBranchId.collectAsStateWithLifecycle()
    val analytics by vm.analytics.collectAsStateWithLifecycle()
    val insights by vm.insights.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val openDrawer by vm.openDrawer.collectAsStateWithLifecycle()
    val drawerMovements by vm.drawerMovements.collectAsStateWithLifecycle()
    val liveCash by vm.liveCash.collectAsStateWithLifecycle()
    val sessions by vm.drawerSessions.collectAsStateWithLifecycle()
    val closedSessions = remember(sessions) { sessions.filter { it.status == "CLOSED" } }

    LaunchedEffect(openDrawer, drawerMovements.size) {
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
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showOpenDrawer by remember { mutableStateOf(false) }
    var showCloseDrawer by remember { mutableStateOf(false) }
    var drawerMovementType by remember { mutableStateOf<String?>(null) }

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
                    selectedBranchId = selectedBranchId,
                    currentBranchId = vm.branchId,
                    snapshot = analytics,
                    canSeeProfit = canSeeProfit,
                    currencySymbol = currencySymbol,
                    onSelectPeriod = vm::selectPeriod,
                    onSelectBranchFilter = vm::selectBranchFilter,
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
                    val semantics = LocalNexusSemanticColors.current
                    val filtered = remember(expenses, expenseFilter) {
                        if (expenseFilter == "ALL") expenses else expenses.filter { it.category == expenseFilter }
                    }
                    val totalFiltered = remember(filtered) { filtered.sumOf { it.amount } }
                    val timelineRows = remember(filtered) {
                        val sorted = filtered.sortedByDescending { it.incurredAtMs }
                        val grouped = linkedMapOf<String, MutableList<ExpenseEntity>>()
                        sorted.forEach { e ->
                            val lbl = NexusFormatters.formatDateHeader(e.incurredAtMs)
                            grouped.getOrPut(lbl) { mutableListOf() }.add(e)
                        }
                        buildList {
                            grouped.forEach { (dateLabel, dayItems) ->
                                add(ExpenseTimelineRow.DayHeader(dateLabel, dayItems.sumOf { it.amount }))
                                dayItems.forEachIndexed { idx, item ->
                                    add(
                                        ExpenseTimelineRow.Entry(
                                            expense = item,
                                            isFirst = idx == 0,
                                            isLast = idx == dayItems.lastIndex
                                        )
                                    )
                                }
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                                if (filtered.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(NexusRadius.lg),
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = NexusElevation.card,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = if (expenseFilter == "ALL") "TOTAL RECORDED EXPENSES" else "${expenseFilter} EXPENSES",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        letterSpacing = 0.7.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "${filtered.size} entr${if (filtered.size == 1) "y" else "ies"}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            MoneyAmountText(
                                                amount = totalFiltered,
                                                currencySymbol = currencySymbol,
                                                kind = MoneyKind.EXPENSE,
                                                showSign = true,
                                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }
                                val expenseByCategory = remember(expenses) {
                                    expenses
                                        .groupBy { it.category }
                                        .mapValues { (_, list) -> list.sumOf { it.amount } }
                                        .entries
                                        .sortedByDescending { it.value }
                                }
                                if (expenseByCategory.size >= 2) {
                                    val palette = listOf(
                                        semantics.expense,
                                        semantics.warning,
                                        MaterialTheme.colorScheme.primary,
                                        Color(0xFF0EA5E9),
                                        Color(0xFF6366F1),
                                        semantics.income
                                    )
                                    val slices = expenseByCategory.take(6).mapIndexed { idx, entry ->
                                        CookbookChartSlice(
                                            id = entry.key,
                                            label = entry.key.lowercase().replaceFirstChar { it.uppercase() },
                                            value = entry.value,
                                            color = palette[idx % palette.size],
                                            formattedValue = fmtMoney(currencySymbol, entry.value)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(NexusRadius.lg),
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = NexusElevation.card,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        CookbookDonutChart(
                                            slices = slices,
                                            centerTitle = "All Expenses",
                                            centerValue = fmtMoney(currencySymbol, expenses.sumOf { it.amount }),
                                            onSliceSelected = { slice ->
                                                expenseFilter = slice?.id ?: "ALL"
                                            },
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    CapsuleFilterChip(
                                        label = "All",
                                        selected = expenseFilter == "ALL",
                                        onClick = { expenseFilter = "ALL" }
                                    )
                                    expenseCategories.forEach { cat ->
                                        CapsuleFilterChip(
                                            label = cat.lowercase().replaceFirstChar { it.uppercase() },
                                            selected = expenseFilter == cat,
                                            onClick = { expenseFilter = cat }
                                        )
                                    }
                                }
                            }
                        }
                        if (timelineRows.isEmpty()) {
                            item {
                                InsetSectionCard(modifier = Modifier.padding(top = 8.dp)) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                if (expenseFilter == "ALL") "No expenses recorded yet." else "No expenses in this category yet.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Button(
                                                onClick = { showAddExpense = true },
                                                shape = RoundedCornerShape(NexusRadius.md),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("finance_empty_add_expense_button")
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Add Expense")
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            items(timelineRows, key = { it.key }, contentType = { row ->
                                if (row is ExpenseTimelineRow.DayHeader) "exp_hdr" else "exp_row"
                            }) { row ->
                                when (row) {
                                    is ExpenseTimelineRow.DayHeader -> {
                                        DateGroupHeader(
                                            dateLabel = row.dateLabel,
                                            summaryText = "-${fmtMoney(currencySymbol, row.totalAmount)}",
                                            summaryKind = MoneyKind.EXPENSE,
                                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                                        )
                                    }
                                    is ExpenseTimelineRow.Entry -> {
                                        val e = row.expense
                                        val rowShape = RoundedCornerShape(
                                            topStart = if (row.isFirst) NexusRadius.lg else 0.dp,
                                            topEnd = if (row.isFirst) NexusRadius.lg else 0.dp,
                                            bottomStart = if (row.isLast) NexusRadius.lg else 0.dp,
                                            bottomEnd = if (row.isLast) NexusRadius.lg else 0.dp
                                        )
                                        Surface(
                                            shape = rowShape,
                                            color = MaterialTheme.colorScheme.surface,
                                            shadowElevation = if (row.isFirst || row.isLast) NexusElevation.card else 0.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(
                                                            start = 12.dp,
                                                            end = 4.dp,
                                                            top = 10.dp,
                                                            bottom = 4.dp
                                                        ),
                                                    verticalAlignment = Alignment.Top,
                                                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                                                ) {
                                                    CategoryIconBadge(
                                                        icon = expenseCategoryIcon(e.category),
                                                        tint = semantics.expense,
                                                        containerColor = semantics.expenseContainer,
                                                        size = 38.dp,
                                                        iconSize = 19.dp,
                                                        cornerRadius = 11.dp,
                                                        modifier = Modifier.padding(top = 2.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(end = 10.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = e.title,
                                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                            )
                                                            MoneyAmountText(
                                                                amount = e.amount,
                                                                currencySymbol = currencySymbol,
                                                                kind = MoneyKind.EXPENSE,
                                                                showSign = true,
                                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                                            )
                                                        }
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column(
                                                                modifier = Modifier.weight(1f).padding(end = 4.dp),
                                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                                            ) {
                                                                Text(
                                                                    text = "${e.category.lowercase().replaceFirstChar { it.uppercase() }} · ${e.paymentMode} · ${e.employeeName}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                if (e.referenceNo.isNotBlank() || e.vendorName.isNotBlank()) {
                                                                    Text(
                                                                        text = listOfNotNull(
                                                                            e.vendorName.takeIf { it.isNotBlank() },
                                                                            e.referenceNo.takeIf { it.isNotBlank() }?.let { "Ref $it" }
                                                                        ).joinToString(" · "),
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                                if (e.note.isNotBlank()) {
                                                                    Text(
                                                                        text = e.note,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            }
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                IconButton(
                                                                    onClick = { editingExpense = e },
                                                                    modifier = Modifier.testTag("edit_expense_${e.id}")
                                                                ) {
                                                                    Icon(
                                                                        Icons.Rounded.Edit,
                                                                        contentDescription = "Edit expense",
                                                                        tint = MaterialTheme.colorScheme.primary,
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                }
                                                                if (canDeleteExpense) {
                                                                    IconButton(
                                                                        onClick = {
                                                                            vm.deleteExpense(actor, e.id) { res ->
                                                                                res.onSuccess { onShowMessage("Deleted expense '${e.title}'") }
                                                                                    .onFailure { onShowMessage(it.message ?: "Delete failed") }
                                                                            }
                                                                        },
                                                                        modifier = Modifier.testTag("delete_expense_${e.id}")
                                                                    ) {
                                                                        Icon(
                                                                            Icons.Rounded.DeleteOutline,
                                                                            contentDescription = "Delete expense",
                                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                            modifier = Modifier.size(18.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                if (!row.isLast) {
                                                    InsetRowDivider(startIndent = 61.dp, endIndent = 14.dp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    val semantics = LocalNexusSemanticColors.current
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp)
                    ) {
                        item {
                            val open = openDrawer
                            val accentColor = if (open != null) semantics.income else MaterialTheme.colorScheme.primary
                            val badgeBg = if (open != null) semantics.incomeContainer else semantics.tonalSurface
                            val badgeFg = if (open != null) semantics.income else MaterialTheme.colorScheme.onSurfaceVariant
                            Surface(
                                shape = RoundedCornerShape(NexusRadius.xl),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = NexusElevation.card,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp)
                            ) {
                                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .fillMaxHeight()
                                            .background(accentColor)
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (open != null) "Cash Drawer" else "Register Closed",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                                )
                                                if (open != null) {
                                                    Text(
                                                        text = "Opened by ${open.openedBy} · ${NexusFormatters.formatDateTimeShort(open.openedAtMs)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Surface(shape = RoundedCornerShape(NexusRadius.pill), color = badgeBg) {
                                                Text(
                                                    text = if (open != null) "● OPEN" else "● CLOSED",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = badgeFg,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        if (open != null && liveCash != null) {
                                            val lc = liveCash!!
                                            Surface(
                                                shape = RoundedCornerShape(NexusRadius.md),
                                                color = semantics.tonalSurface.copy(alpha = 0.7f),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                                    CashRow("Opening Float", lc.openingFloat, currencySymbol, MoneyKind.DEFAULT)
                                                    InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                                                    CashRow("Cash Sales", lc.cashSales, currencySymbol, MoneyKind.INCOME, showSign = true)
                                                    InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                                                    CashRow("Credit Collections", lc.cashCollections, currencySymbol, MoneyKind.INCOME, showSign = true)
                                                    InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                                                    CashRow("Cash Refunds", lc.cashRefunds, currencySymbol, MoneyKind.EXPENSE, showSign = true)
                                                    InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                                                    CashRow("Cash Expenses", lc.cashExpenses, currencySymbol, MoneyKind.EXPENSE, showSign = true)
                                                    InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                                                    CashRow("Supplier Payments", lc.cashSupplierPayments, currencySymbol, MoneyKind.EXPENSE, showSign = true)
                                                    if (lc.cashIn > 0.005 || lc.cashOut > 0.005) {
                                                        InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                                                        CashRow("Cash In (Manual)", lc.cashIn, currencySymbol, MoneyKind.INCOME, showSign = true)
                                                        InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                                                        CashRow("Cash Out (Manual)", lc.cashOut, currencySymbol, MoneyKind.EXPENSE, showSign = true)
                                                    }
                                                    InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                                                    CashRow("Expected in Drawer", lc.expectedCash, currencySymbol, MoneyKind.NEUTRAL, bold = true)
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { drawerMovementType = "CASH_IN" },
                                                    shape = RoundedCornerShape(NexusRadius.md),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("drawer_cash_in_button")
                                                ) {
                                                    Text("+ Cash In", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                OutlinedButton(
                                                    onClick = { drawerMovementType = "CASH_OUT" },
                                                    shape = RoundedCornerShape(NexusRadius.md),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("drawer_cash_out_button")
                                                ) {
                                                    Text("− Cash Out", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                            Button(
                                                onClick = { showCloseDrawer = true },
                                                shape = RoundedCornerShape(NexusRadius.md),
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("drawer_close_button")
                                            ) {
                                                Text("Close & Reconcile Register", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (drawerMovements.isNotEmpty()) {
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        "Recent Drawer Drops / Float Adjustments",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    drawerMovements.take(5).forEach { m ->
                                                        val isIn = m.movementType == "CASH_IN"
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    m.reason + if (m.referenceNo.isNotBlank()) " · Ref ${m.referenceNo}" else "",
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    "${if (isIn) "Cash In" else "Cash Out"} · ${m.employeeName} · ${NexusFormatters.formatTimeOnly(m.createdAtMs)}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                            MoneyAmountText(
                                                                amount = if (isIn) m.amount else -m.amount,
                                                                currencySymbol = currencySymbol,
                                                                kind = if (isIn) MoneyKind.INCOME else MoneyKind.EXPENSE,
                                                                showSign = true,
                                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            Text(
                                                "Open a register session with your starting cash float to track daily over/short variance.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Button(
                                                onClick = { showOpenDrawer = true },
                                                shape = RoundedCornerShape(NexusRadius.md),
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Open Cash Register", fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (closedSessions.isNotEmpty()) {
                            item {
                                InsetSectionHeader(
                                    title = "Past Reconciliations",
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                            itemsIndexed(closedSessions, key = { _, s -> s.id }, contentType = { _, _ -> "closed_session_row" }) { idx, s ->
                                val isFirst = idx == 0
                                val isLast = idx == closedSessions.lastIndex
                                val isBalanced = abs(s.variance) < 0.01
                                val pillBg = if (isBalanced) semantics.incomeContainer else semantics.expenseContainer
                                val pillFg = if (isBalanced) semantics.income else semantics.expense
                                val shortOrOver = when {
                                    s.variance < -0.01 -> "● SHORT ${fmtMoney(currencySymbol, abs(s.variance))}"
                                    s.variance > 0.01 -> "● OVER ${fmtMoney(currencySymbol, s.variance)}"
                                    else -> "● BALANCED"
                                }
                                val rowShape = RoundedCornerShape(
                                    topStart = if (isFirst) NexusRadius.lg else 0.dp,
                                    topEnd = if (isFirst) NexusRadius.lg else 0.dp,
                                    bottomStart = if (isLast) NexusRadius.lg else 0.dp,
                                    bottomEnd = if (isLast) NexusRadius.lg else 0.dp
                                )
                                Surface(
                                    shape = rowShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = if (isFirst || isLast) NexusElevation.card else 0.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = NexusFormatters.formatDateTimeShort(s.closedAtMs),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                                )
                                                Surface(shape = RoundedCornerShape(NexusRadius.pill), color = pillBg) {
                                                    Text(
                                                        text = shortOrOver,
                                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                                                        color = pillFg,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "Expected ${fmtMoney(currencySymbol, s.expectedCash)} · Counted ${fmtMoney(currencySymbol, s.countedCash)}",
                                                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Closed by ${s.closedBy}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!isLast) {
                                            InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
                                        }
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

    if (showAddExpense || editingExpense != null) {
        val target = editingExpense
        AddExpenseDialog(
            currencySymbol = currencySymbol,
            existing = target,
            onSave = { cat, title, amt, mode, vendor, refNo, note, incurredAtMs ->
                if (target == null) {
                    vm.recordExpense(actor, cat, title, amt, mode, vendor, note, refNo, incurredAtMs) { res ->
                        res.onSuccess {
                            showAddExpense = false
                            onShowMessage("Recorded expense '$title'")
                        }.onFailure { onShowMessage(it.message ?: "Failed") }
                    }
                } else {
                    vm.updateExpense(actor, target.id, cat, title, amt, mode, vendor, note, refNo, incurredAtMs) { res ->
                        res.onSuccess {
                            editingExpense = null
                            onShowMessage("Updated expense '$title'")
                        }.onFailure { onShowMessage(it.message ?: "Failed") }
                    }
                }
            },
            onDismiss = {
                showAddExpense = false
                editingExpense = null
            }
        )
    }

    drawerMovementType?.let { type ->
        val isIn = type == "CASH_IN"
        DrawerMovementDialog(
            isCashIn = isIn,
            currencySymbol = currencySymbol,
            onConfirm = { amt, reason, refNo ->
                vm.recordDrawerMovement(actor, type, amt, reason, refNo) { res ->
                    res.onSuccess {
                        drawerMovementType = null
                        onShowMessage(if (isIn) "Recorded Cash In" else "Recorded Cash Out")
                    }.onFailure { onShowMessage(it.message ?: "Failed") }
                }
            },
            onDismiss = { drawerMovementType = null }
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
            expectedCash = liveCash?.expectedCash,
            currencySymbol = currencySymbol,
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
    selectedBranchId: String,
    currentBranchId: String,
    snapshot: AnalyticsSnapshot?,
    canSeeProfit: Boolean,
    currencySymbol: String,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onSelectBranchFilter: (String) -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    ReportPeriod.entries.forEach { p ->
                        CapsuleFilterChip(
                            label = p.shortLabel,
                            selected = period == p,
                            onClick = { onSelectPeriod(p) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    CapsuleFilterChip(
                        label = "All Branches",
                        selected = selectedBranchId.isBlank(),
                        onClick = { onSelectBranchFilter("") },
                        modifier = Modifier.testTag("analytics_branch_all_chip")
                    )
                    CapsuleFilterChip(
                        label = "This Branch",
                        selected = selectedBranchId == currentBranchId,
                        onClick = { onSelectBranchFilter(currentBranchId) },
                        modifier = Modifier.testTag("analytics_branch_current_chip")
                    )
                }
            }
        }
        if (snapshot == null) return@LazyColumn

        item {
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val gradientColors = adaptiveHeroGradient(MaterialTheme.colorScheme.primary, isDark)
            val heroCtaBg = if (isDark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
            val heroCtaTint = if (isDark) MaterialTheme.colorScheme.onPrimary else gradientColors.first()
            val heroMuted = Color.White.copy(alpha = 0.78f)
            val pillBg = Color.White.copy(alpha = if (isDark) 0.14f else 0.18f)

            Surface(
                shape = RoundedCornerShape(NexusRadius.xl),
                color = Color.Transparent,
                shadowElevation = if (isDark) 2.dp else 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(gradientColors))
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(136.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.13f), Color.Transparent)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GROSS SALES · ${period.shortLabel.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = heroMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                AnimatedTabularNumber(
                                    targetValue = snapshot.metrics.grossSales,
                                    formatter = { NexusFormatters.formatMoneyGroupedWhole(currencySymbol, it) },
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontSize = 31.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 36.sp
                                    ),
                                    color = Color.White
                                )
                                Text(
                                    text = "${snapshot.metrics.billCount} bills · Avg ${fmtMoney(currencySymbol, snapshot.metrics.averageBill)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = heroMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (canSeeProfit) {
                                val profitPositive = snapshot.netProfit >= 0.0
                                Surface(
                                    shape = RoundedCornerShape(NexusRadius.pill),
                                    color = (if (profitPositive) Color(0xFF6EE7B7) else Color(0xFFFDA4AF)).copy(alpha = 0.24f)
                                ) {
                                    Text(
                                        text = "● Net ${fmtMoney(currencySymbol, snapshot.netProfit)}",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                                        color = if (profitPositive) Color(0xFFD1FAE5) else Color(0xFFFFE4E6),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            } else {
                                Surface(shape = RoundedCornerShape(NexusRadius.pill), color = pillBg) {
                                    Text(
                                        text = "Profit Hidden",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = heroMuted,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        if (canSeeProfit) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.16f))
                                ) {
                                    SplitMeterBar(
                                        incomeValue = snapshot.netProfit.coerceAtLeast(0.0),
                                        expenseValue = snapshot.totalExpenses.coerceAtLeast(0.0),
                                        height = 6.dp
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Net Profit ${fmtMoney(currencySymbol, snapshot.netProfit)}",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = Color(0xFFD1FAE5),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (snapshot.writeOffLoss > 0.005) {
                                            "Exp ${fmtMoney(currencySymbol, snapshot.totalExpenses)} · Loss ${fmtMoney(currencySymbol, snapshot.writeOffLoss)}"
                                        } else {
                                            "Expenses ${fmtMoney(currencySymbol, snapshot.totalExpenses)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = Color(0xFFFFE4E6),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable(role = Role.Button, onClick = onExportPdf)
                                    .testTag("analytics_export_pdf_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(shape = RoundedCornerShape(NexusRadius.pill), color = heroCtaBg) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = heroCtaTint, modifier = Modifier.size(16.dp))
                                        Text("Export PDF", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = heroCtaTint, maxLines = 1)
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable(role = Role.Button, onClick = onExportCsv)
                                    .testTag("analytics_export_csv_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(shape = RoundedCornerShape(NexusRadius.pill), color = pillBg) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Text("Export CSV", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                                    }
                                }
                            }
                        }
                    }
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InsetSectionHeader("Payment Mix")
                    InsetSectionCard {
                        snapshot.paymentSplits.forEachIndexed { idx, sp ->
                            val safeTotal = if (sp.total.isFinite()) sp.total.coerceAtLeast(0.0) else 0.0
                            val frac = (safeTotal / totalPay).toFloat().coerceIn(0f, 1f)
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(sp.method, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${(frac * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MoneyAmountText(
                                            amount = sp.total,
                                            currencySymbol = currencySymbol,
                                            kind = MoneyKind.INCOME,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(semantics.tonalSurface)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac.coerceAtLeast(0.03f))
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                            if (idx < snapshot.paymentSplits.lastIndex) {
                                InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
                            }
                        }
                    }
                }
            }
        }

        if (snapshot.khataCollections.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InsetSectionHeader("Khata Credit Collections (${fmtMoney(currencySymbol, snapshot.totalKhataCollected)})")
                    InsetSectionCard {
                        snapshot.khataCollections.forEachIndexed { idx, kc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(kc.method, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                MoneyAmountText(
                                    amount = kc.total,
                                    currencySymbol = currencySymbol,
                                    kind = MoneyKind.INCOME,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            if (idx < snapshot.khataCollections.lastIndex) {
                                InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
                            }
                        }
                    }
                }
            }
        }

        if (snapshot.topProducts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InsetSectionHeader("Top Selling Products")
                    InsetSectionCard {
                        snapshot.topProducts.forEachIndexed { idx, tp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(11.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (idx == 0) MaterialTheme.colorScheme.primaryContainer else semantics.tonalSurface,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                            color = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tp.productName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${trimPosQty(tp.qtySold)} sold",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MoneyAmountText(
                                    amount = tp.revenue,
                                    currencySymbol = currencySymbol,
                                    kind = MoneyKind.DEFAULT,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            if (idx < snapshot.topProducts.lastIndex) {
                                InsetRowDivider(startIndent = 53.dp, endIndent = 14.dp)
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
    val semantics = LocalNexusSemanticColors.current
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    val peakColor = MaterialTheme.colorScheme.primary
    val trackColor = semantics.tonalSurface
    Surface(
        shape = RoundedCornerShape(NexusRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = NexusElevation.card,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sales Trend", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                if (trend.isNotEmpty()) {
                    val maxVal = trend.maxOf { if (it.amount.isFinite()) it.amount else 0.0 }
                    Surface(shape = RoundedCornerShape(NexusRadius.pill), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            text = "Peak ${fmtMoney(currencySymbol, maxVal)}",
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            if (trend.isEmpty()) {
                Text("No sales recorded in this period yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val maxVal = trend.maxOf { if (it.amount.isFinite()) it.amount else 0.0 }.coerceAtLeast(1.0)
                Canvas(modifier = Modifier.fillMaxWidth().height(128.dp)) {
                    val count = trend.size.coerceAtLeast(1)
                    val gap = (size.width * 0.025f).coerceIn(6f, 16f)
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(8f)
                    val corner = CornerRadius((barW / 2f).coerceAtMost(14f), (barW / 2f).coerceAtMost(14f))
                    trend.forEachIndexed { idx, bucket ->
                        val left = idx * (barW + gap)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = corner
                        )
                        val safeAmt = if (bucket.amount.isFinite()) bucket.amount.coerceAtLeast(0.0) else 0.0
                        if (safeAmt > 0.0) {
                            val h = ((safeAmt / maxVal) * size.height).toFloat().coerceIn(8f, size.height)
                            val isPeak = safeAmt >= maxVal - 0.01
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = if (isPeak) listOf(peakColor, peakColor.copy(alpha = 0.78f))
                                    else listOf(barColor, barColor.copy(alpha = 0.52f))
                                ),
                                topLeft = Offset(left, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = corner
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(trend.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(trend.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun CashRow(
    label: String,
    amount: Double,
    currencySymbol: String,
    kind: MoneyKind,
    showSign: Boolean = false,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        MoneyAmountText(
            amount = amount,
            currencySymbol = currencySymbol,
            kind = kind,
            showSign = showSign,
            style = if (bold) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
private fun AddExpenseDialog(
    currencySymbol: String,
    existing: ExpenseEntity? = null,
    onSave: (
        cat: String,
        title: String,
        amount: Double,
        mode: String,
        vendor: String,
        refNo: String,
        note: String,
        incurredAtMs: Long
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var category by remember(existing) { mutableStateOf(existing?.category ?: "SUPPLIES") }
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var amountText by remember(existing) {
        mutableStateOf(existing?.amount?.let { NexusFormatters.formatDecimal2(it) }.orEmpty())
    }
    var mode by remember(existing) { mutableStateOf(existing?.paymentMode ?: "CASH") }
    var vendor by remember(existing) { mutableStateOf(existing?.vendorName.orEmpty()) }
    var referenceNo by remember(existing) { mutableStateOf(existing?.referenceNo.orEmpty()) }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }
    var incurredAtMs by remember(existing) { mutableLongStateOf(existing?.incurredAtMs ?: System.currentTimeMillis()) }
    var showExtras by remember(existing) {
        mutableStateOf(
            existing != null && (existing.vendorName.isNotBlank() || existing.referenceNo.isNotBlank() || existing.note.isNotBlank())
        )
    }

    val parsedAmount = amountText.toDoubleOrNull()
    val amountError = if (amountText.isNotBlank() && (parsedAmount == null || parsedAmount <= 0.0)) {
        "Enter a positive amount greater than 0."
    } else null

    fun openDatePicker() {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = incurredAtMs }
        android.app.DatePickerDialog(
            context,
            { _, year, month, day ->
                cal.set(java.util.Calendar.YEAR, year)
                cal.set(java.util.Calendar.MONTH, month)
                cal.set(java.util.Calendar.DAY_OF_MONTH, day)
                incurredAtMs = cal.timeInMillis
            },
            cal.get(java.util.Calendar.YEAR),
            cal.get(java.util.Calendar.MONTH),
            cal.get(java.util.Calendar.DAY_OF_MONTH)
        ).show()
    }

    NexusFormDialog(
        title = if (existing == null) "Record Expense" else "Edit Expense",
        subtitle = "Track operating cost in P&L reports",
        icon = expenseCategoryIcon(category),
        confirmLabel = if (existing == null) "Save Expense" else "Update Expense",
        confirmEnabled = title.trim().length >= 2 && (parsedAmount ?: 0.0) > 0.0,
        onConfirm = { onSave(category, title, parsedAmount ?: 0.0, mode, vendor, referenceNo, note, incurredAtMs) },
        onDismiss = onDismiss
    ) {
        Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            expenseCategories.forEach { cat ->
                CapsuleFilterChip(
                    label = cat.lowercase().replaceFirstChar { it.uppercase() },
                    selected = category == cat,
                    onClick = { category = cat }
                )
            }
        }
        NexusTextField(
            value = title,
            onValueChange = { title = it },
            label = "Title *",
            infoText = "Short description of the operating expense shown in P&L reports.",
            infoExample = "Electricity bill",
            modifier = Modifier.fillMaxWidth()
        )
        NexusTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = "Amount * ($currencySymbol)",
            infoText = "Total expense amount paid out. Deducted from net profit.",
            infoExample = "1850.00",
            isError = amountError != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        if (amountError != null) {
            Text(amountError, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        Text("Payment Mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("CASH", "UPI", "CARD", "BANK").forEach { m ->
                CapsuleFilterChip(
                    label = m,
                    selected = mode == m,
                    onClick = { mode = m }
                )
            }
        }
        Surface(
            onClick = ::openDatePicker,
            shape = RoundedCornerShape(NexusRadius.md),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Incurred Date", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = "Pick expense date", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        NexusFormatters.formatDateFull(incurredAtMs),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        CollapsibleFormSection(
            icon = Icons.Rounded.Category,
            title = "Vendor, Bill Ref & Note",
            summary = listOf(vendor, referenceNo, note).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Optional payee or bill reference" },
            expanded = showExtras,
            onToggle = { showExtras = !showExtras }
        ) {
            NexusTextField(
                value = vendor,
                onValueChange = { vendor = it },
                label = "Vendor / Payee",
                infoText = "Utility provider, shop, or staff name who received this payment.",
                infoExample = "City Power Co.",
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = referenceNo,
                onValueChange = { referenceNo = it.uppercase() },
                label = "Reference / Bill #",
                infoText = "Invoice, receipt, or UTR reference number for bookkeeping.",
                infoExample = "INV-OCT-2026",
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = note,
                onValueChange = { note = it },
                label = "Note",
                infoText = "Optional memo for this operating expense.",
                infoExample = "Paid for main shop floor",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DrawerMovementDialog(
    isCashIn: Boolean,
    currencySymbol: String,
    onConfirm: (amount: Double, reason: String, refNo: String) -> Unit,
    onDismiss: () -> Unit
) {
    var amtText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var refNo by remember { mutableStateOf("") }
    val amt = amtText.toDoubleOrNull()
    val amtErr = if (amtText.isNotBlank() && (amt == null || amt <= 0.0)) "Enter a positive amount." else null

    NexusFormDialog(
        title = if (isCashIn) "Cash In (Add to Drawer)" else "Cash Out (Remove from Drawer)",
        subtitle = if (isCashIn) "Extra float, change top-up, or deposit" else "Safe drop, owner draw, or petty cash",
        icon = Icons.Rounded.PointOfSale,
        confirmLabel = if (isCashIn) "Record Cash In" else "Record Cash Out",
        confirmEnabled = (amt ?: 0.0) > 0.0 && reason.trim().length >= 2,
        onConfirm = { onConfirm(amt ?: 0.0, reason, refNo) },
        onDismiss = onDismiss
    ) {
        NexusTextField(
            value = amtText,
            onValueChange = { amtText = it },
            label = "Amount * ($currencySymbol)",
            infoText = "Cash physically added to or taken out of this register session.",
            infoExample = "1000.00",
            isError = amtErr != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        if (amtErr != null) {
            Text(amtErr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        NexusTextField(
            value = reason,
            onValueChange = { reason = it },
            label = "Reason *",
            infoText = "Required description saved in the cash drawer audit log.",
            infoExample = if (isCashIn) "Added small change notes" else "Evening safe drop",
            modifier = Modifier.fillMaxWidth()
        )
        NexusTextField(
            value = refNo,
            onValueChange = { refNo = it.uppercase() },
            label = "Slip / Ref # (optional)",
            infoText = "Optional drop bag or voucher number.",
            infoExample = "DROP-104",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SingleAmountDialog(
    title: String,
    label: String,
    subtitle: String? = null,
    expectedCash: Double? = null,
    currencySymbol: String = "₹",
    confirmLabel: String,
    onConfirm: (Double, String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    var amtText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val parsedAmt = amtText.toDoubleOrNull()
    val amtErr = if (amtText.isNotBlank() && (parsedAmt == null || parsedAmt < 0.0)) "Enter a valid non-negative amount." else null

    NexusFormDialog(
        title = title,
        subtitle = subtitle,
        icon = Icons.Rounded.PointOfSale,
        confirmLabel = confirmLabel,
        confirmEnabled = (parsedAmt ?: -1.0) >= 0.0,
        onConfirm = { onConfirm(parsedAmt ?: 0.0, notes) },
        onDismiss = onDismiss
    ) {
        NexusTextField(
            value = amtText,
            onValueChange = { amtText = it },
            label = label,
            infoText = "Cash amount counted or moved for the drawer shift log.",
            infoExample = "5000.00",
            isError = amtErr != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        if (amtErr != null) {
            Text(amtErr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        if (expectedCash != null && parsedAmt != null && parsedAmt >= 0.0) {
            val variance = com.example.core.data.round2(parsedAmt - expectedCash)
            val (badgeBg, badgeFg, statusText) = when {
                variance < -0.01 -> Triple(semantics.expenseContainer, semantics.expense, "SHORT by ${fmtMoney(currencySymbol, abs(variance))}")
                variance > 0.01 -> Triple(semantics.warningContainer, semantics.warning, "OVER by ${fmtMoney(currencySymbol, variance)}")
                else -> Triple(semantics.incomeContainer, semantics.income, "BALANCED (0.00 variance)")
            }
            Surface(
                shape = RoundedCornerShape(NexusRadius.md),
                color = badgeBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Live Variance", style = MaterialTheme.typography.labelMedium, color = badgeFg)
                    Text(
                        statusText,
                        style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                        color = badgeFg
                    )
                }
            }
        }
        NexusTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Notes",
            placeholder = "Optional",
            infoText = "Optional explanation for any cash-in, cash-out, or drawer variance.",
            infoExample = "Opening float for morning shift",
            modifier = Modifier.fillMaxWidth()
        )
    }
}
