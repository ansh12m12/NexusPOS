package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.data.TierInfo
import com.example.core.database.CustomerEntity
import com.example.core.database.LoyaltyCardEntity
import com.example.core.database.OrganisationEntity
import com.example.core.domain.ValidationGuards
import com.example.core.security.LoyaltyQrEngine
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.NexusFormDialog
import com.example.ui.components.NexusTextField
import com.example.ui.theme.EbkPrimaryDeepDark
import com.example.ui.theme.EbkPrimaryDeepLight
import com.example.ui.theme.EbkPrimaryLight
import com.example.ui.theme.adaptiveHeroGradient
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LoyaltyQrCardDialog(
    org: OrganisationEntity,
    customer: CustomerEntity,
    activeCard: LoyaltyCardEntity?,
    pointsBalance: Int,
    tierInfo: TierInfo,
    canManageCards: Boolean,
    onIssueOrReissue: (String) -> Unit,
    onRevoke: (String, String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showRevokePrompt by remember { mutableStateOf(false) }
    var revokeReason by remember { mutableStateOf("") }

    val qrBitmap = remember(activeCard?.qrPayload) {
        activeCard?.qrPayload?.let { LoyaltyQrEngine.generateQrBitmap(it, 480) }
    }

    val savePngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val card = activeCard
        if (uri != null && card != null) {
            scope.launch {
                ValidationGuards.runGuarded {
                    val png = withContext(Dispatchers.Default) {
                        LoyaltyQrEngine.renderPrintableCardPng(
                            businessName = org.businessName,
                            customerName = customer.name,
                            cardNumber = card.cardNumber,
                            tierLabel = tierInfo.tier.label,
                            qrPayload = card.qrPayload
                        )
                    }
                    try {
                        withContext(Dispatchers.IO) {
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                check(png.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compression failed." }
                            } ?: error("Cannot write PNG")
                        }
                    } finally {
                        if (!png.isRecycled) png.recycle()
                    }
                }.onSuccess {
                    onShowMessage("Saved printable QR card ${card.cardNumber}")
                }.onFailure {
                    onShowMessage("Could not save card: ${it.message}")
                }
            }
        }
    }

    val semantics = LocalNexusSemanticColors.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val heroGradient = adaptiveHeroGradient(MaterialTheme.colorScheme.primary, isDark)
    val heroAccentInk = heroGradient.first()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(NexusRadius.xl),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (isDark) 2.dp else 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Membership QR Card",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )

                Surface(
                    shape = RoundedCornerShape(NexusRadius.lg),
                    color = Color.Transparent,
                    shadowElevation = if (isDark) 2.dp else 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(heroGradient))
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(136.dp)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                                        center = Offset(260f, -10f),
                                        radius = 250f
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                org.businessName.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                customer.name,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(NexusRadius.pill),
                                    color = Color.White.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "● ${tierInfo.tier.label} · ${tierInfo.multiplier}x",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(NexusRadius.pill),
                                    color = Color.White
                                ) {
                                    Text(
                                        text = "$pointsBalance pts",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                        color = heroAccentInk,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (activeCard != null && qrBitmap != null) {
                                Spacer(Modifier.size(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(NexusRadius.md),
                                    color = Color.White,
                                    shadowElevation = 3.dp
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "Loyalty QR card ${activeCard.cardNumber}",
                                        modifier = Modifier.size(196.dp).padding(10.dp)
                                    )
                                }
                                Text(
                                    activeCard.cardNumber,
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                                Text(
                                    "Signed opaque token · zero personal data in QR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            } else {
                                Text(
                                    text = "No active QR card issued for this customer yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.86f),
                                    modifier = Modifier.padding(vertical = 18.dp)
                                )
                            }
                        }
                    }
                }

                if (activeCard != null) {
                    Surface(
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = semantics.tonalSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(NexusRadius.md))
                            .clickable(role = Role.Button) {
                                savePngLauncher.launch("${activeCard.cardNumber}.png")
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Save Printable Card PNG",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onIssueOrReissue(if (activeCard == null) "First issue" else "Reissued") },
                        shape = RoundedCornerShape(NexusRadius.md),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (activeCard == null) "Issue Card" else "Reissue")
                    }
                    if (activeCard != null && canManageCards) {
                        Surface(
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = semantics.expenseContainer,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(NexusRadius.md))
                                .clickable(role = Role.Button) { showRevokePrompt = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Block, contentDescription = null, tint = semantics.expense, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Revoke",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = semantics.expense
                                )
                            }
                        }
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Close") }
            }
        }
    }

    if (showRevokePrompt && activeCard != null) {
        NexusFormDialog(
            title = "Revoke Card?",
            subtitle = activeCard.cardNumber,
            icon = Icons.Rounded.Block,
            iconContainerColor = MaterialTheme.colorScheme.errorContainer,
            iconContentColor = MaterialTheme.colorScheme.error,
            confirmLabel = "Revoke",
            destructive = true,
            confirmEnabled = revokeReason.trim().length >= 3,
            onConfirm = {
                onRevoke(activeCard.id, revokeReason)
                showRevokePrompt = false
            },
            onDismiss = { showRevokePrompt = false }
        ) {
            NexusTextField(
                value = revokeReason,
                onValueChange = { revokeReason = it },
                label = "Reason *",
                infoTitle = "Revoke Card Reason",
                infoText = "Mandatory reason logged permanently before invalidating this QR token.",
                infoExample = "Lost card",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun LoyaltyAdjustPointsDialog(
    customer: CustomerEntity,
    currentBalance: Int,
    onConfirm: (Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    var addMode by remember { mutableStateOf(true) }
    var ptsText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val amount = ptsText.toIntOrNull() ?: 0

    NexusFormDialog(
        title = "Adjust Points",
        subtitle = "${customer.name} · $currentBalance pts balance",
        icon = Icons.Rounded.CardGiftcard,
        confirmLabel = "Apply",
        confirmEnabled = amount > 0 && reason.trim().length >= 3,
        onConfirm = { onConfirm(if (addMode) amount else -amount, reason) },
        onDismiss = onDismiss
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CapsuleFilterChip(label = "+ Add Bonus", selected = addMode, onClick = { addMode = true })
            CapsuleFilterChip(label = "− Deduct", selected = !addMode, onClick = { addMode = false })
        }
        NexusTextField(
            value = ptsText,
            onValueChange = { ptsText = it.filter { ch -> ch.isDigit() } },
            label = "Points *",
            infoText = "Number of loyalty points to credit or deduct from this customer's ledger.",
            infoExample = "50",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        NexusTextField(
            value = reason,
            onValueChange = { reason = it },
            label = "Reason *",
            placeholder = "Saved in audit log",
            infoTitle = "Adjustment Reason",
            infoText = "Recorded permanently with your staff name and timestamp.",
            infoExample = "Birthday bonus points",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun RewardEditorDialog(
    onSave: (title: String, desc: String, cost: Int, type: String, value: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("100") }
    var type by remember { mutableStateOf("DISCOUNT_FIXED") }
    var valueText by remember { mutableStateOf("50") }

    NexusFormDialog(
        title = "New Reward",
        subtitle = "Set points cost and discount value",
        icon = Icons.Rounded.CardGiftcard,
        confirmLabel = "Save Reward",
        confirmEnabled = title.trim().length >= 2 && (costText.toIntOrNull() ?: 0) > 0,
        onConfirm = {
            onSave(title, desc, costText.toIntOrNull() ?: 0, type, valueText.toDoubleOrNull() ?: 0.0)
        },
        onDismiss = onDismiss
    ) {
        NexusTextField(
            value = title,
            onValueChange = { title = it },
            label = "Reward Title *",
            infoText = "Customer-facing reward name displayed on loyalty cards and checkout.",
            infoExample = "₹50 Off Voucher",
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("DISCOUNT_FIXED" to "Fixed Disc", "DISCOUNT_PERCENT" to "% Disc", "FREE_ITEM" to "Free Item").forEach { (id, label) ->
                CapsuleFilterChip(label = label, selected = type == id, onClick = { type = id })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            NexusTextField(
                value = costText,
                onValueChange = { costText = it.filter { ch -> ch.isDigit() } },
                label = "Points *",
                infoText = "Points deducted when claiming this reward.",
                infoExample = "100",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            NexusTextField(
                value = valueText,
                onValueChange = { valueText = it },
                label = if (type == "DISCOUNT_PERCENT") "Percent (%)" else "Value",
                infoText = "Flat currency discount or percentage off matching the reward type.",
                infoExample = if (type == "DISCOUNT_PERCENT") "10" else "50",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }
        NexusTextField(
            value = desc,
            onValueChange = { desc = it },
            label = "Terms / Note",
            placeholder = "Optional",
            infoText = "Optional short terms or eligibility note.",
            infoExample = "Valid on bills above ₹500",
            modifier = Modifier.fillMaxWidth()
        )
    }
}
