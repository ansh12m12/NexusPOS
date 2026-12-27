package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.EmployeeEntity
import com.example.core.security.EmployeeRole
import com.example.ui.components.MotionSpec
import com.example.ui.components.RoleChip
import com.example.ui.components.confirmTick
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.staggeredEntrance
import com.example.ui.components.tapLight
import com.example.ui.theme.TabularNumberStyle
import kotlin.math.roundToInt

@Composable
fun PinLockScreen(
    businessName: String,
    employees: List<EmployeeEntity>,
    pinError: String?,
    onClearError: () -> Unit,
    onUnlock: (EmployeeEntity, String) -> Unit,
    onSignOutGoogle: () -> Unit,
    isLocalOnly: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val activeEmployees = remember(employees) { employees.filter { it.active } }
    var selectedId by remember(activeEmployees) { mutableStateOf(activeEmployees.firstOrNull()?.id) }
    val selected = activeEmployees.firstOrNull { it.id == selectedId } ?: activeEmployees.firstOrNull()
    var pin by remember { mutableStateOf("") }

    val reducedMotion = rememberReducedMotion()
    // Shake animation when an invalid PIN is reported
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(pinError) {
        if (pinError != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (!reducedMotion) {
                val offsets = listOf(-18f, 18f, -12f, 12f, -6f, 6f, 0f)
                offsets.forEach { target ->
                    shakeOffset.animateTo(target, animationSpec = tween(42))
                }
            }
            pin = ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Tactile Lock Emblem
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .size(64.dp)
                    .staggeredEntrance(0, reducedMotion)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = businessName,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(R.string.pin_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(18.dp))
            // Staff avatar selector strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                activeEmployees.forEach { emp ->
                    val isSelected = emp.id == selected?.id
                    val initials = emp.displayName
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .joinToString("") { it.first().uppercaseChar().toString() }
                        .ifBlank { "S" }
                    val borderColor by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        label = "staff_border"
                    )
                    Surface(
                        onClick = {
                            haptic.tapLight()
                            selectedId = emp.id
                            pin = ""
                            onClearError()
                        },
                        shape = MaterialTheme.shapes.large,
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(emp.displayName, style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(3.dp))
                            RoleChip(EmployeeRole.fromRaw(emp.role))
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            // Expanding animated PIN rings with shake feedback
            Row(
                modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(6) { idx ->
                    val filled = idx < pin.length
                    val dotSize by animateDpAsState(
                        targetValue = if (filled) 18.dp else 14.dp,
                        animationSpec = MotionSpec.snappySpring(),
                        label = "pin_dot_size"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = when {
                            pinError != null -> MaterialTheme.colorScheme.error
                            filled -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outline
                        },
                        label = "pin_dot_color"
                    )
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .clip(CircleShape)
                            .background(if (filled) dotColor else MaterialTheme.colorScheme.surface)
                            .border(
                                width = if (filled) 0.dp else 1.5.dp,
                                color = dotColor,
                                shape = CircleShape
                            )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.height(20.dp), contentAlignment = Alignment.Center) {
                if (pinError != null) {
                    Text(
                        text = pinError,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text(
                        text = "${pin.length}/6 digits · salted PBKDF2 security",
                        style = TabularNumberStyle.merge(MaterialTheme.typography.labelSmall),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("CLR", "0", "DEL")
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                keys.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { key ->
                            val interactionSource = remember { MutableInteractionSource() }
                            val pressed by interactionSource.collectIsPressedAsState()
                            val scale by animateFloatAsState(
                                targetValue = if (pressed) 0.92f else 1f,
                                animationSpec = MotionSpec.snappySpring(),
                                label = "key_scale"
                            )
                            Surface(
                                onClick = {
                                    haptic.tapLight()
                                    onClearError()
                                    when (key) {
                                        "CLR" -> pin = ""
                                        "DEL" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                        else -> {
                                            if (pin.length < 6) {
                                                pin += key
                                                if (pin.length == 6 && selected != null) {
                                                    haptic.confirmTick()
                                                    onUnlock(selected, pin)
                                                }
                                            }
                                        }
                                    }
                                },
                                interactionSource = interactionSource,
                                shape = CircleShape,
                                color = if (key == "CLR" || key == "DEL") MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.surface,
                                shadowElevation = if (key == "CLR" || key == "DEL") 0.dp else 1.5.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .size(72.dp)
                                    .scale(scale)
                                    .testTag("pin_key_$key")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (key == "DEL") {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = "Delete",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    } else {
                                        Text(
                                            text = key,
                                            style = if (key == "CLR") MaterialTheme.typography.labelMedium
                                            else TabularNumberStyle.merge(MaterialTheme.typography.headlineSmall),
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (key == "CLR") MaterialTheme.colorScheme.onSurfaceVariant
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = {
                    if (selected != null && pin.length in 4..6) {
                        haptic.confirmTick()
                        onUnlock(selected, pin)
                    }
                },
                enabled = selected != null && pin.length in 4..6,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pin_unlock_button")
            ) {
                Text(stringResource(R.string.pin_enter_button), style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onSignOutGoogle,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("pin_signout_google_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isLocalOnly) "Sign in with Google / Switch" else stringResource(R.string.pin_switch_account))
            }
        }
    }
}
