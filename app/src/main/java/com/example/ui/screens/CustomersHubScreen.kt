package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.automation.CreditSmsDispatcher
import com.example.core.automation.OverdueChargeCalculator
import com.example.core.automation.OverdueChargePreview
import com.example.core.config.AutomationSettings
import com.example.core.data.CreditAgeingCalculator
import com.example.core.data.SaleDetail
import com.example.core.database.BranchEntity
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.hardware.CustomerStatementPdfGenerator
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.components.AnimatedTabularNumber
import com.example.ui.components.BrandedEmptyState
import com.example.ui.components.CeramicComboboxSearch
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusSearchField
import com.example.ui.components.NexusTabTitle
import com.example.ui.components.SectionHeader
import com.example.ui.components.SwipeActionRow
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.CustomerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val customerTabTitles = listOf("Directory", "Ageing", "Reminders")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersHubScreen(
    vm: CustomerViewModel,
    org: OrganisationEntity,
    branch: BranchEntity?,
    actor: EmployeeEntity,
    automationSettings: AutomationSettings = AutomationSettings(),
    initialFilterMode: String? = null,
    initialFilterNonce: Int = 0,
    activityRepo: com.example.core.data.ActivityRepository? = null,
    prefs: com.example.core.datastore.AppPreferences? = null,
    onOpenSettings: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val role = EmployeeRole.fromRaw(actor.role)
    val canCollect = RbacPolicy.hasPermission(role, Permission.CREDIT_SALE_AND_COLLECT)
    val canOverride = RbacPolicy.hasPermission(role, Permission.CREDIT_LIMIT_OVERRIDE)

    if (!canCollect) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            AccessRestrictedCard(description = "Customer credit records require Cashier, Manager, or Owner access.")
        }
        return
    }

    val customers by vm.customers.collectAsStateWithLifecycle()
    val balances by vm.balances.collectAsStateWithLifecycle()
    val totalReceivables by vm.totalReceivables.collectAsStateWithLifecycle()
    val overallAgeing by vm.overallAgeing.collectAsStateWithLifecycle()
    val ageingMap by vm.customerAgeingMap.collectAsStateWithLifecycle()
    val allLedgerAsc by vm.allLedgerAsc.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val vmMessage by vm.message.collectAsStateWithLifecycle()

    LaunchedEffect(vmMessage) {
        vmMessage?.let {
            onShowMessage(it)
            vm.clearMessage()
        }
    }

    val branchId = branch?.id ?: "br_main"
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

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") }
    var activePresetId by remember { mutableStateOf<String?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var timelineCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    LaunchedEffect(initialFilterMode, initialFilterNonce) {
        if (initialFilterNonce > 0 && !initialFilterMode.isNullOrBlank()) {
            selectedTab = 0
            filterMode = initialFilterMode
            activePresetId = null
        }
    }
    val khataPresetsFlow = remember(prefs, org.id) {
        prefs?.observeFilterPresets(org.id, com.example.core.config.SavedFilterPreset.SCOPE_KHATA)
    }
    val khataPresets by (khataPresetsFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList()) })

    var showEditor by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var profileCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var manualEntryTarget by remember { mutableStateOf<Pair<CustomerEntity, Boolean>?>(null) } // customer to initialIsDebit
    var adjustTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var pendingPdfCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var requestTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var showBatchRequest by remember { mutableStateOf(false) }
    var showBatchOverdue by remember { mutableStateOf(false) }
    var showBatchSms by remember { mutableStateOf(false) }
    var singleOverdueTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var receiptShareData by remember { mutableStateOf<Triple<CustomerEntity, Double, Pair<String, Double>>?>(null) }
    var attachedSaleDetail by remember { mutableStateOf<Pair<SaleDetail, String>?>(null) } // detail to customerPhone

    val lastEntryByCustomerId by remember(allLedgerAsc) {
        derivedStateOf {
            allLedgerAsc.groupBy { it.customerId }.mapValues { (_, list) -> list.maxByOrNull { it.createdAtMs } }
        }
    }

    val filteredCustomers by remember(customers, searchQuery, filterMode, balances, ageingMap) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            customers.filter { c ->
                val matchesQ = q.isEmpty() ||
                    c.name.lowercase().contains(q) ||
                    c.customerCode.lowercase().contains(q) ||
                    c.phone.lowercase().contains(q)
                val bal = balances[c.id] ?: 0.0
                val overdue = (ageingMap[c.id]?.overdueAmount ?: 0.0) > 0.01
                val matchesFilter = when (filterMode) {
                    "ALL" -> true
                    "DUE" -> bal > 0.01
                    "OVERDUE" -> overdue
                    else -> c.segment.equals(filterMode, ignoreCase = true)
                }
                matchesQ && matchesFilter
            }
        }
    }

    // SAF PDF Statement export
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val cust = pendingPdfCustomer
        pendingPdfCustomer = null
        if (uri != null && cust != null) {
            scope.launch {
                try {
                    val entriesAsc = vm.getCustomerLedgerAsc(cust.id)
                    val buckets = CreditAgeingCalculator.compute(entriesAsc)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            CustomerStatementPdfGenerator.writeStatementPdf(
                                outputStream = stream,
                                org = org,
                                customer = cust,
                                entriesAsc = entriesAsc,
                                ageing = buckets,
                                currencySymbol = currencySymbol
                            )
                        }
                    }
                    onShowMessage("Saved PDF statement for ${cust.name}")
                } catch (e: Exception) {
                    onShowMessage("PDF export failed: ${e.message}")
                }
            }
        }
    }

    // SAF CSV Export
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val csv = vm.exportCsv()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(csv.toByteArray(Charsets.UTF_8))
                        }
                    }
                    onShowMessage("Exported ${customers.size} customer(s) CSV")
                } catch (e: Exception) {
                    onShowMessage("Export failed: ${e.message}")
                }
            }
        }
    }

    // SAF CSV Import
    val importCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    }
                    if (content.isBlank()) onShowMessage("Selected CSV is empty.")
                    else vm.importCsv(branchId, actor, content)
                } catch (e: Exception) {
                    onShowMessage("Import failed: ${e.message}")
                }
            }
        }
    }

    fun launchShareReminder(customer: CustomerEntity, amountDue: Double, reminderIdToMark: String? = null) {
        if (reminderIdToMark != null) {
            val text = "Hello ${customer.name}, friendly reminder from ${org.businessName}: your current credit balance is $currencySymbol${String.format(Locale.getDefault(), "%.2f", amountDue)}. Thank you for shopping with us!"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            try {
                context.startActivity(Intent.createChooser(intent, "Send Payment Reminder"))
                vm.updateReminderStatusDetailed(reminderIdToMark, "SHARED")
            } catch (e: Exception) {
                onShowMessage("Unable to open share sheet: ${e.message}")
            }
        } else {
            requestTarget = customer
        }
    }

    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 960.dp)) {
            // Header + bold tabular Hero Receivable counter matching reference Khata design
            val semantics = LocalNexusSemanticColors.current
            val reducedMotion = rememberReducedMotion()
            val owingCount = remember(customers, balances) {
                customers.count { (balances[it.id] ?: 0.0) > 0.01 }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .staggeredEntrance(0, reducedMotion),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NexusTabTitle(
                    title = "Khata",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/*")) },
                                modifier = Modifier.testTag("customers_import_csv_button")
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = "Import customers CSV", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(
                                onClick = { exportCsvLauncher.launch("nexuspos_customers.csv") },
                                modifier = Modifier.testTag("customers_export_csv_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Export customers CSV", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "To collect from $owingCount customer${if (owingCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AnimatedTabularNumber(
                        targetValue = totalReceivables,
                        formatter = { amt -> "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", amt)}" },
                        style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (totalReceivables > 0.01) semantics.warning else semantics.success
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showBatchRequest = true },
                            modifier = Modifier.testTag("customers_batch_remind_button")
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Batch Remind", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { showBatchSms = true },
                            modifier = Modifier.testTag("customers_batch_sms_button")
                        ) {
                            Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Credit SMS", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (canOverride) {
                            OutlinedButton(
                                onClick = { showBatchOverdue = true },
                                modifier = Modifier.testTag("customers_overdue_fees_button")
                            ) {
                                Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Overdue Fees", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            val overdueTabCount = ageingMap.values.count { it.overdueAmount > 0.01 }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                com.example.ui.components.NexusGliderTabs(
                    items = customerTabTitles.mapIndexed { idx, title ->
                        com.example.ui.components.NexusGliderTabItem(
                            label = title,
                            badgeCount = if (idx == 1) overdueTabCount else 0,
                            testTag = "customers_tab_${title.lowercase()}"
                        )
                    },
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            CeramicComboboxSearch(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = "Search name, code, or mobile",
                                suggestions = filteredCustomers,
                                itemKey = { it.id },
                                itemTitle = { it.name },
                                itemSubtitle = { c ->
                                    listOf(c.phone, c.customerCode).filter { it.isNotBlank() }.joinToString(" · ")
                                },
                                itemTrailing = { c ->
                                    val bal = balances[c.id] ?: 0.0
                                    if (bal > 0.01) "${fmtMoney(currencySymbol, bal)} due" else "Settled"
                                },
                                onSelect = { cust ->
                                    profileCustomer = cust
                                },
                                emptyActionLabel = if (searchQuery.isNotBlank()) "Add \"$searchQuery\" as Customer" else null,
                                onEmptyAction = {
                                    editingCustomer = null
                                    showEditor = true
                                },
                                searchTestTag = "customers_search_input"
                            )
                        }
                        item {
                            val activeFilterCount = (if (filterMode != "ALL") 1 else 0)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                com.example.ui.components.MorphingFilterTriggerButton(
                                    activeCount = activeFilterCount,
                                    onClick = { showFilterSheet = true }
                                )
                                if (filterMode != "ALL") {
                                    FilterChip(
                                        selected = true,
                                        onClick = { filterMode = "ALL"; activePresetId = null },
                                        label = { Text("$filterMode ×") }
                                    )
                                }
                                Text(
                                    text = "${filteredCustomers.size} shown",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (prefs != null) {
                            item {
                                com.example.ui.components.SavedFilterPresetsBar(
                                    presets = khataPresets,
                                    activePresetId = activePresetId,
                                    canSaveCurrent = filterMode != "ALL" || searchQuery.isNotBlank(),
                                    onApplyPreset = { preset ->
                                        if (activePresetId == preset.id) {
                                            activePresetId = null
                                            filterMode = "ALL"
                                            searchQuery = ""
                                        } else {
                                            activePresetId = preset.id
                                            filterMode = preset.filterKey
                                            searchQuery = preset.query
                                        }
                                    },
                                    onSavePreset = { name ->
                                        val preset = com.example.core.config.SavedFilterPreset(
                                            scope = com.example.core.config.SavedFilterPreset.SCOPE_KHATA,
                                            name = name,
                                            filterKey = filterMode,
                                            query = searchQuery
                                        )
                                        scope.launch {
                                            prefs.saveFilterPreset(org.id, preset)
                                            activePresetId = preset.id
                                            onShowMessage("Saved view '$name'")
                                        }
                                    },
                                    onDeletePreset = { preset ->
                                        scope.launch {
                                            prefs.deleteFilterPreset(org.id, preset.id)
                                            if (activePresetId == preset.id) activePresetId = null
                                            onShowMessage("Removed view '${preset.name}'")
                                        }
                                    }
                                )
                            }
                        }

                        if (filteredCustomers.isEmpty()) {
                            item {
                                BrandedEmptyState(
                                    illustrationRes = R.drawable.img_empty_customers_1798133086918,
                                    title = if (customers.isEmpty()) "No customers registered yet" else "No matching customers",
                                    message = if (customers.isEmpty()) {
                                        "Add customers to track credit balances, send payment reminders, issue loyalty cards, and export PDF statements."
                                    } else {
                                        "Try adjusting your search or status filter."
                                    },
                                    primaryLabel = if (customers.isEmpty()) "Add Customer" else null,
                                    onPrimaryClick = if (customers.isEmpty()) {
                                        {
                                            editingCustomer = null
                                            showEditor = true
                                        }
                                    } else null,
                                    primaryTestTag = "empty_add_customer_button"
                                )
                            }
                        } else {
                            items(filteredCustomers, key = { it.id }, contentType = { "customer" }) { cust ->
                                val bal = balances[cust.id] ?: 0.0
                                val overdue = ageingMap[cust.id]?.overdueAmount ?: 0.0
                                SwipeActionRow(
                                    startIcon = Icons.Rounded.Payments,
                                    startLabel = "Credit",
                                    onSwipeStartToEnd = { manualEntryTarget = cust to false },
                                    endIcon = Icons.Rounded.ReceiptLong,
                                    endLabel = "Chat",
                                    endContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    endContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    onSwipeEndToStart = { profileCustomer = cust }
                                ) {
                                    CustomerCard(
                                        customer = cust,
                                        balance = bal,
                                        overdueAmount = overdue,
                                        lastEntry = lastEntryByCustomerId[cust.id],
                                        currencySymbol = currencySymbol,
                                        onOpenLedger = { profileCustomer = cust },
                                        onCollectClick = { manualEntryTarget = cust to false },
                                        onCreditSaleClick = { manualEntryTarget = cust to true },
                                        onRequestClick = { requestTarget = cust }
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val dueCustomers = remember(customers, ageingMap) {
                        customers
                            .mapNotNull { c ->
                                val sum = ageingMap[c.id]
                                if (sum != null && sum.balance > 0.01) c to sum else null
                            }
                            .sortedWith(compareByDescending<Pair<CustomerEntity, com.example.core.data.CustomerAgeingSummary>> { it.second.overdueAmount }.thenByDescending { it.second.oldestOpenAgeDays })
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                KpiMetricCard(
                                    title = "Total Receivable",
                                    value = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", totalReceivables)}",
                                    subtitle = "${dueCustomers.size} active credit accounts",
                                    icon = Icons.Rounded.AccountBalanceWallet,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiMetricCard(
                                    title = "Overdue Due",
                                    value = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", overallAgeing.overdueTotal)}",
                                    subtitle = "Past agreed due date",
                                    icon = Icons.Rounded.WarningAmber,
                                    accentColor = MaterialTheme.colorScheme.error,
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        item {
                            SectionHeader("Ageing Buckets (FIFO Reconciled)")
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                AgeingBucketTile("0–30d", overallAgeing.days0To30, currencySymbol, Modifier.weight(1f))
                                AgeingBucketTile("31–60d", overallAgeing.days31To60, currencySymbol, Modifier.weight(1f))
                                AgeingBucketTile("61–90d", overallAgeing.days61To90, currencySymbol, Modifier.weight(1f))
                                AgeingBucketTile("90+d", overallAgeing.days90Plus, currencySymbol, Modifier.weight(1f))
                            }
                        }
                        item {
                            SectionHeader("Outstanding Accounts")
                        }
                        if (dueCustomers.isEmpty()) {
                            item {
                                EmptyHintCard("All customer credit accounts are settled. Overdue and ageing balances appear here automatically.")
                            }
                        } else {
                            items(dueCustomers, key = { "age_${it.first.id}" }) { (cust, sum) ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cust.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "Oldest open: ${sum.oldestOpenAgeDays}d · Overdue: $currencySymbol${String.format(Locale.getDefault(), "%.2f", sum.overdueAmount)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (sum.overdueAmount > 0.01) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                "$currencySymbol${String.format(Locale.getDefault(), "%.2f", sum.balance)}",
                                                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                                fontWeight = FontWeight.Bold
                                            )
                                            IconButton(onClick = { launchShareReminder(cust, sum.balance) }) {
                                                Icon(Icons.Rounded.Share, contentDescription = "Share reminder", tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text(
                                        "Auto SMS tracks real SENDING / SENT / DELIVERED / FAILED statuses from Android. WhatsApp & Share record SHARED honestly.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (reminders.isEmpty()) {
                            item {
                                EmptyHintCard("No payment reminders yet. Tap 'Request' on any customer or use 'Batch Remind'.")
                            }
                        } else {
                            items(reminders, key = { it.id }) { rem ->
                                val statusColor = when (rem.status) {
                                    "SENT", "DELIVERED", "SHARED" -> MaterialTheme.colorScheme.primaryContainer
                                    "FAILED" -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.tertiaryContainer
                                }
                                val statusTextColor = when (rem.status) {
                                    "SENT", "DELIVERED", "SHARED" -> MaterialTheme.colorScheme.onPrimaryContainer
                                    "FAILED" -> MaterialTheme.colorScheme.onErrorContainer
                                    else -> MaterialTheme.colorScheme.onTertiaryContainer
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(rem.customerName, style = MaterialTheme.typography.titleSmall)
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = statusColor
                                            ) {
                                                Text(
                                                    "${rem.channel.replace("_INTENT", "").replace("_", " ")} · ${rem.status}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = statusTextColor,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(rem.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (rem.errorDetail.isNotBlank()) {
                                            Text(rem.errorDetail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(dateFmt.format(Date(rem.createdAtMs)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Row {
                                                if (rem.status != "DISMISSED") {
                                                    TextButton(onClick = { vm.updateReminderStatus(rem.id, "DISMISSED") }) { Text("Dismiss") }
                                                    Button(onClick = {
                                                        val cust = customers.firstOrNull { it.id == rem.customerId }
                                                        if (cust != null) launchShareReminder(cust, rem.amountDue, rem.id)
                                                    }) { Text("Share") }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedTab == 0) {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).testTag("customers_add_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add customer")
            }
        }

        if (selectedTab == 0) {
            val statusOptions = remember(customers.size) {
                listOf(
                    com.example.ui.components.MorphFilterOption("ALL", "All", customers.size),
                    com.example.ui.components.MorphFilterOption("DUE", "With Due"),
                    com.example.ui.components.MorphFilterOption("OVERDUE", "Overdue"),
                    com.example.ui.components.MorphFilterOption("VIP", "VIP"),
                    com.example.ui.components.MorphFilterOption("WHOLESALE", "Wholesale"),
                    com.example.ui.components.MorphFilterOption("REGULAR", "Regular")
                )
            }
            com.example.ui.components.MorphingFilterSheetOverlay(
                expanded = showFilterSheet,
                onDismiss = { showFilterSheet = false },
                title = "Filter Customers",
                statusOptions = statusOptions,
                selectedStatus = filterMode,
                onSelectStatus = {
                    filterMode = it
                    activePresetId = null
                },
                savedPresets = khataPresets,
                activePresetId = activePresetId,
                onApplyPreset = { preset ->
                    filterMode = preset.filterKey
                    searchQuery = preset.query
                    activePresetId = preset.id
                },
                onSavePreset = if (prefs != null) ({ name ->
                    val preset = com.example.core.config.SavedFilterPreset(
                        scope = com.example.core.config.SavedFilterPreset.SCOPE_KHATA,
                        name = name,
                        filterKey = filterMode,
                        query = searchQuery
                    )
                    scope.launch {
                        prefs.saveFilterPreset(org.id, preset)
                        activePresetId = preset.id
                        onShowMessage("Saved view '$name'")
                    }
                }) else null,
                onDeletePreset = { preset ->
                    scope.launch {
                        prefs?.deleteFilterPreset(org.id, preset.id)
                        if (activePresetId == preset.id) activePresetId = null
                    }
                },
                matchingCount = filteredCustomers.size,
                onResetAll = {
                    filterMode = "ALL"
                    searchQuery = ""
                    activePresetId = null
                }
            )
        }
    }

    if (showEditor) {
        CustomerEditorDialog(
            existing = editingCustomer,
            canEditLimit = canOverride,
            onSave = { input ->
                vm.saveCustomer(branchId, actor, input) {
                    showEditor = false
                    editingCustomer = null
                }
            },
            onDismiss = {
                showEditor = false
                editingCustomer = null
            },
            existingCustomers = customers,
            orgId = org.id,
            currencySymbol = currencySymbol,
            shopName = org.businessName,
            automationSettings = automationSettings
        )
    }

    profileCustomer?.let { cust ->
        val freshCust = customers.firstOrNull { it.id == cust.id } ?: cust
        CustomerProfileLedgerDialog(
            customer = freshCust,
            currencySymbol = currencySymbol,
            canOverride = canOverride,
            ledgerFlow = vm.observeCustomerLedger(freshCust.id),
            onCreditSaleClick = { manualEntryTarget = freshCust to true },
            onPaymentClick = { manualEntryTarget = freshCust to false },
            onAdjustClick = { adjustTarget = freshCust },
            onEditClick = {
                editingCustomer = freshCust
                showEditor = true
            },
            onArchiveClick = {
                vm.archiveCustomer(branchId, actor, freshCust) { profileCustomer = null }
            },
            onExportPdfClick = {
                pendingPdfCustomer = freshCust
                pdfLauncher.launch("${freshCust.customerCode}_statement.pdf")
            },
            onShareReminderClick = { _ -> requestTarget = freshCust },
            onOverdueChargeClick = { singleOverdueTarget = freshCust },
            onPhotoUpdated = { path ->
                vm.updateCustomerPhoto(branchId, actor, freshCust.id, path)
            },
            onReverseEntry = { entryId, reason ->
                vm.reverseEntry(branchId, actor, entryId, reason)
            },
            onOpenAttachedBill = { entry ->
                scope.launch {
                    val detail = vm.loadAttachedSaleDetail(entry)
                    if (detail != null) {
                        attachedSaleDetail = detail to freshCust.phone
                    } else {
                        onShowMessage("Invoice ${entry.billInvoiceNo.ifBlank { entry.refId }} not found locally.")
                    }
                }
            },
            shopName = org.businessName,
            automationSettings = automationSettings,
            onUpdateCreditSmsPrefs = { enabled, presetId ->
                vm.updateCustomerCreditSmsPrefs(branchId, actor, freshCust.id, enabled, presetId)
            },
            onOpenTimeline = if (activityRepo != null) { { timelineCustomer = freshCust } } else null,
            onDismiss = { profileCustomer = null }
        )
    }

    if (activityRepo != null) {
        timelineCustomer?.let { cust ->
            com.example.ui.components.RecordTimelineSheet(
                title = "Notes · ${cust.name}",
                subtitle = listOf(cust.customerCode, cust.phone).filter { it.isNotBlank() }.joinToString(" · "),
                entityType = com.example.core.database.RecordActivityEntity.ENTITY_CUSTOMER,
                entityId = cust.id,
                storeContext = com.example.core.domain.StoreContext.from(org.id, branch, actor),
                activityRepo = activityRepo,
                scope = scope,
                onDismiss = { timelineCustomer = null },
                onShowMessage = onShowMessage
            )
        }
    }

    manualEntryTarget?.let { (cust, initialIsDebit) ->
        ManualLedgerEntryDialog(
            partyName = cust.name,
            isSupplier = false,
            initialIsDebit = initialIsDebit,
            currentBalance = balances[cust.id] ?: 0.0,
            currencySymbol = currencySymbol,
            creditLimit = cust.creditLimit,
            canOverrideLimit = canOverride,
            onSubmit = { isDebit, amount, mode, refNo, note, entryType, createdAtMs, attachPath, attachLabel, overrideLimit ->
                if (isDebit) {
                    if (entryType == "ADJUSTMENT") {
                        vm.recordAdjustment(
                            branchId = branchId,
                            actor = actor,
                            customer = cust,
                            entryType = "ADJUSTMENT",
                            isDebit = true,
                            amount = amount,
                            note = note.ifBlank { "Manual debit adjustment" },
                            attachmentPath = attachPath,
                            attachmentLabel = attachLabel,
                            createdAtMs = createdAtMs
                        ) { manualEntryTarget = null }
                    } else {
                        val prevBal = balances[cust.id] ?: 0.0
                        vm.recordCreditSale(
                            branchId = branchId,
                            actor = actor,
                            customer = cust,
                            amount = amount,
                            invoiceRef = refNo,
                            dueDaysOverride = cust.defaultDueDays,
                            note = note,
                            allowLimitOverride = overrideLimit,
                            attachmentPath = attachPath,
                            attachmentLabel = attachLabel,
                            createdAtMs = createdAtMs
                        ) {
                            manualEntryTarget = null
                            scope.launch {
                                CreditSmsDispatcher.maybeDispatchAfterCreditPurchase(
                                    context = context,
                                    org = org,
                                    customer = cust,
                                    settings = automationSettings,
                                    invoiceNo = refNo.ifBlank { "Khata Entry" },
                                    billTotal = amount,
                                    creditAmount = amount,
                                    newTotalBalance = prevBal + amount,
                                    isManualKhataEntry = true,
                                    createdAtMs = createdAtMs,
                                    onLogReminder = { c, amt, msg, ch, upi, st, err ->
                                        vm.recordReminderEntry(c, amt, msg, ch, upi, st, err)?.id
                                    },
                                    onUpdateStatus = { id, st, err ->
                                        vm.updateReminderStatusDetailed(id, st, err)
                                    },
                                    onShowMessage = onShowMessage
                                )
                            }
                        }
                    }
                } else {
                    if (entryType == "ADJUSTMENT") {
                        vm.recordAdjustment(
                            branchId = branchId,
                            actor = actor,
                            customer = cust,
                            entryType = "ADJUSTMENT",
                            isDebit = false,
                            amount = amount,
                            note = note.ifBlank { "Manual credit adjustment" },
                            attachmentPath = attachPath,
                            attachmentLabel = attachLabel,
                            createdAtMs = createdAtMs
                        ) { manualEntryTarget = null }
                    } else {
                        vm.recordPayment(
                            branchId = branchId,
                            actor = actor,
                            customer = cust,
                            amount = amount,
                            mode = mode,
                            isAdvance = entryType == "ADVANCE",
                            note = note,
                            attachmentPath = attachPath,
                            attachmentLabel = attachLabel,
                            createdAtMs = createdAtMs
                        ) { newBal ->
                            manualEntryTarget = null
                            receiptShareData = Triple(cust, amount, mode to newBal)
                        }
                    }
                }
            },
            onDismiss = { manualEntryTarget = null }
        )
    }

    attachedSaleDetail?.let { (detail, phone) ->
        ReceiptPreviewAndPrintDialog(
            org = org,
            detail = detail,
            changeDue = 0.0,
            currencySymbol = currencySymbol,
            customerPhone = phone,
            defaultCountryCode = automationSettings.defaultCountryCode,
            onShowMessage = onShowMessage,
            onDismiss = { attachedSaleDetail = null }
        )
    }

    adjustTarget?.let { cust ->
        CreditAdjustmentDialog(
            customer = cust,
            onSubmit = { type, isDebit, amt, note ->
                vm.recordAdjustment(branchId, actor, cust, type, isDebit, amt, note) {
                    adjustTarget = null
                }
            },
            onDismiss = { adjustTarget = null }
        )
    }

    requestTarget?.let { cust ->
        val due = (balances[cust.id] ?: 0.0).coerceAtLeast(0.0)
        val overdueDays = ageingMap[cust.id]?.oldestOpenAgeDays ?: 0
        CustomerPaymentRequestSheet(
            customer = cust,
            amountDue = due,
            overdueDays = overdueDays,
            shopName = org.businessName,
            currencyCode = org.currencyCode,
            currencySymbol = currencySymbol,
            settings = automationSettings,
            onCheckCooldown = { vm.findRecentSentReminder(cust.id, automationSettings.reminderCooldownHours) },
            onLogReminder = { msg, ch, upi, st, err ->
                vm.recordReminderEntry(cust, due, msg, ch, upi, st, err)?.id
            },
            onUpdateReminderStatus = { id, st, err ->
                vm.updateReminderStatusDetailed(id, st, err)
            },
            onOpenSettings = {
                requestTarget = null
                onOpenSettings()
            },
            onShowMessage = onShowMessage,
            onDismiss = { requestTarget = null }
        )
    }

    if (showBatchRequest) {
        BatchPaymentRequestSheet(
            customers = customers,
            balances = balances,
            ageingMap = ageingMap,
            shopName = org.businessName,
            currencyCode = org.currencyCode,
            currencySymbol = currencySymbol,
            settings = automationSettings,
            onCheckCooldown = { cid -> vm.findRecentSentReminder(cid, automationSettings.reminderCooldownHours) },
            onLogReminder = { cust, due, msg, ch, upi, st, err ->
                vm.recordReminderEntry(cust, due, msg, ch, upi, st, err)?.id
            },
            onUpdateReminderStatus = { id, st, err ->
                vm.updateReminderStatusDetailed(id, st, err)
            },
            onShowMessage = onShowMessage,
            onDismiss = { showBatchRequest = false }
        )
    }

    singleOverdueTarget?.let { cust ->
        val freshCust = customers.firstOrNull { it.id == cust.id } ?: cust
        val entries = remember(allLedgerAsc, freshCust.id) {
            allLedgerAsc.filter { it.customerId == freshCust.id }.sortedBy { it.createdAtMs }
        }
        val preview = remember(freshCust, entries, automationSettings) {
            OverdueChargeCalculator.previewForCustomer(freshCust, entries, automationSettings)
        }
        IndividualOverdueChargeDialog(
            preview = preview,
            settings = automationSettings,
            currencySymbol = currencySymbol,
            canPost = canOverride,
            onToggleExempt = { enabled ->
                vm.setCustomerOverdueChargeEnabled(branchId, actor, freshCust.id, enabled)
            },
            onPostCharge = { p ->
                vm.postOverdueChargesBatch(branchId, actor, listOf(p), currencySymbol) {
                    singleOverdueTarget = null
                }
            },
            onDismiss = { singleOverdueTarget = null }
        )
    }

    if (showBatchOverdue) {
        BatchOverdueChargeSheet(
            customers = customers,
            allLedgerAsc = allLedgerAsc,
            settings = automationSettings,
            currencySymbol = currencySymbol,
            canOverride = canOverride,
            onToggleCustomerExempt = { cust, enabled ->
                vm.setCustomerOverdueChargeEnabled(branchId, actor, cust.id, enabled)
            },
            onPostBatch = { selected ->
                vm.postOverdueChargesBatch(branchId, actor, selected, currencySymbol) {
                    showBatchOverdue = false
                }
            },
            onOpenSettings = {
                showBatchOverdue = false
                onOpenSettings()
            },
            onDismiss = { showBatchOverdue = false }
        )
    }

    if (showBatchSms) {
        CreditSmsBatchDialog(
            allCustomers = customers,
            filteredCustomers = filteredCustomers,
            balances = balances,
            shopName = org.businessName,
            currencySymbol = currencySymbol,
            settings = automationSettings,
            onApplyBatch = { ids, enabled, presetId ->
                vm.batchUpdateCreditSmsPrefs(branchId, actor, ids, enabled, presetId)
            },
            onOpenSettings = {
                showBatchSms = false
                onOpenSettings()
            },
            onDismiss = { showBatchSms = false }
        )
    }

    receiptShareData?.let { (cust, paidAmt, modeAndRem) ->
        PaymentReceiptShareDialog(
            customer = cust,
            amountPaid = paidAmt,
            paymentMode = modeAndRem.first,
            remainingBalance = modeAndRem.second,
            shopName = org.businessName,
            currencySymbol = currencySymbol,
            settings = automationSettings,
            onLogReceipt = { msg, ch, st ->
                scope.launch {
                    vm.recordReminderEntry(cust, paidAmt, msg, ch, "", st, "")
                }
            },
            onShowMessage = onShowMessage,
            onDismiss = { receiptShareData = null }
        )
    }
}

@Composable
private fun CustomerCard(
    customer: CustomerEntity,
    balance: Double,
    overdueAmount: Double,
    lastEntry: CreditLedgerEntity?,
    currencySymbol: String,
    onOpenLedger: () -> Unit,
    onCollectClick: () -> Unit,
    onCreditSaleClick: () -> Unit,
    onRequestClick: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val balColor = when {
        overdueAmount > 0.01 -> MaterialTheme.colorScheme.error
        balance > 0.01 -> semantics.warning
        else -> semantics.success
    }
    val previewSnippet = remember(lastEntry, currencySymbol) {
        if (lastEntry == null) {
            "No entries yet · Tap to start Khata chat"
        } else {
            val prefix = if (lastEntry.debit > 0.0) "Debit +${fmtLedgerMoney(currencySymbol, lastEntry.debit)}"
            else "Credit −${fmtLedgerMoney(currencySymbol, lastEntry.credit)}"
            val billTag = if (lastEntry.billInvoiceNo.isNotBlank()) " · Bill attached"
            else if (lastEntry.attachmentPath.isNotBlank()) " · Photo attached" else ""
            "$prefix$billTag · ${formatLedgerDateHeader(lastEntry.createdAtMs)}"
        }
    }

    Surface(
        onClick = onOpenLedger,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (overdueAmount > 0.01) MaterialTheme.colorScheme.error.copy(alpha = 0.35f) else semantics.borderSubtle
        ),
        modifier = Modifier.fillMaxWidth().testTag("customer_card_${customer.customerCode}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexusInitialAvatar(name = customer.name, photoPath = customer.photoPath, size = 48.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            customer.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                customer.segment,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        previewSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (lastEntry != null && (lastEntry.billInvoiceNo.isNotBlank() || lastEntry.attachmentPath.isNotBlank())) {
                            MaterialTheme.colorScheme.primary
                        } else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (overdueAmount > 0.01) {
                        Text(
                            "Overdue ${fmtLedgerMoney(currencySymbol, overdueAmount)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (balance in -0.01..0.01) {
                        Surface(shape = RoundedCornerShape(50), color = semantics.success.copy(alpha = 0.14f)) {
                            Text(
                                text = "Settled",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantics.success,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        Text(
                            text = if (balance < -0.01) "Advance" else "You'll get",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = fmtLedgerMoney(currencySymbol, kotlin.math.abs(balance)),
                            style = MaterialTheme.typography.titleMedium.merge(MonoTabularStyle),
                            fontWeight = FontWeight.Bold,
                            color = balColor
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onOpenLedger) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Ledger Chat")
                }
                Button(onClick = onCollectClick) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Credit")
                }
                OutlinedButton(onClick = onCreditSaleClick) {
                    Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Debit")
                }
                if (balance > 0.01) {
                    OutlinedButton(
                        onClick = onRequestClick,
                        modifier = Modifier.testTag("customer_request_pay_${customer.customerCode}")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Remind")
                    }
                }
            }
        }
    }
}

@Composable
private fun AgeingBucketTile(label: String, amount: Double, symbol: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "$symbol${String.format(Locale.getDefault(), "%.0f", amount)}",
                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
