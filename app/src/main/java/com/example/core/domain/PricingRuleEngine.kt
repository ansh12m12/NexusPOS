package com.example.core.domain

import androidx.compose.runtime.Immutable
import com.example.core.data.CartLine
import com.example.core.data.DiscountType
import com.example.core.data.WeightUnitHelper
import com.example.core.data.round2
import com.example.core.database.PricingRuleEntity
import com.example.core.database.ProductEntity

enum class PricingRuleApplyOn(val label: String, val specificityRank: Int) {
    ITEM("Item", 5),
    CATEGORY("Category", 4),
    BRAND("Brand", 3),
    TAG("Tag", 2),
    TRANSACTION("Whole Bill", 1);

    companion object {
        fun fromRaw(raw: String?): PricingRuleApplyOn =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TRANSACTION
    }
}

enum class PricingRuleType(val label: String) {
    PERCENT_OFF("% Off"),
    FLAT_OFF("Flat Off"),
    FIXED_RATE("Fixed Rate"),
    FREE_ITEM("Buy X Get Y");

    companion object {
        fun fromRaw(raw: String?): PricingRuleType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PERCENT_OFF
    }
}

@Immutable
data class AppliedRuleInfo(
    val ruleId: String,
    val title: String,
    val scopeLabel: String,
    val savingsAmount: Double,
    val detail: String,
    val stacked: Boolean = false
)

@Immutable
data class SkippedRuleInfo(
    val ruleId: String,
    val title: String,
    val reason: String
)

@Immutable
data class FreeItemGrant(
    val ruleId: String,
    val ruleTitle: String,
    val productId: String,
    val qty: Double
)

@Immutable
data class LinePromoAdjustment(
    val lineKey: String,
    val overrideUnitPrice: Double? = null,
    val discountType: DiscountType = DiscountType.FIXED,
    val discountValue: Double = 0.0,
    val appliedRuleId: String = "",
    val appliedRuleTitle: String = "",
    val savingsAmount: Double = 0.0
)

@Immutable
data class PricingEvaluationResult(
    val adjustedLines: List<CartLine>,
    val freeItemGrants: List<FreeItemGrant>,
    val billDiscountAmount: Double,
    val appliedRules: List<AppliedRuleInfo>,
    val skippedRules: List<SkippedRuleInfo>,
    val totalSavings: Double
) {
    val hasPromos: Boolean get() = appliedRules.isNotEmpty() || freeItemGrants.isNotEmpty()
    val summaryLabel: String
        get() = when {
            appliedRules.isEmpty() -> ""
            appliedRules.size == 1 -> appliedRules.first().title
            else -> "${appliedRules.first().title} +${appliedRules.size - 1}"
        }

    companion object {
        val NONE = PricingEvaluationResult(emptyList(), emptyList(), 0.0, emptyList(), emptyList(), 0.0)
    }
}

/**
 * Pre-bucketed active rules index built once whenever the rules table changes,
 * avoiding full-list scans on every cart quantity tap.
 */
@Immutable
class PricingRuleBucketIndex(rules: List<PricingRuleEntity>) {
    private val activeRules: List<PricingRuleEntity> = rules
        .filter { it.active }
        .sortedWith(
            compareByDescending<PricingRuleEntity> { it.priority }
                .thenByDescending { PricingRuleApplyOn.fromRaw(it.applyOn).specificityRank }
                .thenBy { it.title }
        )

    val byItemId: Map<String, List<PricingRuleEntity>> =
        activeRules.filter { PricingRuleApplyOn.fromRaw(it.applyOn) == PricingRuleApplyOn.ITEM }
            .groupBy { it.targetRefId }

    val byCategoryLower: Map<String, List<PricingRuleEntity>> =
        activeRules.filter { PricingRuleApplyOn.fromRaw(it.applyOn) == PricingRuleApplyOn.CATEGORY }
            .groupBy { it.targetRefId.trim().lowercase() }

    val byBrandLower: Map<String, List<PricingRuleEntity>> =
        activeRules.filter { PricingRuleApplyOn.fromRaw(it.applyOn) == PricingRuleApplyOn.BRAND }
            .groupBy { it.targetRefId.trim().lowercase() }

    val byTagLower: Map<String, List<PricingRuleEntity>> =
        activeRules.filter { PricingRuleApplyOn.fromRaw(it.applyOn) == PricingRuleApplyOn.TAG }
            .groupBy { it.targetRefId.trim().lowercase() }

    val transactionRules: List<PricingRuleEntity> =
        activeRules.filter { PricingRuleApplyOn.fromRaw(it.applyOn) == PricingRuleApplyOn.TRANSACTION }

    val isEmpty: Boolean get() = activeRules.isEmpty()

    companion object {
        val EMPTY = PricingRuleBucketIndex(emptyList())
    }
}

/**
 * Pure, deterministic ERPNext-inspired Pricing Rule evaluator.
 * - Matches active rules by date window, customer segment, min qty / min amount, and scope.
 * - Applies highest-priority rule first (ties break by specificity: ITEM > CATEGORY > BRAND > TRANSACTION).
 * - Additional rules apply only when allowStacking = true.
 * - Free-item rules produce separate FreeItemGrant rows converted to $0 free lines by the ViewModel/Repo.
 */
object PricingRuleEngine {

    fun evaluate(
        lines: List<CartLine>,
        ruleIndex: PricingRuleBucketIndex,
        productsById: Map<String, ProductEntity>,
        customerSegment: String = "REGULAR",
        nowMs: Long = System.currentTimeMillis()
    ): PricingEvaluationResult {
        val paidLines = lines.filterNot { it.isFreeItem }
        if (paidLines.isEmpty() || ruleIndex.isEmpty) {
            return PricingEvaluationResult(
                adjustedLines = paidLines,
                freeItemGrants = emptyList(),
                billDiscountAmount = 0.0,
                appliedRules = emptyList(),
                skippedRules = emptyList(),
                totalSavings = 0.0
            )
        }

        val cleanSegment = customerSegment.trim().uppercase().ifBlank { "REGULAR" }
        val applied = mutableListOf<AppliedRuleInfo>()
        val skipped = mutableListOf<SkippedRuleInfo>()
        val freeGrants = mutableListOf<FreeItemGrant>()
        val skippedIds = mutableSetOf<String>()

        val adjustedLines = paidLines.map { line ->
            val product = productsById[line.productId]
            val gross = round2(line.qty.coerceAtLeast(0.0) * line.unitPrice.coerceAtLeast(0.0))
            val candidates = buildList {
                addAll(ruleIndex.byItemId[line.productId].orEmpty())
                val catKey = product?.categoryName?.trim()?.lowercase().orEmpty()
                if (catKey.isNotEmpty()) addAll(ruleIndex.byCategoryLower[catKey].orEmpty())
                val brandKey = product?.brandName?.trim()?.lowercase().orEmpty()
                if (brandKey.isNotEmpty()) addAll(ruleIndex.byBrandLower[brandKey].orEmpty())
                ProductTagHelper.parse(product?.tags).forEach { tag ->
                    addAll(ruleIndex.byTagLower[tag.lowercase()].orEmpty())
                }
            }.distinctBy { it.id }
                .sortedWith(
                    compareByDescending<PricingRuleEntity> { it.priority }
                        .thenByDescending { PricingRuleApplyOn.fromRaw(it.applyOn).specificityRank }
                )

            val matching = candidates.filter { rule ->
                isRuleEligible(
                    rule = rule,
                    customerSegment = cleanSegment,
                    qty = line.qty,
                    amount = gross,
                    nowMs = nowMs
                )
            }

            if (matching.isEmpty()) return@map line

            var runningPrice = line.unitPrice
            var runningDiscount = 0.0
            var primaryRuleId = ""
            var primaryRuleTitle = ""
            var appliedAny = false
            var canContinueStacking = true

            for (rule in matching) {
                if (appliedAny && !(canContinueStacking && rule.allowStacking)) {
                    if (skippedIds.add(rule.id)) {
                        skipped.add(
                            SkippedRuleInfo(
                                ruleId = rule.id,
                                title = rule.title,
                                reason = "Lower priority than '${primaryRuleTitle}'"
                            )
                        )
                    }
                    continue
                }

                val rType = PricingRuleType.fromRaw(rule.ruleType)
                when (rType) {
                    PricingRuleType.FREE_ITEM -> {
                        val freeProd = productsById[rule.freeProductId]
                        if (freeProd != null && freeProd.status == "ACTIVE" && rule.freeQty > 0.0) {
                            val multiplier = if (rule.minQty > 0.0) {
                                kotlin.math.floor(line.qty / rule.minQty).toInt().coerceAtLeast(1)
                            } else 1
                            val grantQty = WeightUnitHelper.round3(rule.freeQty * multiplier)
                            freeGrants.add(
                                FreeItemGrant(
                                    ruleId = rule.id,
                                    ruleTitle = rule.title,
                                    productId = freeProd.id,
                                    qty = grantQty
                                )
                            )
                            applied.add(
                                AppliedRuleInfo(
                                    ruleId = rule.id,
                                    title = rule.title,
                                    scopeLabel = line.displayTitle,
                                    savingsAmount = round2(freeProd.sellingPrice * grantQty),
                                    detail = "Free ${WeightUnitHelper.formatQty(grantQty)} × ${freeProd.name}",
                                    stacked = appliedAny
                                )
                            )
                            if (!appliedAny) {
                                primaryRuleId = rule.id
                                primaryRuleTitle = rule.title
                            }
                            appliedAny = true
                            canContinueStacking = rule.allowStacking
                        } else if (skippedIds.add(rule.id)) {
                            skipped.add(
                                SkippedRuleInfo(rule.id, rule.title, "Free item is unavailable or archived")
                            )
                        }
                    }

                    PricingRuleType.PERCENT_OFF -> {
                        val base = round2((line.qty * runningPrice - runningDiscount).coerceAtLeast(0.0))
                        val pct = rule.discountValue.coerceIn(0.0, 100.0)
                        val disc = round2(base * (pct / 100.0))
                        if (disc > 0.0) {
                            runningDiscount = round2(runningDiscount + disc)
                            applied.add(
                                AppliedRuleInfo(
                                    ruleId = rule.id,
                                    title = rule.title,
                                    scopeLabel = line.displayTitle,
                                    savingsAmount = disc,
                                    detail = "${WeightUnitHelper.formatQty(pct)}% off",
                                    stacked = appliedAny
                                )
                            )
                            if (!appliedAny) {
                                primaryRuleId = rule.id
                                primaryRuleTitle = rule.title
                            }
                            appliedAny = true
                            canContinueStacking = rule.allowStacking
                        }
                    }

                    PricingRuleType.FLAT_OFF -> {
                        val base = round2((line.qty * runningPrice - runningDiscount).coerceAtLeast(0.0))
                        val disc = round2(rule.discountValue.coerceIn(0.0, base))
                        if (disc > 0.0) {
                            runningDiscount = round2(runningDiscount + disc)
                            applied.add(
                                AppliedRuleInfo(
                                    ruleId = rule.id,
                                    title = rule.title,
                                    scopeLabel = line.displayTitle,
                                    savingsAmount = disc,
                                    detail = "Flat off ${WeightUnitHelper.formatQty(disc)}",
                                    stacked = appliedAny
                                )
                            )
                            if (!appliedAny) {
                                primaryRuleId = rule.id
                                primaryRuleTitle = rule.title
                            }
                            appliedAny = true
                            canContinueStacking = rule.allowStacking
                        }
                    }

                    PricingRuleType.FIXED_RATE -> {
                        val targetUnitRate = round2(rule.discountValue.coerceAtLeast(0.0))
                        val saved = round2(((runningPrice - targetUnitRate) * line.qty).coerceAtLeast(0.0))
                        runningPrice = targetUnitRate
                        applied.add(
                            AppliedRuleInfo(
                                ruleId = rule.id,
                                title = rule.title,
                                scopeLabel = line.displayTitle,
                                savingsAmount = saved,
                                detail = "Special rate ${WeightUnitHelper.formatQty(targetUnitRate)}/${WeightUnitHelper.shortUnitLabel(line.unit)}",
                                stacked = appliedAny
                            )
                        )
                        if (!appliedAny) {
                            primaryRuleId = rule.id
                            primaryRuleTitle = rule.title
                        }
                        appliedAny = true
                        canContinueStacking = rule.allowStacking
                    }
                }
            }

            if (!appliedAny) {
                line
            } else {
                // Respect manual discount if cashier explicitly entered one and no conflicting rule exists;
                // otherwise apply the computed promo discount cleanly as FIXED amount.
                val effectiveDiscountType = if (runningDiscount > 0.0) DiscountType.FIXED else line.discountType
                val effectiveDiscountVal = if (runningDiscount > 0.0) {
                    val manualAmt = when (line.discountType) {
                        DiscountType.FIXED -> line.discountValue
                        DiscountType.PERCENT -> round2(line.qty * runningPrice * (line.discountValue / 100.0))
                    }
                    if (line.appliedRuleId.isNotBlank()) runningDiscount else maxOf(runningDiscount, manualAmt)
                } else line.discountValue

                line.copy(
                    unitPrice = runningPrice,
                    discountType = effectiveDiscountType,
                    discountValue = effectiveDiscountVal,
                    appliedRuleId = primaryRuleId,
                    appliedRuleTitle = primaryRuleTitle
                )
            }
        }

        // Whole-bill (TRANSACTION) rules
        val billQty = adjustedLines.sumOf { it.qty }
        val billSubtotalAfterLineDisc = round2(adjustedLines.sumOf { line ->
            val g = line.qty * line.unitPrice
            val d = when (line.discountType) {
                DiscountType.FIXED -> line.discountValue.coerceIn(0.0, g)
                DiscountType.PERCENT -> g * (line.discountValue.coerceIn(0.0, 100.0) / 100.0)
            }
            (g - d).coerceAtLeast(0.0)
        })

        val matchingTxRules = ruleIndex.transactionRules.filter { rule ->
            isRuleEligible(rule, cleanSegment, billQty, billSubtotalAfterLineDisc, nowMs)
        }

        var billDiscount = 0.0
        var txAppliedAny = false
        var txCanStack = true
        var txPrimaryTitle = ""

        for (rule in matchingTxRules) {
            if (txAppliedAny && !(txCanStack && rule.allowStacking)) {
                if (skippedIds.add(rule.id)) {
                    skipped.add(
                        SkippedRuleInfo(rule.id, rule.title, "Lower priority than '$txPrimaryTitle'")
                    )
                }
                continue
            }
            val rType = PricingRuleType.fromRaw(rule.ruleType)
            when (rType) {
                PricingRuleType.PERCENT_OFF -> {
                    val rem = (billSubtotalAfterLineDisc - billDiscount).coerceAtLeast(0.0)
                    val pct = rule.discountValue.coerceIn(0.0, 100.0)
                    val disc = round2(rem * (pct / 100.0))
                    if (disc > 0.0) {
                        billDiscount = round2(billDiscount + disc)
                        applied.add(
                            AppliedRuleInfo(
                                ruleId = rule.id,
                                title = rule.title,
                                scopeLabel = "Whole Bill",
                                savingsAmount = disc,
                                detail = "${WeightUnitHelper.formatQty(pct)}% off bill",
                                stacked = txAppliedAny
                            )
                        )
                        if (!txAppliedAny) txPrimaryTitle = rule.title
                        txAppliedAny = true
                        txCanStack = rule.allowStacking
                    }
                }
                PricingRuleType.FLAT_OFF -> {
                    val rem = (billSubtotalAfterLineDisc - billDiscount).coerceAtLeast(0.0)
                    val disc = round2(rule.discountValue.coerceIn(0.0, rem))
                    if (disc > 0.0) {
                        billDiscount = round2(billDiscount + disc)
                        applied.add(
                            AppliedRuleInfo(
                                ruleId = rule.id,
                                title = rule.title,
                                scopeLabel = "Whole Bill",
                                savingsAmount = disc,
                                detail = "Flat off bill",
                                stacked = txAppliedAny
                            )
                        )
                        if (!txAppliedAny) txPrimaryTitle = rule.title
                        txAppliedAny = true
                        txCanStack = rule.allowStacking
                    }
                }
                PricingRuleType.FREE_ITEM -> {
                    val freeProd = productsById[rule.freeProductId]
                    if (freeProd != null && freeProd.status == "ACTIVE" && rule.freeQty > 0.0) {
                        freeGrants.add(
                            FreeItemGrant(rule.id, rule.title, freeProd.id, rule.freeQty)
                        )
                        applied.add(
                            AppliedRuleInfo(
                                ruleId = rule.id,
                                title = rule.title,
                                scopeLabel = "Whole Bill",
                                savingsAmount = round2(freeProd.sellingPrice * rule.freeQty),
                                detail = "Free ${WeightUnitHelper.formatQty(rule.freeQty)} × ${freeProd.name}",
                                stacked = txAppliedAny
                            )
                        )
                        if (!txAppliedAny) txPrimaryTitle = rule.title
                        txAppliedAny = true
                        txCanStack = rule.allowStacking
                    }
                }
                PricingRuleType.FIXED_RATE -> { /* not applicable to whole bill */ }
            }
        }

        val totalSavings = round2(applied.sumOf { it.savingsAmount })
        return PricingEvaluationResult(
            adjustedLines = adjustedLines,
            freeItemGrants = freeGrants,
            billDiscountAmount = billDiscount,
            appliedRules = applied,
            skippedRules = skipped,
            totalSavings = totalSavings
        )
    }

    fun isRuleEligible(
        rule: PricingRuleEntity,
        customerSegment: String,
        qty: Double,
        amount: Double,
        nowMs: Long
    ): Boolean {
        if (!rule.active) return false
        if (!qty.isFinite() || !amount.isFinite()) return false
        if (!rule.minQty.isFinite() || !rule.minAmount.isFinite() || !rule.discountValue.isFinite() || !rule.freeQty.isFinite()) {
            return false
        }
        if (rule.validFromMs > 0L && nowMs < rule.validFromMs) return false
        if (rule.validToMs > 0L && nowMs > rule.validToMs) return false
        val ruleSeg = rule.customerSegment.trim().uppercase()
        if (ruleSeg.isNotEmpty() && ruleSeg != "ALL" && ruleSeg != customerSegment) return false
        if (rule.minQty > 0.0 && qty + 0.0001 < rule.minQty) return false
        if (rule.minAmount > 0.0 && amount + 0.01 < rule.minAmount) return false
        return true
    }
}
