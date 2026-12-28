package com.example.core.data

import com.example.core.database.RecordActivityEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.domain.DomainEvent
import com.example.core.domain.DomainEventBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
                summary = "Submitted ${event.invoiceNo} (Total: ${"%.2f".format(event.grandTotal)})",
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
                summary = "Returned ${event.invoiceNo} (Refund: ${"%.2f".format(event.refundAmount)} via ${event.refundMethod}) — ${event.reason}",
                createdByName = "System",
                createdAtMs = nowMs
            )
            is DomainEvent.CustomerPaymentRecorded -> RecordActivityEntity(
                id = "act_auto_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = event.orgId,
                entityType = RecordActivityEntity.ENTITY_CUSTOMER,
                entityId = event.customerId,
                activityType = RecordActivityEntity.TYPE_STATUS,
                summary = "${if (event.isAdvance) "Advance" else "Payment"} received: ${"%.2f".format(event.amount)} via ${event.paymentMode} (Balance: ${"%.2f".format(event.newBalance)})",
                createdByName = "System",
                createdAtMs = nowMs
            )
            is DomainEvent.ReminderSent -> RecordActivityEntity(
                id = "act_auto_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = event.orgId,
                entityType = RecordActivityEntity.ENTITY_CUSTOMER,
                entityId = event.customerId,
                activityType = RecordActivityEntity.TYPE_STATUS,
                summary = "Reminder sent via ${event.channel} for ${"%.2f".format(event.amountDue)}",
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
            runCatching { db.recordActivityDao().upsert(entry) }
        }
    }
}
