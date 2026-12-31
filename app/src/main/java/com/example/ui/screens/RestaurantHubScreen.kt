package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TableRestaurant
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.ui.components.NexusTextField
import com.example.ui.components.ThermalReceiptPaperCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.automation.MessageDispatcher
import com.example.core.config.FeatureFlags
import com.example.core.database.DiningOrderEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.KotItemEntity
import com.example.core.database.KotTicketEntity
import com.example.core.database.ModifierGroupEntity
import com.example.core.database.ModifierOptionEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductMetaEntity
import com.example.core.database.RestaurantTableEntity
import com.example.ui.components.BrandedEmptyState
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.ContextualHintBanner
import com.example.ui.components.DietaryDot
import com.example.ui.components.confirmTick
import com.example.ui.components.tapLight
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.RestaurantViewModel
import kotlinx.coroutines.delay
import java.util.Locale

private enum class RestaurantTab(val label: String) {
    TABLES("Tables"),
    KITCHEN("Kitchen (KDS)"),
    MODIFIERS("Modifiers & Tags")
}

@Composable
fun RestaurantHubScreen(
    vm: RestaurantViewModel,
    org: OrganisationEntity,
    actor: EmployeeEntity,
    flags: FeatureFlags,
    showHint: Boolean,
    onDismissHint: () -> Unit,
    onOpenTableInPos: (RestaurantTableEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val tables by vm.tables.collectAsStateWithLifecycle()
    val orders by vm.activeOrders.collectAsStateWithLifecycle()
    val kotTickets by vm.activeKotTickets.collectAsStateWithLifecycle()
    val kotItemsByTicket by vm.activeKotItemsByTicket.collectAsStateWithLifecycle()
    val modifierGroups by vm.modifierGroups.collectAsStateWithLifecycle()
    val modifierOptions by vm.modifierOptions.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val productMeta by vm.productMeta.collectAsStateWithLifecycle()

    val availableTabs = remember(flags) {
        buildList {
            if (flags.tablesEnabled) add(RestaurantTab.TABLES)
            if (flags.kotEnabled) add(RestaurantTab.KITCHEN)
            if (flags.modifiersEnabled) add(RestaurantTab.MODIFIERS)
            if (isEmpty()) add(RestaurantTab.TABLES)
        }
    }
    var selectedTabIndex by remember(availableTabs) { mutableIntStateOf(0) }
    val activeTab = availableTabs.getOrElse(selectedTabIndex) { availableTabs.first() }

    val context = LocalContext.current
    var showAddTableDialog by remember { mutableStateOf(false) }
    var transferSourceTable by remember { mutableStateOf<RestaurantTableEntity?>(null) }
    var mergeSourceTable by remember { mutableStateOf<RestaurantTableEntity?>(null) }
    var showAddModifierDialog by remember { mutableStateOf(false) }
    var kotSlipPreview by remember { mutableStateOf<String?>(null) }
    var voidKotTarget by remember { mutableStateOf<KotTicketEntity?>(null) }

    // Live 15s clock so table & KDS SLA timers stay accurate without manual refreshes.
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("restaurant_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Restaurant Suite",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        val occupied = tables.count { it.status == "OCCUPIED" || it.status == "BILLED" }
                        Text(
                            "$occupied/${tables.size} tables active · ${kotTickets.size} open KOTs",
                            style = TabularNumberStyle.merge(MaterialTheme.typography.bodySmall),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (activeTab == RestaurantTab.TABLES) {
                        IconButton(onClick = { showAddTableDialog = true }, modifier = Modifier.testTag("add_table_button")) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Table", tint = MaterialTheme.colorScheme.primary)
                        }
                    } else if (activeTab == RestaurantTab.MODIFIERS) {
                        IconButton(onClick = { showAddModifierDialog = true }, modifier = Modifier.testTag("add_modifier_button")) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Modifier", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    com.example.ui.components.NexusGliderTabs(
                        items = availableTabs.map { tab ->
                            com.example.ui.components.NexusGliderTabItem(
                                label = when (tab) {
                                    RestaurantTab.KITCHEN -> "Kitchen"
                                    RestaurantTab.MODIFIERS -> "Modifiers"
                                    else -> tab.label
                                },
                                badgeCount = if (tab == RestaurantTab.KITCHEN) kotTickets.size else 0,
                                testTag = "rest_tab_${tab.name.lowercase()}"
                            )
                        },
                        selectedIndex = selectedTabIndex.coerceIn(0, availableTabs.lastIndex),
                        onSelect = { selectedTabIndex = it }
                    )
                }
            }
        }

        if (showHint) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                ContextualHintBanner(
                    text = "Tip: Tap any table to start or resume a dine-in order in POS. Kitchen tickets appear live under Kitchen (KDS).",
                    onDismiss = onDismissHint
                )
            }
        }

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "restaurant_tabs",
            modifier = Modifier.weight(1f)
        ) { tab ->
            when (tab) {
                RestaurantTab.TABLES -> TablesGridSection(
                    tables = tables,
                    orders = orders,
                    nowMs = nowMs,
                    currencyCode = org.currencyCode,
                    splitTransferEnabled = flags.splitTransferEnabled,
                    onOpenTable = { table ->
                        vm.openTableOrder(table, table.guestCount.coerceAtLeast(2), actor.displayName) { res ->
                            res.onSuccess { onOpenTableInPos(table) }
                                .onFailure { onShowMessage(it.message ?: "Unable to open table") }
                        }
                    },
                    onToggleReserve = { table ->
                        vm.toggleReserved(table.id, table.status != "RESERVED")
                    },
                    onTransferClick = { transferSourceTable = it },
                    onMergeClick = { mergeSourceTable = it },
                    onDeleteClick = { table ->
                        vm.deleteTable(table.id) { res ->
                            res.onFailure { onShowMessage(it.message ?: "Cannot remove table") }
                        }
                    },
                    onAddTableClick = { showAddTableDialog = true }
                )
                RestaurantTab.KITCHEN -> KitchenDisplaySection(
                    tickets = kotTickets,
                    itemsByTicket = kotItemsByTicket,
                    nowMs = nowMs,
                    onAdvanceStatus = { ticket, next ->
                        vm.advanceKotStatus(ticket.id, next)
                        onShowMessage("${ticket.kotNo} marked $next")
                    },
                    onBumpAllReady = { readyTickets ->
                        readyTickets.forEach { vm.advanceKotStatus(it.id, "SERVED") }
                        onShowMessage("Served ${readyTickets.size} ready KOT${if (readyTickets.size == 1) "" else "s"}")
                    },
                    onVoidRequest = { voidKotTarget = it },
                    onPrintSlip = { ticket ->
                        kotSlipPreview = vm.formatKotSlip(ticket, org.businessName)
                    }
                )
                RestaurantTab.MODIFIERS -> ModifiersAndTagsSection(
                    groups = modifierGroups,
                    options = modifierOptions,
                    products = products.map { it.id to it.name },
                    productMeta = productMeta,
                    currencyCode = org.currencyCode,
                    onAddGroup = { showAddModifierDialog = true },
                    onDeleteGroup = vm::deleteModifierGroup,
                    onSaveMeta = { meta ->
                        vm.saveProductMeta(meta)
                        onShowMessage("Dish settings saved")
                    }
                )
            }
        }
    }

    if (showAddTableDialog) {
        AddTableDialog(
            onDismiss = { showAddTableDialog = false },
            onSave = { label, zone, capacity ->
                vm.saveTable(label, zone, capacity) { res ->
                    res.onSuccess {
                        showAddTableDialog = false
                        onShowMessage("Added table ${it.label}")
                    }.onFailure { onShowMessage(it.message ?: "Failed to save table") }
                }
            }
        )
    }

    transferSourceTable?.let { src ->
        val candidates = tables.filter { it.id != src.id && it.status == "AVAILABLE" }
        TablePickDialog(
            title = "Transfer ${src.label} to",
            candidates = candidates,
            onDismiss = { transferSourceTable = null },
            onPick = { target ->
                vm.transferTable(src.id, target.id) { res ->
                    res.onSuccess {
                        transferSourceTable = null
                        onShowMessage("Transferred ${src.label} → ${target.label}")
                    }.onFailure { onShowMessage(it.message ?: "Transfer failed") }
                }
            }
        )
    }

    mergeSourceTable?.let { src ->
        val candidates = tables.filter { it.id != src.id && it.activeOrderId.isNotBlank() }
        TablePickDialog(
            title = "Merge ${src.label} into",
            candidates = candidates,
            onDismiss = { mergeSourceTable = null },
            onPick = { target ->
                vm.mergeTables(src.id, target.id) { res ->
                    res.onSuccess {
                        mergeSourceTable = null
                        onShowMessage("Merged ${src.label} into ${target.label}")
                    }.onFailure { onShowMessage(it.message ?: "Merge failed") }
                }
            }
        )
    }

    if (showAddModifierDialog) {
        AddModifierDialog(
            existingGroups = modifierGroups,
            onDismiss = { showAddModifierDialog = false },
            onSave = { groupName, selType, required, optName, delta, dietary, existingId ->
                vm.saveModifierOption(groupName, selType, required, optName, delta, dietary, existingId) { res ->
                    res.onSuccess {
                        showAddModifierDialog = false
                        onShowMessage("Saved modifier '$optName'")
                    }.onFailure { onShowMessage(it.message ?: "Failed to save modifier") }
                }
            }
        )
    }

    voidKotTarget?.let { ticket ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { voidKotTarget = null },
            title = { Text("Void ${ticket.kotNo}?") },
            text = {
                NexusTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Reason (required)",
                    infoTitle = "Void KOT Reason",
                    infoText = "Short explanation stored in the kitchen log when cancelling a fired KOT ticket.",
                    infoExample = "Guest changed order",
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = reason.isNotBlank(),
                    onClick = {
                        vm.advanceKotStatus(ticket.id, "VOID", reason.trim())
                        onShowMessage("Voided ${ticket.kotNo}")
                        voidKotTarget = null
                    }
                ) { Text("Void KOT") }
            },
            dismissButton = {
                TextButton(onClick = { voidKotTarget = null }) { Text("Cancel") }
            }
        )
    }

    kotSlipPreview?.let { slip ->
        AlertDialog(
            onDismissRequest = { kotSlipPreview = null },
            title = { Text("KOT Slip Preview") },
            text = {
                ThermalReceiptPaperCard(
                    receiptText = slip,
                    badgeText = "Kitchen Order Ticket",
                    title = org.businessName.uppercase(),
                    testTag = "kot_slip_paper_preview"
                )
            },
            confirmButton = {
                Button(
                    onClick = { kotSlipPreview = null },
                    modifier = Modifier.testTag("kot_slip_done_button")
                ) { Text("Done") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val shared = MessageDispatcher.openShareSheet(context, slip, "Share KOT Slip")
                        if (!shared) onShowMessage("No share app available")
                    },
                    modifier = Modifier.testTag("kot_slip_share_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
            }
        )
    }
}

@Composable
private fun TablesGridSection(
    tables: List<RestaurantTableEntity>,
    orders: List<DiningOrderEntity>,
    nowMs: Long,
    currencyCode: String,
    splitTransferEnabled: Boolean,
    onOpenTable: (RestaurantTableEntity) -> Unit,
    onToggleReserve: (RestaurantTableEntity) -> Unit,
    onTransferClick: (RestaurantTableEntity) -> Unit,
    onMergeClick: (RestaurantTableEntity) -> Unit,
    onDeleteClick: (RestaurantTableEntity) -> Unit,
    onAddTableClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val zones = remember(tables) { listOf("All") + tables.map { it.zone }.distinct() }
    var selectedZone by remember(zones) { mutableStateOf("All") }
    val filtered = remember(tables, selectedZone) {
        if (selectedZone == "All") tables else tables.filter { it.zone == selectedZone }
    }
    val orderMap = remember(orders) { orders.associateBy { it.id } }
    val freeCount = remember(tables) { tables.count { it.status == "AVAILABLE" } }
    val occupiedCount = remember(tables) { tables.count { it.status == "OCCUPIED" } }
    val billedCount = remember(tables) { tables.count { it.status == "BILLED" } }
    val reservedCount = remember(tables) { tables.count { it.status == "RESERVED" } }

    Column(modifier = Modifier.fillMaxSize()) {
        if (tables.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusCountPill("Free", freeCount, MaterialTheme.colorScheme.primary)
                StatusCountPill("Occupied", occupiedCount, MaterialTheme.colorScheme.tertiary)
                StatusCountPill("Billed", billedCount, MaterialTheme.colorScheme.secondary)
                StatusCountPill("Reserved", reservedCount, MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            zones.forEach { z ->
                CapsuleFilterChip(
                    label = z,
                    selected = z == selectedZone,
                    onClick = {
                        haptic.tapLight()
                        selectedZone = z
                    },
                    modifier = Modifier.testTag("table_zone_${z.lowercase().replace(" ", "_")}")
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                BrandedEmptyState(
                    illustrationRes = R.drawable.img_empty_pos_1798133087032,
                    title = "No dining tables yet",
                    message = "Add your dining hall, patio, or counter tables to start tracking dine-in orders.",
                    primaryLabel = "Add First Table",
                    onPrimaryClick = onAddTableClick
                )
            }
            return
        }

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val cols = when {
                maxWidth >= 900.dp -> 4
                maxWidth >= 600.dp -> 3
                else -> 2
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { table ->
                    val order = orderMap[table.activeOrderId]
                    val (bgColor, badgeColor, statusLabel) = when (table.status) {
                        "OCCUPIED" -> Triple(
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.tertiary,
                            "Occupied"
                        )
                        "BILLED" -> Triple(
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            MaterialTheme.colorScheme.secondary,
                            "Billed"
                        )
                        "RESERVED" -> Triple(
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                            MaterialTheme.colorScheme.secondary,
                            "Reserved"
                        )
                        else -> Triple(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.primary,
                            "Available"
                        )
                    }
                    Surface(
                        onClick = {
                            haptic.confirmTick()
                            onOpenTable(table)
                        },
                        shape = RoundedCornerShape(NexusRadius.lg),
                        color = bgColor,
                        shadowElevation = 1.dp,
                        modifier = Modifier.testTag("table_card_${table.label.lowercase()}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        table.label,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(100),
                                        color = badgeColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            "● $statusLabel",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.People, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${if (table.guestCount > 0) "${table.guestCount}/" else ""}${table.capacity} · ${table.zone}",
                                    style = TabularNumberStyle.merge(MaterialTheme.typography.bodySmall),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (order != null) {
                                val elapsedMin = ((nowMs - table.occupiedAtMs) / 60_000L).coerceAtLeast(0L)
                                val timeColor = when {
                                    elapsedMin >= 60L -> MaterialTheme.colorScheme.error
                                    elapsedMin >= 30L -> MaterialTheme.colorScheme.tertiary
                                    else -> badgeColor
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "$currencyCode ${com.example.core.util.NexusFormatters.formatDecimal0(order.grandTotal)}",
                                        style = TabularNumberStyle.merge(MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(13.dp), tint = timeColor)
                                        Text("${elapsedMin}m", style = TabularNumberStyle.merge(MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)), color = timeColor)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                if (order != null && splitTransferEnabled) {
                                    IconButton(onClick = { onTransferClick(table) }) {
                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Transfer table", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onMergeClick(table) }) {
                                        Icon(Icons.Rounded.MergeType, contentDescription = "Merge table", modifier = Modifier.size(18.dp))
                                    }
                                } else {
                                    TextButton(onClick = { onToggleReserve(table) }) {
                                        Text(if (table.status == "RESERVED") "Release" else "Reserve", style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { onDeleteClick(table) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove table", modifier = Modifier.size(18.dp))
                                    }
                                }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.5.dp)
                                    .background(badgeColor.copy(alpha = 0.8f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCountPill(
    label: String,
    count: Int,
    accent: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(100),
        color = accent.copy(alpha = 0.12f)
    ) {
        Text(
            text = "$label · $count",
            style = TabularNumberStyle.merge(MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)),
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun KitchenDisplaySection(
    tickets: List<KotTicketEntity>,
    itemsByTicket: Map<String, List<KotItemEntity>>,
    nowMs: Long,
    onAdvanceStatus: (KotTicketEntity, String) -> Unit,
    onBumpAllReady: (List<KotTicketEntity>) -> Unit,
    onVoidRequest: (KotTicketEntity) -> Unit,
    onPrintSlip: (KotTicketEntity) -> Unit
) {
    val stations = listOf("ALL", "KITCHEN", "BAR", "DESSERT")
    val statuses = listOf("ALL", "NEW", "PREPARING", "READY")
    var selectedStation by remember { mutableStateOf("ALL") }
    var selectedStatus by remember { mutableStateOf("ALL") }

    val delayedCount = remember(tickets, nowMs) {
        tickets.count { ((nowMs - it.createdAtMs) / 60_000L) >= 15L }
    }
    val readyTickets = remember(tickets) { tickets.filter { it.status == "READY" } }

    val filtered = remember(tickets, selectedStation, selectedStatus) {
        tickets.filter { t ->
            (selectedStation == "ALL" || t.station == selectedStation) &&
                (selectedStatus == "ALL" || t.status == selectedStatus)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (tickets.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (delayedCount > 0) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "${tickets.size} open · $delayedCount delayed (≥15m) · ${readyTickets.size} ready",
                            style = TabularNumberStyle.merge(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)),
                            color = if (delayedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Live SLA timers refresh every 15s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (readyTickets.isNotEmpty()) {
                        Button(
                            onClick = { onBumpAllReady(readyTickets) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("kds_bump_all_ready_button")
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.kds_serve_all))
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            stations.forEach { st ->
                CapsuleFilterChip(
                    label = st,
                    selected = st == selectedStation,
                    onClick = { selectedStation = st },
                    modifier = Modifier.testTag("kds_station_${st.lowercase()}")
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            statuses.forEach { st ->
                val count = if (st == "ALL") {
                    tickets.count { selectedStation == "ALL" || it.station == selectedStation }
                } else {
                    tickets.count { (selectedStation == "ALL" || it.station == selectedStation) && it.status == st }
                }
                CapsuleFilterChip(
                    label = "$st ($count)",
                    selected = st == selectedStatus,
                    onClick = { selectedStatus = st },
                    modifier = Modifier.testTag("kds_status_${st.lowercase()}")
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                BrandedEmptyState(
                    illustrationRes = R.drawable.img_empty_pos_1798133087032,
                    title = "Kitchen queue is clear",
                    message = "New KOT tickets dispatched from POS will appear here in real time sorted by wait time."
                )
            }
            return
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.id }) { ticket ->
                val items = itemsByTicket[ticket.id].orEmpty()
                val elapsedMin = ((nowMs - ticket.createdAtMs) / 60_000L).coerceAtLeast(0L)
                val nextStatus = when (ticket.status) {
                    "NEW" -> "PREPARING"
                    "PREPARING" -> "READY"
                    else -> "SERVED"
                }
                val nextLabel = when (ticket.status) {
                    "NEW" -> "Start Prep"
                    "PREPARING" -> "Mark Ready"
                    else -> "Serve"
                }
                val urgencyColor = when {
                    elapsedMin >= 20L -> MaterialTheme.colorScheme.error
                    elapsedMin >= 10L -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }

                Surface(
                    shape = RoundedCornerShape(NexusRadius.lg),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(urgencyColor)
                        )
                        Column(
                            modifier = Modifier.weight(1f).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        ticket.kotNo,
                                        style = TabularNumberStyle.merge(MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    )
                                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                        Text(
                                            ticket.tableLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(ticket.station, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(shape = RoundedCornerShape(100), color = urgencyColor.copy(alpha = 0.14f)) {
                                    Text(
                                        "● ${elapsedMin}m · ${ticket.status}",
                                        style = TabularNumberStyle.merge(MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)),
                                        color = urgencyColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            items.forEach { item ->
                                val qtyStr = com.example.core.util.NexusFormatters.formatQty1(item.qty)
                                Column {
                                    Text(
                                        "${qtyStr}×  ${item.productName}",
                                        style = TabularNumberStyle.merge(MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                    )
                                    if (item.modifiersSummary.isNotBlank()) {
                                        Text(
                                            "+ ${item.modifiersSummary}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (item.kitchenNote.isNotBlank()) {
                                        Text(
                                            "Note: ${item.kitchenNote}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = { onPrintSlip(ticket) },
                                    shape = RoundedCornerShape(NexusRadius.md),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Slip", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                IconButton(
                                    onClick = { onVoidRequest(ticket) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Void KOT",
                                        tint = LocalNexusSemanticColors.current.expense,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Button(
                                    onClick = { onAdvanceStatus(ticket, nextStatus) },
                                    shape = RoundedCornerShape(NexusRadius.md),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(nextLabel)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModifiersAndTagsSection(
    groups: List<ModifierGroupEntity>,
    options: List<ModifierOptionEntity>,
    products: List<Pair<String, String>>,
    productMeta: List<ProductMetaEntity>,
    currencyCode: String,
    onAddGroup: () -> Unit,
    onDeleteGroup: (String) -> Unit,
    onSaveMeta: (ProductMetaEntity) -> Unit
) {
    val optionsByGroup = remember(options) { options.groupBy { it.groupId } }
    val metaByProduct = remember(productMeta) { productMeta.associateBy { it.productId } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Modifier Groups", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                TextButton(onClick = onAddGroup) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Add Option")
                }
            }
        }

        if (groups.isEmpty()) {
            item {
                BrandedEmptyState(
                    illustrationRes = R.drawable.img_empty_inventory_1798133086692,
                    title = "No menu modifiers configured",
                    message = "Create reusable add-ons like Size, Spice Level, or Extra Cheese to speed up cafe & restaurant orders.",
                    primaryLabel = "Create Modifier",
                    onPrimaryClick = onAddGroup,
                    imageWidth = 160.dp
                )
            }
        } else {
            items(groups, key = { it.id }) { grp ->
                val opts = optionsByGroup[grp.id].orEmpty()
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(grp.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                            Text(
                                "${grp.selectionType}${if (grp.required) " · Required" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(onClick = { onDeleteGroup(grp.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete group", modifier = Modifier.size(18.dp))
                            }
                        }
                        opts.forEach { opt ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DietaryDot(opt.dietaryTag)
                                    Text(opt.name, style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    if (opt.priceDelta > 0.0) "+$currencyCode ${com.example.core.util.NexusFormatters.formatDecimal2(opt.priceDelta)}" else "Included",
                                    style = TabularNumberStyle.merge(MaterialTheme.typography.bodySmall),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (products.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Dish Dietary Tags & Kitchen Station",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
            items(products.take(30), key = { it.first }) { (prodId, prodName) ->
                val meta = metaByProduct[prodId] ?: ProductMetaEntity(productId = prodId, orgId = "")
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DietaryDot(meta.dietaryTag)
                        Text(prodName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        CapsuleFilterChip(
                            label = if (meta.dietaryTag == "NONE") "Tag" else meta.dietaryTag,
                            selected = meta.dietaryTag == "VEG",
                            onClick = {
                                val nextTag = when (meta.dietaryTag) {
                                    "NONE" -> "VEG"
                                    "VEG" -> "NON_VEG"
                                    "NON_VEG" -> "VEGAN"
                                    else -> "NONE"
                                }
                                onSaveMeta(meta.copy(dietaryTag = nextTag))
                            }
                        )
                        CapsuleFilterChip(
                            label = meta.kitchenStation,
                            selected = meta.kitchenStation != "KITCHEN",
                            onClick = {
                                val nextStation = when (meta.kitchenStation) {
                                    "KITCHEN" -> "BAR"
                                    "BAR" -> "DESSERT"
                                    else -> "KITCHEN"
                                }
                                onSaveMeta(meta.copy(kitchenStation = nextStation))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddTableDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Int) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var zone by remember { mutableStateOf("Main Hall") }
    var capacity by remember { mutableStateOf("4") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Dining Table") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NexusTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = "Table Label",
                    infoText = "Short table identifier shown on the floor grid, active POS chips, and kitchen KOT slips.",
                    infoExample = "T5, P3, VIP-1",
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Main Hall", "Patio", "VIP", "Counter").forEach { z ->
                        CapsuleFilterChip(label = z, selected = zone == z, onClick = { zone = z })
                    }
                }
                NexusTextField(
                    value = capacity,
                    onValueChange = { capacity = it.filter(Char::isDigit) },
                    label = "Seat Capacity",
                    infoText = "Maximum number of guests that can comfortably sit at this table.",
                    infoExample = "4",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(label, zone, capacity.toIntOrNull() ?: 4) },
                enabled = label.isNotBlank()
            ) { Text("Save Table") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TablePickDialog(
    title: String,
    candidates: List<RestaurantTableEntity>,
    onDismiss: () -> Unit,
    onPick: (RestaurantTableEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (candidates.isEmpty()) {
                Text("No eligible tables found for this action.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    candidates.forEach { t ->
                        Surface(
                            onClick = { onPick(t) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${t.label} (${t.zone})", style = MaterialTheme.typography.titleSmall)
                                Text("${t.capacity} seats", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun AddModifierDialog(
    existingGroups: List<ModifierGroupEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean, String, Double, String, String?) -> Unit
) {
    var selectedExistingId by remember { mutableStateOf<String?>(null) }
    var groupName by remember { mutableStateOf("") }
    var selectionType by remember { mutableStateOf("MULTI") }
    var optionName by remember { mutableStateOf("") }
    var priceDelta by remember { mutableStateOf("0") }
    var dietary by remember { mutableStateOf("NONE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Modifier / Add-On") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (existingGroups.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        CapsuleFilterChip(
                            label = "New Group",
                            selected = selectedExistingId == null,
                            onClick = { selectedExistingId = null }
                        )
                        existingGroups.forEach { g ->
                            CapsuleFilterChip(
                                label = g.name,
                                selected = selectedExistingId == g.id,
                                onClick = {
                                    selectedExistingId = g.id
                                    groupName = g.name
                                }
                            )
                        }
                    }
                }
                if (selectedExistingId == null) {
                    NexusTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = "Group Name",
                        infoText = "Category heading shown above selectable options during ordering (e.g., Spice Level, Toppings, Crust).",
                        infoExample = "Extra Toppings",
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SINGLE", "MULTI").forEach { t ->
                            CapsuleFilterChip(label = t, selected = selectionType == t, onClick = { selectionType = t })
                        }
                    }
                }
                NexusTextField(
                    value = optionName,
                    onValueChange = { optionName = it },
                    label = "Option Name",
                    infoText = "Specific customization name printed on the KOT slip for kitchen staff.",
                    infoExample = "Extra Cheese",
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = priceDelta,
                    onValueChange = { priceDelta = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = "Extra Price",
                    infoText = "Additional charge added to the dish price when this modifier is selected. Enter 0 for free options.",
                    infoExample = "40.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NONE", "VEG", "NON_VEG", "VEGAN").forEach { d ->
                        CapsuleFilterChip(label = d, selected = dietary == d, onClick = { dietary = d })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = optionName.isNotBlank() && (selectedExistingId != null || groupName.isNotBlank()),
                onClick = {
                    onSave(
                        groupName,
                        selectionType,
                        false,
                        optionName,
                        priceDelta.toDoubleOrNull() ?: 0.0,
                        dietary,
                        selectedExistingId
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
