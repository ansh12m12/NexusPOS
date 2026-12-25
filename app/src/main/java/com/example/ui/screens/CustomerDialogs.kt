package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.automation.CustomerPhotoStorage
import com.example.core.data.CreditAgeingCalculator
import com.example.core.data.CustomerInput
import com.example.core.data.normalizePhoneDigits
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.CustomerFormDraft
import com.example.ui.components.DraftRecoveredBanner
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val customerSegments = listOf("REGULAR", "VIP", "WHOLESALE", "NEW")

@Composable
fun CustomerEditorDialog(
    existing: CustomerEntity?,
    canEditLimit: Boolean,
    onSave: (CustomerInput) -> Unit,
    onDismiss: () -> Unit,
    existingCustomers: List<CustomerEntity> = emptyList(),
    orgId: String = "",
    currencySymbol: String = "₹"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { AppPreferences(context.applicationContext) }
    val draftEnabled = existing == null && orgId.isNotBlank()

    var customerCode by remember { mutableStateOf(existing?.customerCode.orEmpty()) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var email by remember { mutableStateOf(existing?.email.orEmpty()) }
    var address by remember { mutableStateOf(existing?.address.orEmpty()) }
    var gstin by remember { mutableStateOf(existing?.gstin.orEmpty()) }
    var segment by remember { mutableStateOf(existing?.segment ?: "REGULAR") }
    var creditLimit by remember { mutableStateOf(existing?.creditLimit?.toString() ?: "0") }
    var discount by remember { mutableStateOf(existing?.defaultDiscountPercent?.toString() ?: "0") }
    var dueDays by remember { mutableStateOf(existing?.defaultDueDays?.toString() ?: "15") }
    var openingBal by remember { mutableStateOf("0") }
    var consent by remember { mutableStateOf(existing?.reminderConsent ?: true) }
    var overdueChargeEnabled by remember { mutableStateOf(existing?.overdueChargeEnabled ?: true) }
    var photoPath by remember { mutableStateOf(existing?.photoPath.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var draftLoaded by remember { mutableStateOf(!draftEnabled) }
    var draftRecovered by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val prevPath = photoPath
                CustomerPhotoStorage.saveFromUri(context, uri, existing?.id ?: "draft")
                    .onSuccess { savedPath ->
                        if (prevPath.isNotBlank() && prevPath != savedPath && prevPath != existing?.photoPath) {
                            CustomerPhotoStorage.deleteIfInternal(context, prevPath)
                        }
                        photoPath = savedPath
                        error = null
                    }
                    .onFailure { err ->
                        error = err.message ?: "Could not save photo."
                    }
            }
        }
    }

    val initialSnapshot = remember(existing) {
        CustomerFormDraft(
            customerCode = existing?.customerCode.orEmpty(),
            name = existing?.name.orEmpty(),
            phone = existing?.phone.orEmpty(),
            email = existing?.email.orEmpty(),
            address = existing?.address.orEmpty(),
            gstin = existing?.gstin.orEmpty(),
            segment = existing?.segment ?: "REGULAR",
            creditLimit = existing?.creditLimit?.toString() ?: "0",
            discount = existing?.defaultDiscountPercent?.toString() ?: "0",
            dueDays = existing?.defaultDueDays?.toString() ?: "15",
            openingBal = "0",
            consent = existing?.reminderConsent ?: true,
            overdueChargeEnabled = existing?.overdueChargeEnabled ?: true,
            photoPath = existing?.photoPath.orEmpty(),
            notes = existing?.notes.orEmpty()
        )
    }

    val currentDraft = CustomerFormDraft(
        customerCode = customerCode,
        name = name,
        phone = phone,
        email = email,
        address = address,
        gstin = gstin,
        segment = segment,
        creditLimit = creditLimit,
        discount = discount,
        dueDays = dueDays,
        openingBal = openingBal,
        consent = consent,
        overdueChargeEnabled = overdueChargeEnabled,
        photoPath = photoPath,
        notes = notes
    )

    val isDirty = currentDraft != initialSnapshot

    fun resetToBlank() {
        customerCode = ""; name = ""; phone = ""; email = ""
        address = ""; gstin = ""; segment = "REGULAR"
        creditLimit = "0"; discount = "0"; dueDays = "15"
        openingBal = "0"; consent = true; overdueChargeEnabled = true
        photoPath = ""; notes = ""
        error = null
        draftRecovered = false
        if (draftEnabled) {
            scope.launch { prefs.clearCustomerDraft(orgId) }
        }
    }

    LaunchedEffect(draftEnabled, orgId) {
        if (!draftEnabled) return@LaunchedEffect
        val saved = prefs.loadCustomerDraft(orgId)
        if (saved != null && saved.hasContent()) {
            customerCode = saved.customerCode
            name = saved.name
            phone = saved.phone
            email = saved.email
            address = saved.address
            gstin = saved.gstin
            segment = saved.segment.ifBlank { "REGULAR" }
            creditLimit = saved.creditLimit.ifBlank { "0" }
            discount = saved.discount.ifBlank { "0" }
            dueDays = saved.dueDays.ifBlank { "15" }
            openingBal = saved.openingBal.ifBlank { "0" }
            consent = saved.consent
            overdueChargeEnabled = saved.overdueChargeEnabled
            photoPath = saved.photoPath
            notes = saved.notes
            draftRecovered = true
        }
        draftLoaded = true
    }

    LaunchedEffect(currentDraft, draftLoaded, draftEnabled) {
        if (!draftEnabled || !draftLoaded) return@LaunchedEffect
        delay(500L)
        if (currentDraft.hasContent()) {
            prefs.saveCustomerDraft(orgId, currentDraft)
        } else {
            prefs.clearCustomerDraft(orgId)
        }
    }

    val cleanCode = customerCode.trim().uppercase()
    val duplicateCode = remember(cleanCode, existingCustomers, existing?.id) {
        if (cleanCode.isBlank()) null
        else existingCustomers.firstOrNull {
            it.id != existing?.id && it.customerCode.equals(cleanCode, ignoreCase = true)
        }
    }

    val cleanPhoneDigits = normalizePhoneDigits(phone)
    val duplicatePhone = remember(cleanPhoneDigits, existingCustomers, existing?.id) {
        if (cleanPhoneDigits.length < 6) null
        else existingCustomers.firstOrNull {
            it.id != existing?.id && it.status == "ACTIVE" && normalizePhoneDigits(it.phone) == cleanPhoneDigits
        }
    }

    val parsedLimit = creditLimit.toDoubleOrNull() ?: (existing?.creditLimit ?: 0.0)

    fun attemptBack() {
        if (isDirty) showDiscardConfirm = true else onDismiss()
    }

    fun attemptSave() {
        when {
            name.trim().length < 2 -> error = "Enter customer name (at least 2 characters)."
            duplicateCode != null -> error = "Customer code '$cleanCode' is already used by '${duplicateCode.name}'."
            duplicatePhone != null -> error = "Mobile number is already assigned to '${duplicatePhone.name}'."
            else -> {
                if (draftEnabled) {
                    scope.launch { prefs.clearCustomerDraft(orgId) }
                }
                onSave(
                    CustomerInput(
                        existingId = existing?.id,
                        customerCode = cleanCode,
                        name = name,
                        phone = phone,
                        email = email,
                        address = address,
                        gstin = gstin,
                        segment = segment,
                        creditLimit = parsedLimit,
                        defaultDiscountPercent = discount.toDoubleOrNull() ?: 0.0,
                        defaultDueDays = dueDays.toIntOrNull() ?: 15,
                        reminderConsent = consent,
                        photoPath = photoPath,
                        overdueChargeEnabled = overdueChargeEnabled,
                        openingBalance = openingBal.toDoubleOrNull() ?: 0.0,
                        notes = notes
                    )
                )
            }
        }
    }

    FullPageFormScaffold(
        title = if (existing == null) "Add Customer" else "Edit Customer",
        subtitle = if (existing == null) {
            if (draftEnabled) "Auto-saves draft as you type" else "Create a customer & Khata profile"
        } else {
            "${existing.customerCode} · ${existing.segment}"
        },
        onBackClick = ::attemptBack,
        topBarTestTag = "customer_form_back_button",
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null) {
                    DuplicateWarningBadge(message = error!!, isError = true)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (parsedLimit > 0.0) {
                                "Limit $currencySymbol${fmtMoney(parsedLimit)}"
                            } else "No credit limit",
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$segment · ${dueDays.ifBlank { "15" }}d terms",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    NexusPrimaryButton(
                        text = if (existing == null) "Save Customer" else "Update",
                        fullWidth = false,
                        height = 50.dp,
                        onClick = ::attemptSave,
                        modifier = Modifier.testTag("save_customer_button")
                    )
                }
            }
        }
    ) {
        DraftRecoveredBanner(
            visible = draftRecovered,
            message = "Recovered your unsaved customer draft.",
            onStartFresh = ::resetToBlank
        )

        // Section 1: Profile & Contact
        FormSectionCard(
            icon = Icons.Rounded.Person,
            title = "Profile & Contact",
            subtitle = "Customer identity, photo, and details for checkout & Khata"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                NexusInitialAvatar(
                    name = name.ifBlank { "C" },
                    photoPath = photoPath,
                    size = 64.dp
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("customer_pick_photo_button")
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (photoPath.isBlank()) "Add Photo" else "Change")
                        }
                        if (photoPath.isNotBlank()) {
                            TextButton(
                                onClick = { photoPath = "" },
                                modifier = Modifier.testTag("customer_remove_photo_button")
                            ) {
                                Text("Remove")
                            }
                        }
                    }
                    Text(
                        "Uses private Photo Picker (no storage permission).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            NexusTextField(
                value = name,
                onValueChange = { name = it; error = null },
                label = "Customer Name *",
                infoText = "Customer's full name or business title shown on bills, Khata ledger, and PDF statements.",
                infoExample = "Rohan Desai",
                inputTestTag = "customer_name_input",
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = customerCode,
                onValueChange = { customerCode = it.uppercase().take(20); error = null },
                label = "Customer Code (Auto if blank)",
                infoText = "Optional short reference code. Leave blank to auto-assign the next CUST-XXXX code.",
                infoExample = "CUST-0042",
                isError = duplicateCode != null,
                inputTestTag = "customer_code_input",
                modifier = Modifier.fillMaxWidth()
            )
            if (duplicateCode != null) {
                DuplicateWarningBadge(
                    message = "Customer code already used by '${duplicateCode.name}' (${duplicateCode.status.lowercase()})."
                )
            }
            NexusTextField(
                value = phone,
                onValueChange = { phone = it.take(18); error = null },
                label = "Mobile",
                infoText = "Used for fast checkout lookup, loyalty linking, and payment reminder sharing.",
                infoExample = "+91 98765 11111",
                isError = duplicatePhone != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                inputTestTag = "customer_phone_input",
                modifier = Modifier.fillMaxWidth()
            )
            if (duplicatePhone != null) {
                DuplicateWarningBadge(
                    message = "Mobile number already belongs to '${duplicatePhone.name}'."
                )
            }
            NexusTextField(
                value = email,
                onValueChange = { email = it },
                label = "Email",
                infoText = "Optional email for sending digital receipts and monthly account statements.",
                infoExample = "rohan@example.com",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Section 2: Address & Business Tax
        FormSectionCard(
            icon = Icons.Rounded.Business,
            title = "Address & Business Tax",
            subtitle = "Billing address and optional B2B GST details",
            accentContainer = MaterialTheme.colorScheme.secondaryContainer,
            accentContent = MaterialTheme.colorScheme.onSecondaryContainer
        ) {
            NexusTextField(
                value = address,
                onValueChange = { address = it },
                label = "Address",
                infoText = "Delivery or billing address printed on credit invoices and statements.",
                infoExample = "42 Lakeview Colony",
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = gstin,
                onValueChange = { gstin = it.uppercase().take(20) },
                label = "GSTIN (Optional)",
                infoText = "Customer's B2B tax ID so they can claim input tax credit on invoices.",
                infoExample = "27AABCU9603R1ZM",
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Section 3: Segment & Credit Terms
        FormSectionCard(
            icon = Icons.Rounded.AccountBalanceWallet,
            title = "Segment & Credit Terms",
            subtitle = "Tier, Khata limit, default discount, and due period",
            accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
            accentContent = MaterialTheme.colorScheme.onTertiaryContainer
        ) {
            Text("Segment", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                customerSegments.forEach { seg ->
                    FilterChip(selected = segment == seg, onClick = { segment = seg }, label = { Text(seg) })
                }
            }
            if (existing == null || canEditLimit) {
                NexusTextField(
                    value = creditLimit,
                    onValueChange = { creditLimit = it },
                    label = "Credit Limit ($currencySymbol)",
                    infoText = "Maximum unpaid Khata balance allowed. Set to 0 for no hard limit.",
                    infoExample = "15000",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = dueDays,
                    onValueChange = { if (it.all(Char::isDigit)) dueDays = it.take(3) },
                    label = "Due Days",
                    infoText = "Default credit period in days before an unpaid invoice counts as overdue.",
                    infoExample = "15",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = discount,
                    onValueChange = { discount = it },
                    label = "Default Disc %",
                    infoText = "Automatic percentage discount applied whenever this customer is selected at checkout.",
                    infoExample = "5",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            if (existing == null) {
                NexusTextField(
                    value = openingBal,
                    onValueChange = { openingBal = it },
                    label = "Opening Due ($currencySymbol)",
                    infoText = "Any previous unpaid balance carried over from an older paper register or app.",
                    infoExample = "1250.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Section 4: Preferences & Notes
        FormSectionCard(
            icon = Icons.Rounded.Settings,
            title = "Preferences & Notes",
            subtitle = "Reminder consent and private account remarks"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Allow payment reminders", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "Enables WhatsApp / SMS due balance reminder sharing for this account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = consent, onCheckedChange = { consent = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Apply overdue late fees", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "Disable to exempt this customer from batch or individual overdue charges.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = overdueChargeEnabled,
                    onCheckedChange = { overdueChargeEnabled = it },
                    modifier = Modifier.testTag("customer_overdue_toggle")
                )
            }
            NexusTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Notes",
                infoText = "Private reminders like preferred delivery hours, contact person, or account terms.",
                infoExample = "Pays every Friday via UPI",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDiscardConfirm) {
        UnsavedChangesDialog(
            onKeepEditing = { showDiscardConfirm = false },
            onDiscard = {
                showDiscardConfirm = false
                if (draftEnabled) {
                    scope.launch { prefs.clearCustomerDraft(orgId) }
                }
                onDismiss()
            }
        )
    }
}

@Composable
fun CreditSaleDialog(
    customer: CustomerEntity,
    currentBalance: Double,
    currencySymbol: String,
    canOverrideLimit: Boolean,
    onPost: (amount: Double, ref: String, dueDays: Int?, note: String, overrideLimit: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var invoiceRef by remember { mutableStateOf("") }
    var dueDays by remember { mutableStateOf(customer.defaultDueDays.toString()) }
    var note by remember { mutableStateOf("") }
    var overrideChecked by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val parsed = amount.toDoubleOrNull() ?: 0.0
    val projected = currentBalance + parsed
    val exceeds = customer.creditLimit > 0.0 && projected > customer.creditLimit

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Credit Sale · ${customer.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Current Due: $currencySymbol${fmtMoney(currentBalance)} · Limit: ${if (customer.creditLimit > 0) "$currencySymbol${fmtMoney(customer.creditLimit)}" else "No limit"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NexusTextField(
                    value = amount,
                    onValueChange = { amount = it; error = null },
                    label = "Debit Amount *",
                    infoText = "Amount added to the customer's unpaid Khata balance.",
                    infoExample = "850.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = invoiceRef,
                    onValueChange = { invoiceRef = it.uppercase() },
                    label = "Invoice / Ref",
                    infoText = "Optional bill number or slip reference linked to this credit debit.",
                    infoExample = "INV-1042",
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = dueDays,
                    onValueChange = { if (it.all(Char::isDigit)) dueDays = it.take(3) },
                    label = "Due Days",
                    infoText = "Days until this credit debit becomes overdue in ageing reports.",
                    infoExample = "15",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Note",
                    infoText = "Short description recorded permanently in the append-only ledger.",
                    infoExample = "Monthly grocery basket",
                    modifier = Modifier.fillMaxWidth()
                )
                if (exceeds) {
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                "Projected due $currencySymbol${fmtMoney(projected)} exceeds limit.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (canOverrideLimit) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = overrideChecked, onCheckedChange = { overrideChecked = it })
                                    Text("Approve limit override", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            } else {
                                Text("Manager or Owner approval required.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
                if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull()
                    when {
                        amt == null || amt <= 0.0 -> error = "Enter a positive debit amount."
                        exceeds && (!canOverrideLimit || !overrideChecked) -> error = "Credit limit exceeded."
                        else -> onPost(amt, invoiceRef, dueDays.toIntOrNull(), note, overrideChecked)
                    }
                }
            ) { Text("Post Debit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CustomerPaymentDialog(
    customer: CustomerEntity,
    currentBalance: Double,
    currencySymbol: String,
    onPay: (amount: Double, mode: String, isAdvance: Boolean, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var amount by remember { mutableStateOf(if (currentBalance > 0) String.format(Locale.US, "%.2f", currentBalance) else "") }
    var mode by remember { mutableStateOf("UPI") }
    var isAdvance by remember { mutableStateOf(currentBalance <= 0.0) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Collect Payment · ${customer.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current Balance: $currencySymbol${fmtMoney(currentBalance)}",
                    style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle)
                )
                NexusTextField(
                    value = amount,
                    onValueChange = { amount = it; error = null },
                    label = "Amount *",
                    infoText = "Payment received from the customer. Reduces their due balance immediately.",
                    infoExample = "1000.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("UPI", "CASH", "BANK", "CARD").forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isAdvance, onCheckedChange = { isAdvance = it })
                    Text("Record as advance deposit", style = MaterialTheme.typography.bodyMedium)
                }
                NexusTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Receipt Ref / Note",
                    infoText = "Optional UPI UTR, bank transaction number, or cash receipt reference.",
                    infoExample = "UTR 421980123456",
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) error = "Enter a valid amount."
                    else onPay(amt, mode, isAdvance, note)
                }
            ) { Text("Post Payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CreditAdjustmentDialog(
    customer: CustomerEntity,
    onSubmit: (entryType: String, isDebit: Boolean, amount: Double, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var isDebit by remember { mutableStateOf(false) }
    var entryType by remember { mutableStateOf("ADJUSTMENT") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Ledger · ${customer.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = entryType == "ADJUSTMENT" && !isDebit, onClick = { entryType = "ADJUSTMENT"; isDebit = false }, label = { Text("Credit (-)") })
                    FilterChip(selected = entryType == "ADJUSTMENT" && isDebit, onClick = { entryType = "ADJUSTMENT"; isDebit = true }, label = { Text("Debit (+)") })
                    FilterChip(selected = entryType == "REFUND", onClick = { entryType = "REFUND"; isDebit = false }, label = { Text("Refund (-)") })
                }
                NexusTextField(
                    value = amount,
                    onValueChange = { amount = it; error = null },
                    label = "Amount *",
                    infoText = "Adjustment amount applied according to the chip selected above (Credit, Debit, or Refund).",
                    infoExample = "250.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = note,
                    onValueChange = { note = it; error = null },
                    label = "Reason * (Audit Log)",
                    infoText = "Required explanation stored permanently with your staff name and timestamp for audit compliance.",
                    infoExample = "Goodwill discount approved by owner",
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull()
                    when {
                        amt == null || amt <= 0.0 -> error = "Enter a valid amount."
                        note.trim().length < 3 -> error = "Provide a reason."
                        else -> onSubmit(entryType, isDebit, amt, note)
                    }
                }
            ) { Text("Append Entry") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CustomerProfileLedgerDialog(
    customer: CustomerEntity,
    currencySymbol: String,
    canOverride: Boolean,
    ledgerFlow: Flow<List<CreditLedgerEntity>>,
    onCreditSaleClick: () -> Unit,
    onPaymentClick: () -> Unit,
    onAdjustClick: () -> Unit,
    onEditClick: () -> Unit,
    onArchiveClick: () -> Unit,
    onExportPdfClick: () -> Unit,
    onShareReminderClick: (Double) -> Unit,
    onOverdueChargeClick: () -> Unit = {},
    onPhotoUpdated: (String) -> Unit = {},
    onReverseEntry: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val entries by ledgerFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val balance = remember(entries) { entries.sumOf { it.debit - it.credit } }
    val ageing = remember(entries) { CreditAgeingCalculator.compute(entries.sortedBy { it.createdAtMs }) }
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    var reverseTarget by remember { mutableStateOf<CreditLedgerEntity?>(null) }
    var reverseReason by remember { mutableStateOf("") }
    val profilePhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                CustomerPhotoStorage.saveFromUri(context, uri, customer.id)
                    .onSuccess { path -> onPhotoUpdated(path) }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    NexusInitialAvatar(name = customer.name, photoPath = customer.photoPath, size = 48.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(customer.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${customer.customerCode} · ${customer.segment}" + if (customer.phone.isNotBlank()) " · ${customer.phone}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Balance Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "$currencySymbol${fmtMoney(balance)}",
                            style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = if (balance > 0.01) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Compact ageing strip
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("0-30d: ${fmtMoney(ageing.days0To30)}", style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle))
                        Text("31-60d: ${fmtMoney(ageing.days31To60)}", style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle))
                        Text("61-90d: ${fmtMoney(ageing.days61To90)}", style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle))
                        Text("90+d: ${fmtMoney(ageing.days90Plus)}", style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle))
                    }
                }

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPaymentClick) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Collect")
                    }
                    OutlinedButton(onClick = onCreditSaleClick) {
                        Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Debit")
                    }
                    OutlinedButton(onClick = onExportPdfClick) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF")
                    }
                    if (balance > 0.01) {
                        OutlinedButton(onClick = { onShareReminderClick(balance) }) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Request")
                        }
                        if (canOverride) {
                            OutlinedButton(onClick = onOverdueChargeClick) {
                                Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Late Fee")
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            profilePhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = "Change customer photo")
                    }
                    if (canOverride) {
                        OutlinedButton(onClick = onAdjustClick) { Text("Adjust") }
                    }
                    IconButton(onClick = onEditClick) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit customer")
                    }
                    if (canOverride) {
                        IconButton(onClick = onArchiveClick) {
                            Icon(Icons.Rounded.Archive, contentDescription = "Archive customer")
                        }
                    }
                }

                Text("Append-Only Credit Ledger (${entries.size})", style = MaterialTheme.typography.labelLarge)
                if (entries.isEmpty()) {
                    Text("No credit or payment transactions recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(entries, key = { it.id }) { e ->
                            val isDebit = e.debit > 0.0
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(shape = RoundedCornerShape(50), color = if (isDebit) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer) {
                                                Text(
                                                    e.entryType.replace("_", " "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isDebit) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (e.paymentMode.isNotBlank()) {
                                                Text(e.paymentMode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Text(e.note, style = MaterialTheme.typography.bodySmall)
                                        Text("${e.employeeName} · ${fmt.format(Date(e.createdAtMs))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (isDebit) "+$currencySymbol${fmtMoney(e.debit)}" else "-$currencySymbol${fmtMoney(e.credit)}",
                                            style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                            color = if (isDebit) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (canOverride && e.entryType != "REVERSAL") {
                                            IconButton(onClick = { reverseReason = ""; reverseTarget = e }) {
                                                Icon(Icons.Rounded.Undo, contentDescription = "Reverse entry", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }

    reverseTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { reverseTarget = null },
            title = { Text("Append Reversal Entry?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Original row stays immutable. A compensating REVERSAL entry will cancel ${target.entryType}.")
                    NexusTextField(
                        value = reverseReason,
                        onValueChange = { reverseReason = it },
                        label = "Reason *",
                        infoText = "Why this ledger entry is being reversed. Stored permanently alongside the compensating entry.",
                        infoExample = "Duplicate payment entered by mistake",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = reverseReason.trim().length >= 3,
                    onClick = {
                        onReverseEntry(target.id, reverseReason)
                        reverseTarget = null
                    }
                ) { Text("Reverse") }
            },
            dismissButton = { TextButton(onClick = { reverseTarget = null }) { Text("Cancel") } }
        )
    }
}

private fun fmtMoney(value: Double): String = String.format(Locale.getDefault(), "%.2f", value)
