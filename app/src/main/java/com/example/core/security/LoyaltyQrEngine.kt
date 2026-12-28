package com.example.core.security

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.core.diagnostics.AppErrorLogger
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Offline-verifiable opaque HMAC-SHA256 QR token generator and verifier.
 * Format: NPOS1.<tokenId>.<hmacHex24> — zero customer PII inside the QR code.
 */
object LoyaltyQrEngine {
    const val QR_PREFIX = "NPOS1."
    private const val TAG_HEX_LEN = 24 // 96-bit HMAC tag
    private const val TOKEN_BYTES = 8
    private const val SECRET_BYTES = 32
    private val random = SecureRandom()

    fun generateSecretHex(): String {
        val bytes = ByteArray(SECRET_BYTES)
        random.nextBytes(bytes)
        return bytes.toHex()
    }

    fun generateTokenId(): String {
        val bytes = ByteArray(TOKEN_BYTES)
        random.nextBytes(bytes)
        return bytes.toHex().uppercase()
    }

    fun signPayload(orgId: String, tokenId: String, secretHex: String): String {
        require(orgId.isNotBlank() && tokenId.isNotBlank() && secretHex.isNotBlank()) {
            "Loyalty QR signing requires non-blank orgId, tokenId, and secret."
        }
        val tag = computeTagHex(orgId, tokenId, secretHex)
        return "$QR_PREFIX$tokenId.$tag"
    }

    fun isLoyaltyQr(raw: String): Boolean = raw.trim().startsWith(QR_PREFIX)

    fun extractTokenId(raw: String): String? {
        val clean = raw.trim()
        if (!clean.startsWith(QR_PREFIX)) return null
        val parts = clean.removePrefix(QR_PREFIX).split(".")
        if (parts.size != 2) return null
        val tokenId = parts[0]
        val tag = parts[1]
        if (tokenId.isBlank() || tag.length != TAG_HEX_LEN) return null
        return tokenId
    }

    fun verifyPayload(orgId: String, raw: String, secretHex: String): Boolean {
        if (orgId.isBlank() || secretHex.isBlank()) return false
        val clean = raw.trim()
        if (!clean.startsWith(QR_PREFIX)) return false
        val parts = clean.removePrefix(QR_PREFIX).split(".")
        if (parts.size != 2) return false
        val tokenId = parts[0]
        val providedTag = parts[1].lowercase()
        if (tokenId.isBlank() || providedTag.length != TAG_HEX_LEN) return false
        val expectedTag = computeTagHex(orgId, tokenId, secretHex).lowercase()
        return MessageDigest.isEqual(
            expectedTag.toByteArray(StandardCharsets.US_ASCII),
            providedTag.toByteArray(StandardCharsets.US_ASCII)
        )
    }

    private fun computeTagHex(orgId: String, tokenId: String, secretHex: String): String {
        val keyBytes = hexToBytes(secretHex)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA256"))
        val msg = "$orgId:$tokenId".toByteArray(StandardCharsets.UTF_8)
        return mac.doFinal(msg).toHex().take(TAG_HEX_LEN)
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        return try {
            val matrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        } catch (e: Exception) {
            AppErrorLogger.logWarning("LOYALTY", "Failed to encode loyalty QR bitmap", "LoyaltyQrEngine", e)
            null
        }
    }

    fun renderPrintableCardPng(
        businessName: String,
        customerName: String,
        cardNumber: String,
        tierLabel: String,
        qrPayload: String
    ): Bitmap {
        val width = 900
        val height = 560
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(8, 111, 82) }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(16, 148, 110) }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(230, 245, 240)
            textSize = 26f
        }
        val darkBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 30, 40)
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(90, 105, 120)
            textSize = 24f
        }

        canvas.drawRoundRect(RectF(24f, 24f, width - 24f, height - 24f), 32f, 32f, bgPaint)
        canvas.drawRoundRect(RectF(24f, 170f, width - 24f, height - 24f), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(RectF(620f, 52f, width - 54f, 118f), 30f, 30f, accentPaint)

        canvas.drawText(businessName.take(22), 56f, 100f, whiteBold)
        canvas.drawText("LOYALTY MEMBER", 56f, 140f, whiteText)
        canvas.drawText(tierLabel.uppercase(), 652f, 95f, Paint(whiteText).apply { typeface = Typeface.DEFAULT_BOLD })

        canvas.drawText(customerName.take(24), 56f, 270f, darkBold)
        canvas.drawText("Card: $cardNumber", 56f, 320f, mutedText)
        canvas.drawText("Scan at counter to earn", 56f, 390f, mutedText)
        canvas.drawText("& redeem loyalty points.", 56f, 424f, mutedText)
        canvas.drawText("Offline-verified opaque QR", 56f, 490f, Paint(mutedText).apply { textSize = 19f })

        val qr = generateQrBitmap(qrPayload, 290)
        if (qr != null) {
            canvas.drawBitmap(qr, 545f, 210f, null)
        }
        return bmp
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        if (clean.length % 2 != 0) return clean.toByteArray(StandardCharsets.UTF_8)
        return try {
            ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (e: Exception) {
            AppErrorLogger.logWarning("LOYALTY", "Invalid hex key in loyalty QR engine; falling back to UTF-8 bytes", "LoyaltyQrEngine", e)
            clean.toByteArray(StandardCharsets.UTF_8)
        }
    }
}
