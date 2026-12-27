package com.example

import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1RbacTest {

    @Test
    fun ownerHasAllPermissions() {
        Permission.entries.forEach { perm ->
            assertTrue("Owner missing $perm", RbacPolicy.hasPermission(EmployeeRole.OWNER, perm))
        }
    }

    @Test
    fun cashierCannotViewProfitOrManageSettingsOrStaff() {
        assertTrue(RbacPolicy.hasPermission(EmployeeRole.CASHIER, Permission.POS_CHECKOUT))
        assertTrue(RbacPolicy.hasPermission(EmployeeRole.CASHIER, Permission.QR_SCAN_AND_EARN))
        assertTrue(RbacPolicy.hasPermission(EmployeeRole.CASHIER, Permission.LOYALTY_REDEEM))
        assertFalse(RbacPolicy.hasPermission(EmployeeRole.CASHIER, Permission.VIEW_COST_AND_PROFIT))
        assertFalse(RbacPolicy.hasPermission(EmployeeRole.CASHIER, Permission.VIEW_AUDIT_LOGS))
        assertFalse(RbacPolicy.hasPermission(EmployeeRole.CASHIER, Permission.MANAGE_SETTINGS))
        assertFalse(RbacPolicy.hasPermission(EmployeeRole.CASHIER, Permission.MANAGE_STAFF_AND_ROLES))
        assertFalse(RbacPolicy.hasPermission(EmployeeRole.CASHIER, Permission.MANAGE_BACKUP_AND_SYNC))
    }

    @Test
    fun managerCanViewProfitAndAuditButCannotManageBackupOrStaff() {
        assertTrue(RbacPolicy.hasPermission(EmployeeRole.MANAGER, Permission.VIEW_COST_AND_PROFIT))
        assertTrue(RbacPolicy.hasPermission(EmployeeRole.MANAGER, Permission.VIEW_AUDIT_LOGS))
        assertTrue(RbacPolicy.hasPermission(EmployeeRole.MANAGER, Permission.PROCESS_RETURNS))
        assertFalse(RbacPolicy.hasPermission(EmployeeRole.MANAGER, Permission.MANAGE_STAFF_AND_ROLES))
        assertFalse(RbacPolicy.hasPermission(EmployeeRole.MANAGER, Permission.MANAGE_BACKUP_AND_SYNC))
    }

    @Test
    fun inventoryStaffIsScopedToStockAndCostOnly() {
        assertTrue(RbacPolicy.hasPermission(EmployeeRole.INVENTORY, Permission.EDIT_CATALOG_AND_STOCK))
        assertTrue(RbacPolicy.hasPermission(EmployeeRole.INVENTORY, Permission.VIEW_COST_ONLY))
        assertFalse(RbacPolicy.hasPermission(EmployeeRole.INVENTORY, Permission.POS_CHECKOUT))
        assertFalse(RbacPolicy.hasPermission(EmployeeRole.INVENTORY, Permission.VIEW_COST_AND_PROFIT))
    }

    @Test
    fun unknownRoleSafelyFallsBackToLeastPrivilegeCashier() {
        assertEquals(EmployeeRole.CASHIER, EmployeeRole.fromRaw("UNKNOWN_ROLE"))
    }
}
