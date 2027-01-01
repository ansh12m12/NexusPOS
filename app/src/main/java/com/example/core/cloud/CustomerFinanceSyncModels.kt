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
 * Deterministic field-level merge policy for customers:
 * - Authoritative latest updatedAtMs wins colliding fields.
 * - Preserves non-overlapping metadata added on another counter (email, address, gstin, notes, etc.)
 *   and device-local photoPath when the remote document does not carry one.
 * - Emits a [DetectedFieldConflict] when critical fields collide inside [SyncRetentionPolicy.CONFLICT_WINDOW_MS].
 */
object CustomerSyncResolver {
    fun mergeCustomer(local: CustomerEntity?, remote: CustomerEntity): CustomerEntity =
        mergeCustomerWithConflicts(local, remote).merged

    fun mergeCustomerWithConflicts(
        local: CustomerEntity?,
        remote: CustomerEntity
    ): MergeResult<CustomerEntity> {
        if (local == null) return MergeResult(remote)
        val remoteWins = remote.updatedAtMs >= local.updatedAtMs
        val winner = if (remoteWins) remote else local
        val loser = if (remoteWins) local else remote

        val merged = winner.copy(
            photoPath = remote.photoPath.ifBlank { local.photoPath },
            companyName = winner.companyName.ifBlank { loser.companyName },
            identityTitle = winner.identityTitle.ifBlank { loser.identityTitle },
            phone = winner.phone.ifBlank { loser.phone },
            email = winner.email.ifBlank { loser.email },
            address = winner.address.ifBlank { loser.address },
            gstin = winner.gstin.ifBlank { loser.gstin },
            dobText = winner.dobText.ifBlank { loser.dobText },
            creditSmsPresetId = winner.creditSmsPresetId.ifBlank { loser.creditSmsPresetId },
            notes = winner.notes.ifBlank { loser.notes }
        )

        val deltaMs = kotlin.math.abs(remote.updatedAtMs - local.updatedAtMs)
        val collidedFields = if (deltaMs <= SyncRetentionPolicy.CONFLICT_WINDOW_MS) {
            buildList {
                if (local.name != remote.name) add("name")
                if (local.phone.isNotBlank() && remote.phone.isNotBlank() && local.phone != remote.phone) add("phone")
                if (local.creditLimit != remote.creditLimit) add("creditLimit")
                if (local.defaultDiscountPercent != remote.defaultDiscountPercent) add("defaultDiscountPercent")
                if (local.segment != remote.segment) add("segment")
                if (local.status != remote.status) add("status")
            }
        } else {
            emptyList()
        }

        val conflict = if (collidedFields.isNotEmpty()) {
            DetectedFieldConflict(
                entityType = "CUSTOMER",
                entityId = local.id,
                orgId = local.orgId,
                localVersionMs = local.updatedAtMs,
                remoteVersionMs = remote.updatedAtMs,
                localJson = customerConflictSnapshot(local),
                remoteJson = customerConflictSnapshot(remote),
                conflictingFields = collidedFields
            )
        } else {
            null
        }
        return MergeResult(merged, conflict)
    }

    private fun customerConflictSnapshot(c: CustomerEntity): String = org.json.JSONObject().apply {
        put("name", c.name)
        put("phone", c.phone)
        put("creditLimit", if (c.creditLimit.isFinite()) c.creditLimit else 0.0)
        put("defaultDiscountPercent", if (c.defaultDiscountPercent.isFinite()) c.defaultDiscountPercent else 0.0)
        put("segment", c.segment)
        put("status", c.status)
    }.toString()
}

fun CreditLedgerEntity.isValidForSync(): Boolean =
    id.isNotBlank() && idempotencyKey.isNotBlank() && orgId.isNotBlank() &&
        branchId.isNotBlank() && customerId.isNotBlank() && debit.isFinite() &&
        credit.isFinite() && debit >= 0.0 && credit >= 0.0

fun ExpenseEntity.isValidForSync(): Boolean =
    id.isNotBlank() && orgId.isNotBlank() && branchId.isNotBlank() &&
        title.isNotBlank() && amount.isFinite() && amount >= 0.0
