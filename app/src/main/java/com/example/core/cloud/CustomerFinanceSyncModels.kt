package com.example.core.cloud

import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.ExpenseEntity

/**
 * Sync envelope for an expense row including owner-only soft-delete tombstone.
 */
data class RemoteExpenseRecord(
    val expense: ExpenseEntity,
    val deleted: Boolean = false
)

/**
 * Deterministic merge policy for customers:
 * - Latest updatedAtMs wins for customer directory details and settings.
 * - Preserves a device-local photoPath when the remote document does not carry one.
 */
object CustomerSyncResolver {
    fun mergeCustomer(local: CustomerEntity?, remote: CustomerEntity): CustomerEntity =
        when {
            local == null -> remote
            remote.updatedAtMs >= local.updatedAtMs -> remote.copy(
                photoPath = remote.photoPath.ifBlank { local.photoPath }
            )
            else -> local
        }
}

fun CreditLedgerEntity.isValidForSync(): Boolean =
    id.isNotBlank() && idempotencyKey.isNotBlank() && orgId.isNotBlank() &&
        branchId.isNotBlank() && customerId.isNotBlank() && debit.isFinite() &&
        credit.isFinite() && debit >= 0.0 && credit >= 0.0

fun ExpenseEntity.isValidForSync(): Boolean =
    id.isNotBlank() && orgId.isNotBlank() && branchId.isNotBlank() &&
        title.isNotBlank() && amount.isFinite() && amount >= 0.0
