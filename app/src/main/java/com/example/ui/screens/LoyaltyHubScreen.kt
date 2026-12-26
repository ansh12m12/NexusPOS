package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material3.OutlinedButton
import com.example.ui.components.NexusTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.LoyaltyTierCalculator
import com.example.core.data.QrVerificationResult
import com.example.core.database.BranchEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.database.OrganisationEntity
import com.example.core.hardware.BarcodeScannerDialog
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.LoyaltyViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

            // Summary strip
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Active QR Cards", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("${activeCardByCustomer.size}", style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Issued Today", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("+${todaySummary.issuedToday} pts", style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Redeemed Today", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("-${todaySummary.redeemedToday} pts", style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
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
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(customers, key = { it.id }) { cust ->
                                val activeCard = activeCardByCustomer[cust.id]
                                val sum = summaries[cust.id]
                                val bal = sum?.balance ?: 0
                                val tier = config?.let { LoyaltyTierCalculator.evaluate(sum?.lifetimeEarned ?: 0, it) }
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            com.example.ui.components.NexusInitialAvatar(
                                                name = cust.name,
                                                photoPath = cust.photoPath,
                                                size = 40.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(cust.name, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = activeCard?.cardNumber ?: "No QR card issued",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text("$bal pts", style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                                Text(tier?.tier?.label ?: "Bronze", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { cardDialogCustomer = cust }) {
                                                Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (activeCard == null) "Issue QR" else "View QR")
                                            }
                                            if (canAdjust) {
                                                OutlinedButton(onClick = { adjustTarget = cust }) {
                                                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Adjust")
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
                    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
                    if (ledger.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No loyalty transactions recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(ledger, key = { it.id }) { e ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${e.customerName} · ${e.entryType.replace("_", " ")}", style = MaterialTheme.typography.labelLarge)
                                            Text(e.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("${e.employeeName} · ${fmt.format(Date(e.createdAtMs))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(
                                            text = "${if (e.pointsDelta > 0) "+" else ""}${e.pointsDelta} pts",
                                            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                            color = if (e.pointsDelta >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Bold
                                        )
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
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(rewards, key = { it.id }) { rw ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rw.title, style = MaterialTheme.typography.titleSmall)
                                            Text("${rw.pointsCost} pts · ${rw.rewardType.replace("_", " ")} (${rw.rewardValue})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (canAdjust) {
                                            Switch(checked = rw.active, onCheckedChange = { vm.toggleReward(rw.id, it) })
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Enable Loyalty Program", style = MaterialTheme.typography.titleMedium)
            Switch(checked = enabled, onCheckedChange = { enabled = it })
        }
        NexusTextField(value = spendUnit, onValueChange = { spendUnit = it }, label = "Spend Unit", infoText = "Bill amount required to earn one batch of loyalty points.", infoExample = "100", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        NexusTextField(value = ptsPerUnit, onValueChange = { ptsPerUnit = it }, label = "Pts / Unit", infoText = "Points awarded for each Spend Unit completed on an invoice.", infoExample = "1", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        NexusTextField(value = redeemVal, onValueChange = { redeemVal = it }, label = "Value / Pt", infoText = "Currency discount value given for each redeemed loyalty point.", infoExample = "1.00", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        NexusTextField(value = minRedeem, onValueChange = { minRedeem = it }, label = "Min Redeem", infoText = "Minimum points a customer must collect before redeeming at checkout.", infoExample = "50", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        NexusTextField(value = maxPct, onValueChange = { maxPct = it }, label = "Max % Bill", infoText = "Maximum percentage of a single invoice that can be paid with points.", infoExample = "25", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        NexusTextField(value = expiryDays, onValueChange = { expiryDays = it }, label = "Expiry Days", infoText = "Days before unused loyalty points automatically expire (e.g., 365).", infoExample = "365", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        Text("Tier Lifetime Point Thresholds", style = MaterialTheme.typography.titleSmall)
        NexusTextField(value = silverMin, onValueChange = { silverMin = it }, label = "Silver Tier Min Pts", infoText = "Lifetime points needed to unlock Silver tier benefits.", infoExample = "500", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        NexusTextField(value = goldMin, onValueChange = { goldMin = it }, label = "Gold Tier Min Pts", infoText = "Lifetime points needed to unlock Gold tier benefits.", infoExample = "1500", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        NexusTextField(value = platMin, onValueChange = { platMin = it }, label = "Platinum Tier Min Pts", infoText = "Lifetime points needed to unlock Platinum tier benefits.", infoExample = "5000", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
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
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Save Loyalty Rules")
        }
    }
}
