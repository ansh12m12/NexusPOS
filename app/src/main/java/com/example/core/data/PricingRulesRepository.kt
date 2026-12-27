package com.example.core.data

import com.example.core.database.AuditLogEntity
import com.example.core.database.PricingRuleEntity
import com.example.core.database.PricingRuleUsageSummary
import com.example.core.database.RetailCoreDatabase
import com.example.core.domain.DocumentLifecycleController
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
    ): Result<PricingRuleEntity> = runCatching {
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

        val existing = input.existingId?.takeIf { it.isNotBlank() }?.let { db.pricingRuleDao().getById(it) }
        val id = existing?.id ?: "prule_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val entity = PricingRuleEntity(
            id = id,
            orgId = orgId,
            title = input.title.trim(),
            applyOn = cleanApplyOn,
            targetRefId = if (cleanApplyOn == "TRANSACTION") "" else input.targetRefId.trim(),
            targetRefLabel = if (cleanApplyOn == "TRANSACTION") "Whole Bill" else input.targetDisplayName.trim(),
            customerSegment = input.customerSegment.trim().uppercase().ifBlank { "ALL" },
            minQty = input.minQty.coerceAtLeast(0.0),
            minAmount = input.minAmount.coerceAtLeast(0.0),
            ruleType = input.ruleType.trim().uppercase(),
            discountValue = input.discountValue.coerceAtLeast(0.0),
            freeProductId = input.freeProductId.trim(),
            freeQty = input.freeQty.coerceAtLeast(0.0),
            priority = input.priority.coerceIn(1, 999),
            allowStacking = input.allowStacking,
            validFromMs = input.validFromMs.coerceAtLeast(0L),
            validToMs = input.validToMs.coerceAtLeast(0L),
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
    ): Result<Unit> = runCatching {
        DocumentLifecycleController.requirePermission(actor.role, Permission.EDIT_CATALOG_AND_STOCK)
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
    ): Result<Unit> = runCatching {
        DocumentLifecycleController.requirePermission(actor.role, Permission.EDIT_CATALOG_AND_STOCK)
        val existing = db.pricingRuleDao().getById(ruleId)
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
