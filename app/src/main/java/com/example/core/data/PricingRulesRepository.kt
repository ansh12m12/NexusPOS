package com.example.core.data

import com.example.core.database.AuditLogEntity
import com.example.core.database.PricingRuleEntity
import com.example.core.database.PricingRuleUsageSummary
import com.example.core.database.RetailCoreDatabase
import com.example.core.domain.DocumentLifecycleController
import com.example.core.domain.ValidationGuards
import com.example.core.security.Permission
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class PricingRuleInput(
    val existingId: String? = null,
    val title: String,
    val description: String = "",
    val applyOn: String = "TRANSACTION",
    val targetRefId: String = "",
    val targetDisplayName: String = "",
    val customerSegment: String = "ALL",
    val minQty: Double = 0.0,
    val minAmount: Double = 0.0,
    val ruleType: String = "PERCENT_OFF",
    val discountValue: Double = 0.0,
    val freeProductId: String = "",
    val freeQty: Double = 0.0,
    val priority: Int = 10,
    val allowStacking: Boolean = false,
    val validFromMs: Long = 0L,
    val validToMs: Long = 0L,
    val active: Boolean = true
)

class PricingRulesRepository(private val db: RetailCoreDatabase) {

    fun observeAll(orgId: String): Flow<List<PricingRuleEntity>> =
        db.pricingRuleDao().observeAll(orgId)

    fun observeActive(orgId: String): Flow<List<PricingRuleEntity>> =
        db.pricingRuleDao().observeActive(orgId)

    fun observeUsageSummaries(orgId: String): Flow<List<PricingRuleUsageSummary>> =
        db.pricingRuleDao().observeUsageSummaries(orgId)

    suspend fun getActive(orgId: String): List<PricingRuleEntity> =
        db.pricingRuleDao().getActive(orgId)

    suspend fun saveRule(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        input: PricingRuleInput,
        nowMs: Long = System.currentTimeMillis()
    ): Result<PricingRuleEntity> = ValidationGuards.runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.EDIT_CATALOG_AND_STOCK)
        val errors = DocumentLifecycleController.validatePricingRuleFields(
            title = input.title,
            ruleType = input.ruleType,
            discountValue = input.discountValue,
            freeProductId = input.freeProductId,
            freeQty = input.freeQty,
            validFromMs = input.validFromMs,
            validToMs = input.validToMs,
            minQty = input.minQty,
            minAmount = input.minAmount
        )
        require(errors.isEmpty()) { errors.joinToString("\n") }

        val cleanApplyOn = input.applyOn.trim().uppercase()
        if (cleanApplyOn != "TRANSACTION") {
            require(input.targetRefId.isNotBlank()) { "Choose a target ${cleanApplyOn.lowercase()} for this rule." }
        }

        val cleanFreeProductId = input.freeProductId.trim()
        if (cleanFreeProductId.isNotBlank()) {
            val freeProduct = db.productDao().getById(cleanFreeProductId)
                ?: error("Selected free product was not found.")
            ValidationGuards.requireSameOrg(freeProduct.orgId, orgId, "Free product")
        }

        val existing = input.existingId?.takeIf { it.isNotBlank() }?.let { db.pricingRuleDao().getById(it) }
        if (existing != null) {
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Pricing rule")
        }
        val id = existing?.id ?: "prule_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val minQty = ValidationGuards.requireFiniteNonNegative(input.minQty, "Minimum quantity")
        val minAmount = ValidationGuards.requireFiniteNonNegative(input.minAmount, "Minimum amount")
        val discountValue = ValidationGuards.requireFiniteNonNegative(input.discountValue, "Discount value")
        val freeQty = ValidationGuards.requireFiniteNonNegative(input.freeQty, "Free quantity")
        val validFromMs = input.validFromMs.coerceAtLeast(0L)
        val validToMs = input.validToMs.coerceAtLeast(0L)
        if (validFromMs > 0L && validToMs > 0L) {
            require(validToMs >= validFromMs) { "Rule end date cannot be earlier than start date." }
        }
        val entity = PricingRuleEntity(
            id = id,
            orgId = orgId,
            title = input.title.trim(),
            applyOn = cleanApplyOn,
            targetRefId = if (cleanApplyOn == "TRANSACTION") "" else input.targetRefId.trim(),
            targetRefLabel = if (cleanApplyOn == "TRANSACTION") "Whole Bill" else input.targetDisplayName.trim(),
            customerSegment = input.customerSegment.trim().uppercase().ifBlank { "ALL" },
            minQty = minQty,
            minAmount = minAmount,
            ruleType = input.ruleType.trim().uppercase(),
            discountValue = discountValue,
            freeProductId = input.freeProductId.trim(),
            freeQty = freeQty,
            priority = input.priority.coerceIn(1, 999),
            allowStacking = input.allowStacking,
            validFromMs = validFromMs,
            validToMs = validToMs,
            active = input.active,
            createdAtMs = existing?.createdAtMs ?: nowMs,
            updatedAtMs = nowMs
        )
        db.pricingRuleDao().upsert(entity)
        db.auditLogDao().append(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                idempotencyKey = "prule_save_${id}_${nowMs}_${UUID.randomUUID().toString().take(6)}",
                orgId = orgId,
                branchId = branchId,
                employeeId = actor.id,
                employeeName = actor.displayName,
                action = if (existing == null) "PRICING_RULE_CREATED" else "PRICING_RULE_UPDATED",
                entityType = "PRICING_RULE",
                entityId = id,
                details = "${entity.title} (${entity.applyOn} · ${entity.ruleType})",
                createdAtMs = nowMs
            )
        )
        entity
    }

    suspend fun toggleActive(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        ruleId: String,
        active: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> = ValidationGuards.runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.EDIT_CATALOG_AND_STOCK)
        val existing = db.pricingRuleDao().getById(ruleId) ?: error("Pricing rule not found.")
        ValidationGuards.requireSameOrg(existing.orgId, orgId, "Pricing rule")
        db.pricingRuleDao().setActive(ruleId, active, nowMs)
        db.auditLogDao().append(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                idempotencyKey = "prule_toggle_${ruleId}_${active}_${nowMs}_${UUID.randomUUID().toString().take(6)}",
                orgId = orgId,
                branchId = branchId,
                employeeId = actor.id,
                employeeName = actor.displayName,
                action = if (active) "PRICING_RULE_ENABLED" else "PRICING_RULE_PAUSED",
                entityType = "PRICING_RULE",
                entityId = ruleId,
                details = if (active) "Activated pricing rule" else "Paused pricing rule",
                createdAtMs = nowMs
            )
        )
    }

    suspend fun deleteRule(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        ruleId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> = ValidationGuards.runGuarded {
        DocumentLifecycleController.requirePermission(actor.role, Permission.EDIT_CATALOG_AND_STOCK)
        val existing = db.pricingRuleDao().getById(ruleId)
        if (existing != null) {
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Pricing rule")
        }
        db.pricingRuleDao().deleteById(ruleId)
        if (existing != null) {
            db.auditLogDao().append(
                AuditLogEntity(
                    id = "aud_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    idempotencyKey = "prule_del_${ruleId}_${nowMs}_${UUID.randomUUID().toString().take(6)}",
                    orgId = orgId,
                    branchId = branchId,
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    action = "PRICING_RULE_DELETED",
                    entityType = "PRICING_RULE",
                    entityId = ruleId,
                    details = "Deleted pricing rule '${existing.title}'",
                    createdAtMs = nowMs
                )
            )
        }
    }
}
