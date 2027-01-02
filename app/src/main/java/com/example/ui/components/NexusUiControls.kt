package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.theme.LocalNexusStyleTokens
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalNexusSemanticColors
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        onValueChange = { next ->
            val clean = if (singleLine && (next.indexOf('\n') >= 0 || next.indexOf('\r') >= 0)) {
                next.replace("\r", "").replace("\n", "")
            } else {
                next
            }
            onValueChange(clean)
        },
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.56f),
                                modifier = Modifier.size(18.dp)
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
        shape = RoundedCornerShape(LocalNexusStyleTokens.current.cornerMd),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = LocalNexusSemanticColors.current.inputFocused,
            unfocusedContainerColor = LocalNexusSemanticColors.current.inputResting,
            disabledContainerColor = LocalNexusSemanticColors.current.inputResting.copy(alpha = 0.5f),
            errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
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
    NexusFormDialog(
        title = title,
        icon = Icons.Rounded.Info,
        confirmLabel = "Got it",
        dismissLabel = "Close",
        onConfirm = onDismiss,
        onDismiss = onDismiss
    ) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!example.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(LocalNexusStyleTokens.current.cornerMd),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Example",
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
    val focusManager = LocalFocusManager.current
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
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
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
            .graphicsLayer { scaleX = scale; scaleY = scale }
    ) {
        if (loading) {
            CookbookBouncingDotsLoader(
                dotColor = MaterialTheme.colorScheme.onPrimary,
                dotSize = 7.dp
            )
        } else {
            if (leadingIcon != null) {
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
    Surface(
        onClick = {
            haptic.tapLight()
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = NexusControlShape,
        color = if (enabled) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = 48.dp)
            .height(height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            val fg = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
            .graphicsLayer { scaleX = scale; scaleY = scale }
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
            .graphicsLayer { scaleX = scale; scaleY = scale }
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
 * Floating luminous dock:
 * - Only the active tab expands to show its label beside the icon; inactive tabs are clean icons
 * - One continuous morphing capsule wraps BOTH the icon and its side-by-side label
 * - Dark mode keeps full Lumen touch-reactive glow, specular rim, and bottom filament
 * - Light mode uses a clean, calm tonal capsule with subtle shadow (no harsh white washout)
 */
@Composable
fun NexusNavigationBar(
    destinations: List<NexusNavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (destinations.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val semantics = LocalNexusSemanticColors.current
    val style = LocalNexusStyleTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val selectedIdx = destinations.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val tabCount = destinations.size
    val activeWeightTarget = 1.95f
    val inactiveWeightTarget = 1f
    val totalTargetWeight = (inactiveWeightTarget * (tabCount - 1) + activeWeightTarget).coerceAtLeast(1f)

    fun slotStartFrac(index: Int): Float = (index * inactiveWeightTarget) / totalTargetWeight
    fun slotEndFrac(index: Int): Float = slotStartFrac(index) + (activeWeightTarget / totalTargetWeight)

    var prevIdx by remember(tabCount) { mutableIntStateOf(selectedIdx) }

    // Pure normalized fractions (0f..1f) — completely decoupled from layout callbacks so
    // app switching, resume, rotation, keyboard resize, and weight animation NEVER cancel
    // or jump the capsule pill.
    val leadingFrac = remember(tabCount) { Animatable(slotStartFrac(selectedIdx)) }
    val trailingFrac = remember(tabCount) { Animatable(slotEndFrac(selectedIdx)) }
    val activeGlowFrac = remember(tabCount) {
        Animatable((slotStartFrac(selectedIdx) + slotEndFrac(selectedIdx)) * 0.5f)
    }
    val touchGlowFrac = remember(tabCount) {
        Animatable((slotStartFrac(selectedIdx) + slotEndFrac(selectedIdx)) * 0.5f)
    }
    val touchGlowAlpha = remember { Animatable(0f) }
    val pressAmount = remember { Animatable(0f) }

    val tabWeightStates = destinations.mapIndexed { idx, dest ->
        val isSel = dest.id == selectedId
        animateFloatAsState(
            targetValue = if (isSel) activeWeightTarget else inactiveWeightTarget,
            animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.78f, stiffness = 360f),
            label = "dock_weight_$idx"
        )
    }

    LaunchedEffect(selectedIdx, tabCount, reducedMotion) {
        val targetStart = slotStartFrac(selectedIdx)
        val targetEnd = slotEndFrac(selectedIdx)
        val targetCenter = (targetStart + targetEnd) * 0.5f
        val movingRight = selectedIdx >= prevIdx
        val changed = selectedIdx != prevIdx
        prevIdx = selectedIdx

        if (!changed || reducedMotion) {
            leadingFrac.snapTo(targetStart)
            trailingFrac.snapTo(targetEnd)
            activeGlowFrac.snapTo(targetCenter)
        } else {
            val fastSpec = spring<Float>(dampingRatio = 0.74f, stiffness = 500f)
            val slowSpec = spring<Float>(dampingRatio = 0.82f, stiffness = 280f)
            launch { leadingFrac.animateTo(targetStart, if (movingRight) slowSpec else fastSpec) }
            launch { trailingFrac.animateTo(targetEnd, if (movingRight) fastSpec else slowSpec) }
            launch { activeGlowFrac.animateTo(targetCenter, spring(dampingRatio = 0.80f, stiffness = 320f)) }
        }
    }

    val dockShape = RoundedCornerShape(style.dockCorner)
    val darkTopWash = Color.White.copy(alpha = 0.08f)
    val dockBodyColor = if (isDark) semantics.dockBackground.copy(alpha = 0.94f) else semantics.dockBackground

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color.Transparent,
            tonalElevation = NexusElevation.flat,
            shadowElevation = if (isDark) (style.dockElevation + 4.dp).coerceAtMost(14.dp) else style.dockElevation.coerceAtLeast(3.dp),
            shape = dockShape,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = if (reducedMotion) 0f else pressAmount.value
                    val s = 1f - p * (if (isDark) 0.014f else 0.008f)
                    scaleX = s
                    scaleY = s
                    if (isDark) {
                        val activeCenterFrac = activeGlowFrac.value.coerceIn(0f, 1f)
                        val tiltAnchor = if (touchGlowAlpha.value > 0.02f) touchGlowFrac.value else activeCenterFrac
                        rotationY = ((tiltAnchor - 0.5f) * 3.6f * p)
                        rotationX = (-1.6f * p)
                        cameraDistance = 12f * density
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(dockShape)
                    .pointerInput(tabCount, reducedMotion) {
                        if (reducedMotion) return@pointerInput
                        var wasPressed = false
                        try {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val anyPressed = event.changes.any { it.pressed }
                                    val change = event.changes.firstOrNull()
                                    if (anyPressed && change != null && size.width > 0) {
                                        val xFrac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        val justPressed = !wasPressed
                                        wasPressed = true
                                        scope.launch {
                                            touchGlowFrac.snapTo(xFrac)
                                            if (justPressed) {
                                                launch { touchGlowAlpha.animateTo(1f, tween(110)) }
                                                launch { pressAmount.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 500f)) }
                                            }
                                        }
                                    } else if (wasPressed) {
                                        wasPressed = false
                                        scope.launch {
                                            launch { touchGlowAlpha.animateTo(0f, tween(240)) }
                                            launch { pressAmount.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 360f)) }
                                        }
                                    }
                                }
                            }
                        } finally {
                            // Ensure press tilt / glow never sticks if the user switches apps mid-touch.
                            withContext(NonCancellable) {
                                touchGlowAlpha.snapTo(0f)
                                pressAmount.snapTo(0f)
                            }
                        }
                    }
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        val horizPad = 6.dp.toPx()
                        val innerW = (w - horizPad * 2f).coerceAtLeast(1f)
                        val baseCorner = style.dockCorner.toPx()

                        // 1. Floating dock background (crisp clean surface in light mode, glass sheen in dark mode)
                        drawRoundRect(
                            color = dockBodyColor,
                            cornerRadius = CornerRadius(baseCorner, baseCorner)
                        )
                        if (isDark) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(darkTopWash, Color.Transparent),
                                    startY = 0f,
                                    endY = h * 0.54f
                                ),
                                cornerRadius = CornerRadius(baseCorner, baseCorner)
                            )
                        }

                        // Compute capsule bounds analytically from normalized fractions in draw phase
                        val rawL = minOf(leadingFrac.value, trailingFrac.value) * innerW
                        val rawR = maxOf(leadingFrac.value, trailingFrac.value) * innerW
                        val pillL = (horizPad + rawL + 2.dp.toPx()).coerceAtLeast(horizPad)
                        val pillR = (horizPad + rawR - 2.dp.toPx()).coerceAtMost(w - horizPad)
                        val pillW = (pillR - pillL).coerceAtLeast(44.dp.toPx())
                        val pillH = h - 14.dp.toPx()
                        val pillTop = (h - pillH) / 2f
                        val pillCx = pillL + pillW / 2f

                        // 2. Dark mode ambient Lumen glow behind active pill (disabled in light mode for crisp clarity)
                        if (isDark) {
                            val glowCx = horizPad + activeGlowFrac.value * innerW
                            val glowRadius = (pillW * 0.85f).coerceAtLeast(52.dp.toPx())
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        primary.copy(alpha = 0.28f),
                                        primaryContainer.copy(alpha = 0.11f),
                                        Color.Transparent
                                    ),
                                    center = Offset(glowCx, h * 0.5f),
                                    radius = glowRadius
                                ),
                                center = Offset(glowCx, h * 0.5f),
                                radius = glowRadius
                            )
                        }

                        // 3. Touch-reactive feedback (luminous beam in dark mode; ultra-subtle tint pulse in light mode)
                        val tAlpha = touchGlowAlpha.value
                        if (tAlpha > 0.01f) {
                            val touchCx = touchGlowFrac.value * w
                            val beamRadius = if (isDark) 78.dp.toPx() else 50.dp.toPx()
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = if (isDark) {
                                        listOf(
                                            Color.White.copy(alpha = 0.20f * tAlpha),
                                            primary.copy(alpha = 0.20f * tAlpha),
                                            Color.Transparent
                                        )
                                    } else {
                                        listOf(
                                            primary.copy(alpha = 0.065f * tAlpha),
                                            Color.Transparent
                                        )
                                    },
                                    center = Offset(touchCx, h * if (isDark) 0.24f else 0.5f),
                                    radius = beamRadius
                                ),
                                center = Offset(touchCx, h * if (isDark) 0.24f else 0.5f),
                                radius = beamRadius
                            )
                        }

                        // 4. Full enclosing active capsule wrapping BOTH icon AND side-by-side label
                        if (isDark) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        primary.copy(alpha = 0.28f),
                                        semantics.dockActivePill.copy(alpha = 0.90f)
                                    ),
                                    startY = pillTop,
                                    endY = pillTop + pillH
                                ),
                                topLeft = Offset(pillL, pillTop),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                            )
                            // Luminous bottom filament bar in dark mode
                            val barW = (pillW * 0.36f).coerceIn(18.dp.toPx(), 34.dp.toPx())
                            val barH = 2.4.dp.toPx()
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        primary.copy(alpha = 0.20f),
                                        primary,
                                        primary.copy(alpha = 0.20f)
                                    ),
                                    startX = pillCx - barW / 2f,
                                    endX = pillCx + barW / 2f
                                ),
                                topLeft = Offset(pillCx - barW / 2f, h - 4.5.dp.toPx()),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                            )
                            // Top specular rim catching light above active tab & finger (dark mode only)
                            val rimCx = if (tAlpha > 0.05f) {
                                pillCx * (1f - tAlpha) + (touchGlowFrac.value * w) * tAlpha
                            } else pillCx
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.04f),
                                        primary.copy(alpha = 0.45f),
                                        Color.White.copy(alpha = 0.55f),
                                        primary.copy(alpha = 0.45f),
                                        Color.White.copy(alpha = 0.04f)
                                    ),
                                    startX = rimCx - 92.dp.toPx(),
                                    endX = rimCx + 92.dp.toPx()
                                ),
                                start = Offset(baseCorner * 0.55f, 0.8.dp.toPx()),
                                end = Offset(w - baseCorner * 0.55f, 0.8.dp.toPx()),
                                strokeWidth = 1.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        } else {
                            // Calm, crisp tonal capsule in light mode (no glowing halo or white streak)
                            drawRoundRect(
                                color = primaryContainer.copy(alpha = 0.88f),
                                topLeft = Offset(pillL, pillTop),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                            )
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    destinations.forEachIndexed { idx, dest ->
                        val isSelected = dest.id == selectedId
                        val activeContentColor = if (isDark) primary else onPrimaryContainer
                        val iconTint by animateColorAsState(
                            targetValue = if (isSelected) activeContentColor else onSurfaceVariant,
                            animationSpec = tween(if (reducedMotion) 0 else 150),
                            label = "dock_icon_tint"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (!reducedMotion && isSelected) 1.08f else 1f,
                            animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.62f, stiffness = 420f),
                            label = "dock_icon_scale"
                        )
                        Box(
                            modifier = Modifier
                                .height(52.dp)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .weight(tabWeightStates[idx].value)
                                .clip(RoundedCornerShape(style.cornerLg))
                                .semantics { selected = isSelected }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        if (!isSelected) haptic.tapLight()
                                        onSelect(dest.id)
                                    }
                                )
                                .testTag("nav_tab_${dest.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                        tint = iconTint,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                    )
                                    if (dest.badgeDot) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) primaryContainer else dockBodyColor)
                                                .padding(1.5.dp)
                                                .clip(CircleShape)
                                                .background(semantics.expense)
                                        )
                                    }
                                }
                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = if (reducedMotion) fadeIn(tween(0)) else expandHorizontally(
                                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 380f),
                                        expandFrom = Alignment.Start
                                    ) + fadeIn(tween(150)),
                                    exit = if (reducedMotion) fadeOut(tween(0)) else shrinkHorizontally(
                                        animationSpec = tween(110),
                                        shrinkTowards = Alignment.Start
                                    ) + fadeOut(tween(80))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 12.sp,
                                                lineHeight = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = 0.sp
                                            ),
                                            color = activeContentColor,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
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
}

/**
 * Matching sleek navigation rail for tablets/foldables (>= 600.dp) with M3 capsule active indicator.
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
                    .width(72.dp)
                    .fillMaxHeight()
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                destinations.forEach { dest ->
                    val isSelected = dest.id == selectedId
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) semantics.dockActivePill else Color.Transparent,
                        animationSpec = tween(if (reducedMotion) 0 else 130),
                        label = "rail_pill_color"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(if (reducedMotion) 0 else 120),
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
                            .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                            .clip(RoundedCornerShape(NexusRadius.md))
                            .semantics { selected = isSelected }
                            .clickable(
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) haptic.tapLight()
                                    onSelect(dest.id)
                                }
                            )
                            .padding(vertical = 4.dp)
                            .testTag("rail_tab_${dest.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(30.dp)
                                .clip(CircleShape)
                                .background(pillColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    tint = iconTint,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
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
                                            .background(semantics.expense)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            VerticalDivider(thickness = 1.dp, color = semantics.borderSubtle)
        }
    }
}
