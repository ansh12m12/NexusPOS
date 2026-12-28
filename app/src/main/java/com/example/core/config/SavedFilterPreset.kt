package com.example.core.config

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Reusable saved table/list filter preset modeled after AureusERP's Table Views plugin.
 * Stored per-organization in DataStore without adding database migrations.
 */
@Immutable
data class SavedFilterPreset(
    val id: String = "flt_${UUID.randomUUID().toString().replace("-", "").take(10)}",
    val scope: String, // "STOCK", "KHATA", "POS_DOCS", "PURCHASE_ORDERS"
    val name: String,
    val filterKey: String = "ALL",
    val query: String = "",
    val tagFilter: String = ""
) {
    companion object {
        const val SCOPE_STOCK = "STOCK"
        const val SCOPE_KHATA = "KHATA"
        const val SCOPE_POS_DOCS = "POS_DOCS"
        const val SCOPE_PURCHASE_ORDERS = "PURCHASE_ORDERS"

        fun encodeList(presets: List<SavedFilterPreset>): String {
            val arr = JSONArray()
            presets.forEach { p ->
                arr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("scope", p.scope)
                        put("name", p.name.trim())
                        put("filterKey", p.filterKey)
                        put("query", p.query)
                        put("tagFilter", p.tagFilter)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeList(raw: String?): List<SavedFilterPreset> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("name").trim()
                        val scope = obj.optString("scope").trim()
                        if (name.isEmpty() || scope.isEmpty()) continue
                        add(
                            SavedFilterPreset(
                                id = obj.optString("id").trim().ifBlank { "flt_$i" },
                                scope = scope,
                                name = name,
                                filterKey = obj.optString("filterKey", "ALL").trim().ifBlank { "ALL" },
                                query = obj.optString("query", ""),
                                tagFilter = obj.optString("tagFilter", "")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
