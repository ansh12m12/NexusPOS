package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.config.DockFunctionId
import com.example.core.config.FeatureFlags
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius

/**
 * Floating "More" navigation menu blending ezBookkeeping's hairline inset list
 * structure with Monekin's soft-tinted rounded category icon badges.
 *
 * Dynamically shows EVERY enabled major function from [DockFunctionId] that is NOT
 * currently pinned in the bottom dock, keeping Settings anchored at the bottom.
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
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(if (reducedMotion) 60 else 140)),
            exit = fadeOut(tween(if (reducedMotion) 50 else 110))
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
                fadeIn(tween(140)) +
                    slideInVertically(tween(170)) { it / 4 } +
                    scaleIn(
                        animationSpec = tween(170),
                        initialScale = 0.94f,
                        transformOrigin = if (useRailAnchor) TransformOrigin(0f, 1f) else TransformOrigin(1f, 1f)
                    )
            },
            exit = if (reducedMotion) {
                fadeOut(tween(60))
            } else {
                fadeOut(tween(110)) +
                    slideOutVertically(tween(130)) { it / 5 } +
                    scaleOut(
                        animationSpec = tween(120),
                        targetScale = 0.95f,
                        transformOrigin = if (useRailAnchor) TransformOrigin(0f, 1f) else TransformOrigin(1f, 1f)
                    )
            }
        ) {
            Surface(
                shape = RoundedCornerShape(NexusRadius.xl),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .width(248.dp)
                    .testTag("more_side_drawer")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 540.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "MORE MODULES",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.7.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )

                    val modTint = MaterialTheme.colorScheme.primary
                    val modContainer = MaterialTheme.colorScheme.primaryContainer
                    unpinnedFeatures.forEachIndexed { idx, fn ->
                        val entry = when (fn) {
                            DockFunctionId.HOME -> DrawerEntry(
                                icon = Icons.Rounded.Dashboard,
                                isActive = activeItemKey == "HOME",
                                tint = modTint,
                                container = modContainer,
                                testTag = "drawer_home_item",
                                onClick = onOpenHome
                            )
                            DockFunctionId.POS -> DrawerEntry(
                                icon = Icons.Rounded.PointOfSale,
                                isActive = activeItemKey == "POS",
                                tint = modTint,
                                container = modContainer,
                                testTag = "drawer_pos_item",
                                onClick = onOpenPos
                            )
                            DockFunctionId.STOCK -> DrawerEntry(
                                icon = Icons.Rounded.Inventory2,
                                isActive = activeItemKey == "STOCK",
                                tint = modTint,
                                container = modContainer,
                                testTag = "drawer_stock_item",
                                onClick = onOpenStock
                            )
                            DockFunctionId.CUSTOMERS -> DrawerEntry(
                                icon = Icons.Rounded.Groups,
                                isActive = activeItemKey == "CUSTOMERS",
                                tint = modTint,
                                container = modContainer,
                                testTag = "drawer_customers_item",
                                onClick = onOpenCustomers
                            )
                            DockFunctionId.SUPPLIERS -> DrawerEntry(
                                icon = Icons.Rounded.LocalShipping,
                                isActive = activeItemKey == "SUPPLIERS",
                                tint = modTint,
                                container = modContainer,
                                testTag = "drawer_suppliers_item",
                                onClick = onOpenSuppliers
                            )
                            DockFunctionId.RESTAURANT -> DrawerEntry(
                                icon = Icons.Rounded.Restaurant,
                                isActive = activeItemKey == "RESTAURANT",
                                tint = modTint,
                                container = modContainer,
                                testTag = "drawer_restaurant_item",
                                onClick = onOpenRestaurant
                            )
                            DockFunctionId.REPORTS -> DrawerEntry(
                                icon = Icons.Rounded.Assessment,
                                isActive = activeItemKey == "FINANCE",
                                tint = modTint,
                                container = modContainer,
                                testTag = "drawer_finance_item",
                                onClick = onOpenReports
                            )
                            DockFunctionId.LOYALTY -> DrawerEntry(
                                icon = Icons.Rounded.CardGiftcard,
                                isActive = activeItemKey == "LOYALTY",
                                tint = modTint,
                                container = modContainer,
                                testTag = "drawer_loyalty_item",
                                onClick = onOpenLoyalty
                            )
                        }
                        InsetMenuRow(
                            icon = entry.icon,
                            label = fn.title,
                            isActive = entry.isActive,
                            iconTint = entry.tint,
                            iconContainer = entry.container,
                            onClick = { onDismiss(); entry.onClick() },
                            testTag = entry.testTag
                        )
                        if (idx < unpinnedFeatures.lastIndex) {
                            InsetRowDivider(startIndent = 58.dp, endIndent = 14.dp)
                        }
                    }

                    if (unpinnedFeatures.isNotEmpty()) {
                        InsetRowDivider(
                            startIndent = 14.dp,
                            endIndent = 14.dp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    InsetMenuRow(
                        icon = Icons.Rounded.Settings,
                        label = "Settings",
                        isActive = activeItemKey == "SETTINGS",
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        iconContainer = semantics.tonalSurface,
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
    val tint: Color,
    val container: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun InsetMenuRow(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    iconTint: Color,
    iconContainer: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val rowBg by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(120),
        label = "drawer_row_bg"
    )
    val badgeTint = if (isActive) MaterialTheme.colorScheme.primary else iconTint
    val badgeBg = if (isActive) MaterialTheme.colorScheme.primaryContainer else iconContainer

    Surface(
        onClick = onClick,
        color = rowBg,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIconBadge(
                icon = icon,
                tint = badgeTint,
                containerColor = badgeBg,
                size = 32.dp,
                iconSize = 18.dp,
                cornerRadius = 9.dp
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                },
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
