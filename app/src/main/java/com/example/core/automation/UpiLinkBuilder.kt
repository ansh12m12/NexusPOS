package com.example.core.automation

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Generates standard NPCI UPI deep-links (`upi://pay?...`) compatible with
 * Google Pay, PhonePe, Paytm, BHIM, and all UPI apps with zero gateway fees.
 */
object UpiLinkBuilder {
    fun isValidVpa(raw: String): Boolean {
        val vpa = raw.trim()
        if (vpa.length < 5 || vpa.contains(' ')) return false
        val parts = vpa.split('@')
        return parts.size == 2 && parts[0].isNotBlank() && parts[1].length >= 2
    }

    fun buildPayUri(
        vpa: String,
        payeeName: String,
        amount: Double,
        currencyCode: String = "INR",
        note: String = ""
    ): String {
        val cleanVpa = vpa.trim()
        if (!isValidVpa(cleanVpa) || amount <= 0.0) return ""
        val cleanName = payeeName.trim().ifBlank { "Store" }.take(60)
        val formattedAmt = String.format(Locale.US, "%.2f", amount)
        val cleanCu = currencyCode.trim().uppercase().ifBlank { "INR" }
        val cleanNote = note.trim().take(50)

        val sb = StringBuilder("upi://pay?")
        sb.append("pa=").append(encode(cleanVpa))
        sb.append("&pn=").append(encode(cleanName))
        sb.append("&am=").append(encode(formattedAmt))
        sb.append("&cu=").append(encode(cleanCu))
        if (cleanNote.isNotBlank()) {
            sb.append("&tn=").append(encode(cleanNote))
        }
        return sb.toString()
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}
