package com.example.core.domain

import androidx.compose.runtime.Immutable
import com.example.core.config.FeatureFlags
import com.example.core.database.OrganisationEntity
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy

enum class NexusModuleId(val key: String) {
    HOME("HOME"),
    POS("POS"),
    STOCK("STOCK"),
    KHATA("KHATA"),
    SUPPLIERS("SUPPLIERS"),
    RESTAURANT("RESTAURANT"),
    REPORTS("REPORTS"),
    LOYALTY("LOYALTY"),
    PRICING_RULES("PRICING_RULES"),
    PHARMACY("PHARMACY")
}

@Immutable
data class ModuleDescriptor(
    val id: NexusModuleId,
    val title: String,
    val shortSubtitle: String,
    val dockable: Boolean = false,
    val requiredPermission: Permission? = null,
    val isEnabled: (flags: FeatureFlags, org: OrganisationEntity?) -> Boolean = { _, _ -> true }
)

/**
 * Single-source-of-truth capability registry inspired by AureusERP's modular plugin registration.
 * Controls visibility across navigation, dock, quick actions, and settings consistently.
 */
object ModuleRegistry {
    val modules: List<ModuleDescriptor> = listOf(
        ModuleDescriptor(
            id = NexusModuleId.HOME,
            title = "Home",
            shortSubtitle = "Overview & action queues",
            dockable = true
        ),
        ModuleDescriptor(
            id = NexusModuleId.POS,
            title = "POS",
            shortSubtitle = "Billing, promos & checkout",
            dockable = true
        ),
        ModuleDescriptor(
            id = NexusModuleId.STOCK,
            title = "Stock",
            shortSubtitle = "Catalog, tags & UOMs",
            dockable = true
        ),
        ModuleDescriptor(
            id = NexusModuleId.KHATA,
            title = "Khata",
            shortSubtitle = "Customer credit & timelines",
            dockable = true,
            isEnabled = { f, _ -> f.creditLedger }
        ),
        ModuleDescriptor(
            id = NexusModuleId.SUPPLIERS,
            title = "Suppliers",
            shortSubtitle = "Vendors, POs & GRN",
            dockable = true,
            isEnabled = { f, _ -> f.suppliersPo }
        ),
        ModuleDescriptor(
            id = NexusModuleId.RESTAURANT,
            title = "Restaurant",
            shortSubtitle = "Tables, KOT & kitchen display",
            dockable = true,
            isEnabled = { f, _ -> f.restaurantMode }
        ),
        ModuleDescriptor(
            id = NexusModuleId.REPORTS,
            title = "Reports",
            shortSubtitle = "Finance, margins & cash drawer",
            dockable = true,
            requiredPermission = Permission.VIEW_COST_AND_PROFIT,
            isEnabled = { f, _ -> f.financeReports }
        ),
        ModuleDescriptor(
            id = NexusModuleId.LOYALTY,
            title = "Loyalty",
            shortSubtitle = "QR cards & rewards",
            dockable = true,
            isEnabled = { f, _ -> f.loyalty }
        ),
        ModuleDescriptor(
            id = NexusModuleId.PRICING_RULES,
            title = "Pricing Rules",
            shortSubtitle = "Dynamic discounts & Buy-X-Get-Y",
            dockable = false,
            requiredPermission = Permission.EDIT_CATALOG_AND_STOCK
        ),
        ModuleDescriptor(
            id = NexusModuleId.PHARMACY,
            title = "Pharmacy",
            shortSubtitle = "Batch expiry & Schedule H/H1",
            dockable = false,
            isEnabled = { _, org -> org?.pharmacyMode == true }
        )
    )

    fun descriptor(id: NexusModuleId): ModuleDescriptor =
        modules.first { it.id == id }

    fun enabledModules(
        flags: FeatureFlags,
        org: OrganisationEntity?,
        role: EmployeeRole? = null
    ): List<ModuleDescriptor> = modules.filter { mod ->
        val enabled = mod.isEnabled(flags, org)
        val allowed = mod.requiredPermission == null || role == null || RbacPolicy.hasPermission(role, mod.requiredPermission)
        enabled && allowed
    }
}
