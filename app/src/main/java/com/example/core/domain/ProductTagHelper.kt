package com.example.core.domain

/**
 * Pure helper for normalizing, parsing, encoding, and matching comma-separated Product Tags.
 */
object ProductTagHelper {
    val PRESET_TAGS: List<String> = listOf(
        "Fast Mover",
        "Seasonal",
        "Fragile",
        "Bestseller",
        "Clearance",
        "Organic",
        "Cold Chain",
        "Fragile Glass",
        "High Margin",
        "Reorder Soon"
    ).distinct()

    fun parse(rawCsv: String?): List<String> {
        if (rawCsv.isNullOrBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        rawCsv.split(',', ';', '|').forEach { part ->
            val cleaned = part.trim().replace(Regex("\\s+"), " ").take(24)
            if (cleaned.isNotEmpty()) {
                val key = cleaned.lowercase()
                if (seen.none { it.lowercase() == key }) {
                    seen.add(cleaned)
                }
            }
        }
        return seen.toList()
    }

    fun encode(tags: List<String>): String =
        parse(tags.joinToString(",")).joinToString(",")

    fun toggleTag(currentCsv: String, tag: String): String {
        val clean = tag.trim().replace(Regex("\\s+"), " ").take(24)
        if (clean.isEmpty()) return encode(parse(currentCsv))
        val existing = parse(currentCsv).toMutableList()
        val idx = existing.indexOfFirst { it.equals(clean, ignoreCase = true) }
        if (idx >= 0) existing.removeAt(idx) else existing.add(clean)
        return encode(existing)
    }

    fun matchesTag(rawCsv: String?, targetTag: String?): Boolean {
        val needle = targetTag?.trim()?.lowercase().orEmpty()
        if (needle.isEmpty()) return false
        return parse(rawCsv).any { it.lowercase() == needle }
    }

    fun collectAllUnique(productsTagsCsv: Iterable<String>): List<String> {
        val seen = LinkedHashMap<String, String>()
        productsTagsCsv.forEach { csv ->
            parse(csv).forEach { tag ->
                seen.putIfAbsent(tag.lowercase(), tag)
            }
        }
        return seen.values.sortedBy { it.lowercase() }
    }
}
