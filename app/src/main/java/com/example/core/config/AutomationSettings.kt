package com.example.core.config

import com.example.core.database.BusinessSettingEntity
import java.util.Locale

enum class OverdueChargeMode(val label: String) {
    FLAT("Flat Fee"),
    PERCENT("Percentage"),
    BOTH("Flat + %");

    companion object {
        fun fromRaw(raw: String?): OverdueChargeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BOTH
    }
}

enum class ReminderTone(val label: String) {
    POLITE("Polite"),
    FIRM("Firm"),
    OVERDUE("Overdue")
}

/**
 * Store-level automation settings persisted inside the existing `settings` key-value table
 * (same pattern as FeatureFlags) so no extra schema table is needed.
 */
data class AutomationSettings(
    val upiVpa: String = "",
    val upiPayeeName: String = "",
    val defaultCountryCode: String = "91",
    val overdueEnabled: Boolean = false,
    val overdueMode: OverdueChargeMode = OverdueChargeMode.BOTH,
    val overdueFlatFee: Double = 50.0,
    val overduePercentRate: Double = 2.0,
    val overdueGraceDays: Int = 3,
    val overdueCycleDays: Int = 30,
    val overdueMaxCap: Double = 0.0, // 0 = no cap
    val reminderCooldownHours: Int = 24,
    val templatePolite: String = DEFAULT_POLITE_TEMPLATE,
    val templateFirm: String = DEFAULT_FIRM_TEMPLATE,
    val templateOverdue: String = DEFAULT_OVERDUE_TEMPLATE,
    val templateReceipt: String = DEFAULT_RECEIPT_TEMPLATE
) {
    val hasValidUpi: Boolean
        get() = upiVpa.trim().let { it.contains('@') && it.length >= 5 && !it.contains(' ') }

    fun templateFor(tone: ReminderTone): String = when (tone) {
        ReminderTone.POLITE -> templatePolite.ifBlank { DEFAULT_POLITE_TEMPLATE }
        ReminderTone.FIRM -> templateFirm.ifBlank { DEFAULT_FIRM_TEMPLATE }
        ReminderTone.OVERDUE -> templateOverdue.ifBlank { DEFAULT_OVERDUE_TEMPLATE }
    }

    fun renderReminderMessage(
        tone: ReminderTone,
        shopName: String,
        customerName: String,
        currencySymbol: String,
        amountDue: Double,
        dueDateText: String,
        upiLink: String
    ): String {
        val formattedAmt = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", amountDue)}"
        val upiBlock = if (upiLink.isNotBlank()) "\nPay via UPI: $upiLink" else ""
        return templateFor(tone)
            .replace("{shop}", shopName.trim().ifBlank { "our store" })
            .replace("{customer}", customerName.trim().ifBlank { "Customer" })
            .replace("{amount}", formattedAmt)
            .replace("{due_date}", dueDateText.ifBlank { "at your earliest convenience" })
            .replace("{upi_link}", upiBlock)
            .trim()
    }

    fun renderReceiptMessage(
        shopName: String,
        customerName: String,
        currencySymbol: String,
        amountPaid: Double,
        paymentMode: String,
        remainingBalance: Double
    ): String {
        val paidFmt = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", amountPaid)}"
        val remFmt = if (remainingBalance <= 0.01) {
            "Settled (0.00)"
        } else {
            "$currencySymbol${String.format(Locale.getDefault(), "%.2f", remainingBalance)}"
        }
        return templateReceipt.ifBlank { DEFAULT_RECEIPT_TEMPLATE }
            .replace("{shop}", shopName.trim().ifBlank { "our store" })
            .replace("{customer}", customerName.trim().ifBlank { "Customer" })
            .replace("{amount}", paidFmt)
            .replace("{mode}", paymentMode.ifBlank { "Payment" })
            .replace("{remaining}", remFmt)
            .trim()
    }

    fun toSettingEntries(orgId: String, nowMs: Long = System.currentTimeMillis()): List<BusinessSettingEntity> = listOf(
        entry(orgId, KEY_UPI_VPA, upiVpa.trim(), nowMs),
        entry(orgId, KEY_UPI_PAYEE, upiPayeeName.trim(), nowMs),
        entry(orgId, KEY_COUNTRY_CODE, defaultCountryCode.filter(Char::isDigit).ifBlank { "91" }, nowMs),
        entry(orgId, KEY_OVERDUE_ENABLED, overdueEnabled.toString(), nowMs),
        entry(orgId, KEY_OVERDUE_MODE, overdueMode.name, nowMs),
        entry(orgId, KEY_OVERDUE_FLAT, overdueFlatFee.coerceAtLeast(0.0).toString(), nowMs),
        entry(orgId, KEY_OVERDUE_PERCENT, overduePercentRate.coerceIn(0.0, 100.0).toString(), nowMs),
        entry(orgId, KEY_OVERDUE_GRACE_DAYS, overdueGraceDays.coerceAtLeast(0).toString(), nowMs),
        entry(orgId, KEY_OVERDUE_CYCLE_DAYS, overdueCycleDays.coerceAtLeast(1).toString(), nowMs),
        entry(orgId, KEY_OVERDUE_MAX_CAP, overdueMaxCap.coerceAtLeast(0.0).toString(), nowMs),
        entry(orgId, KEY_REMINDER_COOLDOWN_HRS, reminderCooldownHours.coerceIn(1, 720).toString(), nowMs),
        entry(orgId, KEY_TPL_POLITE, templatePolite.trim().ifBlank { DEFAULT_POLITE_TEMPLATE }, nowMs),
        entry(orgId, KEY_TPL_FIRM, templateFirm.trim().ifBlank { DEFAULT_FIRM_TEMPLATE }, nowMs),
        entry(orgId, KEY_TPL_OVERDUE, templateOverdue.trim().ifBlank { DEFAULT_OVERDUE_TEMPLATE }, nowMs),
        entry(orgId, KEY_TPL_RECEIPT, templateReceipt.trim().ifBlank { DEFAULT_RECEIPT_TEMPLATE }, nowMs)
    )

    private fun entry(orgId: String, key: String, value: String, nowMs: Long) = BusinessSettingEntity(
        orgId = orgId,
        settingKey = key,
        settingValue = value,
        updatedAtMs = nowMs
    )

    companion object {
        const val KEY_UPI_VPA = "auto_upi_vpa"
        const val KEY_UPI_PAYEE = "auto_upi_payee_name"
        const val KEY_COUNTRY_CODE = "auto_default_country_code"
        const val KEY_OVERDUE_ENABLED = "auto_overdue_enabled"
        const val KEY_OVERDUE_MODE = "auto_overdue_mode"
        const val KEY_OVERDUE_FLAT = "auto_overdue_flat_fee"
        const val KEY_OVERDUE_PERCENT = "auto_overdue_percent_rate"
        const val KEY_OVERDUE_GRACE_DAYS = "auto_overdue_grace_days"
        const val KEY_OVERDUE_CYCLE_DAYS = "auto_overdue_cycle_days"
        const val KEY_OVERDUE_MAX_CAP = "auto_overdue_max_cap"
        const val KEY_REMINDER_COOLDOWN_HRS = "auto_reminder_cooldown_hours"
        const val KEY_TPL_POLITE = "auto_tpl_polite"
        const val KEY_TPL_FIRM = "auto_tpl_firm"
        const val KEY_TPL_OVERDUE = "auto_tpl_overdue"
        const val KEY_TPL_RECEIPT = "auto_tpl_receipt"

        const val DEFAULT_POLITE_TEMPLATE =
            "Hello {customer}, friendly reminder from {shop}: your balance of {amount} is due ({due_date}).{upi_link}\nThank you!"

        const val DEFAULT_FIRM_TEMPLATE =
            "Dear {customer}, your account balance of {amount} with {shop} is pending ({due_date}). Please clear it soon.{upi_link}"

        const val DEFAULT_OVERDUE_TEMPLATE =
            "Overdue Notice from {shop}: Hello {customer}, {amount} is past due ({due_date}). Please pay immediately to avoid late fees.{upi_link}"

        const val DEFAULT_RECEIPT_TEMPLATE =
            "Thank you {customer}! {shop} received {amount} via {mode}. Remaining balance: {remaining}."

        fun fromSettings(settings: List<BusinessSettingEntity>): AutomationSettings {
            val map = settings.associate { it.settingKey to it.settingValue }
            return AutomationSettings(
                upiVpa = map[KEY_UPI_VPA].orEmpty(),
                upiPayeeName = map[KEY_UPI_PAYEE].orEmpty(),
                defaultCountryCode = map[KEY_COUNTRY_CODE]?.filter(Char::isDigit)?.ifBlank { "91" } ?: "91",
                overdueEnabled = map[KEY_OVERDUE_ENABLED]?.toBooleanStrictOrNull() ?: false,
                overdueMode = OverdueChargeMode.fromRaw(map[KEY_OVERDUE_MODE]),
                overdueFlatFee = map[KEY_OVERDUE_FLAT]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 50.0,
                overduePercentRate = map[KEY_OVERDUE_PERCENT]?.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 2.0,
                overdueGraceDays = map[KEY_OVERDUE_GRACE_DAYS]?.toIntOrNull()?.coerceAtLeast(0) ?: 3,
                overdueCycleDays = map[KEY_OVERDUE_CYCLE_DAYS]?.toIntOrNull()?.coerceAtLeast(1) ?: 30,
                overdueMaxCap = map[KEY_OVERDUE_MAX_CAP]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                reminderCooldownHours = map[KEY_REMINDER_COOLDOWN_HRS]?.toIntOrNull()?.coerceIn(1, 720) ?: 24,
                templatePolite = map[KEY_TPL_POLITE].orEmpty().ifBlank { DEFAULT_POLITE_TEMPLATE },
                templateFirm = map[KEY_TPL_FIRM].orEmpty().ifBlank { DEFAULT_FIRM_TEMPLATE },
                templateOverdue = map[KEY_TPL_OVERDUE].orEmpty().ifBlank { DEFAULT_OVERDUE_TEMPLATE },
                templateReceipt = map[KEY_TPL_RECEIPT].orEmpty().ifBlank { DEFAULT_RECEIPT_TEMPLATE }
            )
        }
    }
}
