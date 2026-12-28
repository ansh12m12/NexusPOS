package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Reusable Material 3 shimmer placeholder block that respects system reduced-motion settings.
 */
@Composable
fun NexusShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val reducedMotion = rememberReducedMotion()
    val baseColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    if (reducedMotion) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(baseColor)
        )
        return
    }
    val highlightColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    val transition = rememberInfiniteTransition(label = "nexus_shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "nexus_shimmer_shift"
    )
    val brush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(shift, 0f),
        end = Offset(shift + 300f, 180f)
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

/**
 * Standard skeleton row matching list items (avatar + 2 text lines + trailing pill).
 */
@Composable
fun NexusListRowSkeleton(
    modifier: Modifier = Modifier,
    showAvatar: Boolean = true,
    avatarSize: Dp = 44.dp
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading item" },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showAvatar) {
                NexusShimmerBox(
                    modifier = Modifier.size(avatarSize),
                    shape = CircleShape
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NexusShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(14.dp)
                )
                NexusShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.4f)
                        .height(11.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            NexusShimmerBox(
                modifier = Modifier
                    .width(56.dp)
                    .height(24.dp),
                shape = RoundedCornerShape(50)
            )
        }
    }
}

/**
 * Compact card skeleton for KPI/dashboard placeholders during async hydration.
 */
@Composable
fun NexusCardSkeleton(
    modifier: Modifier = Modifier,
    height: Dp = 112.dp
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Loading summary" },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexusShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(12.dp)
                )
                NexusShimmerBox(
                    modifier = Modifier.size(30.dp),
                    shape = RoundedCornerShape(8.dp)
                )
            }
            NexusShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(24.dp)
            )
            NexusShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(10.dp)
            )
        }
    }
}
