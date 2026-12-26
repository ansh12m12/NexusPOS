package com.example.core.cloud

import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.OrganisationEntity

/**
 * Vendor-neutral cloud synchronization interface.
 * Swapping Firebase Firestore for Supabase or a custom REST backend only requires
 * providing a new implementation of this interface.
 */
interface CloudSyncBackend {
    val providerName: String

    suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit>
    suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit>
    suspend fun deleteOrganisation(orgId: String, ownerUid: String): Result<Unit> = Result.success(Unit)
    suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String): Result<Unit>
    suspend fun upsertBranch(branch: BranchEntity, ownerUid: String): Result<Unit>
    suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String): Result<Unit>
    suspend fun fetchUserOrgId(userId: String): Result<String?>
    suspend fun fetchUserOrganisations(ownerUid: String): Result<List<OrganisationEntity>> = Result.success(emptyList())
}
