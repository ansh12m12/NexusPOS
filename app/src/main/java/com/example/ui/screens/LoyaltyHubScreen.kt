package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.LoyaltyTier
import com.example.core.data.LoyaltyTierCalculator
import com.example.core.data.QrVerificationResult
import com.example.core.database.BranchEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.database.LoyaltyLedgerEntity
import com.example.core.database.OrganisationEntity
import com.example.core.hardware.BarcodeScannerDialog
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.core.util.NexusFormatters
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.DateGroupHeader
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.InsetSectionHeader
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusTextField
import com.example.ui.components.RotaryCardStack
import com.example.ui.theme.EbkPrimaryDeepDark
import com.example.ui.theme.EbkPrimaryDeepLight
import com.example.ui.theme.EbkPrimaryLight
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.adaptiveHeroGradient
import com.example.ui.viewmodel.LoyaltyViewModel

private sealed interface LoyaltyLedgerTimelineRow {
    val key: String

    data class Header(
        val label: String,
        val netPoints: Int
    ) : LoyaltyLedgerTimelineRow {
        override val key: String = "loyalty_hdr_$label"
    }

    data class Entry(
        val item: LoyaltyLedgerEntity,
        val isFirst: Boolean,
        val isLast: Boolean
    ) : LoyaltyLedgerTimelineRow {
        override val key: String = item.id
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoyaltyHubScreen(
    vm: LoyaltyViewModel,
    org: OrganisationEntity,
    branch: BranchEntity?,
    actor: EmployeeEntity,
    onShowMessage: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }

    val config by vm.config.collectAsStateWithLifecycle()
    val customers by vm.customers.collectAsStateWithLifecycle()
    val cards by vm.cards.collectAsStateWithLifecycle()
    val ledger by vm.recentLedger.collectAsStateWithLifecycle()
    val summaries by vm.customerSummaries.collectAsStateWithLifecycle()
    val rewards by vm.rewards.collectAsStateWithLifecycle()
    val todaySummary by vm.todaySummary.collectAsStateWithLifecycle()

    val role = EmployeeRole.fromRaw(actor.role)
    val canAdjust = RbacPolicy.hasPermission(role, Permission.LOYALTY_ADJUST)
    val canManageRules = RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS)
    val branchId = branch?.id ?: "default_branch"

    var selectedTab by remember { mutableIntStateOf(0) }
    var cardViewMode by remember { mutableIntStateOf(0) } // 0 = Deck, 1 = List
    var cardDialogCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var adjustTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var showRewardEditor by remember { mutableStateOf(false) }

    val activeCardByCustomer = remember(cards) {
        cards.filter { it.status == "ACTIVE" }.associateBy { it.customerId }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (onBack != null) {
                TopAppBar(
                    title = { Text("QR Membership & Loyalty") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showScanner = true },
                            modifier = Modifier.testTag("loyalty_scan_qr_button")
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Verify member QR")
                        }
                    }
                )
            }

            val semantics = LocalNexusSemanticColors.current
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val heroGradient = adaptiveHeroGradient(MaterialTheme.colorScheme.primary, isDark)

            // Royal-cobalt gradient loyalty hero summary
            Surface(
                shape = RoundedCornerShape(NexusRadius.xl),
                color = Color.Transparent,
                shadowElevation = if (isDark) 2.dp else 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(heroGradient))
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(132.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                                    center = Offset(240f, -10f),
                                    radius = 230f
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "ACTIVE QR CARDS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.7.sp
                                    ),
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Text(
                                    text = "${activeCardByCustomer.size}",
                                    style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle).copy(
                                        fontSize = 31.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                            }
                            if (onBack == null) {
                                Surface(
                                    shape = RoundedCornerShape(NexusRadius.pill),
                                    color = Color.White.copy(alpha = 0.18f),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(NexusRadius.pill))
                                        .clickable(role = Role.Button) { showScanner = true }
                                        .testTag("loyalty_scan_qr_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.QrCodeScanner,
                                            contentDescription = "Verify member QR",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            "Scan QR",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(NexusRadius.pill),
                                    color = Color.White.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = "● ${customers.size} members",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(NexusRadius.pill),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "● +${todaySummary.issuedToday} pts issued today",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFFA7F3D0),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(NexusRadius.pill),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "● −${todaySummary.redeemedToday} pts redeemed",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFFFECDD3),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                com.example.ui.components.NexusGliderTabs(
                    items = listOf("Cards", "Ledger", "Rewards", "Rules").map { label ->
                        com.example.ui.components.NexusGliderTabItem(
                            label = label,
                            testTag = "loyalty_tab_${label.lowercase()}"
                        )
                    },
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )
            }

            when (selectedTab) {
                0 -> {
                    if (customers.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Add customers first to issue QR membership cards.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${customers.size} Member Cards",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                com.example.ui.components.NexusSegmentedControl(
                                    options = listOf(0 to "Deck", 1 to "List"),
                                    selectedOption = cardViewMode,
                                    onSelect = { cardViewMode = it },
                                    testTagPrefix = "loyalty_card_view",
                                    modifier = Modifier.width(156.dp)
                                )
                            }

                            if (cardViewMode == 0) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 92.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    RotaryCardStack(
                                        items = customers,
                                        key = { it.id }
                                    ) { cust, isFront ->
                                        val activeCard = activeCardByCustomer[cust.id]
                                        val sum = summaries[cust.id]
                                        val bal = sum?.balance ?: 0
                                        val tier = config?.let { LoyaltyTierCalculator.evaluate(sum?.lifetimeEarned ?: 0, it) }
                                        val tierEnum = tier?.tier ?: LoyaltyTier.BRONZE
                                        val cardGradient = when (tierEnum) {
                                            LoyaltyTier.PLATINUM -> listOf(Color(0xFF1F2937), Color(0xFF475569))
                                            LoyaltyTier.GOLD -> listOf(Color(0xFF92400E), Color(0xFFD97706))
                                            LoyaltyTier.SILVER -> listOf(Color(0xFF1E3A8A), Color(0xFF3B82F6))
                                            LoyaltyTier.BRONZE -> adaptiveHeroGradient(MaterialTheme.colorScheme.primary, isDark)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(NexusRadius.xl),
                                            color = Color.Transparent,
                                            shadowElevation = if (isFront) 8.dp else 3.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Brush.linearGradient(cardGradient))
                                                    .padding(18.dp)
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Surface(
                                                            shape = RoundedCornerShape(NexusRadius.pill),
                                                            color = Color.White.copy(alpha = 0.2f)
                                                        ) {
                                                            Text(
                                                                text = "● ${tierEnum.label.uppercase()} MEMBER",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = if (activeCard != null) "ACTIVE" else "PENDING",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                            color = Color.White.copy(alpha = 0.85f)
                                                        )
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        com.example.ui.components.NexusInitialAvatar(
                                                            name = cust.name,
                                                            photoPath = cust.photoPath,
                                                            size = 48.dp
                                                        )
                                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            Text(
                                                                text = cust.name,
                                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                                color = Color.White,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = activeCard?.cardNumber ?: "No QR card issued",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = Color.White.copy(alpha = 0.8f),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.Bottom
                                                    ) {
                                                        Column {
                                                            Text(
                                                                text = "POINTS BALANCE",
                                                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                                                                color = Color.White.copy(alpha = 0.72f)
                                                            )
                                                            Text(
                                                                text = "$bal pts",
                                                                style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                                                color = Color.White
                                                            )
                                                        }
                                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                            Surface(
                                                                shape = RoundedCornerShape(NexusRadius.pill),
                                                                color = Color.White.copy(alpha = 0.22f),
                                                                modifier = Modifier
                                                                    .defaultMinSize(minHeight = 48.dp)
                                                                    .clip(RoundedCornerShape(NexusRadius.pill))
                                                                    .clickable(enabled = isFront, role = Role.Button) { cardDialogCustomer = cust }
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                ) {
                                                                    Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                                    Text(
                                                                        if (activeCard == null) "Issue QR" else "View QR",
                                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                                        color = Color.White
                                                                    )
                                                                }
                                                            }
                                                            if (canAdjust) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(NexusRadius.pill),
                                                                    color = Color.Black.copy(alpha = 0.25f),
                                                                    modifier = Modifier
                                                                        .defaultMinSize(minHeight = 48.dp)
                                                                        .clip(RoundedCornerShape(NexusRadius.pill))
                                                                        .clickable(enabled = isFront, role = Role.Button) { adjustTarget = cust }
                                                                ) {
                                                                    Box(
                                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        Icon(Icons.Rounded.Tune, contentDescription = "Adjust points", tint = Color.White, modifier = Modifier.size(18.dp))
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Swipe card left or right to flip through member passes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 92.dp)
                                ) {
                            itemsIndexed(customers, key = { _, it -> it.id }) { idx, cust ->
                                val isFirst = idx == 0
                                val isLast = idx == customers.lastIndex
                                val shape = RoundedCornerShape(
                                    topStart = if (isFirst) NexusRadius.lg else 0.dp,
                                    topEnd = if (isFirst) NexusRadius.lg else 0.dp,
                                    bottomStart = if (isLast) NexusRadius.lg else 0.dp,
                                    bottomEnd = if (isLast) NexusRadius.lg else 0.dp
                                )
                                val activeCard = activeCardByCustomer[cust.id]
                                val sum = summaries[cust.id]
                                val bal = sum?.balance ?: 0
                                val tier = config?.let { LoyaltyTierCalculator.evaluate(sum?.lifetimeEarned ?: 0, it) }
                                val tierEnum = tier?.tier ?: LoyaltyTier.BRONZE
                                val (tierFg, tierBg) = when (tierEnum) {
                                    LoyaltyTier.PLATINUM -> semantics.neutral to semantics.neutralContainer
                                    LoyaltyTier.GOLD -> semantics.warning to semantics.warningContainer
                                    LoyaltyTier.SILVER -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
                                    LoyaltyTier.BRONZE -> MaterialTheme.colorScheme.onSurfaceVariant to semantics.tonalSurface
                                }
                                Surface(
                                    shape = shape,
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = if (isFirst || isLast) 1.dp else 0.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                com.example.ui.components.NexusInitialAvatar(
                                                    name = cust.name,
                                                    photoPath = cust.photoPath,
                                                    size = 42.dp
                                                )
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            cust.name,
                                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        Surface(
                                                            shape = RoundedCornerShape(NexusRadius.pill),
                                                            color = tierBg
                                                        ) {
                                                            Text(
                                                                text = "● ${tierEnum.label}",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                                color = tierFg,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = activeCard?.cardNumber ?: "No QR card issued",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        "$bal pts",
                                                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                                        color = if (bal > 0) semantics.income else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        if (activeCard != null) "Active" else "Pending",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Surface(
                                                    shape = RoundedCornerShape(NexusRadius.pill),
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    modifier = Modifier
                                                        .defaultMinSize(minHeight = 48.dp)
                                                        .clip(RoundedCornerShape(NexusRadius.pill))
                                                        .clickable(role = Role.Button) { cardDialogCustomer = cust }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.QrCode2,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            if (activeCard == null) "Issue QR" else "View QR",
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                                        )
                                                    }
                                                }
                                                if (canAdjust) {
                                                    Surface(
                                                        shape = RoundedCornerShape(NexusRadius.pill),
                                                        color = semantics.tonalSurface,
                                                        modifier = Modifier
                                                            .defaultMinSize(minHeight = 48.dp)
                                                            .clip(RoundedCornerShape(NexusRadius.pill))
                                                            .clickable(role = Role.Button) { adjustTarget = cust }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Rounded.Tune,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.onSurface,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Text(
                                                                "Adjust",
                                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (!isLast) {
                                            InsetRowDivider(startIndent = 66.dp, endIndent = 14.dp)
                                        }
                                    }
                                }
                            }
                        }
                            }
                        }
                    }
                }

                1 -> {
                    val timelineRows = remember(ledger) {
                        val sorted = ledger.sortedByDescending { it.createdAtMs }
                        val grouped = linkedMapOf<String, MutableList<LoyaltyLedgerEntity>>()
                        sorted.forEach { entry ->
                            val hdr = formatLedgerDateHeader(entry.createdAtMs)
                            grouped.getOrPut(hdr) { mutableListOf() }.add(entry)
                        }
                        buildList {
                            grouped.forEach { (hdr, dayEntries) ->
                                add(LoyaltyLedgerTimelineRow.Header(hdr, dayEntries.sumOf { it.pointsDelta }))
                                dayEntries.forEachIndexed { i, entry ->
                                    add(
                                        LoyaltyLedgerTimelineRow.Entry(
                                            item = entry,
                                            isFirst = i == 0,
                                            isLast = i == dayEntries.lastIndex
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (timelineRows.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No loyalty transactions recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 92.dp)
                        ) {
                            items(timelineRows, key = { it.key }) { row ->
                                when (row) {
                                    is LoyaltyLedgerTimelineRow.Header -> {
                                        val netText = when {
                                            row.netPoints > 0 -> "+${row.netPoints} pts"
                                            row.netPoints < 0 -> "−${-row.netPoints} pts"
                                            else -> "0 pts"
                                        }
                                        DateGroupHeader(
                                            dateLabel = row.label,
                                            summaryText = netText,
                                            summaryKind = when {
                                                row.netPoints > 0 -> MoneyKind.INCOME
                                                row.netPoints < 0 -> MoneyKind.EXPENSE
                                                else -> MoneyKind.DEFAULT
                                            },
                                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                        )
                                    }
                                    is LoyaltyLedgerTimelineRow.Entry -> {
                                        val e = row.item
                                        val isPositive = e.pointsDelta >= 0
                                        val shape = RoundedCornerShape(
                                            topStart = if (row.isFirst) NexusRadius.lg else 0.dp,
                                            topEnd = if (row.isFirst) NexusRadius.lg else 0.dp,
                                            bottomStart = if (row.isLast) NexusRadius.lg else 0.dp,
                                            bottomEnd = if (row.isLast) NexusRadius.lg else 0.dp
                                        )
                                        Surface(
                                            shape = shape,
                                            color = MaterialTheme.colorScheme.surface,
                                            shadowElevation = if (row.isFirst || row.isLast) 1.dp else 0.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    CategoryIconBadge(
                                                        icon = if (isPositive) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                                        tint = if (isPositive) semantics.income else semantics.expense,
                                                        containerColor = if (isPositive) semantics.incomeContainer else semantics.expenseContainer,
                                                        size = 38.dp,
                                                        iconSize = 18.dp
                                                    )
                                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(
                                                            "${e.customerName} · ${e.entryType.replace("_", " ")}",
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (e.note.isNotBlank()) {
                                                            Text(
                                                                e.note,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        Text(
                                                            "${e.employeeName} · ${NexusFormatters.formatDateTimeShort(e.createdAtMs)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Text(
                                                        text = "${if (e.pointsDelta > 0) "+" else if (e.pointsDelta < 0) "−" else ""}${kotlin.math.abs(e.pointsDelta)} pts",
                                                        style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                                        color = if (isPositive) semantics.income else semantics.expense
                                                    )
                                                }
                                                if (!row.isLast) {
                                                    InsetRowDivider(startIndent = 64.dp, endIndent = 14.dp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (rewards.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No rewards configured yet. Tap + to create one.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 92.dp)
                        ) {
                            itemsIndexed(rewards, key = { _, it -> it.id }) { idx, rw ->
                                val isFirst = idx == 0
                                val isLast = idx == rewards.lastIndex
                                val shape = RoundedCornerShape(
                                    topStart = if (isFirst) NexusRadius.lg else 0.dp,
                                    topEnd = if (isFirst) NexusRadius.lg else 0.dp,
                                    bottomStart = if (isLast) NexusRadius.lg else 0.dp,
                                    bottomEnd = if (isLast) NexusRadius.lg else 0.dp
                                )
                                Surface(
                                    shape = shape,
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = if (isFirst || isLast) 1.dp else 0.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CategoryIconBadge(
                                                icon = Icons.Rounded.CardGiftcard,
                                                tint = if (rw.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                containerColor = if (rw.active) MaterialTheme.colorScheme.primaryContainer else semantics.tonalSurface,
                                                size = 40.dp,
                                                iconSize = 20.dp
                                            )
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    rw.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${rw.pointsCost} pts · ${rw.rewardType.replace("_", " ")} (${rw.rewardValue})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (canAdjust) {
                                                Switch(checked = rw.active, onCheckedChange = { vm.toggleReward(rw.id, it) })
                                            } else {
                                                Surface(
                                                    shape = RoundedCornerShape(NexusRadius.pill),
                                                    color = if (rw.active) semantics.incomeContainer else semantics.tonalSurface
                                                ) {
                                                    Text(
                                                        text = if (rw.active) "● Active" else "● Paused",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = if (rw.active) semantics.income else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (!isLast) {
                                            InsetRowDivider(startIndent = 66.dp, endIndent = 14.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    val cfg = config
                    if (!canManageRules) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            AccessRestrictedCard(description = "Only the Store Owner can modify loyalty earning and tier rules.")
                        }
                    } else if (cfg != null) {
                        LoyaltyRulesEditor(
                            config = cfg,
                            onSave = { updated ->
                                vm.saveConfig(branchId, actor, updated) { res ->
                                    res.onSuccess { onShowMessage("Loyalty rules saved") }
                                        .onFailure { onShowMessage(it.message ?: "Save failed") }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (selectedTab == 2 && canAdjust) {
            FloatingActionButton(
                onClick = { showRewardEditor = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("loyalty_add_reward_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add reward")
            }
        }
    }

    cardDialogCustomer?.let { cust ->
        val cfg = config
        val sum = summaries[cust.id]
        val bal = sum?.balance ?: 0
        val tierInfo = if (cfg != null) LoyaltyTierCalculator.evaluate(sum?.lifetimeEarned ?: 0, cfg)
        else com.example.core.data.TierInfo(com.example.core.data.LoyaltyTier.BRONZE, 1.0, null, 0)
        LoyaltyQrCardDialog(
            org = org,
            customer = cust,
            activeCard = activeCardByCustomer[cust.id],
            pointsBalance = bal,
            tierInfo = tierInfo,
            canManageCards = canAdjust,
            onIssueOrReissue = { reason ->
                vm.issueOrReissueCard(branchId, actor, cust, reason) { res ->
                    res.onSuccess { onShowMessage("Issued ${it.cardNumber}") }
                        .onFailure { onShowMessage(it.message ?: "Issue failed") }
                }
            },
            onRevoke = { cardId, reason ->
                vm.revokeCard(branchId, actor, cardId, reason) { res ->
                    res.onSuccess { onShowMessage("Card revoked") }
                        .onFailure { onShowMessage(it.message ?: "Revoke failed") }
                }
            },
            onShowMessage = onShowMessage,
            onDismiss = { cardDialogCustomer = null }
        )
    }

    adjustTarget?.let { cust ->
        LoyaltyAdjustPointsDialog(
            customer = cust,
            currentBalance = summaries[cust.id]?.balance ?: 0,
            onConfirm = { delta, reason ->
                vm.adjustPoints(branchId, actor, cust, delta, reason) { res ->
                    res.onSuccess {
                        adjustTarget = null
                        onShowMessage("Updated balance: $it pts")
                    }.onFailure { onShowMessage(it.message ?: "Adjust failed") }
                }
            },
            onDismiss = { adjustTarget = null }
        )
    }

    if (showRewardEditor) {
        RewardEditorDialog(
            onSave = { title, desc, cost, type, value ->
                vm.saveReward(branchId, actor, title, desc, cost, type, value) { res ->
                    res.onSuccess {
                        showRewardEditor = false
                        onShowMessage("Saved reward '$title'")
                    }.onFailure { onShowMessage(it.message ?: "Failed to save reward") }
                }
            },
            onDismiss = { showRewardEditor = false }
        )
    }

    if (showScanner) {
        BarcodeScannerDialog(
            title = "Verify Member QR",
            onResult = { raw ->
                showScanner = false
                vm.verifyScannedQr(raw) { res ->
                    when (res) {
                        is QrVerificationResult.Valid -> {
                            cardDialogCustomer = res.customer
                            onShowMessage("Valid: ${res.customer.name} · ${res.tierInfo.tier.label} (${res.pointsBalance} pts)")
                        }
                        is QrVerificationResult.Invalid -> {
                            onShowMessage("Invalid QR: ${res.reason}")
                        }
                    }
                }
            },
            onDismiss = { showScanner = false }
        )
    }
}

@Composable
private fun LoyaltyRulesEditor(
    config: LoyaltyConfigEntity,
    onSave: (LoyaltyConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var enabled by remember(config) { mutableStateOf(config.enabled) }
    var spendUnit by remember(config) { mutableStateOf(config.spendUnitAmount.toString()) }
    var ptsPerUnit by remember(config) { mutableStateOf(config.pointsPerUnit.toString()) }
    var redeemVal by remember(config) { mutableStateOf(config.redeemValuePerPoint.toString()) }
    var minRedeem by remember(config) { mutableStateOf(config.minRedeemPoints.toString()) }
    var maxPct by remember(config) { mutableStateOf(config.maxRedeemPercentOfBill.toString()) }
    var expiryDays by remember(config) { mutableStateOf(config.pointExpiryDays.toString()) }
    var silverMin by remember(config) { mutableStateOf(config.silverMinPoints.toString()) }
    var goldMin by remember(config) { mutableStateOf(config.goldMinPoints.toString()) }
    var platMin by remember(config) { mutableStateOf(config.platinumMinPoints.toString()) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        InsetSectionHeader(title = "Program Settings")
        InsetSectionCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Enable Loyalty Program",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        "Award points on bills and allow QR membership cards",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }
            InsetRowDivider(startIndent = 14.dp, endIndent = 14.dp)
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    NexusTextField(value = spendUnit, onValueChange = { spendUnit = it }, label = "Spend Unit", infoText = "Bill amount required to earn one batch of loyalty points.", infoExample = "100", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    NexusTextField(value = ptsPerUnit, onValueChange = { ptsPerUnit = it }, label = "Pts / Unit", infoText = "Points awarded for each Spend Unit completed on an invoice.", infoExample = "1", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    NexusTextField(value = redeemVal, onValueChange = { redeemVal = it }, label = "Value / Pt", infoText = "Currency discount value given for each redeemed loyalty point.", infoExample = "1.00", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    NexusTextField(value = minRedeem, onValueChange = { minRedeem = it }, label = "Min Redeem", infoText = "Minimum points a customer must collect before redeeming at checkout.", infoExample = "50", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    NexusTextField(value = maxPct, onValueChange = { maxPct = it }, label = "Max % Bill", infoText = "Maximum percentage of a single invoice that can be paid with points.", infoExample = "25", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    NexusTextField(value = expiryDays, onValueChange = { expiryDays = it }, label = "Expiry Days", infoText = "Days before unused loyalty points automatically expire (e.g., 365).", infoExample = "365", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
            }
        }

        InsetSectionHeader(title = "Tier Lifetime Point Thresholds")
        InsetSectionCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NexusTextField(value = silverMin, onValueChange = { silverMin = it }, label = "Silver Tier Min Pts", infoText = "Lifetime points needed to unlock Silver tier benefits.", infoExample = "500", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                NexusTextField(value = goldMin, onValueChange = { goldMin = it }, label = "Gold Tier Min Pts", infoText = "Lifetime points needed to unlock Gold tier benefits.", infoExample = "1500", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                NexusTextField(value = platMin, onValueChange = { platMin = it }, label = "Platinum Tier Min Pts", infoText = "Lifetime points needed to unlock Platinum tier benefits.", infoExample = "5000", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            }
        }

        Button(
            onClick = {
                onSave(
                    config.copy(
                        enabled = enabled,
                        spendUnitAmount = spendUnit.toDoubleOrNull() ?: config.spendUnitAmount,
                        pointsPerUnit = ptsPerUnit.toIntOrNull() ?: config.pointsPerUnit,
                        redeemValuePerPoint = redeemVal.toDoubleOrNull() ?: config.redeemValuePerPoint,
                        minRedeemPoints = minRedeem.toIntOrNull() ?: config.minRedeemPoints,
                        maxRedeemPercentOfBill = maxPct.toDoubleOrNull() ?: config.maxRedeemPercentOfBill,
                        pointExpiryDays = expiryDays.toIntOrNull() ?: config.pointExpiryDays,
                        silverMinPoints = silverMin.toIntOrNull() ?: config.silverMinPoints,
                        goldMinPoints = goldMin.toIntOrNull() ?: config.goldMinPoints,
                        platinumMinPoints = platMin.toIntOrNull() ?: config.platinumMinPoints
                    )
                )
            },
            shape = RoundedCornerShape(NexusRadius.md),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Save Loyalty Rules", fontWeight = FontWeight.SemiBold)
        }
    }
}
