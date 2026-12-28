package com.example.core.config

import com.example.core.database.BusinessSettingEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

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
 * Store-wide policy governing checkout and stock write-offs when projected stock drops below zero.
 */
enum class NegativeStockPolicy(val label: String, val description: String) {
    ALLOW("Allow", "Proceed silently and flag oversold items in stock ledger"),
    WARN("Warn", "Show a confirmation dialog before overselling"),
    BLOCK("Block", "Prevent checkout until stock is added or qty lowered");

    companion object {
        fun fromRaw(raw: String?): NegativeStockPolicy =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: WARN
    }
}

/**
 * Built-in and custom SMS presets sent automatically after a credit purchase.
 * Customers can inherit the store default preset or pick a specific preset in their profile.
 */
enum class CreditSmsPreset(
    val id: String,
    val label: String,
    val description: String,
    val defaultTemplate: String
) {
    STANDARD(
        id = "standard",
        label = "Standard",
        description = "Clear bill & updated balance summary",
        defaultTemplate = "Credit sale of {credit_amount} at {shop} (Bill {invoice}). Total due: {balance} (due {due_date}).{upi_link}"
    ),
    FRIENDLY(
        id = "friendly",
        label = "Friendly",
        description = "Warm thank-you with balance & due date",
        defaultTemplate = "Hi {customer}, thank you for shopping at {shop}! {credit_amount} added to your Khata (Bill {invoice}). Updated balance: {balance}, due by {due_date}.{upi_link}"
    ),
    FORMAL(
        id = "formal",
        label = "Formal Invoice",
        description = "Invoice total, credit amount & UPI details",
        defaultTemplate = "Dear {customer}, Invoice {invoice} at {shop}: Bill {bill_total}, Credit {credit_amount}. Closing Khata balance: {balance}. Due: {due_date}.{upi_link}"
    ),
    HINGLISH(
        id = "hinglish",
        label = "Hinglish",
        description = "Simple Hindi-English mix for local shops",
        defaultTemplate = "Namaste {customer} ji, {shop} bill {invoice}: {credit_amount} credit mein add hua. Kul baki: {balance} (due {due_date}).{upi_link} Dhanyawad!"
    ),
    CUSTOM(
        id = "custom",
        label = "Custom",
        description = "Your own custom credit purchase SMS",
        defaultTemplate = "Hello {customer}, {credit_amount} added on credit at {shop} (Ref: {invoice}). Total balance: {balance}.{upi_link}"
    );

    companion object {
        fun fromId(raw: String?): CreditSmsPreset =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: STANDARD

        fun findExact(raw: String?): CreditSmsPreset? {
            val clean = raw?.trim().orEmpty()
            if (clean.isEmpty()) return null
            return entries.firstOrNull { it.id.equals(clean, ignoreCase = true) }
        }
    }
}

/**
 * User-created custom SMS preset stored inside the existing `settings` KV table as JSON.
 */
data class CustomSmsPreset(
    val id: String,
    val label: String,
    val template: String
)

/**
 * Unified view of built-in and user-created credit SMS presets for pickers and editors.
 */
data class SmsPresetOption(
    val id: String,
    val label: String,
    val description: String,
    val template: String,
    val isBuiltIn: Boolean
)

/**
 * Describes a dynamic placeholder tag supported inside SMS / reminder / receipt templates.
 * Shared across editors and the in-app Help SMS Template Guide so docs never drift.
 */
data class SmsTemplateTag(
    val token: String,
    val label: String,
    val description: String,
    val example: String
)

/**
 * Store-level automation and feature preferences persisted inside the existing `settings`
 * key-value table (same pattern as FeatureFlags) so no extra schema table is needed.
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
    val templateReceipt: String = DEFAULT_RECEIPT_TEMPLATE,
    // Auto-SMS after credit purchase settings (enabled by default; disable globally or per customer)
    val autoCreditSmsEnabled: Boolean = true,
    val autoCreditSmsOnPartial: Boolean = true,
    val autoCreditSmsManualKhata: Boolean = true,
    val autoCreditSmsIncludeUpi: Boolean = true,
    val autoCreditSmsMinAmount: Double = 0.0,
    val defaultCreditSmsPresetId: String = CreditSmsPreset.STANDARD.id,
    val templateCreditStandard: String = CreditSmsPreset.STANDARD.defaultTemplate,
    val templateCreditFriendly: String = CreditSmsPreset.FRIENDLY.defaultTemplate,
    val templateCreditFormal: String = CreditSmsPreset.FORMAL.defaultTemplate,
    val templateCreditHinglish: String = CreditSmsPreset.HINGLISH.defaultTemplate,
    val templateCreditCustom: String = CreditSmsPreset.CUSTOM.defaultTemplate,
    val customCreditSmsPresetsJson: String = "[]",
    // Individual messaging service toggles
    val smsRemindersEnabled: Boolean = true,
    val smsPaymentReceiptEnabled: Boolean = true,
    val whatsappServiceEnabled: Boolean = true,
    val smsManualComposerEnabled: Boolean = true,
    val shareSheetServiceEnabled: Boolean = true,
    // Practical per-feature settings
    val receiptFooterNote: String = "",
    val posDefaultTaxInclusive: Boolean = false,
    val posLowStockThreshold: Int = 5,
    val khataDefaultDueDays: Int = 15,
    val restaurantDefaultGuests: Int = 2,
    val negativeStockPolicy: NegativeStockPolicy = NegativeStockPolicy.WARN
) {
    val hasValidUpi: Boolean
        get() = upiVpa.trim().let { it.contains('@') && it.length >= 5 && !it.contains(' ') }

    val defaultCreditSmsPreset: CreditSmsPreset
        get() = CreditSmsPreset.fromId(defaultCreditSmsPresetId)

    fun templateFor(tone: ReminderTone): String = when (tone) {
        ReminderTone.POLITE -> templatePolite.ifBlank { DEFAULT_POLITE_TEMPLATE }
        ReminderTone.FIRM -> templateFirm.ifBlank { DEFAULT_FIRM_TEMPLATE }
        ReminderTone.OVERDUE -> templateOverdue.ifBlank { DEFAULT_OVERDUE_TEMPLATE }
    }

    fun creditPresetTemplateFor(preset: CreditSmsPreset): String = when (preset) {
        CreditSmsPreset.STANDARD -> templateCreditStandard.ifBlank { CreditSmsPreset.STANDARD.defaultTemplate }
        CreditSmsPreset.FRIENDLY -> templateCreditFriendly.ifBlank { CreditSmsPreset.FRIENDLY.defaultTemplate }
        CreditSmsPreset.FORMAL -> templateCreditFormal.ifBlank { CreditSmsPreset.FORMAL.defaultTemplate }
        CreditSmsPreset.HINGLISH -> templateCreditHinglish.ifBlank { CreditSmsPreset.HINGLISH.defaultTemplate }
        CreditSmsPreset.CUSTOM -> templateCreditCustom.ifBlank { CreditSmsPreset.CUSTOM.defaultTemplate }
    }

    fun withCreditPresetTemplate(preset: CreditSmsPreset, template: String): AutomationSettings {
        val value = template.trim().ifBlank { preset.defaultTemplate }
        return when (preset) {
            CreditSmsPreset.STANDARD -> copy(templateCreditStandard = value)
            CreditSmsPreset.FRIENDLY -> copy(templateCreditFriendly = value)
            CreditSmsPreset.FORMAL -> copy(templateCreditFormal = value)
            CreditSmsPreset.HINGLISH -> copy(templateCreditHinglish = value)
            CreditSmsPreset.CUSTOM -> copy(templateCreditCustom = value)
        }
    }

    val customCreditSmsPresets: List<CustomSmsPreset>
        get() = decodeCustomPresets(customCreditSmsPresetsJson)

    fun allCreditSmsPresetOptions(): List<SmsPresetOption> {
        val builtIns = CreditSmsPreset.entries.map { preset ->
            SmsPresetOption(
                id = preset.id,
                label = preset.label,
                description = preset.description,
                template = creditPresetTemplateFor(preset),
                isBuiltIn = true
            )
        }
        val customs = customCreditSmsPresets.map { cp ->
            SmsPresetOption(
                id = cp.id,
                label = cp.label,
                description = "Custom preset",
                template = cp.template,
                isBuiltIn = false
            )
        }
        return builtIns + customs
    }

    fun resolveCreditSmsPresetOption(customerPresetId: String?): SmsPresetOption {
        val all = allCreditSmsPresetOptions()
        val clean = customerPresetId?.trim().orEmpty()
        if (clean.isNotEmpty()) {
            all.firstOrNull { it.id.equals(clean, ignoreCase = true) }?.let { return it }
        }
        return all.firstOrNull { it.id.equals(defaultCreditSmsPresetId, ignoreCase = true) }
            ?: all.first()
    }

    fun resolveCreditSmsPresetLabel(customerPresetId: String?): String =
        resolveCreditSmsPresetOption(customerPresetId).label

    fun resolveCreditSmsPreset(customerPresetId: String?): CreditSmsPreset =
        CreditSmsPreset.findExact(customerPresetId) ?: defaultCreditSmsPreset

    fun addOrUpdateCustomPreset(id: String?, label: String, template: String): AutomationSettings {
        val cleanLabel = label.trim().take(40)
        val cleanTemplate = stripInternalTokens(template.trim()).take(640)
        if (cleanLabel.isEmpty() || cleanTemplate.isEmpty()) return this
        val current = customCreditSmsPresets.toMutableList()
        val existingIdx = if (!id.isNullOrBlank()) {
            current.indexOfFirst { it.id.equals(id, ignoreCase = true) }
        } else -1
        if (existingIdx >= 0) {
            current[existingIdx] = current[existingIdx].copy(label = cleanLabel, template = cleanTemplate)
        } else if (current.size < MAX_CUSTOM_PRESETS) {
            val newId = "user_${UUID.randomUUID().toString().replace("-", "").take(8)}"
            current.add(CustomSmsPreset(id = newId, label = cleanLabel, template = cleanTemplate))
        }
        return copy(customCreditSmsPresetsJson = encodeCustomPresets(current))
    }

    fun deleteCustomPreset(id: String): AutomationSettings {
        val remaining = customCreditSmsPresets.filterNot { it.id.equals(id, ignoreCase = true) }
        val nextDefault = if (defaultCreditSmsPresetId.equals(id, ignoreCase = true)) {
            CreditSmsPreset.STANDARD.id
        } else {
            defaultCreditSmsPresetId
        }
        return copy(
            customCreditSmsPresetsJson = encodeCustomPresets(remaining),
            defaultCreditSmsPresetId = nextDefault
        )
    }

    fun shouldAutoSendCreditSms(
        creditAmount: Double,
        billTotal: Double,
        customerEnabled: Boolean,
        customerPhone: String,
        isManualKhataEntry: Boolean = false
    ): Boolean {
        if (!autoCreditSmsEnabled || !customerEnabled) return false
        if (isManualKhataEntry && !autoCreditSmsManualKhata) return false
        if (creditAmount <= 0.01) return false
        if (creditAmount + 0.001 < autoCreditSmsMinAmount.coerceAtLeast(0.0)) return false
        val isPartial = billTotal > 0.01 && creditAmount < billTotal - 0.01
        if (isPartial && !autoCreditSmsOnPartial) return false
        if (customerPhone.filter(Char::isDigit).length < 6) return false
        return true
    }

    fun renderCreditPurchaseMessage(
        presetId: String?,
        shopName: String,
        customerName: String,
        currencySymbol: String,
        invoiceNo: String,
        billTotal: Double,
        creditAmount: Double,
        totalBalance: Double,
        dueDateText: String,
        upiLink: String,
        customerCompany: String = "",
        shopPhone: String = "",
        customerCode: String = "",
        customerPhone: String = "",
        prevBalance: Double = -1.0,
        paidNow: Double = -1.0,
        dueDays: Int = -1,
        creditLimit: Double = 0.0,
        dateText: String = "",
        timeText: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val option = resolveCreditSmsPresetOption(presetId)
        val safeTotalBal = totalBalance.coerceAtLeast(0.0)
        val computedPrev = if (prevBalance >= 0.0) prevBalance else (safeTotalBal - creditAmount).coerceAtLeast(0.0)
        val computedPaidNow = if (paidNow >= 0.0) paidNow else (billTotal - creditAmount).coerceAtLeast(0.0)
        val billFmt = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, billTotal)
        val creditFmt = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, creditAmount)
        val balFmt = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, safeTotalBal)
        val prevBalFmt = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, computedPrev)
        val paidNowFmt = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, computedPaidNow)
        val limitFmt = if (creditLimit > 0.0) {
            com.example.core.util.NexusFormatters.formatMoney(currencySymbol, creditLimit)
        } else {
            "No limit"
        }
        val availCreditFmt = if (creditLimit > 0.0) {
            com.example.core.util.NexusFormatters.formatMoney(currencySymbol, (creditLimit - safeTotalBal).coerceAtLeast(0.0))
        } else {
            "Unlimited"
        }
        val resolvedDate = dateText.ifBlank { com.example.core.util.NexusFormatters.formatDateFull(nowMs) }
        val resolvedTime = timeText.ifBlank { com.example.core.util.NexusFormatters.formatTimeOnly(nowMs) }
        val resolvedDueDays = if (dueDays >= 0) dueDays.toString() else khataDefaultDueDays.toString()
        val upiBlock = if (autoCreditSmsIncludeUpi && upiLink.isNotBlank()) " Pay UPI: $upiLink" else ""
        val upiIdValue = if (autoCreditSmsIncludeUpi && hasValidUpi) upiVpa.trim() else ""
        return stripInternalTokens(option.template)
            .replace("{shop}", shopName.trim().ifBlank { "our store" })
            .replace("{shop_phone}", shopPhone.trim())
            .replace("{customer}", customerName.trim().ifBlank { "Customer" })
            .replace("{customer_code}", customerCode.trim())
            .replace("{customer_phone}", customerPhone.trim())
            .replace("{company}", customerCompany.trim())
            .replace("{invoice}", invoiceNo.trim().ifBlank { "Khata Entry" })
            .replace("{bill_total}", billFmt)
            .replace("{paid_now}", paidNowFmt)
            .replace("{credit_amount}", creditFmt)
            .replace("{amount}", creditFmt)
            .replace("{prev_balance}", prevBalFmt)
            .replace("{balance}", balFmt)
            .replace("{due_date}", dueDateText.ifBlank { "soon" })
            .replace("{due_days}", resolvedDueDays)
            .replace("{credit_limit}", limitFmt)
            .replace("{available_credit}", availCreditFmt)
            .replace("{date}", resolvedDate)
            .replace("{time}", resolvedTime)
            .replace("{upi_id}", upiIdValue)
            .replace("{upi_link}", upiBlock)
            .replace(Regex("[ ]{2,}"), " ")
            .trim()
    }

    fun renderReminderMessage(
        tone: ReminderTone,
        shopName: String,
        customerName: String,
        currencySymbol: String,
        amountDue: Double,
        dueDateText: String,
        upiLink: String,
        customerCompany: String = "",
        shopPhone: String = "",
        customerCode: String = "",
        customerPhone: String = "",
        creditLimit: Double = 0.0,
        overdueDays: Int = 0,
        dateText: String = "",
        timeText: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val safeDue = amountDue.coerceAtLeast(0.0)
        val formattedAmt = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, safeDue)
        val limitFmt = if (creditLimit > 0.0) {
            com.example.core.util.NexusFormatters.formatMoney(currencySymbol, creditLimit)
        } else {
            "No limit"
        }
        val availCreditFmt = if (creditLimit > 0.0) {
            com.example.core.util.NexusFormatters.formatMoney(currencySymbol, (creditLimit - safeDue).coerceAtLeast(0.0))
        } else {
            "Unlimited"
        }
        val resolvedDate = dateText.ifBlank { com.example.core.util.NexusFormatters.formatDateFull(nowMs) }
        val resolvedTime = timeText.ifBlank { com.example.core.util.NexusFormatters.formatTimeOnly(nowMs) }
        val upiBlock = if (upiLink.isNotBlank()) "\nPay via UPI: $upiLink" else ""
        val upiIdValue = if (hasValidUpi) upiVpa.trim() else ""
        return stripInternalTokens(templateFor(tone))
            .replace("{shop}", shopName.trim().ifBlank { "our store" })
            .replace("{shop_phone}", shopPhone.trim())
            .replace("{customer}", customerName.trim().ifBlank { "Customer" })
            .replace("{customer_code}", customerCode.trim())
            .replace("{customer_phone}", customerPhone.trim())
            .replace("{company}", customerCompany.trim())
            .replace("{amount}", formattedAmt)
            .replace("{balance}", formattedAmt)
            .replace("{due_date}", dueDateText.ifBlank { "at your earliest convenience" })
            .replace("{overdue_days}", overdueDays.coerceAtLeast(0).toString())
            .replace("{credit_limit}", limitFmt)
            .replace("{available_credit}", availCreditFmt)
            .replace("{date}", resolvedDate)
            .replace("{time}", resolvedTime)
            .replace("{upi_id}", upiIdValue)
            .replace("{upi_link}", upiBlock)
            .trim()
    }

    fun renderReceiptMessage(
        shopName: String,
        customerName: String,
        currencySymbol: String,
        amountPaid: Double,
        paymentMode: String,
        remainingBalance: Double,
        customerCompany: String = "",
        shopPhone: String = "",
        customerCode: String = "",
        customerPhone: String = "",
        prevBalance: Double = -1.0,
        dateText: String = "",
        timeText: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val safeRem = remainingBalance.coerceAtLeast(0.0)
        val computedPrev = if (prevBalance >= 0.0) prevBalance else (safeRem + amountPaid).coerceAtLeast(0.0)
        val paidFmt = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, amountPaid)
        val prevBalFmt = com.example.core.util.NexusFormatters.formatMoney(currencySymbol, computedPrev)
        val isSettled = safeRem <= 0.01
        val remFmt = if (isSettled) {
            "Settled (0.00)"
        } else {
            com.example.core.util.NexusFormatters.formatMoney(currencySymbol, safeRem)
        }
        val statusText = if (isSettled) "Cleared" else "Pending"
        val resolvedDate = dateText.ifBlank { com.example.core.util.NexusFormatters.formatDateFull(nowMs) }
        val resolvedTime = timeText.ifBlank { com.example.core.util.NexusFormatters.formatTimeOnly(nowMs) }
        return stripInternalTokens(templateReceipt.ifBlank { DEFAULT_RECEIPT_TEMPLATE })
            .replace("{shop}", shopName.trim().ifBlank { "our store" })
            .replace("{shop_phone}", shopPhone.trim())
            .replace("{customer}", customerName.trim().ifBlank { "Customer" })
            .replace("{customer_code}", customerCode.trim())
            .replace("{customer_phone}", customerPhone.trim())
            .replace("{company}", customerCompany.trim())
            .replace("{amount}", paidFmt)
            .replace("{mode}", paymentMode.ifBlank { "Payment" })
            .replace("{prev_balance}", prevBalFmt)
            .replace("{remaining}", remFmt)
            .replace("{balance_status}", statusText)
            .replace("{date}", resolvedDate)
            .replace("{time}", resolvedTime)
            .replace("{upi_id}", if (hasValidUpi) upiVpa.trim() else "")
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
        entry(orgId, KEY_TPL_RECEIPT, templateReceipt.trim().ifBlank { DEFAULT_RECEIPT_TEMPLATE }, nowMs),
        // Auto-credit SMS
        entry(orgId, KEY_AUTO_CREDIT_SMS_ENABLED, autoCreditSmsEnabled.toString(), nowMs),
        entry(orgId, KEY_AUTO_CREDIT_SMS_PARTIAL, autoCreditSmsOnPartial.toString(), nowMs),
        entry(orgId, KEY_AUTO_CREDIT_SMS_MANUAL, autoCreditSmsManualKhata.toString(), nowMs),
        entry(orgId, KEY_AUTO_CREDIT_SMS_UPI, autoCreditSmsIncludeUpi.toString(), nowMs),
        entry(orgId, KEY_AUTO_CREDIT_SMS_MIN_AMT, autoCreditSmsMinAmount.coerceAtLeast(0.0).toString(), nowMs),
        entry(orgId, KEY_DEFAULT_CREDIT_SMS_PRESET, defaultCreditSmsPreset.id, nowMs),
        entry(orgId, KEY_TPL_CREDIT_STANDARD, templateCreditStandard.trim().ifBlank { CreditSmsPreset.STANDARD.defaultTemplate }, nowMs),
        entry(orgId, KEY_TPL_CREDIT_FRIENDLY, templateCreditFriendly.trim().ifBlank { CreditSmsPreset.FRIENDLY.defaultTemplate }, nowMs),
        entry(orgId, KEY_TPL_CREDIT_FORMAL, templateCreditFormal.trim().ifBlank { CreditSmsPreset.FORMAL.defaultTemplate }, nowMs),
        entry(orgId, KEY_TPL_CREDIT_HINGLISH, templateCreditHinglish.trim().ifBlank { CreditSmsPreset.HINGLISH.defaultTemplate }, nowMs),
        entry(orgId, KEY_TPL_CREDIT_CUSTOM, templateCreditCustom.trim().ifBlank { CreditSmsPreset.CUSTOM.defaultTemplate }, nowMs),
        entry(orgId, KEY_CUSTOM_CREDIT_SMS_PRESETS_JSON, customCreditSmsPresetsJson.ifBlank { "[]" }, nowMs),
        // Individual messaging service toggles
        entry(orgId, KEY_SMS_REMINDERS_ENABLED, smsRemindersEnabled.toString(), nowMs),
        entry(orgId, KEY_SMS_PAYMENT_RECEIPT_ENABLED, smsPaymentReceiptEnabled.toString(), nowMs),
        entry(orgId, KEY_WHATSAPP_SERVICE_ENABLED, whatsappServiceEnabled.toString(), nowMs),
        entry(orgId, KEY_SMS_MANUAL_COMPOSER_ENABLED, smsManualComposerEnabled.toString(), nowMs),
        entry(orgId, KEY_SHARE_SHEET_SERVICE_ENABLED, shareSheetServiceEnabled.toString(), nowMs),
        // Per-feature store defaults
        entry(orgId, KEY_RECEIPT_FOOTER_NOTE, receiptFooterNote.trim().take(160), nowMs),
        entry(orgId, KEY_POS_DEFAULT_TAX_INCLUSIVE, posDefaultTaxInclusive.toString(), nowMs),
        entry(orgId, KEY_POS_LOW_STOCK_THRESHOLD, posLowStockThreshold.coerceIn(0, 9999).toString(), nowMs),
        entry(orgId, KEY_KHATA_DEFAULT_DUE_DAYS, khataDefaultDueDays.coerceIn(0, 365).toString(), nowMs),
        entry(orgId, KEY_RESTAURANT_DEFAULT_GUESTS, restaurantDefaultGuests.coerceIn(1, 50).toString(), nowMs),
        entry(orgId, KEY_NEGATIVE_STOCK_POLICY, negativeStockPolicy.name, nowMs)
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

        const val KEY_AUTO_CREDIT_SMS_ENABLED = "auto_credit_sms_enabled"
        const val KEY_AUTO_CREDIT_SMS_PARTIAL = "auto_credit_sms_partial"
        const val KEY_AUTO_CREDIT_SMS_MANUAL = "auto_credit_sms_manual_khata"
        const val KEY_AUTO_CREDIT_SMS_UPI = "auto_credit_sms_include_upi"
        const val KEY_AUTO_CREDIT_SMS_MIN_AMT = "auto_credit_sms_min_amount"
        const val KEY_DEFAULT_CREDIT_SMS_PRESET = "auto_credit_sms_default_preset"
        const val KEY_TPL_CREDIT_STANDARD = "auto_tpl_credit_standard"
        const val KEY_TPL_CREDIT_FRIENDLY = "auto_tpl_credit_friendly"
        const val KEY_TPL_CREDIT_FORMAL = "auto_tpl_credit_formal"
        const val KEY_TPL_CREDIT_HINGLISH = "auto_tpl_credit_hinglish"
        const val KEY_TPL_CREDIT_CUSTOM = "auto_tpl_credit_custom"
        const val KEY_CUSTOM_CREDIT_SMS_PRESETS_JSON = "auto_custom_credit_sms_presets_json"

        const val KEY_SMS_REMINDERS_ENABLED = "msg_sms_reminders_enabled"
        const val KEY_SMS_PAYMENT_RECEIPT_ENABLED = "msg_sms_payment_receipt_enabled"
        const val KEY_WHATSAPP_SERVICE_ENABLED = "msg_whatsapp_service_enabled"
        const val KEY_SMS_MANUAL_COMPOSER_ENABLED = "msg_sms_manual_composer_enabled"
        const val KEY_SHARE_SHEET_SERVICE_ENABLED = "msg_share_sheet_service_enabled"

        const val MAX_CUSTOM_PRESETS = 25

        const val KEY_RECEIPT_FOOTER_NOTE = "feature_receipt_footer_note"
        const val KEY_POS_DEFAULT_TAX_INCLUSIVE = "feature_pos_default_tax_inclusive"
        const val KEY_POS_LOW_STOCK_THRESHOLD = "feature_pos_low_stock_threshold"
        const val KEY_KHATA_DEFAULT_DUE_DAYS = "feature_khata_default_due_days"
        const val KEY_RESTAURANT_DEFAULT_GUESTS = "feature_restaurant_default_guests"
        const val KEY_NEGATIVE_STOCK_POLICY = "feature_negative_stock_policy"

        const val DEFAULT_POLITE_TEMPLATE =
            "Hello {customer}, friendly reminder from {shop}: your balance of {amount} is due ({due_date}).{upi_link}\nThank you!"

        const val DEFAULT_FIRM_TEMPLATE =
            "Dear {customer}, your account balance of {amount} with {shop} is pending ({due_date}). Please clear it soon.{upi_link}"

        const val DEFAULT_OVERDUE_TEMPLATE =
            "Overdue Notice from {shop}: Hello {customer}, {amount} is past due ({due_date}). Please pay immediately to avoid late fees.{upi_link}"

        const val DEFAULT_RECEIPT_TEMPLATE =
            "Thank you {customer}! {shop} received {amount} via {mode}. Remaining balance: {remaining}."

        val CREDIT_SALE_TAGS: List<SmsTemplateTag> = listOf(
            SmsTemplateTag("{customer}", "Customer Name", "Customer's full display name", "Rohan"),
            SmsTemplateTag("{company}", "Company", "Customer's company or workplace (blank if empty)", "Apex Textiles"),
            SmsTemplateTag("{customer_code}", "Customer ID", "Short Khata customer code", "CUST-104"),
            SmsTemplateTag("{customer_phone}", "Customer Phone", "Customer's saved phone number", "9876500111"),
            SmsTemplateTag("{shop}", "Shop Name", "Your store business name", "Nexus Mart"),
            SmsTemplateTag("{shop_phone}", "Shop Phone", "Your store contact phone number", "+91 98765 43210"),
            SmsTemplateTag("{invoice}", "Invoice No", "Receipt number or 'Khata Entry'", "INV-1042"),
            SmsTemplateTag("{bill_total}", "Bill Total", "Total amount of the bill", "₹1,200.00"),
            SmsTemplateTag("{paid_now}", "Paid Now", "Upfront cash/UPI/card paid on this bill", "₹400.00"),
            SmsTemplateTag("{credit_amount}", "Credit Added", "Amount added to Khata balance", "₹800.00"),
            SmsTemplateTag("{prev_balance}", "Previous Due", "Khata balance before this sale", "₹650.00"),
            SmsTemplateTag("{balance}", "Updated Balance", "New total Khata balance due", "₹1,450.00"),
            SmsTemplateTag("{due_date}", "Due Date", "Calculated payment due date", "15 Jan 2027"),
            SmsTemplateTag("{due_days}", "Credit Days", "Customer's allowed credit period in days", "15"),
            SmsTemplateTag("{credit_limit}", "Credit Limit", "Customer's max credit limit or 'No limit'", "₹15,000.00"),
            SmsTemplateTag("{available_credit}", "Available Credit", "Remaining credit allowance", "₹13,550.00"),
            SmsTemplateTag("{date}", "Date", "Date the sale was recorded", "28 Dec 2026"),
            SmsTemplateTag("{time}", "Time", "Time the sale was recorded", "07:35 AM"),
            SmsTemplateTag("{upi_id}", "UPI ID", "Short store UPI ID (compact, no link)", "myshop@okaxis"),
            SmsTemplateTag("{upi_link}", "UPI Link", "Clickable UPI payment link (when enabled)", "Pay UPI: upi://pay?...")
        )

        val REMINDER_TAGS: List<SmsTemplateTag> = listOf(
            SmsTemplateTag("{customer}", "Customer Name", "Customer's full display name", "Rohan"),
            SmsTemplateTag("{company}", "Company", "Customer's company or workplace", "Apex Textiles"),
            SmsTemplateTag("{customer_code}", "Customer ID", "Short Khata customer code", "CUST-104"),
            SmsTemplateTag("{customer_phone}", "Customer Phone", "Customer's saved phone number", "9876500111"),
            SmsTemplateTag("{shop}", "Shop Name", "Your store business name", "Nexus Mart"),
            SmsTemplateTag("{shop_phone}", "Shop Phone", "Your store contact phone number", "+91 98765 43210"),
            SmsTemplateTag("{amount}", "Amount Due", "Total unpaid Khata balance", "₹1,450.00"),
            SmsTemplateTag("{due_date}", "Due Status", "Due date or overdue status label", "7d overdue"),
            SmsTemplateTag("{overdue_days}", "Overdue Days", "Number of days the oldest due is open", "7"),
            SmsTemplateTag("{credit_limit}", "Credit Limit", "Customer's max credit limit", "₹15,000.00"),
            SmsTemplateTag("{available_credit}", "Available Credit", "Remaining credit allowance", "₹13,550.00"),
            SmsTemplateTag("{date}", "Date", "Current message date", "28 Dec 2026"),
            SmsTemplateTag("{time}", "Time", "Current message time", "07:35 AM"),
            SmsTemplateTag("{upi_id}", "UPI ID", "Short store UPI ID (compact)", "myshop@okaxis"),
            SmsTemplateTag("{upi_link}", "UPI Link", "Clickable UPI payment link", "Pay via UPI: upi://pay?...")
        )

        val RECEIPT_TAGS: List<SmsTemplateTag> = listOf(
            SmsTemplateTag("{customer}", "Customer Name", "Customer's full display name", "Rohan"),
            SmsTemplateTag("{company}", "Company", "Customer's company or workplace", "Apex Textiles"),
            SmsTemplateTag("{customer_code}", "Customer ID", "Short Khata customer code", "CUST-104"),
            SmsTemplateTag("{customer_phone}", "Customer Phone", "Customer's saved phone number", "9876500111"),
            SmsTemplateTag("{shop}", "Shop Name", "Your store business name", "Nexus Mart"),
            SmsTemplateTag("{shop_phone}", "Shop Phone", "Your store contact phone number", "+91 98765 43210"),
            SmsTemplateTag("{amount}", "Amount Paid", "Payment amount just received", "₹500.00"),
            SmsTemplateTag("{mode}", "Payment Mode", "Cash, UPI, Card, or Bank", "UPI"),
            SmsTemplateTag("{prev_balance}", "Previous Due", "Balance before this payment", "₹1,450.00"),
            SmsTemplateTag("{remaining}", "Remaining Due", "Updated balance or 'Settled (0.00)'", "₹950.00"),
            SmsTemplateTag("{balance_status}", "Balance Status", "'Cleared' when paid off, else 'Pending'", "Pending"),
            SmsTemplateTag("{date}", "Date", "Payment date", "28 Dec 2026"),
            SmsTemplateTag("{time}", "Time", "Payment time", "07:35 AM"),
            SmsTemplateTag("{upi_id}", "UPI ID", "Store UPI ID (if configured)", "myshop@okaxis")
        )

        fun fromSettings(settings: List<BusinessSettingEntity>): AutomationSettings {
            val map = settings.associate { it.settingKey to it.settingValue }
            return AutomationSettings(
                upiVpa = map[KEY_UPI_VPA].orEmpty(),
                upiPayeeName = map[KEY_UPI_PAYEE].orEmpty(),
                defaultCountryCode = map[KEY_COUNTRY_CODE]?.filter(Char::isDigit)?.ifBlank { "91" } ?: "91",
                overdueEnabled = map[KEY_OVERDUE_ENABLED]?.toBooleanStrictOrNull() ?: false,
                overdueMode = OverdueChargeMode.fromRaw(map[KEY_OVERDUE_MODE]),
                overdueFlatFee = map[KEY_OVERDUE_FLAT]?.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 50.0,
                overduePercentRate = map[KEY_OVERDUE_PERCENT]?.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 2.0,
                overdueGraceDays = map[KEY_OVERDUE_GRACE_DAYS]?.toIntOrNull()?.coerceAtLeast(0) ?: 3,
                overdueCycleDays = map[KEY_OVERDUE_CYCLE_DAYS]?.toIntOrNull()?.coerceAtLeast(1) ?: 30,
                overdueMaxCap = map[KEY_OVERDUE_MAX_CAP]?.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0,
                reminderCooldownHours = map[KEY_REMINDER_COOLDOWN_HRS]?.toIntOrNull()?.coerceIn(1, 720) ?: 24,
                templatePolite = map[KEY_TPL_POLITE].orEmpty().ifBlank { DEFAULT_POLITE_TEMPLATE },
                templateFirm = map[KEY_TPL_FIRM].orEmpty().ifBlank { DEFAULT_FIRM_TEMPLATE },
                templateOverdue = map[KEY_TPL_OVERDUE].orEmpty().ifBlank { DEFAULT_OVERDUE_TEMPLATE },
                templateReceipt = map[KEY_TPL_RECEIPT].orEmpty().ifBlank { DEFAULT_RECEIPT_TEMPLATE },
                autoCreditSmsEnabled = map[KEY_AUTO_CREDIT_SMS_ENABLED]?.toBooleanStrictOrNull() ?: true,
                autoCreditSmsOnPartial = map[KEY_AUTO_CREDIT_SMS_PARTIAL]?.toBooleanStrictOrNull() ?: true,
                autoCreditSmsManualKhata = map[KEY_AUTO_CREDIT_SMS_MANUAL]?.toBooleanStrictOrNull() ?: true,
                autoCreditSmsIncludeUpi = map[KEY_AUTO_CREDIT_SMS_UPI]?.toBooleanStrictOrNull() ?: true,
                autoCreditSmsMinAmount = map[KEY_AUTO_CREDIT_SMS_MIN_AMT]?.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0,
                defaultCreditSmsPresetId = map[KEY_DEFAULT_CREDIT_SMS_PRESET].orEmpty().ifBlank { CreditSmsPreset.STANDARD.id },
                templateCreditStandard = map[KEY_TPL_CREDIT_STANDARD].orEmpty().ifBlank { CreditSmsPreset.STANDARD.defaultTemplate },
                templateCreditFriendly = map[KEY_TPL_CREDIT_FRIENDLY].orEmpty().ifBlank { CreditSmsPreset.FRIENDLY.defaultTemplate },
                templateCreditFormal = map[KEY_TPL_CREDIT_FORMAL].orEmpty().ifBlank { CreditSmsPreset.FORMAL.defaultTemplate },
                templateCreditHinglish = map[KEY_TPL_CREDIT_HINGLISH].orEmpty().ifBlank { CreditSmsPreset.HINGLISH.defaultTemplate },
                templateCreditCustom = map[KEY_TPL_CREDIT_CUSTOM].orEmpty().ifBlank { CreditSmsPreset.CUSTOM.defaultTemplate },
                customCreditSmsPresetsJson = map[KEY_CUSTOM_CREDIT_SMS_PRESETS_JSON].orEmpty().ifBlank { "[]" },
                smsRemindersEnabled = map[KEY_SMS_REMINDERS_ENABLED]?.toBooleanStrictOrNull() ?: true,
                smsPaymentReceiptEnabled = map[KEY_SMS_PAYMENT_RECEIPT_ENABLED]?.toBooleanStrictOrNull() ?: true,
                whatsappServiceEnabled = map[KEY_WHATSAPP_SERVICE_ENABLED]?.toBooleanStrictOrNull() ?: true,
                smsManualComposerEnabled = map[KEY_SMS_MANUAL_COMPOSER_ENABLED]?.toBooleanStrictOrNull() ?: true,
                shareSheetServiceEnabled = map[KEY_SHARE_SHEET_SERVICE_ENABLED]?.toBooleanStrictOrNull() ?: true,
                receiptFooterNote = map[KEY_RECEIPT_FOOTER_NOTE].orEmpty(),
                posDefaultTaxInclusive = map[KEY_POS_DEFAULT_TAX_INCLUSIVE]?.toBooleanStrictOrNull() ?: false,
                posLowStockThreshold = map[KEY_POS_LOW_STOCK_THRESHOLD]?.toIntOrNull()?.coerceIn(0, 9999) ?: 5,
                khataDefaultDueDays = map[KEY_KHATA_DEFAULT_DUE_DAYS]?.toIntOrNull()?.coerceIn(0, 365) ?: 15,
                restaurantDefaultGuests = map[KEY_RESTAURANT_DEFAULT_GUESTS]?.toIntOrNull()?.coerceIn(1, 50) ?: 2,
                negativeStockPolicy = NegativeStockPolicy.fromRaw(map[KEY_NEGATIVE_STOCK_POLICY])
            )
        }

        /**
         * Defensively removes any internal-only identity title placeholder so it can never be sent in SMS/messages.
         */
        fun stripInternalTokens(template: String): String =
            template
                .replace(Regex("\\{identity_title\\}|\\{identity\\}", RegexOption.IGNORE_CASE), "")

        fun decodeCustomPresets(rawJson: String?): List<CustomSmsPreset> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until minOf(arr.length(), MAX_CUSTOM_PRESETS)) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val label = obj.optString("label").trim()
                        val template = obj.optString("template").trim()
                        if (id.isNotEmpty() && label.isNotEmpty() && template.isNotEmpty()) {
                            add(CustomSmsPreset(id = id, label = label, template = stripInternalTokens(template)))
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun encodeCustomPresets(presets: List<CustomSmsPreset>): String {
            val arr = JSONArray()
            presets.take(MAX_CUSTOM_PRESETS).forEach { preset ->
                arr.put(
                    JSONObject()
                        .put("id", preset.id)
                        .put("label", preset.label.take(40))
                        .put("template", stripInternalTokens(preset.template).take(640))
                )
            }
            return arr.toString()
        }
    }
}
