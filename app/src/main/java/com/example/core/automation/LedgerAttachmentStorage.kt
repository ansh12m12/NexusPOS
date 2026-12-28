package com.example.core.automation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.core.diagnostics.AppErrorLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

/**
 * Copies user-selected bill/receipt photos from Android's zero-permission Photo Picker
 * into app-private internal storage so ledger attachments stay crisp and readable across restarts.
 */
object LedgerAttachmentStorage {
    private const val DIR_NAME = "ledger_attachments"
    private const val MAX_DIM_PX = 1280
    private const val JPEG_QUALITY = 85

    suspend fun saveFromUri(
        context: Context,
        sourceUri: Uri,
        ownerKey: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
            val safeKey = ownerKey.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "entry" }
            val destFile = File(dir, "${safeKey}_${UUID.randomUUID().toString().take(8)}.jpg")

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            } ?: error("Could not read selected attachment.")

            val origMax = max(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (origMax > 0 && origMax / sampleSize > MAX_DIM_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: error("Unable to decode selected image.")

            val scaled = scaleDownIfNeeded(decoded, MAX_DIM_PX)
            try {
                val compressed = FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                }
                if (!compressed) {
                    destFile.delete()
                    error("Failed to save selected attachment.")
                }
            } catch (e: Exception) {
                destFile.delete()
                throw e
            } finally {
                if (scaled !== decoded) decoded.recycle()
                scaled.recycle()
            }

            destFile.absolutePath
        }
    }

    fun deleteIfInternal(context: Context, path: String) {
        if (path.isBlank()) return
        try {
            val dir = File(context.filesDir, DIR_NAME).canonicalFile
            val file = File(path).canonicalFile
            val dirPrefix = dir.path.trimEnd(File.separatorChar) + File.separator
            if (file.path.startsWith(dirPrefix) && file.exists()) {
                file.delete()
            }
        } catch (e: Exception) {
            AppErrorLogger.logWarning("STORAGE", "Failed to delete cached ledger attachment", "LedgerAttachmentStorage", e)
        }
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxDim || largest <= 0) return src
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
}
