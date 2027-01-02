package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.config.AutomationSettings
import com.example.core.data.CartLine
import com.example.core.data.CartTotals
import com.example.core.data.ComputedLine
import com.example.core.data.PaymentTenderInput
import com.example.core.data.WeightUnitHelper
import com.example.core.database.CustomerEntity
import com.example.core.database.ProductEntity
import com.example.core.domain.PricingEvaluationResult
import com.example.core.domain.UomConversionHelper
import com.example.core.domain.UomLookupIndex
import com.example.core.domain.UomOption
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val CheckoutDrawerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
private val PeekDrawerShape = RoundedCornerShape(NexusRadius.xl)

internal enum class MobileCartDrawerStage {
    PEEK,      // Compact drawer anchored above dock showing latest 2 items
    EXPANDED,  // Taller vertical list drawer for rapid qty edits/removals
    CHECKOUT   // Unified ~85% height drawer combining full cart + checkout payment
}

/**
 * Unified 3-stage adaptive cart & checkout drawer for mobile POS.
 * Replaces stacked Cart Modal + Fullscreen Checkout dialog with one fluid surface:
 * - PEEK: strictly shows the 2 latest lines + quick Cash / UPI / Credit strip.
 * - EXPANDED: expands gently when scrolling/dragging up; collapses on outside tap/hold.
 * - CHECKOUT: morphs smoothly to ~85% height, combining editable cart items, discounts,
 *   hold/clear actions, customer selector, loyalty redemption, splits, UPI QR, and payment.
 */
@Composable
internal fun MobileCartPeekTray(
    stage: MobileCartDrawerStage,
    onStageChange: (MobileCartDrawerStage) -> Unit,
    availableHeight: Dp,
    cartTotals: CartTotals,
    productsById: Map<String, ProductEntity>,
    uomIndex: UomLookupIndex,
    pricingEval: PricingEvaluationResult,
    taxInclusive: Boolean,
    invoiceDiscValue: Double,
    selectedCustomer: CustomerEntity?,
    customerBalance: Double,
    customers: List<CustomerEntity>,
    customerBalances: Map<String, Double>,
    canOverrideCreditLimit: Boolean,
    availablePoints: Int,
    minRedeemPoints: Int,
    maxRedeemablePoints: Int,
    pointValue: Double,
    automationSettings: AutomationSettings,
    orgName: String,
    currencyCode: String,
    currencySymbol: String,
    initialCheckoutMethod: String,
    isSubmitting: Boolean,
    onSelectCustomer: (CustomerEntity?) -> Unit,
    onQuickCreateCustomer: (String) -> Unit,
    onStepQty: (CartLine, Double) -> Unit,
    onRemoveLine: (CartLine) -> Unit,
    onEditLine: (CartLine) -> Unit,
    onSwitchLineUom: (CartLine, UomOption) -> Unit,
    onOpenDiscount: () -> Unit,
    onOpenPromoBreakdown: () -> Unit,
    onOpenUpiSettings: (() -> Unit)?,
    onHold: () -> Unit,
    onClear: () -> Unit,
    onShowMessage: (String) -> Unit,
    onExpressCash: () -> Unit,
    onExpressUpi: () -> Unit,
    onExpressCredit: () -> Unit,
    onConfirmCheckout: (docType: String, payments: List<PaymentTenderInput>, allowCreditOverride: Boolean, redeemPointsCount: Int, extraNote: String) -> Unit,
    trayModifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    val scope = rememberCoroutineScope()
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    fun cancelSettle() {
        settleJob?.cancel()
        settleJob = null
    }
    fun settleDragToZero() {
        val start = dragOffsetPx
        if (start == 0f) return
        cancelSettle()
        settleJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = 0f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ) { value, _ ->
                dragOffsetPx = value
            }
        }
    }
    val listState = rememberLazyListState()
    val computedLines = cartTotals.lines
    val latestFirstLines = remember(computedLines) { computedLines.asReversed() }
    val totalUnits = remember(computedLines) { computedLines.sumOf { it.source.qty } }
    val totalFormatted = remember(currencySymbol, cartTotals.grandTotal) {
        fmtMoney(currencySymbol, cartTotals.grandTotal)
    }
    val canExpandList = latestFirstLines.size > 2
    val isCheckoutStage = stage == MobileCartDrawerStage.CHECKOUT
    val effectiveExpandedList = stage == MobileCartDrawerStage.EXPANDED && canExpandList

    // Keep system back collapsing the drawer before exiting the POS screen.
    BackHandler(enabled = stage != MobileCartDrawerStage.PEEK) {
        onStageChange(MobileCartDrawerStage.PEEK)
    }

    val cardHeightDp = 50.dp
    val cardGapDp = 4.dp
    val listPadDp = 8.dp
    val collapsedListHeight = when {
        latestFirstLines.size <= 1 -> cardHeightDp + listPadDp + 2.dp
        else -> (cardHeightDp * 2) + cardGapDp + listPadDp + 2.dp
    }
    val expandedListHeight = ((cardHeightDp + cardGapDp) * latestFirstLines.size + listPadDp)
        .coerceAtLeast(collapsedListHeight)
        .coerceAtMost(320.dp)

    val animatedListHeight by animateDpAsState(
        targetValue = if (effectiveExpandedList) expandedListHeight else collapsedListHeight,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "pos_cart_drawer_list_height"
    )

    val checkoutTargetHeight = (availableHeight * 0.85f).coerceIn(
        minimumValue = minOf(420.dp, (availableHeight - 8.dp).coerceAtLeast(240.dp)),
        maximumValue = (availableHeight - 8.dp).coerceAtLeast(240.dp)
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = if (isCheckoutStage) 0.42f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pos_checkout_scrim_alpha"
    )

    LaunchedEffect(effectiveExpandedList, stage) {
        if (stage == MobileCartDrawerStage.PEEK && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
            listState.animateScrollToItem(0)
        }
    }
    LaunchedEffect(latestFirstLines.firstOrNull()?.source?.lineKey) {
        if (stage == MobileCartDrawerStage.PEEK && latestFirstLines.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    val openCheckoutThresholdPx = 110f
    val nestedScrollConnection = remember(canExpandList, stage) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && canExpandList && stage == MobileCartDrawerStage.PEEK && available.y < -4f) {
                    onStageChange(MobileCartDrawerStage.EXPANDED)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (stage == MobileCartDrawerStage.EXPANDED && available.y > 10f &&
                    listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                ) {
                    onStageChange(MobileCartDrawerStage.PEEK)
                    return Offset(0f, available.y)
                }
                if (available.y < 0f && (stage == MobileCartDrawerStage.EXPANDED || !canExpandList)) {
                    cancelSettle()
                    dragOffsetPx = (dragOffsetPx + available.y * 0.45f).coerceIn(-150f, 0f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (dragOffsetPx <= -openCheckoutThresholdPx) {
                    cancelSettle()
                    dragOffsetPx = 0f
                    onStageChange(MobileCartDrawerStage.CHECKOUT)
                } else if (dragOffsetPx != 0f) {
                    settleDragToZero()
                }
                return Velocity.Zero
            }
        }
    }

    val paymentState = rememberCheckoutPaymentState(
        grandTotal = cartTotals.grandTotal,
        initialPaymentMethod = initialCheckoutMethod,
        hasValidUpi = automationSettings.hasValidUpi,
        selectedCustomerId = selectedCustomer?.id
    )
    val checkoutMetrics = rememberCheckoutMetrics(
        state = paymentState,
        grandTotal = cartTotals.grandTotal,
        selectedCustomer = selectedCustomer,
        customerBalance = customerBalance,
        minRedeemPoints = minRedeemPoints,
        maxRedeemablePoints = maxRedeemablePoints,
        pointValue = pointValue,
        canOverrideCreditLimit = canOverrideCreditLimit
    )
    // Whenever entering CHECKOUT with a specific initial method (e.g. Express Credit guard), re-seed cleanly.
    LaunchedEffect(isCheckoutStage, initialCheckoutMethod) {
        if (isCheckoutStage && paymentState.appliedSplitNote.isBlank()) {
            val targetMethod = initialCheckoutMethod.uppercase()
                .takeIf { it in CheckoutPaymentState.PAYMENT_METHODS } ?: "CASH"
            if (paymentState.activeSingleMethod != null || paymentState.amounts.values.all { it.isBlank() }) {
                paymentState.resetForMethod(targetMethod, checkoutMetrics.effectiveTotal, openUpiQrIfValid = automationSettings.hasValidUpi)
            }
        }
    }
    LaunchedEffect(checkoutMetrics.effectiveTotal) {
        paymentState.syncSingleAmount(checkoutMetrics.effectiveTotal)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (scrimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onStageChange(MobileCartDrawerStage.PEEK) }
                    )
                    .testTag("pos_drawer_scrim")
            )
        }

        val drawerShape = if (isCheckoutStage) CheckoutDrawerShape else PeekDrawerShape

        val drawerSizeModifier = if (isCheckoutStage) {
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(checkoutTargetHeight)
                .imePadding()
        } else {
            trayModifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, bottom = 6.dp)
        }

        Surface(
            shape = drawerShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = if (isCheckoutStage) semantics.borderSubtle.copy(alpha = 0.65f) else semantics.borderSubtle
            ),
            shadowElevation = if (isCheckoutStage) 12.dp else 8.dp,
            modifier = drawerSizeModifier
                .offset { IntOffset(0, dragOffsetPx.roundToInt()) }
                .testTag(if (isCheckoutStage) "pos_checkout_drawer" else "pos_cart_drawer")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Shared interactive drag handle & adaptive header
                Surface(
                    onClick = {
                        when (stage) {
                            MobileCartDrawerStage.PEEK -> {
                                onStageChange(
                                    if (canExpandList) MobileCartDrawerStage.EXPANDED
                                    else MobileCartDrawerStage.CHECKOUT
                                )
                            }
                            MobileCartDrawerStage.EXPANDED -> onStageChange(MobileCartDrawerStage.PEEK)
                            MobileCartDrawerStage.CHECKOUT -> onStageChange(MobileCartDrawerStage.PEEK)
                        }
                    },
                    color = lerp(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.primaryContainer,
                        if (isCheckoutStage) 0.3f else 0.24f
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(stage, canExpandList) {
                            var totalDrag = 0f
                            detectVerticalDragGestures(
                                onDragStart = {
                                    totalDrag = 0f
                                    cancelSettle()
                                },
                                onDragEnd = {
                                    when {
                                        isCheckoutStage && totalDrag > 64f -> {
                                            onStageChange(MobileCartDrawerStage.PEEK)
                                        }
                                        !isCheckoutStage && totalDrag < -110f -> {
                                            onStageChange(MobileCartDrawerStage.CHECKOUT)
                                        }
                                        stage == MobileCartDrawerStage.PEEK && canExpandList && totalDrag < -28f -> {
                                            onStageChange(MobileCartDrawerStage.EXPANDED)
                                        }
                                        stage == MobileCartDrawerStage.EXPANDED && totalDrag > 36f -> {
                                            onStageChange(MobileCartDrawerStage.PEEK)
                                        }
                                        dragOffsetPx <= -openCheckoutThresholdPx * 0.65f -> {
                                            onStageChange(MobileCartDrawerStage.CHECKOUT)
                                        }
                                    }
                                    settleDragToZero()
                                },
                                onDragCancel = { settleDragToZero() },
                                onVerticalDrag = { change, dragAmount ->
                                    totalDrag += dragAmount
                                    if (isCheckoutStage && dragAmount > 0f) {
                                        change.consume()
                                        dragOffsetPx = (dragOffsetPx + dragAmount * 0.7f).coerceIn(0f, 260f)
                                    } else if (!isCheckoutStage && dragAmount < 0f && (!canExpandList || stage == MobileCartDrawerStage.EXPANDED)) {
                                        change.consume()
                                        dragOffsetPx = (dragOffsetPx + dragAmount * 0.5f).coerceIn(-150f, 0f)
                                    } else if (stage == MobileCartDrawerStage.PEEK && canExpandList && totalDrag < -24f) {
                                        change.consume()
                                        onStageChange(MobileCartDrawerStage.EXPANDED)
                                    }
                                }
                            )
                        }
                        .testTag("pos_peek_header")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 14.dp,
                                end = if (isCheckoutStage) 6.dp else 6.dp,
                                top = if (isCheckoutStage) 8.dp else 5.dp,
                                bottom = if (isCheckoutStage) 6.dp else 3.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (isCheckoutStage) {
                                    Text(
                                        text = if (checkoutMetrics.isInvoice) "Cart & Checkout" else "Save Document",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${computedLines.size} line${if (computedLines.size == 1) "" else "s"} · ${trimPosQty(totalUnits)} qty · $totalFormatted",
                                        style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${computedLines.size} line${if (computedLines.size == 1) "" else "s"} · ${trimPosQty(totalUnits)} qty",
                                            style = MaterialTheme.typography.labelMedium.merge(MonoTabularStyle),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!effectiveExpandedList && latestFirstLines.size > 2) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = "+${latestFirstLines.size - 2} more",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        } else if (pricingEval.hasPromos) {
                                            Surface(
                                                shape = CircleShape,
                                                color = semantics.incomeContainer
                                            ) {
                                                Text(
                                                    text = "-${fmtMoney(currencySymbol, pricingEval.totalSavings)}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp).merge(MonoTabularStyle),
                                                    fontWeight = FontWeight.Bold,
                                                    color = semantics.income,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (isCheckoutStage) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = onHold,
                                        enabled = computedLines.isNotEmpty(),
                                        modifier = Modifier.testTag("drawer_hold_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.PauseCircleOutline,
                                            contentDescription = "Hold bill",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = onClear,
                                        enabled = computedLines.isNotEmpty(),
                                        modifier = Modifier.testTag("drawer_clear_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Clear cart",
                                            tint = semantics.expense,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onStageChange(MobileCartDrawerStage.PEEK) },
                                        modifier = Modifier.testTag("drawer_collapse_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.ExpandMore,
                                            contentDescription = "Collapse drawer",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    if (canExpandList) {
                                        Icon(
                                            imageVector = if (effectiveExpandedList) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                            contentDescription = if (effectiveExpandedList) "Collapse cart drawer" else "Expand cart drawer",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Surface(
                                        onClick = { onStageChange(MobileCartDrawerStage.CHECKOUT) },
                                        shape = CircleShape,
                                        color = lerp(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primaryContainer, 0.78f),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("pos_peek_expand_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Checkout",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandLess,
                                                contentDescription = "Expand cart and checkout drawer",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isCheckoutStage) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = semantics.borderSubtle.copy(alpha = 0.7f)
                    )
                    // Scrollable unified Cart + Checkout body
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CheckoutPaymentSections(
                            state = paymentState,
                            metrics = checkoutMetrics,
                            grandTotal = cartTotals.grandTotal,
                            selectedCustomer = selectedCustomer,
                            customerBalance = customerBalance,
                            canOverrideCreditLimit = canOverrideCreditLimit,
                            allowDocumentModeSwitch = true,
                            currencySymbol = currencySymbol,
                            availablePoints = availablePoints,
                            minRedeemPoints = minRedeemPoints,
                            maxRedeemablePoints = maxRedeemablePoints,
                            pointValue = pointValue,
                            automationSettings = automationSettings,
                            orgName = orgName,
                            currencyCode = currencyCode,
                            onOpenUpiSettings = onOpenUpiSettings,
                            onShowMessage = onShowMessage,
                            customers = customers,
                            customerBalances = customerBalances,
                            onSelectCustomer = onSelectCustomer,
                            onQuickCreateCustomer = onQuickCreateCustomer,
                            cartSummarySlot = {
                                UnifiedDrawerCartSection(
                                    cartTotals = cartTotals,
                                    productsById = productsById,
                                    uomIndex = uomIndex,
                                    pricingEval = pricingEval,
                                    taxInclusive = taxInclusive,
                                    invoiceDiscValue = invoiceDiscValue,
                                    currencySymbol = currencySymbol,
                                    onStepQty = onStepQty,
                                    onRemoveLine = onRemoveLine,
                                    onEditLine = onEditLine,
                                    onSwitchLineUom = onSwitchLineUom,
                                    onOpenDiscount = onOpenDiscount,
                                    onOpenPromoBreakdown = onOpenPromoBreakdown
                                )
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = semantics.borderSubtle.copy(alpha = 0.7f)
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CheckoutPaymentBottomBar(
                            metrics = checkoutMetrics,
                            docType = paymentState.docType,
                            currencySymbol = currencySymbol,
                            isSubmitting = isSubmitting,
                            onConfirm = {
                                if (isSubmitting) return@CheckoutPaymentBottomBar
                                onConfirmCheckout(
                                    paymentState.docType,
                                    checkoutMetrics.parsedPayments,
                                    paymentState.overrideCredit,
                                    checkoutMetrics.validRedeem,
                                    paymentState.appliedSplitNote
                                )
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    // Compact PEEK / EXPANDED vertical drawer list
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(cardGapDp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(animatedListHeight)
                            .nestedScroll(nestedScrollConnection)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("pos_peek_cart_list")
                    ) {
                        items(
                            items = latestFirstLines,
                            key = { it.source.lineKey },
                            contentType = { "pos_peek_card" }
                        ) { cl ->
                            MobileCartPeekItemCard(
                                computed = cl,
                                currencySymbol = currencySymbol,
                                onStepQty = { delta -> onStepQty(cl.source, delta) },
                                onClick = { onEditLine(cl.source) }
                            )
                        }
                    }

                    // Unified express checkout bar (keeps pos_mobile_cart_bar + express button testTags)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 7.dp)
                            .testTag("pos_mobile_cart_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Surface(
                            onClick = { onStageChange(MobileCartDrawerStage.CHECKOUT) },
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = selectedCustomer?.name ?: "Charge / Split / Cart",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = totalFormatted,
                                    style = MaterialTheme.typography.titleMedium.merge(MonoTabularStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            onClick = onExpressCash,
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = semantics.income,
                            modifier = Modifier.height(48.dp).testTag("pos_express_cash_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Rounded.Payments,
                                    contentDescription = "Instant cash checkout",
                                    tint = semantics.onIncome,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Cash",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = semantics.onIncome,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            onClick = onExpressUpi,
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.height(48.dp).testTag("pos_express_upi_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Rounded.QrCode2,
                                    contentDescription = "Instant UPI checkout",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "UPI",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            onClick = onExpressCredit,
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = semantics.warningContainer,
                            modifier = Modifier.height(48.dp).testTag("pos_express_credit_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 9.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = "Credit Khata checkout",
                                    tint = semantics.warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.checkout_credit_label),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = semantics.warning,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    CheckoutAuxDialogs(
        state = paymentState,
        effectiveTotal = checkoutMetrics.effectiveTotal,
        cartLines = cartTotals.lines,
        currencySymbol = currencySymbol,
        currencyCode = currencyCode,
        orgName = orgName,
        automationSettings = automationSettings,
        hasCustomerSelected = selectedCustomer != null,
        onDiscard = { onStageChange(MobileCartDrawerStage.PEEK) }
    )
}

@Composable
private fun UnifiedDrawerCartSection(
    cartTotals: CartTotals,
    productsById: Map<String, ProductEntity>,
    uomIndex: UomLookupIndex,
    pricingEval: PricingEvaluationResult,
    taxInclusive: Boolean,
    invoiceDiscValue: Double,
    currencySymbol: String,
    onStepQty: (CartLine, Double) -> Unit,
    onRemoveLine: (CartLine) -> Unit,
    onEditLine: (CartLine) -> Unit,
    onSwitchLineUom: (CartLine, UomOption) -> Unit,
    onOpenDiscount: () -> Unit,
    onOpenPromoBreakdown: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val lines = cartTotals.lines
    var showAllItems by remember(lines.size <= 4) { mutableStateOf(lines.size <= 4) }
    val visibleLines = if (showAllItems || lines.size <= 2) lines else lines.takeLast(2)
    val hiddenCount = (lines.size - visibleLines.size).coerceAtLeast(0)

    Surface(
        shape = RoundedCornerShape(NexusRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, semantics.borderSubtle.copy(alpha = 0.7f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().testTag("drawer_cart_section")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.ShoppingCart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Items in Bill (${lines.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "Tap any item to edit price or discount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = onOpenDiscount,
                    modifier = Modifier.testTag("drawer_discount_button")
                ) {
                    Icon(Icons.Rounded.LocalOffer, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (invoiceDiscValue > 0.0) "Disc*" else "Disc", fontWeight = FontWeight.SemiBold)
                }
            }

            visibleLines.forEachIndexed { idx, cl ->
                key(cl.source.lineKey) {
                val line = cl.source
                val willOversell = !line.isFreeItem && line.maxAvailableStock - line.qty < 0.0
                val isWeighted = line.sellByWeight || WeightUnitHelper.isWeightOrVolumeUnit(line.unit)
                val unitShort = WeightUnitHelper.shortUnitLabel(line.unit)
                val qtyLabel = if (isWeighted) {
                    WeightUnitHelper.friendlyWeightDisplay(line.qty, line.unit)
                } else {
                    WeightUnitHelper.formatQty(line.qty)
                }
                val parentProduct = productsById[line.productId]
                val uomOptions = remember(line.productId, line.variantId, line.isFreeItem, parentProduct, uomIndex) {
                    if (!line.isFreeItem && parentProduct != null && line.variantId.isBlank()) {
                        uomIndex.optionsForProduct(
                            productId = parentProduct.id,
                            baseUnit = parentProduct.unit,
                            baseSellingPrice = parentProduct.sellingPrice,
                            basePurchasePrice = parentProduct.purchasePrice
                        )
                    } else emptyList()
                }
                Surface(
                    onClick = { if (!line.isFreeItem) onEditLine(line) },
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = if (willOversell) lerp(MaterialTheme.colorScheme.surface, semantics.warningContainer, 0.45f)
                    else lerp(MaterialTheme.colorScheme.surface, semantics.tonalSurface, 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = line.displayTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (line.isFreeItem) "FREE" else fmtMoney(currencySymbol, cl.lineTotal),
                                style = MaterialTheme.typography.titleSmall.merge(MonoTabularStyle),
                                fontWeight = FontWeight.Bold,
                                color = if (line.isFreeItem) semantics.income else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${fmtMoney(currencySymbol, line.unitPrice)}/$unitShort" +
                                    if (cl.totalDiscountAmount > 0.0) " · -${fmtMoney(currencySymbol, cl.totalDiscountAmount)}" else "",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = if (cl.totalDiscountAmount > 0.0) semantics.income else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (!line.isFreeItem) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onStepQty(line, -1.0) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease ${line.productName}", modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        text = qtyLabel,
                                        style = MaterialTheme.typography.labelLarge.merge(MonoTabularStyle),
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = { onStepQty(line, 1.0) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase ${line.productName}", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { onRemoveLine(line) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove ${line.productName}",
                                            tint = semantics.expense,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "×$qtyLabel",
                                    style = MaterialTheme.typography.labelMedium.merge(MonoTabularStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = semantics.income,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (line.appliedRuleTitle.isNotBlank() || uomOptions.size > 1 || willOversell || abs(line.conversionFactor - 1.0) > 0.0001) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (line.appliedRuleTitle.isNotBlank()) {
                                    Surface(
                                        onClick = onOpenPromoBreakdown,
                                        shape = CircleShape,
                                        color = semantics.incomeContainer
                                    ) {
                                        Text(
                                            text = if (line.isFreeItem) "Promo: ${line.appliedRuleTitle}" else "Rule: ${line.appliedRuleTitle}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = semantics.income,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (uomOptions.size > 1) {
                                    uomOptions.forEach { opt ->
                                        val isCurrent = line.unit.equals(opt.uom, true)
                                        Surface(
                                            onClick = { if (!isCurrent) onSwitchLineUom(line, opt) },
                                            shape = CircleShape,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("drawer_uom_chip_${opt.uom.lowercase()}")
                                        ) {
                                            Text(
                                                text = WeightUnitHelper.shortUnitLabel(opt.uom).uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                if (willOversell) {
                                    Text(
                                        text = "Low/unrecorded stock",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantics.warning,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            if (abs(line.conversionFactor - 1.0) > 0.0001) {
                                Text(
                                    text = UomConversionHelper.formatConversionHint(line.qty, line.unit, line.conversionFactor, line.baseUnit),
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                if (idx < visibleLines.lastIndex) {
                    Spacer(Modifier.height(2.dp))
                }
                }
            }

            if (lines.size > 2) {
                TextButton(
                    onClick = { showAllItems = !showAllItems },
                    modifier = Modifier.fillMaxWidth().testTag("drawer_toggle_all_items")
                ) {
                    Icon(
                        imageVector = if (showAllItems) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (showAllItems) "Show latest 2 items" else "Show all ${lines.size} items (+$hiddenCount hidden)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            AnimatedVisibility(visible = pricingEval.hasPromos, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    onClick = onOpenPromoBreakdown,
                    shape = CircleShape,
                    color = semantics.incomeContainer,
                    modifier = Modifier.fillMaxWidth().testTag("drawer_promo_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Promo: ${pricingEval.summaryLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semantics.income,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "-${fmtMoney(currencySymbol, pricingEval.totalSavings)}",
                            style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                            fontWeight = FontWeight.Bold,
                            color = semantics.income
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.75.dp, color = semantics.borderSubtle.copy(alpha = 0.55f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(fmtMoney(currencySymbol, cartTotals.subtotal), style = MaterialTheme.typography.bodySmall.merge(MonoTabularStyle))
            }
            if (cartTotals.discountTotal > 0.0) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Discounts", style = MaterialTheme.typography.bodySmall, color = semantics.income)
                    Text(
                        "-${fmtMoney(currencySymbol, cartTotals.discountTotal)}",
                        style = MaterialTheme.typography.bodySmall.merge(MonoTabularStyle),
                        color = semantics.income,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Tax (${if (taxInclusive) "Incl." else "Excl."})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(fmtMoney(currencySymbol, cartTotals.taxTotal), style = MaterialTheme.typography.bodySmall.merge(MonoTabularStyle))
            }
        }
    }
}

@Composable
private fun MobileCartPeekItemCard(
    computed: ComputedLine,
    currencySymbol: String,
    onStepQty: (Double) -> Unit,
    onClick: () -> Unit
) {
    val line = computed.source
    val semantics = LocalNexusSemanticColors.current
    val step = remember(line.unit, line.sellByWeight) {
        WeightUnitHelper.stepperDelta(line.unit, line.sellByWeight)
    }
    val willRemove = line.qty <= step + 0.0001
    val willOversell = !line.isFreeItem && line.maxAvailableStock - line.qty < 0.0
    val qtyText = remember(line.qty, line.unit, line.sellByWeight) {
        if (line.sellByWeight) WeightUnitHelper.friendlyWeightDisplay(line.qty, line.unit)
        else trimPosQty(line.qty)
    }

    Surface(
        onClick = { if (!line.isFreeItem) onClick() },
        shape = RoundedCornerShape(NexusRadius.md),
        color = when {
            line.isFreeItem -> lerp(MaterialTheme.colorScheme.surface, semantics.incomeContainer, 0.45f)
            willOversell -> lerp(MaterialTheme.colorScheme.surface, semantics.warningContainer, 0.45f)
            else -> lerp(MaterialTheme.colorScheme.surface, semantics.tonalSurface, 0.85f)
        },
        border = BorderStroke(
            0.75.dp,
            when {
                line.isFreeItem -> semantics.income.copy(alpha = 0.45f)
                willOversell -> semantics.warning.copy(alpha = 0.45f)
                else -> semantics.borderSubtle.copy(alpha = 0.7f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("pos_peek_line_${line.sku.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = line.displayTitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (line.isFreeItem) {
                        "FREE · ${line.appliedRuleTitle}"
                    } else {
                        "${fmtMoney(currencySymbol, line.unitPrice)} · ${fmtMoney(currencySymbol, computed.lineTotal)}" +
                            if (willOversell) " · Low stock" else ""
                    },
                    style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                    color = when {
                        line.isFreeItem -> semantics.income
                        willOversell -> semantics.warning
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!line.isFreeItem) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        onClick = { onStepQty(-1.0) },
                        shape = CircleShape,
                        color = if (willRemove) semantics.expenseContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            0.75.dp,
                            if (willRemove) semantics.expense.copy(alpha = 0.45f) else semantics.borderSubtle
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                            .testTag("pos_peek_dec_${line.sku.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (willRemove) Icons.Rounded.DeleteOutline else Icons.Rounded.Remove,
                                contentDescription = if (willRemove) "Remove ${line.productName}" else "Decrease ${line.productName}",
                                tint = if (willRemove) semantics.expense else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = qtyText,
                        style = MaterialTheme.typography.labelMedium.merge(MonoTabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Surface(
                        onClick = { onStepQty(1.0) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                            .testTag("pos_peek_inc_${line.sku.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase ${line.productName}",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "×$qtyText",
                    style = MaterialTheme.typography.labelMedium.merge(MonoTabularStyle),
                    fontWeight = FontWeight.Bold,
                    color = semantics.income,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}
