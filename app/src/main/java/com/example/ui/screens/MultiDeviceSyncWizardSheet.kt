package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.cloud.MultiDeviceSyncEngine
import com.example.core.cloud.ShopCodeGenerator
import com.example.core.cloud.ShopCodeInfo
import com.example.core.database.OrganisationEntity
import androidx.compose.foundation.layout.heightIn
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.CookbookBouncingDotsLoader
import com.example.ui.components.CookbookStepProgressBar
import com.example.ui.components.FormInfoPill
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.launch

private enum class SyncWizardMode { HOST, JOIN }

@Composable
fun MultiDeviceSyncWizardSheet(
    engine: MultiDeviceSyncEngine,
    org: OrganisationEntity,
    userUid: String?,
    userEmail: String,
    userDisplayName: String,
    isLocalOnly: Boolean,
    onRequestGoogleSignIn: () -> Unit,
    onJoinedOrg: (OrganisationEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val syncStatus by engine.status.collectAsStateWithLifecycle()

    val isSignedIn = !isLocalOnly && !userUid.isNullOrBlank()
    val isOwner = isSignedIn && org.ownerUid == userUid

    var step by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf(if (isOwner || !isSignedIn) SyncWizardMode.HOST else SyncWizardMode.JOIN) }
    var selectedRole by remember { mutableStateOf("CASHIER") }
    var codeInput by remember { mutableStateOf("") }
    var previewedCode by remember { mutableStateOf<ShopCodeInfo?>(null) }
    var stepBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var localCounts by remember { mutableStateOf(Triple(0, 0, 0)) }
    var syncEnabledChoice by remember { mutableStateOf(syncStatus.enabled || true) }
    var syncProgressLabel by remember { mutableStateOf("Preparing sync...") }
    var initialSyncDone by remember { mutableStateOf(false) }
    var initialSyncFailed by remember { mutableStateOf(false) }
    var activeOrgForSync by remember { mutableStateOf(org) }

    LaunchedEffect(activeOrgForSync.id) {
        localCounts = engine.countLocalRecords(activeOrgForSync.id)
    }

    LaunchedEffect(step) {
        if (step == 3 && !initialSyncDone && !stepBusy && isSignedIn && syncEnabledChoice) {
            stepBusy = true
            initialSyncFailed = false
            errorMessage = ""
            syncProgressLabel = "Connecting to cloud..."
            val enableRes = runCatching { engine.enableAndSaveWizard(activeOrgForSync.id, true) }
            if (enableRes.isFailure) {
                stepBusy = false
                initialSyncFailed = true
                errorMessage = enableRes.exceptionOrNull()?.message ?: "Unable to enable cloud sync."
                return@LaunchedEffect
            }
            engine.runFullSync(activeOrgForSync.id) { label ->
                syncProgressLabel = label
            }.onSuccess {
                initialSyncDone = true
                syncProgressLabel = "All devices are up to date"
            }.onFailure { err ->
                initialSyncFailed = true
                errorMessage = err.message ?: "Initial sync failed. Changes remain safely queued."
            }
            stepBusy = false
        }
    }

    val handleBack: () -> Unit = {
        if (step > 0 && !stepBusy) {
            errorMessage = ""
            step--
        } else if (!stepBusy) {
            onDismiss()
        }
    }

    val stepTitle = when (step) {
        0 -> "Multi-Device Cloud Sync"
        1 -> if (mode == SyncWizardMode.HOST) "Create Staff Shop Code" else "Join Shop with Code"
        2 -> "Sync & Conflict Rules"
        else -> "Initial Cloud Sync"
    }
    val stepSubtitle = "Step ${step + 1} of 4 · Optional — offline mode always works"

    FullPageFormScaffold(
        title = stepTitle,
        subtitle = stepSubtitle,
        onBackClick = handleBack,
        topBarTestTag = "sync_wizard_back_button",
        bottomBar = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step in 0..2) {
                    Surface(
                        onClick = { if (step == 0) onDismiss() else handleBack() },
                        enabled = !stepBusy,
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sync_wizard_secondary_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (step == 0) "Not Now" else "Back",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (!stepBusy) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                when (step) {
                    0 -> Button(
                        onClick = {
                            errorMessage = ""
                            step = 1
                        },
                        enabled = isSignedIn,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sync_wizard_next_button")
                    ) {
                        Text("Continue")
                    }
                    1 -> Button(
                        onClick = {
                            errorMessage = ""
                            step = 2
                        },
                        enabled = !stepBusy && (mode == SyncWizardMode.HOST || previewedCode != null),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sync_wizard_step1_next_button")
                    ) {
                        Text(if (mode == SyncWizardMode.HOST) "Next" else "Continue")
                    }
                    2 -> Button(
                        onClick = {
                            errorMessage = ""
                            if (!syncEnabledChoice) {
                                scope.launch {
                                    stepBusy = true
                                    engine.enableAndSaveWizard(activeOrgForSync.id, false)
                                    stepBusy = false
                                    onShowMessage("Cloud sync paused. Offline mode remains active.")
                                    onDismiss()
                                }
                            } else {
                                initialSyncDone = false
                                initialSyncFailed = false
                                step = 3
                            }
                        },
                        enabled = !stepBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sync_wizard_start_sync_button")
                    ) {
                        Text(if (syncEnabledChoice) "Start Sync" else "Save Paused")
                    }
                    else -> Button(
                        onClick = onDismiss,
                        enabled = !stepBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sync_wizard_done_button")
                    ) {
                        Text(if (initialSyncFailed) "Close" else "Done")
                    }
                }
            }
        }
    ) {
        // Animated segmented step progress strip
        CookbookStepProgressBar(
            steps = listOf("Account", "Code", "Policy", "Sync"),
            currentStep = step
        )

        if (errorMessage.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sync_wizard_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        when (step) {
            0 -> {
                FormSectionCard(
                    icon = Icons.Rounded.AccountCircle,
                    title = if (isSignedIn) "Google Account Connected" else "Sign In to Enable Sync",
                    subtitle = if (isSignedIn) userEmail.ifBlank { "Authenticated session ready" } else "Offline-first storage works without an account."
                ) {
                    if (isSignedIn) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Ready for real-time sync across counters and staff phones.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Text(
                            text = "To sync products, stock, and sales between devices, connect a Google account. Your local shop data stays safe on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onRequestGoogleSignIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sync_wizard_google_signin_button")
                        ) {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign in with Google")
                        }
                    }
                }

                FormSectionCard(
                    icon = Icons.Rounded.Storefront,
                    title = "How will this device be used?",
                    subtitle = "Choose whether you own the shop or are joining a team."
                ) {
                    ModeSelectCard(
                        selected = mode == SyncWizardMode.HOST,
                        enabled = true,
                        icon = Icons.Rounded.PointOfSale,
                        title = "Host This Shop (Owner)",
                        description = "Sync '${org.businessName}' and create a shop code so staff devices can join.",
                        testTag = "sync_wizard_mode_host",
                        onClick = { mode = SyncWizardMode.HOST }
                    )
                    ModeSelectCard(
                        selected = mode == SyncWizardMode.JOIN,
                        enabled = true,
                        icon = Icons.Rounded.GroupAdd,
                        title = "Join Existing Shop (Staff Code)",
                        description = "Enter a 6-character code from the shop owner to pull the menu and live stock.",
                        testTag = "sync_wizard_mode_join",
                        onClick = { mode = SyncWizardMode.JOIN }
                    )
                }
            }

            1 -> if (mode == SyncWizardMode.HOST) {
                FormSectionCard(
                    icon = Icons.Rounded.Key,
                    title = "Staff Invite Shop Code",
                    subtitle = "Share this code with staff Google accounts. You can rotate it anytime."
                ) {
                    if (!isOwner) {
                        Text(
                            text = "Only the business owner account can issue or rotate a shop code. You can still continue to enable live sync on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Default role for newly joined staff",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("CASHIER", "MANAGER", "INVENTORY").forEach { roleOpt ->
                                CapsuleFilterChip(
                                    label = roleOpt.lowercase().replaceFirstChar { it.uppercase() },
                                    selected = selectedRole == roleOpt,
                                    onClick = { selectedRole = roleOpt },
                                    modifier = Modifier.testTag("sync_wizard_role_${roleOpt.lowercase()}")
                                )
                            }
                        }

                        if (syncStatus.activeShopCode.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "ACTIVE CODE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                        )
                                        Text(
                                            text = syncStatus.activeShopCode,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 26.sp,
                                            letterSpacing = 3.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.testTag("sync_wizard_active_code_text")
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                copyShopCodeToClipboard(context, syncStatus.activeShopCode)
                                                onShowMessage("Shop code copied")
                                            },
                                            modifier = Modifier.testTag("sync_wizard_copy_code_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy shop code",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                shareShopCode(context, org.businessName, syncStatus.activeShopCode)
                                            },
                                            modifier = Modifier.testTag("sync_wizard_share_code_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = "Share shop code",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val uid = userUid ?: return@Button
                                scope.launch {
                                    stepBusy = true
                                    errorMessage = ""
                                    engine.issueOrRotateShopCode(
                                        org = activeOrgForSync,
                                        ownerUid = uid,
                                        defaultRole = selectedRole,
                                        previousCode = syncStatus.activeShopCode
                                    ).onSuccess { info ->
                                        onShowMessage("Shop code ${info.code} is ready")
                                    }.onFailure { err ->
                                        errorMessage = err.message ?: "Could not create shop code."
                                    }
                                    stepBusy = false
                                }
                            },
                            enabled = !stepBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sync_wizard_generate_code_button")
                        ) {
                            if (stepBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (syncStatus.activeShopCode.isBlank()) "Generate Shop Code" else "Rotate Shop Code")
                            }
                        }
                    }
                }
            } else {
                FormSectionCard(
                    icon = Icons.Rounded.GroupAdd,
                    title = "Enter Shop Invite Code",
                    subtitle = "Ask the cafe or store owner for their 6-character code."
                ) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { raw ->
                            val cleaned = ShopCodeGenerator.normalize(raw).take(10)
                            codeInput = cleaned
                            previewedCode = null
                            errorMessage = ""
                        },
                        label = { Text("Shop Code") },
                        placeholder = { Text("e.g. K7M4P9") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_wizard_join_code_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        val checkEnabled = !stepBusy && ShopCodeGenerator.isValid(codeInput)
                        Surface(
                            onClick = {
                                scope.launch {
                                    stepBusy = true
                                    errorMessage = ""
                                    engine.previewShopCode(codeInput)
                                        .onSuccess { info ->
                                            if (info == null) {
                                                errorMessage = "Shop code not found. Double-check the characters."
                                            } else if (!info.active) {
                                                errorMessage = "This shop code has been revoked."
                                            } else if (info.expiresAtMs > 0L && System.currentTimeMillis() > info.expiresAtMs) {
                                                errorMessage = "This shop code has expired."
                                            } else {
                                                previewedCode = info
                                            }
                                        }
                                        .onFailure { err ->
                                            errorMessage = err.message ?: "Unable to verify shop code."
                                        }
                                    stepBusy = false
                                }
                            },
                            enabled = checkEnabled,
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = if (checkEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("sync_wizard_check_code_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Check Code",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (checkEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                        }

                        if (previewedCode != null) {
                            Button(
                                onClick = {
                                    val uid = userUid ?: return@Button
                                    val info = previewedCode ?: return@Button
                                    scope.launch {
                                        stepBusy = true
                                        errorMessage = ""
                                        engine.joinShopWithCode(
                                            rawCode = info.code,
                                            userUid = uid,
                                            displayName = userDisplayName.ifBlank { userEmail.substringBefore('@').ifBlank { "Staff" } },
                                            defaultRole = info.defaultRole
                                        ).onSuccess { joinedOrg ->
                                            activeOrgForSync = joinedOrg
                                            onJoinedOrg(joinedOrg)
                                            onShowMessage("Joined ${joinedOrg.businessName}")
                                            step = 2
                                        }.onFailure { err ->
                                            errorMessage = err.message ?: "Could not join shop."
                                        }
                                        stepBusy = false
                                    }
                                },
                                enabled = !stepBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sync_wizard_join_confirm_button")
                            ) {
                                Text("Join Shop")
                            }
                        }
                    }

                    previewedCode?.let { info ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = info.orgName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Joining as ${info.defaultRole.lowercase().replaceFirstChar { it.uppercase() }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                FormSectionCard(
                    icon = Icons.Rounded.Restaurant,
                    title = "Tailored for Busy Counters",
                    subtitle = "Cafes, bakeries, restaurants & retail shops stay in sync automatically."
                ) {
                    PolicyRow(
                        title = "Catalog & customers (field-level merge)",
                        detail = "Non-overlapping edits merge safely; server timestamps resolve collisions and log conflicts for review."
                    )
                    PolicyRow(
                        title = "Stock movements & khata ledger",
                        detail = "Append-only replay deduplicated by idempotency keys prevents lost sales or balance drift across counters."
                    )
                    PolicyRow(
                        title = "Sales, receipts & shared held bills",
                        detail = "Large bills compress automatically with GZIP. Parked baskets share live across same-branch counters with 7-day tombstones."
                    )
                    PolicyRow(
                        title = "Delta sync, background retry & retention",
                        detail = "Only changed records sync via incremental listeners + 15-min WorkManager retries. Synced queue prunes at 7d, resolved conflicts at 30d; local photos & drafts stay on device."
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FormInfoPill(
                            label = "Items",
                            value = localCounts.first.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        FormInfoPill(
                            label = "Moves",
                            value = localCounts.second.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        FormInfoPill(
                            label = "Sales",
                            value = localCounts.third.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                FormSectionCard(
                    icon = if (syncEnabledChoice) Icons.Rounded.CloudSync else Icons.Rounded.CloudOff,
                    title = "Real-Time Sync",
                    subtitle = "Listen for live updates while the app is open."
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (syncEnabledChoice) "Enabled (Recommended)" else "Paused (Offline-only)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (syncEnabledChoice) {
                                    "Offline edits queue locally and retry automatically on reconnect."
                                } else {
                                    "No cloud reads or writes until you re-enable sync."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = syncEnabledChoice,
                            onCheckedChange = { syncEnabledChoice = it },
                            modifier = Modifier.testTag("sync_wizard_realtime_switch")
                        )
                    }
                }
            }

            else -> {
                FormSectionCard(
                    icon = if (initialSyncFailed) Icons.Rounded.WarningAmber else Icons.Rounded.CloudDone,
                    title = when {
                        stepBusy -> "Syncing ${activeOrgForSync.businessName}..."
                        initialSyncFailed -> "Sync Needs Attention"
                        else -> "Multi-Device Sync Active"
                    },
                    subtitle = syncProgressLabel
                ) {
                    if (stepBusy) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CookbookBouncingDotsLoader(
                                dotColor = MaterialTheme.colorScheme.primary,
                                dotSize = 8.dp,
                                modifier = Modifier.testTag("sync_wizard_progress_bar")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FormInfoPill(
                            label = "Products",
                            value = syncStatus.lastProductsSynced.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        FormInfoPill(
                            label = "Movements",
                            value = syncStatus.lastMovementsSynced.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        FormInfoPill(
                            label = "Sales",
                            value = syncStatus.lastSalesSynced.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FormInfoPill(
                            label = "Customers",
                            value = syncStatus.lastCustomersSynced.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        FormInfoPill(
                            label = "Khata",
                            value = syncStatus.lastLedgerSynced.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        FormInfoPill(
                            label = "Expenses",
                            value = syncStatus.lastExpensesSynced.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (syncStatus.activeShopCode.isNotBlank()) {
                        Text(
                            text = "Shop Code: ${syncStatus.activeShopCode}",
                            style = TabularNumberStyle.merge(MaterialTheme.typography.labelLarge),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (!stepBusy && initialSyncFailed) {
                        Surface(
                            onClick = {
                                initialSyncDone = false
                                initialSyncFailed = false
                                stepBusy = true
                                errorMessage = ""
                                scope.launch {
                                    engine.runFullSync(activeOrgForSync.id) { label ->
                                        syncProgressLabel = label
                                    }.onSuccess {
                                        initialSyncDone = true
                                        syncProgressLabel = "All devices are up to date"
                                    }.onFailure { err ->
                                        initialSyncFailed = true
                                        errorMessage = err.message ?: "Retry failed."
                                    }
                                    stepBusy = false
                                }
                            },
                            shape = RoundedCornerShape(NexusRadius.md),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("sync_wizard_retry_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Retry Sync", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSelectCard(
    selected: Boolean,
    enabled: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            androidx.compose.ui.graphics.lerp(
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.primaryContainer,
                0.65f
            )
        } else {
            androidx.compose.ui.graphics.lerp(
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.surfaceVariant,
                0.35f
            )
        },
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun PolicyRow(title: String, detail: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

internal fun copyShopCodeToClipboard(context: Context, code: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("NexusPOS Shop Code", code))
}

private fun shareShopCode(context: Context, shopName: String, code: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TEXT,
            "Join $shopName on NexusPOS using shop code: $code"
        )
    }
    context.startActivity(Intent.createChooser(intent, "Share Shop Code"))
}
