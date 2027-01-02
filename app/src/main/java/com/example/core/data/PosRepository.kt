package com.example.core.data

import androidx.room.withTransaction
import com.example.core.database.AuditLogEntity
import com.example.core.database.CashierSalesSummary
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.HeldBillEntity
import com.example.core.database.PaymentSplitSummary
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SaleEntity
import com.example.core.database.SaleItemEntity
import com.example.core.database.SalePaymentEntity
import com.example.core.database.StockMovementEntity
import com.example.core.database.TodaySalesSummary
import com.example.core.config.NegativeStockPolicy
import com.example.core.domain.DocStatus
import com.example.core.domain.DocumentLifecycleController
import com.example.core.domain.NegativeStockCheckResult
import com.example.core.domain.NegativeStockGuard
import com.example.core.domain.StockDemandItem
import com.example.core.domain.StockShortfall
import com.example.core.domain.UomConversionHelper
import com.example.core.domain.ValidationGuards
import com.example.core.domain.ValidationOutcome
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

class NegativeStockBlockedException(val shortfalls: List<StockShortfall>) :
    IllegalStateException("Insufficient stock:\n" + shortfalls.joinToString("\n") { it.toSummaryLine() })

class NegativeStockWarningException(val shortfalls: List<StockShortfall>) :
    IllegalStateException("Low stock confirmation required:\n" + shortfalls.joinToString("\n") { it.toSummaryLine() })

enum class DiscountType {
    FIXED, PERCENT;

    companion object {
        fun fromRaw(raw: String): DiscountType =
            if (raw.equals("PERCENT", ignoreCase = true)) PERCENT else FIXED
    }
}

data class CartLine(
    val productId: String,
    val productName: String,
    val sku: String = "",
    val hsnCode: String = "",
    val unit: String = "PCS",
    val qty: Double = 1.0,
    val unitCost: Double = 0.0,
    val unitPrice: Double = 0.0,
    val taxRatePercent: Double = 0.0,
    val discountType: DiscountType = DiscountType.FIXED,
    val discountValue: Double = 0.0,
    val maxAvailableStock: Double = 0.0,
    val variantId: String = "",
    val variantName: String = "",
    val sellByWeight: Boolean = false,
    val conversionFactor: Double = 1.0,
    val baseUnit: String = unit,
    val appliedRuleId: String = "",
    val appliedRuleTitle: String = "",
    val isFreeItem: Boolean = false
) {
    val stockQty: Double get() = UomConversionHelper.toStockQty(qty, conversionFactor)
    val lineKey: String
        get() = when {
            isFreeItem -> "$productId::FREE::$appliedRuleId"
            variantId.isNotBlank() && kotlin.math.abs(conversionFactor - 1.0) > 0.0001 -> "$productId::$variantId::UOM::${unit.uppercase()}"
            variantId.isNotBlank() -> "$productId::$variantId"
            kotlin.math.abs(conversionFactor - 1.0) > 0.0001 -> "$productId::UOM::${unit.uppercase()}"
            else -> productId
        }
    val displayTitle: String get() = if (variantName.isNotBlank()) "$productName ($variantName)" else productName
}

data class ComputedLine(
    val source: CartLine,
    val grossAmount: Double,
    val itemDiscountAmount: Double,
    val invoiceDiscountShare: Double,
    val totalDiscountAmount: Double,
    val taxableAmount: Double,
    val taxAmount: Double,
    val lineTotal: Double,
    val lineCost: Double
)

data class CartTotals(
    val lines: List<ComputedLine>,
    val subtotal: Double,
    val itemDiscountTotal: Double,
    val invoiceDiscountTotal: Double,
    val discountTotal: Double,
    val taxableTotal: Double,
    val taxTotal: Double,
    val cgstTotal: Double,
    val sgstTotal: Double,
    val grandTotal: Double,
    val costTotal: Double
) {
    val grossProfit: Double get() = round2((grandTotal - taxTotal) - costTotal)
}

data class PaymentTenderInput(
    val method: String, // CASH, UPI, CARD, BANK, CREDIT
    val amount: Double,
    val reference: String = ""
)

data class SaleDetail(
    val sale: SaleEntity,
    val items: List<SaleItemEntity>,
    val payments: List<SalePaymentEntity>
)

data class CheckoutResult(
    val detail: SaleDetail,
    val changeDue: Double
)

data class ResumedCart(
    val label: String,
    val customerId: String,
    val customerName: String,
    val lines: List<CartLine>,
    val invoiceDiscountType: DiscountType,
    val invoiceDiscountValue: Double,
    val taxInclusive: Boolean,
    val notes: String
)

enum class HeldBillResumeMode {
    REPLACE,
    SWAP,
    MERGE
}

fun round2(value: Double): Double =
    if (!value.isFinite()) 0.0 else (value * 100.0).roundToLong() / 100.0

/**
 * Pure domain pricing & GST/tax calculation engine.
 * Supports fixed/% item discounts, pro-rata invoice discounts, and tax-exclusive or tax-inclusive pricing.
 */
object PosPricingEngine {
    fun compute(
        lines: List<CartLine>,
        invoiceDiscountType: DiscountType = DiscountType.FIXED,
        invoiceDiscountValue: Double = 0.0,
        taxInclusive: Boolean = false
    ): CartTotals {
        if (lines.isEmpty()) {
            return CartTotals(emptyList(), 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        }

        val itemBases = lines.map { line ->
            val safeQty = if (line.qty.isFinite() && line.qty > 0.0) line.qty else 0.0
            val safePrice = if (line.unitPrice.isFinite() && line.unitPrice > 0.0) line.unitPrice else 0.0
            val safeDisc = if (line.discountValue.isFinite() && line.discountValue > 0.0) line.discountValue else 0.0
            val gross = round2(safeQty * safePrice)
            val itemDisc = when (line.discountType) {
                DiscountType.FIXED -> safeDisc.coerceIn(0.0, gross)
                DiscountType.PERCENT -> gross * (safeDisc.coerceIn(0.0, 100.0) / 100.0)
            }.let(::round2)
            val afterItemDisc = (gross - itemDisc).coerceAtLeast(0.0)
            Triple(line, gross to itemDisc, afterItemDisc)
        }

        val totalAfterItemDisc = itemBases.sumOf { it.third }
        val safeInvDisc = if (invoiceDiscountValue.isFinite() && invoiceDiscountValue > 0.0) invoiceDiscountValue else 0.0
        val totalInvoiceDisc = when (invoiceDiscountType) {
            DiscountType.FIXED -> safeInvDisc.coerceIn(0.0, totalAfterItemDisc)
            DiscountType.PERCENT -> totalAfterItemDisc * (safeInvDisc.coerceIn(0.0, 100.0) / 100.0)
        }.let(::round2)

        var remainingInvDisc = totalInvoiceDisc
        val lastDiscountableIdx = itemBases.indexOfLast { it.third > 0.0 }
        val computedLines = itemBases.mapIndexed { idx, (line, grossAndDisc, afterItemDisc) ->
            val (gross, itemDisc) = grossAndDisc
            val invShare = if (totalAfterItemDisc <= 0.0 || afterItemDisc <= 0.0) {
                0.0
            } else if (idx == lastDiscountableIdx) {
                remainingInvDisc.coerceIn(0.0, afterItemDisc)
            } else {
                round2(totalInvoiceDisc * (afterItemDisc / totalAfterItemDisc)).coerceIn(0.0, remainingInvDisc)
            }
            remainingInvDisc = round2((remainingInvDisc - invShare).coerceAtLeast(0.0))

            val netAfterAllDisc = round2((afterItemDisc - invShare).coerceAtLeast(0.0))
            val rate = if (line.taxRatePercent.isFinite() && line.taxRatePercent > 0.0) {
                line.taxRatePercent.coerceIn(0.0, 100.0)
            } else 0.0
            val taxable: Double
            val tax: Double
            val lineTotal: Double
            if (taxInclusive && rate > 0.0) {
                taxable = round2(netAfterAllDisc / (1.0 + rate / 100.0))
                tax = round2(netAfterAllDisc - taxable)
                lineTotal = netAfterAllDisc
            } else {
                taxable = netAfterAllDisc
                tax = round2(taxable * (rate / 100.0))
                lineTotal = round2(taxable + tax)
            }

            ComputedLine(
                source = line,
                grossAmount = gross,
                itemDiscountAmount = itemDisc,
                invoiceDiscountShare = invShare,
                totalDiscountAmount = round2(itemDisc + invShare),
                taxableAmount = taxable,
                taxAmount = tax,
                lineTotal = lineTotal,
                lineCost = round2(
                    (if (line.qty.isFinite() && line.qty > 0.0) line.qty else 0.0) *
                        (if (line.unitCost.isFinite() && line.unitCost > 0.0) line.unitCost else 0.0)
                )
            )
        }

        val subtotal = round2(computedLines.sumOf { it.grossAmount })
        val itemDiscTotal = round2(computedLines.sumOf { it.itemDiscountAmount })
        val invDiscTotal = round2(computedLines.sumOf { it.invoiceDiscountShare })
        val discountTotal = round2(itemDiscTotal + invDiscTotal)
        val taxableTotal = round2(computedLines.sumOf { it.taxableAmount })
        val taxTotal = round2(computedLines.sumOf { it.taxAmount })
        val cgst = round2(taxTotal / 2.0)
        val sgst = round2(taxTotal - cgst)
        val grandTotal = round2(computedLines.sumOf { it.lineTotal })
        val costTotal = round2(computedLines.sumOf { it.lineCost })

        return CartTotals(
            lines = computedLines,
            subtotal = subtotal,
            itemDiscountTotal = itemDiscTotal,
            invoiceDiscountTotal = invDiscTotal,
            discountTotal = discountTotal,
            taxableTotal = taxableTotal,
            taxTotal = taxTotal,
            cgstTotal = cgst,
            sgstTotal = sgst,
            grandTotal = grandTotal,
            costTotal = costTotal
        )
    }
}

object CartJsonCodec {
    fun encode(lines: List<CartLine>): String {
        val arr = JSONArray()
        for (l in lines) {
            arr.put(
                JSONObject()
                    .put("productId", l.productId)
                    .put("productName", l.productName)
                    .put("variantId", l.variantId)
                    .put("variantName", l.variantName)
                    .put("sellByWeight", l.sellByWeight)
                    .put("sku", l.sku)
                    .put("hsnCode", l.hsnCode)
                    .put("unit", l.unit)
                    .put("qty", l.qty)
                    .put("unitCost", l.unitCost)
                    .put("unitPrice", l.unitPrice)
                    .put("taxRatePercent", l.taxRatePercent)
                    .put("discountType", l.discountType.name)
                    .put("discountValue", l.discountValue)
                    .put("conversionFactor", l.conversionFactor)
                    .put("baseUnit", l.baseUnit)
                    .put("appliedRuleId", l.appliedRuleId)
                    .put("appliedRuleTitle", l.appliedRuleTitle)
                    .put("isFreeItem", l.isFreeItem)
            )
        }
        return arr.toString()
    }

    fun decode(json: String): List<CartLine> {
        val arr = try {
            JSONArray(json)
        } catch (e: Exception) {
            com.example.core.diagnostics.AppErrorLogger.logWarning("POS", "Failed to decode held cart JSON", "CartJsonCodec", e)
            return emptyList()
        }
        val result = mutableListOf<CartLine>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pid = o.optString("productId").trim()
            if (pid.isEmpty()) continue
            val u = o.optString("unit", "PCS").ifBlank { "PCS" }
            val safeQty = o.optDouble("qty", 1.0).takeIf { it.isFinite() && it > 0.0 } ?: 1.0
            val safeCost = o.optDouble("unitCost", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val safePrice = o.optDouble("unitPrice", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val safeTax = o.optDouble("taxRatePercent", 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 0.0
            val safeDisc = o.optDouble("discountValue", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val safeFactor = o.optDouble("conversionFactor", 1.0).takeIf { it.isFinite() && it > 0.0 } ?: 1.0
            result.add(
                CartLine(
                    productId = pid,
                    productName = o.optString("productName"),
                    variantId = o.optString("variantId", ""),
                    variantName = o.optString("variantName", ""),
                    sellByWeight = o.optBoolean("sellByWeight", false),
                    sku = o.optString("sku"),
                    hsnCode = o.optString("hsnCode"),
                    unit = u,
                    qty = safeQty,
                    unitCost = safeCost,
                    unitPrice = safePrice,
                    taxRatePercent = safeTax,
                    discountType = DiscountType.fromRaw(o.optString("discountType", "FIXED")),
                    discountValue = safeDisc,
                    conversionFactor = safeFactor,
                    baseUnit = o.optString("baseUnit", u).ifBlank { u },
                    appliedRuleId = o.optString("appliedRuleId", ""),
                    appliedRuleTitle = o.optString("appliedRuleTitle", ""),
                    isFreeItem = o.optBoolean("isFreeItem", false)
                )
            )
        }
        return result
    }
}

/**
 * Offline-first atomic repository for Phase 4 POS billing, quotations, sales orders,
 * held bills, and Manager/Owner returns & voids.
 */
class PosRepository(
    private val db: RetailCoreDatabase,
    private val eventBus: com.example.core.domain.DomainEventBus? = null
) {

    fun observeInvoices(orgId: String): Flow<List<SaleEntity>> =
        db.saleDao().observeInvoices(orgId)

    fun observeQuotesAndOrders(orgId: String): Flow<List<SaleEntity>> =
        db.saleDao().observeQuotesAndOrders(orgId)

    fun observeHeldBills(orgId: String): Flow<List<HeldBillEntity>> =
        db.heldBillDao().observeAll(orgId)

    fun observeTodaySummary(orgId: String, startMs: Long = startOfTodayMs()): Flow<TodaySalesSummary> =
        db.saleDao().observeTodaySummary(orgId, startMs)

    fun observeTodayPaymentSplits(orgId: String, startMs: Long = startOfTodayMs()): Flow<List<PaymentSplitSummary>> =
        db.saleDao().observeTodayPaymentSplits(orgId, startMs)

    fun observeTodayCashierSummaries(orgId: String, startMs: Long = startOfTodayMs()): Flow<List<CashierSalesSummary>> =
        db.saleDao().observeTodayCashierSummaries(orgId, startMs)

    fun observeRecentTopProductIds(orgId: String, limit: Int = 10): Flow<List<String>> =
        db.saleDao().observeRecentTopProductIds(orgId, limit)

    suspend fun getSaleDetail(saleId: String): SaleDetail? {
        val sale = db.saleDao().getSaleById(saleId) ?: return null
        val items = db.saleDao().getItemsForSale(saleId)
        val payments = db.saleDao().getPaymentsForSale(saleId)
        return SaleDetail(sale, items, payments)
    }

    suspend fun completeSale(
        orgId: String,
        branchId: String,
        branchCode: String,
        actor: EmployeeEntityProxy,
        cartLines: List<CartLine>,
        docType: String = "INVOICE", // INVOICE, QUOTATION, SALES_ORDER
        customerId: String = "",
        customerName: String = "Walk-in Customer",
        invoiceDiscountType: DiscountType = DiscountType.FIXED,
        invoiceDiscountValue: Double = 0.0,
        taxInclusive: Boolean = false,
        payments: List<PaymentTenderInput> = emptyList(),
        allowCreditOverride: Boolean = false,
        notes: String = "",
        refSaleId: String = "",
        nowMs: Long = System.currentTimeMillis(),
        negativeStockPolicy: NegativeStockPolicy = NegativeStockPolicy.ALLOW,
        confirmNegativeStock: Boolean = false,
        appliedPricingRuleSummary: String = "",
        amendedFrom: String = "",
        amendmentSeq: Int = 0
    ): Result<CheckoutResult> = runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.POS_CHECKOUT)
        require(cartLines.isNotEmpty()) { "Cart is empty. Add at least one product." }
        ValidationGuards.requireFiniteNonNegative(invoiceDiscountValue, "Invoice discount")
        cartLines.forEach {
            ValidationGuards.requireFinitePositive(it.qty, "Quantity for ${it.productName}")
            ValidationGuards.requireFiniteNonNegative(it.unitPrice, "Selling price for ${it.productName}")
            ValidationGuards.requireFiniteNonNegative(it.unitCost, "Unit cost for ${it.productName}")
            ValidationGuards.requireFiniteNonNegative(it.discountValue, "Discount for ${it.productName}")
            ValidationGuards.requireFiniteInRange(it.taxRatePercent, 0.0, 100.0, "Tax rate for ${it.productName}")
        }
        payments.forEach {
            ValidationGuards.requireFiniteNonNegative(it.amount, "Payment amount (${it.method})")
        }
        val cleanDocType = docType.uppercase()
        require(cleanDocType in setOf("INVOICE", "QUOTATION", "SALES_ORDER")) { "Unsupported document type." }

        val totals = PosPricingEngine.compute(
            lines = cartLines,
            invoiceDiscountType = invoiceDiscountType,
            invoiceDiscountValue = invoiceDiscountValue,
            taxInclusive = taxInclusive
        )

        val result = db.withTransaction {
            completeSaleInTransaction(
                orgId = orgId,
                branchId = branchId,
                branchCode = branchCode,
                actor = actor,
                cleanDocType = cleanDocType,
                totals = totals,
                customerId = customerId,
                customerName = customerName,
                invoiceDiscountType = invoiceDiscountType,
                invoiceDiscountValue = invoiceDiscountValue,
                taxInclusive = taxInclusive,
                payments = payments,
                allowCreditOverride = allowCreditOverride,
                notes = notes,
                refSaleId = refSaleId,
                nowMs = nowMs,
                negativeStockPolicy = negativeStockPolicy,
                confirmNegativeStock = confirmNegativeStock,
                appliedPricingRuleSummary = appliedPricingRuleSummary,
                amendedFrom = amendedFrom,
                amendmentSeq = amendmentSeq
            )
        }
        val sale = result.detail.sale
        eventBus?.emit(
            com.example.core.domain.DomainEvent.SaleSubmitted(
                orgId = orgId,
                saleId = sale.id,
                invoiceNo = sale.invoiceNo,
                grandTotal = sale.grandTotal
            )
        )
        result
    }

    private suspend fun completeSaleInTransaction(
        orgId: String,
        branchId: String,
        branchCode: String,
        actor: EmployeeEntityProxy,
        cleanDocType: String,
        totals: CartTotals,
        customerId: String,
        customerName: String,
        invoiceDiscountType: DiscountType,
        invoiceDiscountValue: Double,
        taxInclusive: Boolean,
        payments: List<PaymentTenderInput>,
        allowCreditOverride: Boolean,
        notes: String,
        refSaleId: String,
        nowMs: Long,
        negativeStockPolicy: NegativeStockPolicy = NegativeStockPolicy.ALLOW,
        confirmNegativeStock: Boolean = false,
        appliedPricingRuleSummary: String = "",
        amendedFrom: String = "",
        amendmentSeq: Int = 0
    ): CheckoutResult {
        val isInvoice = cleanDocType == "INVOICE"
            val effectivePayments = mutableListOf<PaymentTenderInput>()
            var changeDue = 0.0
            var paidTotal = 0.0
            var creditTotal = 0.0

            if (isInvoice) {
                val cleaned = payments
                    .filter { it.amount.isFinite() && it.amount > 0.0001 }
                    .map { it.copy(method = it.method.uppercase(), amount = round2(it.amount)) }
                val rawTenderSum = round2(cleaned.sumOf { it.amount })
                require(rawTenderSum + 0.01 >= totals.grandTotal) {
                    "Payment (${round2(rawTenderSum)}) is less than bill total (${totals.grandTotal})."
                }

                val overpayment = round2((rawTenderSum - totals.grandTotal).coerceAtLeast(0.0))
                val rawCash = cleaned.filter { it.method == "CASH" }.sumOf { it.amount }
                if (overpayment > 0.009) {
                    require(rawCash + 0.01 >= overpayment) {
                        "Non-cash payments cannot exceed the invoice total."
                    }
                    changeDue = overpayment
                }

                var cashReductionLeft = changeDue
                for (p in cleaned) {
                    if (p.method == "CASH" && cashReductionLeft > 0.0) {
                        val reduce = minOf(p.amount, cashReductionLeft)
                        cashReductionLeft = round2(cashReductionLeft - reduce)
                        val kept = round2(p.amount - reduce)
                        if (kept > 0.0001) effectivePayments.add(p.copy(amount = kept))
                    } else {
                        effectivePayments.add(p)
                    }
                }

                creditTotal = round2(effectivePayments.filter { it.method == "CREDIT" }.sumOf { it.amount })
                paidTotal = round2(effectivePayments.filter { it.method != "CREDIT" }.sumOf { it.amount })

                if (creditTotal > 0.0001) {
                    require(customerId.isNotBlank()) { "Select a customer before billing on credit." }
                    requirePermission(actor.role, Permission.CREDIT_SALE_AND_COLLECT)
                    val customer = db.customerDao().getById(customerId) ?: error("Selected customer not found.")
                    ValidationGuards.requireSameOrg(customer.orgId, orgId, "Customer")
                    check(customer.status == "ACTIVE") {
                        "Customer '${customer.name}' is archived. Restore them before billing on credit."
                    }
                    val currentBal = db.creditLedgerDao().getCustomerBalance(orgId, customerId)
                    val projected = round2(currentBal + creditTotal)
                    if (customer.creditLimit > 0.0 && projected > customer.creditLimit) {
                        check(
                            allowCreditOverride &&
                                RbacPolicy.hasPermission(EmployeeRole.fromRaw(actor.role), Permission.CREDIT_LIMIT_OVERRIDE)
                        ) {
                            "Exceeds credit limit (${customer.creditLimit}). Projected due: $projected. Manager/Owner override required."
                        }
                    }
                }
            }

            val invoiceNo = generateNextDocNumber(orgId, branchId, branchCode, cleanDocType, nowMs)
            val saleId = "sale_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val summary = if (!isInvoice) {
                cleanDocType.replace("_", " ")
            } else {
                effectivePayments.groupBy { it.method }
                    .entries
                    .joinToString(" + ") { (m, list) -> "$m ${round2(list.sumOf { it.amount })}" }
            }

            val saleEntity = SaleEntity(
                id = saleId,
                orgId = orgId,
                branchId = branchId,
                invoiceNo = invoiceNo,
                docType = cleanDocType,
                status = if (isInvoice) "COMPLETED" else "OPEN",
                customerId = customerId,
                customerName = customerName.ifBlank { "Walk-in Customer" },
                cashierId = actor.id,
                cashierName = actor.displayName,
                taxInclusive = taxInclusive,
                subtotal = totals.subtotal,
                discountTotal = totals.discountTotal,
                invoiceDiscountType = invoiceDiscountType.name,
                invoiceDiscountValue = invoiceDiscountValue,
                taxTotal = totals.taxTotal,
                grandTotal = totals.grandTotal,
                costTotal = totals.costTotal,
                paidTotal = paidTotal,
                creditTotal = creditTotal,
                paymentSummary = summary,
                notes = notes.trim(),
                refSaleId = refSaleId,
                docstatus = if (isInvoice) DocStatus.SUBMITTED.code else DocStatus.DRAFT.code,
                amendedFrom = amendedFrom,
                amendmentSeq = amendmentSeq,
                appliedPricingRuleSummary = appliedPricingRuleSummary,
                createdAtMs = nowMs,
                updatedAtMs = nowMs
            )

            val itemEntities = totals.lines.mapIndexed { idx, cl ->
                val factor = if (cl.source.conversionFactor > 0.0) cl.source.conversionFactor else 1.0
                val stockQty = UomConversionHelper.toStockQty(cl.source.qty, factor)
                SaleItemEntity(
                    id = "${saleId}_item_${idx + 1}",
                    saleId = saleId,
                    productId = cl.source.productId,
                    productName = cl.source.productName,
                    variantId = cl.source.variantId,
                    variantName = cl.source.variantName,
                    sku = cl.source.sku,
                    hsnCode = cl.source.hsnCode,
                    unit = cl.source.unit,
                    qty = cl.source.qty,
                    unitCostSnapshot = cl.source.unitCost,
                    unitPriceSnapshot = cl.source.unitPrice,
                    discountType = cl.source.discountType.name,
                    discountValue = cl.source.discountValue,
                    discountAmount = cl.totalDiscountAmount,
                    taxRatePercent = cl.source.taxRatePercent,
                    taxAmount = cl.taxAmount,
                    lineTotal = cl.lineTotal,
                    returnedQty = 0.0,
                    conversionFactor = factor,
                    stockQty = stockQty,
                    appliedRuleId = cl.source.appliedRuleId,
                    appliedRuleTitle = cl.source.appliedRuleTitle,
                    isFreeItem = cl.source.isFreeItem
                )
            }

            val paymentEntities = effectivePayments.mapIndexed { idx, p ->
                SalePaymentEntity(
                    id = "${saleId}_pay_${idx + 1}",
                    saleId = saleId,
                    orgId = orgId,
                    branchId = branchId,
                    method = p.method,
                    amount = p.amount,
                    reference = p.reference.trim(),
                    createdAtMs = nowMs
                )
            }

            db.saleDao().insertSale(saleEntity)
            db.saleDao().insertItems(itemEntities)
            if (paymentEntities.isNotEmpty()) {
                db.saleDao().insertPayments(paymentEntities)
            }

            if (isInvoice) {
                // Batched lookup eliminates N+1 SQLite reads inside the checkout transaction.
                val productIds = itemEntities.map { it.productId }.distinct()
                val variantIds = itemEntities.mapNotNull { it.variantId.takeIf(String::isNotBlank) }.distinct()
                val productsById = db.productDao().getByIds(productIds).associateBy { it.id }.toMutableMap()
                val variantsById = if (variantIds.isNotEmpty()) {
                    db.productVariantDao().getByIds(variantIds).associateBy { it.id }.toMutableMap()
                } else mutableMapOf()

                // Verify all products exist & run centralized NegativeStockGuard in base unit.
                val demands = itemEntities.map { item ->
                    val product = productsById[item.productId]
                        ?: error("Product '${item.productName}' no longer exists in catalog.")
                    ValidationGuards.requireSameOrg(product.orgId, orgId, "Product")
                    val variant = if (item.variantId.isNotBlank()) variantsById[item.variantId] else null
                    if (variant != null) {
                        ValidationGuards.requireSameOrg(variant.orgId, orgId, "Variant")
                    }
                    StockDemandItem(
                        productId = product.id,
                        variantId = variant?.id.orEmpty(),
                        displayName = if (variant != null) "${product.name} (${variant.variantName})" else product.name,
                        baseUnit = variant?.unit?.ifBlank { product.unit } ?: product.unit,
                        availableBaseQty = variant?.stockQty ?: product.stockQty,
                        requestedBaseQty = item.stockQty
                    )
                }
                when (val guard = NegativeStockGuard.evaluate(negativeStockPolicy, demands)) {
                    is NegativeStockCheckResult.Block -> throw NegativeStockBlockedException(guard.shortfalls)
                    is NegativeStockCheckResult.RequireConfirm -> if (!confirmNegativeStock) {
                        throw NegativeStockWarningException(guard.shortfalls)
                    }
                    else -> Unit
                }

                // Atomic stock deduction in base stock_qty + append-only stock movement ledger.
                for (item in itemEntities) {
                    val product = productsById[item.productId]
                        ?: error("Product '${item.productName}' no longer exists in catalog.")
                    val baseDelta = item.stockQty
                    val uomHint = if (item.conversionFactor != 1.0) {
                        " · ${UomConversionHelper.formatConversionHint(item.qty, item.unit, item.conversionFactor, product.unit)}"
                    } else ""
                    val freeHint = if (item.isFreeItem) " · FREE Promo" else ""
                    if (item.variantId.isNotBlank()) {
                        val variant = variantsById[item.variantId]
                        if (variant != null) {
                            val newVariantStock = WeightUnitHelper.round3(variant.stockQty - baseDelta)
                            variantsById[variant.id] = variant.copy(stockQty = newVariantStock)
                            db.productVariantDao().updateStockQty(variant.id, newVariantStock, nowMs)
                            val newParentStock = db.productVariantDao().sumActiveStock(product.id)
                            productsById[product.id] = product.copy(stockQty = newParentStock)
                            db.productDao().updateStockQty(product.id, newParentStock, nowMs)
                            val oversoldSuffix = if (newVariantStock < 0.0) " · Oversold / unrecorded stock" else ""
                            db.stockMovementDao().append(
                                StockMovementEntity(
                                    id = "sm_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                                    idempotencyKey = "sale_${saleId}_${item.id}",
                                    orgId = orgId,
                                    branchId = branchId,
                                    productId = product.id,
                                    productName = product.name,
                                    variantId = variant.id,
                                    variantName = variant.variantName,
                                    batchNumber = product.batchNumber,
                                    refType = "SALE",
                                    refId = invoiceNo,
                                    qtyDelta = -baseDelta,
                                    balanceAfter = newVariantStock,
                                    unitCost = item.unitCostSnapshot / (if (item.conversionFactor > 0.0) item.conversionFactor else 1.0),
                                    note = "Invoice $invoiceNo (${variant.variantName})$uomHint$freeHint$oversoldSuffix",
                                    employeeId = actor.id,
                                    employeeName = actor.displayName,
                                    createdAtMs = nowMs
                                )
                            )
                            continue
                        }
                    }
                    val newStock = WeightUnitHelper.round3(product.stockQty - baseDelta)
                    productsById[product.id] = product.copy(stockQty = newStock)
                    db.productDao().updateStockQty(product.id, newStock, nowMs)
                    val oversoldSuffix = if (newStock < 0.0) " · Oversold / unrecorded stock" else ""
                    db.stockMovementDao().append(
                        StockMovementEntity(
                            id = "sm_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                            idempotencyKey = "sale_${saleId}_${item.id}",
                            orgId = orgId,
                            branchId = branchId,
                            productId = product.id,
                            productName = product.name,
                            batchNumber = product.batchNumber,
                            refType = "SALE",
                            refId = invoiceNo,
                            qtyDelta = -baseDelta,
                            balanceAfter = newStock,
                            unitCost = item.unitCostSnapshot / (if (item.conversionFactor > 0.0) item.conversionFactor else 1.0),
                            note = "Invoice $invoiceNo$uomHint$freeHint$oversoldSuffix",
                            employeeId = actor.id,
                            employeeName = actor.displayName,
                            createdAtMs = nowMs
                        )
                    )
                }

                // Append-only customer credit ledger posting when CREDIT split is used
                if (creditTotal > 0.0001) {
                    val customer = db.customerDao().getById(customerId)
                        ?: error("Selected customer not found.")
                    ValidationGuards.requireSameOrg(customer.orgId, orgId, "Customer")
                    val dueMs = nowMs + customer.defaultDueDays.toLong() * 86_400_000L
                    db.creditLedgerDao().append(
                        CreditLedgerEntity(
                            id = "cl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                            idempotencyKey = "pos_cr_$saleId",
                            orgId = orgId,
                            branchId = branchId,
                            customerId = customer.id,
                            customerName = customer.name,
                            entryType = "SALE_CREDIT",
                            refId = invoiceNo,
                            debit = creditTotal,
                            credit = 0.0,
                            paymentMode = "CREDIT",
                            dueDateMs = dueMs,
                            note = "POS Invoice $invoiceNo",
                            billSaleId = saleId,
                            billInvoiceNo = invoiceNo,
                            attachmentLabel = "POS Bill $invoiceNo",
                            employeeId = actor.id,
                            employeeName = actor.displayName,
                            createdAtMs = nowMs
                        )
                    )
                }
            }

            val auditAction = when (cleanDocType) {
                "QUOTATION" -> "QUOTATION_CREATED"
                "SALES_ORDER" -> "SALES_ORDER_CREATED"
                else -> "SALE_COMPLETED"
            }
            appendAudit(
                orgId = orgId,
                branchId = branchId,
                actor = actor,
                action = auditAction,
                entityType = "SALE",
                entityId = saleId,
                details = "$invoiceNo · ${saleEntity.customerName} · Total ${totals.grandTotal} ($summary)",
                now = nowMs
            )

            return CheckoutResult(
                detail = SaleDetail(saleEntity, itemEntities, paymentEntities),
                changeDue = changeDue
            )
    }

    suspend fun convertDocToInvoice(
        orgId: String,
        branchId: String,
        branchCode: String,
        actor: EmployeeEntityProxy,
        sourceSaleId: String,
        payments: List<PaymentTenderInput>,
        allowCreditOverride: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
        negativeStockPolicy: NegativeStockPolicy = NegativeStockPolicy.ALLOW,
        confirmNegativeStock: Boolean = false
    ): Result<CheckoutResult> = runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.POS_CHECKOUT)
        db.withTransaction {
            val source = db.saleDao().getSaleById(sourceSaleId) ?: error("Document not found.")
            ValidationGuards.requireSameOrg(source.orgId, orgId, "Document")
            require(source.docType != "INVOICE") { "Already an invoice." }
            require(source.status != "CONVERTED" && source.docstatus != DocStatus.CANCELLED.code) {
                "Cannot convert a ${source.status.lowercase()} document."
            }
            val items = db.saleDao().getItemsForSale(sourceSaleId)
            require(items.isNotEmpty()) { "Document has no line items to convert." }
            val cartLines = items.map {
                CartLine(
                    productId = it.productId,
                    productName = it.productName,
                    variantId = it.variantId,
                    variantName = it.variantName,
                    sku = it.sku,
                    hsnCode = it.hsnCode,
                    unit = it.unit,
                    qty = it.qty,
                    unitCost = it.unitCostSnapshot,
                    unitPrice = it.unitPriceSnapshot,
                    taxRatePercent = it.taxRatePercent,
                    discountType = DiscountType.fromRaw(it.discountType),
                    discountValue = it.discountValue,
                    sellByWeight = WeightUnitHelper.isWeightOrVolumeUnit(it.unit),
                    conversionFactor = if (it.conversionFactor > 0.0) it.conversionFactor else 1.0,
                    appliedRuleId = it.appliedRuleId,
                    appliedRuleTitle = it.appliedRuleTitle,
                    isFreeItem = it.isFreeItem
                )
            }
            val discType = DiscountType.fromRaw(source.invoiceDiscountType)
            val totals = PosPricingEngine.compute(
                lines = cartLines,
                invoiceDiscountType = discType,
                invoiceDiscountValue = source.invoiceDiscountValue,
                taxInclusive = source.taxInclusive
            )
            val result = completeSaleInTransaction(
                orgId = orgId,
                branchId = branchId,
                branchCode = branchCode,
                actor = actor,
                cleanDocType = "INVOICE",
                totals = totals,
                customerId = source.customerId,
                customerName = source.customerName,
                invoiceDiscountType = discType,
                invoiceDiscountValue = source.invoiceDiscountValue,
                taxInclusive = source.taxInclusive,
                payments = payments,
                allowCreditOverride = allowCreditOverride,
                notes = "Converted from ${source.invoiceNo}",
                refSaleId = source.id,
                nowMs = nowMs,
                negativeStockPolicy = negativeStockPolicy,
                confirmNegativeStock = confirmNegativeStock,
                appliedPricingRuleSummary = source.appliedPricingRuleSummary
            )
            db.saleDao().updateSaleLifecycle(source.id, "CONVERTED", DocStatus.SUBMITTED.code, nowMs)
            result
        }
    }

    suspend fun cancelSaleDocument(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        saleId: String,
        reason: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> = runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.PROCESS_RETURNS)
        var cancelledNo = ""
        db.withTransaction {
            val sale = db.saleDao().getSaleById(saleId) ?: error("Document not found.")
            ValidationGuards.requireSameOrg(sale.orgId, orgId, "Document")
            cancelledNo = sale.invoiceNo
            if (sale.docType != "INVOICE") {
                val downstream = db.saleDao().findSubmittedChildren(saleId).map { it.invoiceNo }
                val outcome = DocumentLifecycleController.validateCancel(
                    currentStatus = DocStatus.fromCode(sale.docstatus),
                    reason = reason,
                    downstreamLinks = downstream
                )
                if (outcome is ValidationOutcome.Block) error(outcome.errors.joinToString("\n"))
                db.saleDao().updateSaleLifecycle(saleId, "CANCELLED", DocStatus.CANCELLED.code, nowMs)
                appendAudit(orgId, branchId, actor, "DOC_CANCELLED", "SALE", saleId, "Cancelled ${sale.invoiceNo}: ${reason.trim()}", nowMs)
            } else {
                val check = DocumentLifecycleController.validateCancel(DocStatus.fromCode(sale.docstatus), reason)
                if (check is ValidationOutcome.Block) error(check.errors.joinToString("\n"))
                val items = db.saleDao().getItemsForSale(saleId)
                val remaining = items.associate { it.id to (it.qty - it.returnedQty).coerceAtLeast(0.0) }
                    .filterValues { it > 0.0001 }
                if (remaining.isNotEmpty()) {
                    val existingPayments = db.saleDao().getPaymentsForSale(saleId)
                    val netByMethod = existingPayments
                        .groupBy { it.method.uppercase() }
                        .mapValues { (_, list) -> list.sumOf { it.amount } }
                        .filterValues { it > 0.005 }
                    val cancelRefundTarget = round2(
                        items.sumOf { item ->
                            val rem = remaining[item.id] ?: 0.0
                            if (item.qty > 0.0) item.lineTotal * (rem / item.qty) else 0.0
                        }
                    )
                    val allocations = buildCancelRefundAllocations(
                        sale = sale,
                        netByMethod = netByMethod,
                        refundTarget = cancelRefundTarget
                    )
                    val primaryMethod = allocations.maxByOrNull { it.second }?.first ?: "CASH"
                    returnOrVoidInTx(
                        orgId = orgId,
                        branchId = branchId,
                        actor = actor,
                        sale = sale,
                        items = items,
                        returnQtysByItemId = remaining,
                        refundMethod = primaryMethod,
                        reason = reason,
                        nowMs = nowMs,
                        splitRefundAllocations = allocations
                    )
                }
                db.saleDao().updateSaleLifecycle(saleId, "CANCELLED", DocStatus.CANCELLED.code, nowMs)
                appendAudit(orgId, branchId, actor, "INVOICE_CANCELLED", "SALE", saleId, "Cancelled ${sale.invoiceNo}: ${reason.trim()}", nowMs)
            }
        }
        if (cancelledNo.isNotBlank()) {
            eventBus?.emit(
                com.example.core.domain.DomainEvent.SaleCancelled(
                    orgId = orgId,
                    saleId = saleId,
                    invoiceNo = cancelledNo
                )
            )
        }
    }

    suspend fun amendSaleDocument(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        originalSaleId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<SaleDetail> = runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.POS_CHECKOUT)
        db.withTransaction {
            val original = db.saleDao().getSaleById(originalSaleId) ?: error("Document not found.")
            ValidationGuards.requireSameOrg(original.orgId, orgId, "Document")
            val outcome = DocumentLifecycleController.validateAmend(DocStatus.fromCode(original.docstatus))
            if (outcome is ValidationOutcome.Block) error(outcome.errors.joinToString("\n"))
            val items = db.saleDao().getItemsForSale(originalSaleId)
            var ref = DocumentLifecycleController.buildAmendmentRef(original.id, original.invoiceNo, original.amendmentSeq)
            while (db.saleDao().getSaleByInvoiceNo(orgId, ref.nextDocNumber) != null) {
                ref = DocumentLifecycleController.buildAmendmentRef(original.id, ref.nextDocNumber, ref.nextSeq)
            }
            val newId = "sale_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val targetDocType = if (original.docType == "INVOICE") "SALES_ORDER" else original.docType
            val draft = original.copy(
                id = newId,
                invoiceNo = ref.nextDocNumber,
                docType = targetDocType,
                status = "OPEN",
                docstatus = DocStatus.DRAFT.code,
                amendedFrom = original.id,
                amendmentSeq = ref.nextSeq,
                paidTotal = 0.0,
                creditTotal = 0.0,
                paymentSummary = "DRAFT (AMENDED)",
                notes = original.notes.ifBlank { "Amended from ${original.invoiceNo}" },
                createdAtMs = nowMs,
                updatedAtMs = nowMs
            )
            val clonedItems = items.mapIndexed { idx, it ->
                it.copy(id = "${newId}_item_${idx + 1}", saleId = newId, returnedQty = 0.0)
            }
            db.saleDao().insertSale(draft)
            db.saleDao().insertItems(clonedItems)
            appendAudit(
                orgId, branchId, actor, "DOC_AMENDED", "SALE", newId,
                "Amended ${original.invoiceNo} -> ${draft.invoiceNo}", nowMs
            )
            SaleDetail(draft, clonedItems, emptyList())
        }
    }

    suspend fun updateOrderStatus(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        saleId: String,
        newStatus: String
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.POS_CHECKOUT)
        val now = System.currentTimeMillis()
        val sale = db.saleDao().getSaleById(saleId) ?: error("Document not found.")
        ValidationGuards.requireSameOrg(sale.orgId, orgId, "Document")
        db.saleDao().updateSaleStatus(saleId, newStatus.uppercase(), now)
        appendAudit(orgId, branchId, actor, "ORDER_STATUS_UPDATED", "SALE", saleId, "Updated status to $newStatus", now)
    }

    /**
     * Manager/Owner partial or full return/void.
     * Restores stock via append-only SALE_RETURN movement, reverses customer credit when applicable,
     * and logs a compensating negative refund payment so daily collections remain accurate.
     */
    suspend fun returnOrVoidSale(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        saleId: String,
        returnQtysByItemId: Map<String, Double>,
        refundMethod: String, // CASH, UPI, CARD, CREDIT_LEDGER
        reason: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Double> = runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.PROCESS_RETURNS)
        require(reason.trim().length >= 3) { "Provide a reason for the return/void." }

        val (invoiceNo, refundTotal) = db.withTransaction {
            val sale = db.saleDao().getSaleById(saleId) ?: error("Invoice not found.")
            ValidationGuards.requireSameOrg(sale.orgId, orgId, "Invoice")
            require(sale.docType == "INVOICE") { "Only invoices can be returned or voided." }
            require(sale.status == "COMPLETED" || sale.status == "PARTIAL_RETURN") {
                "This invoice is already ${sale.status.lowercase()}."
            }
            val items = db.saleDao().getItemsForSale(saleId)
            val refunded = returnOrVoidInTx(orgId, branchId, actor, sale, items, returnQtysByItemId, refundMethod, reason, nowMs)
            sale.invoiceNo to refunded
        }
        eventBus?.emit(
            com.example.core.domain.DomainEvent.SaleReturned(
                orgId = orgId,
                saleId = saleId,
                invoiceNo = invoiceNo,
                refundAmount = refundTotal,
                refundMethod = refundMethod,
                reason = reason.trim()
            )
        )
        refundTotal
    }

    private suspend fun returnOrVoidInTx(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        sale: SaleEntity,
        items: List<SaleItemEntity>,
        returnQtysByItemId: Map<String, Double>,
        refundMethod: String,
        reason: String,
        nowMs: Long,
        splitRefundAllocations: List<Pair<String, Double>>? = null
    ): Double {
            val saleId = sale.id
            var refundTotal = 0.0
            var refundTax = 0.0
            var refundCost = 0.0
            var returnedAny = false
            var allReturned = true

            val productsById = if (items.isNotEmpty()) {
                db.productDao().getByIds(items.map { it.productId }.distinct()).associateBy { it.id }.toMutableMap()
            } else mutableMapOf()
            val variantIds = items.mapNotNull { it.variantId.takeIf(String::isNotBlank) }.distinct()
            val variantsById = if (variantIds.isNotEmpty()) {
                db.productVariantDao().getByIds(variantIds).associateBy { it.id }.toMutableMap()
            } else mutableMapOf()

            for (item in items) {
                val alreadyReturned = item.returnedQty
                val remaining = (item.qty - alreadyReturned).coerceAtLeast(0.0)
                val rawReturn = returnQtysByItemId[item.id] ?: 0.0
                ValidationGuards.requireFiniteNonNegative(rawReturn, "Return qty for ${item.productName}")
                val reqReturn = rawReturn
                require(reqReturn <= remaining + 0.0001) {
                    "Return qty for ${item.productName} exceeds sold quantity."
                }
                val newReturned = WeightUnitHelper.round3(alreadyReturned + reqReturn)
                if (newReturned + 0.0001 < item.qty) {
                    allReturned = false
                }
                if (reqReturn > 0.0001) {
                    returnedAny = true
                    val factor = if (item.conversionFactor > 0.0) item.conversionFactor else 1.0
                    val baseReturnDelta = UomConversionHelper.toStockQty(reqReturn, factor)
                    val ratio = if (item.qty > 0.0) reqReturn / item.qty else 0.0
                    refundTotal += item.lineTotal * ratio
                    refundTax += item.taxAmount * ratio
                    refundCost += item.unitCostSnapshot * reqReturn

                    db.saleDao().updateItemReturnedQty(item.id, newReturned)

                    val product = productsById[item.productId]
                    if (product != null) {
                        val variant = if (item.variantId.isNotBlank()) variantsById[item.variantId] else null
                        if (variant != null) {
                            val newVariantStock = WeightUnitHelper.round3(variant.stockQty + baseReturnDelta)
                            variantsById[variant.id] = variant.copy(stockQty = newVariantStock)
                            db.productVariantDao().updateStockQty(variant.id, newVariantStock, nowMs)
                            val newParentStock = db.productVariantDao().sumActiveStock(product.id)
                            productsById[product.id] = product.copy(stockQty = newParentStock)
                            db.productDao().updateStockQty(product.id, newParentStock, nowMs)
                            db.stockMovementDao().append(
                                StockMovementEntity(
                                    id = "sm_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                                    idempotencyKey = "ret_${saleId}_${item.id}_${nowMs}_${UUID.randomUUID().toString().take(8)}",
                                    orgId = orgId,
                                    branchId = branchId,
                                    productId = product.id,
                                    productName = product.name,
                                    variantId = variant.id,
                                    variantName = variant.variantName,
                                    batchNumber = product.batchNumber,
                                    refType = "SALE_RETURN",
                                    refId = sale.invoiceNo,
                                    qtyDelta = baseReturnDelta,
                                    balanceAfter = newVariantStock,
                                    unitCost = item.unitCostSnapshot / factor,
                                    note = "Return ${sale.invoiceNo} (${variant.variantName}): ${reason.trim()}",
                                    employeeId = actor.id,
                                    employeeName = actor.displayName,
                                    createdAtMs = nowMs
                                )
                            )
                        } else {
                            val newStock = WeightUnitHelper.round3(product.stockQty + baseReturnDelta)
                            productsById[product.id] = product.copy(stockQty = newStock)
                            db.productDao().updateStockQty(product.id, newStock, nowMs)
                            db.stockMovementDao().append(
                                StockMovementEntity(
                                    id = "sm_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                                    idempotencyKey = "ret_${saleId}_${item.id}_${nowMs}_${UUID.randomUUID().toString().take(8)}",
                                    orgId = orgId,
                                    branchId = branchId,
                                    productId = product.id,
                                    productName = product.name,
                                    batchNumber = product.batchNumber,
                                    refType = "SALE_RETURN",
                                    refId = sale.invoiceNo,
                                    qtyDelta = baseReturnDelta,
                                    balanceAfter = newStock,
                                    unitCost = item.unitCostSnapshot / factor,
                                    note = "Return ${sale.invoiceNo}: ${reason.trim()}",
                                    employeeId = actor.id,
                                    employeeName = actor.displayName,
                                    createdAtMs = nowMs
                                )
                            )
                        }
                    }
                }
            }

            require(returnedAny) { "Select at least one item quantity to return." }

            refundTotal = round2(refundTotal)
            refundTax = round2(refundTax)
            refundCost = round2(refundCost)

            val returnRatio = if (sale.grandTotal > 0.0) (refundTotal / sale.grandTotal).coerceIn(0.0, 1.0) else 0.0
            val refundDiscount = round2(sale.discountTotal * returnRatio)
            val newStatus = if (allReturned) "RETURNED" else "PARTIAL_RETURN"
            val updatedDiscount = if (allReturned) 0.0 else round2((sale.discountTotal - refundDiscount).coerceAtLeast(0.0))
            val updatedGrand = if (allReturned) 0.0 else round2((sale.grandTotal - refundTotal).coerceAtLeast(0.0))
            val updatedTax = if (allReturned) 0.0 else round2((sale.taxTotal - refundTax).coerceAtLeast(0.0))
            val updatedCost = if (allReturned) 0.0 else round2((sale.costTotal - refundCost).coerceAtLeast(0.0))
            val cleanRefundMethod = refundMethod.uppercase()
            val effectiveSplits = splitRefundAllocations?.let {
                normalizeRefundAllocations(it, refundTotal, sale.customerId.isNotBlank())
            }
            val updatedPaid: Double
            val updatedCredit: Double
            if (effectiveSplits != null) {
                val creditRefunded = round2(effectiveSplits.filter { it.first == "CREDIT" }.sumOf { it.second })
                val paidRefunded = round2((refundTotal - creditRefunded).coerceAtLeast(0.0))
                require(creditRefunded <= sale.creditTotal + 0.01) {
                    "Credit refund (${round2(creditRefunded)}) exceeds remaining credit portion (${round2(sale.creditTotal)})."
                }
                require(paidRefunded <= sale.paidTotal + 0.01) {
                    "Cash/non-credit refund (${round2(paidRefunded)}) exceeds remaining paid portion (${round2(sale.paidTotal)})."
                }
                updatedPaid = if (allReturned) 0.0 else round2((sale.paidTotal - paidRefunded).coerceAtLeast(0.0))
                updatedCredit = if (allReturned) 0.0 else round2((sale.creditTotal - creditRefunded).coerceAtLeast(0.0))
            } else {
                val isCreditRefund = (cleanRefundMethod == "CREDIT_LEDGER" || cleanRefundMethod == "CREDIT") && sale.customerId.isNotBlank()
                if (isCreditRefund) {
                    require(refundTotal <= sale.creditTotal + 0.01) {
                        "Credit ledger refund (${round2(refundTotal)}) exceeds remaining credit on this bill (${round2(sale.creditTotal)}). Use a paid refund method for the remaining ${round2((refundTotal - sale.creditTotal).coerceAtLeast(0.0))}."
                    }
                } else {
                    require(refundTotal <= sale.paidTotal + 0.01) {
                        "Refund of ${round2(refundTotal)} via $cleanRefundMethod exceeds remaining paid amount (${round2(sale.paidTotal)}). Refund the credit portion (${round2((refundTotal - sale.paidTotal).coerceAtLeast(0.0))}) to Credit Ledger."
                    }
                }
                updatedPaid = if (allReturned) 0.0 else if (isCreditRefund) {
                    sale.paidTotal.coerceAtMost(updatedGrand)
                } else {
                    round2((sale.paidTotal - refundTotal).coerceAtLeast(0.0))
                }
                updatedCredit = if (allReturned) 0.0 else if (isCreditRefund) {
                    round2((sale.creditTotal - refundTotal).coerceAtLeast(0.0))
                } else {
                    sale.creditTotal.coerceAtMost(updatedGrand)
                }
            }

            db.saleDao().updateSaleAfterReturn(
                saleId = saleId,
                status = newStatus,
                discountTotal = updatedDiscount,
                grandTotal = updatedGrand,
                taxTotal = updatedTax,
                costTotal = updatedCost,
                paidTotal = updatedPaid,
                creditTotal = updatedCredit,
                updatedAtMs = nowMs
            )
            val auditMethodSummary: String
            if (refundTotal <= 0.0001) {
                auditMethodSummary = "FREE_ITEM"
            } else if (effectiveSplits != null) {
                for ((method, amount) in effectiveSplits) {
                    if (amount <= 0.0001) continue
                    if (method == "CREDIT" && sale.customerId.isNotBlank()) {
                        db.creditLedgerDao().append(
                            CreditLedgerEntity(
                                id = "cl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                                idempotencyKey = "ret_cr_${saleId}_${nowMs}_${UUID.randomUUID().toString().take(8)}",
                                orgId = orgId,
                                branchId = branchId,
                                customerId = sale.customerId,
                                customerName = sale.customerName,
                                entryType = "REFUND",
                                refId = sale.invoiceNo,
                                debit = 0.0,
                                credit = amount,
                                paymentMode = "CREDIT_NOTE",
                                dueDateMs = 0L,
                                note = "Return ${sale.invoiceNo}: ${reason.trim()}",
                                billSaleId = sale.id,
                                billInvoiceNo = sale.invoiceNo,
                                attachmentLabel = "Return Bill ${sale.invoiceNo}",
                                employeeId = actor.id,
                                employeeName = actor.displayName,
                                createdAtMs = nowMs
                            )
                        )
                    }
                    db.saleDao().insertPayment(
                        SalePaymentEntity(
                            id = "retpay_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                            saleId = saleId,
                            orgId = orgId,
                            branchId = branchId,
                            method = method,
                            amount = -amount,
                            reference = "RETURN",
                            createdAtMs = nowMs
                        )
                    )
                }
                auditMethodSummary = effectiveSplits.joinToString("+") { "${it.first}:${round2(it.second)}" }
            } else if ((cleanRefundMethod == "CREDIT_LEDGER" || cleanRefundMethod == "CREDIT") && sale.customerId.isNotBlank()) {
                db.creditLedgerDao().append(
                    CreditLedgerEntity(
                        id = "cl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        idempotencyKey = "ret_cr_${saleId}_${nowMs}_${UUID.randomUUID().toString().take(8)}",
                        orgId = orgId,
                        branchId = branchId,
                        customerId = sale.customerId,
                        customerName = sale.customerName,
                        entryType = "REFUND",
                        refId = sale.invoiceNo,
                        debit = 0.0,
                        credit = refundTotal,
                        paymentMode = "CREDIT_NOTE",
                        dueDateMs = 0L,
                        note = "Return ${sale.invoiceNo}: ${reason.trim()}",
                        billSaleId = sale.id,
                        billInvoiceNo = sale.invoiceNo,
                        attachmentLabel = "Return Bill ${sale.invoiceNo}",
                        employeeId = actor.id,
                        employeeName = actor.displayName,
                        createdAtMs = nowMs
                    )
                )
                db.saleDao().insertPayment(
                    SalePaymentEntity(
                        id = "retpay_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        saleId = saleId,
                        orgId = orgId,
                        branchId = branchId,
                        method = "CREDIT",
                        amount = -refundTotal,
                        reference = "RETURN",
                        createdAtMs = nowMs
                    )
                )
                auditMethodSummary = cleanRefundMethod
            } else {
                db.saleDao().insertPayment(
                    SalePaymentEntity(
                        id = "retpay_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        saleId = saleId,
                        orgId = orgId,
                        branchId = branchId,
                        method = if (cleanRefundMethod in setOf("CASH", "UPI", "CARD", "BANK")) cleanRefundMethod else "CASH",
                        amount = -refundTotal,
                        reference = "RETURN",
                        createdAtMs = nowMs
                    )
                )
                auditMethodSummary = cleanRefundMethod
            }

            appendAudit(
                orgId = orgId,
                branchId = branchId,
                actor = actor,
                action = if (allReturned) "SALE_RETURNED" else "SALE_PARTIAL_RETURN",
                entityType = "SALE",
                entityId = saleId,
                details = "${sale.invoiceNo} refunded $refundTotal via $auditMethodSummary: ${reason.trim()}",
                now = nowMs
            )

            return refundTotal
    }

    private fun buildCancelRefundAllocations(
        sale: SaleEntity,
        netByMethod: Map<String, Double>,
        refundTarget: Double
    ): List<Pair<String, Double>> {
        val hasCustomer = sale.customerId.isNotBlank()
        if (netByMethod.isEmpty()) {
            val fallback = if (sale.creditTotal > 0.01 && sale.paidTotal <= 0.01 && hasCustomer) {
                "CREDIT"
            } else {
                "CASH"
            }
            return listOf(fallback to round2(refundTarget))
        }
        val merged = LinkedHashMap<String, Double>()
        for ((rawMethod, amount) in netByMethod) {
            val mapped = when (rawMethod.uppercase()) {
                "CREDIT", "CREDIT_LEDGER" -> if (hasCustomer) "CREDIT" else "CASH"
                "CASH", "UPI", "CARD", "BANK" -> rawMethod.uppercase()
                else -> "CASH"
            }
            merged[mapped] = round2((merged[mapped] ?: 0.0) + amount)
        }
        return merged.entries.map { it.key to it.value }
    }

    private fun normalizeRefundAllocations(
        rawAllocations: List<Pair<String, Double>>,
        refundTotal: Double,
        hasCustomer: Boolean
    ): List<Pair<String, Double>> {
        val positive = rawAllocations
            .mapNotNull { (rawMethod, amt) ->
                if (amt <= 0.005) return@mapNotNull null
                val mapped = when (rawMethod.uppercase()) {
                    "CREDIT", "CREDIT_LEDGER" -> if (hasCustomer) "CREDIT" else "CASH"
                    "CASH", "UPI", "CARD", "BANK" -> rawMethod.uppercase()
                    else -> "CASH"
                }
                mapped to amt
            }
            .groupBy { it.first }
            .mapValues { (_, list) -> list.sumOf { it.second } }
        val sum = positive.values.sum()
        if (positive.isEmpty() || sum <= 0.005 || refundTotal <= 0.005) {
            return listOf("CASH" to round2(refundTotal.coerceAtLeast(0.0)))
        }
        val scaled = positive.entries.map { (m, amt) ->
            m to round2(refundTotal * (amt / sum))
        }.toMutableList()
        val scaledSum = round2(scaled.sumOf { it.second })
        val diff = round2(refundTotal - scaledSum)
        if (kotlin.math.abs(diff) > 0.0001) {
            val maxIdx = scaled.indices.maxByOrNull { scaled[it].second } ?: 0
            val (m, amt) = scaled[maxIdx]
            scaled[maxIdx] = m to round2((amt + diff).coerceAtLeast(0.0))
        }
        return scaled.filter { it.second > 0.005 }
    }

    suspend fun holdBill(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        label: String,
        customerId: String,
        customerName: String,
        lines: List<CartLine>,
        invoiceDiscountType: DiscountType,
        invoiceDiscountValue: Double,
        taxInclusive: Boolean,
        notes: String
    ): Result<HeldBillEntity> = runGuarded {
        require(lines.isNotEmpty()) { "Cannot hold an empty cart." }
        ValidationGuards.requireFiniteNonNegative(invoiceDiscountValue, "Invoice discount")
        val now = System.currentTimeMillis()
        val bill = HeldBillEntity(
            id = "hold_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            orgId = orgId,
            branchId = branchId,
            label = label.trim().ifBlank { customerName.ifBlank { "Held Bill" } },
            customerId = customerId,
            customerName = customerName.ifBlank { "Walk-in Customer" },
            cartJson = CartJsonCodec.encode(lines),
            discountType = invoiceDiscountType.name,
            discountValue = invoiceDiscountValue,
            taxInclusive = taxInclusive,
            notes = notes.trim(),
            cashierName = actor.displayName,
            createdAtMs = now,
            updatedAtMs = now
        )
        db.heldBillDao().upsert(bill)
        bill
    }

    suspend fun deleteHeldBill(id: String) {
        db.heldBillDao().deleteById(id)
    }

    suspend fun updateHeldBillMeta(id: String, label: String, notes: String) {
        db.heldBillDao().updateMeta(
            id = id,
            label = label.trim().ifBlank { "Held Bill" },
            notes = notes.trim(),
            updatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun clearAllHeldBills(orgId: String) {
        db.heldBillDao().deleteAllForOrg(orgId)
    }

    fun decodeHeldBill(bill: HeldBillEntity): ResumedCart = ResumedCart(
        label = bill.label,
        customerId = bill.customerId,
        customerName = bill.customerName,
        lines = CartJsonCodec.decode(bill.cartJson),
        invoiceDiscountType = DiscountType.fromRaw(bill.discountType),
        invoiceDiscountValue = bill.discountValue,
        taxInclusive = bill.taxInclusive,
        notes = bill.notes
    )

    private suspend fun generateNextDocNumber(
        orgId: String,
        branchId: String,
        branchCode: String,
        docType: String,
        nowMs: Long
    ): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val year = cal.get(Calendar.YEAR)
        val cleanBranch = branchCode.uppercase().replace(Regex("[^A-Z0-9]"), "").ifBlank { "BR01" }
        val typeTag = when (docType) {
            "QUOTATION" -> "QT"
            "SALES_ORDER" -> "SO"
            else -> cleanBranch
        }
        val prefix = "$typeTag-$year-"
        val existingNumbers = db.saleDao().getDocNumbersWithPrefix(orgId, branchId, docType, prefix)
        val seqRegex = Regex("""^${Regex.escape(prefix)}(\d+)(?:-\d+)?$""")
        val maxSeq = existingNumbers
            .mapNotNull { num -> seqRegex.matchEntire(num)?.groupValues?.get(1)?.toIntOrNull() }
            .maxOrNull() ?: 0
        var seq = maxSeq + 1
        var candidate = "$prefix${seq.toString().padStart(6, '0')}"
        while (db.saleDao().getSaleByInvoiceNo(orgId, candidate) != null) {
            seq += 1
            candidate = "$prefix${seq.toString().padStart(6, '0')}"
        }
        return candidate
    }

    private suspend fun appendAudit(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        action: String,
        entityType: String,
        entityId: String,
        details: String,
        now: Long
    ) {
        db.auditLogDao().append(
            AuditLogEntity(
                id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                idempotencyKey = ValidationGuards.uniqueAuditKey(action, entityId, now),
                orgId = orgId,
                branchId = branchId,
                employeeId = actor.id,
                employeeName = actor.displayName,
                action = action,
                entityType = entityType,
                entityId = entityId,
                details = details,
                syncState = "LOCAL",
                createdAtMs = now
            )
        )
    }

    private fun requirePermission(roleRaw: String, perm: Permission) {
        val role = EmployeeRole.fromRaw(roleRaw)
        check(RbacPolicy.hasPermission(role, perm)) {
            "Role ${role.label} does not have permission for this action."
        }
    }

    private suspend fun <T> runGuarded(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    companion object {
        fun startOfTodayMs(): Long {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
    }
}
