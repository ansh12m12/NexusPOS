package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EbkPrimaryDeepDark
import com.example.ui.theme.EbkPrimaryDeepLight
import com.example.ui.theme.EbkPrimaryLight
import com.example.ui.theme.adaptiveHeroGradient
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * UI components & animations adapted from SimformSolutionsPvtLtd/SSComposeCookBook,
 * tuned for NexusPOS's borderless royal cobalt + cool slate Material 3 design system.
 * All animations respect [rememberReducedMotion] and enforce >= 48.dp touch targets.
 */

enum class CookbookButtonState {
    IDLE,
    LOADING,
    SUCCESS,
    FAILURE
}

/**
 * Adapted from SSComposeCookBook's SSJetPackComposeProgressButton:
 * State-driven action button that smoothly morphs into a circular progress loader
 * and renders an animated Canvas checkmark (SUCCESS) or cross (FAILURE).
 */
@Composable
fun CookbookProgressButton(
    text: String,
    state: CookbookButtonState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    height: Dp = 52.dp,
    cornerRadius: Dp = NexusRadius.md,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    val semantics = LocalNexusSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val isInteractive = enabled && state == CookbookButtonState.IDLE
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && isInteractive) 0.97f else 1f,
        animationSpec = if (reducedMotion) tween(0) else MotionSpec.snappySpring(),
        label = "cookbook_btn_press_scale"
    )
    val animatedContainerColor by animateColorAsState(
        targetValue = when {
            state == CookbookButtonState.SUCCESS -> semantics.income
            state == CookbookButtonState.FAILURE -> semantics.expense
            !enabled && state == CookbookButtonState.IDLE -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> containerColor
        },
        animationSpec = tween(if (reducedMotion) 0 else 220),
        label = "cookbook_btn_container_color"
    )
    val animatedContentColor = when {
        state == CookbookButtonState.SUCCESS || state == CookbookButtonState.FAILURE -> Color.White
        !enabled && state == CookbookButtonState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> contentColor
    }
    val targetCorner by animateDpAsState(
        targetValue = if (state == CookbookButtonState.IDLE) cornerRadius else height / 2,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "cookbook_btn_corner"
    )

    val drawProgress = remember { Animatable(0f) }
    LaunchedEffect(state) {
        if (state == CookbookButtonState.SUCCESS || state == CookbookButtonState.FAILURE) {
            drawProgress.snapTo(0f)
            drawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else 320,
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            drawProgress.snapTo(0f)
        }
    }

    Surface(
        onClick = {
            if (isInteractive) {
                haptic.confirmTick()
                onClick()
            }
        },
        enabled = isInteractive,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(targetCorner),
        color = animatedContainerColor,
        shadowElevation = if (isInteractive) 2.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .height(height)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            AnimatedContent(
                targetState = state,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                    }
                },
                label = "cookbook_btn_content"
            ) { target ->
                when (target) {
                    CookbookButtonState.IDLE -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (leadingIcon != null) {
                                Icon(
                                    imageVector = leadingIcon,
                                    contentDescription = null,
                                    tint = animatedContentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = animatedContentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    CookbookButtonState.LOADING -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = animatedContentColor,
                            strokeCap = StrokeCap.Round
                        )
                    }
                    CookbookButtonState.SUCCESS -> {
                        Canvas(modifier = Modifier.size(24.dp)) {
                            val w = size.width
                            val h = size.height
                            val p = drawProgress.value
                            val path = Path().apply {
                                moveTo(w * 0.18f, h * 0.52f)
                                if (p <= 0.45f) {
                                    val t = p / 0.45f
                                    lineTo(w * (0.18f + 0.24f * t), h * (0.52f + 0.24f * t))
                                } else {
                                    lineTo(w * 0.42f, h * 0.76f)
                                    val t = (p - 0.45f) / 0.55f
                                    lineTo(w * (0.42f + 0.42f * t), h * (0.76f - 0.48f * t))
                                }
                            }
                            drawPath(
                                path = path,
                                color = animatedContentColor,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                    CookbookButtonState.FAILURE -> {
                        Canvas(modifier = Modifier.size(22.dp)) {
                            val w = size.width
                            val h = size.height
                            val p = drawProgress.value
                            val strokeW = 3.dp.toPx()
                            val first = (p / 0.5f).coerceIn(0f, 1f)
                            val second = ((p - 0.5f) / 0.5f).coerceIn(0f, 1f)
                            if (first > 0f) {
                                drawLine(
                                    color = animatedContentColor,
                                    start = Offset(w * 0.22f, h * 0.22f),
                                    end = Offset(w * (0.22f + 0.56f * first), h * (0.22f + 0.56f * first)),
                                    strokeWidth = strokeW,
                                    cap = StrokeCap.Round
                                )
                            }
                            if (second > 0f) {
                                drawLine(
                                    color = animatedContentColor,
                                    start = Offset(w * 0.78f, h * 0.22f),
                                    end = Offset(w * (0.78f - 0.56f * second), h * (0.22f + 0.56f * second)),
                                    strokeWidth = strokeW,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Adapted from SSComposeCookBook's Gradient Button:
 * Borderless royal cobalt horizontal gradient pill button matching NexusPOS hero cards.
 */
@Composable
fun CookbookGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    height: Dp = 52.dp,
    fullWidth: Boolean = true
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val gradColors = adaptiveHeroGradient(MaterialTheme.colorScheme.primary, isDark)
    val startColor = gradColors.first()
    val endColor = if (isDark) MaterialTheme.colorScheme.primary else gradColors.last()
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !loading) 0.97f else 1f,
        animationSpec = if (reducedMotion) tween(0) else MotionSpec.snappySpring(),
        label = "cookbook_grad_btn_scale"
    )
    val bgBrush = if (enabled) {
        Brush.horizontalGradient(listOf(startColor, endColor))
    } else {
        Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.surfaceContainerHighest
            )
        )
    }
    val fgColor = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = 48.dp)
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(NexusRadius.md))
            .background(bgBrush)
            .clickable(
                enabled = enabled && !loading,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.confirmTick()
                    onClick()
                }
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CookbookBouncingDotsLoader(
                dotColor = fgColor,
                dotSize = 7.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = fgColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Adapted from SSComposeCookBook's Infinite Pulse Animation:
 * Subtle breathing status dot with expanding halo ring for live telemetry (Online, Syncing, Active).
 */
@Composable
fun CookbookPulseDot(
    color: Color,
    modifier: Modifier = Modifier,
    dotSize: Dp = 8.dp,
    animate: Boolean = true
) {
    val reducedMotion = rememberReducedMotion()
    val shouldAnimate = animate && !reducedMotion
    val haloScale: Float
    val haloAlpha: Float

    if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "cookbook_pulse_dot")
        val animatedScale by transition.animateFloat(
            initialValue = 1f,
            targetValue = 2.1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "cookbook_pulse_scale"
        )
        val animatedAlpha by transition.animateFloat(
            initialValue = 0.48f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "cookbook_pulse_alpha"
        )
        haloScale = animatedScale
        haloAlpha = animatedAlpha
    } else {
        haloScale = 1f
        haloAlpha = 0f
    }

    Box(
        modifier = modifier.size(dotSize * 2),
        contentAlignment = Alignment.Center
    ) {
        if (shouldAnimate) {
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        scaleX = haloScale
                        scaleY = haloScale
                        alpha = haloAlpha
                    }
                    .background(color, CircleShape)
            )
        }
        Box(
            modifier = Modifier
                .size(dotSize)
                .background(color, CircleShape)
        )
    }
}

/**
 * Adapted from SSComposeCookBook's Infinite Animation (bouncing wave dots):
 * Rhythmic three-dot loader for sync progress, saving overlays, and inline fetches.
 */
@Composable
fun CookbookBouncingDotsLoader(
    modifier: Modifier = Modifier,
    dotColor: Color = MaterialTheme.colorScheme.primary,
    dotSize: Dp = 8.dp,
    spacing: Dp = 6.dp
) {
    val reducedMotion = rememberReducedMotion()
    val travelPx = with(LocalDensity.current) { 5.dp.toPx() }
    val dots = listOf(0, 1, 2).map { idx ->
        remember { Animatable(0f) }
    }

    if (!reducedMotion) {
        dots.forEachIndexed { idx, anim ->
            LaunchedEffect(anim) {
                delay(idx * 130L)
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = keyframes {
                            durationMillis = 900
                            0f at 0 using FastOutSlowInEasing
                            1f at 220 using FastOutSlowInEasing
                            0f at 440 using FastOutSlowInEasing
                            0f at 900 using LinearEasing
                        },
                        repeatMode = RepeatMode.Restart
                    )
                )
            }
        }
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        dots.forEach { anim ->
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        translationY = -anim.value * travelPx
                        alpha = 0.55f + 0.45f * anim.value
                    }
                    .background(dotColor, CircleShape)
            )
        }
    }
}

/**
 * Adapted from SSComposeCookBook's Canvas & Graphics circular progress ring:
 * Smooth animated arc gauge with rounded stroke caps for collection rate, quota, or tier progress.
 */
@Composable
fun CookbookCircularGauge(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    strokeWidth: Dp = 6.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    progressColor: Color = MaterialTheme.colorScheme.primary,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    centerText: String? = null
) {
    val reducedMotion = rememberReducedMotion()
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reducedMotion) tween(0) else tween(durationMillis = 680, easing = FastOutSlowInEasing),
        label = "cookbook_gauge_progress"
    )
    val displayLabel = centerText ?: "${(animatedProgress * 100f).roundToInt()}%"

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = displayLabel,
            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
            color = labelColor,
            maxLines = 1
        )
    }
}

/**
 * Adapted from SSComposeCookBook's TabBar & Progress animations:
 * Clean segmented step progress strip with smooth animated spring fills.
 */
@Composable
fun CookbookStepProgressBar(
    steps: List<String>,
    currentStep: Int,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            steps.forEachIndexed { idx, label ->
                val isComplete = idx < currentStep
                val isActive = idx == currentStep
                val fillFraction by animateFloatAsState(
                    targetValue = when {
                        isComplete -> 1f
                        isActive -> 0.55f
                        else -> 0f
                    },
                    animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.84f, stiffness = 300f),
                    label = "cookbook_step_fill_$idx"
                )
                val labelColor by animateColorAsState(
                    targetValue = when {
                        isActive || isComplete -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(if (reducedMotion) 0 else 180),
                    label = "cookbook_step_label_$idx"
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        if (fillFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillFraction)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                    Text(
                        text = "${idx + 1}. $label",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isActive || isComplete) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Adapted from SSComposeCookBook's Content & Gesture Animation:
 * Borderless 3D tap-to-flip card rotating cleanly around the Y axis on RenderThread.
 */
@Composable
fun CookbookFlipCard(
    flipped: Boolean,
    onFlipToggle: () -> Unit,
    modifier: Modifier = Modifier,
    frontColor: Color = MaterialTheme.colorScheme.surface,
    backColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
    cornerRadius: Dp = NexusRadius.lg,
    frontContent: @Composable BoxScope.() -> Unit,
    backContent: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.8f, stiffness = 280f),
        label = "cookbook_flip_rotation"
    )
    val showBack = rotation > 90f

    Surface(
        onClick = {
            haptic.tapLight()
            onFlipToggle()
        },
        shape = RoundedCornerShape(cornerRadius),
        color = if (showBack) backColor else frontColor,
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                if (!reducedMotion) {
                    rotationY = rotation
                    cameraDistance = 12f * density
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    if (showBack && !reducedMotion) {
                        rotationY = 180f
                    }
                }
        ) {
            if (showBack) backContent() else frontContent()
        }
    }
}

/**
 * Adapted from SSComposeCookBook's Content Animation:
 * Borderless collapsible info/tip banner with a slim 4.dp left accent strip and spring chevron.
 */
@Composable
fun CookbookExpandableBanner(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    leadingIcon: ImageVector? = null,
    expandedContent: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) tween(0) else MotionSpec.snappySpring(),
        label = "cookbook_expand_chevron"
    )

    Surface(
        shape = RoundedCornerShape(NexusRadius.md),
        color = containerColor,
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable {
                            haptic.tapLight()
                            onToggle()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (leadingIcon != null) {
                        CategoryIconBadge(
                            icon = leadingIcon,
                            tint = accentColor,
                            containerColor = accentColor.copy(alpha = 0.14f),
                            size = 32.dp,
                            iconSize = 17.dp,
                            cornerRadius = 9.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (expanded) 3 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronAngle }
                    )
                }
                AnimatedVisibility(
                    visible = expanded,
                    enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(MotionSpec.snappySpring()) + fadeIn(tween(150)),
                    exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(tween(140)) + fadeOut(tween(100))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                        expandedContent()
                    }
                }
            }
        }
    }
}
