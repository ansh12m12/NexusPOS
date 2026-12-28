package com.example.core.cloud

import com.example.core.database.ProductEntity
import com.example.core.database.SaleEntity
import com.example.core.database.SaleItemEntity
import com.example.core.database.SalePaymentEntity
import com.example.core.database.StockMovementEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

data class ShopCodeInfo(
    val code: String,
    val orgId: String,
    val ownerUid: String,
    val orgName: String,
    val defaultRole: String,
    val active: Boolean,
    val expiresAtMs: Long
)

data class CloudSaleBundle(
    val sale: SaleEntity,
    val items: List<SaleItemEntity>,
    val payments: List<SalePaymentEntity>
)

data class MultiDeviceSyncStatus(
    val enabled: Boolean = false,
    val isListening: Boolean = false,
    val isSyncing: Boolean = false,
    val activeShopCode: String = "",
    val lastSyncedAtMs: Long = 0L,
    val pendingQueueCount: Int = 0,
    val lastProductsSynced: Int = 0,
    val lastMovementsSynced: Int = 0,
    val lastSalesSynced: Int = 0,
    val lastCustomersSynced: Int = 0,
    val lastLedgerSynced: Int = 0,
    val lastExpensesSynced: Int = 0,
    val lastError: String = ""
)

object ShopCodeGenerator {
    // Unambiguous uppercase alphanumeric characters (excludes 0, O, 1, I).
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val rng = SecureRandom()

    fun generate(length: Int = 6): String {
        val safeLen = length.coerceIn(6, 10)
        return buildString(safeLen) {
            repeat(safeLen) { append(ALPHABET[rng.nextInt(ALPHABET.length)]) }
        }
    }

    fun normalize(raw: String): String =
        raw.trim().uppercase().filter { it.isLetterOrDigit() }

    fun isValid(code: String): Boolean =
        code.matches(Regex("^[A-Z0-9]{6,10}$"))
}

/**
 * Deterministic conflict resolver:
 * - Product catalog metadata uses latest-update-wins by updatedAtMs.
 * - Stock quantity is always derived from append-only stock_movements replay
 *   so concurrent sales on two devices never lose a deduction.
 */
object StockReplayResolver {
    fun mergeProductMetadata(
        local: ProductEntity?,
        remote: ProductEntity,
        replayedStockQty: Double?
    ): ProductEntity {
        val base = when {
            local == null -> remote
            remote.updatedAtMs >= local.updatedAtMs -> remote.copy(
                // Preserve local-only image URI if remote doesn't carry one.
                imageUri = remote.imageUri.ifBlank { local.imageUri }
            )
            else -> local
        }
        val safeStock = replayedStockQty?.takeIf { it.isFinite() }
            ?: if (local != null && local.stockQty.isFinite()) local.stockQty else safeFinite(base.stockQty)
        return base.copy(stockQty = safeStock)
    }

    fun shouldAcceptRemoteSale(local: SaleEntity?, remote: SaleEntity): Boolean =
        local == null || remote.updatedAtMs >= local.updatedAtMs

    private fun safeFinite(v: Double): Double = if (v.isFinite()) v else 0.0
}

/**
 * Compact JSON codec embedding sale line items and payments inside each Firestore sale document.
 * Saves 3x Firestore read/write quota on Spark free tier and keeps each invoice atomic.
 */
object SalePayloadCodec {
    private fun finiteOrZero(v: Double): Double = if (v.isFinite()) v else 0.0

    fun encodeItems(items: List<SaleItemEntity>): String {
        val arr = JSONArray()
        items.forEach { it ->
            arr.put(
                JSONObject().apply {
                    put("id", it.id)
                    put("saleId", it.saleId)
                    put("productId", it.productId)
                    put("productName", it.productName)
                    put("variantId", it.variantId)
                    put("variantName", it.variantName)
                    put("sku", it.sku)
                    put("hsnCode", it.hsnCode)
                    put("unit", it.unit)
                    put("qty", finiteOrZero(it.qty))
                    put("unitCostSnapshot", finiteOrZero(it.unitCostSnapshot))
                    put("unitPriceSnapshot", finiteOrZero(it.unitPriceSnapshot))
                    put("discountType", it.discountType)
                    put("discountValue", finiteOrZero(it.discountValue))
                    put("discountAmount", finiteOrZero(it.discountAmount))
                    put("taxRatePercent", finiteOrZero(it.taxRatePercent))
                    put("taxAmount", finiteOrZero(it.taxAmount))
                    put("lineTotal", finiteOrZero(it.lineTotal))
                    put("returnedQty", finiteOrZero(it.returnedQty))
                    put("conversionFactor", if (it.conversionFactor.isFinite() && it.conversionFactor > 0.0) it.conversionFactor else 1.0)
                    put("stockQty", finiteOrZero(it.stockQty))
                    put("appliedRuleId", it.appliedRuleId)
                    put("appliedRuleTitle", it.appliedRuleTitle)
                    put("isFreeItem", it.isFreeItem)
                }
            )
        }
        return arr.toString()
    }

    fun decodeItems(json: String, expectedSaleId: String): List<SaleItemEntity> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val list = ArrayList<SaleItemEntity>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                val qty = finiteOrZero(o.optDouble("qty", 0.0))
                val factor = o.optDouble("conversionFactor", 1.0).let { if (it.isFinite() && it > 0.0) it else 1.0 }
                list.add(
                    SaleItemEntity(
                        id = id,
                        saleId = o.optString("saleId").ifBlank { expectedSaleId },
                        productId = o.optString("productId"),
                        productName = o.optString("productName"),
                        variantId = o.optString("variantId"),
                        variantName = o.optString("variantName"),
                        sku = o.optString("sku"),
                        hsnCode = o.optString("hsnCode"),
                        unit = o.optString("unit", "PCS"),
                        qty = qty,
                        unitCostSnapshot = finiteOrZero(o.optDouble("unitCostSnapshot", 0.0)),
                        unitPriceSnapshot = finiteOrZero(o.optDouble("unitPriceSnapshot", 0.0)),
                        discountType = o.optString("discountType", "FIXED"),
                        discountValue = finiteOrZero(o.optDouble("discountValue", 0.0)),
                        discountAmount = finiteOrZero(o.optDouble("discountAmount", 0.0)),
                        taxRatePercent = finiteOrZero(o.optDouble("taxRatePercent", 0.0)),
                        taxAmount = finiteOrZero(o.optDouble("taxAmount", 0.0)),
                        lineTotal = finiteOrZero(o.optDouble("lineTotal", 0.0)),
                        returnedQty = finiteOrZero(o.optDouble("returnedQty", 0.0)),
                        conversionFactor = factor,
                        stockQty = finiteOrZero(o.optDouble("stockQty", qty)),
                        appliedRuleId = o.optString("appliedRuleId"),
                        appliedRuleTitle = o.optString("appliedRuleTitle"),
                        isFreeItem = o.optBoolean("isFreeItem", false)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun encodePayments(payments: List<SalePaymentEntity>): String {
        val arr = JSONArray()
        payments.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("saleId", p.saleId)
                    put("orgId", p.orgId)
                    put("branchId", p.branchId)
                    put("method", p.method)
                    put("amount", finiteOrZero(p.amount))
                    put("reference", p.reference)
                    put("createdAtMs", p.createdAtMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodePayments(json: String, expectedSaleId: String, expectedOrgId: String): List<SalePaymentEntity> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val list = ArrayList<SalePaymentEntity>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                list.add(
                    SalePaymentEntity(
                        id = id,
                        saleId = o.optString("saleId").ifBlank { expectedSaleId },
                        orgId = o.optString("orgId").ifBlank { expectedOrgId },
                        branchId = o.optString("branchId"),
                        method = o.optString("method", "CASH"),
                        amount = finiteOrZero(o.optDouble("amount", 0.0)),
                        reference = o.optString("reference"),
                        createdAtMs = o.optLong("createdAtMs", 0L).coerceAtLeast(0L)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

fun StockMovementEntity.isValidForSync(): Boolean =
    id.isNotBlank() && idempotencyKey.isNotBlank() && orgId.isNotBlank() &&
        branchId.isNotBlank() && productId.isNotBlank() && qtyDelta.isFinite() && balanceAfter.isFinite()
