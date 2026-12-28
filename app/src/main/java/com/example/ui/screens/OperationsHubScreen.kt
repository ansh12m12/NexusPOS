package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.cloud.MultiDeviceSyncStatus
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.domain.ValidationGuards
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.OperationsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.core.util.NexusFormatters
import java.util.Date
import java.util.Locale

private val BACKUP_NAME_SANITIZE_REGEX = Regex("[^a-z0-9]+")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperationsHubScreen(
    vm: OperationsViewModel,
    org: OrganisationEntity,
    activeBranch: BranchEntity?,
    actor: EmployeeEntity,
    isLocalOnly: Boolean,
    isOnline: Boolean,
    cloudProvider: String,
    onTriggerManualSync: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    initialTab: Int = 0,
    syncStatus: MultiDeviceSyncStatus = MultiDeviceSyncStatus(),
    onOpenSyncWizard: () -> Unit = {},
    onRunFullSync: () -> Unit = {},
    onCopyShopCode: (String) -> Unit = {}
) {
    BackHandler { onBack() }

    val role = EmployeeRole.fromRaw(actor.role)
    val canManageSettings = RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS)
    val canBackupAndSync = RbacPolicy.hasPermission(role, Permission.MANAGE_BACKUP_AND_SYNC)
    val canTransfer = RbacPolicy.hasPermission(role, Permission.EDIT_CATALOG_AND_STOCK)
    val canOverrideExpired = RbacPolicy.hasPermission(role, Permission.PROCESS_RETURNS)
    val canDispense = RbacPolicy.hasPermission(role, Permission.POS_CHECKOUT)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val branches by vm.branches.collectAsStateWithLifecycle()
    val transfers by vm.transfers.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val backups by vm.backups.collectAsStateWithLifecycle()
    val syncQueue by vm.syncQueue.collectAsStateWithLifecycle()
    val conflicts by vm.conflicts.collectAsStateWithLifecycle()
    val quota by vm.quota.collectAsStateWithLifecycle()
    val pharmacyLogs by vm.pharmacyLogs.collectAsStateWithLifecycle()
    val expiringProducts by vm.expiringProducts.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()


    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var syncLogFilter by remember { mutableStateOf("ALL") }
    var showAddBranch by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingRestoreLabel by remember { mutableStateOf("backup.nposbak") }
    var showPharmacyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(org.id) { vm.refreshQuota() }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val bytes = pendingExportBytes
        pendingExportBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                ValidationGuards.runGuarded {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                            ?: error("Unable to open destination file.")
                    }
                }.onSuccess { onShowMessage("Encrypted backup saved (${bytes.size} bytes)") }
                    .onFailure { onShowMessage("Save failed: ${it.message}") }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ValidationGuards.runGuarded {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Unable to read backup file.")
                    }
                }.onSuccess { bytes ->
                    pendingRestoreLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "backup.nposbak"
                    pendingRestoreBytes = bytes
                }.onFailure { onShowMessage("Read failed: ${it.message}") }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBar(
            title = { Text("Branches, Sync & Backups") },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("ops_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = { vm.refreshQuota() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh status")
                }
            }
        )

        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            com.example.ui.components.NexusGliderTabs(
                items = listOf("Branches", "Sync & Quota", "Backups", "Pharmacy").mapIndexed { idx, label ->
                    com.example.ui.components.NexusGliderTabItem(
                        label = if (idx == 1) "Sync" else label,
                        testTag = "ops_tab_${label.lowercase().replace(" & ", "_").replace(" ", "_")}"
                    )
                },
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )
        }

        when (selectedTab) {
            // BRANCHES TAB
            0 -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (canManageSettings) {
                            Button(
                                onClick = { showAddBranch = true },
                                modifier = Modifier.weight(1f).testTag("ops_add_branch_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Branch")
                            }
                        }
                        if (canTransfer && branches.size >= 2 && products.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showTransfer = true },
                                modifier = Modifier.weight(1f).testTag("ops_transfer_stock_button")
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Transfer Stock")
                            }
                        }
                    }
                }
                items(branches, key = { it.id }) { b ->
                    val isActiveCounter = b.id == activeBranch?.id
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isActiveCounter) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Storefront, contentDescription = b.name, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${b.name} (${b.branchCode})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (isActiveCounter) "Active counter branch" else if (b.address.isNotBlank()) b.address else "Ready",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!isActiveCounter && b.active) {
                                TextButton(onClick = {
                                    vm.switchActiveBranch(b.id) { onShowMessage("Switched active branch to ${b.name}") }
                                }) { Text("Use") }
                            }
                            if (canManageSettings && branches.size > 1) {
                                Switch(
                                    checked = b.active,
                                    onCheckedChange = { checked ->
                                        vm.toggleBranchActive(actor, b.id, checked) { res ->
                                            res.onFailure { onShowMessage(it.message ?: "Action failed") }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                if (transfers.isNotEmpty()) {
                    item { Text("Recent Stock Transfers", style = MaterialTheme.typography.titleSmall) }
                    items(transfers, key = { it.id }) { t ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${t.transferNo} · ${trimPosQty(t.qty)}x ${t.productName}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${t.fromBranchName} → ${t.toBranchName} · ${t.employeeName} · ${NexusFormatters.formatDateTimeShort(t.createdAtMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // SYNC & QUOTA TAB
            1 -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    MultiDeviceSyncStatusCard(
                        syncStatus = syncStatus,
                        isLocalOnly = isLocalOnly,
                        isOnline = isOnline,
                        onOpenWizard = onOpenSyncWizard,
                        onRunFullSync = onRunFullSync,
                        onCopyShopCode = onCopyShopCode
                    )
                }
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (quota.isCritical) MaterialTheme.colorScheme.errorContainer
                        else if (quota.isWarning) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isLocalOnly) "Local Storage Only Mode" else "$cloudProvider · ${if (isOnline) "Online" else "Offline"}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isLocalOnly) "Zero cloud calls active. Sign in with Google to enable delta sync."
                                else "Estimated local usage vs Spark free tier (resets daily).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            QuotaBar("Daily Reads", "${quota.estimatedDailyReads} / ${quota.dailyReadsLimit}", quota.readFraction)
                            QuotaBar("Daily Writes", "${quota.estimatedDailyWrites} / ${quota.dailyWritesLimit}", quota.writeFraction)
                            QuotaBar(
                                "Est. Storage",
                                "${com.example.core.util.NexusFormatters.formatDecimal2(quota.estimatedStorageBytes / 1_048_576.0)} MB / 1024 MB",
                                quota.storageFraction
                            )
                            if (!isLocalOnly) {
                                Button(onClick = onTriggerManualSync, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.CloudSync, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sync Pending Outbox Now")
                                }
                            }
                        }
                    }
                }
                if (conflicts.isNotEmpty()) {
                    item { Text("Sync Conflicts (${conflicts.count { it.status == "OPEN" }} open)", style = MaterialTheme.typography.titleSmall) }
                    items(conflicts, key = { it.id }) { c ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${c.entityType} · ${c.status}", style = MaterialTheme.typography.titleSmall)
                                Text("Local v${c.localVersion} vs Cloud v${c.serverVersion}", style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle))
                                if (c.status == "OPEN" && canBackupAndSync) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            vm.resolveConflict(actor, activeBranch?.id ?: "default_branch", c.id, true) { res ->
                                                res.onSuccess { onShowMessage("Kept local version") }.onFailure { onShowMessage(it.message ?: "Failed") }
                                            }
                                        }, modifier = Modifier.weight(1f)) { Text("Keep Local") }
                                        Button(onClick = {
                                            vm.resolveConflict(actor, activeBranch?.id ?: "default_branch", c.id, false) { res ->
                                                res.onSuccess { onShowMessage("Accepted cloud version") }.onFailure { onShowMessage(it.message ?: "Failed") }
                                            }
                                        }, modifier = Modifier.weight(1f)) { Text("Use Cloud") }
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    val pendingCount = syncQueue.count { it.status == "PENDING" }
                    val failedCount = syncQueue.count { it.status == "FAILED" }
                    val syncedCount = syncQueue.count { it.status == "SYNCED" }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Sync Log (${pendingCount} pending · ${failedCount} failed · ${syncedCount} synced)",
                            style = TabularNumberStyle.merge(MaterialTheme.typography.titleSmall)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("ALL", "PENDING", "FAILED", "SYNCED").forEach { status ->
                                val count = if (status == "ALL") syncQueue.size else syncQueue.count { it.status == status }
                                FilterChip(
                                    selected = syncLogFilter == status,
                                    onClick = { syncLogFilter = status },
                                    label = { Text("$status ($count)") },
                                    modifier = Modifier.testTag("sync_log_filter_${status.lowercase()}")
                                )
                            }
                        }
                    }
                }
                val filteredQueue = if (syncLogFilter == "ALL") syncQueue else syncQueue.filter { it.status == syncLogFilter }
                if (filteredQueue.isEmpty()) {
                    item {
                        Text(
                            if (syncQueue.isEmpty()) {
                                "Outbox is empty — all changes are saved safely."
                            } else {
                                "No $syncLogFilter sync records found."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(filteredQueue, key = { it.id }) { item ->
                        val statusColor = when (item.status) {
                            "SYNCED" -> MaterialTheme.colorScheme.primary
                            "FAILED" -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.tertiary
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_log_item_${item.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${item.entityType} (${item.operation})", style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            item.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColor
                                        )
                                    }
                                    Text(
                                        NexusFormatters.formatDateTimeShort(item.createdAtMs) + " · Retries: ${item.retryCount}",
                                        style = TabularNumberStyle.merge(MaterialTheme.typography.bodySmall),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (item.lastError.isNotBlank()) {
                                        Text(
                                            item.lastError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                if (item.status == "FAILED") {
                                    TextButton(
                                        onClick = {
                                            vm.retrySyncItem(actor, activeBranch?.id ?: "default_branch", item.id) { res ->
                                                res.onSuccess { onShowMessage("Queued for immediate retry") }
                                            }
                                        },
                                        modifier = Modifier.testTag("sync_retry_${item.id}")
                                    ) { Text("Retry") }
                                }
                            }
                        }
                    }
                }
            }

            // ENCRYPTED BACKUPS TAB
            2 -> if (!canBackupAndSync) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    AccessRestrictedCard(description = "Encrypted backup export and restore require Owner / Admin access.")
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.EnhancedEncryption, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("AES-256-GCM Offline Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    "Compressed & encrypted using PBKDF2-HMAC-SHA256 + SHA-256 integrity verification. Works in Local-Only mode.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { showExportDialog = true },
                                        enabled = !busy,
                                        modifier = Modifier.weight(1f).testTag("ops_export_backup_button")
                                    ) {
                                        Icon(Icons.Rounded.EnhancedEncryption, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Export")
                                    }
                                    OutlinedButton(
                                        onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                                        enabled = !busy,
                                        modifier = Modifier.weight(1f).testTag("ops_restore_backup_button")
                                    ) {
                                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore")
                                    }
                                }
                            }
                        }
                    }
                    item { Text("Backup & Restore History", style = MaterialTheme.typography.titleSmall) }
                    if (backups.isEmpty()) {
                        item { Text("No backups created yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(backups, key = { it.id }) { b ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${b.backupType.replace("_", " ")} · ${b.recordCount} rows", style = MaterialTheme.typography.titleSmall)
                                    Text("${b.fileLabel} · ${b.sizeBytes} B · SHA256 ${b.sha256Hex.take(12)}...", style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${b.employeeName} · ${NexusFormatters.formatDateTimeShort(b.createdAtMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // PHARMACY COMPLIANCE TAB
            3 -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (org.pharmacyMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.LocalPharmacy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    if (org.pharmacyMode) "Pharmacy Mode ACTIVE" else "Pharmacy Mode OFF",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                if (org.pharmacyMode) "Mandatory batch verification, expired-stock block, and Schedule H/H1/X doctor register enabled."
                                else "Toggle Pharmacy Mode ON in Store Settings to enforce doctor & batch checks during billing.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (canDispense && products.isNotEmpty()) {
                                Button(
                                    onClick = { showPharmacyDialog = true },
                                    modifier = Modifier.fillMaxWidth().testTag("ops_log_dispense_button")
                                ) {
                                    Text("Log Schedule H / H1 Dispense")
                                }
                            }
                        }
                    }
                }
                if (expiringProducts.isNotEmpty()) {
                    item { Text("Expiring / Expired Batches (<30d)", style = MaterialTheme.typography.titleSmall) }
                    items(expiringProducts, key = { it.id }) { p ->
                        val expired = p.expiryDateMs in 1L..System.currentTimeMillis()
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (expired) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = if (expired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${p.name} · Batch ${p.batchNumber.ifBlank { "N/A" }}", style = MaterialTheme.typography.titleSmall)
                                    Text(if (expired) "EXPIRED — blocked from dispensing" else "Expires ${NexusFormatters.formatDateTimeShort(p.expiryDateMs)}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                item { Text("Dispense Register (${pharmacyLogs.size})", style = MaterialTheme.typography.titleSmall) }
                if (pharmacyLogs.isEmpty()) {
                    item { Text("No Schedule H/H1/X entries recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    items(pharmacyLogs, key = { it.id }) { log ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${log.productName} · Batch ${log.batchNumber}", style = MaterialTheme.typography.titleSmall)
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                                        Text("Sch ${log.scheduleClass}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                    }
                                }
                                Text("Dr. ${log.doctorName.ifBlank { "N/A" }} · Patient: ${log.customerName}", style = MaterialTheme.typography.bodySmall)
                                Text("${log.dispensedBy} · ${NexusFormatters.formatDateTimeShort(log.createdAtMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddBranch) {
        AddBranchDialog(
            onConfirm = { code, name, addr, phone ->
                vm.createBranch(actor, code, name, addr, phone) { res ->
                    res.onSuccess {
                        showAddBranch = false
                        onShowMessage("Created branch '${it.name}'")
                    }.onFailure { onShowMessage(it.message ?: "Failed") }
                }
            },
            onDismiss = { showAddBranch = false }
        )
    }

    if (showTransfer) {
        StockTransferDialog(
            branches = branches,
            products = products,
            onConfirm = { fromId, toId, prodId, qty, note ->
                vm.transferStock(actor, fromId, toId, prodId, qty, note) { res ->
                    res.onSuccess {
                        showTransfer = false
                        onShowMessage("Transferred ${trimPosQty(it.qty)}x ${it.productName} (${it.transferNo})")
                    }.onFailure { onShowMessage(it.message ?: "Transfer failed") }
                }
            },
            onDismiss = { showTransfer = false }
        )
    }

    if (showExportDialog) {
        PassphraseDialog(
            title = "Encrypt & Export Backup",
            subtitle = "Protect your archive with a strong passphrase. You will need this exact passphrase to restore.",
            confirmLabel = "Encrypt & Save",
            onConfirm = { pass ->
                showExportDialog = false
                val fileName = "nexuspos_${org.businessName.lowercase().replace(BACKUP_NAME_SANITIZE_REGEX, "_").take(16)}.nposbak"
                vm.createEncryptedBackup(actor, activeBranch?.id ?: "default_branch", pass, fileName) { res ->
                    res.onSuccess { out ->
                        pendingExportBytes = out.archiveBytes
                        saveBackupLauncher.launch(fileName)
                    }.onFailure { onShowMessage(it.message ?: "Backup failed") }
                }
            },
            onDismiss = { showExportDialog = false }
        )
    }

    pendingRestoreBytes?.let { bytes ->
        PassphraseDialog(
            title = "Decrypt & Restore Backup",
            subtitle = "File: $pendingRestoreLabel. Archive will be verified with AES-GCM + SHA-256 before restoring.",
            confirmLabel = "Verify & Restore",
            onConfirm = { pass ->
                pendingRestoreBytes = null
                vm.restoreEncryptedBackup(actor, activeBranch?.id ?: "default_branch", bytes, pass, pendingRestoreLabel) { res ->
                    res.onSuccess { onShowMessage("Verified & restored ${it.recordCount} records") }
                        .onFailure { onShowMessage(it.message ?: "Restore failed") }
                }
            },
            onDismiss = { pendingRestoreBytes = null }
        )
    }

    if (showPharmacyDialog) {
        PharmacyDispenseDialog(
            products = products,
            canOverrideExpired = canOverrideExpired,
            onConfirm = { prod, sched, batch, doc, rx, pat, override ->
                vm.logPharmacyDispense(
                    actor = actor,
                    branchId = activeBranch?.id ?: "default_branch",
                    product = prod,
                    scheduleClass = sched,
                    batchNumber = batch,
                    expiryDateMs = prod.expiryDateMs,
                    doctorName = doc,
                    prescriptionRef = rx,
                    customerName = pat,
                    allowExpiredOverride = override
                ) { res ->
                    res.onSuccess {
                        showPharmacyDialog = false
                        onShowMessage("Logged Schedule ${it.scheduleClass} dispense")
                    }.onFailure { onShowMessage(it.message ?: "Failed") }
                }
            },
            onDismiss = { showPharmacyDialog = false }
        )
    }
}

@Composable
private fun MultiDeviceSyncStatusCard(
    syncStatus: MultiDeviceSyncStatus,
    isLocalOnly: Boolean,
    isOnline: Boolean,
    onOpenWizard: () -> Unit,
    onRunFullSync: () -> Unit,
    onCopyShopCode: (String) -> Unit
) {
    val active = !isLocalOnly && syncStatus.enabled
    val statusLabel = when {
        isLocalOnly -> "Offline Only"
        syncStatus.isSyncing -> "Syncing..."
        active && syncStatus.isListening && isOnline -> "Live"
        active && !isOnline -> "Queued (Offline)"
        active -> "Paused"
        else -> "Not Set Up"
    }
    val statusBg = when {
        active && syncStatus.isListening && isOnline -> MaterialTheme.colorScheme.primaryContainer
        syncStatus.lastError.isNotBlank() -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val statusFg = when {
        active && syncStatus.isListening && isOnline -> MaterialTheme.colorScheme.onPrimaryContainer
        syncStatus.lastError.isNotBlank() -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ops_multi_device_sync_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = when {
                        active && syncStatus.isListening -> Icons.Rounded.CloudDone
                        active -> Icons.Rounded.CloudSync
                        else -> Icons.Rounded.CloudOff
                    },
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Multi-Device Cloud Sync",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Products, stock, sales, customers, khata & expenses across devices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusBg
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (syncStatus.isSyncing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (syncStatus.activeShopCode.isNotBlank() && !isLocalOnly) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Staff Shop Code",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = syncStatus.activeShopCode,
                                style = TabularNumberStyle.merge(MaterialTheme.typography.titleMedium),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.testTag("ops_shop_code_text")
                            )
                        }
                        IconButton(
                            onClick = { onCopyShopCode(syncStatus.activeShopCode) },
                            modifier = Modifier.testTag("ops_copy_shop_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy shop code",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            if (active || syncStatus.lastSyncedAtMs > 0L) {
                Text(
                    text = "${syncStatus.lastProductsSynced} items · ${syncStatus.lastMovementsSynced} moves · ${syncStatus.lastSalesSynced} sales\n" +
                        "${syncStatus.lastCustomersSynced} customers · ${syncStatus.lastLedgerSynced} khata · ${syncStatus.lastExpensesSynced} expenses" +
                        if (syncStatus.pendingQueueCount > 0) " · ${syncStatus.pendingQueueCount} queued" else "",
                    style = TabularNumberStyle.merge(MaterialTheme.typography.bodySmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (syncStatus.lastError.isNotBlank()) {
                Text(
                    text = syncStatus.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenWizard,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ops_open_sync_wizard_button")
                ) {
                    Text(
                        text = if (active) "Manage / Invite Staff" else "Set Up Sync",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (active) {
                    OutlinedButton(
                        onClick = onRunFullSync,
                        enabled = !syncStatus.isSyncing,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ops_sync_all_now_button")
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync All")
                    }
                }
            }
        }
    }
}


@Composable
private fun QuotaBar(label: String, detail: String, progress: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(detail, style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = when {
                progress >= 0.90f -> MaterialTheme.colorScheme.error
                progress >= 0.70f -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.primary
            }
        )
    }
}
