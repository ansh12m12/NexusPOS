package com.example.core.domain

import androidx.compose.runtime.Immutable
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy

/**
 * ERPNext-style unified document lifecycle state.
 * 0 = DRAFT (editable, no ledger impact)
 * 1 = SUBMITTED (locked, posted to stock/credit/supplier ledgers)
 * 2 = CANCELLED (reversed safely, can be amended into a linked DRAFT)
 */
enum class DocStatus(val code: Int, val label: String) {
    DRAFT(0, "Draft"),
    SUBMITTED(1, "Submitted"),
    CANCELLED(2, "Cancelled");

    companion object {
        fun fromCode(code: Int): DocStatus = when (code) {
            0 -> DRAFT
            1 -> SUBMITTED
            2 -> CANCELLED
            else -> SUBMITTED
        }
    }
}

sealed interface ValidationOutcome {
    data object Valid : ValidationOutcome
    data class Warn(val warnings: List<String>) : ValidationOutcome
    data class Block(val errors: List<String>) : ValidationOutcome
}

@Immutable
data class AmendmentRef(
    val amendedFromId: String,
    val nextSeq: Int,
    val nextDocNumber: String
)

/**
 * Centralized validation & lifecycle controller modeled after ERPNext's TransactionController.
 * Houses shared transition rules, RBAC enforcement, amendment numbering, and downstream-link guards.
 */
object DocumentLifecycleController {

    fun requirePermission(roleRaw: String, permission: Permission) {
        val role = EmployeeRole.fromRaw(roleRaw)
        check(RbacPolicy.hasPermission(role, permission)) {
            "Role ${role.label} does not have permission for this action."
        }
    }

    fun canEdit(status: DocStatus): Boolean = status == DocStatus.DRAFT

    fun canSubmit(status: DocStatus): Boolean = status == DocStatus.DRAFT

    fun canCancel(status: DocStatus, hasActiveDownstreamLinks: Boolean): Boolean =
        status == DocStatus.SUBMITTED && !hasActiveDownstreamLinks

    fun canAmend(status: DocStatus): Boolean = status == DocStatus.CANCELLED

    fun validateSubmit(
        currentStatus: DocStatus,
        lineCount: Int,
        invalidReasons: List<String> = emptyList(),
        negativeStockWarnings: List<String> = emptyList(),
        negativeStockErrors: List<String> = emptyList()
    ): ValidationOutcome {
        val errors = mutableListOf<String>()
        if (currentStatus != DocStatus.DRAFT) {
            errors.add("Only Draft documents can be submitted (currently ${currentStatus.label}).")
        }
        if (lineCount <= 0) {
            errors.add("Add at least one line item before submitting.")
        }
        errors.addAll(invalidReasons)
        errors.addAll(negativeStockErrors)
        if (errors.isNotEmpty()) return ValidationOutcome.Block(errors)
        if (negativeStockWarnings.isNotEmpty()) return ValidationOutcome.Warn(negativeStockWarnings)
        return ValidationOutcome.Valid
    }

    fun validateCancel(
        currentStatus: DocStatus,
        reason: String,
        downstreamLinks: List<String> = emptyList()
    ): ValidationOutcome {
        val errors = mutableListOf<String>()
        if (currentStatus != DocStatus.SUBMITTED) {
            errors.add("Only Submitted documents can be cancelled (currently ${currentStatus.label}).")
        }
        if (reason.trim().length < 3) {
            errors.add("Provide a clear reason (at least 3 characters) to cancel.")
        }
        if (downstreamLinks.isNotEmpty()) {
            errors.add("Cannot cancel while linked to: ${downstreamLinks.joinToString(", ")}. Cancel or unlink those first.")
        }
        return if (errors.isNotEmpty()) ValidationOutcome.Block(errors) else ValidationOutcome.Valid
    }

    fun validateAmend(currentStatus: DocStatus): ValidationOutcome {
        return if (currentStatus == DocStatus.CANCELLED) {
            ValidationOutcome.Valid
        } else {
            ValidationOutcome.Block(listOf("Only Cancelled documents can be amended (currently ${currentStatus.label})."))
        }
    }

    /**
     * Produces ERPNext-style revision suffixes: PO-BR01-0004 -> PO-BR01-0004-1 -> PO-BR01-0004-2.
     */
    fun buildAmendmentRef(originalId: String, originalDocNo: String, currentSeq: Int): AmendmentRef {
        val rootNo = if (currentSeq > 0) {
            originalDocNo.substringBeforeLast("-$currentSeq", originalDocNo)
        } else {
            originalDocNo
        }
        val nextSeq = currentSeq + 1
        return AmendmentRef(
            amendedFromId = originalId,
            nextSeq = nextSeq,
            nextDocNumber = "$rootNo-$nextSeq"
        )
    }

    fun validatePricingRuleFields(
        title: String,
        ruleType: String,
        discountValue: Double,
        freeProductId: String,
        freeQty: Double,
        validFromMs: Long,
        validToMs: Long,
        minQty: Double,
        minAmount: Double
    ): List<String> {
        val errors = mutableListOf<String>()
        if (title.trim().length < 2) errors.add("Rule title must be at least 2 characters.")
        if (!minQty.isFinite() || minQty < 0.0) errors.add("Minimum quantity cannot be negative or invalid.")
        if (!minAmount.isFinite() || minAmount < 0.0) errors.add("Minimum bill amount cannot be negative or invalid.")
        if (validFromMs > 0L && validToMs > 0L && validToMs < validFromMs) {
            errors.add("End date must be on or after the start date.")
        }
        when (ruleType.uppercase()) {
            "PERCENT_OFF" -> if (!discountValue.isFinite() || discountValue <= 0.0 || discountValue > 100.0) {
                errors.add("Discount percentage must be between 0.1% and 100%.")
            }
            "FLAT_OFF" -> if (!discountValue.isFinite() || discountValue <= 0.0) {
                errors.add("Flat discount amount must be greater than zero.")
            }
            "FIXED_RATE" -> if (!discountValue.isFinite() || discountValue < 0.0) {
                errors.add("Fixed rate cannot be negative or invalid.")
            }
            "FREE_ITEM" -> {
                if (freeProductId.isBlank()) errors.add("Select a free product to award.")
                if (!freeQty.isFinite() || freeQty <= 0.0) errors.add("Free quantity must be greater than zero.")
            }
        }
        return errors
    }
}
