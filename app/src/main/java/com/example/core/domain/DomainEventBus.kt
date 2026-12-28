package com.example.core.domain

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface DomainEvent {
    data class SaleSubmitted(val orgId: String, val saleId: String, val invoiceNo: String, val grandTotal: Double) : DomainEvent
    data class SaleCancelled(val orgId: String, val saleId: String, val invoiceNo: String) : DomainEvent
    data class SaleReturned(val orgId: String, val saleId: String, val invoiceNo: String, val refundAmount: Double, val refundMethod: String, val reason: String) : DomainEvent
    data class CustomerPaymentRecorded(val orgId: String, val customerId: String, val amount: Double, val paymentMode: String, val isAdvance: Boolean, val newBalance: Double) : DomainEvent
    data class ReminderSent(val orgId: String, val customerId: String, val customerName: String, val amountDue: Double, val channel: String) : DomainEvent
    data class PoReceived(val orgId: String, val poId: String, val poNumber: String) : DomainEvent
    data class ActivityAdded(val orgId: String, val entityType: String, val entityId: String, val activityType: String) : DomainEvent
    data class FollowUpCompleted(val orgId: String, val activityId: String, val entityType: String, val entityId: String) : DomainEvent
    data class ProductTagsUpdated(val orgId: String, val productId: String, val tagsCsv: String) : DomainEvent
    data class FilterPresetChanged(val orgId: String, val scope: String) : DomainEvent
}

/**
 * Lightweight in-process event bus decoupling core transactions from side effects
 * (timeline refreshes, notifications, analytics, and future sync hooks).
 */
class DomainEventBus {
    private val _events = MutableSharedFlow<DomainEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<DomainEvent> = _events.asSharedFlow()

    fun emit(event: DomainEvent) {
        _events.tryEmit(event)
    }
}
