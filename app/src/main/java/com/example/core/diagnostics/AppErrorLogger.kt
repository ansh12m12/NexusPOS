package com.example.core.diagnostics

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import com.example.core.util.NexusFormatters
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ErrorSeverity(val label: String) {
    FATAL("Crash"),
    ERROR("Error"),
    WARNING("Warning")
}

data class ErrorLogEntry(
    val id: String,
    val timestampMs: Long,
    val severity: ErrorSeverity,
    val category: String,
    val message: String,
    val screenOrAction: String = "",
    val stackTrace: String = ""
)

/**
 * Scrubs sensitive values (emails, API keys, PINs, passwords, full phone numbers, bearer tokens)
 * before writing diagnostic logs to disk or sharing with support.
 */
object SensitiveDataRedactor {
    private val emailRegex = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
    private val apiKeyRegex = Regex("AIza[0-9A-Za-z\\-_]{20,}")
    private val bearerRegex = Regex("(?i)(bearer\\s+)[A-Za-z0-9\\-._~+/]+=*")
    private val secretParamRegex = Regex("(?i)(pin|password|passwd|token|secret|key)\\s*[=:]\\s*[^\\s,;\"'}]+")
    private val longDigitsRegex = Regex("(?<!\\d)(\\d{6,})(\\d{4})(?!\\d)")

    fun redact(input: String): String {
        if (input.isBlank()) return input
        var out = input
        out = apiKeyRegex.replace(out, "[REDACTED_API_KEY]")
        out = bearerRegex.replace(out) { "${it.groupValues[1]}[REDACTED_TOKEN]" }
        out = secretParamRegex.replace(out) { "${it.groupValues[1]}=[REDACTED]" }
        out = emailRegex.replace(out) { m ->
            val email = m.value
            val at = email.indexOf('@')
            if (at > 1) "${email.first()}***${email.substring(at)}" else "***@redacted"
        }
        out = longDigitsRegex.replace(out) { m ->
            val masked = "*".repeat((m.groupValues[1].length).coerceAtMost(8))
            masked + m.groupValues[2]
        }
        return out
    }
}

/**
 * Central error management system for NexusPOS.
 * - Captures uncaught crashes synchronously via [Thread.setDefaultUncaughtExceptionHandler].
 * - Captures runtime errors (sync/Firestore, UI feedback failures, database/export/SMS errors).
 * - Automatically writes rolling daily logs to `Downloads/NexusPOS/nexuspos_errors_YYYY-MM-DD.txt`.
 * - Persists structured history internally so crashes and past errors remain viewable in-app.
 */
object AppErrorLogger {
    private const val TAG = "AppErrorLogger"
    private const val MAX_ENTRIES = 200
    private const val DEDUP_WINDOW_MS = 3_000L
    private const val INTERNAL_DIR = "error_logs"
    private const val INTERNAL_FILE = "history.json"

    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var handlerInstalled = false

    private val _entries = MutableStateFlow<List<ErrorLogEntry>>(emptyList())
    val entries: StateFlow<List<ErrorLogEntry>> = _entries.asStateFlow()

    private val _lastSavedLocation = MutableStateFlow<String?>(null)
    val lastSavedLocation: StateFlow<String?> = _lastSavedLocation.asStateFlow()

    private var lastSignature: String = ""
    private var lastSignatureMs: Long = 0L

    private val failureMessageKeywords = listOf(
        "failed", "failure", "error", "unable to", "cannot ", "exception",
        "timeout", "denied", "crash", "corrupt", "not found", "invalid"
    )

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        scope.launch {
            loadInternalHistory(ctx)
        }
        installCrashHandler()
    }

    fun installCrashHandler() {
        if (handlerInstalled) return
        synchronized(lock) {
            if (handlerInstalled) return
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    recordInternal(
                        severity = ErrorSeverity.FATAL,
                        category = "CRASH",
                        message = "Uncaught exception on thread '${thread.name}': ${throwable.message ?: throwable.javaClass.simpleName}",
                        screenOrAction = "Thread:${thread.name}",
                        throwable = throwable,
                        writeSynchronously = true
                    )
                } catch (_: Throwable) {
                    // Never throw inside the crash handler itself.
                } finally {
                    previous?.uncaughtException(thread, throwable)
                }
            }
            handlerInstalled = true
        }
    }

    fun logError(
        category: String,
        message: String,
        screenOrAction: String = "",
        throwable: Throwable? = null
    ) {
        recordInternal(
            severity = ErrorSeverity.ERROR,
            category = category.uppercase(Locale.US),
            message = message,
            screenOrAction = screenOrAction,
            throwable = throwable,
            writeSynchronously = false
        )
    }

    fun logWarning(
        category: String,
        message: String,
        screenOrAction: String = "",
        throwable: Throwable? = null
    ) {
        recordInternal(
            severity = ErrorSeverity.WARNING,
            category = category.uppercase(Locale.US),
            message = message,
            screenOrAction = screenOrAction,
            throwable = throwable,
            writeSynchronously = false
        )
    }

    /**
     * Convenience helper for snackbar/toast messages: only logs messages that indicate a genuine error.
     */
    fun logIfFailureMessage(message: String, source: String = "UI") {
        val lower = message.lowercase(Locale.US)
        if (failureMessageKeywords.any { lower.contains(it) }) {
            logError(category = source, message = message, screenOrAction = source)
        }
    }

    fun logDiagnosticTest(): ErrorFileWriteResult? {
        val entry = recordInternal(
            severity = ErrorSeverity.WARNING,
            category = "DIAGNOSTIC",
            message = "Test error log entry created manually to verify Downloads folder export.",
            screenOrAction = "ErrorLogsScreen",
            throwable = null,
            writeSynchronously = true
        ) ?: return null
        val ctx = appContext ?: return null
        return DownloadsLogWriter.writeDailyLog(ctx, formatLogFileContent(_entries.value), entry.timestampMs)
            ?.also { _lastSavedLocation.value = it.displayLocation }
    }

    fun exportFullReportToDownloads(): ErrorFileWriteResult? {
        val ctx = appContext ?: return null
        val now = System.currentTimeMillis()
        val content = formatLogFileContent(_entries.value, now)
        return DownloadsLogWriter.writeFullReport(ctx, content, now)
            ?.also { _lastSavedLocation.value = it.displayLocation }
    }

    fun clearLogs() {
        synchronized(lock) {
            _entries.value = emptyList()
            lastSignature = ""
            lastSignatureMs = 0L
        }
        val ctx = appContext ?: return
        scope.launch {
            runCatching {
                internalHistoryFile(ctx).delete()
            }
        }
    }

    fun formatLogFileContent(
        items: List<ErrorLogEntry>,
        generatedAtMs: Long = System.currentTimeMillis()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("========================================")
        sb.appendLine("NexusPOS Error & Crash Report")
        sb.appendLine("Generated: ${NexusFormatters.formatLogTimestamp(generatedAtMs)}")
        sb.appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
        sb.appendLine("Total Entries: ${items.size}")
        sb.appendLine("Privacy: Emails, PINs, tokens, API keys, and full phone numbers are masked.")
        sb.appendLine("========================================")
        sb.appendLine()

        if (items.isEmpty()) {
            sb.appendLine("No errors recorded.")
            return sb.toString()
        }

        items.forEachIndexed { idx, e ->
            sb.appendLine("[${idx + 1}] ${NexusFormatters.formatLogTimestamp(e.timestampMs)} | ${e.severity.name} | ${e.category}")
            if (e.screenOrAction.isNotBlank()) {
                sb.appendLine("Source: ${e.screenOrAction}")
            }
            sb.appendLine("Message: ${e.message}")
            if (e.stackTrace.isNotBlank()) {
                sb.appendLine("Stack Trace:")
                sb.appendLine(e.stackTrace.trimEnd())
            }
            sb.appendLine("----------------------------------------")
        }
        return sb.toString()
    }

    fun resetForTest(context: Context? = null) {
        synchronized(lock) {
            appContext = context?.applicationContext
            _entries.value = emptyList()
            _lastSavedLocation.value = null
            lastSignature = ""
            lastSignatureMs = 0L
        }
    }

    private fun recordInternal(
        severity: ErrorSeverity,
        category: String,
        message: String,
        screenOrAction: String,
        throwable: Throwable?,
        writeSynchronously: Boolean
    ): ErrorLogEntry? {
        val cleanMsg = SensitiveDataRedactor.redact(message.trim().ifBlank { "Unknown error" })
        val cleanSource = SensitiveDataRedactor.redact(screenOrAction.trim())
        val rawTrace = throwable?.let { t ->
            runCatching { Log.getStackTraceString(t) }.getOrElse { t.stackTraceToString() }.take(4000)
        }.orEmpty()
        val cleanTrace = SensitiveDataRedactor.redact(rawTrace)
        val now = System.currentTimeMillis()
        val sig = "$severity|$category|$cleanMsg|$cleanSource"

        val snapshot: List<ErrorLogEntry>
        val entry: ErrorLogEntry
        synchronized(lock) {
            if (severity != ErrorSeverity.FATAL && sig == lastSignature && (now - lastSignatureMs) < DEDUP_WINDOW_MS) {
                return null
            }
            lastSignature = sig
            lastSignatureMs = now
            entry = ErrorLogEntry(
                id = "err_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                timestampMs = now,
                severity = severity,
                category = category,
                message = cleanMsg,
                screenOrAction = cleanSource,
                stackTrace = cleanTrace
            )
            snapshot = (listOf(entry) + _entries.value).take(MAX_ENTRIES)
            _entries.value = snapshot
        }

        val ctx = appContext ?: return entry
        val persistAction = {
            saveInternalHistory(ctx, snapshot)
            val content = formatLogFileContent(snapshot, now)
            DownloadsLogWriter.writeDailyLog(ctx, content, now)?.let { result ->
                _lastSavedLocation.value = result.displayLocation
            }
        }
        if (writeSynchronously) {
            runCatching { persistAction() }
        } else {
            scope.launch { runCatching { persistAction() } }
        }
        return entry
    }

    private fun internalHistoryFile(context: Context): File {
        val dir = File(context.filesDir, INTERNAL_DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, INTERNAL_FILE)
    }

    private fun saveInternalHistory(context: Context, items: List<ErrorLogEntry>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("timestampMs", e.timestampMs)
                        put("severity", e.severity.name)
                        put("category", e.category)
                        put("message", e.message)
                        put("screenOrAction", e.screenOrAction)
                        put("stackTrace", e.stackTrace)
                    }
                )
            }
            val target = internalHistoryFile(context)
            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(arr.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    private fun loadInternalHistory(context: Context) {
        runCatching {
            val file = internalHistoryFile(context)
            if (!file.exists()) return@runCatching
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            val loaded = ArrayList<ErrorLogEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val sev = runCatching {
                    ErrorSeverity.valueOf(obj.optString("severity", "ERROR"))
                }.getOrDefault(ErrorSeverity.ERROR)
                loaded.add(
                    ErrorLogEntry(
                        id = obj.optString("id"),
                        timestampMs = obj.optLong("timestampMs"),
                        severity = sev,
                        category = obj.optString("category", "GENERAL"),
                        message = obj.optString("message"),
                        screenOrAction = obj.optString("screenOrAction"),
                        stackTrace = obj.optString("stackTrace")
                    )
                )
            }
            synchronized(lock) {
                if (_entries.value.isEmpty()) {
                    _entries.value = loaded.take(MAX_ENTRIES)
                }
            }
        }
    }
}
