package com.example.core.cloud

import android.util.Base64
import com.example.core.database.HeldBillEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.datastore.AppPreferences
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Single source of truth for multi-device same-branch sync retention,
 * compression thresholds, and delta watermark safety windows.
 */
object SyncRetentionPolicy {
    /** Overlap subtracted from the saved server watermark to prevent missed concurrent commits. */
    const val WATERMARK_OVERLAP_MS: Long = 5_000L

    /** Concurrent edit window within which conflicting changes to the same field are logged for review. */
    const val CONFLICT_WINDOW_MS: Long = 5 * 60_000L

    /** Payloads strictly larger than this threshold (in UTF-16 chars) are candidates for GZIP compression. */
    const val COMPRESSION_THRESHOLD_CHARS: Int = 1_024

    /** Retain completed sync queue records for 7 days for local diagnostics before pruning. */
    const val SYNC_QUEUE_RETENTION_DAYS: Long = 7L

    /** Retain resolved sync conflict history for 30 days before pruning. */
    const val CONFLICT_LOG_RETENTION_DAYS: Long = 30L

    /** Soft-delete tombstones for resumed/discarded held bills remain valid for 7 days across counters. */
    const val HELD_BILL_TOMBSTONE_DAYS: Long = 7L

    /** Minimum spacing between automatic retention pruning passes. */
    const val RETENTION_CHECK_INTERVAL_MS: Long = 6 * 3_600_000L

    const val DAY_MS: Long = 86_400_000L

    /** Clear human-readable tiers describing what lives where, for how long, and when it syncs. */
    val SYNC_TIER_SUMMARY: String =
        "Device-only: UI theme, drafts & local photos · Live branch sync: catalog, stock moves, sales, held bills, customers, khata & expenses · Auto-prune: synced queue 7d, resolved conflicts 30d, held-bill tombstones 7d."
}

/**
 * Logical Firestore collection identifiers used for per-collection delta watermarks.
 */
object SyncCollectionKey {
    const val PRODUCTS = "products"
    const val STOCK_MOVEMENTS = "stock_movements"
    const val SALES = "sales"
    const val CUSTOMERS = "customers"
    const val CREDIT_LEDGER = "credit_ledger"
    const val EXPENSES = "expenses"
    const val HELD_BILLS = "held_bills"

    val ALL = listOf(
        PRODUCTS,
        STOCK_MOVEMENTS,
        SALES,
        CUSTOMERS,
        CREDIT_LEDGER,
        EXPENSES,
        HELD_BILLS
    )
}

data class SyncWatermarks(
    val productsMs: Long = 0L,
    val stockMovementsMs: Long = 0L,
    val salesMs: Long = 0L,
    val customersMs: Long = 0L,
    val creditLedgerMs: Long = 0L,
    val expensesMs: Long = 0L,
    val heldBillsMs: Long = 0L,
    val lastPushMs: Long = 0L
) {
    fun hasAnyWatermark(): Boolean =
        productsMs > 0L || stockMovementsMs > 0L || salesMs > 0L ||
            customersMs > 0L || creditLedgerMs > 0L || expensesMs > 0L || heldBillsMs > 0L

    fun safeSince(watermarkMs: Long): Long =
        if (watermarkMs <= 0L) 0L else (watermarkMs - SyncRetentionPolicy.WATERMARK_OVERLAP_MS).coerceAtLeast(0L)
}

data class SyncRetentionSummary(
    val ran: Boolean = false,
    val prunedQueueRows: Int = 0,
    val prunedConflictRows: Int = 0
) {
    val totalPruned: Int get() = prunedQueueRows + prunedConflictRows
}

/**
 * Transparent GZIP + Base64 codec for large JSON payloads (e.g. wholesale invoices or large held carts).
 * Uses a `"gz:"` prefix so legacy plain-JSON documents remain 100% readable without migration.
 */
object SyncCompressionCodec {
    private const val PREFIX = "gz:"

    fun isCompressed(value: String): Boolean = value.startsWith(PREFIX)

    fun compressIfBeneficial(
        raw: String,
        thresholdChars: Int = SyncRetentionPolicy.COMPRESSION_THRESHOLD_CHARS
    ): String {
        if (raw.length <= thresholdChars || isCompressed(raw)) return raw
        return runCatching {
            val out = ByteArrayOutputStream()
            GZIPOutputStream(out).use { gz ->
                gz.write(raw.toByteArray(Charsets.UTF_8))
            }
            val encoded = PREFIX + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (encoded.length < raw.length) encoded else raw
        }.getOrDefault(raw)
    }

    fun decompressIfNeeded(value: String): String {
        if (value.isBlank() || !isCompressed(value)) return value
        return runCatching {
            val compressedBytes = Base64.decode(value.removePrefix(PREFIX), Base64.NO_WRAP)
            GZIPInputStream(ByteArrayInputStream(compressedBytes)).use { gz ->
                gz.bufferedReader(Charsets.UTF_8).readText()
            }
        }.getOrDefault("")
    }
}

/**
 * Runs periodic, idempotent cleanup of transient local sync metadata while never
 * touching financial ledgers (sales, stock movements, credit ledger, or audit logs).
 */
class SyncRetentionManager(
    private val db: RetailCoreDatabase,
    private val prefs: AppPreferences
) {
    suspend fun pruneIfDue(
        orgId: String,
        nowMs: Long = System.currentTimeMillis(),
        force: Boolean = false
    ): SyncRetentionSummary {
        if (orgId.isBlank()) return SyncRetentionSummary()
        val lastRun = prefs.getLastRetentionPruneMs(orgId)
        if (!force && lastRun > 0L && (nowMs - lastRun) < SyncRetentionPolicy.RETENTION_CHECK_INTERVAL_MS) {
            return SyncRetentionSummary(ran = false)
        }
        val queueCutoff = nowMs - (SyncRetentionPolicy.SYNC_QUEUE_RETENTION_DAYS * SyncRetentionPolicy.DAY_MS)
        val conflictCutoff = nowMs - (SyncRetentionPolicy.CONFLICT_LOG_RETENTION_DAYS * SyncRetentionPolicy.DAY_MS)

        val prunedQueue = db.syncQueueDao().pruneSyncedOlderThan(queueCutoff)
        val prunedConflicts = db.syncConflictDao().pruneResolvedOlderThan(orgId, conflictCutoff)
        prefs.setLastRetentionPruneMs(orgId, nowMs)
        return SyncRetentionSummary(
            ran = true,
            prunedQueueRows = prunedQueue,
            prunedConflictRows = prunedConflicts
        )
    }
}

/**
 * Sync envelope for a shared branch held bill with soft-delete tombstones so
 * Counter 2 immediately sees when Counter 1 parks, resumes, or discards a basket.
 */
data class RemoteHeldBillRecord(
    val bill: HeldBillEntity,
    val status: String = STATUS_ACTIVE,
    val updatedAtMs: Long = bill.createdAtMs,
    val updatedByUid: String = ""
) {
    val isActive: Boolean get() = status == STATUS_ACTIVE

    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_RESUMED = "RESUMED"
        const val STATUS_DISCARDED = "DISCARDED"

        fun normalizeStatus(raw: String?): String = when (raw?.uppercase()) {
            STATUS_RESUMED -> STATUS_RESUMED
            STATUS_DISCARDED -> STATUS_DISCARDED
            else -> STATUS_ACTIVE
        }
    }
}

object HeldBillSyncCodec {
    private const val MAX_CART_PAYLOAD_CHARS = 30_000

    fun encodeCartJson(cartJson: String): String {
        val encoded = SyncCompressionCodec.compressIfBeneficial(cartJson)
        return encoded.take(MAX_CART_PAYLOAD_CHARS)
    }

    fun decodeCartJson(payload: String): String =
        SyncCompressionCodec.decompressIfNeeded(payload)

    fun toMetadataSnapshotJson(
        label: String,
        notes: String,
        customerName: String,
        status: String
    ): String = JSONObject().apply {
        put("label", label)
        put("notes", notes)
        put("customerName", customerName)
        put("status", status)
    }.toString()
}
