package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.ActivityRepository
import com.example.core.database.RecordActivityEntity
import com.example.core.domain.StoreContext
import com.example.ui.theme.LocalNexusSemanticColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.example.core.util.NexusFormatters
import java.util.Date
import java.util.Locale

/**
 * AureusERP-inspired Chatter & Follow-up Timeline bottom sheet usable across
 * Customers (Khata), Sales/Quotes/Invoices, and Purchase Orders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordTimelineSheet(
    title: String,
    subtitle: String = "",
    entityType: String,
    entityId: String,
    storeContext: StoreContext,
    activityRepo: ActivityRepository,
    scope: CoroutineScope,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantics = LocalNexusSemanticColors.current
    val activitiesFlow = remember(storeContext.orgId, entityType, entityId) {
        activityRepo.observeForRecord(storeContext.orgId, entityType, entityId)
    }
    val activities by activitiesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var draftType by remember { mutableStateOf(RecordActivityEntity.TYPE_NOTE) }
    var draftText by remember { mutableStateOf("") }
    var dueOffsetMs by remember { mutableLongStateOf(86_400_000L) } // default Tomorrow
    var deletingIds by remember { mutableStateOf(setOf<String>()) }
    val nowMs = System.currentTimeMillis()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = "Activity timeline",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp).size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("timeline_close_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close timeline")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(RecordActivityEntity.TYPE_NOTE, "Note", Icons.Rounded.StickyNote2),
                    Triple(RecordActivityEntity.TYPE_FOLLOW_UP, "Follow-up", Icons.Rounded.Event),
                    Triple(RecordActivityEntity.TYPE_CALL, "Call Log", Icons.Rounded.Call)
                ).forEach { (code, label, icon) ->
                    CapsuleFilterChip(
                        label = label,
                        selected = draftType == code,
                        onClick = { draftType = code },
                        leadingIcon = icon,
                        modifier = Modifier.testTag("timeline_type_${code.lowercase()}")
                    )
                }
            }

            AnimatedVisibility(visible = draftType == RecordActivityEntity.TYPE_FOLLOW_UP) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Today" to 3_600_000L * 4,
                        "Tomorrow" to 86_400_000L,
                        "In 3 Days" to 86_400_000L * 3,
                        "Next Week" to 86_400_000L * 7
                    ).forEach { (label, offset) ->
                        CapsuleFilterChip(
                            label = label,
                            selected = dueOffsetMs == offset,
                            onClick = { dueOffsetMs = offset }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it.take(400) },
                    placeholder = {
                        Text(
                            when (draftType) {
                                RecordActivityEntity.TYPE_FOLLOW_UP -> "e.g. Call regarding pending balance"
                                RecordActivityEntity.TYPE_CALL -> "e.g. Spoke with owner, promised Friday"
                                else -> "Add an internal note for your team..."
                            }
                        )
                    },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timeline_input_field")
                )
                PaperPlaneSendButton(
                    onClick = {
                        val msg = draftText.trim()
                        if (msg.isEmpty()) return@PaperPlaneSendButton
                        val due = if (draftType == RecordActivityEntity.TYPE_FOLLOW_UP) {
                            System.currentTimeMillis() + dueOffsetMs
                        } else 0L
                        scope.launch {
                            activityRepo.addActivity(
                                ctx = storeContext,
                                entityType = entityType,
                                entityId = entityId,
                                activityType = draftType,
                                summary = msg,
                                dueAtMs = due
                            ).onSuccess {
                                draftText = ""
                                onShowMessage(
                                    if (draftType == RecordActivityEntity.TYPE_FOLLOW_UP) "Follow-up scheduled" else "Added to timeline"
                                )
                            }.onFailure {
                                onShowMessage(it.message ?: "Failed to save note")
                            }
                        }
                    },
                    enabled = draftText.isNotBlank(),
                    contentDescription = "Post activity",
                    modifier = Modifier.testTag("timeline_send_button")
                )
            }

            HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))

            if (activities.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "No activity yet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Log internal notes, phone calls, or schedule follow-up reminders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(activities, key = { it.id }, contentType = { it.activityType }) { act ->
                        val isFollowUp = act.activityType == RecordActivityEntity.TYPE_FOLLOW_UP
                        val isOverdue = isFollowUp && !act.isDone && act.dueAtMs > 0L && act.dueAtMs < nowMs
                        SmokeDeleteRow(
                            isDeleting = act.id in deletingIds,
                            onDeleteFinished = {
                                deletingIds = deletingIds - act.id
                                scope.launch {
                                    activityRepo.deleteActivity(act.id, expectedOrgId = storeContext.orgId)
                                }
                            }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isOverdue) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isFollowUp) {
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    activityRepo.setFollowUpDone(storeContext.orgId, act.id, !act.isDone)
                                                }
                                            },
                                            modifier = Modifier.testTag("timeline_done_${act.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (act.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = if (act.isDone) "Mark pending" else "Mark done",
                                                tint = if (act.isDone) semantics.success else if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.padding(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = when (act.activityType) {
                                                    RecordActivityEntity.TYPE_CALL -> Icons.Rounded.Call
                                                    RecordActivityEntity.TYPE_STATUS -> Icons.Rounded.History
                                                    else -> Icons.Rounded.StickyNote2
                                                },
                                                contentDescription = act.activityType,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(6.dp).size(16.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = act.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            textDecoration = if (act.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                            color = if (act.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "${act.createdByName.ifBlank { "Staff" }} · ${NexusFormatters.formatDateDotTime(act.createdAtMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (isFollowUp && act.dueAtMs > 0L) {
                                                Text(
                                                    text = if (act.isDone) "Done" else if (isOverdue) "Overdue (${NexusFormatters.formatDateShort(act.dueAtMs)})" else "Due ${NexusFormatters.formatDateShort(act.dueAtMs)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (act.isDone) semantics.success else if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            deletingIds = deletingIds + act.id
                                        },
                                        enabled = act.id !in deletingIds,
                                        modifier = Modifier.testTag("timeline_delete_${act.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete activity",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.size(4.dp))
        }
    }
}

/**
 * Cross-module queue sheet launched from the Home "Follow-ups" Action Queue card.
 * Lists all open/overdue follow-ups across Customers, Sales, and Purchase Orders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenFollowUpsQueueSheet(
    orgId: String,
    activityRepo: ActivityRepository,
    scope: CoroutineScope,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantics = LocalNexusSemanticColors.current
    val itemsFlow = remember(orgId) { activityRepo.observeOpenFollowUps(orgId) }
    val items by itemsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var deletingQueueIds by remember { mutableStateOf(setOf<String>()) }
    val nowMs = System.currentTimeMillis()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Event,
                            contentDescription = "Open follow-ups",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp).size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Open Follow-ups",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${items.size} pending across Customers, Sales & POs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("followups_queue_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close follow-ups")
                }
            }

            HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))

            if (items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = semantics.success,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "All follow-ups completed",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Schedule reminders from any Customer, Quote, Invoice, or PO timeline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }, contentType = { "follow_up_row" }) { act ->
                        val isOverdue = act.dueAtMs > 0L && act.dueAtMs < nowMs
                        val entityLabel = when (act.entityType) {
                            RecordActivityEntity.ENTITY_CUSTOMER -> "Customer"
                            RecordActivityEntity.ENTITY_PURCHASE_ORDER -> "PO"
                            else -> "Sale"
                        }
                        SmokeDeleteRow(
                            isDeleting = act.id in deletingQueueIds,
                            onDeleteFinished = {
                                deletingQueueIds = deletingQueueIds - act.id
                                scope.launch { activityRepo.deleteActivity(act.id, expectedOrgId = orgId) }
                            }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isOverdue) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                activityRepo.setFollowUpDone(orgId, act.id, true)
                                                onShowMessage("Follow-up completed")
                                            }
                                        },
                                        modifier = Modifier.testTag("queue_done_${act.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = "Mark follow-up done",
                                            tint = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = act.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = entityLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (act.dueAtMs > 0L) {
                                                Text(
                                                    text = if (isOverdue) "Overdue (${NexusFormatters.formatDateShort(act.dueAtMs)})" else "Due ${NexusFormatters.formatDateShort(act.dueAtMs)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            deletingQueueIds = deletingQueueIds + act.id
                                        },
                                        enabled = act.id !in deletingQueueIds,
                                        modifier = Modifier.testTag("queue_delete_${act.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete follow-up",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.size(4.dp))
        }
    }
}

