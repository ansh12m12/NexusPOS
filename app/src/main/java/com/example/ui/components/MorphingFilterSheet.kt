package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.config.SavedFilterPreset
import com.example.ui.theme.LocalNexusSemanticColors

@Immutable
data class MorphFilterOption(
    val key: String,
    val label: String,
    val count: Int? = null
)

/**
 * FabFilter-inspired native Compose morphing filter trigger + expandable tabbed filter sheet.
 * Keeps list screens uncluttered by collapsing Status, Tags, and Saved Views behind a single
 * animated filter button that smoothly expands from the bottom-end corner.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MorphingFilterSheetOverlay(
    expanded: Boolean,
    onDismiss: () -> Unit,
    title: String,
    statusOptions: List<MorphFilterOption>,
    selectedStatus: String,
    onSelectStatus: (String) -> Unit,
    tagOptions: List<String> = emptyList(),
    selectedTag: String = "",
    onSelectTag: (String) -> Unit = {},
    savedPresets: List<SavedFilterPreset> = emptyList(),
    activePresetId: String? = null,
    onApplyPreset: (SavedFilterPreset) -> Unit = {},
    onSavePreset: ((String) -> Unit)? = null,
    onDeletePreset: (SavedFilterPreset) -> Unit = {},
    matchingCount: Int,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val semantics = LocalNexusSemanticColors.current

    val tabs = remember(tagOptions.isNotEmpty(), onSavePreset != null, savedPresets.isNotEmpty()) {
        buildList {
            add("STATUS" to "Status")
            if (tagOptions.isNotEmpty()) add("TAGS" to "Tags")
            if (onSavePreset != null || savedPresets.isNotEmpty()) add("VIEWS" to "Saved")
        }
    }
    var activeTabIdx by remember { mutableIntStateOf(0) }
    val safeTabIdx = activeTabIdx.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    val canSave = selectedStatus != "ALL" || selectedTag.isNotBlank()

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(if (reducedMotion) 0 else 160)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 130))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (reducedMotion) fadeIn(tween(0)) else (
                scaleIn(
                    initialScale = 0.3f,
                    transformOrigin = TransformOrigin(0.88f, 0.96f),
                    animationSpec = MotionSpec.foldSpring()
                ) + slideInVertically(MotionSpec.foldSpring()) { it / 6 } + fadeIn(tween(150))
                ),
            exit = if (reducedMotion) fadeOut(tween(0)) else (
                scaleOut(
                    targetScale = 0.25f,
                    transformOrigin = TransformOrigin(0.88f, 0.96f),
                    animationSpec = tween(170)
                ) + slideOutVertically(tween(170)) { it / 8 } + fadeOut(tween(130))
                ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 16.dp)
                .padding(bottom = 76.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("morphing_filter_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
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
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterList,
                                    contentDescription = title,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(9.dp).size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$matchingCount matching result${if (matchingCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("morphing_filter_close")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close filters")
                        }
                    }

                    // Segmented tab bar
                    if (tabs.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                tabs.forEachIndexed { idx, (_, label) ->
                                    val selected = safeTabIdx == idx
                                    Surface(
                                        onClick = {
                                            haptic.tapLight()
                                            activeTabIdx = idx
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                                        shadowElevation = if (selected) 2.dp else 0.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("morph_filter_tab_${label.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Animated tab body
                    val activeTabKey = tabs.getOrNull(safeTabIdx)?.first ?: "STATUS"
                    AnimatedContent(
                        targetState = activeTabKey,
                        transitionSpec = {
                            if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else fadeIn(tween(140)) togetherWith fadeOut(tween(90))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp, max = 230.dp)
                            .verticalScroll(rememberScrollState()),
                        label = "morph_filter_tab_content"
                    ) { tabKey ->
                        when (tabKey) {
                            "TAGS" -> {
                                MagnetTagFilterStrip(
                                    tags = tagOptions,
                                    selectedTags = if (selectedTag.isBlank()) emptySet() else setOf(selectedTag),
                                    onToggleTag = { tag ->
                                        val isSel = selectedTag.equals(tag, ignoreCase = true)
                                        onSelectTag(if (isSel) "" else tag)
                                    },
                                    onClearAll = { onSelectTag("") },
                                    testTagPrefix = "morph_tag"
                                )
                            }
                            "VIEWS" -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (savedPresets.isEmpty()) {
                                        Text(
                                            text = "No saved views yet. Pick a status or tag and tap Save Current View.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        savedPresets.forEach { preset ->
                                            val isSel = activePresetId == preset.id
                                            var isDeleting by remember(preset.id) { mutableStateOf(false) }
                                            SmokeDeleteRow(
                                                isDeleting = isDeleting,
                                                onDeleteFinished = {
                                                    isDeleting = false
                                                    onDeletePreset(preset)
                                                }
                                            ) {
                                                Surface(
                                                    onClick = {
                                                        haptic.confirmTick()
                                                        onApplyPreset(preset)
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(preset.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                            val detail = buildString {
                                                                append(preset.filterKey)
                                                                if (preset.tagFilter.isNotBlank()) append(" · #${preset.tagFilter}")
                                                            }
                                                            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                        IconButton(
                                                            onClick = { isDeleting = true },
                                                            enabled = !isDeleting
                                                        ) {
                                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete saved view", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (onSavePreset != null) {
                                        val saveBg = if (canSave) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow
                                        val saveFg = if (canSave) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        Surface(
                                            onClick = {
                                                presetName = ""
                                                showSaveDialog = true
                                            },
                                            enabled = canSave,
                                            shape = RoundedCornerShape(14.dp),
                                            color = saveBg,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = saveFg, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Save Current View", style = MaterialTheme.typography.labelLarge, color = saveFg)
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    statusOptions.forEach { opt ->
                                        val labelText = if (opt.count != null) "${opt.label} (${opt.count})" else opt.label
                                        CapsuleFilterChip(
                                            label = labelText,
                                            selected = selectedStatus == opt.key,
                                            onClick = {
                                                haptic.tapLight()
                                                onSelectStatus(opt.key)
                                            },
                                            modifier = Modifier.testTag("morph_status_${opt.key.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))

                    // Action bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                haptic.tapLight()
                                onResetAll()
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("morphing_filter_reset")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                        Button(
                            onClick = {
                                haptic.confirmTick()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("morphing_filter_apply")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Show $matchingCount")
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog && onSavePreset != null) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Filter View") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it.take(24) },
                    label = { Text("View Name") },
                    placeholder = { Text("e.g. Reorder Fast Movers") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Compact pill button used alongside search bars to trigger [MorphingFilterSheetOverlay].
 */
@Composable
fun MorphingFilterTriggerButton(
    activeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val isFiltered = activeCount > 0
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(14.dp),
        color = if (isFiltered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shadowElevation = if (isFiltered) 2.dp else 1.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .springPressScale(interaction, reducedMotion, pressedScale = 0.94f)
            .testTag("morphing_filter_trigger")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.FilterList,
                contentDescription = "Open filters",
                tint = if (isFiltered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Filters",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (isFiltered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            if (isFiltered) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                ) {
                    AnimatedCountBadge(
                        text = activeCount.toString(),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}
