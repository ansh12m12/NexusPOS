package com.example.core.security

enum class EmployeeRole(val label: String) {
    OWNER("Owner / Admin"),
    MANAGER("Store Manager"),
    CASHIER("Cashier"),
    INVENTORY("Inventory Staff");

    companion object {
        fun fromRaw(raw: String): EmployeeRole =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: CASHIER
    }
}

enum class Permission {
    POS_CHECKOUT,
    PROCESS_RETURNS,
    QR_SCAN_AND_EARN,
    LOYALTY_REDEEM,
    LOYALTY_ADJUST,
    VIEW_COST_AND_PROFIT,
    VIEW_COST_ONLY,
    EDIT_CATALOG_AND_STOCK,
    CREDIT_SALE_AND_COLLECT,
    CREDIT_LIMIT_OVERRIDE,
    CASH_RECONCILIATION,
    MANAGE_STAFF_AND_ROLES,
    MANAGE_BACKUP_AND_SYNC,
    VIEW_AUDIT_LOGS,
    MANAGE_SETTINGS
}

object RbacPolicy {
    private val rolePermissions: Map<EmployeeRole, Set<Permission>> = mapOf(
        EmployeeRole.OWNER to Permission.entries.toSet(),
        EmployeeRole.MANAGER to setOf(
            Permission.POS_CHECKOUT,
            Permission.PROCESS_RETURNS,
            Permission.QR_SCAN_AND_EARN,
            Permission.LOYALTY_REDEEM,
            Permission.LOYALTY_ADJUST,
            Permission.VIEW_COST_AND_PROFIT,
            Permission.VIEW_COST_ONLY,
            Permission.EDIT_CATALOG_AND_STOCK,
            Permission.CREDIT_SALE_AND_COLLECT,
            Permission.CREDIT_LIMIT_OVERRIDE,
            Permission.CASH_RECONCILIATION,
            Permission.VIEW_AUDIT_LOGS
        ),
        EmployeeRole.CASHIER to setOf(
            Permission.POS_CHECKOUT,
            Permission.QR_SCAN_AND_EARN,
            Permission.LOYALTY_REDEEM,
            Permission.CREDIT_SALE_AND_COLLECT
        ),
        EmployeeRole.INVENTORY to setOf(
            Permission.VIEW_COST_ONLY,
            Permission.EDIT_CATALOG_AND_STOCK
        )
    )

    fun hasPermission(role: EmployeeRole, permission: Permission): Boolean =
        rolePermissions[role]?.contains(permission) == true

    fun permissionsFor(role: EmployeeRole): Set<Permission> =
        rolePermissions[role].orEmpty()
}
