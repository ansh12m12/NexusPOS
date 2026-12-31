package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.database.OrganisationEntity
import com.example.core.datastore.AppLanguage
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius

private val businessTypes = listOf("GENERAL", "GROCERY", "SUPERMARKET", "GARMENTS", "ELECTRONICS", "PHARMACY", "WHOLESALE")
private val taxSchemes = listOf("GST", "VAT", "SALES_TAX", "NONE")
private val currencyOptions = listOf("INR", "USD", "EUR", "GBP", "AED")

@Composable
fun BusinessSwitcherDialog(
    organisations: List<OrganisationEntity>,
    activeOrgId: String,
    isOwner: Boolean,
    isLocalOnly: Boolean,
    onSelectBusiness: (OrganisationEntity) -> Unit,
    onAddBusiness: () -> Unit,
    onEditBusiness: (OrganisationEntity) -> Unit,
    onDeleteBusiness: (OrganisationEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .testTag("business_switcher_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your Businesses",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isLocalOnly) {
                                "${organisations.size} stored locally on this device"
                            } else {
                                "${organisations.size} linked to your Google account"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    organisations.forEach { org ->
                        val isActive = org.id == activeOrgId
                        Surface(
                            onClick = { onSelectBusiness(org) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                semantics.inputResting
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("business_switcher_item_${org.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                NexusInitialAvatar(name = org.businessName, size = 40.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = org.businessName,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isActive) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "Active business",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${org.businessType.lowercase().replaceFirstChar { it.uppercase() }} · ${org.currencyCode} · ${org.taxScheme}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isOwner) {
                                    IconButton(
                                        onClick = { onEditBusiness(org) },
                                        modifier = Modifier.testTag("business_edit_button_${org.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Edit ${org.businessName}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteBusiness(org) },
                                        modifier = Modifier.testTag("business_delete_button_${org.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteForever,
                                            contentDescription = "Delete ${org.businessName}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Close")
                    }
                    Button(
                        onClick = onAddBusiness,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("add_new_business_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Business", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun BusinessProfileEditDialog(
    org: OrganisationEntity,
    onSave: (
        businessName: String,
        businessType: String,
        gstin: String,
        phone: String,
        address: String,
        taxScheme: String,
        currencyCode: String,
        pharmacyMode: Boolean,
        language: AppLanguage
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    var name by remember(org.id) { mutableStateOf(org.businessName) }
    var businessType by remember(org.id) { mutableStateOf(org.businessType) }
    var gstin by remember(org.id) { mutableStateOf(org.gstin) }
    var phone by remember(org.id) { mutableStateOf(org.phone) }
    var address by remember(org.id) { mutableStateOf(org.address) }
    var taxScheme by remember(org.id) { mutableStateOf(org.taxScheme) }
    var currency by remember(org.id) { mutableStateOf(org.currencyCode) }
    var pharmacyMode by remember(org.id) { mutableStateOf(org.pharmacyMode) }
    var language by remember(org.id) { mutableStateOf(AppLanguage.fromCode(org.defaultLanguage)) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("business_edit_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Edit Business Profile",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Business Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_business_name_input")
                )
                Text("Business Type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    businessTypes.forEach { type ->
                        CapsuleFilterChip(
                            label = type.lowercase().replaceFirstChar { it.uppercase() },
                            selected = businessType == type,
                            onClick = { businessType = type }
                        )
                    }
                }
                Text("Currency", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currencyOptions.forEach { code ->
                        CapsuleFilterChip(
                            label = code,
                            selected = currency == code,
                            onClick = { currency = code }
                        )
                    }
                }
                Text("Tax Scheme", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    taxSchemes.forEach { scheme ->
                        CapsuleFilterChip(
                            label = scheme.replace("_", " "),
                            selected = taxScheme == scheme,
                            onClick = { taxScheme = scheme }
                        )
                    }
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it },
                    label = { Text("GSTIN / Tax ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Business Address") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pharmacy Mode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Track batch, expiry & Schedule-H", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = pharmacyMode, onCheckedChange = { pharmacyMode = it })
                }
                Text("Default Language", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        CapsuleFilterChip(
                            label = lang.displayName,
                            selected = language == lang,
                            onClick = { language = lang }
                        )
                    }
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Cancel", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    Button(
                        onClick = {
                            if (name.trim().length < 2) {
                                error = "Business name must be at least 2 characters."
                            } else {
                                onSave(
                                    name.trim(),
                                    businessType,
                                    gstin.trim(),
                                    phone.trim(),
                                    address.trim(),
                                    taxScheme,
                                    currency,
                                    pharmacyMode,
                                    language
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("save_business_edit_button")
                    ) {
                        Text("Save Changes")
                    }
                }
            }
        }
    }
}

/**
 * Simple two-step confirmation dialog for deleting a business (cloud-synced or local-only).
 */
@Composable
fun DeleteBusinessTwoStepDialog(
    org: OrganisationEntity,
    isLocalOnly: Boolean,
    remainingBusinessCount: Int,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var step by remember(org.id) { mutableIntStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("delete_business_dialog"),
        icon = {
            Icon(
                imageVector = if (step == 1) Icons.Rounded.WarningAmber else Icons.Rounded.DeleteForever,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = if (step == 1) "Delete '${org.businessName}'?" else "Final Confirmation",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (step == 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isLocalOnly) {
                            "This will permanently erase all local products, sales, customers, suppliers, staff, and ledgers for this business on this device."
                        } else {
                            "This will permanently erase all local data AND delete this business record from your Google account cloud storage."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (remainingBusinessCount > 0) {
                            "Your account stays signed in and NexusPOS will switch automatically to your next remaining business."
                        } else {
                            "Your account stays signed in. You can create a new business right afterward."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    text = "Step 2 of 2: Deleting '${org.businessName}' cannot be undone. Are you completely sure you want to proceed?",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            if (step == 1) {
                Button(
                    onClick = { step = 2 },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("delete_business_step1_continue_button")
                ) {
                    Text("Continue")
                }
            } else {
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("delete_business_step2_confirm_button")
                ) {
                    Text("Delete Permanently")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
