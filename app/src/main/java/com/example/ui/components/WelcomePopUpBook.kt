package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.LocalNexusStyleTokens
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Interactive pop-up book welcome centerpiece inspired by DimiVlachos/compose-lab's
 * `core/presentation/components/popup/` onboarding stage, tailored to retail POS.
 *
 * Users can drag the embossed cover horizontally or tap it to unfold the book;
 * three layered paper-cutout storefront scenes rise smoothly out of the center gutter
 * using deferred draw/layer-phase animation reads so scrolling/unfolding stays buttery smooth.
 */
@Composable
fun WelcomePopUpBook(
    isOpen: Boolean,
    sceneIndex: Int,
    onToggleOpen: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    brandTitle: String = "NexusPOS"
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val semantics = LocalNexusSemanticColors.current
    val style = LocalNexusStyleTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    // Normalized 0f (closed flat cover) .. 1f (fully unfolded pop-up book diorama)
    val openProgress = remember { Animatable(if (isOpen) 1f else 0f) }
    val scenePop = remember { Animatable(1f) }

    LaunchedEffect(isOpen, reducedMotion) {
        val target = if (isOpen) 1f else 0f
        if (reducedMotion) {
            openProgress.snapTo(target)
        } else {
            openProgress.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = if (isOpen) 0.72f else 0.86f,
                    stiffness = if (isOpen) 160f else 280f
                )
            )
        }
    }

    LaunchedEffect(sceneIndex, reducedMotion) {
        if (reducedMotion) {
            scenePop.snapTo(1f)
        } else {
            scenePop.snapTo(0.84f)
            scenePop.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 310f))
        }
    }

    val deskShadow = if (isDark) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.16f)
    val paperLight = if (isDark) Color(0xFF282D38) else Color(0xFFFFFCF7)
    val paperEdge = if (isDark) Color(0xFF1D222B) else Color(0xFFE7DFD1)
    val gutterShadow = Color.Black.copy(alpha = if (isDark) 0.42f else 0.14f)
    val accentSuccess = semantics.success
    val accentWarm = semantics.warning
    val accentAlert = semantics.expense

    val awningPrimary = when (sceneIndex % 3) {
        0 -> primary
        1 -> accentSuccess
        else -> accentWarm
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.28f)
                .semantics {
                    contentDescription = if (isOpen) {
                        "Interactive pop-up storefront book open to scene ${sceneIndex + 1}"
                    } else {
                        "Closed welcome book. Drag or tap to open."
                    }
                }
                .pointerInput(isOpen, reducedMotion) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val shouldOpen = openProgress.value > 0.35f
                            if (shouldOpen != isOpen) {
                                haptic.confirmTick()
                                onToggleOpen(shouldOpen)
                            } else {
                                scope.launch {
                                    openProgress.animateTo(
                                        if (isOpen) 1f else 0f,
                                        spring(dampingRatio = 0.78f, stiffness = 240f)
                                    )
                                }
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            scope.launch {
                                val delta = (-dragAmount / (size.width * 0.65f))
                                openProgress.snapTo((openProgress.value + delta).coerceIn(0f, 1f))
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    haptic.confirmTick()
                    onToggleOpen(!isOpen)
                }
                .testTag("welcome_popup_book"),
            contentAlignment = Alignment.Center
        ) {
            // Soft cast shadow on desk surface beneath the open book
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = openProgress.value
                val w = size.width
                val h = size.height
                val bookTop = h * 0.42f
                val bookH = h * 0.48f
                val halfSpread = (w * 0.23f) + (w * 0.21f * p)
                val cx = w * 0.5f

                drawRoundRect(
                    color = deskShadow,
                    topLeft = Offset(cx - halfSpread + 4.dp.toPx(), bookTop + 10.dp.toPx()),
                    size = Size(halfSpread * 2f, bookH + 4.dp.toPx()),
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                )

                // Back/bottom page stack (layered paper thickness)
                for (layer in 3 downTo 1) {
                    val inset = layer * 2.5.dp.toPx()
                    drawRoundRect(
                        color = if (layer % 2 == 0) paperEdge else paperLight.copy(alpha = 0.92f),
                        topLeft = Offset(cx - halfSpread + inset * 0.4f, bookTop + layer * 2.6.dp.toPx()),
                        size = Size(halfSpread * 2f - inset * 0.8f, bookH),
                        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                    )
                }

                // Inside flat pages spread (left + right wings with center gutter crease)
                drawRoundRect(
                    color = paperLight,
                    topLeft = Offset(cx - halfSpread, bookTop),
                    size = Size(halfSpread * 2f, bookH),
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                )

                // Gutter fold shadow down center spine
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, gutterShadow, Color.Transparent),
                        startX = cx - 22.dp.toPx(),
                        endX = cx + 22.dp.toPx()
                    ),
                    topLeft = Offset(cx - 22.dp.toPx(), bookTop),
                    size = Size(44.dp.toPx(), bookH)
                )

                // Delicate ledger lines printed on the open paper pages
                val lineColor = primary.copy(alpha = 0.08f * p)
                if (p > 0.25f) {
                    for (i in 1..4) {
                        val y = bookTop + bookH * (0.22f + i * 0.16f)
                        drawLine(
                            color = lineColor,
                            start = Offset(cx - halfSpread + 16.dp.toPx(), y),
                            end = Offset(cx - 12.dp.toPx(), y),
                            strokeWidth = 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = lineColor,
                            start = Offset(cx + 12.dp.toPx(), y),
                            end = Offset(cx + halfSpread - 16.dp.toPx(), y),
                            strokeWidth = 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Gentle paper glow behind standing diorama
                if (p > 0.15f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                awningPrimary.copy(alpha = 0.20f * p),
                                primaryContainer.copy(alpha = 0.10f * p),
                                Color.Transparent
                            ),
                            center = Offset(cx, h * 0.34f),
                            radius = w * 0.40f
                        ),
                        center = Offset(cx, h * 0.34f),
                        radius = w * 0.40f
                    )
                }
            }

            // Back paper-cutout layer: Stylized Retail Storefront rising from center gutter
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = openProgress.value
                        val rise = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
                        val sp = scenePop.value
                        transformOrigin = TransformOrigin(0.5f, 0.62f)
                        rotationX = (1f - rise) * 86f
                        scaleY = (0.15f + rise * 0.85f) * sp
                        scaleX = 0.92f + rise * 0.08f
                        alpha = (rise * 1.4f).coerceIn(0f, 1f)
                        cameraDistance = 14f * density
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val baseLine = h * 0.63f

                    // Paper hill silhouette behind storefront
                    val hill = Path().apply {
                        moveTo(w * 0.18f, baseLine)
                        quadraticTo(w * 0.34f, h * 0.36f, cx, h * 0.42f)
                        quadraticTo(w * 0.68f, h * 0.30f, w * 0.82f, baseLine)
                        close()
                    }
                    drawPath(hill, color = primaryContainer.copy(alpha = if (isDark) 0.55f else 0.72f))

                    // Storefront main facade cutout
                    val shopW = w * 0.44f
                    val shopH = h * 0.34f
                    val shopL = cx - shopW / 2f
                    val shopT = baseLine - shopH
                    drawRoundRect(
                        color = Color.Black.copy(alpha = if (isDark) 0.35f else 0.08f),
                        topLeft = Offset(shopL + 4.dp.toPx(), shopT + 4.dp.toPx()),
                        size = Size(shopW, shopH),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )
                    drawRoundRect(
                        color = surfaceColor,
                        topLeft = Offset(shopL, shopT),
                        size = Size(shopW, shopH),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )

                    // Warm glowing arched doorway + display windows
                    val doorW = shopW * 0.24f
                    val doorH = shopH * 0.46f
                    drawRoundRect(
                        color = awningPrimary.copy(alpha = 0.24f),
                        topLeft = Offset(cx - doorW / 2f, baseLine - doorH),
                        size = Size(doorW, doorH),
                        cornerRadius = CornerRadius(doorW / 2f, doorW / 2f)
                    )
                    val winW = shopW * 0.24f
                    val winH = shopH * 0.30f
                    drawRoundRect(
                        color = accentWarm.copy(alpha = if (isDark) 0.40f else 0.28f),
                        topLeft = Offset(shopL + shopW * 0.09f, baseLine - shopH * 0.48f),
                        size = Size(winW, winH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    drawRoundRect(
                        color = accentWarm.copy(alpha = if (isDark) 0.40f else 0.28f),
                        topLeft = Offset(shopL + shopW * 0.67f, baseLine - shopH * 0.48f),
                        size = Size(winW, winH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )

                    // Striped scalloped storefront awning
                    val stripes = 7
                    val awningW = shopW * 1.12f
                    val awningL = cx - awningW / 2f
                    val awningT = shopT - 6.dp.toPx()
                    val awningH = h * 0.09f
                    val stripeW = awningW / stripes
                    for (i in 0 until stripes) {
                        val sColor = if (i % 2 == 0) awningPrimary else surfaceColor
                        drawRoundRect(
                            color = sColor,
                            topLeft = Offset(awningL + i * stripeW, awningT),
                            size = Size(stripeW + 0.5f, awningH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        drawCircle(
                            color = sColor,
                            radius = stripeW * 0.5f,
                            center = Offset(awningL + (i + 0.5f) * stripeW, awningT + awningH)
                        )
                    }
                }
            }

            // Mid paper-cutout layer: Rising growth bars & mini floating receipt card
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = openProgress.value
                        val rise = ((p - 0.28f) / 0.72f).coerceIn(0f, 1f)
                        val sp = scenePop.value
                        transformOrigin = TransformOrigin(0.5f, 0.72f)
                        rotationX = (1f - rise) * 88f
                        scaleY = (0.1f + rise * 0.9f) * sp
                        alpha = (rise * 1.6f).coerceIn(0f, 1f)
                        cameraDistance = 12f * density
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val base = h * 0.72f

                    // Left rising sales chart spire cutout
                    val barHeights = listOf(0.11f, 0.17f, 0.23f)
                    val barStartX = w * 0.18f
                    val bw = w * 0.045f
                    barHeights.forEachIndexed { idx, frac ->
                        val bh = h * frac
                        val bx = barStartX + idx * (bw + 5.dp.toPx())
                        drawRoundRect(
                            color = if (idx == 2) accentSuccess else primary.copy(alpha = 0.78f - idx * 0.12f),
                            topLeft = Offset(bx, base - bh),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }

                    // Right floating paper receipt tab
                    val recW = w * 0.16f
                    val recH = h * 0.21f
                    val recX = w * 0.70f
                    val recY = base - recH - 6.dp.toPx()
                    drawRoundRect(
                        color = Color.Black.copy(alpha = if (isDark) 0.3f else 0.10f),
                        topLeft = Offset(recX + 3.dp.toPx(), recY + 4.dp.toPx()),
                        size = Size(recW, recH),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                    )
                    drawRoundRect(
                        color = paperLight,
                        topLeft = Offset(recX, recY),
                        size = Size(recW, recH),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                    )
                    for (r in 0..3) {
                        val ly = recY + recH * (0.24f + r * 0.18f)
                        drawLine(
                            color = if (r == 3) accentSuccess else onSurface.copy(alpha = 0.22f),
                            start = Offset(recX + 8.dp.toPx(), ly),
                            end = Offset(recX + recW - (if (r == 1) 14.dp.toPx() else 8.dp.toPx()), ly),
                            strokeWidth = (if (r == 3) 3.dp else 2.dp).toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Playful floating confetti / light sparkles around the open diorama
                    val floatOff = sin(openProgress.value * PI).toFloat() * 6.dp.toPx()
                    listOf(
                        Triple(w * 0.26f, h * 0.23f - floatOff, primary),
                        Triple(w * 0.74f, h * 0.20f - floatOff * 0.7f, accentWarm),
                        Triple(w * 0.64f, h * 0.13f - floatOff * 1.1f, accentSuccess),
                        Triple(w * 0.36f, h * 0.15f - floatOff * 0.8f, accentAlert)
                    ).forEach { (sx, sy, col) ->
                        drawCircle(color = col.copy(alpha = 0.82f), radius = 4.dp.toPx(), center = Offset(sx, sy))
                        drawCircle(
                            color = col.copy(alpha = 0.24f),
                            radius = 9.dp.toPx(),
                            center = Offset(sx, sy),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }
            }

            // Embossed left-hinged front book cover that flips open smoothly in 3D
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.54f)
                    .height(142.dp)
                    .align(Alignment.Center)
                    .padding(top = 6.dp)
                    .graphicsLayer {
                        val p = openProgress.value
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        rotationY = -p * 172f
                        cameraDistance = 16f * density
                        alpha = (1f - (p - 0.52f).coerceAtLeast(0f) * 3.2f).coerceIn(0f, 1f)
                        translationY = 40.dp.toPx()
                    }
            ) {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 6.dp,
                        bottomStart = 6.dp,
                        topEnd = style.cornerLg,
                        bottomEnd = style.cornerLg
                    ),
                    color = primary,
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(primary, primary.copy(alpha = 0.82f))
                                )
                            )
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        // Subtle stitched book spine accent bar
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .size(width = 4.dp, height = 96.dp)
                                .clip(CircleShape)
                                .background(onPrimary.copy(alpha = 0.24f))
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(start = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = onPrimary.copy(alpha = 0.18f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    tint = onPrimary,
                                    modifier = Modifier.padding(10.dp).size(24.dp)
                                )
                            }
                            Text(
                                text = brandTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp
                                ),
                                color = onPrimary
                            )
                            Text(
                                text = "WELCOME EDITION",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 1.2.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = onPrimary.copy(alpha = 0.82f)
                            )
                        }
                    }
                }
            }
        }

        // Tactile prompt pill beneath the book
        Surface(
            onClick = {
                haptic.confirmTick()
                onToggleOpen(!isOpen)
            },
            shape = RoundedCornerShape(50),
            color = if (isOpen) primaryContainer.copy(alpha = 0.65f) else semantics.tonalSurface,
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("welcome_book_toggle_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isOpen) "Drag or tap cover to close" else "Drag or tap to open welcome book",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
