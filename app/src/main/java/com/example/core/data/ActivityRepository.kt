package com.example.core.data

import com.example.core.database.RecordActivityEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.domain.DomainEvent
import com.example.core.domain.DomainEventBus
import com.example.core.domain.StoreContext
import com.example.core.domain.ValidationGuards
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Repository backing AureusERP-inspired per-record Chatter notes & scheduled follow-ups.
 */
class ActivityRepository(
    private val db: RetailCoreDatabase,
    private val eventBus: DomainEventBus = DomainEventBus()
) {
    fun observeForRecord(orgId: String, entityType: String, entityId: String): Flow<List<RecordActivityEntity>> =
        db.recordActivityDao().observeForRecord(orgId, entityType, entityId)

    fun observeOpenFollowUps(orgId: String): Flow<List<RecordActivityEntity>> =
        db.recordActivityDao().observeOpenFollowUps(orgId)

    fun observeOpenFollowUpCount(orgId: String): Flow<Int> =
        db.recordActivityDao().observeOpenFollowUpCount(orgId)

    suspend fun addActivity(
        ctx: StoreContext,
        entityType: String,
        entityId: String,
        activityType: String,
        summary: String,
        dueAtMs: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ): Result<RecordActivityEntity> = ValidationGuards.runGuarded {
        val cleanSummary = summary.trim()
        require(cleanSummary.isNotEmpty()) { "Enter a note or follow-up message." }
        require(entityType.isNotBlank() && entityId.isNotBlank()) { "Missing linked record." }
        val entry = RecordActivityEntity(
            id = "act_${UUID.randomUUID().toString().replace("-", "").take(14)}",
            orgId = ctx.orgId,
            branchId = ctx.branchId,
            entityType = entityType.trim().uppercase(),
            entityId = entityId.trim(),
            activityType = activityType.trim().uppercase().ifBlank { RecordActivityEntity.TYPE_NOTE },
            summary = cleanSummary.take(400),
            dueAtMs = dueAtMs.coerceAtLeast(0L),
            isDone = false,
            completedAtMs = 0L,
            createdById = ctx.actor.id,
            createdByName = ctx.actor.displayName,
            createdAtMs = nowMs
        )
        db.recordActivityDao().upsert(entry)
        eventBus.emit(DomainEvent.ActivityAdded(ctx.orgId, entry.entityType, entry.entityId, entry.activityType))
        entry
    }

    suspend fun setFollowUpDone(
        orgId: String,
        activityId: String,
        done: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> = ValidationGuards.runGuarded {
        val existing = db.recordActivityDao().getById(activityId) ?: error("Follow-up not found.")
        ValidationGuards.requireSameOrg(existing.orgId, orgId, "Follow-up")
        db.recordActivityDao().setDone(activityId, done, if (done) nowMs else 0L)
        if (done) {
            eventBus.emit(DomainEvent.FollowUpCompleted(orgId, activityId, existing.entityType, existing.entityId))
        }
    }

    suspend fun deleteActivity(activityId: String, expectedOrgId: String? = null): Result<Unit> = ValidationGuards.runGuarded {
        if (!expectedOrgId.isNullOrBlank()) {
            val existing = db.recordActivityDao().getById(activityId) ?: error("Activity not found.")
            ValidationGuards.requireSameOrg(existing.orgId, expectedOrgId, "Activity")
        }
        db.recordActivityDao().deleteById(activityId)
    }
}
