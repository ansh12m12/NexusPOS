package com.example.core.domain

import androidx.compose.runtime.Immutable
import com.example.core.data.WeightUnitHelper
import com.example.core.data.round2
import com.example.core.database.ProductUomConversionEntity

@Immutable
data class UomOption(
    val uom: String,
    val conversionFactor: Double,
    val defaultSellingPrice: Double = 0.0,
    val defaultPurchasePrice: Double = 0.0,
    val barcode: String = "",
    val isBaseUnit: Boolean = false
)

/**
 * O(1) in-memory lookup index for product UOM conversions and unit-specific barcodes.
 * Rebuilt only when the Room flow emits a new list.
 */
@Immutable
class UomLookupIndex(entries: List<ProductUomConversionEntity>) {
    val byProductId: Map<String, List<ProductUomConversionEntity>> = entries.groupBy { it.productId }
    private val byBarcodeUpper: Map<String, ProductUomConversionEntity> = buildMap {
        for (entry in entries) {
            val code = entry.barcode.trim().uppercase()
            if (code.isNotEmpty() && !containsKey(code)) {
                put(code, entry)
            }
        }
    }

    fun findByBarcode(code: String): ProductUomConversionEntity? {
        val clean = code.trim().uppercase()
        return if (clean.isEmpty()) null else byBarcodeUpper[clean]
    }

    fun optionsForProduct(
        productId: String,
        baseUnit: String,
        baseSellingPrice: Double,
        basePurchasePrice: Double
    ): List<UomOption> {
        val cleanBase = baseUnit.trim().uppercase().ifBlank { "PCS" }
        val baseOption = UomOption(
            uom = cleanBase,
            conversionFactor = 1.0,
            defaultSellingPrice = baseSellingPrice,
            defaultPurchasePrice = basePurchasePrice,
            isBaseUnit = true
        )
        val extras = byProductId[productId].orEmpty()
            .filter { it.conversionFactor > 0.0 && !it.uom.equals(cleanBase, ignoreCase = true) }
            .map {
                UomOption(
                    uom = it.uom.trim().uppercase(),
                    conversionFactor = it.conversionFactor,
                    defaultSellingPrice = UomConversionHelper.effectivePrice(
                        basePrice = baseSellingPrice,
                        factor = it.conversionFactor,
                        overridePrice = it.defaultSellingPrice
                    ),
                    defaultPurchasePrice = UomConversionHelper.effectivePrice(
                        basePrice = basePurchasePrice,
                        factor = it.conversionFactor,
                        overridePrice = it.defaultPurchasePrice
                    ),
                    barcode = it.barcode,
                    isBaseUnit = false
                )
            }
        return listOf(baseOption) + extras
    }

    companion object {
        val EMPTY = UomLookupIndex(emptyList())
    }
}

object UomConversionHelper {
    val COMMON_ALTERNATE_UNITS = listOf("BOX", "PACK", "CASE", "DOZEN", "CARTON", "STRIP", "BOTTLE", "BAG", "KG", "GRAM", "LITER", "ML")

    fun toStockQty(qty: Double, conversionFactor: Double): Double {
        if (!qty.isFinite()) return 0.0
        val safeFactor = if (conversionFactor.isFinite() && conversionFactor > 0.0) conversionFactor else 1.0
        return WeightUnitHelper.round3(qty * safeFactor)
    }

    fun effectivePrice(basePrice: Double, factor: Double, overridePrice: Double): Double {
        if (overridePrice.isFinite() && overridePrice > 0.0001) return round2(overridePrice)
        if (!basePrice.isFinite() || basePrice <= 0.0) return 0.0
        val safeFactor = if (factor.isFinite() && factor > 0.0) factor else 1.0
        return round2(basePrice * safeFactor)
    }

    fun validateConversionFactor(uom: String, factor: Double, baseUnit: String): String? {
        val cleanUom = uom.trim().uppercase()
        if (cleanUom.isEmpty()) return "Unit name cannot be empty."
        if (cleanUom.equals(baseUnit.trim().uppercase(), ignoreCase = true)) {
            return "Alternate unit '$cleanUom' matches the base unit."
        }
        if (factor.isNaN() || factor.isInfinite() || factor <= 0.0) {
            return "Conversion factor for '$cleanUom' must be greater than zero."
        }
        return null
    }

    fun formatConversionHint(qty: Double, uom: String, factor: Double, baseUnit: String): String {
        val cleanUom = WeightUnitHelper.shortUnitLabel(uom)
        val cleanBase = WeightUnitHelper.shortUnitLabel(baseUnit)
        val stockQty = toStockQty(qty, factor)
        return "${WeightUnitHelper.formatQty(qty)} $cleanUom · ${WeightUnitHelper.formatQty(stockQty)} $cleanBase"
    }
}
