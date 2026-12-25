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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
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
import com.example.core.data.CreditAgeingCalculator
import com.example.core.database.BranchEntity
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
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusSearchField
import com.example.ui.components.NexusTabTitle
import com.example.ui.components.SectionHeader
import com.example.ui.components.SwipeActionRow
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.LocalNexusSemanticColors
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

    var showEditor by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var profileCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var creditSaleTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var paymentTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var adjustTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var pendingPdfCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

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
        val text = "Hello ${customer.name}, friendly reminder from ${org.businessName}: your current credit balance is $currencySymbol${String.format(Locale.getDefault(), "%.2f", amountDue)}. Thank you for shopping with us!"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Send Payment Reminder"))
            if (reminderIdToMark != null) {
                vm.updateReminderStatus(reminderIdToMark, "SHARED")
            } else {
                vm.queueReminder(customer, amountDue, text, "SHARE")
            }
        } catch (e: Exception) {
            onShowMessage("Unable to open share sheet: ${e.message}")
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
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.surface) {
                customerTabTitles.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("customers_tab_${title.lowercase()}")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            NexusSearchField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = "Search name, code, or mobile",
                                infoTitle = "Search Customers",
                                infoText = "Find any customer account by full name, auto-generated customer code, or mobile number.",
                                infoExample = "Rohan or 98765",
                                inputTestTag = "customers_search_input",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("ALL" to "All (${customers.size})", "DUE" to "With Due", "OVERDUE" to "Overdue", "VIP" to "VIP", "WHOLESALE" to "Wholesale", "REGULAR" to "Regular").forEach { (key, label) ->
                                    FilterChip(selected = filterMode == key, onClick = { filterMode = key }, label = { Text(label) })
                                }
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
                                    startLabel = "Collect",
                                    onSwipeStartToEnd = { paymentTarget = cust },
                                    endIcon = Icons.Rounded.ReceiptLong,
                                    endLabel = "Ledger",
                                    endContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    endContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    onSwipeEndToStart = { profileCustomer = cust }
                                ) {
                                    CustomerCard(
                                        customer = cust,
                                        balance = bal,
                                        overdueAmount = overdue,
                                        currencySymbol = currencySymbol,
                                        onOpenLedger = { profileCustomer = cust },
                                        onCollectClick = { paymentTarget = cust },
                                        onCreditSaleClick = { creditSaleTarget = cust }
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
                                        "Reminders open your device share sheet (WhatsApp/SMS). Status records QUEUED or SHARED — delivery is never faked.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (reminders.isEmpty()) {
                            item {
                                EmptyHintCard("No payment reminders queued yet. Use 'Remind' on any customer with an outstanding balance.")
                            }
                        } else {
                            items(reminders, key = { it.id }) { rem ->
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
                                                color = if (rem.status == "SHARED") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer
                                            ) {
                                                Text(
                                                    rem.status,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (rem.status == "SHARED") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(rem.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            currencySymbol = currencySymbol
        )
    }

    profileCustomer?.let { cust ->
        CustomerProfileLedgerDialog(
            customer = cust,
            currencySymbol = currencySymbol,
            canOverride = canOverride,
            ledgerFlow = vm.observeCustomerLedger(cust.id),
            onCreditSaleClick = { creditSaleTarget = cust },
            onPaymentClick = { paymentTarget = cust },
            onAdjustClick = { adjustTarget = cust },
            onEditClick = {
                editingCustomer = cust
                showEditor = true
            },
            onArchiveClick = {
                vm.archiveCustomer(branchId, actor, cust) { profileCustomer = null }
            },
            onExportPdfClick = {
                pendingPdfCustomer = cust
                pdfLauncher.launch("${cust.customerCode}_statement.pdf")
            },
            onShareReminderClick = { due -> launchShareReminder(cust, due) },
            onReverseEntry = { entryId, reason ->
                vm.reverseEntry(branchId, actor, entryId, reason)
            },
            onDismiss = { profileCustomer = null }
        )
    }

    creditSaleTarget?.let { cust ->
        CreditSaleDialog(
            customer = cust,
            currentBalance = balances[cust.id] ?: 0.0,
            currencySymbol = currencySymbol,
            canOverrideLimit = canOverride,
            onPost = { amount, ref, dueDays, note, overrideLimit ->
                vm.recordCreditSale(branchId, actor, cust, amount, ref, dueDays, note, overrideLimit) {
                    creditSaleTarget = null
                }
            },
            onDismiss = { creditSaleTarget = null }
        )
    }

    paymentTarget?.let { cust ->
        CustomerPaymentDialog(
            customer = cust,
            currentBalance = balances[cust.id] ?: 0.0,
            currencySymbol = currencySymbol,
            onPay = { amount, mode, isAdv, note ->
                vm.recordPayment(branchId, actor, cust, amount, mode, isAdv, note) {
                    paymentTarget = null
                }
            },
            onDismiss = { paymentTarget = null }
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
}

@Composable
private fun CustomerCard(
    customer: CustomerEntity,
    balance: Double,
    overdueAmount: Double,
    currencySymbol: String,
    onOpenLedger: () -> Unit,
    onCollectClick: () -> Unit,
    onCreditSaleClick: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val balColor = when {
        overdueAmount > 0.01 -> MaterialTheme.colorScheme.error
        balance > 0.01 -> semantics.warning
        else -> semantics.success
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = Modifier.fillMaxWidth().testTag("customer_card_${customer.customerCode}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexusInitialAvatar(name = customer.name, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        customer.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOfNotNull(
                            customer.customerCode,
                            customer.phone.takeIf { it.isNotBlank() },
                            customer.segment
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (overdueAmount > 0.01) {
                        Text(
                            "Overdue: $currencySymbol${String.format(Locale.getDefault(), "%.2f", overdueAmount)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (balance in -0.01..0.01) {
                        Text(
                            text = "Settled",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = semantics.success
                        )
                    } else {
                        Text(
                            text = if (balance < -0.01) "Advance" else "Due",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", kotlin.math.abs(balance))}",
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = balColor
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenLedger) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ledger")
                }
                Button(onClick = onCollectClick) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Collect")
                }
                OutlinedButton(onClick = onCreditSaleClick) {
                    Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Debit")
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
