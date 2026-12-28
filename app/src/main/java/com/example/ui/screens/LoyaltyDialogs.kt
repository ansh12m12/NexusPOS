package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.example.ui.components.NexusTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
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

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Membership QR Card", style = MaterialTheme.typography.titleLarge)

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(org.businessName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(customer.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                                Text(
                                    text = "${tierInfo.tier.label} · ${tierInfo.multiplier}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface) {
                                Text(
                                    text = "$pointsBalance pts",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (activeCard != null && qrBitmap != null) {
                            Spacer(Modifier.size(6.dp))
                            Surface(shape = RoundedCornerShape(12.dp), color = Color.White) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Loyalty QR card ${activeCard.cardNumber}",
                                    modifier = Modifier.size(200.dp).padding(10.dp)
                                )
                            }
                            Text(activeCard.cardNumber, style = MaterialTheme.typography.labelMedium)
                            Text("Signed opaque token · zero personal data in QR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(
                                text = "No active QR card issued for this customer yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 18.dp)
                            )
                        }
                    }
                }

                if (activeCard != null) {
                    OutlinedButton(
                        onClick = { savePngLauncher.launch("${activeCard.cardNumber}.png") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save Printable Card PNG")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onIssueOrReissue(if (activeCard == null) "First issue" else "Reissued") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (activeCard == null) "Issue Card" else "Reissue")
                    }
                    if (activeCard != null && canManageCards) {
                        OutlinedButton(
                            onClick = { showRevokePrompt = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(6.dp))
                            Text("Revoke", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    }

    if (showRevokePrompt && activeCard != null) {
        AlertDialog(
            onDismissRequest = { showRevokePrompt = false },
            title = { Text("Revoke ${activeCard.cardNumber}?") },
            text = {
                NexusTextField(
                    value = revokeReason,
                    onValueChange = { revokeReason = it },
                    label = "Reason",
                    infoTitle = "Revoke Card Reason",
                    infoText = "Mandatory reason logged permanently before invalidating this member's QR token.",
                    infoExample = "Lost card",
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { TextButton(onClick = { showRevokePrompt = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        onRevoke(activeCard.id, revokeReason)
                        showRevokePrompt = false
                    },
                    enabled = revokeReason.trim().length >= 3
                ) { Text("Revoke") }
            }
        )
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Points · ${customer.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Current balance: $currentBalance pts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = addMode, onClick = { addMode = true }, label = { Text("+ Add Bonus") })
                    FilterChip(selected = !addMode, onClick = { addMode = false }, label = { Text("- Deduct") })
                }
                NexusTextField(
                    value = ptsText,
                    onValueChange = { ptsText = it.filter { ch -> ch.isDigit() } },
                    label = "Points",
                    infoText = "Number of loyalty points to credit or deduct from this customer's immutable points ledger.",
                    infoExample = "50",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Reason (required for audit log)",
                    infoTitle = "Adjustment Reason",
                    infoText = "Recorded permanently with your staff name and timestamp.",
                    infoExample = "Birthday bonus points",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = { onConfirm(if (addMode) amount else -amount, reason) },
                enabled = amount > 0 && reason.trim().length >= 3
            ) { Text("Apply") }
        }
    )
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Loyalty Reward") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusTextField(value = title, onValueChange = { title = it }, label = "Reward Title", infoText = "Customer-facing reward name displayed on loyalty cards and checkout.", infoExample = "₹50 Off Voucher", modifier = Modifier.fillMaxWidth())
                NexusTextField(value = desc, onValueChange = { desc = it }, label = "Description", infoText = "Short terms or eligibility note for redeeming this reward.", infoExample = "Valid on bills above ₹500", modifier = Modifier.fillMaxWidth())
                NexusTextField(
                    value = costText,
                    onValueChange = { costText = it.filter { ch -> ch.isDigit() } },
                    label = "Points Cost",
                    infoText = "Points deducted from the member balance when claiming this reward.",
                    infoExample = "100",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("DISCOUNT_FIXED" to "Fixed Disc", "DISCOUNT_PERCENT" to "% Disc", "FREE_ITEM" to "Free Item").forEach { (id, label) ->
                        FilterChip(selected = type == id, onClick = { type = id }, label = { Text(label) })
                    }
                }
                NexusTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = "Value",
                    infoText = "Flat currency discount or percentage off matching the reward type selected above.",
                    infoExample = if (type == "DISCOUNT_PERCENT") "10" else "50",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, desc, costText.toIntOrNull() ?: 0, type, valueText.toDoubleOrNull() ?: 0.0)
                },
                enabled = title.trim().length >= 2 && (costText.toIntOrNull() ?: 0) > 0
            ) { Text("Save Reward") }
        }
    )
}
