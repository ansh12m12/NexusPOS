package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.ui.components.AsyncBrandedArtwork
import com.example.ui.components.FloatingLabelCeramicField
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.components.ThermalReceiptPaperCard
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.LocalNexusSemanticColors

private data class StoreCategoryOption(
    val code: String,
    val label: String,
    val icon: ImageVector
)

private val storeCategories = listOf(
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
        ownerPin: String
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
    var ownerPin by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val step1Ready = businessName.trim().length >= 2 && branchName.trim().length >= 2 && branchCode.trim().length >= 2
    val step3Ready = ownerName.trim().length >= 2 && ownerPin.length in 4..6
    val completedSteps = (if (step1Ready) 1 else 0) + 1 + (if (step3Ready) 1 else 0)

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

    Box(modifier = Modifier.fillMaxSize()) {
        // Warm ceramic ambient background
        val primary = MaterialTheme.colorScheme.primary
        val primaryContainer = MaterialTheme.colorScheme.primaryContainer
        val bg = MaterialTheme.colorScheme.background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            primaryContainer.copy(alpha = 0.24f),
                            bg,
                            bg
                        )
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = primary.copy(alpha = 0.05f),
                    radius = size.minDimension * 0.56f,
                    center = Offset(size.width * 0.94f, size.height * 0.04f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Editorial Store Setup Hero Banner
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = semantics.cardElevated,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, semantics.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(0, reducedMotion)
                ) {
                    Box {
                        AsyncBrandedArtwork(
                            drawableRes = R.drawable.img_setup_header_1798258346072,
                            contentDescription = "Storefront setup banner",
                            aspectRatio = 16f / 7.5f,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.12f),
                                            Color.Black.copy(alpha = 0.62f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.92f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = ownerEmail.ifBlank { "New Store Account" },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.setup_title),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = stringResource(R.string.setup_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Live 3-section progress indicator strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(1, reducedMotion),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SetupProgressPill(
                        number = "1",
                        label = "Store",
                        done = step1Ready,
                        modifier = Modifier.weight(1f)
                    )
                    SetupProgressPill(
                        number = "2",
                        label = "Tax & Info",
                        done = true,
                        modifier = Modifier.weight(1f)
                    )
                    SetupProgressPill(
                        number = "3",
                        label = "Security",
                        done = step3Ready,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Section 1: Store Identity
                SetupSectionCard(
                    stepNumber = "01",
                    title = "Store Identity",
                    subtitle = "Choose your shop name, branch, and business type",
                    modifier = Modifier.staggeredEntrance(2, reducedMotion)
                ) {
                    FloatingLabelCeramicField(
                        value = businessName,
                        onValueChange = { businessName = it; validationError = null },
                        label = stringResource(R.string.setup_business_name),
                        leadingIcon = Icons.Rounded.Business,
                        isValid = businessName.trim().length >= 2,
                        testTag = "setup_business_name_input"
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
                                    animationSpec = tween(160),
                                    label = "cat_bg"
                                )
                                val fgCol by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    animationSpec = tween(160),
                                    label = "cat_fg"
                                )
                                Surface(
                                    onClick = { businessType = cat.code },
                                    shape = RoundedCornerShape(14.dp),
                                    color = bgCol,
                                    border = if (selected) null else BorderStroke(1.dp, semantics.borderSubtle.copy(alpha = 0.7f)),
                                    modifier = Modifier.defaultMinSize(minWidth = 82.dp, minHeight = 64.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = cat.icon,
                                            contentDescription = null,
                                            tint = fgCol,
                                            modifier = Modifier.size(20.dp)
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FloatingLabelCeramicField(
                            value = branchName,
                            onValueChange = { branchName = it; validationError = null },
                            label = stringResource(R.string.setup_branch_name),
                            leadingIcon = Icons.Rounded.Storefront,
                            isValid = branchName.trim().length >= 2,
                            modifier = Modifier.weight(1.45f)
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
                }

                // Section 2: Tax, Currency & Contact
                SetupSectionCard(
                    stepNumber = "02",
                    title = "Tax, Currency & Receipt Info",
                    subtitle = "Used automatically on bills, PDFs, and WhatsApp reminders",
                    modifier = Modifier.staggeredEntrance(3, reducedMotion)
                ) {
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.setup_currency),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                }

                // Section 3: Owner Security & PIN
                SetupSectionCard(
                    stepNumber = "03",
                    title = "Owner Counter Security",
                    subtitle = "Protects refunds, cost prices, and admin overrides",
                    modifier = Modifier.staggeredEntrance(4, reducedMotion)
                ) {
                    FloatingLabelCeramicField(
                        value = ownerName,
                        onValueChange = { ownerName = it; validationError = null },
                        label = stringResource(R.string.setup_owner_name),
                        leadingIcon = Icons.Rounded.Person,
                        isValid = ownerName.trim().length >= 2
                    )
                    NexusTextField(
                        value = ownerPin,
                        onValueChange = {
                            if (it.length <= 6 && it.all(Char::isDigit)) {
                                ownerPin = it
                                validationError = null
                            }
                        },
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = semantics.success,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (ownerPin.length in 4..6) "PIN strength ready (${ownerPin.length} digits)"
                            else "Enter 4–6 digits to lock your owner controls",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ownerPin.length in 4..6) semantics.success else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live miniature thermal receipt preview!
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "LIVE RECEIPT PREVIEW",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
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

                val shownError = validationError ?: errorBanner
                AnimatedVisibility(visible = shownError != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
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
                    height = 56.dp,
                    modifier = Modifier.testTag("setup_submit_button")
                )

                Text(
                    text = "$completedSteps of 3 sections ready · You can edit all details anytime in Settings",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SetupProgressPill(
    number: String,
    label: String,
    done: Boolean,
    modifier: Modifier = Modifier
) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = if (done) semantics.successContainer else semantics.inputResting,
        border = BorderStroke(
            1.dp,
            if (done) semantics.success.copy(alpha = 0.3f) else semantics.borderSubtle.copy(alpha = 0.7f)
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = semantics.onSuccessContainer,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = number,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (done) semantics.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SetupSectionCard(
    stepNumber: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = semantics.cardElevated,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = stepNumber,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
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
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else semantics.inputResting,
        border = if (selected) null else BorderStroke(1.dp, semantics.borderSubtle.copy(alpha = 0.7f)),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
