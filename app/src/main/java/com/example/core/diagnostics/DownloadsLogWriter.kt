package com.example.core.diagnostics

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.core.util.NexusFormatters
import java.io.File
import java.io.FileOutputStream

data class ErrorFileWriteResult(
    val displayLocation: String,
    val savedToPublicDownloads: Boolean,
    val fileName: String
)

/**
 * Persists readable error and crash logs to `Downloads/NexusPOS/` without broad storage permissions:
 * - Android 10+ (API 29+): Uses zero-permission [MediaStore.Downloads].
 * - Android 7–9 (API 24–28): Uses public Downloads folder if legacy WRITE_EXTERNAL_STORAGE is
 *   granted, otherwise falls back cleanly to app-specific external Downloads storage.
 */
object DownloadsLogWriter {
    const val SUBFOLDER_NAME = "NexusPOS"
    const val RELATIVE_DOWNLOADS_PATH = "Download/$SUBFOLDER_NAME"
    private const val MIME_PLAIN = "text/plain"

    fun dailyFileName(timestampMs: Long = System.currentTimeMillis()): String {
        val day = NexusFormatters.formatIsoDate(timestampMs)
        return "nexuspos_errors_$day.txt"
    }

    fun reportFileName(timestampMs: Long = System.currentTimeMillis()): String {
        val stamp = NexusFormatters.formatFileStamp(timestampMs)
        return "nexuspos_error_report_$stamp.txt"
    }

    fun writeDailyLog(
        context: Context,
        content: String,
        timestampMs: Long = System.currentTimeMillis()
    ): ErrorFileWriteResult? {
        val fileName = dailyFileName(timestampMs)
        return writeTextToDownloads(context, fileName, content, replaceExisting = true)
    }

    fun writeFullReport(
        context: Context,
        content: String,
        timestampMs: Long = System.currentTimeMillis()
    ): ErrorFileWriteResult? {
        val fileName = reportFileName(timestampMs)
        return writeTextToDownloads(context, fileName, content, replaceExisting = false)
    }

    private fun writeTextToDownloads(
        context: Context,
        fileName: String,
        content: String,
        replaceExisting: Boolean
    ): ErrorFileWriteResult? {
        val appCtx = context.applicationContext
        val bytes = content.toByteArray(Charsets.UTF_8)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeViaMediaStore(appCtx, fileName, bytes, replaceExisting)?.let { return it }
        } else if (hasLegacyWritePermission(appCtx)) {
            writeViaLegacyPublicDownloads(fileName, bytes)?.let { return it }
        }

        // Fallback to app-specific external Downloads folder (always writable, zero permission).
        return writeToAppFallbackDownloads(appCtx, fileName, bytes)
    }

    private fun writeViaMediaStore(
        context: Context,
        fileName: String,
        bytes: ByteArray,
        replaceExisting: Boolean
    ): ErrorFileWriteResult? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val resolver = context.contentResolver
            val relPath = "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER_NAME/"
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI

            var targetUri: Uri? = if (replaceExisting) {
                findExistingMediaStoreFile(context, collection, fileName, relPath)
            } else null

            if (targetUri == null) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, MIME_PLAIN)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                targetUri = resolver.insert(collection, values) ?: return@runCatching null
                try {
                    val stream = resolver.openOutputStream(targetUri, "wt")
                        ?: run {
                            runCatching { resolver.delete(targetUri, null, null) }
                            return@runCatching null
                        }
                    stream.use { out ->
                        out.write(bytes)
                        out.flush()
                    }
                    val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    resolver.update(targetUri, done, null, null)
                } catch (e: Exception) {
                    runCatching { resolver.delete(targetUri, null, null) }
                    throw e
                }
            } else {
                resolver.openOutputStream(targetUri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: run {
                    // Existing entry became stale; recreate cleanly.
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, MIME_PLAIN)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    }
                    val recreated = resolver.insert(collection, values) ?: return@runCatching null
                    resolver.openOutputStream(recreated, "wt")?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: return@runCatching null
                }
            }

            ErrorFileWriteResult(
                displayLocation = "Downloads/$SUBFOLDER_NAME/$fileName",
                savedToPublicDownloads = true,
                fileName = fileName
            )
        }.getOrNull()
    }

    private fun findExistingMediaStoreFile(
        context: Context,
        collection: Uri,
        fileName: String,
        relPath: String
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
        val args = arrayOf(fileName, relPath)
        return runCatching {
            context.contentResolver.query(collection, projection, selection, args, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    Uri.withAppendedPath(collection, id.toString())
                } else null
            }
        }.getOrNull()
    }

    private fun hasLegacyWritePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    private fun writeViaLegacyPublicDownloads(
        fileName: String,
        bytes: ByteArray
    ): ErrorFileWriteResult? = runCatching {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            SUBFOLDER_NAME
        )
        if (!dir.exists() && !dir.mkdirs()) return@runCatching null
        val file = File(dir, fileName)
        FileOutputStream(file, false).use { out ->
            out.write(bytes)
            out.flush()
        }
        ErrorFileWriteResult(
            displayLocation = "Downloads/$SUBFOLDER_NAME/$fileName",
            savedToPublicDownloads = true,
            fileName = fileName
        )
    }.getOrNull()

    private fun writeToAppFallbackDownloads(
        context: Context,
        fileName: String,
        bytes: ByteArray
    ): ErrorFileWriteResult? = runCatching {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val dir = File(base, SUBFOLDER_NAME)
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file, false).use { out ->
            out.write(bytes)
            out.flush()
        }
        ErrorFileWriteResult(
            displayLocation = file.absolutePath,
            savedToPublicDownloads = false,
            fileName = fileName
        )
    }.getOrNull()
}
