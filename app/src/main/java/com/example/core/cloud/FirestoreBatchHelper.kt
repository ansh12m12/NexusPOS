package com.example.core.cloud

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Shared Firestore pagination, bounded listener windows, cache-first existence checks,
 * and chunked WriteBatch helpers to keep read/write costs predictable and atomic.
 */
internal object FirestoreQueryLimits {
    const val SYNC_PAGE_SIZE: Long = 250L
    const val MAX_SYNC_PAGES: Int = 20 // Safety cap: up to 5,000 docs per sync cycle.
    const val MAX_BATCH_OPS: Int = 400 // Safely below Firestore's 500-op WriteBatch limit.

    const val REALTIME_CATALOG_LIMIT: Long = 300L
    const val REALTIME_LEDGER_LIMIT: Long = 200L
    const val REALTIME_SALES_LIMIT: Long = 150L
    const val REALTIME_HELD_BILLS_LIMIT: Long = 100L
}

internal suspend fun fetchPaginatedDocuments(
    baseQuery: Query,
    orderField: String,
    pageSize: Long = FirestoreQueryLimits.SYNC_PAGE_SIZE,
    maxPages: Int = FirestoreQueryLimits.MAX_SYNC_PAGES
): List<DocumentSnapshot> {
    val results = ArrayList<DocumentSnapshot>()
    var lastDoc: DocumentSnapshot? = null
    for (page in 0 until maxPages) {
        val query = if (lastDoc == null) {
            baseQuery.orderBy(orderField, Query.Direction.ASCENDING).limit(pageSize)
        } else {
            baseQuery.orderBy(orderField, Query.Direction.ASCENDING)
                .startAfter(lastDoc)
                .limit(pageSize)
        }
        val snap = query.get().await()
        if (snap.isEmpty) break
        results.addAll(snap.documents)
        if (snap.documents.size < pageSize) break
        lastDoc = snap.documents.last()
    }
    return results
}

/**
 * Checks local Firestore cache before issuing a server existence read for append-only/
 * create-once documents, preventing duplicate server reads across overlapping sync windows.
 */
internal suspend fun existsInCacheOrServer(ref: DocumentReference): Boolean {
    val cachedExists = try {
        ref.get(Source.CACHE).await().exists()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
    if (cachedExists) return true
    return ref.get().await().exists()
}

/**
 * Commits upserts in Firestore WriteBatch chunks of up to 400 ops, falling back to
 * per-document writes for a failed chunk so one invalid document does not poison the rest.
 * Returns the set of item IDs that failed to persist.
 */
internal suspend fun <T> commitUpsertsInBatches(
    db: FirebaseFirestore,
    items: List<T>,
    idOf: (T) -> String,
    refOf: (T) -> DocumentReference,
    payloadOf: (T) -> Map<String, Any?>,
    fallbackSingle: suspend (T) -> Result<Unit>,
    chunkSize: Int = FirestoreQueryLimits.MAX_BATCH_OPS
): Set<String> {
    if (items.isEmpty()) return emptySet()
    if (items.size == 1) {
        val single = items.first()
        return if (fallbackSingle(single).isFailure) setOf(idOf(single)) else emptySet()
    }
    val failedIds = LinkedHashSet<String>()
    for (chunk in items.chunked(chunkSize)) {
        try {
            val batch = db.batch()
            for (item in chunk) {
                batch.set(refOf(item), payloadOf(item), SetOptions.merge())
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Isolate individual bad documents without losing the valid writes in the chunk.
            for (item in chunk) {
                if (fallbackSingle(item).isFailure) {
                    failedIds.add(idOf(item))
                }
            }
        }
    }
    return failedIds
}
