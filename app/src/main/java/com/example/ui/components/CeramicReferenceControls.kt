package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.core.datastore.ThemePalette
import com.example.core.security.LoyaltyQrEngine
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.colorSchemeFor
import com.example.ui.theme.semanticColorsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Horizontal carousel of live mini-preview cards for every ThemePalette in the current
 * Light / Dark / OLED mode.
 */
@Composable
fun ThemeSwatchCarousel(
    selected: ThemePalette,
    darkTheme: Boolean,
    oledDark: Boolean,
    onSelect: (ThemePalette) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ThemePalette.entries.forEach { palette ->
            val previewScheme = remember(palette, darkTheme, oledDark) {
                colorSchemeFor(darkTheme = darkTheme, palette = palette, oledDark = oledDark)
            }
            val previewSemantic = remember(palette, darkTheme, oledDark) {
                semanticColorsFor(darkTheme = darkTheme, palette = palette, oledDark = oledDark)
            }
            val isSelected = palette == selected
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                animationSpec = tween(180),
                label = "swatch_border"
            )
            Surface(
                onClick = {
                    if (!isSelected) haptic.tapLight()
                    onSelect(palette)
                },
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
                shadowElevation = if (isSelected) 4.dp else 0.dp,
                modifier = Modifier
                    .width(104.dp)
                    .defaultMinSize(minHeight = 96.dp)
                    .semantics {
                        this.selected = isSelected
                        contentDescription = "${palette.label} theme, ${palette.tagline}"
                    }
                    .testTag("theme_swatch_${palette.name.lowercase()}")
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    // Mini UI mockup inside swatch
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(previewScheme.background)
                            .padding(6.dp)
                    ) {
                        // Top mini surface bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(previewScheme.onBackground.copy(alpha = 0.7f))
                        )
                        // Bottom mini ceramic dock bar + accent dot
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(16.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(previewSemantic.dockBackground)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(previewScheme.primary)
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(previewSemantic.success)
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(previewSemantic.cardElevated)
                            )
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = palette.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = palette.tagline,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Tactile borderless 54.dp tonal resting input that lifts into a crisp card on focus,
 * with a floating inline label, optional leading icon, animated validity checkmark,
 * clear button, and horizontal error shake.
 */
@Composable
fun FloatingLabelCeramicField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    isValid: Boolean = false,
    errorText: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    testTag: String? = null
) {
    val semantics = LocalNexusSemanticColors.current
    val haptic = LocalHapticFeedback.current
    var focused by remember { mutableStateOf(false) }
    val floated = focused || value.isNotEmpty()
    val hasError = !errorText.isNullOrBlank()

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(errorText) {
        if (!errorText.isNullOrBlank()) {
            haptic.tapLight()
            for (delta in listOf(-10f, 10f, -7f, 7f, -3f, 0f)) {
                shakeOffset.animateTo(delta, tween(38))
            }
        }
    }

    val containerColor by animateColorAsState(
        targetValue = when {
            hasError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            focused -> semantics.inputFocused
            else -> semantics.inputResting
        },
        animationSpec = tween(180),
        label = "ceramic_field_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            hasError -> MaterialTheme.colorScheme.error
            focused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else -> Color.Transparent
        },
        animationSpec = tween(180),
        label = "ceramic_field_border"
    )
    val elevation by animateDpAsState(
        targetValue = if (focused && !hasError) 4.dp else 0.dp,
        animationSpec = tween(180),
        label = "ceramic_field_elev"
    )
    val labelOffsetY by animateDpAsState(
        targetValue = if (floated) (-11).dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ceramic_label_y"
    )
    val labelSize by animateFloatAsState(
        targetValue = if (floated) 11f else 14f,
        animationSpec = tween(160),
        label = "ceramic_label_size"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
    ) {
        Surface(
            color = containerColor,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = elevation,
            border = if (borderColor != Color.Transparent) BorderStroke(1.2.dp, borderColor) else null,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 54.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (leadingIcon != null) 14.dp else 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = when {
                            hasError -> MaterialTheme.colorScheme.error
                            focused -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = labelSize.sp,
                            fontWeight = if (floated) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = when {
                            hasError -> MaterialTheme.colorScheme.error
                            focused -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.offset(y = labelOffsetY)
                    )
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = enabled,
                        singleLine = singleLine,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (floated) 16.dp else 0.dp)
                            .onFocusChanged { focused = it.isFocused }
                            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                    )
                }
                AnimatedVisibility(visible = isValid && !hasError && value.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(semantics.successContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Valid",
                            tint = semantics.onSuccessContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (value.isNotEmpty() && enabled) {
                    IconButton(
                        onClick = {
                            haptic.tapLight()
                            onValueChange("")
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear $label",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        AnimatedVisibility(visible = hasError) {
            Text(
                text = errorText.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp)
            )
        }
    }
}

/**
 * Smarter borderless ceramic combobox search input with an elevated detached suggestion
 * dropdown, live filtering, trailing barcode scan button, and optional "+ Add new" row.
 */
@Composable
fun <T> CeramicComboboxSearch(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    suggestions: List<T>,
    itemKey: (T) -> Any,
    itemTitle: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    itemSubtitle: ((T) -> String)? = null,
    itemTrailing: ((T) -> String)? = null,
    selectedKey: Any? = null,
    onScanBarcode: (() -> Unit)? = null,
    onSearchAction: (() -> Unit)? = null,
    emptyActionLabel: String? = null,
    onEmptyAction: (() -> Unit)? = null,
    maxSuggestions: Int = 6,
    showDropdownWhenEmptyQuery: Boolean = false,
    searchTestTag: String? = null,
    scanTestTag: String? = null
) {
    val semantics = LocalNexusSemanticColors.current
    val haptic = LocalHapticFeedback.current
    var isFocused by remember { mutableStateOf(false) }
    var dismissedQuery by remember { mutableStateOf<String?>(null) }

    val shouldOpen = isFocused &&
        dismissedQuery != query &&
        (showDropdownWhenEmptyQuery || query.isNotBlank()) &&
        (suggestions.isNotEmpty() || (!emptyActionLabel.isNullOrBlank() && onEmptyAction != null && query.isNotBlank()))

    val containerColor by animateColorAsState(
        targetValue = if (isFocused) semantics.inputFocused else semantics.inputResting,
        animationSpec = tween(160),
        label = "combo_bg"
    )
    val elevation by animateDpAsState(
        targetValue = if (isFocused) 4.dp else 0.dp,
        animationSpec = tween(160),
        label = "combo_elev"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else semantics.borderSubtle.copy(alpha = 0.6f),
        animationSpec = tween(160),
        label = "combo_border"
    )

    Column(modifier = modifier.fillMaxWidth().zIndex(if (shouldOpen) 10f else 0f)) {
        Surface(
            color = containerColor,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = elevation,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            dismissedQuery = null
                            onQueryChange(it)
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { onSearchAction?.invoke() },
                            onDone = { onSearchAction?.invoke() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged {
                                isFocused = it.isFocused
                                if (it.isFocused) dismissedQuery = null
                            }
                            .then(if (searchTestTag != null) Modifier.testTag(searchTestTag) else Modifier)
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            haptic.tapLight()
                            dismissedQuery = null
                            onQueryChange("")
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (onScanBarcode != null) {
                    IconButton(
                        onClick = {
                            haptic.tapLight()
                            onScanBarcode()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .then(if (scanTestTag != null) Modifier.testTag(scanTestTag) else Modifier)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Scan barcode",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = shouldOpen,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(120)) + fadeOut(tween(100))
        ) {
            val visibleItems = remember(suggestions, maxSuggestions) { suggestions.take(maxSuggestions) }
            Surface(
                color = semantics.cardElevated,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, semantics.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .testTag("combobox_dropdown")
            ) {
                Column(modifier = Modifier.padding(6.dp)) {
                    if (visibleItems.isNotEmpty()) {
                        visibleItems.forEachIndexed { idx, item ->
                            val key = itemKey(item)
                            val isSelected = selectedKey != null && selectedKey == key
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptic.tapLight()
                                        dismissedQuery = query
                                        onSelect(item)
                                    }
                                    .testTag("combobox_option_$idx")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = itemTitle(item),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = itemSubtitle?.invoke(item)
                                        if (!sub.isNullOrBlank()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    val trail = itemTrailing?.invoke(item)
                                    if (!trail.isNullOrBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = trail,
                                                style = TabularNumberStyle.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (!emptyActionLabel.isNullOrBlank() && onEmptyAction != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.tapLight()
                                    dismissedQuery = query
                                    onEmptyAction()
                                }
                                .testTag("combobox_empty_action")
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
                                    text = emptyActionLabel,
                                    style = MaterialTheme.typography.labelLarge,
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

/**
 * Tactile ceramic date picker trigger + detaching animated month calendar dialog with
 * month slide transitions, tabular day numbers, today dot, and Today / Clear actions.
 */
@Composable
fun CeramicDatePickerField(
    label: String,
    selectedEpochMs: Long?,
    onDateSelected: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Select date",
    testTag: String? = null
) {
    val semantics = LocalNexusSemanticColors.current
    val haptic = LocalHapticFeedback.current
    var showDialog by remember { mutableStateOf(false) }

    val formattedDate = remember(selectedEpochMs) {
        if (selectedEpochMs == null) null
        else {
            val cal = Calendar.getInstance().apply { timeInMillis = selectedEpochMs }
            val month = cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.getDefault()).orEmpty()
            "%02d %s %d".format(cal.get(Calendar.DAY_OF_MONTH), month, cal.get(Calendar.YEAR))
        }
    }

    Surface(
        color = semantics.inputResting,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, semantics.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable {
                haptic.tapLight()
                showDialog = true
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formattedDate ?: placeholder,
                    style = TabularNumberStyle.copy(
                        fontSize = 14.sp,
                        fontWeight = if (formattedDate != null) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (formattedDate != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selectedEpochMs != null) {
                IconButton(
                    onClick = {
                        haptic.tapLight()
                        onDateSelected(null)
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear $label",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (showDialog) {
        val today = remember { Calendar.getInstance() }
        var displayYear by remember {
            val cal = Calendar.getInstance().apply {
                if (selectedEpochMs != null) timeInMillis = selectedEpochMs
            }
            mutableIntStateOf(cal.get(Calendar.YEAR))
        }
        var displayMonth by remember {
            val cal = Calendar.getInstance().apply {
                if (selectedEpochMs != null) timeInMillis = selectedEpochMs
            }
            mutableIntStateOf(cal.get(Calendar.MONTH))
        }
        var slideDirection by remember { mutableIntStateOf(1) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = semantics.cardElevated,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            slideDirection = -1
                            if (displayMonth == 0) {
                                displayMonth = 11
                                displayYear -= 1
                            } else {
                                displayMonth -= 1
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                    }
                    val monthTitle = remember(displayYear, displayMonth) {
                        val c = Calendar.getInstance().apply {
                            set(Calendar.YEAR, displayYear)
                            set(Calendar.MONTH, displayMonth)
                            set(Calendar.DAY_OF_MONTH, 1)
                        }
                        "${c.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.getDefault())} $displayYear"
                    }
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    IconButton(
                        onClick = {
                            slideDirection = 1
                            if (displayMonth == 11) {
                                displayMonth = 0
                                displayYear += 1
                            } else {
                                displayMonth += 1
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { d ->
                            Text(
                                text = d,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    AnimatedContent(
                        targetState = Pair(displayYear, displayMonth),
                        transitionSpec = {
                            (slideInHorizontally { w -> if (slideDirection >= 0) w / 3 else -w / 3 } + fadeIn(tween(150))) togetherWith
                                (slideOutHorizontally { w -> if (slideDirection >= 0) -w / 3 else w / 3 } + fadeOut(tween(120)))
                        },
                        label = "calendar_month"
                    ) { (yr, mo) ->
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.YEAR, yr)
                            set(Calendar.MONTH, mo)
                            set(Calendar.DAY_OF_MONTH, 1)
                        }
                        val firstOffset = cal.get(Calendar.DAY_OF_WEEK) - 1
                        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                        val selectedCal = selectedEpochMs?.let {
                            Calendar.getInstance().apply { timeInMillis = it }
                        }
                        val cells = List(firstOffset) { null } + (1..daysInMonth).toList()
                        val rows = cells.chunked(7)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            rows.forEach { week ->
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    for (i in 0 until 7) {
                                        val day = week.getOrNull(i)
                                        if (day == null) {
                                            Spacer(Modifier.weight(1f).height(42.dp))
                                        } else {
                                            val isSelected = selectedCal != null &&
                                                selectedCal.get(Calendar.YEAR) == yr &&
                                                selectedCal.get(Calendar.MONTH) == mo &&
                                                selectedCal.get(Calendar.DAY_OF_MONTH) == day
                                            val isToday = today.get(Calendar.YEAR) == yr &&
                                                today.get(Calendar.MONTH) == mo &&
                                                today.get(Calendar.DAY_OF_MONTH) == day
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 42.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                                    )
                                                    .clickable {
                                                        haptic.tapLight()
                                                        val picked = Calendar.getInstance().apply {
                                                            set(yr, mo, day, 12, 0, 0)
                                                            set(Calendar.MILLISECOND, 0)
                                                        }
                                                        onDateSelected(picked.timeInMillis)
                                                        showDialog = false
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(
                                                        text = day.toString(),
                                                        style = TabularNumberStyle.copy(
                                                            fontSize = 13.sp,
                                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                                        ),
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (isToday && !isSelected) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(4.dp)
                                                                .clip(CircleShape)
                                                                .background(MaterialTheme.colorScheme.primary)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDateSelected(System.currentTimeMillis())
                        showDialog = false
                    }
                ) {
                    Text("Today")
                }
            },
            dismissButton = {
                Row {
                    if (selectedEpochMs != null) {
                        TextButton(
                            onClick = {
                                onDateSelected(null)
                                showDialog = false
                            }
                        ) {
                            Text("Clear")
                        }
                    }
                    TextButton(onClick = { showDialog = false }) {
                        Text("Close")
                    }
                }
            }
        )
    }
}

/**
 * Realistic cream thermal paper receipt / KOT slip with scalloped top & bottom sawtooth
 * edges, JetBrains Mono tabular text, dashed tear dividers, and an optional real ZXing QR code.
 * Deliberately renders on warm cream paper even in dark mode for authenticity & QR scannability.
 */
@Composable
fun ThermalReceiptPaperCard(
    receiptText: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    qrPayload: String? = null,
    qrCaption: String? = null,
    badgeText: String? = null,
    testTag: String = "thermal_receipt_paper"
) {
    val semantics = LocalNexusSemanticColors.current
    val paperBg = semantics.paperBackground
    val paperInk = semantics.paperInk
    val paperMuted = semantics.paperMuted
    val paperDivider = semantics.paperDivider

    val qrBitmap by produceState<Bitmap?>(initialValue = null, key1 = qrPayload) {
        value = if (qrPayload.isNullOrBlank()) null
        else withContext(Dispatchers.Default) {
            LoyaltyQrEngine.generateQrBitmap(qrPayload, sizePx = 320)
        }
    }

    val lines = remember(receiptText) { receiptText.lines() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(4.dp), clip = false)
            .testTag(testTag)
    ) {
        // Scalloped sawtooth top edge
        SawtoothReceiptEdge(color = paperBg, isTop = true)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(paperBg)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    color = paperInk,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = badgeText.uppercase(Locale.getDefault()),
                        style = MonoTabularStyle.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = paperBg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MonoTabularStyle.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    ),
                    color = paperInk,
                    textAlign = TextAlign.Center
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MonoTabularStyle.copy(fontSize = 11.sp),
                    color = paperMuted,
                    textAlign = TextAlign.Center
                )
            }
            if (!title.isNullOrBlank() || !subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                DashedPaperDivider(color = paperDivider)
                Spacer(Modifier.height(8.dp))
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                lines.forEach { rawLine ->
                    val trimmed = rawLine.trim()
                    when {
                        trimmed.isNotEmpty() && trimmed.all { it == '-' || it == '=' || it == '─' } -> {
                            Spacer(Modifier.height(3.dp))
                            DashedPaperDivider(color = paperDivider)
                            Spacer(Modifier.height(3.dp))
                        }
                        else -> {
                            val isEmphasis = trimmed.startsWith("TOTAL", ignoreCase = true) ||
                                trimmed.startsWith("GRAND TOTAL", ignoreCase = true) ||
                                trimmed.startsWith("NET TOTAL", ignoreCase = true) ||
                                trimmed.startsWith("AMOUNT DUE", ignoreCase = true)
                            Text(
                                text = rawLine,
                                style = MonoTabularStyle.copy(
                                    fontSize = if (isEmphasis) 13.sp else 11.sp,
                                    lineHeight = if (isEmphasis) 18.sp else 15.sp,
                                    fontWeight = if (isEmphasis) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isEmphasis) paperInk else paperInk.copy(alpha = 0.88f),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (qrBitmap != null) {
                Spacer(Modifier.height(12.dp))
                DashedPaperDivider(color = paperDivider)
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = qrBitmap!!.asImageBitmap(),
                        contentDescription = qrCaption ?: "Receipt QR code",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!qrCaption.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = qrCaption,
                        style = MonoTabularStyle.copy(fontSize = 10.sp),
                        color = paperMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "THANK YOU • VISIT AGAIN",
                style = MonoTabularStyle.copy(
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = paperMuted,
                textAlign = TextAlign.Center
            )
        }

        // Scalloped sawtooth bottom edge
        SawtoothReceiptEdge(color = paperBg, isTop = false)
    }
}

@Composable
private fun SawtoothReceiptEdge(
    color: Color,
    isTop: Boolean
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val toothWidth = 10.dp.toPx()
        val count = (size.width / toothWidth).toInt().coerceAtLeast(1)
        val actualWidth = size.width / count
        val path = Path()
        if (isTop) {
            path.moveTo(0f, size.height)
            for (i in 0 until count) {
                val x0 = i * actualWidth
                path.lineTo(x0 + actualWidth / 2f, 0f)
                path.lineTo(x0 + actualWidth, size.height)
            }
            path.close()
        } else {
            path.moveTo(0f, 0f)
            for (i in 0 until count) {
                val x0 = i * actualWidth
                path.lineTo(x0 + actualWidth / 2f, size.height)
                path.lineTo(x0 + actualWidth, 0f)
            }
            path.close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
private fun DashedPaperDivider(color: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
    ) {
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        )
    }
}
