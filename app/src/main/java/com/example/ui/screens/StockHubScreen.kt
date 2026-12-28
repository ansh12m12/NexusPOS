package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.data.WeightUnitHelper
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.StockMovementEntity
import kotlinx.coroutines.CancellationException
import com.example.core.hardware.BarcodeLabelDialog
import com.example.core.hardware.BarcodeScannerDialog
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.BrandedEmptyState
import com.example.ui.components.CeramicComboboxSearch
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.NexusGliderTabItem
import com.example.ui.components.NexusGliderTabs
import com.example.ui.components.NexusPressCard
import com.example.ui.components.NexusSearchField
import com.example.ui.components.NexusStatusTag
import com.example.ui.components.NexusTabTitle
import com.example.ui.components.NexusTagTone
import com.example.ui.components.ProductCategoryGlyph
import com.example.ui.components.SectionHeader
import com.example.ui.components.SwipeActionRow
import com.example.core.config.NegativeStockPolicy
import com.example.core.config.SavedFilterPreset
import com.example.core.data.ActivityRepository
import com.example.core.datastore.AppPreferences
import com.example.core.domain.ProductTagHelper
import com.example.core.domain.StockShortfall
import com.example.core.domain.StoreContext
import com.example.core.database.PurchaseOrderEntity
import com.example.core.database.RecordActivityEntity
import com.example.ui.components.NegativeStockBlockedDialog
import com.example.ui.components.NegativeStockConfirmDialog
import com.example.ui.components.RecordTimelineSheet
import com.example.ui.components.SavedFilterPresetsBar
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.InventoryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.core.util.NexusFormatters
import java.util.Date
import java.util.Locale

private val stockTabTitles = listOf("Products", "Movements", "Suppliers", "PO & GRN")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockHubScreen(
    vm: InventoryViewModel,
    org: OrganisationEntity,
    branch: BranchEntity?,
    actor: EmployeeEntity,
    defaultCountryCode: String = "91",
    initialTab: Int = 0,
    initialTabNonce: Int = 0,
    initialFilterMode: String? = null,
    initialFilterNonce: Int = 0,
    suppliersOnlyMode: Boolean = false,
    negativeStockPolicy: NegativeStockPolicy = NegativeStockPolicy.WARN,
    activityRepo: ActivityRepository? = null,
    prefs: AppPreferences? = null,
    onBack: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit
) {
    if (suppliersOnlyMode && onBack != null) {
        BackHandler { onBack() }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val products by vm.products.collectAsStateWithLifecycle()
    val variantsByProductId by vm.variantsByProductId.collectAsStateWithLifecycle()
    val uomIndex by vm.uomIndex.collectAsStateWithLifecycle()
    val oversoldProducts by vm.oversoldProducts.collectAsStateWithLifecycle()
    val expiringProducts by vm.expiringProducts.collectAsStateWithLifecycle()
    val valuation by vm.valuation.collectAsStateWithLifecycle()
    val movements by vm.stockMovements.collectAsStateWithLifecycle()
    val suppliers by vm.suppliers.collectAsStateWithLifecycle()
    val supplierBalances by vm.supplierBalances.collectAsStateWithLifecycle()
    val purchaseOrders by vm.purchaseOrders.collectAsStateWithLifecycle()
    val vmMessage by vm.message.collectAsStateWithLifecycle()

    LaunchedEffect(vmMessage) {
        vmMessage?.let {
            onShowMessage(it)
            vm.clearMessage()
        }
    }

    val role = EmployeeRole.fromRaw(actor.role)
    val canEdit = RbacPolicy.hasPermission(role, Permission.EDIT_CATALOG_AND_STOCK)
    val canViewCost = RbacPolicy.hasPermission(role, Permission.VIEW_COST_AND_PROFIT) ||
        RbacPolicy.hasPermission(role, Permission.VIEW_COST_ONLY)

    val branchId = branch?.id ?: "br_main"
    val branchCode = branch?.branchCode ?: "BR01"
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

    var selectedTab by remember(suppliersOnlyMode) {
        mutableIntStateOf(if (suppliersOnlyMode) initialTab.coerceIn(2, 3) else initialTab)
    }
    LaunchedEffect(initialTab, initialTabNonce, suppliersOnlyMode) {
        if (initialTabNonce > 0) {
            selectedTab = if (suppliersOnlyMode) initialTab.coerceIn(2, 3) else initialTab
        }
    }
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") }
    var tagFilter by remember { mutableStateOf("") }
    var activePresetId by remember { mutableStateOf<String?>(null) }
    var timelinePo by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showPoFilterSheet by remember { mutableStateOf(false) }
    var poStatusFilter by remember { mutableStateOf("ALL") }
    var activePoPresetId by remember { mutableStateOf<String?>(null) }
    var showReorderSupplierPicker by remember { mutableStateOf(false) }
    LaunchedEffect(initialFilterMode, initialFilterNonce) {
        if (initialFilterNonce > 0 && !initialFilterMode.isNullOrBlank()) {
            filterMode = initialFilterMode
            tagFilter = ""
            activePresetId = null
        }
    }
    val stockPresetsFlow = remember(prefs, org.id) {
        prefs?.observeFilterPresets(org.id, SavedFilterPreset.SCOPE_STOCK)
    }
    val stockPresets by (stockPresetsFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val poPresetsFlow = remember(prefs, org.id) {
        prefs?.observeFilterPresets(org.id, SavedFilterPreset.SCOPE_PURCHASE_ORDERS)
    }
    val poPresets by (poPresetsFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val filteredPurchaseOrders = remember(purchaseOrders, poStatusFilter) {
        when (poStatusFilter) {
            "DRAFT" -> purchaseOrders.filter { it.docstatus == com.example.core.domain.DocStatus.DRAFT.code }
            "OPEN" -> purchaseOrders.filter { it.docstatus == com.example.core.domain.DocStatus.SUBMITTED.code && (it.status == "ORDERED" || it.status == "PARTIAL") }
            "RECEIVED" -> purchaseOrders.filter { it.status == "RECEIVED" }
            "CANCELLED" -> purchaseOrders.filter { it.docstatus == com.example.core.domain.DocStatus.CANCELLED.code || it.status == "CANCELLED" }
            else -> purchaseOrders
        }
    }
    var showSearchScanner by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showProductEditor by remember { mutableStateOf(false) }
    var adjustingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var labelProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var archiveTarget by remember { mutableStateOf<ProductEntity?>(null) }
    var showRestockSheet by remember { mutableStateOf(false) }
    var restockSupplierId by remember { mutableStateOf<String?>(null) }
    var blockedShortfalls by remember { mutableStateOf<List<StockShortfall>>(emptyList()) }
    var warnShortfalls by remember { mutableStateOf<List<StockShortfall>>(emptyList()) }
    var pendingAdjustRetry by remember { mutableStateOf<(() -> Unit)?>(null) }

    val expiringIds by remember(expiringProducts) {
        derivedStateOf { expiringProducts.map { it.id }.toSet() }
    }
    val categories by remember(products) {
        derivedStateOf { products.map { it.categoryName }.filter { it.isNotBlank() }.distinct().sorted() }
    }
    val availableTags by remember(products) {
        derivedStateOf { ProductTagHelper.collectAllUnique(products.map { it.tags }) }
    }
    val reorderCandidates by remember(products) {
        derivedStateOf { products.filter { com.example.core.domain.SmartReorderHelper.isReorderCandidate(it) } }
    }

    val filteredProducts by remember(products, searchQuery, filterMode, tagFilter, expiringIds, uomIndex) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            val uomBarcodeMatchId = if (q.isNotEmpty()) uomIndex.findByBarcode(q)?.productId else null
            products.filter { p ->
                val matchesQuery = q.isEmpty() ||
                    p.name.lowercase().contains(q) ||
                    p.sku.lowercase().contains(q) ||
                    p.barcode.lowercase().contains(q) ||
                    p.categoryName.lowercase().contains(q) ||
                    p.tags.lowercase().contains(q) ||
                    p.id == uomBarcodeMatchId
                val matchesTag = tagFilter.isBlank() || ProductTagHelper.matchesTag(p.tags, tagFilter)
                val matchesFilter = when (filterMode) {
                    "ALL" -> true
                    "REORDER" -> com.example.core.domain.SmartReorderHelper.isReorderCandidate(p)
                    "OVERSOLD" -> p.stockQty < 0.0
                    "LOW" -> p.stockQty <= p.minStock
                    "EXPIRING" -> p.id in expiringIds
                    else -> p.categoryName == filterMode
                }
                matchesQuery && matchesFilter && matchesTag
            }
        }
    }

    // SAF CSV Export (no broad storage permissions required)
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
                        } ?: error("Unable to open destination file.")
                    }
                    onShowMessage("Exported catalog CSV (${products.size} products)")
                } catch (e: CancellationException) {
                    throw e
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
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Unable to read CSV file.")
                    }
                    if (content.isBlank()) {
                        onShowMessage("Selected CSV file is empty.")
                    } else {
                        vm.importCsv(branchId, actor, content)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    onShowMessage("Import failed: ${e.message}")
                }
            }
        }
    }



    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
        ) {
            // Header
            val reducedMotion = rememberReducedMotion()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .staggeredEntrance(0, reducedMotion),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (suppliersOnlyMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("suppliers_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Suppliers & POs",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${suppliers.size} vendors · ${purchaseOrders.size} purchase orders",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    NexusTabTitle(
                        title = "Stock",
                        subtitle = if (canViewCost) {
                            "${valuation.productCount} products worth ${com.example.core.util.NexusFormatters.formatMoneyGroupedWhole(currencySymbol, valuation.totalValue)} at cost"
                        } else {
                            "${valuation.productCount} products · ${valuation.lowStockCount} low · ${valuation.outOfStockCount} out"
                        },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (canEdit) {
                                    IconButton(
                                        onClick = { importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/*")) },
                                        modifier = Modifier.testTag("stock_import_csv_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.UploadFile,
                                            contentDescription = "Import CSV",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { exportCsvLauncher.launch("nexuspos_products.csv") },
                                    modifier = Modifier.testTag("stock_export_csv_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "Export CSV",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    )
                    // 4 quick-action tiles matching reference design
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StockQuickTile(
                            label = "Stock in",
                            icon = Icons.Rounded.Download,
                            onClick = { selectedTab = 3 },
                            modifier = Modifier.weight(1f)
                        )
                        StockQuickTile(
                            label = "Adjust",
                            icon = Icons.Rounded.SwapVert,
                            onClick = {
                                if (canEdit && products.isNotEmpty()) adjustingProduct = products.first()
                                else selectedTab = 1
                            },
                            modifier = Modifier.weight(1f)
                        )
                        StockQuickTile(
                            label = "Suppliers",
                            icon = Icons.Rounded.Inventory2,
                            onClick = { selectedTab = 2 },
                            modifier = Modifier.weight(1f)
                        )
                        StockQuickTile(
                            label = "Restock",
                            icon = Icons.Rounded.Chat,
                            onClick = {
                                restockSupplierId = null
                                showRestockSheet = true
                            },
                            modifier = Modifier.weight(1f).testTag("stock_quick_restock_tile")
                        )
                    }
                }
            }

            // Tab Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                if (suppliersOnlyMode) {
                    NexusGliderTabs(
                        items = listOf(
                            NexusGliderTabItem(
                                label = "Suppliers",
                                badgeCount = suppliers.size,
                                testTag = "suppliers_tab_vendors"
                            ),
                            NexusGliderTabItem(
                                label = "PO & GRN",
                                badgeCount = purchaseOrders.count { it.status == "PENDING" || it.status == "ORDERED" },
                                testTag = "suppliers_tab_po"
                            )
                        ),
                        selectedIndex = (selectedTab - 2).coerceIn(0, 1),
                        onSelect = { selectedTab = it + 2 }
                    )
                } else {
                    NexusGliderTabs(
                        items = stockTabTitles.mapIndexed { index, title ->
                            NexusGliderTabItem(
                                label = title,
                                badgeCount = when (index) {
                                    2 -> suppliers.size
                                    3 -> purchaseOrders.count { it.status == "PENDING" || it.status == "ORDERED" }
                                    else -> 0
                                },
                                testTag = "stock_tab_${title.lowercase().replace(" ", "_")}"
                            )
                        },
                        selectedIndex = selectedTab.coerceIn(0, stockTabTitles.lastIndex),
                        onSelect = { selectedTab = it }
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
                            CeramicComboboxSearch(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = "Search name, SKU, barcode, or category",
                                suggestions = filteredProducts,
                                itemKey = { it.id },
                                itemTitle = { it.name },
                                itemSubtitle = { p ->
                                    listOf(p.sku, p.categoryName).filter { it.isNotBlank() }.joinToString(" · ")
                                },
                                itemTrailing = { p ->
                                    val qtyTxt = if (p.stockQty % 1.0 == 0.0) p.stockQty.toInt().toString() else "%.1f".format(p.stockQty)
                                    "$qtyTxt ${p.unit}"
                                },
                                onSelect = { product ->
                                    editingProduct = product
                                    showProductEditor = true
                                },
                                onScanBarcode = { showSearchScanner = true },
                                emptyActionLabel = if (searchQuery.isNotBlank()) "Add \"$searchQuery\" to Stock" else null,
                                onEmptyAction = {
                                    editingProduct = null
                                    showProductEditor = true
                                },
                                searchTestTag = "stock_search_input",
                                scanTestTag = "stock_scan_search_button"
                            )
                        }

                        item {
                            val activeFilterCount = (if (filterMode != "ALL") 1 else 0) + (if (tagFilter.isNotBlank()) 1 else 0)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                com.example.ui.components.MorphingFilterTriggerButton(
                                    activeCount = activeFilterCount,
                                    onClick = { showFilterSheet = true }
                                )
                                if (filterMode != "ALL") {
                                    FilterChip(
                                        selected = true,
                                        onClick = { filterMode = "ALL"; activePresetId = null },
                                        label = { Text("$filterMode ×") },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                                if (tagFilter.isNotBlank()) {
                                    FilterChip(
                                        selected = true,
                                        onClick = { tagFilter = ""; activePresetId = null },
                                        label = { Text("#$tagFilter ×") },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                                if (canEdit && reorderCandidates.isNotEmpty() && suppliers.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { showReorderSupplierPicker = true },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("stock_smart_reorder_po_button")
                                    ) {
                                        Text("Draft PO (${reorderCandidates.size})")
                                    }
                                }
                                if (oversoldProducts.isNotEmpty() && filterMode != "OVERSOLD") {
                                    FilterChip(
                                        selected = false,
                                        onClick = { filterMode = "OVERSOLD"; activePresetId = null },
                                        label = { Text("Oversold (${oversoldProducts.size})") },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("stock_filter_oversold_chip")
                                    )
                                }
                            }
                        }

                        if (prefs != null) {
                            item {
                                SavedFilterPresetsBar(
                                    presets = stockPresets,
                                    activePresetId = activePresetId,
                                    canSaveCurrent = filterMode != "ALL" || searchQuery.isNotBlank() || tagFilter.isNotBlank(),
                                    onApplyPreset = { preset ->
                                        if (activePresetId == preset.id) {
                                            activePresetId = null
                                            filterMode = "ALL"
                                            searchQuery = ""
                                            tagFilter = ""
                                        } else {
                                            activePresetId = preset.id
                                            filterMode = preset.filterKey
                                            searchQuery = preset.query
                                            tagFilter = preset.tagFilter
                                        }
                                    },
                                    onSavePreset = { name ->
                                        val preset = SavedFilterPreset(
                                            scope = SavedFilterPreset.SCOPE_STOCK,
                                            name = name,
                                            filterKey = filterMode,
                                            query = searchQuery,
                                            tagFilter = tagFilter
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

                        if (!canEdit) {
                            item {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = "View-only catalog mode for ${role.label}. Editing requires Manager or Owner access.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredProducts.isEmpty()) {
                            item {
                                BrandedEmptyState(
                                    illustrationRes = R.drawable.img_empty_inventory_1798133086692,
                                    title = if (products.isEmpty()) "Your catalog is empty" else "No matching products",
                                    message = if (products.isEmpty()) {
                                        "Add your first item or import a CSV spreadsheet to enable fast barcode billing and stock alerts."
                                    } else {
                                        "Try clearing your search term or switching category filters."
                                    },
                                    primaryLabel = if (products.isEmpty() && canEdit) "Add First Product" else null,
                                    onPrimaryClick = if (products.isEmpty() && canEdit) {
                                        {
                                            editingProduct = null
                                            showProductEditor = true
                                        }
                                    } else null,
                                    primaryTestTag = "empty_add_product_button"
                                )
                            }
                        } else {
                            items(filteredProducts, key = { it.id }, contentType = { "product" }) { product ->
                                val itemVariants = variantsByProductId[product.id].orEmpty()
                                if (canEdit) {
                                    SwipeActionRow(
                                        startIcon = Icons.Rounded.Edit,
                                        startLabel = "Edit",
                                        onSwipeStartToEnd = {
                                            editingProduct = product
                                            showProductEditor = true
                                        },
                                        endIcon = Icons.Rounded.SwapVert,
                                        endLabel = "Adjust",
                                        endContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        endContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        onSwipeEndToStart = { adjustingProduct = product }
                                    ) {
                                        ProductCard(
                                            product = product,
                                            variants = itemVariants,
                                            currencySymbol = currencySymbol,
                                            canViewCost = canViewCost,
                                            canEdit = canEdit,
                                            isExpiringSoon = product.id in expiringIds,
                                            onLabelClick = { labelProduct = product },
                                            onAdjustClick = { adjustingProduct = product },
                                            onEditClick = {
                                                editingProduct = product
                                                showProductEditor = true
                                            },
                                            onArchiveClick = { archiveTarget = product }
                                        )
                                    }
                                } else {
                                    ProductCard(
                                        product = product,
                                        variants = itemVariants,
                                        currencySymbol = currencySymbol,
                                        canViewCost = canViewCost,
                                        canEdit = canEdit,
                                        isExpiringSoon = product.id in expiringIds,
                                        onLabelClick = { labelProduct = product },
                                        onAdjustClick = { adjustingProduct = product },
                                        onEditClick = {
                                            editingProduct = product
                                            showProductEditor = true
                                        },
                                        onArchiveClick = { archiveTarget = product }
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    KpiMetricCard(
                                        title = "Stock Value",
                                        value = if (canViewCost) {
                                            com.example.core.util.NexusFormatters.formatMoney(currencySymbol, valuation.totalValue)
                                        } else {
                                            "Hidden"
                                        },
                                        subtitle = if (canViewCost) "At purchase cost" else "Manager/Owner only",
                                        icon = if (canViewCost) Icons.Rounded.Inventory2 else Icons.Rounded.Lock,
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    KpiMetricCard(
                                        title = "Active SKUs",
                                        value = valuation.productCount.toString(),
                                        subtitle = "${categories.size} categories",
                                        icon = Icons.Rounded.LocalOffer,
                                        accentColor = MaterialTheme.colorScheme.secondary,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    KpiMetricCard(
                                        title = "Low Stock",
                                        value = valuation.lowStockCount.toString(),
                                        subtitle = "At or below min alert",
                                        icon = Icons.Rounded.WarningAmber,
                                        accentColor = MaterialTheme.colorScheme.tertiary,
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    KpiMetricCard(
                                        title = "Zero / Oversold",
                                        value = valuation.outOfStockCount.toString(),
                                        subtitle = if (oversoldProducts.isNotEmpty()) "${oversoldProducts.size} negative to reconcile" else "${expiringProducts.size} expiring <30d",
                                        icon = Icons.Rounded.WarningAmber,
                                        accentColor = MaterialTheme.colorScheme.error,
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        if (expiringProducts.isNotEmpty()) {
                            item {
                                SectionHeader("Expiring Within 30 Days")
                            }
                            items(expiringProducts, key = { "exp_${it.id}" }, contentType = { "expiring_product" }) { p ->
                                val daysLeft = ((p.expiryDateMs - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L)
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "Batch: ${p.batchNumber.ifBlank { "N/A" }} · Qty: ${formatQty(p.stockQty)} ${p.unit}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = if (daysLeft == 0L) "Expired/Today" else "${daysLeft}d left",
                                            style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                            color = MaterialTheme.colorScheme.tertiary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            SectionHeader("Stock Movement Ledger (Append-Only)")
                        }

                        if (movements.isEmpty()) {
                            item {
                                EmptyHintCard("No stock movements yet. Opening stock, GRNs, and adjustments are permanently logged here.")
                            }
                        } else {
                            items(movements, key = { it.id }, contentType = { "stock_movement" }) { mv ->
                                MovementRowCard(movement = mv, formattedTime = NexusFormatters.formatDateTimeShort(mv.createdAtMs))
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        item {
                            SuppliersSection(
                                suppliers = suppliers,
                                balances = supplierBalances,
                                currencySymbol = currencySymbol,
                                canEdit = canEdit,
                                observeLedger = vm::observeSupplierLedger,
                                onSaveSupplier = { vm.saveSupplier(branchId, actor, it) },
                                onRecordPayment = { sup, amt, mode, note ->
                                    vm.recordSupplierPayment(branchId, actor, sup, amt, mode, note)
                                },
                                onRecordPaymentDetailed = { sup, amt, mode, note, refNo, entryType, createdAtMs, attachPath, attachLabel ->
                                    vm.recordSupplierPayment(
                                        branchId = branchId,
                                        actor = actor,
                                        supplier = sup,
                                        amount = amt,
                                        mode = mode,
                                        note = note,
                                        attachmentPath = attachPath,
                                        attachmentLabel = attachLabel,
                                        createdAtMs = createdAtMs,
                                        refNo = refNo,
                                        entryType = entryType
                                    )
                                },
                                onRecordDebitDetailed = { sup, amt, entryType, refNo, mode, note, createdAtMs, attachPath, attachLabel ->
                                    vm.recordSupplierDebit(
                                        branchId = branchId,
                                        actor = actor,
                                        supplier = sup,
                                        amount = amt,
                                        entryType = entryType,
                                        refNo = refNo,
                                        mode = mode,
                                        note = note,
                                        attachmentPath = attachPath,
                                        attachmentLabel = attachLabel,
                                        createdAtMs = createdAtMs
                                    )
                                },
                                onLoadPoByRef = { refId -> vm.loadPoDetailForLedger(refId) },
                                onSendRestock = { supId ->
                                    restockSupplierId = supId
                                    showRestockSheet = true
                                }
                            )
                        }
                    }
                }

                3 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        item {
                            val poFilterLabel = when (poStatusFilter) {
                                "DRAFT" -> "Draft"
                                "OPEN" -> "Open / Ordered"
                                "RECEIVED" -> "Received"
                                "CANCELLED" -> "Cancelled"
                                else -> "All"
                            }
                            PurchaseOrdersSection(
                                orders = filteredPurchaseOrders,
                                suppliers = suppliers,
                                products = products,
                                uomIndex = uomIndex,
                                currencySymbol = currencySymbol,
                                canEdit = canEdit,
                                statusFilterLabel = poPresets.firstOrNull { it.id == activePoPresetId }?.name ?: poFilterLabel,
                                activeFilterCount = if (poStatusFilter != "ALL") 1 else 0,
                                totalOrderCount = purchaseOrders.size,
                                onOpenFilters = { showPoFilterSheet = true },
                                onClearFilter = {
                                    poStatusFilter = "ALL"
                                    activePoPresetId = null
                                },
                                onCreatePo = { sup, lines, notes ->
                                    vm.createPurchaseOrder(branchId, branchCode, actor, sup, lines, notes)
                                },
                                onReceivePo = { po ->
                                    vm.receivePurchaseOrder(branchId, actor, po)
                                },
                                onLoadPoItems = { poId -> vm.getPoItems(poId) },
                                onUpdatePo = { po, sup, lines, notes ->
                                    vm.updatePurchaseOrder(branchId, actor, po.id, sup, lines, notes)
                                },
                                onSubmitPo = { po ->
                                    vm.submitDraftPurchaseOrder(branchId, actor, po)
                                },
                                onCancelPo = { po, reason ->
                                    vm.cancelPurchaseOrder(branchId, actor, po, reason)
                                },
                                onAmendPo = { po ->
                                    vm.amendPurchaseOrder(branchId, actor, po)
                                },
                                onOpenTimeline = if (activityRepo != null) { { po -> timelinePo = po } } else null
                            )
                        }
                    }
                }
            }
        }

        if (selectedTab == 0 && canEdit) {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showProductEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("stock_add_product_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add product")
            }
        }

        if (selectedTab == 0) {
            val stockStatusOptions = remember(
                products.size,
                reorderCandidates.size,
                oversoldProducts.size,
                valuation.lowStockCount,
                valuation.outOfStockCount,
                expiringProducts.size,
                categories
            ) {
                buildList {
                    add(com.example.ui.components.MorphFilterOption("ALL", "All", products.size))
                    add(com.example.ui.components.MorphFilterOption("REORDER", "Reorder Soon", reorderCandidates.size))
                    if (oversoldProducts.isNotEmpty()) {
                        add(com.example.ui.components.MorphFilterOption("OVERSOLD", "Oversold", oversoldProducts.size))
                    }
                    add(com.example.ui.components.MorphFilterOption("LOW", "Low Stock", valuation.lowStockCount + valuation.outOfStockCount))
                    add(com.example.ui.components.MorphFilterOption("EXPIRING", "Expiring", expiringProducts.size))
                    categories.forEach { cat ->
                        add(com.example.ui.components.MorphFilterOption(cat, cat))
                    }
                }
            }
            com.example.ui.components.MorphingFilterSheetOverlay(
                expanded = showFilterSheet,
                onDismiss = { showFilterSheet = false },
                title = "Filter Stock",
                statusOptions = stockStatusOptions,
                selectedStatus = filterMode,
                onSelectStatus = {
                    filterMode = it
                    activePresetId = null
                },
                tagOptions = availableTags,
                selectedTag = tagFilter,
                onSelectTag = {
                    tagFilter = it
                    activePresetId = null
                },
                savedPresets = stockPresets,
                activePresetId = activePresetId,
                onApplyPreset = { preset ->
                    filterMode = preset.filterKey
                    searchQuery = preset.query
                    tagFilter = preset.tagFilter
                    activePresetId = preset.id
                },
                onSavePreset = if (prefs != null) ({ name ->
                    val preset = SavedFilterPreset(
                        scope = SavedFilterPreset.SCOPE_STOCK,
                        name = name,
                        filterKey = filterMode,
                        query = searchQuery,
                        tagFilter = tagFilter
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
                matchingCount = filteredProducts.size,
                onResetAll = {
                    filterMode = "ALL"
                    tagFilter = ""
                    searchQuery = ""
                    activePresetId = null
                }
            )
        }

        if (selectedTab == 3) {
            val poStatusOptions = remember(purchaseOrders) {
                listOf(
                    com.example.ui.components.MorphFilterOption("ALL", "All", purchaseOrders.size),
                    com.example.ui.components.MorphFilterOption("DRAFT", "Draft", purchaseOrders.count { it.docstatus == com.example.core.domain.DocStatus.DRAFT.code }),
                    com.example.ui.components.MorphFilterOption("OPEN", "Open / Ordered", purchaseOrders.count { it.docstatus == com.example.core.domain.DocStatus.SUBMITTED.code && (it.status == "ORDERED" || it.status == "PARTIAL") }),
                    com.example.ui.components.MorphFilterOption("RECEIVED", "Received", purchaseOrders.count { it.status == "RECEIVED" }),
                    com.example.ui.components.MorphFilterOption("CANCELLED", "Cancelled", purchaseOrders.count { it.docstatus == com.example.core.domain.DocStatus.CANCELLED.code || it.status == "CANCELLED" })
                )
            }
            com.example.ui.components.MorphingFilterSheetOverlay(
                expanded = showPoFilterSheet,
                onDismiss = { showPoFilterSheet = false },
                title = "Filter Purchase Orders",
                statusOptions = poStatusOptions,
                selectedStatus = poStatusFilter,
                onSelectStatus = {
                    poStatusFilter = it
                    activePoPresetId = null
                },
                savedPresets = poPresets,
                activePresetId = activePoPresetId,
                onApplyPreset = { preset ->
                    poStatusFilter = preset.filterKey.ifBlank { "ALL" }
                    activePoPresetId = preset.id
                },
                onSavePreset = if (prefs != null) ({ name ->
                    val preset = SavedFilterPreset(
                        scope = SavedFilterPreset.SCOPE_PURCHASE_ORDERS,
                        name = name,
                        filterKey = poStatusFilter
                    )
                    scope.launch {
                        prefs.saveFilterPreset(org.id, preset)
                        activePoPresetId = preset.id
                        onShowMessage("Saved view '$name'")
                    }
                }) else null,
                onDeletePreset = { preset ->
                    scope.launch {
                        prefs?.deleteFilterPreset(org.id, preset.id)
                        if (activePoPresetId == preset.id) activePoPresetId = null
                    }
                },
                matchingCount = filteredPurchaseOrders.size,
                onResetAll = {
                    poStatusFilter = "ALL"
                    activePoPresetId = null
                }
            )
        }
    }

    if (showReorderSupplierPicker) {
        val draftLines = remember(reorderCandidates) {
            com.example.core.domain.SmartReorderHelper.buildReorderPoLines(reorderCandidates)
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showReorderSupplierPicker = false },
            title = { Text("Create Smart Reorder Draft PO") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${draftLines.size} low/tagged SKU(s) will be added with suggested restock quantities. Pick a supplier:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    suppliers.forEach { sup ->
                        Surface(
                            onClick = {
                                showReorderSupplierPicker = false
                                vm.createPurchaseOrder(
                                    branchId = branchId,
                                    branchCode = branchCode,
                                    actor = actor,
                                    supplier = sup,
                                    lines = draftLines,
                                    notes = "Smart Reorder Draft (${draftLines.size} items)"
                                ) {
                                    selectedTab = 3
                                    onShowMessage("Draft PO created for ${sup.name}")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(sup.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("Select", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showReorderSupplierPicker = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showProductEditor) {
        ProductEditorDialog(
            existing = editingProduct,
            suppliers = suppliers,
            pharmacyMode = org.pharmacyMode,
            canEditCost = canViewCost,
            onSave = { input ->
                vm.saveProduct(branchId, actor, input) {
                    showProductEditor = false
                    editingProduct = null
                }
            },
            onDismiss = {
                showProductEditor = false
                editingProduct = null
            },
            existingProducts = products,
            orgId = org.id,
            currencySymbol = currencySymbol,
            existingVariants = editingProduct?.let { variantsByProductId[it.id].orEmpty() }.orEmpty(),
            existingUoms = editingProduct?.let { uomIndex.byProductId[it.id].orEmpty() }.orEmpty()
        )
    }

    adjustingProduct?.let { product ->
        val prodUoms = remember(uomIndex, product.id, product.unit, product.sellingPrice, product.purchasePrice) {
            uomIndex.optionsForProduct(product.id, product.unit, product.sellingPrice, product.purchasePrice)
        }
        StockAdjustDialog(
            product = product,
            variants = variantsByProductId[product.id].orEmpty(),
            uomOptions = prodUoms,
            onAdjust = { refType, delta, note ->
                vm.adjustStock(
                    branchId = branchId,
                    actor = actor,
                    product = product,
                    refType = refType,
                    qtyDelta = delta,
                    note = note,
                    negativeStockPolicy = negativeStockPolicy,
                    onBlocked = { blockedShortfalls = it },
                    onWarn = { shortfalls ->
                        warnShortfalls = shortfalls
                        pendingAdjustRetry = {
                            vm.adjustStock(
                                branchId = branchId,
                                actor = actor,
                                product = product,
                                refType = refType,
                                qtyDelta = delta,
                                note = note,
                                negativeStockPolicy = negativeStockPolicy,
                                confirmNegativeStock = true,
                                onBlocked = { blockedShortfalls = it }
                            ) {
                                adjustingProduct = null
                            }
                        }
                    }
                ) {
                    adjustingProduct = null
                }
            },
            onAdjustVariant = { variantId, variantName, refType, delta, note ->
                vm.adjustStock(
                    branchId = branchId,
                    actor = actor,
                    product = product,
                    refType = refType,
                    qtyDelta = delta,
                    note = note,
                    variantId = variantId,
                    variantName = variantName,
                    negativeStockPolicy = negativeStockPolicy,
                    onBlocked = { blockedShortfalls = it },
                    onWarn = { shortfalls ->
                        warnShortfalls = shortfalls
                        pendingAdjustRetry = {
                            vm.adjustStock(
                                branchId = branchId,
                                actor = actor,
                                product = product,
                                refType = refType,
                                qtyDelta = delta,
                                note = note,
                                variantId = variantId,
                                variantName = variantName,
                                negativeStockPolicy = negativeStockPolicy,
                                confirmNegativeStock = true,
                                onBlocked = { blockedShortfalls = it }
                            ) {
                                adjustingProduct = null
                            }
                        }
                    }
                ) {
                    adjustingProduct = null
                }
            },
            onDismiss = { adjustingProduct = null }
        )
    }

    if (blockedShortfalls.isNotEmpty()) {
        NegativeStockBlockedDialog(
            shortfalls = blockedShortfalls,
            onDismiss = { blockedShortfalls = emptyList() }
        )
    }

    if (warnShortfalls.isNotEmpty()) {
        NegativeStockConfirmDialog(
            shortfalls = warnShortfalls,
            onProceedAnyway = {
                val retry = pendingAdjustRetry
                warnShortfalls = emptyList()
                pendingAdjustRetry = null
                retry?.invoke()
            },
            onGoBack = {
                warnShortfalls = emptyList()
                pendingAdjustRetry = null
            }
        )
    }

    labelProduct?.let { product ->
        BarcodeLabelDialog(
            productName = product.name,
            sku = product.sku,
            barcode = product.barcode,
            priceLabel = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, product.sellingPrice),
            onDismiss = { labelProduct = null }
        )
    }

    if (showSearchScanner) {
        BarcodeScannerDialog(
            title = "Find Product by Barcode",
            onResult = { code ->
                searchQuery = code
                showSearchScanner = false
            },
            onDismiss = { showSearchScanner = false }
        )
    }

    archiveTarget?.let { product ->
        AlertDialog(
            onDismissRequest = { archiveTarget = null },
            title = { Text("Archive Product?") },
            text = {
                Text("'${product.name}' (${product.sku}) will be hidden from active catalogs while keeping its stock movement history intact.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.archiveProduct(branchId, actor, product)
                        archiveTarget = null
                    }
                ) { Text("Archive") }
            },
            dismissButton = {
                TextButton(onClick = { archiveTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showRestockSheet) {
        SupplierRestockSheet(
            shopName = org.businessName,
            products = products,
            suppliers = suppliers,
            currencySymbol = currencySymbol,
            defaultCountryCode = defaultCountryCode,
            initialSupplierId = restockSupplierId,
            onSaveDraftPo = { sup, lines, notes ->
                vm.createPurchaseOrder(branchId, branchCode, actor, sup, lines, notes)
            },
            onShowMessage = onShowMessage,
            onDismiss = {
                showRestockSheet = false
                restockSupplierId = null
            }
        )
    }

    if (activityRepo != null) {
        timelinePo?.let { po ->
            RecordTimelineSheet(
                title = "PO Notes · ${po.poNumber}",
                subtitle = po.supplierName,
                entityType = RecordActivityEntity.ENTITY_PURCHASE_ORDER,
                entityId = po.id,
                storeContext = StoreContext.from(org.id, branch, actor),
                activityRepo = activityRepo,
                scope = scope,
                onDismiss = { timelinePo = null },
                onShowMessage = onShowMessage
            )
        }
    }
}

