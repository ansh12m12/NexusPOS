package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalNexusSemanticColors

val NexusControlShape = RoundedCornerShape(14.dp)
private val NON_ALNUM_TAG_REGEX = Regex("[^a-z0-9]+")

/**
 * Flagship styled text input with unified rounded corners, subtle tonal background,
 * crisp focused border, optional clear button, and a built-in Info icon button that
 * explains the field's purpose, format, and example in a clean modal dialog.
 */
@Composable
fun NexusTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    infoTitle: String = label.removeSuffix("*").trim(),
    infoText: String? = null,
    infoExample: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    leadingIcon: ImageVector? = null,
    leadingText: String? = null,
    showClearButton: Boolean = true,
    trailingAction: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    inputTestTag: String? = null
) {
    var showInfoDialog by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val hasTrailingContent = (showClearButton && value.isNotEmpty() && enabled && !readOnly) ||
        trailingAction != null ||
        !infoText.isNullOrBlank()

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        placeholder = placeholder?.let { hint ->
            {
                Text(
                    text = hint,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        supportingText = supportingText?.let { text ->
            {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        leadingIcon = when {
            leadingIcon != null -> {
                {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            !leadingText.isNullOrBlank() -> {
                {
                    Text(
                        text = leadingText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            else -> null
        },
        trailingIcon = if (hasTrailingContent) {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    if (showClearButton && value.isNotEmpty() && enabled && !readOnly) {
                        IconButton(
                            onClick = {
                                haptic.tapLight()
                                onValueChange("")
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear $infoTitle",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    trailingAction?.invoke()
                    if (!infoText.isNullOrBlank()) {
                        IconButton(
                            onClick = {
                                haptic.tapLight()
                                showInfoDialog = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("info_${infoTitle.lowercase().replace(NON_ALNUM_TAG_REGEX, "_")}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Info about $infoTitle",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        } else {
            null
        },
        isError = isError,
        enabled = enabled,
        readOnly = readOnly,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = NexusControlShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = LocalNexusSemanticColors.current.inputFocused,
            unfocusedContainerColor = LocalNexusSemanticColors.current.inputResting,
            disabledContainerColor = LocalNexusSemanticColors.current.inputResting.copy(alpha = 0.5f),
            errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
            unfocusedBorderColor = Color.Transparent,
            errorBorderColor = MaterialTheme.colorScheme.error,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            cursorColor = MaterialTheme.colorScheme.primary
        ),
        modifier = if (inputTestTag != null) modifier.testTag(inputTestTag) else modifier
    )

    if (showInfoDialog && !infoText.isNullOrBlank()) {
        FieldInfoDialog(
            title = infoTitle,
            description = infoText,
            example = infoExample,
            onDismiss = { showInfoDialog = false }
        )
    }
}

@Composable
fun FieldInfoDialog(
    title: String,
    description: String,
    example: String? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!example.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Example:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = example,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            NexusPrimaryButton(
                text = "Got it",
                onClick = onDismiss,
                height = 48.dp,
                fullWidth = false
            )
        }
    )
}

@Composable
fun NexusSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    infoText: String,
    modifier: Modifier = Modifier,
    infoTitle: String = "Search",
    infoExample: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    inputTestTag: String? = null
) {
    NexusTextField(
        value = value,
        onValueChange = onValueChange,
        label = placeholder,
        infoTitle = infoTitle,
        infoText = infoText,
        infoExample = infoExample,
        leadingIcon = Icons.Rounded.Search,
        trailingAction = trailingAction,
        singleLine = true,
        inputTestTag = inputTestTag,
        modifier = modifier
    )
}

@Composable
fun NexusPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    height: Dp = 52.dp,
    fullWidth: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !loading) 0.975f else 1f,
        animationSpec = MotionSpec.snappySpring(),
        label = "primary_btn_scale"
    )
    Button(
        onClick = {
            haptic.confirmTick()
            onClick()
        },
        enabled = enabled && !loading,
        interactionSource = interactionSource,
        shape = NexusControlShape,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 1.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = 48.dp)
            .height(height)
            .scale(scale)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.width(10.dp))
        } else if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NexusSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    height: Dp = 50.dp,
    fullWidth: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = MotionSpec.snappySpring(),
        label = "secondary_btn_scale"
    )
    OutlinedButton(
        onClick = {
            haptic.tapLight()
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = NexusControlShape,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) MaterialTheme.colorScheme.outline.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = 48.dp)
            .height(height)
            .scale(scale)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NexusTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    height: Dp = 48.dp,
    fullWidth: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = MotionSpec.snappySpring(),
        label = "tonal_btn_scale"
    )
    FilledTonalButton(
        onClick = {
            haptic.tapLight()
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = NexusControlShape,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = 48.dp)
            .height(height)
            .scale(scale)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NexusDestructiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    height: Dp = 48.dp,
    fullWidth: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = MotionSpec.snappySpring(),
        label = "destructive_btn_scale"
    )
    Button(
        onClick = {
            haptic.confirmTick()
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = NexusControlShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = 48.dp)
            .height(height)
            .scale(scale)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Immutable
data class NexusNavDestination(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeDot: Boolean = false
)

/**
 * Floating warm-ceramic rounded dock inspired by AppDock:
 * - Soft ceramic tray with subtle top specular rim & elevation
 * - Lifted active ceramic pill with expanding inline label for the selected tab
 * - Subtle vertical hairline divider before the final utility tab ("more")
 * - Guaranteed 48.dp+ touch targets, badgeDot support, and haptic feedback
 */
@Composable
fun NexusNavigationBar(
    destinations: List<NexusNavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val semantics = LocalNexusSemanticColors.current
    val primary = MaterialTheme.colorScheme.primary
    val reducedMotion = rememberReducedMotion()
    val trayBorder = remember(semantics.borderSubtle) {
        BorderStroke(1.dp, semantics.borderSubtle.copy(alpha = 0.85f))
    }
    val activePillBorder = remember(primary, semantics.borderSubtle) {
        BorderStroke(0.75.dp, primary.copy(alpha = 0.16f))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = semantics.dockBackground,
            tonalElevation = NexusElevation.card,
            shadowElevation = NexusElevation.dock,
            shape = RoundedCornerShape(NexusRadius.dock),
            border = trayBorder,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Soft top specular highlight rim
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(1.dp)
                        .background(semantics.dockActivePill.copy(alpha = 0.7f))
                        .align(Alignment.TopCenter)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    destinations.forEachIndexed { index, dest ->
                        val isSelected = dest.id == selectedId
                        val showDividerBefore = destinations.size >= 4 && index == destinations.lastIndex && dest.id == "more"
                        if (showDividerBefore) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(semantics.borderSubtle.copy(alpha = 0.9f))
                            )
                        }
                        val pillBg by animateColorAsState(
                            targetValue = if (isSelected) semantics.dockActivePill else Color.Transparent,
                            animationSpec = tween(if (reducedMotion) 0 else 180),
                            label = "dock_pill_bg"
                        )
                        val pillElev by animateDpAsState(
                            targetValue = if (isSelected) 2.dp else 0.dp,
                            animationSpec = tween(if (reducedMotion) 0 else 160),
                            label = "dock_pill_elev"
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(if (reducedMotion) 0 else 150),
                            label = "dock_icon_tint"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (!reducedMotion && isSelected) 1.05f else 1f,
                            animationSpec = if (reducedMotion) tween(0) else MotionSpec.snappySpring(),
                            label = "dock_icon_scale"
                        )
                        val animatedWeight by animateFloatAsState(
                            targetValue = if (isSelected) 1.55f else 1f,
                            animationSpec = if (reducedMotion) tween(0) else MotionSpec.snappySpring(),
                            label = "dock_pill_weight"
                        )
                        Surface(
                            onClick = {
                                if (!isSelected) haptic.tapLight()
                                onSelect(dest.id)
                            },
                            color = pillBg,
                            shadowElevation = pillElev,
                            shape = RoundedCornerShape(NexusRadius.xl),
                            border = if (isSelected) activePillBorder else null,
                            modifier = Modifier
                                .height(48.dp)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .weight(animatedWeight)
                                .padding(horizontal = 2.dp)
                                .semantics {
                                    selected = isSelected
                                }
                                .testTag("nav_tab_${dest.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(horizontal = if (isSelected) 10.dp else 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                        tint = iconTint,
                                        modifier = Modifier
                                            .size(21.dp)
                                            .scale(iconScale)
                                    )
                                    if (dest.badgeDot) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) semantics.dockActivePill else semantics.dockBackground)
                                                .padding(1.5.dp)
                                                .clip(CircleShape)
                                                .background(semantics.warning)
                                        )
                                    }
                                }
                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = expandHorizontally(if (reducedMotion) tween(0) else MotionSpec.snappySpring()) +
                                        fadeIn(tween(if (reducedMotion) 0 else 130)),
                                    exit = shrinkHorizontally(tween(if (reducedMotion) 0 else 110)) +
                                        fadeOut(tween(if (reducedMotion) 0 else 80))
                                ) {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Matching sleek ceramic navigation rail for tablets/foldables (>= 600.dp).
 */
@Composable
fun NexusNavigationRail(
    destinations: List<NexusNavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val semantics = LocalNexusSemanticColors.current
    val primary = MaterialTheme.colorScheme.primary
    val reducedMotion = rememberReducedMotion()
    Surface(
        color = semantics.dockBackground,
        tonalElevation = NexusElevation.flat,
        modifier = modifier.fillMaxHeight()
    ) {
        Row(modifier = Modifier.fillMaxHeight()) {
            Column(
                modifier = Modifier
                    .width(82.dp)
                    .fillMaxHeight()
                    .padding(vertical = 14.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                destinations.forEach { dest ->
                    val isSelected = dest.id == selectedId
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) semantics.dockActivePill else Color.Transparent,
                        animationSpec = tween(if (reducedMotion) 0 else 180),
                        label = "rail_pill_color"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(if (reducedMotion) 0 else 150),
                        label = "rail_icon_tint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (!reducedMotion && isSelected) 1.06f else 1f,
                        animationSpec = if (reducedMotion) tween(0) else MotionSpec.snappySpring(),
                        label = "rail_icon_scale"
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 56.dp)
                            .clip(RoundedCornerShape(NexusRadius.md))
                            .semantics { selected = isSelected }
                            .clickable(
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) haptic.tapLight()
                                    onSelect(dest.id)
                                }
                            )
                            .padding(vertical = 6.dp)
                            .testTag("rail_tab_${dest.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(NexusRadius.md))
                                .background(pillColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 0.75.dp,
                                            color = primary.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(NexusRadius.md)
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    tint = iconTint,
                                    modifier = Modifier
                                        .size(21.dp)
                                        .scale(iconScale)
                                )
                                if (dest.badgeDot) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) semantics.dockActivePill else semantics.dockBackground)
                                            .padding(1.5.dp)
                                            .clip(CircleShape)
                                            .background(semantics.warning)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            VerticalDivider(thickness = 1.dp, color = semantics.borderSubtle.copy(alpha = 0.85f))
        }
    }
}
