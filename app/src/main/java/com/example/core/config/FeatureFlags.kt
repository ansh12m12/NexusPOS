package com.example.core.config

import androidx.compose.runtime.Immutable
import com.example.core.database.BusinessSettingEntity

enum class BusinessPreset(
    val id: String,
    val title: String,
    val subtitle: String
) {
    GENERAL_RETAIL(
        id = "GENERAL_RETAIL",
        title = "General Retail",
        subtitle = "Billing, stock, suppliers, credit ledger, loyalty & reports"
    ),
    RESTAURANT_CAFE(
        id = "RESTAURANT_CAFE",
        title = "Restaurant / Cafe",
        subtitle = "Tables, KOT kitchen display, modifiers, order types & tips"
    ),
    PHARMACY(
        id = "PHARMACY",
        title = "Pharmacy",
        subtitle = "Batch/expiry, Schedule H/Rx logs, suppliers & credit ledger"
    ),
    MINIMAL_COUNTER(
        id = "MINIMAL_COUNTER",
        title = "Minimal Counter",
        subtitle = "Ultra-clean fast billing & basic catalog only"
    )
}

object FeatureKeys {
    const val SUPPLIERS_PO = "feature.suppliers_po"
    const val CREDIT_LEDGER = "feature.credit_ledger"
    const val LOYALTY = "feature.loyalty"
    const val FINANCE_REPORTS = "feature.finance_reports"
    const val MULTI_BRANCH = "feature.multi_branch"
    const val PHARMACY_MODE = "feature.pharmacy"
    const val RESTAURANT_MODE = "feature.restaurant"
    const val REST_TABLES = "feature.rest_tables"
    const val REST_KOT = "feature.rest_kot"
    const val REST_MODIFIERS = "feature.rest_modifiers"
    const val REST_ORDER_TYPES = "feature.rest_order_types"
    const val REST_SPLIT_TRANSFER = "feature.rest_split_transfer"
    const val REST_SERVICE_TIP = "feature.rest_service_tip"
    const val PIN_LOCK_ENABLED = "feature.pin_lock_enabled"
}

@Immutable
data class FeatureFlags(
    val suppliersPo: Boolean = true,
    val creditLedger: Boolean = true,
    val loyalty: Boolean = true,
    val financeReports: Boolean = true,
    val multiBranch: Boolean = true,
    val pharmacyMode: Boolean = false,
    val restaurantMode: Boolean = false,
    val restTables: Boolean = true,
    val restKot: Boolean = true,
    val restModifiers: Boolean = true,
    val restOrderTypes: Boolean = true,
    val restSplitTransfer: Boolean = true,
    val restServiceTip: Boolean = true,
    val pinLockEnabled: Boolean = true
) {
    val tablesEnabled: Boolean get() = restaurantMode && restTables
    val kotEnabled: Boolean get() = restaurantMode && restKot
    val modifiersEnabled: Boolean get() = restaurantMode && restModifiers
    val orderTypesEnabled: Boolean get() = restaurantMode && restOrderTypes
    val splitTransferEnabled: Boolean get() = restaurantMode && restSplitTransfer
    val serviceTipEnabled: Boolean get() = restaurantMode && restServiceTip

    val activeModuleCount: Int
        get() = listOf(
            suppliersPo,
            creditLedger,
            loyalty,
            financeReports,
            multiBranch,
            pharmacyMode,
            restaurantMode
        ).count { it } + if (restaurantMode) {
            listOf(restTables, restKot, restModifiers, restOrderTypes, restSplitTransfer, restServiceTip).count { it }
        } else 0

    fun toSettingEntries(orgId: String, nowMs: Long = System.currentTimeMillis()): List<BusinessSettingEntity> = listOf(
        entry(orgId, FeatureKeys.SUPPLIERS_PO, suppliersPo, nowMs),
        entry(orgId, FeatureKeys.CREDIT_LEDGER, creditLedger, nowMs),
        entry(orgId, FeatureKeys.LOYALTY, loyalty, nowMs),
        entry(orgId, FeatureKeys.FINANCE_REPORTS, financeReports, nowMs),
        entry(orgId, FeatureKeys.MULTI_BRANCH, multiBranch, nowMs),
        entry(orgId, FeatureKeys.PHARMACY_MODE, pharmacyMode, nowMs),
        entry(orgId, FeatureKeys.RESTAURANT_MODE, restaurantMode, nowMs),
        entry(orgId, FeatureKeys.REST_TABLES, restTables, nowMs),
        entry(orgId, FeatureKeys.REST_KOT, restKot, nowMs),
        entry(orgId, FeatureKeys.REST_MODIFIERS, restModifiers, nowMs),
        entry(orgId, FeatureKeys.REST_ORDER_TYPES, restOrderTypes, nowMs),
        entry(orgId, FeatureKeys.REST_SPLIT_TRANSFER, restSplitTransfer, nowMs),
        entry(orgId, FeatureKeys.REST_SERVICE_TIP, restServiceTip, nowMs),
        entry(orgId, FeatureKeys.PIN_LOCK_ENABLED, pinLockEnabled, nowMs)
    )

    private fun entry(orgId: String, key: String, value: Boolean, nowMs: Long) = BusinessSettingEntity(
        orgId = orgId,
        settingKey = key,
        settingValue = value.toString(),
        updatedAtMs = nowMs
    )

    companion object {
        fun forPreset(preset: BusinessPreset): FeatureFlags = when (preset) {
            BusinessPreset.GENERAL_RETAIL -> FeatureFlags(
                suppliersPo = true,
                creditLedger = true,
                loyalty = true,
                financeReports = true,
                multiBranch = true,
                pharmacyMode = false,
                restaurantMode = false
            )
            BusinessPreset.RESTAURANT_CAFE -> FeatureFlags(
                suppliersPo = true,
                creditLedger = false,
                loyalty = true,
                financeReports = true,
                multiBranch = false,
                pharmacyMode = false,
                restaurantMode = true,
                restTables = true,
                restKot = true,
                restModifiers = true,
                restOrderTypes = true,
                restSplitTransfer = true,
                restServiceTip = true
            )
            BusinessPreset.PHARMACY -> FeatureFlags(
                suppliersPo = true,
                creditLedger = true,
                loyalty = false,
                financeReports = true,
                multiBranch = true,
                pharmacyMode = true,
                restaurantMode = false
            )
            BusinessPreset.MINIMAL_COUNTER -> FeatureFlags(
                suppliersPo = false,
                creditLedger = false,
                loyalty = false,
                financeReports = false,
                multiBranch = false,
                pharmacyMode = false,
                restaurantMode = false
            )
        }

        fun fromSettings(
            settings: List<BusinessSettingEntity>,
            fallbackPharmacy: Boolean = false
        ): FeatureFlags {
            val map = settings.associate { it.settingKey to it.settingValue.equals("true", ignoreCase = true) }
            return FeatureFlags(
                suppliersPo = map[FeatureKeys.SUPPLIERS_PO] ?: true,
                creditLedger = map[FeatureKeys.CREDIT_LEDGER] ?: true,
                loyalty = map[FeatureKeys.LOYALTY] ?: true,
                financeReports = map[FeatureKeys.FINANCE_REPORTS] ?: true,
                multiBranch = map[FeatureKeys.MULTI_BRANCH] ?: true,
                pharmacyMode = map[FeatureKeys.PHARMACY_MODE] ?: fallbackPharmacy,
                restaurantMode = map[FeatureKeys.RESTAURANT_MODE] ?: false,
                restTables = map[FeatureKeys.REST_TABLES] ?: true,
                restKot = map[FeatureKeys.REST_KOT] ?: true,
                restModifiers = map[FeatureKeys.REST_MODIFIERS] ?: true,
                restOrderTypes = map[FeatureKeys.REST_ORDER_TYPES] ?: true,
                restSplitTransfer = map[FeatureKeys.REST_SPLIT_TRANSFER] ?: true,
                restServiceTip = map[FeatureKeys.REST_SERVICE_TIP] ?: true,
                pinLockEnabled = map[FeatureKeys.PIN_LOCK_ENABLED] ?: true
            )
        }
    }
}
