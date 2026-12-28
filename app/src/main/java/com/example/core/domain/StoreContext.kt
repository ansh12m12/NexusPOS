package com.example.core.domain

import androidx.compose.runtime.Immutable
import com.example.core.data.EmployeeEntityProxy
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy

/**
 * Centralized tenant/branch/actor context modeled after AureusERP's CompanyContext pattern.
 * Replaces repetitive (orgId, branchId, branchCode, actor) parameter tuples across features.
 */
@Immutable
data class StoreContext(
    val orgId: String,
    val branchId: String,
    val branchCode: String,
    val actor: EmployeeEntity
) {
    val role: EmployeeRole get() = EmployeeRole.fromRaw(actor.role)

    fun hasPermission(permission: Permission): Boolean =
        RbacPolicy.hasPermission(role, permission)

    fun toActorProxy(): EmployeeEntityProxy = EmployeeEntityProxy(
        id = actor.id,
        displayName = actor.displayName,
        role = actor.role
    )

    companion object {
        fun from(orgId: String, branch: BranchEntity?, actor: EmployeeEntity): StoreContext =
            StoreContext(
                orgId = orgId,
                branchId = branch?.id ?: "br_main",
                branchCode = branch?.branchCode ?: "BR01",
                actor = actor
            )
    }
}
