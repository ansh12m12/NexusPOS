package com.example.core.automation

import com.example.core.database.ProductEntity
import com.example.core.database.SupplierEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

data class RestockLine(
    val product: ProductEntity,
    val orderQty: Double
) {
    val estimatedCost: Double get() = orderQty * product.purchasePrice.coerceAtLeast(0.0)
}

data class SupplierRestockGroup(
    val supplierId: String,
    val supplier: SupplierEntity?,
    val displayName: String,
    val phone: String,
    val lines: List<RestockLine>
) {
    val estimatedTotal: Double get() = lines.sumOf { it.estimatedCost }
}

/**
 * Pure helper to group low-stock items by supplier with smart suggested quantities,
 * and render clean WhatsApp/email/share restock order messages.
 */
object RestockMessageFormatter {
    const val UNASSIGNED_ID = "__unassigned__"

    fun suggestQty(product: ProductEntity): Double {
        val target = if (product.minStock > 0.0) product.minStock * 2.0 else 10.0
        val deficit = target - product.stockQty.coerceAtLeast(0.0)
        return max(1.0, ceil(deficit))
    }

    fun buildLowStockGroups(
        products: List<ProductEntity>,
        suppliers: List<SupplierEntity>
    ): List<SupplierRestockGroup> {
        val supplierMap = suppliers.associateBy { it.id }
        return products
            .filter { it.status == "ACTIVE" && it.stockQty <= it.minStock }
            .groupBy { if (it.supplierId.isNotBlank() && it.supplierId in supplierMap) it.supplierId else UNASSIGNED_ID }
            .map { (supId, items) ->
                val sup = supplierMap[supId]
                SupplierRestockGroup(
                    supplierId = supId,
                    supplier = sup,
                    displayName = sup?.name ?: "Unassigned Supplier",
                    phone = sup?.phone.orEmpty(),
                    lines = items.sortedBy { it.name.lowercase() }.map { RestockLine(it, suggestQty(it)) }
                )
            }
            .sortedWith(compareBy<SupplierRestockGroup> { it.supplier == null }.thenBy { it.displayName.lowercase() })
    }

    fun formatMessage(
        shopName: String,
        supplierName: String,
        lines: List<RestockLine>,
        currencySymbol: String,
        includeEstimatedCost: Boolean = false,
        deliveryNote: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val dateText = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(nowMs))
        val sb = StringBuilder()
        sb.appendLine("Restock Request — ${shopName.trim().ifBlank { "Store" }}")
        sb.appendLine("Date: $dateText")
        if (supplierName.isNotBlank() && supplierName != "Unassigned Supplier") {
            sb.appendLine("To: $supplierName")
        }
        sb.appendLine()
        sb.appendLine("Required items:")
        lines.filter { it.orderQty > 0.0 }.forEachIndexed { idx, line ->
            val qtyStr = if (line.orderQty % 1.0 == 0.0) line.orderQty.toLong().toString()
            else String.format(Locale.US, "%.2f", line.orderQty)
            val skuPart = if (line.product.sku.isNotBlank()) " (${line.product.sku})" else ""
            val costPart = if (includeEstimatedCost && line.product.purchasePrice > 0.0) {
                " ~ $currencySymbol${String.format(Locale.getDefault(), "%.2f", line.estimatedCost)}"
            } else ""
            sb.appendLine("${idx + 1}. ${line.product.name}$skuPart — $qtyStr ${line.product.unit}$costPart")
        }
        if (includeEstimatedCost) {
            val total = lines.filter { it.orderQty > 0.0 }.sumOf { it.estimatedCost }
            if (total > 0.0) {
                sb.appendLine()
                sb.appendLine("Est. Total: $currencySymbol${String.format(Locale.getDefault(), "%.2f", total)}")
            }
        }
        if (deliveryNote.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Note: ${deliveryNote.trim()}")
        }
        sb.appendLine()
        sb.append("Please confirm availability and delivery time. Thank you!")
        return sb.toString()
    }
}
