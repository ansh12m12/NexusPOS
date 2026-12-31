package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.core.config.SavedFilterPreset
import com.example.ui.theme.LocalNexusSemanticColors

/**
 * Horizontal strip of saved one-tap filter presets inspired by AureusERP's Table Views plugin.
 * Shows saved views as chips with quick removal and a "Save View" button for the active filter.
 */
@Composable
fun SavedFilterPresetsBar(
    presets: List<SavedFilterPreset>,
    activePresetId: String?,
    canSaveCurrent: Boolean,
    onApplyPreset: (SavedFilterPreset) -> Unit,
    onSavePreset: (name: String) -> Unit,
    onDeletePreset: (SavedFilterPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    if (presets.isEmpty() && !canSaveCurrent) return
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val semantics = LocalNexusSemanticColors.current
        presets.forEach { preset ->
            val selected = activePresetId == preset.id
            val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer else semantics.tonalSurface
            val fgColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            Surface(
                onClick = { onApplyPreset(preset) },
                shape = RoundedCornerShape(14.dp),
                color = bgColor,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("saved_preset_chip_${preset.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 12.dp, end = if (selected) 0.dp else 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = fgColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = fgColor,
                        maxLines = 1
                    )
                    if (selected) {
                        IconButton(
                            onClick = { onDeletePreset(preset) },
                            modifier = Modifier.testTag("delete_preset_${preset.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove saved view",
                                tint = fgColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
        if (canSaveCurrent) {
            TextButton(
                onClick = {
                    presetName = ""
                    showSaveDialog = true
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_filter_preset_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdd,
                    contentDescription = "Save current filter view",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Save View", style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Filter View") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it.take(24) },
                    label = { Text("View Name") },
                    placeholder = { Text("e.g. Fast Movers Low") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("save_preset_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = presetName.trim()
                        if (trimmed.isNotEmpty()) {
                            onSavePreset(trimmed)
                            showSaveDialog = false
                        }
                    },
                    enabled = presetName.trim().isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("save_preset_confirm_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSaveDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
