package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlin.math.roundToInt

/**
 * Extended borderless UI components & animations adapted from SimformSolutionsPvtLtd/SSComposeCookBook
 * (Canvas & Charts, TabBar Animation, Shimmer, Marquee, Gesture/List, FAB & Feedback controls).
 * All components honor [rememberReducedMotion] and enforce >= 48.dp touch targets.
 */

@Immutable
data class CookbookChartSlice(
    val id: String,
    val label: String,
    val value: Double,
    val color: Color,
    val formattedValue: String
)

/**
 * Interactive animated multi-segment Canvas donut chart with tap-to-focus tonal legend chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CookbookDonutChart(
    slices: List<CookbookChartSlice>,
    centerTitle: String,
    centerValue: String,
    modifier: Modifier = Modifier,
    ringSize: Dp = 132.dp,
    strokeWidth: Dp = 18.dp,
    onSliceSelected: ((CookbookChartSlice?) -> Unit)? = null
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val validSlices = remember(slices) { slices.filter { it.value.isFinite() && it.value > 0.0 } }
    val total = remember(validSlices) { validSlices.sumOf { it.value }.coerceAtLeast(1e-6) }
    var selectedIdx by remember(validSlices) { mutableIntStateOf(-1) }
    val activeSlice = validSlices.getOrNull(selectedIdx)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    val sweepFactor = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(validSlices, reducedMotion) {
        if (reducedMotion) {
            sweepFactor.snapTo(1f)
        } else {
            sweepFactor.snapTo(0f)
            sweepFactor.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(ringSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseStrokePx = strokeWidth.toPx()
                val activeStrokePx = baseStrokePx + 4.dp.toPx()
                val inset = activeStrokePx / 2f
                val arcSize = Size(size.width - activeStrokePx, size.height - activeStrokePx)
                val topLeft = Offset(inset, inset)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStrokePx, cap = StrokeCap.Butt)
                )

                val gapAngle = if (validSlices.size > 1) 2.6f else 0f
                var startAngle = -90f
                validSlices.forEachIndexed { idx, slice ->
                    val rawSweep = ((slice.value / total) * 360.0).toFloat() * sweepFactor.value
                    val drawSweep = (rawSweep - gapAngle).coerceAtLeast(if (rawSweep > 1f) 1f else 0f)
                    val isActive = idx == selectedIdx
                    val isDimmed = selectedIdx >= 0 && !isActive
                    if (drawSweep > 0f) {
                        drawArc(
                            color = if (isDimmed) slice.color.copy(alpha = 0.28f) else slice.color,
                            startAngle = startAngle,
                            sweepAngle = drawSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(
                                width = if (isActive) activeStrokePx else baseStrokePx,
                                cap = StrokeCap.Round
                            )
                        )
                    }
                    startAngle += rawSweep
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = activeSlice?.label ?: centerTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activeSlice?.formattedValue ?: centerValue,
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (activeSlice != null) {
                    val pct = ((activeSlice.value / total) * 100.0).roundToInt()
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                        color = activeSlice.color,
                        maxLines = 1
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            validSlices.forEachIndexed { idx, slice ->
                val isActive = idx == selectedIdx
                val pct = ((slice.value / total) * 100.0).roundToInt()
                Surface(
                    onClick = {
                        haptic.tapLight()
                        val next = if (selectedIdx == idx) -1 else idx
                        selectedIdx = next
                        onSliceSelected?.invoke(validSlices.getOrNull(next))
                    },
                    shape = RoundedCornerShape(NexusRadius.pill),
                    color = if (isActive) slice.color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .semantics {
                            selected = isActive
                            contentDescription = "${slice.label}, $pct percent, ${slice.formattedValue}"
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(slice.color)
                        )
                        Text(
                            text = "${slice.label} · $pct%",
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Immutable
data class CookbookBarEntry(
    val label: String,
    val shortLabel: String,
    val value: Double,
    val formattedValue: String,
    val detail: String = "",
    val isHighlight: Boolean = false
)

/**
 * Interactive spring-animated rounded vertical bar chart with tap-to-inspect callout pill.
 */
@Composable
fun CookbookBarChart(
    entries: List<CookbookBarEntry>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 128.dp,
    barColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.52f),
    highlightColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerLow
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val maxVal = remember(entries) {
        (entries.maxOfOrNull { if (it.value.isFinite()) it.value else 0.0 } ?: 1.0).coerceAtLeast(1.0)
    }
    var selectedIdx by remember(entries) {
        mutableIntStateOf(entries.indexOfFirst { it.isHighlight }.takeIf { it >= 0 } ?: -1)
    }
    val growth by animateFloatAsState(
        targetValue = 1f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.78f, stiffness = 240f),
        label = "cookbook_bar_growth"
    )
    val animProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(entries, reducedMotion) {
        if (reducedMotion) {
            animProgress.snapTo(1f)
        } else {
            animProgress.snapTo(0f)
            animProgress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 260f))
        }
    }
    val selectedEntry = entries.getOrNull(selectedIdx)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedContent(
            targetState = selectedEntry,
            transitionSpec = {
                if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                else fadeIn(tween(140)) togetherWith fadeOut(tween(100))
            },
            label = "cookbook_bar_callout"
        ) { entry ->
            if (entry != null) {
                Surface(
                    shape = RoundedCornerShape(NexusRadius.pill),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(highlightColor)
                        )
                        Text(
                            text = buildString {
                                append(entry.label)
                                append(" · ")
                                append(entry.formattedValue)
                                if (entry.detail.isNotBlank()) {
                                    append(" · ")
                                    append(entry.detail)
                                }
                            },
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(2.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            entries.forEachIndexed { idx, entry ->
                val safeVal = if (entry.value.isFinite()) entry.value.coerceAtLeast(0.0) else 0.0
                val ratio = ((safeVal / maxVal).toFloat() * animProgress.value * growth).coerceIn(0f, 1f)
                val isSelected = idx == selectedIdx
                val fillColor = when {
                    isSelected -> highlightColor
                    entry.isHighlight -> highlightColor.copy(alpha = 0.85f)
                    else -> barColor
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            role = Role.Button,
                            onClick = {
                                haptic.tapLight()
                                selectedIdx = idx
                            }
                        )
                        .semantics {
                            selected = isSelected
                            contentDescription = "${entry.label}: ${entry.formattedValue}"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(chartHeight),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                .background(trackColor)
                        )
                        if (safeVal > 0.0 && ratio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.76f)
                                    .fillMaxHeight(ratio.coerceAtLeast(0.06f))
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                    .background(fillColor)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = entry.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (isSelected || entry.isHighlight) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected || entry.isHighlight) highlightColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

@Immutable
data class CookbookTabItem(
    val label: String,
    val badgeCount: Int? = null,
    val testTag: String? = null
)

/**
 * Adapted from SSComposeCookBook's TabBar Animation:
 * Borderless sliding pill indicator tab strip with spring thumb motion and optional count pills.
 */
@Composable
fun CookbookAnimatedTabBar(
    items: List<CookbookTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)

    Surface(
        shape = RoundedCornerShape(NexusRadius.md),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            val segWidth = maxWidth / items.size
            val thumbOffset by animateDpAsState(
                targetValue = segWidth * safeIndex,
                animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.8f, stiffness = 360f),
                label = "cookbook_tab_thumb_x"
            )

            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                    .width(segWidth)
                    .height(40.dp)
                    .clip(RoundedCornerShape(NexusRadius.sm))
                    .background(MaterialTheme.colorScheme.surface)
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { idx, item ->
                    val isSel = idx == safeIndex
                    val fg by animateColorAsState(
                        targetValue = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(if (reducedMotion) 0 else 160),
                        label = "cookbook_tab_fg_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(NexusRadius.sm))
                            .clickable(
                                role = Role.Tab,
                                onClick = {
                                    if (!isSel) haptic.tapLight()
                                    onSelect(idx)
                                }
                            )
                            .semantics { selected = isSel }
                            .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.badgeCount != null && item.badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isSel) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceContainerHighest
                                        )
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = if (item.badgeCount > 99) "99+" else "${item.badgeCount}",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
 * Borderless auto-scrolling announcement/alert ticker adapted from SSComposeCookBook text animations.
 */
@Composable
fun CookbookMarqueeChip(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalNexusSemanticColors.current.warning,
    containerColor: Color = accentColor.copy(alpha = 0.12f),
    onClick: (() -> Unit)? = null
) {
    val reducedMotion = rememberReducedMotion()
    Surface(
        shape = RoundedCornerShape(NexusRadius.md),
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(NexusRadius.md))
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CookbookPulseDot(
                color = accentColor,
                dotSize = 6.dp,
                animate = !reducedMotion
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = if (reducedMotion) TextOverflow.Ellipsis else TextOverflow.Clip,
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (!reducedMotion) Modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 1800)
                        else Modifier
                    )
            )
        }
    }
}

/**
 * Borderless horizontal pill stepper with animated counter pop and guaranteed 48.dp touch targets.
 */
@Composable
fun CookbookHorizontalStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minValue: Int = 0,
    maxValue: Int = 999,
    unitLabel: String = ""
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(NexusRadius.pill),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = {
                    if (value > minValue) {
                        haptic.tapLight()
                        onValueChange(value - 1)
                    }
                },
                enabled = value > minValue
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease",
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    else (fadeIn(tween(120)) + scaleIn(initialScale = 0.82f)) togetherWith
                        (fadeOut(tween(90)) + scaleOut(targetScale = 0.82f))
                },
                label = "cookbook_stepper_value"
            ) { num ->
                Text(
                    text = if (unitLabel.isBlank()) "$num" else "$num $unitLabel",
                    style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
            IconButton(
                onClick = {
                    if (value < maxValue) {
                        haptic.tapLight()
                        onValueChange(value + 1)
                    }
                },
                enabled = value < maxValue
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

enum class CookbookTimelineState {
    COMPLETED,
    ACTIVE,
    UPCOMING
}

@Immutable
data class CookbookTimelineStep(
    val title: String,
    val subtitle: String = "",
    val state: CookbookTimelineState
)

/**
 * Connected vertical status timeline adapted from SSComposeCookBook advanced lists.
 */
@Composable
fun CookbookStatusTimeline(
    steps: List<CookbookTimelineStep>,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        steps.forEachIndexed { idx, step ->
            val isLast = idx == steps.lastIndex
            val nodeColor = when (step.state) {
                CookbookTimelineState.COMPLETED -> semantics.income
                CookbookTimelineState.ACTIVE -> MaterialTheme.colorScheme.primary
                CookbookTimelineState.UPCOMING -> MaterialTheme.colorScheme.surfaceContainerHighest
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(24.dp).fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier.size(22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (step.state) {
                            CookbookTimelineState.COMPLETED -> {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(nodeColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Completed",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            CookbookTimelineState.ACTIVE -> {
                                CookbookPulseDot(color = nodeColor, dotSize = 9.dp, animate = true)
                            }
                            CookbookTimelineState.UPCOMING -> {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(nodeColor)
                                )
                            }
                        }
                    }
                    if (!isLast) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .weight(1f)
                                .padding(vertical = 2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (step.state == CookbookTimelineState.COMPLETED) semantics.income.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = if (isLast) 0.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (step.state == CookbookTimelineState.ACTIVE) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (step.state == CookbookTimelineState.UPCOMING) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface
                    )
                    if (step.subtitle.isNotBlank()) {
                        Text(
                            text = step.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive 1–5 star rating strip with spring pop animation and >= 48.dp touch targets.
 */
@Composable
fun CookbookRatingStrip(
    rating: Int,
    onRatingChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    maxStars: Int = 5,
    activeColor: Color = Color(0xFFF59E0B)
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        for (star in 1..maxStars) {
            val filled = star <= rating
            val scale by animateFloatAsState(
                targetValue = if (filled) 1.12f else 1f,
                animationSpec = if (reducedMotion) tween(0) else spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "cookbook_star_scale_$star"
            )
            IconButton(
                onClick = {
                    haptic.tapLight()
                    onRatingChange(star)
                }
            ) {
                Icon(
                    imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Rate $star of $maxStars",
                    tint = if (filled) activeColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                )
            }
        }
    }
}

/**
 * Borderless SSComposeCookBook-inspired shimmer placeholder card & row.
 */
@Composable
fun CookbookShimmerCard(
    height: Dp = 96.dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = NexusRadius.lg
) {
    val reducedMotion = rememberReducedMotion()
    val base = MaterialTheme.colorScheme.surfaceContainerLow
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    val brush = if (reducedMotion) {
        Brush.linearGradient(listOf(base, base))
    } else {
        val transition = rememberInfiniteTransition(label = "cookbook_shimmer")
        val shift by transition.animateFloat(
            initialValue = -300f,
            targetValue = 900f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "cookbook_shimmer_shift"
        )
        Brush.linearGradient(
            colors = listOf(base, highlight, base),
            start = Offset(shift, 0f),
            end = Offset(shift + 320f, 180f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}

@Immutable
data class CookbookFabAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val testTag: String? = null
)

/**
 * Borderless spring-animated speed-dial FAB menu adapted from SSComposeCookBook FAB samples.
 */
@Composable
fun CookbookSpeedDialFab(
    expanded: Boolean,
    onToggle: () -> Unit,
    actions: List<CookbookFabAction>,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Add,
    contentDescription: String = "Quick actions"
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "cookbook_fab_rotate"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(150)) + slideInVertically { it / 3 },
            exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(120)) + slideOutVertically { it / 3 }
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                actions.forEach { action ->
                    Surface(
                        onClick = {
                            haptic.tapLight()
                            onToggle()
                            action.onClick()
                        },
                        shape = RoundedCornerShape(NexusRadius.pill),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .then(if (action.testTag != null) Modifier.testTag(action.testTag) else Modifier)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = action.label,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                haptic.confirmTick()
                onToggle()
            },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = if (expanded) Icons.Rounded.Close else icon,
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer { rotationZ = if (expanded) 0f else rotation }
            )
        }
    }
}

/**
 * RenderThread scroll-linked parallax header container adapted from SSComposeCookBook Parallax Effect.
 */
@Composable
fun CookbookParallaxHeader(
    scrollOffsetPx: Float,
    modifier: Modifier = Modifier,
    parallaxRatio: Float = 0.35f,
    fadeDistancePx: Float = 360f,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                if (!reducedMotion) {
                    translationY = scrollOffsetPx * parallaxRatio
                    val fade = (1f - (scrollOffsetPx / fadeDistancePx)).coerceIn(0.25f, 1f)
                    alpha = fade
                }
            }
    ) {
        content()
    }
}
