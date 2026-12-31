package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.domain.DocStatus
import com.example.core.domain.StockShortfall
import com.example.ui.theme.LocalNexusSemanticColors

/**
 * Reusable ERPNext-style Draft / Submitted / Cancelled badge with optional "Amended from" sub-pill.
 */
@Composable
fun DocStatusBadge(
    docstatus: Int,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    val status = DocStatus.fromCode(docstatus)
    val (bg, fg) = when (status) {
        DocStatus.DRAFT -> semantics.warning.copy(alpha = 0.16f) to semantics.warning
        DocStatus.SUBMITTED -> semantics.success.copy(alpha = 0.16f) to semantics.success
        DocStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = modifier
    ) {
        Text(
            text = "● ${status.label}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun AmendedFromHint(
    amendedFromId: String,
    modifier: Modifier = Modifier
) {
    if (amendedFromId.isBlank()) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Rounded.History,
            contentDescription = "Amended document",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = "Amended revision",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NegativeStockBlockedDialog(
    shortfalls: List<StockShortfall>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Block,
                contentDescription = "Stock blocked",
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Insufficient Stock — Blocked") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Your store's Negative Stock Policy is set to Block. Adjust quantities or receive stock before completing this action.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                shortfalls.forEach { sf ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = sf.toSummaryLine(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).testTag("neg_stock_block_ok_button")
            ) {
                Text("Go Back")
            }
        }
    )
}

@Composable
fun NegativeStockConfirmDialog(
    shortfalls: List<StockShortfall>,
    onGoBack: () -> Unit,
    onProceedAnyway: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    AlertDialog(
        onDismissRequest = onGoBack,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "Negative stock warning",
                tint = semantics.warning
            )
        },
        title = { Text("Sell Below Zero Stock?") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "These items do not have enough recorded stock on hand. You can proceed anyway and reconcile later.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                shortfalls.forEach { sf ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantics.warningContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = sf.toSummaryLine(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = semantics.onWarningContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        },
        dismissButton = {
            Surface(
                onClick = onGoBack,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.heightIn(min = 48.dp).testTag("neg_stock_warn_back_button")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Go Back", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onProceedAnyway,
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantics.warning,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("neg_stock_warn_proceed_button")
            ) {
                Text("Proceed Anyway")
            }
        }
    )
}

@Composable
fun CancelDocumentReasonDialog(
    docNumber: String,
    impactDescription: String,
    onConfirmCancel: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember(docNumber) { mutableStateOf("") }
    val valid = reason.trim().length >= 3

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Cancel,
                contentDescription = "Cancel document",
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Cancel $docNumber?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = impactDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NexusTextField(
                    value = reason,
                    onValueChange = { reason = it.take(180) },
                    label = "Cancellation Reason *",
                    infoTitle = "Audit Reason Required",
                    infoText = "Provide at least 3 characters explaining why this submitted document is being cancelled.",
                    infoExample = "Wrong quantity entered",
                    singleLine = false,
                    maxLines = 2,
                    inputTestTag = "cancel_doc_reason_input",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Keep Active")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmCancel(reason.trim()) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("cancel_doc_confirm_button")
            ) {
                Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cancel Doc")
            }
        }
    )
}
