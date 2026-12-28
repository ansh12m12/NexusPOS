package com.example.core.data

import com.example.core.database.RecordActivityEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.domain.DomainEvent
import com.example.core.domain.DomainEventBus
import com.example.core.diagnostics.AppErrorLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

/**
 * Decoupled DomainEventBus subscriber that automatically appends STATUS entries into
 * `record_activities` whenever sales or purchase orders transition lifecycle states.
 */
class DomainEventTimelineSubscriber(
    private val db: RetailCoreDatabase,
    private val eventBus: DomainEventBus,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            eventBus.events.collect { event ->
                handleEvent(event)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    internal suspend fun handleEvent(event: DomainEvent, nowMs: Long = System.currentTimeMillis()) {
        val entry = when (event) {
            is DomainEvent.SaleSubmitted -> RecordActivityEntity(
                id = "act_auto_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = event.orgId,
                entityType = RecordActivityEntity.ENTITY_SALE,
                entityId = event.saleId,
                activityType = RecordActivityEntity.TYPE_STATUS,
                summary = "Submitted ${event.invoiceNo} (Total: ${String.format(Locale.US, "%.2f", event.grandTotal)})",
                createdByName = "System",
                createdAtMs = nowMs
            )
            is DomainEvent.SaleCancelled -> RecordActivityEntity(
                id = "act_auto_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = event.orgId,
                entityType = RecordActivityEntity.ENTITY_SALE,
                entityId = event.saleId,
                activityType = RecordActivityEntity.TYPE_STATUS,
                summary = "Cancelled ${event.invoiceNo}",
                createdByName = "System",
                createdAtMs = nowMs
            )
            is DomainEvent.SaleReturned -> RecordActivityEntity(
                id = "act_auto_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = event.orgId,
                entityType = RecordActivityEntity.ENTITY_SALE,
                entityId = event.saleId,
                activityType = RecordActivityEntity.TYPE_STATUS,
                summary = "Returned ${event.invoiceNo} (Refund: ${String.format(Locale.US, "%.2f", event.refundAmount)} via ${event.refundMethod}) — ${event.reason}",
                createdByName = "System",
                createdAtMs = nowMs
            )
            is DomainEvent.CustomerPaymentRecorded -> RecordActivityEntity(
                id = "act_auto_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = event.orgId,
                entityType = RecordActivityEntity.ENTITY_CUSTOMER,
                entityId = event.customerId,
                activityType = RecordActivityEntity.TYPE_STATUS,
                summary = "${if (event.isAdvance) "Advance" else "Payment"} received: ${String.format(Locale.US, "%.2f", event.amount)} via ${event.paymentMode} (Balance: ${String.format(Locale.US, "%.2f", event.newBalance)})",
                createdByName = "System",
                createdAtMs = nowMs
            )
            is DomainEvent.ReminderSent -> RecordActivityEntity(
                id = "act_auto_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = event.orgId,
                entityType = RecordActivityEntity.ENTITY_CUSTOMER,
                entityId = event.customerId,
                activityType = RecordActivityEntity.TYPE_STATUS,
                summary = "Reminder sent via ${event.channel} for ${String.format(Locale.US, "%.2f", event.amountDue)}",
                createdByName = "System",
                createdAtMs = nowMs
            )
            is DomainEvent.PoReceived -> RecordActivityEntity(
                id = "act_auto_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = event.orgId,
                entityType = RecordActivityEntity.ENTITY_PURCHASE_ORDER,
                entityId = event.poId,
                activityType = RecordActivityEntity.TYPE_STATUS,
                summary = "Goods received (GRN) for ${event.poNumber}",
                createdByName = "System",
                createdAtMs = nowMs
            )
            else -> null
        }
        if (entry != null) {
            try {
                db.recordActivityDao().upsert(entry)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppErrorLogger.logWarning("TIMELINE", "Failed to auto-log timeline event ${entry.entityType}", "DomainEventTimelineSubscriber", e)
            }
        }
    }
}
