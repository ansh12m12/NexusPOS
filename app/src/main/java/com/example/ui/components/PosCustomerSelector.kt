package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.core.data.LoyaltyTierCalculator
import com.example.core.database.CustomerEntity
import com.example.core.database.CustomerPointsSummary
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.util.NexusFormatters
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusRadius

/**
 * Smart search customer selection box for POS billing and checkout.
 * Shows the attached customer's Khata due, credit limit, and loyalty tier when selected,
 * or opens a live ranked dropdown on focus (even with an empty query) for one-tap switching.
 */
@Composable
fun PosSmartCustomerSelector(
    customers: List<CustomerEntity>,
    balances: Map<String, Double>,
    selectedCustomer: CustomerEntity?,
    currencySymbol: String,
    onSelectCustomer: (CustomerEntity?) -> Unit,
    modifier: Modifier = Modifier,
    customerPoints: CustomerPointsSummary? = null,
    loyaltyConfig: LoyaltyConfigEntity? = null,
    placeholder: String? = null,
    onQuickCreateCustomer: ((String) -> Unit)? = null,
    maxSuggestions: Int = 6,
    highlightForCredit: Boolean = false,
    autoFocusOnEdit: Boolean = true,
    searchTestTag: String = "pos_customer_search_input",
    dropdownTestTag: String = "pos_customer_dropdown",
    clearTestTag: String = "pos_customer_clear_button"
) {
    val semantics = LocalNexusSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    var query by remember { mutableStateOf("") }
    var isEditing by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    var isDropdownExpanded by remember { mutableStateOf(false) }

    val showSearchField = selectedCustomer == null || isEditing
    val resolvedPlaceholder = placeholder ?: stringResource(R.string.pos_customer_search_placeholder)

    LaunchedEffect(isEditing, autoFocusOnEdit) {
        if (isEditing && autoFocusOnEdit) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val filteredCustomers = remember(customers, query, balances) {
        val q = query.trim()
        if (q.isEmpty()) {
            customers
                .sortedWith(
                    compareByDescending<CustomerEntity> { (balances[it.id] ?: 0.0) > 0.01 }
                        .thenBy { it.name.lowercase() }
                )
        } else {
            val qLower = q.lowercase()
            val qDigits = q.filter { it.isDigit() }
            customers
                .mapNotNull { c ->
                    val nameL = c.name.lowercase()
                    val codeL = c.customerCode.lowercase()
                    val companyL = c.companyName.lowercase()
                    val titleL = c.identityTitle.lowercase()
                    val phoneDigits = c.phone.filter { it.isDigit() }
                    val score = when {
                        nameL.startsWith(qLower) -> 0
                        qDigits.length >= 3 && phoneDigits.startsWith(qDigits) -> 1
                        codeL.startsWith(qLower) -> 2
                        companyL.startsWith(qLower) -> 3
                        nameL.contains(qLower) -> 4
                        c.phone.contains(q, ignoreCase = true) || (qDigits.length >= 3 && phoneDigits.contains(qDigits)) -> 5
                        codeL.contains(qLower) || companyL.contains(qLower) || titleL.contains(qLower) -> 6
                        else -> return@mapNotNull null
                    }
                    c to score
                }
                .sortedWith(compareBy({ it.second }, { it.first.name.lowercase() }))
                .map { it.first }
        }
    }

    val hasExactMatch = remember(customers, query) {
        val q = query.trim()
        if (q.isEmpty()) false
        else {
            val qDigits = q.filter { it.isDigit() }
            customers.any { c ->
                c.name.equals(q, ignoreCase = true) ||
                    c.customerCode.equals(q, ignoreCase = true) ||
                    (qDigits.length >= 6 && c.phone.filter { it.isDigit() } == qDigits)
            }
        }
    }

    val showQuickCreate = onQuickCreateCustomer != null && query.trim().length >= 2 && !hasExactMatch
    val shouldShowDropdown = showSearchField && isDropdownExpanded && (
        filteredCustomers.isNotEmpty() || selectedCustomer != null || showQuickCreate || customers.isEmpty()
    )

    val restBg = when {
        highlightForCredit && selectedCustomer == null -> semantics.warningContainer.copy(alpha = 0.65f)
        else -> semantics.inputResting
    }
    val containerColor by animateColorAsState(
        targetValue = if (isFocused) semantics.inputFocused else restBg,
        animationSpec = tween(160),
        label = "pos_customer_bg"
    )
    val elevation by animateDpAsState(
        targetValue = if (isFocused || shouldShowDropdown) 3.dp else 0.dp,
        animationSpec = tween(160),
        label = "pos_customer_elev"
    )

    fun collapseSearch() {
        isDropdownExpanded = false
        isEditing = false
        query = ""
        focusManager.clearFocus()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (shouldShowDropdown) 20f else 0f)
    ) {
        if (!showSearchField) {
            val activeCustomer = selectedCustomer
            val due = balances[activeCustomer.id] ?: 0.0
            val tierText = if (customerPoints != null && loyaltyConfig != null) {
                val tier = LoyaltyTierCalculator.evaluate(customerPoints.lifetimeEarned, loyaltyConfig)
                "${tier.tier.label} · ${customerPoints.balance} pts"
            } else null
            Surface(
                onClick = {
                    haptic.tapLight()
                    query = ""
                    isEditing = true
                    isDropdownExpanded = true
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("pos_customer_selected_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NexusInitialAvatar(
                        name = activeCustomer.name,
                        photoPath = activeCustomer.photoPath,
                        size = 34.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = activeCustomer.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (tierText != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                ) {
                                    Text(
                                        text = tierText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        val duePart = if (due > 0.01) {
                            "Due ${NexusFormatters.formatMoney(currencySymbol, due)}"
                        } else {
                            "Settled"
                        }
                        val limitPart = if (activeCustomer.creditLimit > 0.0) {
                            " · Limit ${NexusFormatters.formatMoney(currencySymbol, activeCustomer.creditLimit)}"
                        } else ""
                        val phonePart = activeCustomer.phone.takeIf { it.isNotBlank() }?.let { "$it · " } ?: ""
                        Text(
                            text = "$phonePart$duePart$limitPart",
                            style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                            color = if (due > 0.01) semantics.expense else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = stringResource(R.string.pos_customer_switch_cd),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp)
                    )
                    IconButton(
                        onClick = {
                            haptic.tapLight()
                            onSelectCustomer(null)
                            collapseSearch()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(clearTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.pos_customer_clear_cd),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        } else {
            Surface(
                color = containerColor,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = elevation,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonSearch,
                        contentDescription = null,
                        tint = when {
                            isFocused -> MaterialTheme.colorScheme.primary
                            highlightForCredit -> semantics.warning
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable(
                                interactionSource = null,
                                indication = null
                            ) {
                                isDropdownExpanded = true
                                runCatching { focusRequester.requestFocus() }
                            },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = resolvedPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (highlightForCredit && selectedCustomer == null && !isFocused) {
                                    semantics.warning
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = {
                                query = it
                                isDropdownExpanded = true
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    val first = filteredCustomers.firstOrNull()
                                    if (first != null && query.isNotBlank()) {
                                        haptic.tapLight()
                                        onSelectCustomer(first)
                                        collapseSearch()
                                    }
                                },
                                onDone = {
                                    val first = filteredCustomers.firstOrNull()
                                    if (first != null && query.isNotBlank()) {
                                        haptic.tapLight()
                                        onSelectCustomer(first)
                                        collapseSearch()
                                    } else {
                                        collapseSearch()
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .onFocusChanged {
                                    isFocused = it.isFocused
                                    if (it.isFocused) {
                                        isDropdownExpanded = true
                                    }
                                }
                                .testTag(searchTestTag)
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                haptic.tapLight()
                                query = ""
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.pos_customer_clear_search_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else if (isEditing || isDropdownExpanded) {
                        IconButton(
                            onClick = {
                                haptic.tapLight()
                                collapseSearch()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.pos_customer_close_picker_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                haptic.tapLight()
                                isDropdownExpanded = true
                                runCatching { focusRequester.requestFocus() }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("pos_customer_dropdown_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.pos_customer_open_picker_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = shouldShowDropdown,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(120)) + fadeOut(tween(100))
        ) {
            val visibleItems = remember(filteredCustomers, maxSuggestions) {
                filteredCustomers.take(maxSuggestions)
            }
            Surface(
                color = semantics.cardElevated,
                shape = RoundedCornerShape(NexusRadius.lg),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .testTag(dropdownTestTag)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Quick option to stay on or revert to Walk-in
                    Surface(
                        color = if (selectedCustomer == null) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.tapLight()
                                onSelectCustomer(null)
                                collapseSearch()
                            }
                            .testTag("pos_customer_option_walk_in")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CategoryIconBadge(
                                icon = Icons.Rounded.Person,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = semantics.tonalSurface,
                                size = 32.dp,
                                iconSize = 18.dp,
                                cornerRadius = 10.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.checkout_walk_in),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Cash / UPI / Card without account",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selectedCustomer == null) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (visibleItems.isNotEmpty()) {
                        InsetRowDivider(startIndent = 10.dp, endIndent = 10.dp)
                        visibleItems.forEachIndexed { idx, cust ->
                            val isSelected = selectedCustomer?.id == cust.id
                            val due = balances[cust.id] ?: 0.0
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                } else Color.Transparent,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptic.tapLight()
                                        onSelectCustomer(cust)
                                        collapseSearch()
                                    }
                                    .testTag("pos_customer_option_$idx")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    NexusInitialAvatar(
                                        name = cust.name,
                                        photoPath = cust.photoPath,
                                        size = 34.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (cust.identityTitle.isNotBlank()) "${cust.name} (${cust.identityTitle})" else cust.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val subParts = listOfNotNull(
                                            cust.phone.takeIf { it.isNotBlank() },
                                            cust.companyName.takeIf { it.isNotBlank() },
                                            cust.customerCode.takeIf { it.isNotBlank() }
                                        )
                                        if (subParts.isNotEmpty()) {
                                            Text(
                                                text = subParts.joinToString(" · "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (due > 0.01) semantics.expenseContainer else semantics.incomeContainer
                                    ) {
                                        Text(
                                            text = if (due > 0.01) {
                                                "${NexusFormatters.formatMoney(currencySymbol, due)} due"
                                            } else {
                                                "Settled"
                                            },
                                            style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (due > 0.01) semantics.expense else semantics.income,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (query.isNotBlank() && !showQuickCreate) {
                        Text(
                            text = "No customer matches \"${query.trim()}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    } else if (customers.isEmpty()) {
                        Text(
                            text = "No saved customers yet. Type a name or phone to add one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    if (showQuickCreate) {
                        val trimmed = query.trim()
                        InsetRowDivider(startIndent = 10.dp, endIndent = 10.dp)
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.tapLight()
                                    onQuickCreateCustomer(trimmed)
                                    collapseSearch()
                                }
                                .testTag("pos_customer_quick_create_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Add \"$trimmed\" as customer",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
