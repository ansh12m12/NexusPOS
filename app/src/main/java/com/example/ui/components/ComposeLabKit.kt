package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.LocalNexusStyleTokens
import com.example.ui.theme.NexusRadius
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Physics-driven interactive UI components inspired by DimiVlachos/compose-lab:
 * - [MagnetTagFilterStrip]: snapping magnetic filter chips combining tags cleanly
 * - [RotaryCardStack]: Rolodex-style stacked deck with spring drag flick physics
 * - [PaperPlaneSendButton]: folds & launches a Canvas paper dart along a curved arc
 * - [SpringPullToRefreshBox]: elastic tension pull-to-refresh indicator
 * - [SmokeDeleteRow]: curling smoke-burn dissolve animation on explicit delete tap (no swipe-left)
 */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MagnetTagFilterStrip(
    tags: List<String>,
    selectedTags: Set<String>,
    onToggleTag: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "magnet_tag"
) {
    if (tags.isEmpty()) return
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val style = LocalNexusStyleTokens.current
    val active = remember(tags, selectedTags) {
        tags.filter { t -> selectedTags.any { it.equals(t, ignoreCase = true) } }
    }
    val inactive = remember(tags, selectedTags) {
        tags.filter { t -> selectedTags.none { it.equals(t, ignoreCase = true) } }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Snapped magnetic cluster bar for combined active tags
        AnimatedVisibility(
            visible = active.isNotEmpty(),
            enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(140)) + scaleIn(
                initialScale = 0.9f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f)
            ),
            exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(120)) + scaleOut(targetScale = 0.92f)
        ) {
            Surface(
                shape = RoundedCornerShape(style.cornerLg),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = "Combined magnet filter",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        active.forEach { tag ->
                            Surface(
                                onClick = {
                                    haptic.tapLight()
                                    onToggleTag(tag)
                                },
                                shape = RoundedCornerShape(NexusRadius.pill),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .semantics {
                                        selected = true
                                        contentDescription = "Remove filter $tag"
                                    }
                                    .testTag("${testTagPrefix}_active_${tag.lowercase().replace(' ', '_')}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            haptic.tapLight()
                            onClearAll()
                        },
                        modifier = Modifier.testTag("${testTagPrefix}_clear_all")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear all magnet filters",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Unsnapped magnetic pills ready to snap into the cluster
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (active.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(NexusRadius.pill),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "All Tags",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            inactive.forEach { tag ->
                val bg by animateColorAsState(
                    targetValue = LocalNexusSemanticColors.current.tonalSurface,
                    animationSpec = tween(if (reducedMotion) 0 else 160),
                    label = "magnet_bg_$tag"
                )
                Surface(
                    onClick = {
                        haptic.confirmTick()
                        onToggleTag(tag)
                    },
                    shape = RoundedCornerShape(NexusRadius.pill),
                    color = bg,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("${testTagPrefix}_${tag.lowercase().replace(' ', '_')}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                        )
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Rolodex-style stacked rotary card deck inspired by compose-lab's Rotary Card File.
 * Swipe horizontally or tap Prev/Next to cycle through cards smoothly on RenderThread.
 */
@Composable
fun <T> RotaryCardStack(
    items: List<T>,
    modifier: Modifier = Modifier,
    key: ((T) -> Any)? = null,
    maxVisibleBehind: Int = 2,
    cardContent: @Composable (item: T, isFront: Boolean) -> Unit
) {
    if (items.isEmpty()) return
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    var activeIndex by remember(items.size) { mutableIntStateOf(0) }
    val safeIndex = activeIndex.coerceIn(0, items.lastIndex)
    val dragOffsetX = remember { Animatable(0f) }

    fun stepTo(next: Int) {
        val clamped = next.coerceIn(0, items.lastIndex)
        if (clamped != safeIndex) {
            haptic.tapLight()
            activeIndex = clamped
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 18.dp)
                .pointerInput(items.size, safeIndex) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val vx = dragOffsetX.value
                                when {
                                    vx < -110f && safeIndex < items.lastIndex -> stepTo(safeIndex + 1)
                                    vx > 110f && safeIndex > 0 -> stepTo(safeIndex - 1)
                                }
                                if (reducedMotion) dragOffsetX.snapTo(0f)
                                else dragOffsetX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 340f))
                            }
                        },
                        onDragCancel = {
                            scope.launch { dragOffsetX.animateTo(0f, spring()) }
                        },
                        onHorizontalDrag = { _, delta ->
                            scope.launch {
                                dragOffsetX.snapTo((dragOffsetX.value + delta).coerceIn(-280f, 280f))
                            }
                        }
                    )
                },
            contentAlignment = Alignment.TopCenter
        ) {
            val endDepth = maxVisibleBehind.coerceAtMost(items.lastIndex - safeIndex)
            for (depth in endDepth downTo 0) {
                val idx = safeIndex + depth
                val item = items[idx]
                val isFront = depth == 0
                val targetScale = (1f - depth * 0.055f).coerceAtLeast(0.82f)
                val targetOffsetY = (depth * 14f)
                val targetAlpha = (1f - depth * 0.22f).coerceAtLeast(0.45f)

                val animScale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.8f, stiffness = 300f),
                    label = "rotary_scale_$idx"
                )
                val animOffsetY by animateFloatAsState(
                    targetValue = targetOffsetY,
                    animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.8f, stiffness = 300f),
                    label = "rotary_y_$idx"
                )
                val animAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = tween(if (reducedMotion) 0 else 180),
                    label = "rotary_alpha_$idx"
                )
                val dragX = if (isFront && !reducedMotion) dragOffsetX.value else 0f

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex((endDepth - depth).toFloat())
                        .graphicsLayer {
                            translationX = dragX
                            translationY = animOffsetY * density
                            scaleX = animScale
                            scaleY = animScale
                            rotationZ = if (isFront) (dragX / 36f).coerceIn(-7f, 7f) else 0f
                            rotationY = if (isFront) (dragX / 24f).coerceIn(-10f, 10f) else 0f
                            cameraDistance = 12f * density
                            alpha = animAlpha
                        }
                ) {
                    cardContent(item, isFront)
                }
            }
        }

        // Deck controls & dot indicator
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = { stepTo(safeIndex - 1) },
                enabled = safeIndex > 0,
                modifier = Modifier.testTag("rotary_prev_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous card"
                )
            }
            Text(
                text = "${safeIndex + 1} / ${items.size}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(
                onClick = { stepTo(safeIndex + 1) },
                enabled = safeIndex < items.lastIndex,
                modifier = Modifier.testTag("rotary_next_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next card"
                )
            }
        }
    }
}

/**
 * Paper-plane launch button inspired by compose-lab's Paper Plane Chat Sender.
 * Triggers a curved upward dart flight across the button canvas on send.
 */
@Composable
fun PaperPlaneSendButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String = "Send"
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val flight = remember { Animatable(0f) }
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val disabledBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val disabledFg = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val style = LocalNexusStyleTokens.current

    Surface(
        onClick = {
            if (!enabled) return@Surface
            haptic.confirmTick()
            onClick()
            if (!reducedMotion) {
                scope.launch {
                    flight.snapTo(0f)
                    flight.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
                    flight.snapTo(0f)
                }
            }
        },
        enabled = enabled,
        shape = RoundedCornerShape(style.cornerMd),
        color = if (enabled) primary else disabledBg,
        modifier = modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = 52.dp)
            .size(52.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        Canvas(modifier = Modifier.padding(12.dp)) {
            val w = size.width
            val h = size.height
            val p = flight.value
            val fg = if (enabled) onPrimary else disabledFg

            val tx = if (p <= 0.65f) (p / 0.65f) * w * 1.15f else -w * 1.1f + ((p - 0.65f) / 0.35f) * w * 1.1f
            val ty = if (p <= 0.65f) -(p / 0.65f) * h * 0.95f else (1f - (p - 0.65f) / 0.35f) * h * 0.45f
            val alpha = when {
                p == 0f -> 1f
                p < 0.5f -> 1f
                p < 0.68f -> ((0.68f - p) / 0.18f).coerceIn(0f, 1f)
                else -> ((p - 0.68f) / 0.32f).coerceIn(0f, 1f)
            }

            if (p in 0.05f..0.58f) {
                drawLine(
                    color = fg.copy(alpha = 0.45f * (1f - p)),
                    start = Offset(w * 0.1f, h * 0.78f),
                    end = Offset(w * 0.18f + tx * 0.7f, h * 0.55f + ty * 0.7f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                )
            }

            val dart = Path().apply {
                moveTo(w * 0.1f + tx, h * 0.52f + ty)
                lineTo(w * 0.92f + tx, h * 0.14f + ty)
                lineTo(w * 0.58f + tx, h * 0.9f + ty)
                lineTo(w * 0.46f + tx, h * 0.56f + ty)
                close()
            }
            drawPath(path = dart, color = fg.copy(alpha = alpha))
            drawLine(
                color = (if (enabled) primary else disabledBg).copy(alpha = 0.4f * alpha),
                start = Offset(w * 0.46f + tx, h * 0.56f + ty),
                end = Offset(w * 0.92f + tx, h * 0.14f + ty),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Custom spring-tension pull-to-refresh container inspired by compose-lab's playful refresh header.
 */
@Composable
fun SpringPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    triggerDistance: Dp = 76.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val triggerPx = with(LocalDensity.current) { triggerDistance.toPx() }
    var rawPullPx by remember { mutableFloatStateOf(0f) }
    var thresholdCrossed by remember { mutableStateOf(false) }

    val targetPull = if (isRefreshing) triggerPx * 0.72f else rawPullPx
    val displayPullPx by animateFloatAsState(
        targetValue = targetPull,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "spring_refresh_pull"
    )

    val connection = remember(isRefreshing, triggerPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isRefreshing) return Offset.Zero
                if (rawPullPx > 0f && available.y < 0f) {
                    val consumed = available.y.coerceAtLeast(-rawPullPx)
                    rawPullPx = (rawPullPx + consumed).coerceAtLeast(0f)
                    if (rawPullPx < triggerPx) thresholdCrossed = false
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (isRefreshing || source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f) {
                    val next = (rawPullPx + available.y * 0.55f).coerceIn(0f, triggerPx * 1.45f)
                    if (next >= triggerPx && !thresholdCrossed) {
                        thresholdCrossed = true
                        haptic.confirmTick()
                    }
                    rawPullPx = next
                    return Offset(0f, available.y * 0.55f)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!isRefreshing && rawPullPx >= triggerPx) {
                    rawPullPx = 0f
                    thresholdCrossed = false
                    onRefresh()
                } else {
                    rawPullPx = 0f
                    thresholdCrossed = false
                }
                return Velocity.Zero
            }
        }
    }

    val spinDeg = if (isRefreshing && !reducedMotion) {
        val inf = rememberInfiniteTransition(label = "spring_refresh_spin")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
            label = "spring_refresh_deg"
        ).value
    } else {
        (displayPullPx / triggerPx) * 270f
    }

    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val progress = (displayPullPx / triggerPx).coerceIn(0f, 1.3f)

    Box(
        modifier = modifier
            .nestedScroll(connection)
    ) {
        content()

        if (displayPullPx > 2f || isRefreshing) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .offset { IntOffset(0, (displayPullPx * 0.6f).roundToInt().coerceAtMost(72)) }
                    .zIndex(20f),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.size(34.dp)) {
                            val strokeW = 2.6.dp.toPx()
                            drawArc(
                                color = track,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = primary,
                                startAngle = spinDeg - 90f,
                                sweepAngle = if (isRefreshing) 120f else (progress.coerceIn(0f, 1f) * 300f),
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = if (isRefreshing) "Refreshing" else "Pull to refresh",
                            tint = primary,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = spinDeg * 0.5f }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tap-triggered smoke-burn dissolve wrapper inspired by compose-lab's Smoke Delete effect.
 * Keeps list rows free of swipe-left gestures: only fires when [isDeleting] becomes true.
 */
@Composable
fun SmokeDeleteRow(
    isDeleting: Boolean,
    onDeleteFinished: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val progress = remember { Animatable(0f) }
    val smokeColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    val emberColor = LocalNexusSemanticColors.current.expense

    LaunchedEffect(isDeleting) {
        if (isDeleting) {
            if (reducedMotion) {
                delay(40)
            } else {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
            }
            onDeleteFinished()
        } else {
            progress.snapTo(0f)
        }
    }

    AnimatedVisibility(
        visible = !isDeleting || progress.value < 0.99f,
        exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = progress.value
                        alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                        scaleY = (1f - p * 0.25f).coerceIn(0.6f, 1f)
                        translationX = p * 22f
                    }
            ) {
                content()
            }

            if (isDeleting && !reducedMotion && progress.value > 0f) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val p = progress.value
                    val w = size.width
                    val h = size.height
                    // Glowing burn edge sweeping from right to left
                    val edgeX = w * (1f - p)
                    drawLine(
                        color = emberColor.copy(alpha = (1f - p) * 0.85f),
                        start = Offset(edgeX, 0f),
                        end = Offset(edgeX, h),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Rising curling smoke puffs
                    val puffCount = 7
                    for (i in 0 until puffCount) {
                        val phase = ((p * 1.35f) - i * 0.08f).coerceIn(0f, 1f)
                        if (phase > 0f) {
                            val baseX = edgeX + (i - 3) * 14f + sin((phase * PI * 2 + i).toDouble()).toFloat() * 10f
                            val baseY = h * (0.2f + (i % 3) * 0.3f) - phase * h * 0.65f
                            val radius = (6f + phase * 18f) * (1f - phase * 0.35f)
                            drawCircle(
                                color = smokeColor.copy(alpha = (1f - phase) * 0.55f),
                                radius = radius,
                                center = Offset(baseX.coerceIn(0f, w), baseY)
                            )
                        }
                    }
                }
            }
        }
    }
}
