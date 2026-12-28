package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.FloatingLabelCeramicField
import com.example.ui.components.NexusBrandMark
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.components.ThermalReceiptPaperCard
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.NexusSpacing

private data class StoreCategoryOption(
    val code: String,
    val label: String,
    val icon: ImageVector
)

private val storeCategories = listOf(
    StoreCategoryOption("CAFE", "Cafe", Icons.Rounded.LocalCafe),
    StoreCategoryOption("BAKERY", "Bakery", Icons.Rounded.BakeryDining),
    StoreCategoryOption("RESTAURANT", "Restaurant", Icons.Rounded.Restaurant),
    StoreCategoryOption("GROCERY", "Grocery", Icons.Rounded.LocalGroceryStore),
    StoreCategoryOption("SUPERMARKET", "Supermarket", Icons.Rounded.ShoppingBasket),
    StoreCategoryOption("GARMENTS", "Garments", Icons.Rounded.Checkroom),
    StoreCategoryOption("ELECTRONICS", "Electronics", Icons.Rounded.Devices),
    StoreCategoryOption("PHARMACY", "Pharmacy", Icons.Rounded.LocalPharmacy),
    StoreCategoryOption("WHOLESALE", "Wholesale", Icons.Rounded.LocalShipping),
    StoreCategoryOption("GENERAL", "General", Icons.Rounded.Storefront)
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
        ownerPin: String,
        enablePinLock: Boolean
    ) -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val reducedMotion = rememberReducedMotion()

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
    var enablePinLock by remember { mutableStateOf(false) }
    var ownerPin by remember { mutableStateOf("") }
    var showOptionalDetails by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val currencySymbol = remember(currencyCode) {
        when (currencyCode) {
            "INR" -> "₹"
            "USD" -> "$"
            "EUR" -> "€"
            "GBP" -> "£"
            "AED" -> "AED "
            else -> "$currencyCode "
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NexusSpacing.md, vertical = NexusSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(NexusSpacing.md)
        ) {
            // Minimal, modern header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(0, reducedMotion),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                NexusBrandMark(
                    size = 46.dp,
                    cornerRadius = 14.dp,
                    border = BorderStroke(1.dp, semantics.borderSubtle),
                    shadowElevation = 2.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.setup_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = ownerEmail.ifBlank { "Offline local store · edit details anytime" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Card 1: Essential Store Basics
            Surface(
                shape = RoundedCornerShape(NexusRadius.xl),
                color = semantics.cardElevated,
                shadowElevation = NexusElevation.card,
                border = BorderStroke(1.dp, semantics.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(1, reducedMotion)
            ) {
                Column(
                    modifier = Modifier.padding(NexusSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Store essentials",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    FloatingLabelCeramicField(
                        value = businessName,
                        onValueChange = { businessName = it; validationError = null },
                        label = stringResource(R.string.setup_business_name),
                        leadingIcon = Icons.Rounded.Business,
                        isValid = businessName.trim().length >= 2,
                        testTag = "setup_business_name_input"
                    )

                    FloatingLabelCeramicField(
                        value = ownerName,
                        onValueChange = { ownerName = it; validationError = null },
                        label = stringResource(R.string.setup_owner_name),
                        leadingIcon = Icons.Rounded.Person,
                        isValid = ownerName.trim().length >= 2
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.setup_business_type),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            storeCategories.forEach { cat ->
                                val selected = businessType == cat.code
                                val bgCol by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.primary else semantics.inputResting,
                                    animationSpec = tween(150),
                                    label = "cat_bg"
                                )
                                val fgCol by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    animationSpec = tween(150),
                                    label = "cat_fg"
                                )
                                Surface(
                                    onClick = { businessType = cat.code },
                                    shape = RoundedCornerShape(NexusRadius.sm),
                                    color = bgCol,
                                    border = if (selected) null else BorderStroke(1.dp, semantics.borderSubtle.copy(alpha = 0.8f)),
                                    modifier = Modifier.defaultMinSize(minWidth = 76.dp, minHeight = 58.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = cat.icon,
                                            contentDescription = null,
                                            tint = fgCol,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = cat.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = fgCol,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setup_currency),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                currencies.forEach { cur ->
                                    SetupOptionPill(
                                        label = cur,
                                        selected = currencyCode == cur,
                                        onClick = { currencyCode = cur }
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.setup_tax_scheme),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            taxSchemes.forEach { scheme ->
                                SetupOptionPill(
                                    label = scheme.replace("_", " "),
                                    selected = taxScheme == scheme,
                                    onClick = { taxScheme = scheme }
                                )
                            }
                        }
                    }
                }
            }

            // Card 2: Optional App Lock & Staff PIN
            Surface(
                shape = RoundedCornerShape(NexusRadius.xl),
                color = semantics.cardElevated,
                shadowElevation = NexusElevation.card,
                border = BorderStroke(1.dp, semantics.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(2, reducedMotion)
            ) {
                Column(
                    modifier = Modifier.padding(NexusSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(NexusRadius.sm),
                            color = if (enablePinLock) MaterialTheme.colorScheme.primaryContainer
                            else semantics.inputResting,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (enablePinLock) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App Lock (Staff PIN)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (enablePinLock) "Require a PIN when opening or locking the app"
                                else "Optional · open directly without a PIN",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enablePinLock,
                            onCheckedChange = {
                                enablePinLock = it
                                validationError = null
                            },
                            modifier = Modifier.testTag("setup_pin_lock_switch")
                        )
                    }

                    AnimatedVisibility(visible = enablePinLock) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))
                            Spacer(Modifier.height(2.dp))
                            NexusTextField(
                                value = ownerPin,
                                onValueChange = {
                                    if (it.length <= 6 && it.all(Char::isDigit)) {
                                        ownerPin = it
                                        validationError = null
                                    }
                                },
                                label = stringResource(R.string.setup_owner_pin),
                                infoText = "Set a 4 to 6 digit numeric PIN to unlock the app and protect owner actions.",
                                infoExample = "2580",
                                leadingIcon = Icons.Rounded.Pin,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                supportingText = if (ownerPin.length in 4..6) {
                                    "PIN ready (${ownerPin.length} digits). You can change or turn off lock in Settings."
                                } else {
                                    "Enter 4 to 6 digits to turn on app lock."
                                },
                                inputTestTag = "setup_owner_pin_input",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Card 3: Progressive disclosure for optional branch/receipt/tax ID details
            Surface(
                shape = RoundedCornerShape(NexusRadius.xl),
                color = semantics.cardElevated,
                border = BorderStroke(1.dp, semantics.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(3, reducedMotion)
            ) {
                Column {
                    Surface(
                        onClick = { showOptionalDetails = !showOptionalDetails },
                        color = semantics.cardElevated,
                        shape = RoundedCornerShape(NexusRadius.xl),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("setup_optional_details_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = NexusSpacing.lg, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Receipt & branch details",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Optional · Tax ID, phone, address, live receipt preview",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (showOptionalDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showOptionalDetails) "Collapse details" else "Expand details",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(visible = showOptionalDetails) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = NexusSpacing.lg,
                                    end = NexusSpacing.lg,
                                    bottom = NexusSpacing.lg
                                ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HorizontalDivider(color = semantics.borderSubtle.copy(alpha = 0.7f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FloatingLabelCeramicField(
                                    value = branchName,
                                    onValueChange = { branchName = it; validationError = null },
                                    label = stringResource(R.string.setup_branch_name),
                                    leadingIcon = Icons.Rounded.Storefront,
                                    isValid = branchName.trim().length >= 2,
                                    modifier = Modifier.weight(1.4f)
                                )
                                FloatingLabelCeramicField(
                                    value = branchCode,
                                    onValueChange = { branchCode = it.uppercase().take(12); validationError = null },
                                    label = stringResource(R.string.setup_branch_code),
                                    leadingIcon = Icons.Rounded.Badge,
                                    isValid = branchCode.trim().length >= 2,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            FloatingLabelCeramicField(
                                value = gstin,
                                onValueChange = { gstin = it.uppercase().take(32) },
                                label = stringResource(R.string.setup_gstin),
                                leadingIcon = Icons.Rounded.ReceiptLong
                            )
                            FloatingLabelCeramicField(
                                value = phone,
                                onValueChange = { phone = it.take(18) },
                                label = stringResource(R.string.setup_phone),
                                leadingIcon = Icons.Rounded.Phone,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                            )
                            FloatingLabelCeramicField(
                                value = address,
                                onValueChange = { address = it.take(250) },
                                label = stringResource(R.string.setup_address),
                                leadingIcon = Icons.Rounded.LocationOn,
                                singleLine = false
                            )

                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "RECEIPT PREVIEW",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val previewStoreName = businessName.trim().ifBlank { "Your Store Name" }.uppercase()
                            val previewMeta = buildString {
                                append(branchName.trim().ifBlank { "Main Store" })
                                append(" (")
                                append(branchCode.trim().ifBlank { "BR01" })
                                append(")")
                                if (phone.isNotBlank()) append("\nTel: ${phone.trim()}")
                                if (gstin.isNotBlank()) append("\n$taxScheme ID: ${gstin.trim()}")
                                if (address.isNotBlank()) append("\n${address.trim().take(60)}")
                            }
                            val previewBody = buildString {
                                append("Sample Item x1      ${currencySymbol}120.00\n")
                                append("----------------------------\n")
                                append("Tax ($taxScheme)         ${currencySymbol}0.00\n")
                                append("TOTAL               ${currencySymbol}120.00")
                            }
                            ThermalReceiptPaperCard(
                                receiptText = previewBody,
                                badgeText = businessType,
                                title = previewStoreName,
                                subtitle = previewMeta,
                                testTag = "setup_live_receipt_preview"
                            )
                        }
                    }
                }
            }

            val shownError = validationError ?: errorBanner
            AnimatedVisibility(visible = shownError != null) {
                Surface(
                    shape = RoundedCornerShape(NexusRadius.sm),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = shownError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            NexusPrimaryButton(
                text = stringResource(R.string.setup_complete_cta),
                loading = isBusy,
                leadingIcon = Icons.Rounded.RocketLaunch,
                onClick = {
                    val safeBranchName = branchName.trim().ifBlank { "Main Store" }
                    val safeBranchCode = branchCode.trim().ifBlank { "BR01" }
                    when {
                        businessName.trim().length < 2 -> validationError = "Enter your store name to continue."
                        ownerName.trim().length < 2 -> validationError = "Enter the owner's name."
                        safeBranchName.length < 2 -> validationError = "Enter a valid branch name."
                        safeBranchCode.length < 2 -> validationError = "Branch code must be at least 2 characters."
                        enablePinLock && ownerPin.length !in 4..6 -> validationError = "Enter a 4–6 digit PIN or turn off App Lock."
                        else -> onSubmit(
                            businessName,
                            businessType,
                            safeBranchName,
                            safeBranchCode,
                            currencyCode,
                            taxScheme,
                            gstin,
                            phone,
                            address,
                            ownerName,
                            if (enablePinLock) ownerPin else "",
                            enablePinLock
                        )
                    }
                },
                height = 54.dp,
                modifier = Modifier.testTag("setup_submit_button")
            )

            Text(
                text = "You can update store details and app lock anytime in Settings",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SetupOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(NexusRadius.pill),
        color = if (selected) MaterialTheme.colorScheme.primary else semantics.inputResting,
        border = if (selected) null else BorderStroke(1.dp, semantics.borderSubtle.copy(alpha = 0.8f)),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
