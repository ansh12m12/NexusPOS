package com.example.core.security

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedArchiveMetadata(
    val orgId: String,
    val createdAtMs: Long,
    val recordCount: Int,
    val sha256Hex: String,
    val sizeBytes: Long
)

data class DecryptedBackupPayload(
    val orgId: String,
    val createdAtMs: Long,
    val recordCount: Int,
    val sha256Hex: String,
    val tablesJson: JSONObject
)

/**
 * Offline encrypted backup engine for NexusPOS.
 * Format: "NPOSB1\n" + JSON envelope containing PBKDF2 salt, AES-256-GCM IV, SHA-256 digest
 * of the plaintext JSON, record count, and base64 ciphertext of GZIP(plaintextJson).
 */
object EncryptedBackupEngine {
    const val MAGIC_HEADER = "NPOSB1\n"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    // Ordered parent -> child so foreign key constraints stay satisfied on restore.
    val ORG_SCOPED_TABLES: List<String> = listOf(
        "branches",
        "categories",
        "brands",
        "suppliers",
        "products",
        "product_variants",
        "stock_movements",
        "purchase_orders",
        "supplier_ledger",
        "customers",
        "credit_ledger",
        "credit_reminders",
        "sales",
        "held_bills",
        "loyalty_config",
        "loyalty_cards",
        "loyalty_ledger",
        "loyalty_rewards",
        "expenses",
        "cash_drawer_sessions",
        "cash_drawer_movements",
        "branch_transfers",
        "pharmacy_dispense_logs",
        "settings",
        "restaurant_tables",
        "dining_orders",
        "kot_tickets",
        "modifier_groups",
        "product_meta",
        "product_uom_conversions",
        "pricing_rules",
        "record_activities"
    )

    private val CHILD_TABLE_SPECS: List<Triple<String, String, String>> = listOf(
        Triple("price_history", "product_id", "products"),
        Triple("purchase_order_items", "po_id", "purchase_orders"),
        Triple("sale_items", "sale_id", "sales"),
        Triple("sale_payments", "sale_id", "sales"),
        Triple("kot_items", "kot_id", "kot_tickets"),
        Triple("modifier_options", "group_id", "modifier_groups")
    )

    fun dumpOrgTables(sqliteDb: SupportSQLiteDatabase, orgId: String): Pair<JSONObject, Int> {
        val tables = JSONObject()
        var totalRows = 0
        for (table in ORG_SCOPED_TABLES) {
            val rows = queryRowsToJson(sqliteDb, "SELECT * FROM `$table` WHERE org_id = ?", arrayOf(orgId))
            tables.put(table, rows)
            totalRows += rows.length()
        }
        for ((childTable, fkCol, parentTable) in CHILD_TABLE_SPECS) {
            val sql = "SELECT c.* FROM `$childTable` c INNER JOIN `$parentTable` p ON p.id = c.`$fkCol` WHERE p.org_id = ?"
            val rows = queryRowsToJson(sqliteDb, sql, arrayOf(orgId))
            tables.put(childTable, rows)
            totalRows += rows.length()
        }
        return tables to totalRows
    }

    fun restoreOrgTables(
        sqliteDb: SupportSQLiteDatabase,
        payload: DecryptedBackupPayload,
        expectedOrgId: String? = null
    ) {
        if (!expectedOrgId.isNullOrBlank() && payload.orgId != expectedOrgId) {
            throw SecurityException(
                "Backup belongs to a different store (${payload.orgId}). Restore blocked to protect current data."
            )
        }
        val targetOrgId = expectedOrgId?.takeIf { it.isNotBlank() } ?: payload.orgId

        // 1. Clear child rows first, scoped strictly to targetOrgId, so RESTRICT/CASCADE FKs never fail or wipe data.
        for ((childTable, fkCol, parentTable) in CHILD_TABLE_SPECS.asReversed()) {
            sqliteDb.execSQL(
                "DELETE FROM `$childTable` WHERE `$fkCol` IN (SELECT id FROM `$parentTable` WHERE org_id = ?)",
                arrayOf<Any>(targetOrgId)
            )
        }

        // 2. Clear parent org-scoped tables in reverse dependency order.
        // Skip deleting `branches` up front because `employees.branch_id` uses ON DELETE RESTRICT.
        for (table in ORG_SCOPED_TABLES.asReversed()) {
            if (table == "branches") continue
            sqliteDb.execSQL("DELETE FROM `$table` WHERE org_id = ?", arrayOf<Any>(targetOrgId))
        }

        // 3. Re-insert strictly in parent -> child order with CONFLICT_ABORT so schema/FK integrity is enforced.
        // For `branches`, update existing rows in place so `employees` FK references remain intact.
        val restoredBranchIds = mutableSetOf<String>()
        val allTableOrder = ORG_SCOPED_TABLES + CHILD_TABLE_SPECS.map { it.first }
        for (table in allTableOrder) {
            val arr = payload.tablesJson.optJSONArray(table) ?: continue
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val cv = jsonObjectToContentValues(obj)
                if (table == "branches") {
                    val branchId = obj.optString("id")
                    val updated = if (branchId.isNotBlank()) {
                        sqliteDb.update(
                            table,
                            SQLiteDatabase.CONFLICT_ABORT,
                            cv,
                            "id = ? AND org_id = ?",
                            arrayOf<Any>(branchId, targetOrgId)
                        )
                    } else 0
                    if (updated == 0) {
                        val rowId = sqliteDb.insert(table, SQLiteDatabase.CONFLICT_ABORT, cv)
                        check(rowId >= 0L) { "Failed to restore row into $table" }
                    }
                    if (branchId.isNotBlank()) restoredBranchIds.add(branchId)
                } else {
                    val rowId = sqliteDb.insert(table, SQLiteDatabase.CONFLICT_ABORT, cv)
                    check(rowId >= 0L) { "Failed to restore row into $table" }
                }
            }
        }

        // 4. Prune obsolete branches that are neither in the backup nor referenced by any employee.
        if (restoredBranchIds.isNotEmpty()) {
            val placeholders = restoredBranchIds.joinToString(",") { "?" }
            val args = ArrayList<Any>(1 + restoredBranchIds.size).apply {
                add(targetOrgId)
                addAll(restoredBranchIds)
            }
            sqliteDb.execSQL(
                "DELETE FROM `branches` WHERE org_id = ? AND id NOT IN ($placeholders) " +
                    "AND id NOT IN (SELECT branch_id FROM `employees` WHERE org_id = ?)",
                (args + targetOrgId).toTypedArray()
            )
        }
    }

    fun encrypt(
        orgId: String,
        tablesJson: JSONObject,
        recordCount: Int,
        passphrase: String,
        createdAtMs: Long = System.currentTimeMillis()
    ): Pair<ByteArray, EncryptedArchiveMetadata> {
        require(passphrase.length >= 6) { "Backup passphrase must be at least 6 characters." }
        val plaintextBytes = tablesJson.toString().toByteArray(Charsets.UTF_8)
        val sha256Hex = sha256Hex(plaintextBytes)
        val compressed = gzip(plaintextBytes)

        val rng = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }

        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(compressed)

        val envelope = JSONObject().apply {
            put("v", 1)
            put("orgId", orgId)
            put("createdAtMs", createdAtMs)
            put("recordCount", recordCount)
            put("sha256", sha256Hex)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("data", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        }
        val archiveBytes = (MAGIC_HEADER + envelope.toString()).toByteArray(Charsets.UTF_8)
        val meta = EncryptedArchiveMetadata(
            orgId = orgId,
            createdAtMs = createdAtMs,
            recordCount = recordCount,
            sha256Hex = sha256Hex,
            sizeBytes = archiveBytes.size.toLong()
        )
        return archiveBytes to meta
    }

    fun decryptAndVerify(
        archiveBytes: ByteArray,
        passphrase: String
    ): DecryptedBackupPayload {
        require(passphrase.length >= 6) { "Enter the backup passphrase (6+ characters)." }
        require(archiveBytes.isNotEmpty()) { "Backup file is empty." }
        val raw = String(archiveBytes, Charsets.UTF_8)
        require(raw.startsWith(MAGIC_HEADER)) { "Invalid or unsupported backup file header." }
        val envelope = try {
            JSONObject(raw.removePrefix(MAGIC_HEADER))
        } catch (e: Exception) {
            throw IllegalArgumentException("Backup file metadata is corrupted or unreadable.", e)
        }
        require(envelope.optInt("v", 0) == 1) { "Unsupported backup archive version." }

        val orgId = envelope.optString("orgId").also {
            require(it.isNotBlank()) { "Backup archive is missing store identifier." }
        }
        val createdAtMs = envelope.optLong("createdAtMs", 0L)
        val recordCount = envelope.optInt("recordCount", -1).also {
            require(it >= 0) { "Backup archive has invalid record count." }
        }
        val expectedSha = envelope.optString("sha256").also {
            require(it.length == 64) { "Backup archive is missing a valid SHA-256 checksum." }
        }
        val salt = try {
            Base64.decode(envelope.getString("salt"), Base64.NO_WRAP)
        } catch (e: Exception) {
            throw IllegalArgumentException("Backup archive salt is malformed.", e)
        }
        val iv = try {
            Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        } catch (e: Exception) {
            throw IllegalArgumentException("Backup archive IV is malformed.", e)
        }
        val ciphertext = try {
            Base64.decode(envelope.getString("data"), Base64.NO_WRAP)
        } catch (e: Exception) {
            throw IllegalArgumentException("Backup archive payload is malformed.", e)
        }

        require(salt.size == SALT_BYTES && iv.size == IV_BYTES && ciphertext.isNotEmpty()) {
            "Backup archive cryptographic parameters are invalid."
        }

        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val compressed = try {
            cipher.doFinal(ciphertext)
        } catch (e: Exception) {
            throw SecurityException("Wrong passphrase or tampered backup archive.", e)
        }
        val plaintextBytes = gunzip(compressed)
        val actualSha = sha256Hex(plaintextBytes)
        if (!MessageDigest.isEqual(
                expectedSha.lowercase().toByteArray(Charsets.UTF_8),
                actualSha.lowercase().toByteArray(Charsets.UTF_8)
            )
        ) {
            throw SecurityException("Backup integrity check (SHA-256) failed.")
        }
        val tablesJson = try {
            JSONObject(String(plaintextBytes, Charsets.UTF_8))
        } catch (e: Exception) {
            throw IllegalArgumentException("Backup payload JSON is corrupted.", e)
        }
        return DecryptedBackupPayload(
            orgId = orgId,
            createdAtMs = createdAtMs,
            recordCount = recordCount,
            sha256Hex = actualSha,
            tablesJson = tablesJson
        )
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val bytes = factory.generateSecret(spec).encoded
            SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun gzip(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(input) }
        return out.toByteArray()
    }

    private fun gunzip(input: ByteArray): ByteArray =
        GZIPInputStream(ByteArrayInputStream(input)).use { it.readBytes() }

    private fun queryRowsToJson(sqliteDb: SupportSQLiteDatabase, sql: String, args: Array<Any>): JSONArray {
        val arr = JSONArray()
        sqliteDb.query(sql, args).use { cursor ->
            val cols = cursor.columnNames
            while (cursor.moveToNext()) {
                val obj = JSONObject()
                for (i in cols.indices) {
                    when (cursor.getType(i)) {
                        Cursor.FIELD_TYPE_NULL -> obj.put(cols[i], JSONObject.NULL)
                        Cursor.FIELD_TYPE_INTEGER -> obj.put(cols[i], cursor.getLong(i))
                        Cursor.FIELD_TYPE_FLOAT -> obj.put(cols[i], cursor.getDouble(i))
                        Cursor.FIELD_TYPE_STRING -> obj.put(cols[i], cursor.getString(i))
                        Cursor.FIELD_TYPE_BLOB -> obj.put(
                            cols[i],
                            JSONObject().put("__blob_b64__", Base64.encodeToString(cursor.getBlob(i), Base64.NO_WRAP))
                        )
                    }
                }
                arr.put(obj)
            }
        }
        return arr
    }

    private fun jsonObjectToContentValues(obj: JSONObject): ContentValues {
        val cv = ContentValues()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (obj.isNull(k)) {
                cv.putNull(k)
            } else {
                when (val v = obj.get(k)) {
                    is Boolean -> cv.put(k, if (v) 1 else 0)
                    is Int -> cv.put(k, v)
                    is Long -> cv.put(k, v)
                    is Double -> cv.put(k, v)
                    is Number -> cv.put(k, v.toDouble())
                    is String -> cv.put(k, v)
                    is JSONObject -> {
                        if (v.has("__blob_b64__")) {
                            cv.put(k, Base64.decode(v.getString("__blob_b64__"), Base64.NO_WRAP))
                        } else {
                            cv.put(k, v.toString())
                        }
                    }
                    else -> cv.put(k, v.toString())
                }
            }
        }
        return cv
    }
}
