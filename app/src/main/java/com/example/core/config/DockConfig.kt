package com.example.core.config

/**
 * Major top-level functions that users can pin and reorder in the floating bottom dock
 * (and Navigation Rail on wide screens). "More" is always appended last as the overflow trigger.
 */
enum class DockFunctionId(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultPinned: Boolean = false
) {
    HOME("home", "Home", "Dashboard, totals & quick actions", defaultPinned = true),
    POS("pos", "POS", "Billing counter, scanner & orders", defaultPinned = true),
    STOCK("stock", "Stock", "Catalog, batches & low-stock alerts", defaultPinned = true),
    CUSTOMERS("customers", "Khata", "Credit ledger, ageing & reminders", defaultPinned = true),
    SUPPLIERS("suppliers", "Suppliers", "Vendors, POs & goods received"),
    RESTAURANT("restaurant", "Restaurant", "Tables, KOT & kitchen display"),
    REPORTS("reports", "Reports", "Insights, P&L, expenses & register"),
    LOYALTY("loyalty", "Loyalty", "QR points, tiers & rewards");

    fun isAvailableFor(flags: FeatureFlags): Boolean = when (this) {
        HOME, POS, STOCK, SUPPLIERS -> true
        CUSTOMERS -> flags.creditLedger || flags.loyalty
        RESTAURANT -> flags.restaurantMode
        REPORTS -> flags.financeReports
        LOYALTY -> flags.loyalty
    }

    companion object {
        const val MORE_ID = "more"
        const val MIN_PINNED = 1
        const val MAX_PINNED = 4

        val DEFAULT_ORDER: List<String> = listOf(
            HOME.id,
            POS.id,
            STOCK.id,
            CUSTOMERS.id
        )

        fun fromId(raw: String): DockFunctionId? =
            entries.firstOrNull { it.id == raw.trim().lowercase() }

        /**
         * Normalizes any stored or user-supplied list of dock IDs:
         * drops unknown IDs and "more", deduplicates preserving order, caps to [MAX_PINNED],
         * and falls back to [DEFAULT_ORDER] if the resulting list is empty.
         */
        fun sanitize(raw: List<String>): List<String> {
            val cleaned = raw
                .mapNotNull { fromId(it)?.id }
                .distinct()
                .take(MAX_PINNED)
            return cleaned.ifEmpty { DEFAULT_ORDER }
        }

        /**
         * Resolves the ordered list of actually visible pinned destinations given current
         * business [flags]. Guarantees at least [HOME] is visible so the user is never stranded.
         */
        fun resolveVisible(raw: List<String>, flags: FeatureFlags): List<DockFunctionId> {
            val filtered = sanitize(raw)
                .mapNotNull(::fromId)
                .filter { it.isAvailableFor(flags) }
            return filtered.ifEmpty { listOf(HOME) }
        }

        fun availableUnpinned(raw: List<String>, flags: FeatureFlags): List<DockFunctionId> {
            val pinnedSet = sanitize(raw).toSet()
            return entries.filter { it.isAvailableFor(flags) && it.id !in pinnedSet }
        }

        fun move(current: List<String>, id: String, delta: Int): List<String> {
            val normalizedId = fromId(id)?.id ?: return sanitize(current)
            val list = sanitize(current).toMutableList()
            val idx = list.indexOf(normalizedId)
            if (idx == -1) return list
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (target == idx) return list
            val item = list.removeAt(idx)
            list.add(target, item)
            return list
        }

        fun pin(current: List<String>, id: String): List<String> {
            val fn = fromId(id) ?: return sanitize(current)
            val list = sanitize(current).toMutableList()
            if (fn.id in list || list.size >= MAX_PINNED) return list
            list.add(fn.id)
            return list
        }

        fun unpin(current: List<String>, id: String): List<String> {
            val normalizedId = fromId(id)?.id ?: return sanitize(current)
            val list = sanitize(current).toMutableList()
            if (list.size <= MIN_PINNED || normalizedId !in list) return list
            list.remove(normalizedId)
            return list
        }

        fun encode(items: List<String>): String = sanitize(items).joinToString(",")

        fun decode(csv: String?): List<String> {
            if (csv.isNullOrBlank()) return DEFAULT_ORDER
            return sanitize(csv.split(","))
        }
    }
}
