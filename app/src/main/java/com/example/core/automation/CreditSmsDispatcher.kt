package com.example.core.automation

import android.content.Context
import com.example.core.config.AutomationSettings
import com.example.core.database.CustomerEntity
import com.example.core.database.OrganisationEntity
import com.example.core.util.NexusFormatters
import java.util.Locale

sealed class CreditSmsAttempt {
    data class Skipped(val reason: String) : CreditSmsAttempt()
    data class Dispatched(
        val presetLabel: String,
        val message: String,
        val upiLink: String,
        val partCount: Int
    ) : CreditSmsAttempt()
    data class NeedsPermission(
        val message: String,
        val upiLink: String,
        val userHint: String
    ) : CreditSmsAttempt()
    data class Failed(
        val message: String,
        val upiLink: String,
        val reason: String
    ) : CreditSmsAttempt()
}

/**
 * Sends automatic SMS notifications after a credit purchase (POS checkout or manual Khata debit),
 * honouring both store-wide automation toggles and per-customer opt-in / preset preferences.
 * Logs honest SENDING / SENT / DELIVERED / FAILED / PERMISSION_REQUIRED statuses via callbacks.
 */
object CreditSmsDispatcher {

    fun formatDueDate(createdAtMs: Long, dueDays: Int): String {
        val dueMs = createdAtMs + dueDays.coerceAtLeast(0).toLong() * 86_400_000L
        return NexusFormatters.formatDateFull(dueMs)
    }

    fun currencySymbolFor(currencyCode: String): String = when (currencyCode.uppercase(Locale.US)) {
        "INR" -> "₹"
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "AED" -> "AED "
        else -> "${currencyCode.uppercase(Locale.US)} "
    }

    suspend fun maybeDispatchAfterCreditPurchase(
        context: Context,
        org: OrganisationEntity,
        customer: CustomerEntity,
        settings: AutomationSettings,
        invoiceNo: String,
        billTotal: Double,
        creditAmount: Double,
        newTotalBalance: Double,
        isManualKhataEntry: Boolean = false,
        createdAtMs: Long = System.currentTimeMillis(),
        onLogReminder: suspend (
            customer: CustomerEntity,
            amountDue: Double,
            message: String,
            channel: String,
            upiLink: String,
            status: String,
            errorDetail: String
        ) -> String?,
        onUpdateStatus: (reminderId: String, status: String, errorDetail: String) -> Unit,
        onShowMessage: (String) -> Unit
    ): CreditSmsAttempt {
        if (!settings.autoCreditSmsEnabled) return CreditSmsAttempt.Skipped("Global auto-SMS off")
        if (!customer.autoCreditSmsEnabled) return CreditSmsAttempt.Skipped("Disabled for ${customer.name}")
        if (isManualKhataEntry && !settings.autoCreditSmsManualKhata) {
            return CreditSmsAttempt.Skipped("Manual Khata auto-SMS off")
        }
        if (!creditAmount.isFinite() || !billTotal.isFinite() || !newTotalBalance.isFinite()) {
            return CreditSmsAttempt.Skipped("Invalid numeric amount")
        }
        if (creditAmount <= 0.01) return CreditSmsAttempt.Skipped("No credit tender")
        if (!settings.shouldAutoSendCreditSms(
                creditAmount = creditAmount,
                billTotal = billTotal,
                customerEnabled = customer.autoCreditSmsEnabled,
                customerPhone = customer.phone,
                isManualKhataEntry = isManualKhataEntry
            )
        ) {
            val isPartial = billTotal > 0.01 && creditAmount < billTotal - 0.01
            val reason = when {
                isPartial && !settings.autoCreditSmsOnPartial -> "Partial credit SMS disabled"
                creditAmount + 0.001 < settings.autoCreditSmsMinAmount -> "Below minimum amount"
                customer.phone.filter(Char::isDigit).length < 6 -> "No valid phone number"
                else -> "Skipped by rule"
            }
            return CreditSmsAttempt.Skipped(reason)
        }

        val presetLabel = settings.resolveCreditSmsPresetLabel(customer.creditSmsPresetId)
        val currencySymbol = currencySymbolFor(org.currencyCode)
        val dueDateText = formatDueDate(createdAtMs, customer.defaultDueDays)
        val upiAmount = newTotalBalance.coerceAtLeast(creditAmount).coerceAtLeast(0.0)
        val upiLink = if (settings.autoCreditSmsIncludeUpi && settings.hasValidUpi && upiAmount > 0.0) {
            UpiLinkBuilder.buildPayUri(
                vpa = settings.upiVpa,
                payeeName = settings.upiPayeeName.ifBlank { org.businessName },
                amount = upiAmount,
                currencyCode = org.currencyCode,
                note = invoiceNo.ifBlank { "Khata due" }
            )
        } else {
            ""
        }

        val rendered = settings.renderCreditPurchaseMessage(
            presetId = customer.creditSmsPresetId,
            shopName = org.businessName,
            customerName = customer.name,
            currencySymbol = currencySymbol,
            invoiceNo = invoiceNo,
            billTotal = billTotal,
            creditAmount = creditAmount,
            totalBalance = newTotalBalance,
            dueDateText = dueDateText,
            upiLink = upiLink,
            customerCompany = customer.companyName,
            shopPhone = org.phone,
            customerCode = customer.customerCode,
            customerPhone = customer.phone,
            dueDays = customer.defaultDueDays,
            creditLimit = customer.creditLimit,
            nowMs = createdAtMs
        )

        val reminderId = onLogReminder(
            customer,
            upiAmount,
            rendered,
            "SMS_AUTO",
            upiLink,
            "SENDING",
            ""
        )

        return when (
            val result = MessageDispatcher.sendSmsBackground(
                context = context,
                phone = customer.phone,
                message = rendered,
                defaultCountryCode = settings.defaultCountryCode,
                onSentResult = { ok, err ->
                    if (reminderId != null) {
                        onUpdateStatus(reminderId, if (ok) "SENT" else "FAILED", err)
                    }
                    if (!ok && err.isNotBlank()) {
                        onShowMessage("Auto SMS to ${customer.name} failed: $err")
                    }
                },
                onDelivered = {
                    if (reminderId != null) {
                        onUpdateStatus(reminderId, "DELIVERED", "")
                    }
                }
            )
        ) {
            is SmsDispatchResult.Dispatched -> {
                onShowMessage("Auto SMS sent to ${customer.name} ($presetLabel)")
                CreditSmsAttempt.Dispatched(presetLabel, rendered, upiLink, result.partCount)
            }
            is SmsDispatchResult.PermissionRequired -> {
                if (reminderId != null) {
                    onUpdateStatus(reminderId, "FAILED", result.message)
                }
                onShowMessage("Grant SMS permission in Settings to auto-send credit SMS.")
                CreditSmsAttempt.NeedsPermission(rendered, upiLink, result.message)
            }
            is SmsDispatchResult.NoTelephony -> {
                if (reminderId != null) {
                    onUpdateStatus(reminderId, "FAILED", result.message)
                }
                onShowMessage("Auto SMS skipped: ${result.message}")
                CreditSmsAttempt.Failed(rendered, upiLink, result.message)
            }
            is SmsDispatchResult.Failed -> {
                if (reminderId != null) {
                    onUpdateStatus(reminderId, "FAILED", result.reason)
                }
                onShowMessage("Auto SMS failed: ${result.reason}")
                CreditSmsAttempt.Failed(rendered, upiLink, result.reason)
            }
        }
    }
}
