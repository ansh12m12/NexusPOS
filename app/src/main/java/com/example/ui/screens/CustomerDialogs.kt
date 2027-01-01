package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.automation.CustomerPhotoStorage
import com.example.core.config.AutomationSettings
import com.example.core.config.CreditSmsPreset
import com.example.core.data.CreditAgeingCalculator
import com.example.core.data.CustomerInput
import com.example.core.data.normalizePhoneDigits
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.CustomerFormDraft
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.example.core.util.NexusFormatters
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.CollapsibleFormSection
import com.example.ui.components.DraftRecoveredBanner
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.MoneyAmountText
import com.example.ui.components.MoneyKind
import com.example.ui.components.NexusFormDialog
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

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
    currencySymbol: String = "₹",
    shopName: String = "",
    automationSettings: AutomationSettings = AutomationSettings()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { AppPreferences(context.applicationContext) }
    val draftEnabled = existing == null && orgId.isNotBlank()

    var customerCode by remember { mutableStateOf(existing?.customerCode.orEmpty()) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var companyName by remember { mutableStateOf(existing?.companyName.orEmpty()) }
    var identityTitle by remember { mutableStateOf(existing?.identityTitle.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var email by remember { mutableStateOf(existing?.email.orEmpty()) }
    var address by remember { mutableStateOf(existing?.address.orEmpty()) }
    var gstin by remember { mutableStateOf(existing?.gstin.orEmpty()) }
    var segment by remember { mutableStateOf(existing?.segment ?: "REGULAR") }
    var creditLimit by remember { mutableStateOf(existing?.creditLimit?.toString() ?: "0") }
    var discount by remember { mutableStateOf(existing?.defaultDiscountPercent?.toString() ?: "0") }
    var dueDays by remember {
        mutableStateOf(
            existing?.defaultDueDays?.toString()
                ?: automationSettings.khataDefaultDueDays.coerceIn(0, 365).toString()
        )
    }
    var openingBal by remember { mutableStateOf("0") }
    var openingAdvance by remember { mutableStateOf("0") }
    var consent by remember { mutableStateOf(existing?.reminderConsent ?: true) }
    var overdueChargeEnabled by remember { mutableStateOf(existing?.overdueChargeEnabled ?: true) }
    var autoCreditSmsEnabled by remember { mutableStateOf(existing?.autoCreditSmsEnabled ?: true) }
    var creditSmsPresetId by remember { mutableStateOf(existing?.creditSmsPresetId.orEmpty()) }
    var photoPath by remember { mutableStateOf(existing?.photoPath.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var draftLoaded by remember { mutableStateOf(!draftEnabled) }
    var draftRecovered by remember { mutableStateOf(false) }

    // Progressive disclosure: keep quick-add lean by folding secondary sections when creating new
    var showCreditTerms by remember {
        mutableStateOf(
            existing != null && (existing.creditLimit > 0.0 || existing.defaultDiscountPercent > 0.0)
        )
    }
    var showBusinessDetails by remember {
        mutableStateOf(
            existing != null && (
                existing.companyName.isNotBlank() ||
                    existing.address.isNotBlank() ||
                    existing.gstin.isNotBlank() ||
                    existing.email.isNotBlank()
                )
        )
    }
    var showPreferences by remember {
        mutableStateOf(
            existing != null && (
                existing.notes.isNotBlank() ||
                    !existing.reminderConsent ||
                    !existing.overdueChargeEnabled ||
                    !existing.autoCreditSmsEnabled ||
                    existing.creditSmsPresetId.isNotBlank()
                )
        )
    }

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
            companyName = existing?.companyName.orEmpty(),
            identityTitle = existing?.identityTitle.orEmpty(),
            phone = existing?.phone.orEmpty(),
            email = existing?.email.orEmpty(),
            address = existing?.address.orEmpty(),
            gstin = existing?.gstin.orEmpty(),
            segment = existing?.segment ?: "REGULAR",
            creditLimit = existing?.creditLimit?.toString() ?: "0",
            discount = existing?.defaultDiscountPercent?.toString() ?: "0",
            dueDays = existing?.defaultDueDays?.toString()
                ?: automationSettings.khataDefaultDueDays.coerceIn(0, 365).toString(),
            openingBal = "0",
            consent = existing?.reminderConsent ?: true,
            overdueChargeEnabled = existing?.overdueChargeEnabled ?: true,
            autoCreditSmsEnabled = existing?.autoCreditSmsEnabled ?: true,
            creditSmsPresetId = existing?.creditSmsPresetId.orEmpty(),
            photoPath = existing?.photoPath.orEmpty(),
            notes = existing?.notes.orEmpty()
        )
    }

    val currentDraft = CustomerFormDraft(
        customerCode = customerCode,
        name = name,
        companyName = companyName,
        identityTitle = identityTitle,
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
        autoCreditSmsEnabled = autoCreditSmsEnabled,
        creditSmsPresetId = creditSmsPresetId,
        photoPath = photoPath,
        notes = notes
    )

    val isDirty = currentDraft != initialSnapshot || (existing == null && (openingAdvance.trim().isNotEmpty() && openingAdvance.trim() != "0"))

    fun resetToBlank() {
        customerCode = ""; name = ""; companyName = ""; identityTitle = ""; phone = ""; email = ""
        address = ""; gstin = ""; segment = "REGULAR"
        creditLimit = "0"; discount = "0"
        dueDays = automationSettings.khataDefaultDueDays.coerceIn(0, 365).toString()
        openingBal = "0"; openingAdvance = "0"; consent = true; overdueChargeEnabled = true
        autoCreditSmsEnabled = true; creditSmsPresetId = ""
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
            companyName = saved.companyName
            identityTitle = saved.identityTitle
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
            autoCreditSmsEnabled = saved.autoCreditSmsEnabled
            creditSmsPresetId = saved.creditSmsPresetId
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
        val openDueParsed = if (openingBal.isBlank()) 0.0 else openingBal.toDoubleOrNull()
        val openAdvParsed = if (openingAdvance.isBlank()) 0.0 else openingAdvance.toDoubleOrNull()
        val openDueVal = openDueParsed ?: 0.0
        val openAdvVal = openAdvParsed ?: 0.0
        when {
            name.trim().length < 2 -> error = "Enter customer name (at least 2 characters)."
            duplicateCode != null -> error = "Customer code '$cleanCode' is already used by '${duplicateCode.name}'."
            duplicatePhone != null -> error = "Mobile number is already assigned to '${duplicatePhone.name}'."
            openDueParsed == null || openAdvParsed == null -> error = "Enter valid numbers for Opening Due and Opening Advance."
            openDueVal < 0.0 || openAdvVal < 0.0 -> error = "Opening balance and advance cannot be negative."
            openDueVal > 0.0 && openAdvVal > 0.0 -> error = "Enter either Opening Due OR Opening Advance, not both."
            else -> {
                if (draftEnabled) {
                    scope.launch { prefs.clearCustomerDraft(orgId) }
                }
                onSave(
                    CustomerInput(
                        existingId = existing?.id,
                        customerCode = cleanCode,
                        name = name,
                        companyName = companyName,
                        identityTitle = identityTitle,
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
                        autoCreditSmsEnabled = autoCreditSmsEnabled,
                        creditSmsPresetId = creditSmsPresetId,
                        openingBalance = openDueVal,
                        openingAdvance = openAdvVal,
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

        // Essentials (always visible for fast counter customer creation)
        FormSectionCard(
            icon = Icons.Rounded.Person,
            title = "Customer Basics",
            subtitle = "Only name is required — add other details anytime"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NexusInitialAvatar(
                    name = name.ifBlank { "C" },
                    photoPath = photoPath,
                    size = 56.dp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TextButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("customer_pick_photo_button")
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoPath.isBlank()) "Add photo" else "Change photo")
                    }
                    if (photoPath.isNotBlank()) {
                        TextButton(
                            onClick = { photoPath = "" },
                            modifier = Modifier.testTag("customer_remove_photo_button")
                        ) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            NexusTextField(
                value = name,
                onValueChange = { name = it; error = null },
                label = "Full Name *",
                infoText = "Customer's full name or business title shown on bills, Khata ledger, and PDF statements.",
                infoExample = "Rohan Desai",
                inputTestTag = "customer_name_input",
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = phone,
                onValueChange = { phone = it.take(18); error = null },
                label = "Mobile Number",
                placeholder = "Optional",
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
            Text("Segment", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                customerSegments.forEach { seg ->
                    CapsuleFilterChip(label = seg, selected = segment == seg, onClick = { segment = seg })
                }
            }
        }

        // Optional Section 1: Credit & Khata Terms
        val creditSummary = buildString {
            append(if (parsedLimit > 0.0) "Limit $currencySymbol${fmtMoney(parsedLimit)}" else "No credit limit")
            append(" · ${dueDays.ifBlank { "15" }}d terms")
            val discVal = discount.toDoubleOrNull() ?: 0.0
            if (discVal > 0.0) append(" · ${discVal}% off")
        }
        CollapsibleFormSection(
            icon = Icons.Rounded.AccountBalanceWallet,
            title = "Credit & Khata Terms",
            summary = creditSummary,
            badgeText = if ((openingBal.toDoubleOrNull() ?: 0.0) > 0.0 || parsedLimit > 0.0) "Set" else null,
            expanded = showCreditTerms,
            onToggle = { showCreditTerms = !showCreditTerms }
        ) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    NexusTextField(
                        value = openingBal,
                        onValueChange = {
                            openingBal = it
                            if ((it.toDoubleOrNull() ?: 0.0) > 0.0) openingAdvance = "0"
                            error = null
                        },
                        label = "Opening Due ($currencySymbol)",
                        infoText = "Unpaid balance carried over (mutually exclusive with Opening Advance).",
                        infoExample = "1250.00",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    NexusTextField(
                        value = openingAdvance,
                        onValueChange = {
                            openingAdvance = it
                            if ((it.toDoubleOrNull() ?: 0.0) > 0.0) openingBal = "0"
                            error = null
                        },
                        label = "Opening Adv ($currencySymbol)",
                        infoText = "Prepaid advance deposit carried over (mutually exclusive with Opening Due).",
                        infoExample = "500.00",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Text(
                    text = "Opening balance is locked after creation. Post a Khata adjustment entry to correct prior balances.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Optional Section 2: Business, Address & Extra IDs
        val bizFilledCount = listOf(companyName, address, gstin, email, customerCode, identityTitle).count { it.isNotBlank() }
        CollapsibleFormSection(
            icon = Icons.Rounded.Business,
            title = "Business & Address",
            summary = if (bizFilledCount > 0) "$bizFilledCount detail(s) added" else "Company, email, address, GSTIN & code",
            badgeText = if (bizFilledCount > 0) "$bizFilledCount" else null,
            expanded = showBusinessDetails,
            onToggle = { showBusinessDetails = !showBusinessDetails }
        ) {
            NexusTextField(
                value = companyName,
                onValueChange = { companyName = it.take(120) },
                label = "Company / Shop Name",
                infoText = "Where the customer works or their business name. Can be included in SMS using {company}.",
                infoExample = "Apex Textiles",
                inputTestTag = "customer_company_input",
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = email,
                onValueChange = { email = it },
                label = "Email",
                infoText = "Optional email for sending digital receipts and monthly account statements.",
                infoExample = "rohan@example.com",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = address,
                onValueChange = { address = it },
                label = "Billing Address",
                infoText = "Delivery or billing address printed on credit invoices and statements.",
                infoExample = "42 Lakeview Colony",
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = gstin,
                onValueChange = { gstin = it.uppercase().take(20) },
                label = "GSTIN / Tax ID",
                infoText = "Customer's B2B tax ID so they can claim input tax credit on invoices.",
                infoExample = "27AABCU9603R1ZM",
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NexusTextField(
                    value = customerCode,
                    onValueChange = { customerCode = it.uppercase().take(20); error = null },
                    label = "Code (auto)",
                    placeholder = "Auto",
                    infoText = "Optional short reference code. Leave blank to auto-assign CUST-XXXX.",
                    infoExample = "CUST-0042",
                    isError = duplicateCode != null,
                    inputTestTag = "customer_code_input",
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = identityTitle,
                    onValueChange = { identityTitle = it.take(80) },
                    label = "Internal Tag",
                    infoText = "Private label to tell apart similar names. Never sent in any SMS.",
                    infoExample = "Main Rd",
                    inputTestTag = "customer_identity_title_input",
                    modifier = Modifier.weight(1f)
                )
            }
            if (duplicateCode != null) {
                DuplicateWarningBadge(
                    message = "Customer code already used by '${duplicateCode.name}' (${duplicateCode.status.lowercase()})."
                )
            }
        }

        // Optional Section 3: Reminders, SMS & Private Notes
        val prefSummary = buildString {
            append(if (autoCreditSmsEnabled) "Auto SMS on" else "Auto SMS off")
            if (notes.isNotBlank()) append(" · Has notes")
        }
        CollapsibleFormSection(
            icon = Icons.Rounded.Settings,
            title = "Reminders, SMS & Notes",
            summary = prefSummary,
            expanded = showPreferences,
            onToggle = { showPreferences = !showPreferences }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Payment reminders", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "Allow WhatsApp / SMS due balance reminders.",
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
                    Text("Overdue late fees", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "Turn off to exempt this customer from late fees.",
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Auto credit SMS", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        if (automationSettings.autoCreditSmsEnabled) {
                            "Send bill SMS automatically on credit sales."
                        } else {
                            "Enable Auto Credit SMS in Settings to activate."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoCreditSmsEnabled,
                    onCheckedChange = { autoCreditSmsEnabled = it },
                    modifier = Modifier.testTag("customer_auto_credit_sms_switch")
                )
            }
            if (autoCreditSmsEnabled) {
                Text(
                    text = "SMS Template",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CapsuleFilterChip(
                        label = "Default (${automationSettings.resolveCreditSmsPresetLabel(automationSettings.defaultCreditSmsPresetId)})",
                        selected = creditSmsPresetId.isBlank(),
                        onClick = { creditSmsPresetId = "" },
                        modifier = Modifier.testTag("customer_sms_preset_default")
                    )
                    automationSettings.allCreditSmsPresetOptions().forEach { preset ->
                        CapsuleFilterChip(
                            label = preset.label,
                            selected = creditSmsPresetId.equals(preset.id, ignoreCase = true),
                            onClick = { creditSmsPresetId = preset.id },
                            modifier = Modifier.testTag("customer_sms_preset_${preset.id}")
                        )
                    }
                }
                val presetPreview = remember(creditSmsPresetId, automationSettings, shopName, name, companyName, currencySymbol) {
                    automationSettings.renderCreditPurchaseMessage(
                        presetId = creditSmsPresetId,
                        shopName = shopName.ifBlank { "Nexus Mart" },
                        customerName = name.ifBlank { "Customer" },
                        customerCompany = companyName,
                        currencySymbol = currencySymbol,
                        invoiceNo = "INV-1042",
                        billTotal = 900.0,
                        creditAmount = 500.0,
                        totalBalance = 1200.0,
                        dueDateText = "15 Jan 2027",
                        upiLink = if (automationSettings.hasValidUpi) "upi://pay?pa=${automationSettings.upiVpa}&am=1200.00" else ""
                    )
                }
                Surface(
                    shape = RoundedCornerShape(NexusRadius.md),
                    color = LocalNexusSemanticColors.current.tonalSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = presetPreview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            NexusTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Private Notes",
                infoText = "Internal reminders like preferred delivery hours or contact person.",
                infoExample = "Pays every Friday via UPI",
                singleLine = false,
                maxLines = 3,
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
fun CreditAdjustmentDialog(
    customer: CustomerEntity,
    onSubmit: (entryType: String, isDebit: Boolean, amount: Double, note: String) -> Unit,
    onDismiss: () -> Unit,
    onSubmitWithMode: ((entryType: String, isDebit: Boolean, amount: Double, note: String, paymentMode: String) -> Unit)? = null
) {
    var isDebit by remember { mutableStateOf(false) }
    var entryType by remember { mutableStateOf("ADJUSTMENT") }
    var paymentMode by remember { mutableStateOf("ADJUST") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    NexusFormDialog(
        title = "Adjust Ledger",
        subtitle = customer.name,
        icon = Icons.Rounded.AccountBalanceWallet,
        confirmLabel = "Add Entry",
        errorMessage = error,
        onConfirm = {
            val amt = amount.toDoubleOrNull()
            when {
                amt == null || amt <= 0.0 -> error = "Enter a valid amount."
                note.trim().length < 3 -> error = "Enter a short reason for the audit log."
                else -> {
                    if (onSubmitWithMode != null) {
                        onSubmitWithMode(entryType, isDebit, amt, note, paymentMode)
                    } else {
                        onSubmit(entryType, isDebit, amt, note)
                    }
                }
            }
        },
        onDismiss = onDismiss
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            CapsuleFilterChip(
                label = "Credit (-)",
                selected = entryType == "ADJUSTMENT" && !isDebit,
                onClick = { entryType = "ADJUSTMENT"; isDebit = false; paymentMode = "ADJUST" }
            )
            CapsuleFilterChip(
                label = "Debit (+)",
                selected = entryType == "ADJUSTMENT" && isDebit,
                onClick = { entryType = "ADJUSTMENT"; isDebit = true; paymentMode = "ADJUST" }
            )
            CapsuleFilterChip(
                label = "Refund (-)",
                selected = entryType == "REFUND",
                onClick = { entryType = "REFUND"; isDebit = false; paymentMode = "CREDIT_NOTE" }
            )
        }
        Text("Settlement Mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            val modes = if (entryType == "REFUND") {
                listOf("CREDIT_NOTE", "CASH", "UPI", "BANK", "CARD")
            } else {
                listOf("ADJUST", "CASH", "UPI", "BANK")
            }
            modes.forEach { m ->
                CapsuleFilterChip(
                    label = m.replace("_", " "),
                    selected = paymentMode == m,
                    onClick = { paymentMode = m }
                )
            }
        }
        NexusTextField(
            value = amount,
            onValueChange = { amount = it; error = null },
            label = "Amount *",
            infoText = "Adjustment amount applied according to the type selected above.",
            infoExample = "250.00",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        NexusTextField(
            value = note,
            onValueChange = { note = it; error = null },
            label = "Reason *",
            placeholder = "Saved in audit log",
            infoText = "Required explanation stored permanently with your staff name and timestamp.",
            infoExample = "Goodwill discount approved by owner",
            modifier = Modifier.fillMaxWidth()
        )
    }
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
    onOpenAttachedBill: (CreditLedgerEntity) -> Unit = {},
    shopName: String = "",
    automationSettings: AutomationSettings = AutomationSettings(),
    onUpdateCreditSmsPrefs: (autoSmsEnabled: Boolean, presetId: String) -> Unit = { _, _ -> },
    onOpenTimeline: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantics = LocalNexusSemanticColors.current
    val rawEntries by ledgerFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    // Sort strictly chronologically oldest -> newest so chat bubbles read naturally top -> bottom
    val entriesWithRunningBalance = remember(rawEntries) {
        val sorted = rawEntries.sortedWith(compareBy<CreditLedgerEntity> { it.createdAtMs }.thenBy { it.id })
        var running = 0.0
        sorted.map { e ->
            running += (e.debit - e.credit)
            e to running
        }
    }
    val balance = entriesWithRunningBalance.lastOrNull()?.second ?: 0.0
    val ageing = remember(rawEntries) { CreditAgeingCalculator.compute(rawEntries.sortedBy { it.createdAtMs }) }

    val listItems: List<LedgerTimelineItem<CreditLedgerEntity>> = remember(entriesWithRunningBalance, currencySymbol) {
        buildList {
            var idx = 0
            while (idx < entriesWithRunningBalance.size) {
                val hdr = formatLedgerDateHeader(entriesWithRunningBalance[idx].first.createdAtMs)
                val dayStart = idx
                var dayDebit = 0.0
                var dayCredit = 0.0
                while (idx < entriesWithRunningBalance.size &&
                    formatLedgerDateHeader(entriesWithRunningBalance[idx].first.createdAtMs) == hdr
                ) {
                    val entry = entriesWithRunningBalance[idx].first
                    dayDebit += entry.debit
                    dayCredit += entry.credit
                    idx++
                }
                val dayNet = dayDebit - dayCredit
                val summaryText = when {
                    dayDebit > 0.01 && dayCredit > 0.01 ->
                        "+${NexusFormatters.formatMoneyWhole(currencySymbol, dayDebit)} / −${NexusFormatters.formatMoneyWhole(currencySymbol, dayCredit)}"
                    dayDebit > 0.01 -> "Debit +${NexusFormatters.formatMoneyWhole(currencySymbol, dayDebit)}"
                    dayCredit > 0.01 -> "Paid −${NexusFormatters.formatMoneyWhole(currencySymbol, dayCredit)}"
                    else -> null
                }
                val summaryKind = when {
                    dayNet > 0.01 -> MoneyKind.EXPENSE
                    dayNet < -0.01 -> MoneyKind.INCOME
                    else -> MoneyKind.DEFAULT
                }
                add(LedgerTimelineItem.DateHeader(hdr, summaryText = summaryText, summaryKind = summaryKind))
                for (j in dayStart until idx) {
                    val (entry, running) = entriesWithRunningBalance[j]
                    add(LedgerTimelineItem.Entry(key = entry.id, item = entry, runningBalance = running))
                }
            }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(listItems.size) {
        if (listItems.isNotEmpty()) {
            listState.scrollToItem(listItems.lastIndex)
        }
    }

    var menuExpanded by remember { mutableStateOf(false) }
    var reverseTarget by remember { mutableStateOf<CreditLedgerEntity?>(null) }
    var reverseReason by remember { mutableStateOf("") }
    var viewingPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showCreditSmsDialog by remember { mutableStateOf(false) }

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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("customer_chat_ledger_screen")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Chat-style sticky top app bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(onClick = onDismiss, modifier = Modifier.testTag("customer_chat_back_button")) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Khata")
                            }
                            NexusInitialAvatar(name = customer.name, photoPath = customer.photoPath, size = 42.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = customer.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (customer.identityTitle.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = customer.identityTitle,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                                    .testTag("customer_chat_identity_badge")
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = listOfNotNull(
                                        customer.companyName.takeIf { it.isNotBlank() },
                                        customer.phone.takeIf { it.isNotBlank() },
                                        customer.customerCode,
                                        customer.segment
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 2.dp)) {
                                Text(
                                    text = when {
                                        balance > 0.01 -> "Due"
                                        balance < -0.01 -> "Advance"
                                        else -> "Settled"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                MoneyAmountText(
                                    amount = kotlin.math.abs(balance),
                                    currencySymbol = currencySymbol,
                                    kind = when {
                                        balance > 0.01 -> MoneyKind.EXPENSE
                                        balance < -0.01 -> MoneyKind.INCOME
                                        else -> MoneyKind.DEFAULT
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            if (onOpenTimeline != null) {
                                IconButton(
                                    onClick = onOpenTimeline,
                                    modifier = Modifier.testTag("customer_chat_timeline_button")
                                ) {
                                    Icon(
                                        androidx.compose.material.icons.Icons.Rounded.History,
                                        contentDescription = "Notes & follow-ups",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showCreditSmsDialog = true },
                                modifier = Modifier.testTag("customer_chat_sms_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Sms,
                                    contentDescription = "Credit SMS settings",
                                    tint = if (customer.autoCreditSmsEnabled && automationSettings.autoCreditSmsEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.testTag("customer_chat_more_button")) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "More actions")
                                }
                                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Export PDF Statement") },
                                        leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                                        onClick = { menuExpanded = false; onExportPdfClick() }
                                    )
                                    if (balance > 0.01) {
                                        DropdownMenuItem(
                                            text = { Text("Send Payment Reminder") },
                                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                            onClick = { menuExpanded = false; onShareReminderClick(balance) }
                                        )
                                        if (canOverride) {
                                            DropdownMenuItem(
                                                text = { Text("Overdue Late Fee") },
                                                leadingIcon = { Icon(Icons.Rounded.Gavel, contentDescription = null) },
                                                onClick = { menuExpanded = false; onOverdueChargeClick() }
                                            )
                                        }
                                    }
                                    if (canOverride) {
                                        DropdownMenuItem(
                                            text = { Text("Manual Adjustment / Refund") },
                                            leadingIcon = { Icon(Icons.Rounded.AddCard, contentDescription = null) },
                                            onClick = { menuExpanded = false; onAdjustClick() }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Change Customer Photo") },
                                        leadingIcon = { Icon(Icons.Rounded.PhotoCamera, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            profilePhotoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Credit SMS & Preset") },
                                        leadingIcon = { Icon(Icons.Rounded.Sms, contentDescription = null) },
                                        onClick = { menuExpanded = false; showCreditSmsDialog = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Edit Customer") },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                        onClick = { menuExpanded = false; onEditClick() }
                                    )
                                    if (canOverride) {
                                        DropdownMenuItem(
                                            text = { Text("Archive Customer", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                            onClick = { menuExpanded = false; onArchiveClick() }
                                        )
                                    }
                                }
                            }
                        }

                        // Compact ageing & limit strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "0–30d ${fmtLedgerMoney(currencySymbol, ageing.days0To30)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "31–60d ${fmtLedgerMoney(currencySymbol, ageing.days31To60)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "61–90d ${fmtLedgerMoney(currencySymbol, ageing.days61To90)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = if (ageing.days61To90 > 0) semantics.warning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "90+d ${fmtLedgerMoney(currencySymbol, ageing.days90Plus)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = if (ageing.days90Plus > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (customer.creditLimit > 0.0) {
                                Text(
                                    text = "Limit ${fmtLedgerMoney(currencySymbol, customer.creditLimit)}",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            val resolvedPreset = automationSettings.resolveCreditSmsPresetOption(customer.creditSmsPresetId)
                            Text(
                                text = if (!customer.autoCreditSmsEnabled) {
                                    "Auto-SMS: Off"
                                } else if (!automationSettings.autoCreditSmsEnabled) {
                                    "SMS: ${resolvedPreset.label} (global off)"
                                } else {
                                    "Auto-SMS: ${resolvedPreset.label}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (customer.autoCreditSmsEnabled && automationSettings.autoCreditSmsEnabled) {
                                    semantics.success
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        HorizontalDivider(color = semantics.borderSubtle)
                    }
                }

                // Message-like chronological timeline
                if (listItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                            Text(
                                text = "No transactions yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Record a manual Debit or Credit below, or bill this customer on Credit in POS to see receipts here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("customer_chat_ledger_list"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = listItems,
                            key = { it.key }
                        ) { timelineItem ->
                            when (timelineItem) {
                                is LedgerTimelineItem.DateHeader -> LedgerChatDateChip(
                                    label = timelineItem.label,
                                    summaryText = timelineItem.summaryText,
                                    summaryKind = timelineItem.summaryKind
                                )
                                is LedgerTimelineItem.Entry -> {
                                    val entry = timelineItem.item
                                    val runBal = timelineItem.runningBalance
                                    val isDebit = entry.debit > 0.0
                                    val hasBillRef = entry.billSaleId.isNotBlank() ||
                                        entry.billInvoiceNo.isNotBlank() ||
                                        (entry.entryType == "SALE_CREDIT" && entry.refId.contains("-")) ||
                                        (entry.entryType == "REFUND" && entry.refId.contains("-"))
                                    val billLabel = when {
                                        entry.billInvoiceNo.isNotBlank() -> "POS Bill ${entry.billInvoiceNo}"
                                        hasBillRef -> "POS Bill ${entry.refId}"
                                        else -> ""
                                    }
                                    LedgerChatBubble(
                                        isDebit = isDebit,
                                        alignEnd = isDebit, // You Gave / Debit on right, You Got / Credit on left
                                        entryTypeLabel = when (entry.entryType) {
                                            "SALE_CREDIT" -> "Sale Credit"
                                            "PAYMENT" -> "Payment"
                                            "ADVANCE" -> "Advance"
                                            "REFUND" -> "Return"
                                            "OVERDUE_CHARGE" -> "Late Fee"
                                            "ADJUSTMENT" -> "Adjustment"
                                            "OPENING" -> "Opening"
                                            "REVERSAL" -> "Reversal"
                                            else -> entry.entryType.replace("_", " ")
                                        },
                                        paymentMode = entry.paymentMode,
                                        amount = if (isDebit) entry.debit else entry.credit,
                                        runningBalanceAfter = runBal,
                                        runningBalancePrefix = "Bal",
                                        note = entry.note,
                                        employeeName = entry.employeeName,
                                        createdAtMs = entry.createdAtMs,
                                        currencySymbol = currencySymbol,
                                        attachedBillLabel = billLabel,
                                        attachedBillSubtext = "Tap to open receipt & QR",
                                        onOpenAttachedBill = if (hasBillRef) {
                                            { onOpenAttachedBill(entry) }
                                        } else null,
                                        attachmentPath = entry.attachmentPath,
                                        attachmentLabel = entry.attachmentLabel,
                                        onOpenAttachmentPhoto = if (entry.attachmentPath.isNotBlank()) {
                                            { viewingPhoto = entry.attachmentPath to entry.attachmentLabel }
                                        } else null,
                                        onReverseClick = if (canOverride && entry.entryType != "REVERSAL") {
                                            { reverseReason = ""; reverseTarget = entry }
                                        } else null,
                                        testTag = "customer_ledger_bubble_${entry.entryType.lowercase()}"
                                    )
                                }
                            }
                        }
                    }
                }

                // Sticky bottom chat-like action bar (Debit / Credit)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onCreditSaleClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantics.expense,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(NexusRadius.md),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("customer_chat_add_debit_button")
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("You Gave (Debit)", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = onPaymentClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantics.income,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(NexusRadius.md),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("customer_chat_add_credit_button")
                        ) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("You Got (Credit)", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    viewingPhoto?.let { (path, label) ->
        LedgerAttachmentViewerDialog(
            path = path,
            label = label,
            onDismiss = { viewingPhoto = null }
        )
    }

    if (showCreditSmsDialog) {
        CustomerCreditSmsDialog(
            customer = customer,
            shopName = shopName,
            currencySymbol = currencySymbol,
            settings = automationSettings,
            onSave = onUpdateCreditSmsPrefs,
            onDismiss = { showCreditSmsDialog = false }
        )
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

private fun fmtMoney(value: Double): String =
    com.example.core.util.NexusFormatters.formatDecimal2(value)
