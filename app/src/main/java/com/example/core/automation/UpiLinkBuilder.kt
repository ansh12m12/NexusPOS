package com.example.core.automation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Generates standard NPCI UPI deep-links (`upi://pay?...`) compatible with
 * Google Pay, PhonePe, Paytm, BHIM, and all UPI apps with zero gateway fees.
 */
object UpiLinkBuilder {
    private val VPA_REGEX = Regex("^[a-zA-Z0-9._-]+@[a-zA-Z0-9.-]{2,}$")

    fun isValidVpa(raw: String): Boolean {
        val vpa = raw.trim()
        return vpa.length >= 5 && VPA_REGEX.matches(vpa)
    }

    fun buildPayUri(
        vpa: String,
        payeeName: String,
        amount: Double,
        currencyCode: String = "INR",
        note: String = ""
    ): String {
        val cleanVpa = vpa.trim()
        if (!isValidVpa(cleanVpa) || !amount.isFinite() || amount <= 0.0) return ""
        val cleanName = payeeName.trim().ifBlank { "Store" }.take(60)
        val formattedAmt = com.example.core.util.NexusFormatters.formatDecimal2(amount)
        val cleanCu = currencyCode.trim().uppercase(Locale.US).ifBlank { "INR" }
        val cleanNote = note.trim().take(50)

        val sb = StringBuilder("upi://pay?")
        // Keep literal '@' in pa= per NPCI UPI intent spec; percent-encoding '@' as '%40'
        // causes strict validation rejections in several Indian UPI apps.
        sb.append("pa=").append(cleanVpa)
        sb.append("&pn=").append(encode(cleanName))
        sb.append("&am=").append(formattedAmt)
        sb.append("&cu=").append(encode(cleanCu))
        if (cleanNote.isNotBlank()) {
            sb.append("&tn=").append(encode(cleanNote))
        }
        return sb.toString()
    }

    fun buildPaymentIntent(upiLink: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(upiLink.trim()))

    fun openPaymentApp(context: Context, upiLink: String): Result<Unit> = runCatching {
        val trimmed = upiLink.trim()
        require(trimmed.startsWith("upi://pay?")) { "Invalid UPI payment link." }
        val intent = buildPaymentIntent(trimmed)
        val resolved = context.packageManager.queryIntentActivities(intent, 0)
        if (resolved.isEmpty()) {
            throw ActivityNotFoundException(
                "No UPI payment app found on this device. Install Google Pay, PhonePe, Paytm, or BHIM."
            )
        }
        val chooser = Intent.createChooser(intent, "Open UPI Payment App")
        if (context !is Activity) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}
