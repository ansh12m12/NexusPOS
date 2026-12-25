package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.data.ProductInput
import com.example.core.database.ProductEntity
import com.example.core.database.SupplierEntity
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.ProductFormDraft
import com.example.core.hardware.BarcodeScannerDialog
import com.example.ui.components.DraftRecoveredBanner
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormInfoPill
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val commonUnits = listOf("PCS", "KG", "G", "L", "ML", "BOX", "PACK", "DOZ", "MTR")
private val commonTaxRates = listOf(0.0, 5.0, 12.0, 18.0, 28.0)

@Composable
fun ProductEditorDialog(
    existing: ProductEntity?,
    suppliers: List<SupplierEntity>,
    pharmacyMode: Boolean,
    canEditCost: Boolean,
    onSave: (ProductInput) -> Unit,
    onDismiss: () -> Unit,
    existingProducts: List<ProductEntity> = emptyList(),
    orgId: String = "",
    currencySymbol: String = "₹"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { AppPreferences(context.applicationContext) }
    val draftEnabled = existing == null && orgId.isNotBlank()

    val initialExpiryDays = remember(existing) {
        existing?.expiryDateMs?.takeIf { it > 0 }?.let {
            ((it - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L).toString()
        }.orEmpty()
    }

    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var sku by remember { mutableStateOf(existing?.sku.orEmpty()) }
    var barcode by remember { mutableStateOf(existing?.barcode.orEmpty()) }
    var imageUri by remember { mutableStateOf(existing?.imageUri.orEmpty()) }
    var category by remember { mutableStateOf(existing?.categoryName ?: "General") }
    var brand by remember { mutableStateOf(existing?.brandName.orEmpty()) }
    var supplierId by remember { mutableStateOf(existing?.supplierId.orEmpty()) }
    var purchasePrice by remember { mutableStateOf(existing?.purchasePrice?.toString() ?: "") }
    var sellingPrice by remember { mutableStateOf(existing?.sellingPrice?.toString() ?: "") }
    var mrp by remember { mutableStateOf(existing?.mrp?.toString() ?: "") }
    var wholesalePrice by remember { mutableStateOf(existing?.wholesalePrice?.toString() ?: "") }
    var taxRate by remember { mutableStateOf(existing?.taxRatePercent ?: 0.0) }
    var hsn by remember { mutableStateOf(existing?.hsnCode.orEmpty()) }
    var unit by remember { mutableStateOf(existing?.unit ?: "PCS") }
    var minStock by remember { mutableStateOf(existing?.minStock?.toString() ?: "5") }
    var openingStock by remember { mutableStateOf(existing?.stockQty?.toString() ?: "0") }
    var batchNumber by remember { mutableStateOf(existing?.batchNumber.orEmpty()) }
    var expiryDaysInput by remember { mutableStateOf(initialExpiryDays) }
    var variantSummary by remember { mutableStateOf(existing?.variantSummary.orEmpty()) }

    var error by remember { mutableStateOf<String?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var draftLoaded by remember { mutableStateOf(!draftEnabled) }
    var draftRecovered by remember { mutableStateOf(false) }

    val initialSnapshot = remember(existing) {
        ProductFormDraft(
            name = existing?.name.orEmpty(),
            sku = existing?.sku.orEmpty(),
            barcode = existing?.barcode.orEmpty(),
            imageUri = existing?.imageUri.orEmpty(),
            category = existing?.categoryName ?: "General",
            brand = existing?.brandName.orEmpty(),
            supplierId = existing?.supplierId.orEmpty(),
            purchasePrice = existing?.purchasePrice?.toString() ?: "",
            sellingPrice = existing?.sellingPrice?.toString() ?: "",
            mrp = existing?.mrp?.toString() ?: "",
            wholesalePrice = existing?.wholesalePrice?.toString() ?: "",
            taxRate = existing?.taxRatePercent ?: 0.0,
            hsn = existing?.hsnCode.orEmpty(),
            unit = existing?.unit ?: "PCS",
            minStock = existing?.minStock?.toString() ?: "5",
            openingStock = existing?.stockQty?.toString() ?: "0",
            batchNumber = existing?.batchNumber.orEmpty(),
            expiryDaysInput = initialExpiryDays,
            variantSummary = existing?.variantSummary.orEmpty()
        )
    }

    val currentDraft = ProductFormDraft(
        name = name,
        sku = sku,
        barcode = barcode,
        imageUri = imageUri,
        category = category,
        brand = brand,
        supplierId = supplierId,
        purchasePrice = purchasePrice,
        sellingPrice = sellingPrice,
        mrp = mrp,
        wholesalePrice = wholesalePrice,
        taxRate = taxRate,
        hsn = hsn,
        unit = unit,
        minStock = minStock,
        openingStock = openingStock,
        batchNumber = batchNumber,
        expiryDaysInput = expiryDaysInput,
        variantSummary = variantSummary
    )

    val isDirty = currentDraft != initialSnapshot

    fun resetToBlank() {
        name = ""; sku = ""; barcode = ""; imageUri = ""
        category = "General"; brand = ""; supplierId = ""
        purchasePrice = ""; sellingPrice = ""; mrp = ""; wholesalePrice = ""
        taxRate = 0.0; hsn = ""; unit = "PCS"; minStock = "5"; openingStock = "0"
        batchNumber = ""; expiryDaysInput = ""; variantSummary = ""
        error = null
        draftRecovered = false
        if (draftEnabled) {
            scope.launch { prefs.clearProductDraft(orgId) }
        }
    }

    LaunchedEffect(draftEnabled, orgId) {
        if (!draftEnabled) return@LaunchedEffect
        val saved = prefs.loadProductDraft(orgId)
        if (saved != null && saved.hasContent()) {
            name = saved.name
            sku = saved.sku
            barcode = saved.barcode
            imageUri = saved.imageUri
            category = saved.category.ifBlank { "General" }
            brand = saved.brand
            supplierId = saved.supplierId
            purchasePrice = saved.purchasePrice
            sellingPrice = saved.sellingPrice
            mrp = saved.mrp
            wholesalePrice = saved.wholesalePrice
            taxRate = saved.taxRate
            hsn = saved.hsn
            unit = saved.unit.ifBlank { "PCS" }
            minStock = saved.minStock.ifBlank { "5" }
            openingStock = saved.openingStock.ifBlank { "0" }
            batchNumber = saved.batchNumber
            expiryDaysInput = saved.expiryDaysInput
            variantSummary = saved.variantSummary
            draftRecovered = true
        }
        draftLoaded = true
    }

    LaunchedEffect(currentDraft, draftLoaded, draftEnabled) {
        if (!draftEnabled || !draftLoaded) return@LaunchedEffect
        delay(500L)
        if (currentDraft.hasContent()) {
            prefs.saveProductDraft(orgId, currentDraft)
        } else {
            prefs.clearProductDraft(orgId)
        }
    }

    val cleanSku = sku.trim()
    val duplicateSku = remember(cleanSku, existingProducts, existing?.id) {
        if (cleanSku.length < 2) null
        else existingProducts.firstOrNull {
            it.id != existing?.id && it.sku.equals(cleanSku, ignoreCase = true)
        }
    }

    val cleanBarcode = barcode.trim()
    val duplicateBarcode = remember(cleanBarcode, existingProducts, existing?.id) {
        if (cleanBarcode.isBlank()) null
        else existingProducts.firstOrNull {
            it.id != existing?.id && it.status == "ACTIVE" && it.barcode.equals(cleanBarcode, ignoreCase = true)
        }
    }

    val buyParsed = purchasePrice.toDoubleOrNull() ?: existing?.purchasePrice ?: 0.0
    val sellParsed = sellingPrice.toDoubleOrNull()
    val marginAmount = if (sellParsed != null) sellParsed - buyParsed else null
    val marginPercent = if (sellParsed != null && sellParsed > 0.0 && buyParsed > 0.0) {
        ((sellParsed - buyParsed) / sellParsed) * 100.0
    } else null

    val expiryPreview = remember(expiryDaysInput) {
        val days = expiryDaysInput.toLongOrNull() ?: return@remember null
        if (days <= 0L) return@remember null
        val target = System.currentTimeMillis() + days * 86_400_000L
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(target))
    }

    // Zero-permission Android Photo Picker per Google Play Policy
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) imageUri = uri.toString()
    }

    fun attemptBack() {
        if (isDirty) showDiscardConfirm = true else onDismiss()
    }

    fun attemptSave() {
        val sell = sellingPrice.toDoubleOrNull()
        val buy = purchasePrice.toDoubleOrNull() ?: existing?.purchasePrice ?: 0.0
        val expDays = expiryDaysInput.toLongOrNull()
        when {
            name.trim().length < 2 -> error = "Enter product name (at least 2 characters)."
            cleanSku.length < 2 -> error = "Enter a unique SKU code."
            duplicateSku != null -> error = "SKU '${cleanSku.uppercase()}' is already used by '${duplicateSku.name}'."
            duplicateBarcode != null -> error = "Barcode '$cleanBarcode' is already assigned to '${duplicateBarcode.name}'."
            sell == null || sell < 0 -> error = "Enter a valid selling price."
            buy < 0 -> error = "Cost price cannot be negative."
            pharmacyMode && batchNumber.isBlank() -> error = "Pharmacy mode requires a batch number."
            pharmacyMode && (expDays == null || expDays <= 0) -> error = "Pharmacy mode requires expiry days."
            else -> {
                val expMs = if (expDays != null && expDays > 0) {
                    System.currentTimeMillis() + expDays * 86_400_000L
                } else 0L
                if (draftEnabled) {
                    scope.launch { prefs.clearProductDraft(orgId) }
                }
                onSave(
                    ProductInput(
                        existingId = existing?.id,
                        name = name,
                        sku = cleanSku,
                        barcode = cleanBarcode,
                        imageUri = imageUri,
                        categoryName = category,
                        brandName = brand,
                        supplierId = supplierId,
                        description = "",
                        purchasePrice = buy,
                        sellingPrice = sell,
                        wholesalePrice = wholesalePrice.toDoubleOrNull() ?: 0.0,
                        mrp = mrp.toDoubleOrNull() ?: sell,
                        taxRatePercent = taxRate,
                        hsnCode = hsn,
                        unit = unit,
                        minStock = minStock.toDoubleOrNull() ?: 5.0,
                        maxStock = 500.0,
                        openingStock = openingStock.toDoubleOrNull() ?: 0.0,
                        batchNumber = batchNumber,
                        expiryDateMs = expMs,
                        serialNumber = "",
                        variantSummary = variantSummary
                    )
                )
            }
        }
    }

    FullPageFormScaffold(
        title = if (existing == null) "Add Product" else "Edit Product",
        subtitle = if (existing == null) {
            if (draftEnabled) "Auto-saves draft as you type" else "Create a new catalog item"
        } else {
            "SKU: ${existing.sku} · Stock: ${existing.stockQty} ${existing.unit}"
        },
        onBackClick = ::attemptBack,
        topBarTestTag = "product_form_back_button",
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null) {
                    DuplicateWarningBadge(message = error!!, isError = true)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (sellParsed != null) {
                                "$currencySymbol${String.format(Locale.getDefault(), "%.2f", sellParsed)} / $unit"
                            } else "No price set",
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val subLabel = when {
                            canEditCost && marginPercent != null && marginAmount != null ->
                                "Margin ${String.format(Locale.getDefault(), "%.1f", marginPercent)}% ($currencySymbol${String.format(Locale.getDefault(), "%.2f", marginAmount)})"
                            taxRate > 0.0 -> "Tax ${taxRate.toInt()}% · ${category.ifBlank { "General" }}"
                            else -> category.ifBlank { "General" }
                        }
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (marginPercent != null && marginPercent < 0.0) {
                                MaterialTheme.colorScheme.error
                            } else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    NexusPrimaryButton(
                        text = if (existing == null) "Save Product" else "Update",
                        fullWidth = false,
                        height = 50.dp,
                        onClick = ::attemptSave,
                        modifier = Modifier.testTag("save_product_button")
                    )
                }
            }
        }
    ) {
        DraftRecoveredBanner(
            visible = draftRecovered,
            message = "Recovered your unsaved product draft.",
            onStartFresh = ::resetToBlank
        )

        // Section 1: Identity & Photo
        FormSectionCard(
            icon = Icons.Rounded.QrCode2,
            title = "Identity & Photo",
            subtitle = "Name, SKU, barcode, and optional product image"
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("product_photo_picker")
                ) {
                    if (imageUri.isNotBlank()) {
                        AsyncImage(
                            model = Uri.parse(imageUri),
                            contentDescription = "Product image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Pick product image",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Product Photo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    Text(
                        "Tap to pick from gallery using the system Photo Picker (no storage permission needed).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (imageUri.isNotBlank()) {
                    IconButton(onClick = { imageUri = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove product photo")
                    }
                }
            }

            NexusTextField(
                value = name,
                onValueChange = { name = it; error = null },
                label = "Product Name *",
                infoText = "Clear item title displayed in POS search, invoices, KOT kitchen tickets, and stock reports.",
                infoExample = "Basmati Rice 5kg",
                inputTestTag = "product_name_input",
                modifier = Modifier.fillMaxWidth()
            )

            NexusTextField(
                value = sku,
                onValueChange = { sku = it.uppercase().take(24); error = null },
                label = "SKU *",
                infoText = "Unique Stock Keeping Unit code used internally to identify this product without duplicates.",
                infoExample = "RICE-BAS-5KG",
                isError = duplicateSku != null,
                inputTestTag = "product_sku_input",
                modifier = Modifier.fillMaxWidth()
            )
            if (duplicateSku != null) {
                DuplicateWarningBadge(
                    message = "SKU already used by '${duplicateSku.name}' (${duplicateSku.status.lowercase()})."
                )
            }

            NexusTextField(
                value = barcode,
                onValueChange = { barcode = it.take(32); error = null },
                label = "Barcode",
                infoText = "Manufacturer EAN/UPC/Code128 barcode for fast camera scanning at billing. Tap the scan icon to capture.",
                infoExample = "8901234567890",
                isError = duplicateBarcode != null,
                trailingAction = {
                    IconButton(onClick = { showScanner = true }) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan barcode")
                    }
                },
                inputTestTag = "product_barcode_input",
                modifier = Modifier.fillMaxWidth()
            )
            if (duplicateBarcode != null) {
                DuplicateWarningBadge(
                    message = "Barcode already assigned to '${duplicateBarcode.name}'."
                )
            }
        }

        // Section 2: Classification & Supplier
        FormSectionCard(
            icon = Icons.Rounded.Category,
            title = "Classification & Supplier",
            subtitle = "Grouping for fast POS filtering and reorders",
            accentContainer = MaterialTheme.colorScheme.secondaryContainer,
            accentContent = MaterialTheme.colorScheme.onSecondaryContainer
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = "Category",
                    infoText = "Group name used to filter products in POS billing, restaurant menu chips, and inventory reports.",
                    infoExample = "Grains & Staples",
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = "Brand",
                    infoText = "Manufacturer or brand label for faster search and supplier grouping.",
                    infoExample = "India Gate",
                    modifier = Modifier.weight(1f)
                )
            }
            if (suppliers.isNotEmpty()) {
                Text("Primary Supplier", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suppliers.forEach { sup ->
                        FilterChip(
                            selected = supplierId == sup.id,
                            onClick = { supplierId = if (supplierId == sup.id) "" else sup.id },
                            label = { Text(sup.name) }
                        )
                    }
                }
            }
        }

        // Section 3: Pricing & Tax
        FormSectionCard(
            icon = Icons.Rounded.AttachMoney,
            title = "Pricing & Tax",
            subtitle = "Retail, wholesale, MRP, and GST configuration",
            headerTrailing = if (canEditCost && marginPercent != null) {
                {
                    FormInfoPill(
                        label = "Margin",
                        value = "${String.format(Locale.getDefault(), "%.1f", marginPercent)}%",
                        containerColor = if (marginPercent < 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (marginPercent < 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            } else null
        ) {
            if (canEditCost) {
                NexusTextField(
                    value = purchasePrice,
                    onValueChange = { purchasePrice = it; error = null },
                    label = "Cost Price ($currencySymbol)",
                    infoText = "Your buying cost per unit. Hidden from Cashiers and used to calculate gross profit and stock valuation.",
                    infoExample = "380.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            NexusTextField(
                value = sellingPrice,
                onValueChange = { sellingPrice = it; error = null },
                label = "Selling Price * ($currencySymbol)",
                infoText = "Regular retail price charged per unit at the POS counter before bill-level discounts.",
                infoExample = "449.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                inputTestTag = "product_selling_price_input",
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = mrp,
                    onValueChange = { mrp = it },
                    label = "MRP ($currencySymbol)",
                    infoText = "Maximum Retail Price printed on the pack. Helps show customer savings vs. your selling price.",
                    infoExample = "499.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = wholesalePrice,
                    onValueChange = { wholesalePrice = it },
                    label = "Wholesale ($currencySymbol)",
                    infoText = "Bulk or trade selling price for wholesale customers or large quantity orders.",
                    infoExample = "415.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            if (canEditCost && marginAmount != null && sellParsed != null && sellParsed > 0) {
                val isLoss = marginAmount < 0.0
                Text(
                    text = if (isLoss) {
                        "Warning: Selling below cost by $currencySymbol${String.format(Locale.getDefault(), "%.2f", -marginAmount)} per unit."
                    } else {
                        "Gross profit: $currencySymbol${String.format(Locale.getDefault(), "%.2f", marginAmount)} per $unit before tax/discounts."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isLoss) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Text("Tax Rate (%)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                commonTaxRates.forEach { rate ->
                    FilterChip(
                        selected = taxRate == rate,
                        onClick = { taxRate = rate },
                        label = { Text("${rate.toInt()}%") }
                    )
                }
            }

            NexusTextField(
                value = hsn,
                onValueChange = { hsn = it.uppercase().take(16) },
                label = "HSN / SAC Code",
                infoText = "Official HSN (goods) or SAC (services) tax classification code printed on GST invoices.",
                infoExample = "1006",
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Section 4: Inventory & Alerts
        FormSectionCard(
            icon = Icons.Rounded.Inventory2,
            title = "Inventory & Alerts",
            subtitle = "Unit of measure, reorder alert level, and opening stock",
            accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
            accentContent = MaterialTheme.colorScheme.onTertiaryContainer
        ) {
            Text("Unit of Measure", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                commonUnits.forEach { u ->
                    FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = minStock,
                    onValueChange = { minStock = it },
                    label = "Min Alert Qty",
                    infoText = "Low-stock alert threshold. When stock drops to or below this number, NexusPOS flags it for reorder.",
                    infoExample = "5",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                if (existing == null) {
                    NexusTextField(
                        value = openingStock,
                        onValueChange = { openingStock = it },
                        label = "Opening Stock",
                        infoText = "Starting physical quantity currently on your shelf. Recorded as an initial stock movement.",
                        infoExample = "25",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Section 5: Batch, Expiry & Variants
        FormSectionCard(
            icon = Icons.Rounded.EventNote,
            title = "Batch, Expiry & Variants",
            subtitle = if (pharmacyMode) "Required for Pharmacy Mode compliance" else "Optional tracking for lot, expiry, and sizes"
        ) {
            NexusTextField(
                value = batchNumber,
                onValueChange = { batchNumber = it.uppercase(); error = null },
                label = if (pharmacyMode) "Batch No *" else "Batch No",
                infoText = "Manufacturer lot or batch code for traceability. Required when Pharmacy Mode is enabled.",
                infoExample = "B2409A",
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = expiryDaysInput,
                onValueChange = { if (it.all(Char::isDigit)) { expiryDaysInput = it.take(4); error = null } },
                label = if (pharmacyMode) "Expiry (days) *" else "Expiry (days)",
                infoText = "Days remaining until expiry from today. Triggers expiry warnings and blocks expired sales in Pharmacy Mode.",
                infoExample = "180",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            if (expiryPreview != null) {
                Text(
                    text = "Estimated expiry date: $expiryPreview",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            NexusTextField(
                value = variantSummary,
                onValueChange = { variantSummary = it },
                label = "Variants",
                infoText = "Optional size, color, flavor, or portion details displayed under the product name.",
                infoExample = "Size M/L, Red/Blue",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDiscardConfirm) {
        UnsavedChangesDialog(
            onKeepEditing = { showDiscardConfirm = false },
            onDiscard = {
                showDiscardConfirm = false
                if (draftEnabled) {
                    scope.launch { prefs.clearProductDraft(orgId) }
                }
                onDismiss()
            }
        )
    }

    if (showScanner) {
        BarcodeScannerDialog(
            title = "Scan Product Barcode",
            onResult = { code ->
                barcode = code
                showScanner = false
            },
            onDismiss = { showScanner = false }
        )
    }
}

@Composable
fun StockAdjustDialog(
    product: ProductEntity,
    onAdjust: (refType: String, delta: Double, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val types = listOf(
        "ADJUSTMENT_IN" to "Stock In (+)",
        "ADJUSTMENT_OUT" to "Stock Out (-)",
        "DAMAGE" to "Damaged (-)",
        "EXPIRED" to "Expired (-)"
    )
    var selectedType by remember { mutableStateOf("ADJUSTMENT_IN") }
    var qtyText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Stock · ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Current balance: ${product.stockQty} ${product.unit}", style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    types.forEach { (code, label) ->
                        FilterChip(
                            selected = selectedType == code,
                            onClick = { selectedType = code },
                            label = { Text(label) }
                        )
                    }
                }
                NexusTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; error = null },
                    label = "Quantity (${product.unit})",
                    infoText = "Positive number of units to add or remove from stock balance. Sign is set by the movement chip above.",
                    infoExample = "10",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Reason / Audit Note",
                    infoText = "Short explanation stored permanently in the stock movement ledger for inventory audits.",
                    infoExample = "Physical count reconciliation",
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toDoubleOrNull()
                    if (qty == null || qty <= 0.0) {
                        error = "Enter a positive quantity."
                    } else {
                        val signed = if (selectedType == "ADJUSTMENT_IN") qty else -qty
                        onAdjust(selectedType, signed, note)
                    }
                }
            ) { Text("Record Movement") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
