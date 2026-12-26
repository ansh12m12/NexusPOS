package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Detects whether the user disabled system animations (reduced motion).
 * Safe on Robolectric/JVM tests where the resolver defaults to 1f.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Lightweight staggered fade + rise entrance for top-of-screen sections & hero cards.
 * Honors reduced motion and avoids running on deep scrolled list items.
 */
fun Modifier.staggeredEntrance(
    index: Int,
    reducedMotion: Boolean = false,
    maxIndex: Int = 6
): Modifier = composed {
    if (reducedMotion || index > maxIndex) {
        this
    } else {
        val alpha = remember { Animatable(0f) }
        val offsetY = remember { Animatable(18f) }
        LaunchedEffect(Unit) {
            delay((index.coerceAtLeast(0) * 35L).coerceAtMost(210L))
            launch { alpha.animateTo(1f, animationSpec = tween(240)) }
            offsetY.animateTo(
                0f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        graphicsLayer {
            this.alpha = alpha.value
            this.translationY = offsetY.value
        }
    }
}

/**
 * Animated press scale wrapper giving tactile spring feedback on tiles/cards.
 */
@Composable
fun NexusPressCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    color: Color = MaterialTheme.colorScheme.surface,
    border: BorderStroke? = BorderStroke(1.dp, LocalNexusSemanticColors.current.borderSubtle),
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && pressed && enabled) 0.975f else 1f,
        animationSpec = MotionSpec.snappySpring(),
        label = "press_card_scale"
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = shape,
        color = color,
        border = border,
        modifier = modifier.scale(scale),
        content = content
    )
}

/**
 * Clean large tab header matching the attached reference screens.
 */
@Composable
fun NexusTabTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

/**
 * Category-aware rounded glyph tile for products in Sell & Stock lists.
 */
@Composable
fun ProductCategoryGlyph(
    category: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val norm = category.lowercase()
    val icon = when {
        "pharm" in norm || "med" in norm || "health" in norm -> Icons.Rounded.LocalPharmacy
        "cafe" in norm || "tea" in norm || "coffee" in norm || "bev" in norm || "drink" in norm -> Icons.Rounded.LocalCafe
        "food" in norm || "snack" in norm || "meal" in norm || "pizza" in norm || "burger" in norm || "dine" in norm || "rest" in norm -> Icons.Rounded.Fastfood
        "groc" in norm || "dairy" in norm || "grain" in norm || "rice" in norm || "oil" in norm -> Icons.Rounded.LocalGroceryStore
        "cloth" in norm || "apparel" in norm || "wear" in norm || "fashion" in norm -> Icons.Rounded.Checkroom
        "elect" in norm || "tech" in norm || "phone" in norm || "gadget" in norm -> Icons.Rounded.Devices
        norm.isBlank() || norm == "general" || norm == "all" -> Icons.Rounded.ShoppingBag
        else -> Icons.Rounded.Category
    }
    val semantics = LocalNexusSemanticColors.current
    val paletteIndex = remember(category) { abs(category.lowercase().hashCode()) % 4 }
    val (bg, fg) = when (paletteIndex) {
        0 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        1 -> semantics.successContainer to semantics.success
        2 -> semantics.warningContainer to semantics.warning
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

/**
 * Clean circular initial avatar matching Khata and More profile headers.
 */
@Composable
fun NexusInitialAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    photoPath: String = ""
) {
    val photoFile = remember(photoPath) {
        if (photoPath.isBlank()) null
        else java.io.File(photoPath).takeIf { it.exists() && it.length() > 0L }
    }
    if (photoFile != null) {
        coil.compose.AsyncImage(
            model = photoFile,
            contentDescription = "$name photo",
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        )
        return
    }
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.isEmpty() -> "N"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.34f).sp
            ),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1
        )
    }
}

/**
 * Semantic pill badge ("Low", "Out", "Online", "Offline", "Settled") tuned for both palettes.
 */
enum class NexusTagTone { NEUTRAL, PRIMARY, SUCCESS, WARNING, ERROR }

@Composable
fun NexusStatusTag(
    label: String,
    tone: NexusTagTone,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    val (bg, fg) = when (tone) {
        NexusTagTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        NexusTagTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        NexusTagTone.SUCCESS -> semantics.successContainer to semantics.success
        NexusTagTone.WARNING -> semantics.warningContainer to semantics.warning
        NexusTagTone.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = label,
            style = TabularNumberStyle.merge(
                MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
            ),
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Inline rounded pill stepper for Sell product rows with spring bounce.
 * Minimum 48dp touch targets on both +/- controls.
 */
@Composable
fun NexusInlinePillStepper(
    qtyLabel: String,
    productName: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            IconButton(
                onClick = {
                    haptic.tapLight()
                    onDecrement()
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "One less $productName",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedContent(
                targetState = qtyLabel,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (scaleIn(initialScale = 0.78f, animationSpec = MotionSpec.snappySpring()) + fadeIn(tween(110))) togetherWith
                            (scaleOut(targetScale = 0.78f) + fadeOut(tween(80)))
                    }
                },
                label = "stepper_qty"
            ) { text ->
                Text(
                    text = text,
                    style = TabularNumberStyle.merge(
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
            IconButton(
                onClick = {
                    haptic.tapLight()
                    onIncrement()
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "One more $productName",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Animated floating primary pill bar for the Sell screen:
 *   [ count ]   View bill   ₹total
 */
@Composable
fun FloatingViewBillBar(
    visible: Boolean,
    itemCount: Int,
    totalFormatted: String,
    label: String = "View bill",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) {
            fadeIn(tween(80))
        } else {
            slideInVertically(
                animationSpec = MotionSpec.snappySpring(),
                initialOffsetY = { it / 2 }
            ) + scaleIn(initialScale = 0.94f, animationSpec = MotionSpec.snappySpring()) + fadeIn(tween(160))
        },
        exit = if (reducedMotion) {
            fadeOut(tween(80))
        } else {
            slideOutVertically(
                animationSpec = tween(160),
                targetOffsetY = { it / 2 }
            ) + fadeOut(tween(120))
        },
        modifier = modifier
    ) {
        Surface(
            onClick = {
                haptic.confirmTick()
                onClick()
            },
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("floating_view_bill_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                ) {
                    AnimatedContent(
                        targetState = itemCount,
                        transitionSpec = {
                            if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else (scaleIn(initialScale = 0.72f, animationSpec = MotionSpec.snappySpring()) + fadeIn(tween(100))) togetherWith fadeOut(tween(60))
                        },
                        label = "bill_bar_count"
                    ) { count ->
                        Text(
                            text = count.toString(),
                            style = TabularNumberStyle.merge(
                                MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            ),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.weight(1f)
                )
                AnimatedContent(
                    targetState = totalFormatted,
                    transitionSpec = {
                        if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else (slideInVertically { -it / 3 } + fadeIn(tween(140))) togetherWith
                            (slideOutVertically { it / 3 } + fadeOut(tween(90)))
                    },
                    label = "bill_bar_total"
                ) { total ->
                    Text(
                        text = total,
                        style = TabularNumberStyle.merge(
                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        ),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

/**
 * Animated numeric counter that keeps tabular numerals so KPI values glide without jitter.
 */
@Composable
fun AnimatedTabularNumber(
    targetValue: Double,
    formatter: (Double) -> String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    val reducedMotion = rememberReducedMotion()
    val animated by animateFloatAsState(
        targetValue = targetValue.toFloat(),
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessLow
        ),
        label = "animated_counter"
    )
    Text(
        text = formatter(if (reducedMotion) targetValue else animated.toDouble()),
        style = TabularNumberStyle.merge(style),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Grouped rounded section card matching the attached More screen layout.
 */
@Composable
fun NexusGroupedSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, LocalNexusSemanticColors.current.borderSubtle)
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

/**
 * Clean grouped navigation/action row inside NexusGroupedSection.
 */
@Composable
fun NexusGroupedRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingValue: String? = null,
    valueTone: NexusTagTone = NexusTagTone.NEUTRAL,
    destructive: Boolean = false,
    showDivider: Boolean = true,
    testTag: String? = null
) {
    val haptic = LocalHapticFeedback.current
    val semantics = LocalNexusSemanticColors.current
    val accent = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val iconBg = if (destructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    }
    val valueColor = when (valueTone) {
        NexusTagTone.WARNING -> semantics.warning
        NexusTagTone.SUCCESS -> semantics.success
        NexusTagTone.ERROR -> MaterialTheme.colorScheme.error
        NexusTagTone.PRIMARY -> MaterialTheme.colorScheme.primary
        NexusTagTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .clickable(
                    role = Role.Button,
                    onClick = {
                        haptic.tapLight()
                        onClick()
                    }
                )
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.5.sp
                    ),
                    color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!trailingValue.isNullOrBlank()) {
                Text(
                    text = trailingValue,
                    style = TabularNumberStyle.merge(
                        MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    ),
                    color = valueColor,
                    maxLines = 1
                )
            }
            if (!destructive) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 1.dp,
                color = semantics.borderSubtle,
                modifier = Modifier.padding(start = 60.dp)
            )
        }
    }
}

/**
 * Smooth sliding segmented pill control matching the capsule glider switcher aesthetic.
 */
@Composable
fun <T> NexusSegmentedControl(
    options: List<Pair<T, String>>,
    selectedOption: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "segment"
) {
    NexusGliderTabs(
        items = options.map { (_, label) ->
            NexusGliderTabItem(
                label = label,
                testTag = "${testTagPrefix}_${label.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
            )
        },
        selectedIndex = options.indexOfFirst { it.first == selectedOption }.coerceAtLeast(0),
        onSelect = { idx ->
            options.getOrNull(idx)?.let { onSelect(it.first) }
        },
        modifier = modifier
    )
}

/**
 * Tab descriptor for [NexusGliderTabs] with an optional notification badge count.
 */
data class NexusGliderTabItem(
    val label: String,
    val badgeCount: Int = 0,
    val testTag: String = ""
)

/**
 * Pill-shaped sliding glider tab switcher inspired by modern capsule switchers:
 * soft ambient track, spring-animated capsule glider behind the active label,
 * and optional notification badges that illuminate when selected.
 */
@Composable
fun NexusGliderTabs(
    items: List<NexusGliderTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val count = items.size

    Surface(
        shape = RoundedCornerShape(99.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, LocalNexusSemanticColors.current.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(4.dp)
        ) {
            val segmentWidth = maxWidth / count
            val thumbOffset by animateDpAsState(
                targetValue = segmentWidth * safeIndex,
                animationSpec = if (reducedMotion) tween(0) else MotionSpec.snappySpring(),
                label = "glider_thumb"
            )
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(99.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
            ) {
                items.forEachIndexed { idx, item ->
                    val isSelected = idx == safeIndex
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(150),
                        label = "glider_label"
                    )
                    val badgeBg by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        animationSpec = tween(150),
                        label = "glider_badge_bg"
                    )
                    val badgeFg by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(150),
                        label = "glider_badge_fg"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(99.dp))
                            .semantics { selected = isSelected }
                            .clickable(
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) haptic.tapLight()
                                    onSelect(idx)
                                }
                            )
                            .then(
                                if (item.testTag.isNotBlank()) Modifier.testTag(item.testTag) else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.badgeCount > 0) {
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(badgeBg)
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = badgeFg,
                                        maxLines = 1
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

