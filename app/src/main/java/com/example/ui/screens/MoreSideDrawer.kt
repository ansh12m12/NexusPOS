package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.config.DockFunctionId
import com.example.core.config.FeatureFlags
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.LocalNexusSemanticColors

/**
 * Compact floating menu triggered by the "More" tab, styled with a crisp left-edge
 * active indicator bar.
 *
 * Dynamically shows EVERY enabled major function from [DockFunctionId] that is NOT
 * currently pinned in the bottom dock (Home, POS, Stock, Khata, Suppliers, Restaurant,
 * Reports, Loyalty), and always keeps Settings at the bottom.
 */
@Composable
fun MoreSideDrawerOverlay(
    visible: Boolean,
    featureFlags: FeatureFlags,
    activeItemKey: String = "",
    pinnedDockIds: Set<String> = emptySet(),
    useRailAnchor: Boolean = false,
    onDismiss: () -> Unit,
    onOpenHome: () -> Unit = {},
    onOpenPos: () -> Unit = {},
    onOpenStock: () -> Unit = {},
    onOpenCustomers: () -> Unit = {},
    onOpenRestaurant: () -> Unit,
    onOpenSuppliers: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenLoyalty: () -> Unit = {},
    onOpenSettings: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val reducedMotion = rememberReducedMotion()

    BackHandler(enabled = visible) { onDismiss() }

    val unpinnedFeatures = remember(featureFlags, pinnedDockIds) {
        DockFunctionId.entries.filter { fn ->
            fn.isAvailableFor(featureFlags) && fn.id !in pinnedDockIds
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle scrim so outside taps dismiss smoothly
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(if (reducedMotion) 60 else 150)),
            exit = fadeOut(tween(if (reducedMotion) 50 else 120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .testTag("more_drawer_scrim")
            )
        }

        val anchorAlignment = if (useRailAnchor) Alignment.BottomStart else Alignment.BottomEnd
        val anchorPadding = if (useRailAnchor) {
            Modifier
                .navigationBarsPadding()
                .padding(start = 84.dp, bottom = 16.dp)
        } else {
            Modifier
                .navigationBarsPadding()
                .padding(end = 12.dp, bottom = 84.dp)
        }

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier
                .align(anchorAlignment)
                .then(anchorPadding),
            enter = if (reducedMotion) {
                fadeIn(tween(80))
            } else {
                fadeIn(tween(150)) +
                    slideInVertically(tween(180)) { it / 4 } +
                    scaleIn(
                        animationSpec = tween(180),
                        initialScale = 0.94f,
                        transformOrigin = if (useRailAnchor) TransformOrigin(0f, 1f) else TransformOrigin(1f, 1f)
                    )
            },
            exit = if (reducedMotion) {
                fadeOut(tween(60))
            } else {
                fadeOut(tween(120)) +
                    slideOutVertically(tween(140)) { it / 5 } +
                    scaleOut(
                        animationSpec = tween(130),
                        targetScale = 0.95f,
                        transformOrigin = if (useRailAnchor) TransformOrigin(0f, 1f) else TransformOrigin(1f, 1f)
                    )
            }
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, semantics.borderSubtle),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .width(228.dp)
                    .testTag("more_side_drawer")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 540.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    unpinnedFeatures.forEach { fn ->
                        val (icon, isActive, tag, action) = when (fn) {
                            DockFunctionId.HOME -> DrawerEntry(
                                Icons.Rounded.Dashboard,
                                activeItemKey == "HOME",
                                "drawer_home_item",
                                onOpenHome
                            )
                            DockFunctionId.POS -> DrawerEntry(
                                Icons.Rounded.PointOfSale,
                                activeItemKey == "POS",
                                "drawer_pos_item",
                                onOpenPos
                            )
                            DockFunctionId.STOCK -> DrawerEntry(
                                Icons.Rounded.Inventory2,
                                activeItemKey == "STOCK",
                                "drawer_stock_item",
                                onOpenStock
                            )
                            DockFunctionId.CUSTOMERS -> DrawerEntry(
                                Icons.Rounded.Groups,
                                activeItemKey == "CUSTOMERS",
                                "drawer_customers_item",
                                onOpenCustomers
                            )
                            DockFunctionId.SUPPLIERS -> DrawerEntry(
                                Icons.Rounded.LocalShipping,
                                activeItemKey == "SUPPLIERS",
                                "drawer_suppliers_item",
                                onOpenSuppliers
                            )
                            DockFunctionId.RESTAURANT -> DrawerEntry(
                                Icons.Rounded.Restaurant,
                                activeItemKey == "RESTAURANT",
                                "drawer_restaurant_item",
                                onOpenRestaurant
                            )
                            DockFunctionId.REPORTS -> DrawerEntry(
                                Icons.Rounded.Assessment,
                                activeItemKey == "FINANCE",
                                "drawer_finance_item",
                                onOpenReports
                            )
                            DockFunctionId.LOYALTY -> DrawerEntry(
                                Icons.Rounded.CardGiftcard,
                                activeItemKey == "LOYALTY",
                                "drawer_loyalty_item",
                                onOpenLoyalty
                            )
                        }
                        ReferenceMenuRow(
                            icon = icon,
                            label = fn.title,
                            isActive = isActive,
                            onClick = { onDismiss(); action() },
                            testTag = tag
                        )
                    }
                    if (unpinnedFeatures.isNotEmpty()) {
                        HorizontalDivider(
                            color = semantics.borderSubtle.copy(alpha = 0.7f),
                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 6.dp)
                        )
                    }
                    ReferenceMenuRow(
                        icon = Icons.Rounded.Settings,
                        label = "Settings",
                        isActive = activeItemKey == "SETTINGS",
                        onClick = { onDismiss(); onOpenSettings() },
                        testTag = "drawer_settings_item"
                    )
                }
            }
        }
    }
}

private data class DrawerEntry(
    val icon: ImageVector,
    val isActive: Boolean,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun ReferenceMenuRow(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val highlighted = isActive || pressed

    val rowBg by animateColorAsState(
        targetValue = when {
            isActive -> MaterialTheme.colorScheme.surfaceVariant
            pressed -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(120),
        label = "menu_row_bg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(120),
        label = "menu_row_icon"
    )
    val textColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
        animationSpec = tween(120),
        label = "menu_row_text"
    )
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(140),
        label = "menu_row_indicator"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(rowBg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(end = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Signature vertical left-edge active indicator bar
        Box(
            modifier = Modifier
                .padding(start = 2.dp, end = 10.dp)
                .width(4.dp)
                .height(26.dp)
                .alpha(indicatorAlpha)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
