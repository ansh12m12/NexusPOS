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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.core.data.ProductUomDraft
import com.example.core.data.ProductVariantDraft
import com.example.core.data.WeightUnitHelper
import com.example.core.database.ProductEntity
import com.example.core.database.ProductUomConversionEntity
import com.example.core.database.ProductVariantEntity
import com.example.core.database.SupplierEntity
import com.example.core.domain.ProductTagHelper
import com.example.core.domain.UomConversionHelper
import com.example.core.domain.UomOption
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
import com.example.core.util.NexusFormatters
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
    currencySymbol: String = "₹",
    existingVariants: List<ProductVariantEntity> = emptyList(),
    existingUoms: List<ProductUomConversionEntity> = emptyList()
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
    var tagsCsv by remember { mutableStateOf(existing?.tags.orEmpty()) }
    var customTagInput by remember { mutableStateOf("") }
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
    var sellByWeight by remember {
        mutableStateOf(
            existing?.let { WeightUnitHelper.isWeightedProduct(it.unit, it.sellByWeight) } ?: false
        )
    }

    data class EditableVariantRow(
        val key: String,
        val id: String? = null,
        val name: String = "",
        val sku: String = "",
        val barcode: String = "",
        val purchasePrice: String = "",
        val sellingPrice: String = "",
        val stockQty: String = "0",
        val minStock: String = "0",
        val unit: String = ""
    )

    val variantRows = remember(existing?.id, existingVariants) {
        mutableStateListOf<EditableVariantRow>().apply {
            existingVariants.forEachIndexed { i, v ->
                add(
                    EditableVariantRow(
                        key = v.id,
                        id = v.id,
                        name = v.variantName,
                        sku = v.sku,
                        barcode = v.barcode,
                        purchasePrice = WeightUnitHelper.formatQty(v.purchasePrice),
                        sellingPrice = WeightUnitHelper.formatQty(v.sellingPrice),
                        stockQty = WeightUnitHelper.formatQty(v.stockQty),
                        minStock = WeightUnitHelper.formatQty(v.minStock),
                        unit = v.unit
                    )
                )
            }
        }
    }

    data class EditableUomRow(
        val key: String,
        val id: String? = null,
        val uom: String = "",
        val factor: String = "",
        val sellingPrice: String = "",
        val purchasePrice: String = "",
        val barcode: String = ""
    )

    val uomRows = remember(existing?.id, existingUoms) {
        mutableStateListOf<EditableUomRow>().apply {
            existingUoms.forEach { u ->
                add(
                    EditableUomRow(
                        key = u.id,
                        id = u.id,
                        uom = u.uom,
                        factor = WeightUnitHelper.formatQty(u.conversionFactor),
                        sellingPrice = if (u.defaultSellingPrice > 0.0) WeightUnitHelper.formatQty(u.defaultSellingPrice) else "",
                        purchasePrice = if (u.defaultPurchasePrice > 0.0) WeightUnitHelper.formatQty(u.defaultPurchasePrice) else "",
                        barcode = u.barcode
                    )
                )
            }
        }
    }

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
        NexusFormatters.formatDateFull(target)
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
                val variantDrafts = variantRows
                    .filter { it.name.trim().isNotEmpty() }
                    .map { row ->
                        ProductVariantDraft(
                            id = row.id,
                            variantName = row.name.trim(),
                            sku = row.sku.trim(),
                            barcode = row.barcode.trim(),
                            purchasePrice = row.purchasePrice.toDoubleOrNull() ?: buy,
                            sellingPrice = row.sellingPrice.toDoubleOrNull() ?: sell,
                            mrp = maxOf(row.sellingPrice.toDoubleOrNull() ?: sell, mrp.toDoubleOrNull() ?: sell),
                            stockQty = row.stockQty.toDoubleOrNull() ?: 0.0,
                            minStock = row.minStock.toDoubleOrNull() ?: 0.0,
                            unit = row.unit.trim().ifBlank { unit }
                        )
                    }
                val uomDrafts = mutableListOf<ProductUomDraft>()
                for (row in uomRows) {
                    val cleanUom = row.uom.trim().uppercase()
                    if (cleanUom.isEmpty()) continue
                    val factorVal = row.factor.toDoubleOrNull() ?: 0.0
                    val uomErr = UomConversionHelper.validateConversionFactor(cleanUom, factorVal, unit)
                    if (uomErr != null) {
                        error = uomErr
                        return
                    }
                    uomDrafts.add(
                        ProductUomDraft(
                            id = row.id,
                            uom = cleanUom,
                            conversionFactor = factorVal,
                            defaultSellingPrice = row.sellingPrice.toDoubleOrNull() ?: 0.0,
                            defaultPurchasePrice = row.purchasePrice.toDoubleOrNull() ?: 0.0,
                            barcode = row.barcode.trim()
                        )
                    )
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
                        variantSummary = variantSummary,
                        sellByWeight = sellByWeight || WeightUnitHelper.isWeightOrVolumeUnit(unit),
                        variants = variantDrafts,
                        uoms = uomDrafts,
                        tags = tagsCsv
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
                                "${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, sellParsed)} / $unit"
                            } else "No price set",
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val subLabel = when {
                            canEditCost && marginPercent != null && marginAmount != null ->
                                "Margin ${com.example.core.util.NexusFormatters.formatDecimal1(marginPercent)}% (${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, marginAmount)})"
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
            Text("Product Tags", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val activeTags = remember(tagsCsv) { ProductTagHelper.parse(tagsCsv) }
            val displayedTagChoices = remember(activeTags) {
                (ProductTagHelper.PRESET_TAGS + activeTags).distinctBy { it.lowercase() }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                displayedTagChoices.forEach { tag ->
                    val isSelected = activeTags.any { it.equals(tag, ignoreCase = true) }
                    FilterChip(
                        selected = isSelected,
                        onClick = { tagsCsv = ProductTagHelper.toggleTag(tagsCsv, tag) },
                        label = { Text(tag) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("product_tag_chip_${tag.lowercase().replace(" ", "_")}")
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexusTextField(
                    value = customTagInput,
                    onValueChange = { customTagInput = it.take(24) },
                    label = "Add Custom Tag",
                    infoText = "Tags let you group items across categories for fast filtering and Pricing Rules.",
                    infoExample = "Festive Offer",
                    inputTestTag = "product_custom_tag_input",
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        val trimmed = customTagInput.trim()
                        if (trimmed.isNotEmpty()) {
                            tagsCsv = ProductTagHelper.toggleTag(tagsCsv, trimmed)
                            customTagInput = ""
                        }
                    },
                    enabled = customTagInput.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("product_custom_tag_add_button")
                ) {
                    Text("Add")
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
                        value = "${com.example.core.util.NexusFormatters.formatDecimal1(marginPercent)}%",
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
                        "Warning: Selling below cost by ${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, -marginAmount)} per unit."
                    } else {
                        "Gross profit: ${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, marginAmount)} per $unit before tax/discounts."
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
                    FilterChip(
                        selected = unit == u,
                        onClick = {
                            unit = u
                            if (WeightUnitHelper.isWeightOrVolumeUnit(u)) {
                                sellByWeight = true
                            }
                        },
                        label = { Text(u) },
                        modifier = Modifier.testTag("unit_chip_${u.lowercase()}")
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.Scale,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Sell & Stock by Weight / Decimal",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Enables 100g, 250g, 500g, 1kg quick chips and price-to-weight entry at POS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = sellByWeight,
                        onCheckedChange = { sellByWeight = it },
                        modifier = Modifier.testTag("product_sell_by_weight_switch")
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = minStock,
                    onValueChange = { minStock = it },
                    label = "Min Alert Qty ($unit)",
                    infoText = "Low-stock alert threshold. When stock drops to or below this number, NexusPOS flags it for reorder.",
                    infoExample = if (sellByWeight) "2.5" else "5",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                if (existing == null && variantRows.isEmpty()) {
                    NexusTextField(
                        value = openingStock,
                        onValueChange = { openingStock = it },
                        label = "Opening Stock ($unit)",
                        infoText = "Starting physical quantity currently on your shelf. Supports decimal weights like 12.5 kg.",
                        infoExample = if (sellByWeight) "12.5" else "25",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Section 4b: Multi-Unit (UOM) Conversions
        FormSectionCard(
            icon = Icons.Rounded.Scale,
            title = "Units & Conversions (UOM)",
            subtitle = "Sell or purchase in alternate packs — stock always updates in $unit"
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf("PACK" to "6", "DOZEN" to "12", "BOX" to "12", "CASE" to "24")
                presets.forEach { (uName, mult) ->
                    FilterChip(
                        selected = false,
                        enabled = !uName.equals(unit, ignoreCase = true),
                        onClick = {
                            if (uomRows.none { it.uom.equals(uName, ignoreCase = true) }) {
                                uomRows.add(
                                    EditableUomRow(
                                        key = "uom_preset_${System.nanoTime()}",
                                        uom = uName,
                                        factor = mult
                                    )
                                )
                            }
                        },
                        label = { Text("$uName = $mult $unit") }
                    )
                }
            }
            uomRows.forEachIndexed { idx, row ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            NexusTextField(
                                value = row.uom,
                                onValueChange = { uomRows[idx] = row.copy(uom = it.uppercase().take(12)); error = null },
                                label = "Unit *",
                                infoText = "Alternate unit name (e.g. BOX, PACK, CASE).",
                                infoExample = "BOX",
                                inputTestTag = "uom_name_input_$idx",
                                modifier = Modifier.weight(1f)
                            )
                            NexusTextField(
                                value = row.factor,
                                onValueChange = { uomRows[idx] = row.copy(factor = it); error = null },
                                label = "× $unit *",
                                infoText = "How many base $unit equal 1 ${row.uom.ifBlank { "unit" }}.",
                                infoExample = "12",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                inputTestTag = "uom_factor_input_$idx",
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { uomRows.removeAt(idx) },
                                modifier = Modifier.testTag("remove_uom_button_$idx")
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove unit conversion",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            NexusTextField(
                                value = row.sellingPrice,
                                onValueChange = { uomRows[idx] = row.copy(sellingPrice = it) },
                                label = "Price ($currencySymbol, opt.)",
                                infoText = "Leave blank to auto-calculate base price × factor.",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            NexusTextField(
                                value = row.barcode,
                                onValueChange = { uomRows[idx] = row.copy(barcode = it.take(32)) },
                                label = "Pack Barcode",
                                infoText = "Scan this barcode at POS to instantly add 1 ${row.uom.ifBlank { "pack" }}.",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        val factorPreview = row.factor.toDoubleOrNull() ?: 0.0
                        if (row.uom.isNotBlank() && factorPreview > 0.0) {
                            val autoPrice = sellParsed?.let {
                                UomConversionHelper.effectivePrice(it, factorPreview, row.sellingPrice.toDoubleOrNull() ?: 0.0)
                            }
                            Text(
                                text = "1 ${row.uom} = ${WeightUnitHelper.formatQty(factorPreview)} $unit" +
                                    (if (autoPrice != null) " · ${com.example.core.util.NexusFormatters.formatMoney(currencySymbol, autoPrice)}/${row.uom}" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    uomRows.add(EditableUomRow(key = "uom_new_${System.nanoTime()}"))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_uom_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Alternate Unit")
            }
        }

        // Section 5: Product Variants (Size / Pack / Color)
        FormSectionCard(
            icon = Icons.Rounded.Style,
            title = "Product Variants",
            subtitle = "Optional sizes, packs, or colors — each with its own price, SKU, and stock"
        ) {
            Text(
                "Quick presets",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val applyPreset = { labels: List<String> ->
                    labels.forEachIndexed { idx, lbl ->
                        if (variantRows.none { it.name.equals(lbl, ignoreCase = true) }) {
                            variantRows.add(
                                EditableVariantRow(
                                    key = "preset_${System.nanoTime()}_$idx",
                                    name = lbl,
                                    sku = if (cleanSku.isNotBlank()) "$cleanSku-${lbl.uppercase().replace(" ", "")}" else "",
                                    purchasePrice = purchasePrice,
                                    sellingPrice = sellingPrice,
                                    stockQty = "0",
                                    unit = unit
                                )
                            )
                        }
                    }
                }
                FilterChip(
                    selected = false,
                    onClick = { applyPreset(listOf("250g", "500g", "1kg")) },
                    label = { Text("250g / 500g / 1kg") }
                )
                FilterChip(
                    selected = false,
                    onClick = { applyPreset(listOf("S", "M", "L", "XL")) },
                    label = { Text("S / M / L / XL") }
                )
                FilterChip(
                    selected = false,
                    onClick = { applyPreset(listOf("Single", "Pack of 6")) },
                    label = { Text("Single / Pack") }
                )
            }

            variantRows.forEachIndexed { index, row ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            NexusTextField(
                                value = row.name,
                                onValueChange = { variantRows[index] = row.copy(name = it) },
                                label = "Variant Name *",
                                infoText = "E.g. 500g Pack, Red / Large, Bottle 1L.",
                                infoExample = "500g Pack",
                                inputTestTag = "variant_name_input_$index",
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { variantRows.removeAt(index) },
                                modifier = Modifier.testTag("remove_variant_button_$index")
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove variant",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            NexusTextField(
                                value = row.sellingPrice,
                                onValueChange = { variantRows[index] = row.copy(sellingPrice = it) },
                                label = "Price ($currencySymbol)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                inputTestTag = "variant_price_input_$index",
                                modifier = Modifier.weight(1f)
                            )
                            NexusTextField(
                                value = row.stockQty,
                                onValueChange = { variantRows[index] = row.copy(stockQty = it) },
                                label = "Stock (${row.unit.ifBlank { unit }})",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                inputTestTag = "variant_stock_input_$index",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (canEditCost) {
                                NexusTextField(
                                    value = row.purchasePrice,
                                    onValueChange = { variantRows[index] = row.copy(purchasePrice = it) },
                                    label = "Cost ($currencySymbol)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            NexusTextField(
                                value = row.barcode,
                                onValueChange = { variantRows[index] = row.copy(barcode = it) },
                                label = "Barcode / SKU",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    variantRows.add(
                        EditableVariantRow(
                            key = "new_${System.nanoTime()}",
                            sku = if (cleanSku.isNotBlank()) "$cleanSku-V${variantRows.size + 1}" else "",
                            purchasePrice = purchasePrice,
                            sellingPrice = sellingPrice,
                            stockQty = "0",
                            unit = unit
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_variant_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Variant")
            }

            if (variantRows.isNotEmpty()) {
                val totalVarStock = variantRows.sumOf { it.stockQty.toDoubleOrNull() ?: 0.0 }
                Text(
                    text = "Parent stock auto-syncs to ${WeightUnitHelper.formatQtyWithUnit(totalVarStock, unit)} across ${variantRows.size} variant(s).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Section 6: Batch, Expiry & Notes
        FormSectionCard(
            icon = Icons.Rounded.EventNote,
            title = "Batch & Expiry",
            subtitle = if (pharmacyMode) "Required for Pharmacy Mode compliance" else "Optional tracking for lot and expiry dates"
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
            if (variantRows.isEmpty()) {
                NexusTextField(
                    value = variantSummary,
                    onValueChange = { variantSummary = it },
                    label = "Short Label / Pack Note",
                    infoText = "Optional short note displayed under the product name (e.g. Organic, Fresh Lot).",
                    infoExample = "Fresh Lot",
                    modifier = Modifier.fillMaxWidth()
                )
            }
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
    onDismiss: () -> Unit,
    variants: List<ProductVariantEntity> = emptyList(),
    onAdjustVariant: ((variantId: String, variantName: String, refType: String, delta: Double, note: String) -> Unit)? = null,
    uomOptions: List<UomOption> = emptyList()
) {
    val types = listOf(
        "ADJUSTMENT_IN" to "Stock In (+)",
        "ADJUSTMENT_OUT" to "Stock Out (-)",
        "DAMAGE" to "Damaged (-)",
        "EXPIRED" to "Expired (-)"
    )
    var selectedType by remember { mutableStateOf("ADJUSTMENT_IN") }
    var selectedVariant by remember(variants) { mutableStateOf(variants.firstOrNull()) }
    var selectedUom by remember(uomOptions) { mutableStateOf(uomOptions.firstOrNull()) }
    var qtyText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val baseUnit = selectedVariant?.unit?.ifBlank { product.unit } ?: product.unit
    val activeUnit = if (selectedVariant == null && selectedUom != null) selectedUom!!.uom else baseUnit
    val activeFactor = if (selectedVariant == null && selectedUom != null) selectedUom!!.conversionFactor else 1.0
    val currentBal = selectedVariant?.stockQty ?: product.stockQty
    val isWeighted = WeightUnitHelper.isWeightedProduct(baseUnit, product.sellByWeight)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Stock · ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (variants.isNotEmpty()) {
                    Text("Select Variant", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        variants.forEach { v ->
                            FilterChip(
                                selected = selectedVariant?.id == v.id,
                                onClick = { selectedVariant = v },
                                label = { Text("${v.variantName} (${WeightUnitHelper.formatQty(v.stockQty)})") }
                            )
                        }
                    }
                }
                Text(
                    text = if (currentBal < 0.0) {
                        "Current balance: ${WeightUnitHelper.formatQtyWithUnit(currentBal, activeUnit)} (oversold — reconcile)"
                    } else {
                        "Current balance: ${WeightUnitHelper.formatQtyWithUnit(currentBal, activeUnit)}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (currentBal < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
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
                if (isWeighted || currentBal < 0.0) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (currentBal < 0.0) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    selectedType = "ADJUSTMENT_IN"
                                    qtyText = WeightUnitHelper.formatQty(-currentBal)
                                    note = "Reconcile unrecorded POS stock"
                                },
                                label = { Text("Reset to 0 (+${WeightUnitHelper.formatQty(-currentBal)})") }
                            )
                        }
                        if (isWeighted) {
                            WeightUnitHelper.weightPresetsForUnit(activeUnit).forEach { preset ->
                                FilterChip(
                                    selected = false,
                                    onClick = { qtyText = WeightUnitHelper.formatQty(preset.qtyInProductUnit) },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                    }
                }
                if (selectedVariant == null && uomOptions.size > 1) {
                    Text("Unit of Entry", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uomOptions.forEach { opt ->
                            val isSelected = selectedUom?.uom.equals(opt.uom, true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedUom = opt },
                                label = { Text(WeightUnitHelper.shortUnitLabel(opt.uom).uppercase()) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
                NexusTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; error = null },
                    label = "Quantity ($activeUnit)",
                    infoText = "Positive quantity (supports decimals like 0.5 or 2.25) to add or remove from stock balance.",
                    infoExample = if (isWeighted) "2.5" else "10",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                val parsedQty = qtyText.toDoubleOrNull()
                if (parsedQty != null && parsedQty > 0.0 && kotlin.math.abs(activeFactor - 1.0) > 0.0001) {
                    Text(
                        text = UomConversionHelper.formatConversionHint(parsedQty, activeUnit, activeFactor, baseUnit),
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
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
                        val baseQty = UomConversionHelper.toStockQty(qty, activeFactor)
                        val signed = if (selectedType == "ADJUSTMENT_IN") baseQty else -baseQty
                        val uomSuffix = if (kotlin.math.abs(activeFactor - 1.0) > 0.0001) {
                            "${WeightUnitHelper.formatQty(qty)} $activeUnit (×${WeightUnitHelper.formatQty(activeFactor)} $baseUnit)"
                        } else ""
                        val finalNote = listOf(note.trim(), uomSuffix).filter { it.isNotBlank() }.joinToString(" · ")
                        val sv = selectedVariant
                        if (sv != null && onAdjustVariant != null) {
                            onAdjustVariant(sv.id, sv.variantName, selectedType, signed, finalNote)
                        } else {
                            onAdjust(selectedType, signed, finalNote)
                        }
                    }
                }
            ) { Text("Record Movement") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
