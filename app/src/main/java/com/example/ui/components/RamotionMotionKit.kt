package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.TabularNumberStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure geometry & value-mapping helpers for Ramotion-inspired Compose controls.
 * Kept pure so JVM unit tests can verify clamping, snapping, and arc layout directly.
 */
object RamotionMotionMath {
    fun normalizeFluidValue(value: Float, valueRange: ClosedFloatingPointRange<Float>): Float {
        val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
        return ((value - valueRange.start) / span).coerceIn(0f, 1f)
    }

    fun mapFractionToValue(
        fraction: Float,
        valueRange: ClosedFloatingPointRange<Float>,
        step: Float = 1f
    ): Float {
        val f = fraction.coerceIn(0f, 1f)
        val raw = valueRange.start + (valueRange.endInclusive - valueRange.start) * f
        val snapped = if (step > 0f) {
            (raw / step).roundToInt() * step
        } else raw
        return snapped.coerceIn(valueRange.start, valueRange.endInclusive)
    }

    /**
     * Computes (dx, dy) offsets in dp for a radial quarter-arc menu expanding up-and-left
     * from a bottom-end FAB. Index 0 points straight up, last index points straight left.
     */
    fun radialArcOffsetDp(index: Int, count: Int, radiusDp: Float): Pair<Float, Float> {
        if (count <= 0) return 0f to 0f
        val startDeg = 90.0 // straight up
        val endDeg = 180.0 // straight left
        val angleDeg = if (count == 1) 135.0 else startDeg + (endDeg - startDeg) * (index.toDouble() / (count - 1))
        val rad = angleDeg * (PI / 180.0)
        return (cos(rad) * radiusDp).toFloat() to (-sin(rad) * radiusDp).toFloat()
    }
}

/**
 * GPU-only press-scale modifier: animates scale inside graphicsLayer so RenderThread handles
 * the animation without triggering layout passes or recomposing card children.
 */
fun Modifier.springPressScale(
    interactionSource: InteractionSource,
    reducedMotion: Boolean = false,
    pressedScale: Float = 0.97f
): Modifier = composed {
    if (reducedMotion) {
        this
    } else {
        val pressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) pressedScale else 1f,
            animationSpec = MotionSpec.snappySpring(),
            label = "spring_press_scale"
        )
        graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    }
}

/**
 * Smooth vertical flip + pop counter badge for live cart quantities and Home queue counters.
 */
@Composable
fun AnimatedCountBadge(
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
    color: Color = MaterialTheme.colorScheme.onPrimary,
    fontWeight: FontWeight = FontWeight.Bold
) {
    val reducedMotion = rememberReducedMotion()
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                (slideInVertically(animationSpec = MotionSpec.snappySpring()) { -it / 2 } +
                    scaleIn(initialScale = 0.78f, animationSpec = MotionSpec.snappySpring()) +
                    fadeIn(tween(110))) togetherWith
                    (slideOutVertically(animationSpec = tween(90)) { it / 2 } + fadeOut(tween(80)))
            }
        },
        modifier = modifier,
        label = "animated_count_badge"
    ) { value ->
        Text(
            text = value,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = 1
        )
    }
}

/**
 * Inspired by Ramotion/folding-cell-android:
 * Compact list card whose detail/action section smoothly unfolds with a subtle 3D paper-fold
 * rotation on RenderThread (`rotationX` + `cameraDistance` + `TransformOrigin.TopCenter`).
 */
@Composable
fun FoldingActionCard(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    expandedBorderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
    headerContent: @Composable () -> Unit,
    expandedContent: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val semantics = LocalNexusSemanticColors.current
    val interaction = remember { MutableInteractionSource() }
    val borderStrokeColor by animateColorAsState(
        targetValue = if (expanded) expandedBorderColor else borderColor,
        animationSpec = tween(160),
        label = "folding_border_color"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) tween(0) else MotionSpec.snappySpring(),
        label = "folding_chevron_rot"
    )
    val foldRotationX by animateFloatAsState(
        targetValue = if (expanded) 0f else -28f,
        animationSpec = if (reducedMotion) tween(0) else MotionSpec.foldSpring(),
        label = "folding_panel_rot_x"
    )
    val density = LocalDensity.current.density

    Surface(
        shape = shape,
        color = if (expanded) {
            androidx.compose.ui.graphics.lerp(
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.primaryContainer,
                0.18f
            )
        } else {
            MaterialTheme.colorScheme.surface
        },
        shadowElevation = if (expanded) 4.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .springPressScale(interaction, reducedMotion, pressedScale = 0.985f)
            .animateContentSize(animationSpec = if (reducedMotion) tween(0) else MotionSpec.foldSpring())
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onToggleExpanded
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    headerContent()
                }
                Surface(
                    shape = CircleShape,
                    color = if (expanded) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = if (expanded) "Collapse details" else "Expand details",
                            tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(MotionSpec.foldSpring()) + fadeIn(tween(150)),
                exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(tween(140)) + fadeOut(tween(100))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            if (!reducedMotion) {
                                rotationX = foldRotationX
                                cameraDistance = 12f * density
                                transformOrigin = TransformOrigin(0.5f, 0f)
                            }
                        }
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(semantics.borderSubtle.copy(alpha = 0.7f))
                    )
                    expandedContent()
                }
            }
        }
    }
}

/**
 * Inspired by Ramotion/fluid-slider-android:
 * Tactile horizontal slider with a floating spring value bubble that rises smoothly on drag.
 * Renders the track in Canvas and moves the bubble via graphicsLayer for jank-free interaction.
 */
@Composable
fun FluidValueSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..50f,
    step: Float = 1f,
    labelFormatter: (Float) -> String = { "${it.roundToInt()}%" }
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val trackBg = MaterialTheme.colorScheme.surfaceVariant
    val density = LocalDensity.current
    val latestOnChange by rememberUpdatedState(onValueChange)

    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var lastHapticVal by remember { mutableFloatStateOf(value) }

    val fraction = RamotionMotionMath.normalizeFluidValue(value, valueRange)
    val bubbleLiftDp by animateDpAsState(
        targetValue = if (isDragging) 36.dp else 14.dp,
        animationSpec = if (reducedMotion) tween(0) else MotionSpec.fluidBubbleSpring(),
        label = "fluid_bubble_lift"
    )
    val bubbleScale by animateFloatAsState(
        targetValue = if (isDragging) 1.08f else 0.92f,
        animationSpec = if (reducedMotion) tween(0) else MotionSpec.fluidBubbleSpring(),
        label = "fluid_bubble_scale"
    )

    fun updateFromX(xPx: Float) {
        val padPx = with(density) { 20.dp.toPx() }
        val usable = (widthPx - padPx * 2f).coerceAtLeast(1f)
        val frac = ((xPx - padPx) / usable).coerceIn(0f, 1f)
        val mapped = RamotionMotionMath.mapFractionToValue(frac, valueRange, step)
        if (mapped != lastHapticVal) {
            lastHapticVal = mapped
            haptic.tapLight()
        }
        latestOnChange(mapped)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Floating value bubble area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            val bubbleSizePx = with(density) { 44.dp.toPx() }
            val padPx = with(density) { 20.dp.toPx() }
            val usablePx = (widthPx - padPx * 2f).coerceAtLeast(1f)
            val centerX = padPx + fraction * usablePx
            Surface(
                shape = CircleShape,
                color = primary,
                shadowElevation = if (isDragging) 6.dp else 2.dp,
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        translationX = (centerX - bubbleSizePx / 2f).coerceIn(0f, (widthPx - bubbleSizePx).coerceAtLeast(0f))
                        translationY = with(density) { (36.dp - bubbleLiftDp).toPx() }
                        scaleX = bubbleScale
                        scaleY = bubbleScale
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = labelFormatter(value),
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                        fontWeight = FontWeight.Bold,
                        color = onPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        // Interactive track + thumb (48dp touch height guaranteed)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(valueRange, step) {
                    detectTapGestures { offset ->
                        isDragging = true
                        updateFromX(offset.x)
                        isDragging = false
                    }
                }
                .pointerInput(valueRange, step) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            updateFromX(offset.x)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            updateFromX(change.position.x)
                        }
                    )
                }
                .semantics { contentDescription = "Discount percentage slider" }
                .testTag("fluid_discount_slider")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = 20.dp.toPx()
                val cy = size.height / 2f
                val trackH = 8.dp.toPx()
                val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                val activeX = pad + fraction * usableW

                // Inactive track
                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(pad, cy - trackH / 2f),
                    size = Size(usableW, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                // Active fill
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(pad, cy - trackH / 2f),
                    size = Size((activeX - pad).coerceAtLeast(0f), trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                // Outer ring + inner white knob
                val thumbR = if (isDragging) 13.dp.toPx() else 11.dp.toPx()
                drawCircle(color = primary, radius = thumbR, center = Offset(activeX, cy))
                drawCircle(color = onPrimary, radius = thumbR * 0.45f, center = Offset(activeX, cy))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(labelFormatter(valueRange.start), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(labelFormatter(valueRange.endInclusive), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Immutable
data class CircularMenuAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

/**
 * Inspired by Ramotion/circle-menu-android:
 * Single FAB that fans out quick actions along a smooth radial quarter-arc with GPU-accelerated
 * spring motion, subtle scrim, compact label pills, and 48.dp+ touch targets.
 */
@Composable
fun CircularQuickMenu(
    actions: List<CircularMenuAction>,
    modifier: Modifier = Modifier,
    radiusDp: Dp = 104.dp
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }

    val fabRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = if (reducedMotion) tween(0) else MotionSpec.snappySpring(),
        label = "circle_menu_fab_rot"
    )
    val radiusPx = with(density) { radiusDp.toPx() }

    Box(modifier = modifier.fillMaxSize()) {
        // Click-outside scrim
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(if (reducedMotion) 0 else 150)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { expanded = false }
                    )
            )
        }

        // Radial anchored container at bottom-end (clears floating bottom dock nicely)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 102.dp),
            contentAlignment = Alignment.Center
        ) {
            actions.forEachIndexed { idx, action ->
                val (normDx, normDy) = RamotionMotionMath.radialArcOffsetDp(idx, actions.size, 1f)
                val progress by animateFloatAsState(
                    targetValue = if (expanded) 1f else 0f,
                    animationSpec = if (reducedMotion) tween(0) else MotionSpec.fluidBubbleSpring(),
                    label = "circle_menu_item_$idx"
                )
                if (progress > 0.02f || expanded) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (normDx * radiusPx * progress).roundToInt(),
                                    y = (normDy * radiusPx * progress).roundToInt()
                                )
                            }
                            .graphicsLayer {
                                alpha = progress.coerceIn(0f, 1f)
                                val sc = 0.55f + 0.45f * progress
                                scaleX = sc
                                scaleY = sc
                            }
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                haptic.confirmTick()
                                expanded = false
                                action.onClick()
                            },
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("radial_action_${action.id}")
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f)
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = {
                    haptic.tapLight()
                    expanded = !expanded
                },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .size(56.dp)
                    .semantics { role = Role.Button }
                    .testTag("dashboard_radial_menu_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = if (expanded) "Close quick actions" else "Open quick actions",
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer { rotationZ = fabRotation }
                )
            }
        }
    }
}
