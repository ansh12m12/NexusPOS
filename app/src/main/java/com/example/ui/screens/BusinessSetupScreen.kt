package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField

private val storeCategories = listOf(
    "GROCERY" to "Grocery",
    "SUPERMARKET" to "Supermarket",
    "GARMENTS" to "Garments",
    "ELECTRONICS" to "Electronics",
    "PHARMACY" to "Pharmacy",
    "WHOLESALE" to "Wholesale",
    "GENERAL" to "General"
)

private val taxSchemes = listOf("GST", "VAT", "SALES_TAX", "NONE")
private val currencies = listOf("INR", "USD", "EUR", "GBP", "AED")

@Composable
fun BusinessSetupScreen(
    ownerEmail: String,
    defaultOwnerName: String,
    isBusy: Boolean,
    errorBanner: String?,
    onSubmit: (
        businessName: String,
        businessType: String,
        branchName: String,
        branchCode: String,
        currencyCode: String,
        taxScheme: String,
        gstin: String,
        phone: String,
        address: String,
        ownerName: String,
        ownerPin: String
    ) -> Unit
) {
    var businessName by remember { mutableStateOf("") }
    var businessType by remember { mutableStateOf("GROCERY") }
    var branchName by remember { mutableStateOf("Main Store") }
    var branchCode by remember { mutableStateOf("BR01") }
    var currencyCode by remember { mutableStateOf("INR") }
    var taxScheme by remember { mutableStateOf("GST") }
    var gstin by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf(defaultOwnerName.ifBlank { "Owner" }) }
    var ownerPin by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineSmall)
                    Text(ownerEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Text(
                text = stringResource(R.string.setup_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            NexusTextField(
                value = businessName,
                onValueChange = { businessName = it; validationError = null },
                label = stringResource(R.string.setup_business_name),
                infoText = "Your official shop or restaurant name. It appears at the top of invoices, PDF statements, and the dashboard.",
                infoExample = "Sharma Fresh Mart",
                leadingIcon = Icons.Rounded.Business,
                inputTestTag = "setup_business_name_input",
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.setup_business_type), style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    storeCategories.forEach { (code, label) ->
                        FilterChip(
                            selected = businessType == code,
                            onClick = { businessType = code },
                            label = { Text(label) }
                        )
                    }
                }
            }

            NexusTextField(
                value = branchName,
                onValueChange = { branchName = it },
                label = stringResource(R.string.setup_branch_name),
                infoText = "Friendly name of your primary counter or store location. Helpful if you later add more branches.",
                infoExample = "Main Store - MG Road",
                leadingIcon = Icons.Rounded.Storefront,
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = branchCode,
                onValueChange = { branchCode = it.uppercase().take(12) },
                label = stringResource(R.string.setup_branch_code),
                infoText = "Short uppercase identifier (2–12 characters) used in invoice numbers, transfers, and reports.",
                infoExample = "BR01",
                leadingIcon = Icons.Rounded.Badge,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.setup_tax_scheme), style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    taxSchemes.forEach { scheme ->
                        FilterChip(
                            selected = taxScheme == scheme,
                            onClick = { taxScheme = scheme },
                            label = { Text(scheme.replace("_", " ")) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.setup_currency), style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currencies.forEach { cur ->
                        FilterChip(
                            selected = currencyCode == cur,
                            onClick = { currencyCode = cur },
                            label = { Text(cur) }
                        )
                    }
                }
            }

            NexusTextField(
                value = gstin,
                onValueChange = { gstin = it.uppercase().take(32) },
                label = stringResource(R.string.setup_gstin),
                infoText = "Optional business tax registration ID (GSTIN/VAT/EIN). Printed on tax invoices when filled in.",
                infoExample = "27ABCDE1234F1Z5",
                leadingIcon = Icons.Rounded.ReceiptLong,
                modifier = Modifier.fillMaxWidth()
            )
            NexusTextField(
                value = phone,
                onValueChange = { phone = it.take(18) },
                label = stringResource(R.string.setup_phone),
                infoText = "Store contact number printed on receipts and WhatsApp/SMS payment reminders.",
                infoExample = "+91 98765 43210",
                leadingIcon = Icons.Rounded.Phone,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            NexusTextField(
                value = address,
                onValueChange = { address = it.take(250) },
                label = stringResource(R.string.setup_address),
                infoText = "Full shop address shown on printed invoices, PDF statements, and purchase orders.",
                infoExample = "12 Market Lane, Near City Plaza",
                leadingIcon = Icons.Rounded.LocationOn,
                singleLine = false,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Owner Counter Security", style = MaterialTheme.typography.titleMedium)
                    }
                    NexusTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = stringResource(R.string.setup_owner_name),
                        infoText = "Your display name on invoices, shift logs, and the immutable audit trail.",
                        infoExample = "Aarav Sharma",
                        leadingIcon = Icons.Rounded.Person,
                        modifier = Modifier.fillMaxWidth()
                    )
                    NexusTextField(
                        value = ownerPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { ownerPin = it; validationError = null } },
                        label = stringResource(R.string.setup_owner_pin),
                        infoText = "Create a secret 4 to 6 digit numeric PIN to unlock Owner mode and approve restricted overrides like refunds or cost edits.",
                        infoExample = "2580",
                        leadingIcon = Icons.Rounded.Pin,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        supportingText = "Stored locally as salted PBKDF2-HMAC-SHA256 hash.",
                        inputTestTag = "setup_owner_pin_input",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            val shownError = validationError ?: errorBanner
            if (shownError != null) {
                Text(
                    text = shownError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(4.dp))
            NexusPrimaryButton(
                text = stringResource(R.string.setup_complete_cta),
                loading = isBusy,
                leadingIcon = Icons.Rounded.RocketLaunch,
                onClick = {
                    when {
                        businessName.trim().length < 2 -> validationError = "Enter a valid business name."
                        branchName.trim().length < 2 -> validationError = "Enter a branch name."
                        branchCode.trim().length < 2 -> validationError = "Branch code must be at least 2 characters."
                        ownerName.trim().length < 2 -> validationError = "Enter the owner's display name."
                        ownerPin.length !in 4..6 -> validationError = "Create a 4–6 digit PIN to lock/unlock the counter."
                        else -> onSubmit(
                            businessName,
                            businessType,
                            branchName,
                            branchCode,
                            currencyCode,
                            taxScheme,
                            gstin,
                            phone,
                            address,
                            ownerName,
                            ownerPin
                        )
                    }
                },
                height = 54.dp,
                modifier = Modifier.testTag("setup_submit_button")
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
