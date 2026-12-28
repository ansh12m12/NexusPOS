package com.example.core.automation

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.example.core.diagnostics.AppErrorLogger
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

sealed class SmsDispatchResult {
    data class Dispatched(val partCount: Int) : SmsDispatchResult()
    data class PermissionRequired(val message: String) : SmsDispatchResult()
    data class NoTelephony(val message: String) : SmsDispatchResult()
    data class Failed(val reason: String) : SmsDispatchResult()
}

/**
 * Handles zero-cost outgoing communication:
 * 1. Silent background SMS via Android `SmsManager` (`SEND_SMS`) with real sent/delivered callbacks.
 * 2. WhatsApp / WhatsApp Business pre-filled deep-links (`https://wa.me/...`).
 * 3. Standard Android Share Sheet & pre-filled SMS composer fallback.
 */
object MessageDispatcher {
    private const val ACTION_SMS_SENT = "com.example.nexuspos.SMS_SENT"
    private const val ACTION_SMS_DELIVERED = "com.example.nexuspos.SMS_DELIVERED"

    fun hasSendSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    fun hasTelephony(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)

    /**
     * Normalizes a raw phone number to digits suitable for `wa.me/<digits>`.
     * Prepends [defaultCountryCode] for 10-digit local numbers.
     */
    fun formatInternationalDigits(rawPhone: String, defaultCountryCode: String = "91"): String {
        val digits = rawPhone.filter(Char::isDigit).trimStart('0')
        if (digits.isBlank()) return ""
        val cc = defaultCountryCode.filter(Char::isDigit).ifBlank { "91" }
        return if (digits.length == 10 && !digits.startsWith(cc)) cc + digits else digits
    }

    /**
     * Sends an SMS silently in the background without opening the SMS app.
     * Registers short-lived sent/delivered receivers that invoke [onSentResult] and [onDelivered].
     */
    fun sendSmsBackground(
        context: Context,
        phone: String,
        message: String,
        defaultCountryCode: String = "91",
        onSentResult: (Boolean, String) -> Unit = { _, _ -> },
        onDelivered: () -> Unit = {}
    ): SmsDispatchResult {
        val cleanPhone = phone.trim().filter { it.isDigit() || it == '+' }
        if (cleanPhone.filter(Char::isDigit).length < 6) {
            return SmsDispatchResult.Failed("Invalid mobile number.")
        }
        if (message.isBlank()) {
            return SmsDispatchResult.Failed("Message is empty.")
        }
        if (!hasSendSmsPermission(context)) {
            return SmsDispatchResult.PermissionRequired("SMS permission is required for background sending.")
        }
        if (!hasTelephony(context)) {
            return SmsDispatchResult.NoTelephony("This device does not support cellular SMS.")
        }

        val target = if (cleanPhone.startsWith("+")) cleanPhone else {
            val intl = formatInternationalDigits(cleanPhone, defaultCountryCode)
            if (intl.length > 10) "+$intl" else cleanPhone
        }

        return try {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            } ?: return SmsDispatchResult.NoTelephony("SMS service unavailable on this device.")

            val appCtx = context.applicationContext
            val reqId = UUID.randomUUID().toString().take(8)
            val sentAction = "${ACTION_SMS_SENT}_$reqId"
            val delivAction = "${ACTION_SMS_DELIVERED}_$reqId"
            val parts = smsManager.divideMessage(message)

            val partCount = parts.size.coerceAtLeast(1)
            val pendingFlags = PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            val remainingSent = AtomicInteger(partCount)
            val anySentError = AtomicBoolean(false)
            val firstSentError = AtomicReference("")
            val remainingDeliv = AtomicInteger(partCount)
            val allDelivOk = AtomicBoolean(true)

            val sentReceiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val partErr = when (resultCode) {
                        Activity.RESULT_OK -> ""
                        SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "Carrier send failure"
                        SmsManager.RESULT_ERROR_NO_SERVICE -> "No cellular service"
                        SmsManager.RESULT_ERROR_RADIO_OFF -> "Airplane mode / radio off"
                        SmsManager.RESULT_ERROR_NULL_PDU -> "Invalid SMS payload"
                        else -> "SMS failed (code $resultCode)"
                    }
                    if (partErr.isNotEmpty()) {
                        anySentError.set(true)
                        firstSentError.compareAndSet("", partErr)
                    }
                    if (remainingSent.decrementAndGet() <= 0) {
                        try {
                            appCtx.unregisterReceiver(this)
                        } catch (e: Exception) {
                            AppErrorLogger.logWarning("SMS", "Failed to unregister SMS sent receiver", "MessageDispatcher", e)
                        }
                        if (anySentError.get()) {
                            onSentResult(false, firstSentError.get().ifBlank { "SMS send failed" })
                        } else {
                            onSentResult(true, "")
                        }
                    }
                }
            }
            val delivReceiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    if (resultCode != Activity.RESULT_OK) {
                        allDelivOk.set(false)
                    }
                    if (remainingDeliv.decrementAndGet() <= 0) {
                        try {
                            appCtx.unregisterReceiver(this)
                        } catch (e: Exception) {
                            AppErrorLogger.logWarning("SMS", "Failed to unregister SMS delivery receiver", "MessageDispatcher", e)
                        }
                        if (allDelivOk.get()) onDelivered()
                    }
                }
            }

            ContextCompat.registerReceiver(
                appCtx,
                sentReceiver,
                IntentFilter(sentAction),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            ContextCompat.registerReceiver(
                appCtx,
                delivReceiver,
                IntentFilter(delivAction),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            try {
                if (parts.size > 1) {
                    val sentIntents = ArrayList<PendingIntent>(parts.size)
                    val delivIntents = ArrayList<PendingIntent>(parts.size)
                    parts.indices.forEach { idx ->
                        sentIntents.add(
                            PendingIntent.getBroadcast(appCtx, reqId.hashCode() + idx, Intent(sentAction).setPackage(appCtx.packageName), pendingFlags)
                        )
                        delivIntents.add(
                            PendingIntent.getBroadcast(appCtx, reqId.hashCode() + 100 + idx, Intent(delivAction).setPackage(appCtx.packageName), pendingFlags)
                        )
                    }
                    smsManager.sendMultipartTextMessage(target, null, parts, sentIntents, delivIntents)
                } else {
                    val sentPi = PendingIntent.getBroadcast(appCtx, reqId.hashCode(), Intent(sentAction).setPackage(appCtx.packageName), pendingFlags)
                    val delivPi = PendingIntent.getBroadcast(appCtx, reqId.hashCode() + 100, Intent(delivAction).setPackage(appCtx.packageName), pendingFlags)
                    smsManager.sendTextMessage(target, null, message, sentPi, delivPi)
                }
            } catch (sendErr: Exception) {
                runCatching { appCtx.unregisterReceiver(sentReceiver) }
                runCatching { appCtx.unregisterReceiver(delivReceiver) }
                throw sendErr
            }
            SmsDispatchResult.Dispatched(partCount)
        } catch (e: SecurityException) {
            SmsDispatchResult.PermissionRequired("SMS permission denied.")
        } catch (e: Exception) {
            SmsDispatchResult.Failed(e.message ?: "Unable to send SMS.")
        }
    }

    /**
     * Opens WhatsApp (or WhatsApp Business) directly to the recipient with pre-filled text.
     * Falls back to Android Share Sheet if WhatsApp is not installed or no phone is provided.
     */
    fun openWhatsApp(
        context: Context,
        phone: String,
        message: String,
        defaultCountryCode: String = "91"
    ): Boolean {
        val encodedText = URLEncoder.encode(message, StandardCharsets.UTF_8.name()).replace("+", "%20")
        val intlDigits = formatInternationalDigits(phone, defaultCountryCode)
        val pm = context.packageManager

        val installedWaPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }

        return try {
            if (intlDigits.length >= 8) {
                val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$intlDigits?text=$encodedText")).apply {
                    if (installedWaPkg != null) setPackage(installedWaPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(waIntent)
                true
            } else if (installedWaPkg != null) {
                val directShare = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(installedWaPkg)
                    putExtra(Intent.EXTRA_TEXT, message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(directShare)
                true
            } else {
                openShareSheet(context, message, "Send via WhatsApp")
            }
        } catch (e: Exception) {
            AppErrorLogger.logWarning("WHATSAPP", "Failed to launch WhatsApp; falling back to share sheet", "MessageDispatcher", e)
            openShareSheet(context, message, "Send Message")
        }
    }

    fun openSmsComposerFallback(
        context: Context,
        phone: String,
        message: String
    ): Boolean {
        return try {
            val clean = phone.trim().filter { it.isDigit() || it == '+' }
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$clean")).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            AppErrorLogger.logWarning("SMS", "Failed to launch SMS composer; falling back to share sheet", "MessageDispatcher", e)
            openShareSheet(context, message, "Send SMS")
        }
    }

    fun openShareSheet(
        context: Context,
        message: String,
        chooserTitle: String = "Share Message"
    ): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            AppErrorLogger.logWarning("SHARE", "Failed to launch Android share sheet", "MessageDispatcher", e)
            false
        }
    }
}
