package com.example.core.domain

import kotlinx.coroutines.CancellationException
import java.util.UUID

/**
 * Shared validation & tenant-isolation primitives for NexusPOS repositories.
 * Guards against non-finite IEEE-754 floats (NaN, Infinity) that can bypass simple `>= 0.0`
 * or `coerceIn(...)` checks, cross-business ID access, and same-millisecond audit key collisions.
 */
object ValidationGuards {

    suspend inline fun <T> runGuarded(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun requireFinite(value: Double, fieldName: String): Double {
        require(value.isFinite()) { "$fieldName must be a valid finite number." }
        return value
    }

    fun requireFiniteNonNegative(value: Double, fieldName: String): Double {
        require(value.isFinite() && value >= 0.0) { "$fieldName cannot be negative or invalid." }
        return value
    }

    fun requireFinitePositive(value: Double, fieldName: String): Double {
        require(value.isFinite() && value > 0.0) { "$fieldName must be greater than zero." }
        return value
    }

    fun requireFiniteNonZero(value: Double, fieldName: String): Double {
        require(value.isFinite() && value != 0.0) { "$fieldName cannot be zero or invalid." }
        return value
    }

    fun requireFiniteInRange(value: Double, min: Double, max: Double, fieldName: String): Double {
        require(value.isFinite() && value in min..max) { "$fieldName must be between $min and $max." }
        return value
    }

    fun requireSameOrg(entityOrgId: String, expectedOrgId: String, entityLabel: String) {
        check(entityOrgId == expectedOrgId) { "$entityLabel does not belong to the active business." }
    }

    fun uniqueAuditKey(action: String, entityId: String, nowMs: Long): String =
        "${action}_${entityId}_${nowMs}_${UUID.randomUUID().toString().replace("-", "").take(8)}"

    fun isValidBranchCode(raw: String): Boolean {
        val code = raw.trim().uppercase()
        return code.length in 2..16 && code.all { it.isLetterOrDigit() || it == '-' || it == '_' }
    }

    fun isValidCurrencyCode(raw: String): Boolean {
        val code = raw.trim().uppercase()
        return code.length in 3..6 && code.all { it.isLetter() }
    }

    val VALID_TAX_SCHEMES: Set<String> = setOf("GST", "VAT", "SALES_TAX", "NONE")
    val VALID_LANGUAGES: Set<String> = setOf("en", "hi", "gu")
}
