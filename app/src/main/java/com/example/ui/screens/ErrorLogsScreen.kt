package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.automation.MessageDispatcher
import com.example.core.diagnostics.AppErrorLogger
import com.example.core.diagnostics.DownloadsLogWriter
import com.example.core.diagnostics.ErrorLogEntry
import com.example.core.diagnostics.ErrorSeverity
import com.example.core.util.NexusFormatters
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.DateGroupHeader
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle

private enum class ErrorFilter(val label: String) {
    ALL("All"),
    FATAL("Crashes"),
    ERROR("Errors"),
    WARNING("Warnings")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ErrorLogsScreen(
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val entries by AppErrorLogger.entries.collectAsStateWithLifecycle()
    val lastLocation by AppErrorLogger.lastSavedLocation.collectAsStateWithLifecycle()

    var activeFilter by remember { mutableStateOf(ErrorFilter.ALL) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val filtered = remember(entries, activeFilter) {
        when (activeFilter) {
            ErrorFilter.ALL -> entries
            ErrorFilter.FATAL -> entries.filter { it.severity == ErrorSeverity.FATAL }
            ErrorFilter.ERROR -> entries.filter { it.severity == ErrorSeverity.ERROR }
            ErrorFilter.WARNING -> entries.filter { it.severity == ErrorSeverity.WARNING }
        }
    }
    val grouped = remember(filtered) {
        filtered.groupBy { formatLedgerDateHeader(it.timestampMs) }
    }
    val dailyFilePath = remember(lastLocation) {
        lastLocation ?: "Downloads/${DownloadsLogWriter.SUBFOLDER_NAME}/${DownloadsLogWriter.dailyFileName()}"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBar(
            title = { Text("Error Logs & Diagnostics") },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("error_logs_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (entries.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.testTag("error_logs_clear_button")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear error logs",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .testTag("error_logs_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Storage Info Card
                item {
                    val semantics = LocalNexusSemanticColors.current
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Auto-saved to Downloads",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = dailyFilePath,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Whenever a crash or error happens, NexusPOS saves it automatically to your Downloads folder. Sensitive details like PINs, emails, keys, and full phone numbers are masked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        val res = AppErrorLogger.exportFullReportToDownloads()
                                        if (res != null) {
                                            onShowMessage("Saved report to ${res.displayLocation}")
                                        } else {
                                            onShowMessage("Could not save error report file.")
                                        }
                                    },
                                    shape = RoundedCornerShape(NexusRadius.md),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("error_logs_export_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save Report", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Surface(
                                    onClick = {
                                        val text = AppErrorLogger.formatLogFileContent(entries)
                                        MessageDispatcher.openShareSheet(context, text, "Share NexusPOS Error Report")
                                    },
                                    shape = RoundedCornerShape(NexusRadius.md),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("error_logs_share_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Share", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    onClick = {
                                        val res = AppErrorLogger.logDiagnosticTest()
                                        if (res != null) {
                                            onShowMessage("Test log saved to ${res.displayLocation}")
                                        } else {
                                            onShowMessage("Could not create test log file.")
                                        }
                                    },
                                    shape = RoundedCornerShape(NexusRadius.md),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("error_logs_test_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Create Test Log", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Surface(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(AppErrorLogger.formatLogFileContent(entries)))
                                        onShowMessage("Error report copied")
                                    },
                                    shape = RoundedCornerShape(NexusRadius.md),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("error_logs_copy_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy error report", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            if (entries.isNotEmpty()) {
                                Text(
                                    text = "${entries.count { it.severity == ErrorSeverity.FATAL }} crash · ${entries.count { it.severity == ErrorSeverity.ERROR }} error · ${entries.count { it.severity == ErrorSeverity.WARNING }} warning",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Filter Chips
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        ErrorFilter.entries.forEach { f ->
                            CapsuleFilterChip(
                                label = f.label,
                                selected = activeFilter == f,
                                onClick = { activeFilter = f },
                                modifier = Modifier.testTag("error_filter_${f.name.lowercase()}")
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = LocalNexusSemanticColors.current.success,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text("No errors recorded", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Tap 'Create Test Log' above anytime to confirm a file is saved in Downloads/NexusPOS.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    grouped.forEach { (dateLabel, dayEntries) ->
                        item(key = "hdr_$dateLabel") {
                            DateGroupHeader(
                                dateLabel = dateLabel,
                                summaryText = "${dayEntries.size} ${if (dayEntries.size == 1) "entry" else "entries"}"
                            )
                        }
                        items(dayEntries, key = { it.id }) { entry ->
                            ErrorLogItemCard(
                                entry = entry,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(AppErrorLogger.formatLogFileContent(listOf(entry))))
                                    onShowMessage("Copied error entry")
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Error History?") },
            text = { Text("This clears the in-app log history. Files already saved inside your Downloads/NexusPOS folder are not deleted.") },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppErrorLogger.clearLogs()
                        showClearConfirm = false
                        onShowMessage("Cleared in-app error history")
                    }
                ) { Text("Clear") }
            }
        )
    }
}

@Composable
private fun ErrorLogItemCard(
    entry: ErrorLogEntry,
    onCopy: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    var expanded by remember { mutableStateOf(false) }


    val (badgeBg, badgeFg, accentColor) = when (entry.severity) {
        ErrorSeverity.FATAL -> Triple(semantics.expenseContainer, semantics.expense, semantics.expense)
        ErrorSeverity.ERROR -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiary)
        ErrorSeverity.WARNING -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondary)
    }

    Surface(
        shape = RoundedCornerShape(NexusRadius.md),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Column(
                modifier = Modifier.weight(1f).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = RoundedCornerShape(50), color = badgeBg) {
                            Text(
                                text = "● ${entry.severity.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeFg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    Text(
                        text = entry.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = NexusFormatters.formatTimeSeconds(entry.timestampMs),
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.screenOrAction.ifBlank { "Tap to expand details" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy entry",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (entry.stackTrace.isNotBlank()) {
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expanded) "Collapse stack trace" else "Expand stack trace",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            AnimatedVisibility(visible = expanded && entry.stackTrace.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = entry.stackTrace,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            }
        }
    }
}
