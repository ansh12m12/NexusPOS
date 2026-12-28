package com.example.core.data

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * Pure Kotlin helpers for weight/volume-based products, quick presets,
 * reverse price-to-weight billing, and compact display formatting.
 */
data class WeightPreset(
    val label: String,
    val qtyInProductUnit: Double
)

object WeightUnitHelper {
    val STANDARD_UNITS: List<String> = listOf("PCS", "PACK", "BOX", "KG", "GRAM", "LITER", "ML", "DOZEN", "SET", "MTR")
    val WEIGHT_AND_VOLUME_UNITS: Set<String> = setOf("KG", "KGS", "KILOGRAM", "GRAM", "GRAMS", "GM", "G", "LITER", "LITERS", "LITRE", "LITRES", "LTR", "L", "ML", "MILLILITER")

    fun isWeightOrVolumeUnit(unit: String): Boolean =
        unit.trim().uppercase() in WEIGHT_AND_VOLUME_UNITS

    fun isWeightedProduct(unit: String, sellByWeightFlag: Boolean): Boolean =
        sellByWeightFlag || isWeightOrVolumeUnit(unit)

    fun shortUnitLabel(unit: String): String = when (unit.trim().uppercase()) {
        "KG", "KGS", "KILOGRAM" -> "kg"
        "GRAM", "GRAMS", "GM", "G" -> "g"
        "LITER", "LITERS", "LITRE", "LITRES", "LTR", "L" -> "L"
        "ML", "MILLILITER" -> "ml"
        "PCS", "PC", "PIECE", "PIECES" -> "pcs"
        "PACK", "PKT" -> "pkt"
        "BOX" -> "box"
        "DOZEN", "DZ" -> "dz"
        "SET" -> "set"
        "MTR", "METER", "M" -> "m"
        else -> unit.trim().lowercase().ifBlank { "pcs" }
    }

    /**
     * Quick-tap weight/volume presets expressed in the product's own stock unit.
     */
    fun weightPresetsForUnit(unit: String): List<WeightPreset> = when (unit.trim().uppercase()) {
        "KG", "KGS", "KILOGRAM" -> listOf(
            WeightPreset("100g", 0.1),
            WeightPreset("250g", 0.25),
            WeightPreset("500g", 0.5),
            WeightPreset("750g", 0.75),
            WeightPreset("1kg", 1.0),
            WeightPreset("2kg", 2.0),
            WeightPreset("5kg", 5.0)
        )
        "GRAM", "GRAMS", "GM", "G" -> listOf(
            WeightPreset("50g", 50.0),
            WeightPreset("100g", 100.0),
            WeightPreset("250g", 250.0),
            WeightPreset("500g", 500.0),
            WeightPreset("1kg", 1000.0)
        )
        "LITER", "LITERS", "LITRE", "LITRES", "LTR", "L" -> listOf(
            WeightPreset("100ml", 0.1),
            WeightPreset("250ml", 0.25),
            WeightPreset("500ml", 0.5),
            WeightPreset("750ml", 0.75),
            WeightPreset("1L", 1.0),
            WeightPreset("2L", 2.0),
            WeightPreset("5L", 5.0)
        )
        "ML", "MILLILITER" -> listOf(
            WeightPreset("50ml", 50.0),
            WeightPreset("100ml", 100.0),
            WeightPreset("250ml", 250.0),
            WeightPreset("500ml", 500.0),
            WeightPreset("1L", 1000.0)
        )
        else -> listOf(
            WeightPreset("0.25", 0.25),
            WeightPreset("0.5", 0.5),
            WeightPreset("1", 1.0),
            WeightPreset("2", 2.0),
            WeightPreset("5", 5.0)
        )
    }

    /**
     * Stepper increment used by +/- buttons in cart/catalog.
     */
    fun stepperDelta(unit: String, sellByWeightFlag: Boolean): Double =
        if (!isWeightedProduct(unit, sellByWeightFlag)) 1.0
        else when (unit.trim().uppercase()) {
            "KG", "KGS", "KILOGRAM", "LITER", "LITERS", "LITRE", "LITRES", "LTR", "L" -> 0.25
            "GRAM", "GRAMS", "GM", "G", "ML", "MILLILITER" -> 100.0
            else -> 0.5
        }

    fun round3(value: Double): Double = if (!value.isFinite()) 0.0 else round(value * 1000.0) / 1000.0

    /**
     * Computes exact quantity in product unit from a target monetary amount
     * (e.g. "Give me ₹100 of sugar at ₹40/kg" -> 2.5 kg).
     */
    fun qtyFromAmount(targetAmount: Double, unitPrice: Double): Double {
        if (!targetAmount.isFinite() || !unitPrice.isFinite() || targetAmount <= 0.0 || unitPrice <= 0.0) return 0.0
        return round3(targetAmount / unitPrice)
    }

    fun priceForQty(qty: Double, unitPrice: Double): Double {
        if (!qty.isFinite() || !unitPrice.isFinite() || qty <= 0.0 || unitPrice < 0.0) return 0.0
        val raw = qty * unitPrice
        return if (!raw.isFinite()) 0.0 else round(raw * 100.0) / 100.0
    }

    /**
     * Formats quantity cleanly with up to 3 decimals and no trailing zeros (e.g., 0.25, 1.5, 3, -2).
     */
    fun formatQty(qty: Double): String {
        val rounded = round3(qty)
        if (abs(rounded - floor(rounded)) < 0.0005 && abs(rounded) < Long.MAX_VALUE.toDouble()) {
            return rounded.toLong().toString()
        }
        val raw = String.format(java.util.Locale.US, "%.3f", rounded)
        return raw.trimEnd('0').trimEnd('.')
    }

    fun formatQtyWithUnit(qty: Double, unit: String): String {
        val short = shortUnitLabel(unit)
        val sign = if (qty < 0) "−" else ""
        return "$sign${formatQty(abs(qty))} $short"
    }

    /**
     * Human-friendly sub-label for KG/L decimal amounts (e.g. 0.5 KG -> "500g", 0.25 L -> "250ml").
     */
    fun friendlyWeightDisplay(qty: Double, unit: String): String {
        val u = unit.trim().uppercase()
        return when {
            u in setOf("KG", "KGS", "KILOGRAM") && abs(qty) > 0.0 && abs(qty) < 1.0 ->
                "${formatQty(qty * 1000.0)}g"
            u in setOf("LITER", "LITERS", "LITRE", "LITRES", "LTR", "L") && abs(qty) > 0.0 && abs(qty) < 1.0 ->
                "${formatQty(qty * 1000.0)}ml"
            else -> formatQtyWithUnit(qty, unit)
        }
    }
}
