package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import com.example.ui.components.NexusTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.database.BranchEntity
import com.example.core.database.ProductEntity

@Composable
internal fun AddBranchDialog(
    onConfirm: (code: String, name: String, address: String, phone: String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Branch") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(16) },
                    label = "Branch Code",
                    infoText = "Unique short uppercase code used in invoice prefixes and stock transfers.",
                    infoExample = "BR02",
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = "Branch Name",
                    infoText = "Display name of this store location or warehouse.",
                    infoExample = "Westside Express",
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = phone,
                    onValueChange = { phone = it.take(20) },
                    label = "Phone (optional)",
                    infoText = "Direct counter phone number for this branch.",
                    infoExample = "+91 98765 22222",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = address,
                    onValueChange = { address = it.take(180) },
                    label = "Address (optional)",
                    infoText = "Street address printed on invoices issued from this branch.",
                    infoExample = "88 Station Road",
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = { onConfirm(code, name, address, phone) },
                enabled = code.trim().length >= 2 && name.trim().length >= 2
            ) { Text("Create") }
        }
    )
}

@Composable
internal fun StockTransferDialog(
    branches: List<BranchEntity>,
    products: List<ProductEntity>,
    onConfirm: (fromId: String, toId: String, productId: String, qty: Double, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var fromId by remember { mutableStateOf(branches.firstOrNull()?.id.orEmpty()) }
    var toId by remember { mutableStateOf(branches.getOrNull(1)?.id.orEmpty()) }
    var productId by remember { mutableStateOf(products.firstOrNull()?.id.orEmpty()) }
    var qtyText by remember { mutableStateOf("1") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Inter-Branch Stock Transfer") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("From Branch", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    branches.forEach { b ->
                        FilterChip(selected = fromId == b.id, onClick = { fromId = b.id }, label = { Text(b.branchCode) })
                    }
                }
                Text("To Branch", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    branches.forEach { b ->
                        FilterChip(selected = toId == b.id, onClick = { toId = b.id }, label = { Text(b.branchCode) })
                    }
                }
                Text("Product", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    products.take(20).forEach { p ->
                        FilterChip(
                            selected = productId == p.id,
                            onClick = { productId = p.id },
                            label = { Text("${p.name.take(18)} (${trimPosQty(p.stockQty)})") }
                        )
                    }
                }
                NexusTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = "Transfer Quantity",
                    infoText = "Units moved from the source branch to the destination branch.",
                    infoExample = "12",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = note,
                    onValueChange = { note = it.take(120) },
                    label = "Note (optional)",
                    infoText = "Optional courier, driver, or transfer challan reference.",
                    infoExample = "Dispatched with Ramesh",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            val qty = qtyText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { onConfirm(fromId, toId, productId, qty, note) },
                enabled = fromId.isNotBlank() && toId.isNotBlank() && fromId != toId && productId.isNotBlank() && qty > 0.0
            ) { Text("Transfer") }
        }
    )
}

@Composable
internal fun PassphraseDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                NexusTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = "Passphrase (6+ characters)",
                    infoTitle = "Backup Encryption Passphrase",
                    infoText = "Used to encrypt/decrypt your AES-256 backup file locally. Keep it safe—backups cannot be recovered without it.",
                    infoExample = "Store2026!Safe",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = { onConfirm(passphrase) },
                enabled = passphrase.length >= 6
            ) { Text(confirmLabel) }
        }
    )
}

@Composable
internal fun PharmacyDispenseDialog(
    products: List<ProductEntity>,
    canOverrideExpired: Boolean,
    onConfirm: (
        product: ProductEntity,
        scheduleClass: String,
        batchNumber: String,
        doctorName: String,
        prescriptionRef: String,
        patientName: String,
        allowExpiredOverride: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedProduct by remember { mutableStateOf(products.firstOrNull()) }
    var schedule by remember { mutableStateOf("H") }
    var batch by remember(selectedProduct) { mutableStateOf(selectedProduct?.batchNumber.orEmpty()) }
    var doctor by remember { mutableStateOf("") }
    var rxRef by remember { mutableStateOf("") }
    var patient by remember { mutableStateOf("") }
    var overrideExpired by remember { mutableStateOf(false) }

    val prod = selectedProduct
    val isExpired = prod != null && prod.expiryDateMs in 1L..System.currentTimeMillis()
    val requiresDoctor = schedule in setOf("H", "H1", "X")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Controlled Dispense") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Medicine / Product", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    products.take(20).forEach { p ->
                        FilterChip(
                            selected = prod?.id == p.id,
                            onClick = { selectedProduct = p; overrideExpired = false },
                            label = { Text(p.name.take(18)) }
                        )
                    }
                }
                Text("Schedule Class", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("OTC", "H", "H1", "X").forEach { s ->
                        FilterChip(selected = schedule == s, onClick = { schedule = s }, label = { Text(s) })
                    }
                }
                if (isExpired) {
                    Text(
                        "WARNING: Selected batch is EXPIRED.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    if (canOverrideExpired) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = overrideExpired, onCheckedChange = { overrideExpired = it })
                            Text("Manager override (audit logged)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                NexusTextField(value = batch, onValueChange = { batch = it }, label = "Batch Number *", infoText = "Manufacturer batch/lot number printed on the medicine strip or box.", infoExample = "PCM-2409", modifier = Modifier.fillMaxWidth())
                NexusTextField(
                    value = doctor,
                    onValueChange = { doctor = it },
                    label = if (requiresDoctor) "Prescribing Doctor *" else "Doctor (optional)",
                    infoText = "Required for Schedule H, H1, and X controlled drugs to maintain the regulatory dispense register.",
                    infoExample = "Dr. A. Mehta",
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(value = rxRef, onValueChange = { rxRef = it }, label = "Prescription Ref (optional)", infoText = "Clinic prescription ID or slip number for compliance audits.", infoExample = "RX-9042", modifier = Modifier.fillMaxWidth())
                NexusTextField(value = patient, onValueChange = { patient = it }, label = "Patient Name (optional)", infoText = "Optional patient name linked to this controlled dispense entry.", infoExample = "Kavita Joshi", modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = {
                    if (prod != null) onConfirm(prod, schedule, batch, doctor, rxRef, patient, overrideExpired)
                },
                enabled = prod != null &&
                    batch.isNotBlank() &&
                    (!requiresDoctor || doctor.trim().length >= 2) &&
                    (!isExpired || overrideExpired)
            ) { Text("Record") }
        }
    )
}
