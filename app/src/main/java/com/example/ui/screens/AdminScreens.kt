package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.R
import com.example.core.database.AuditLogEntity
import com.example.core.database.EmployeeEntity
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.NexusFormDialog
import com.example.ui.components.DateGroupHeader
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.InsetSectionHeader
import com.example.ui.components.NexusInitialAvatar
import com.example.ui.components.NexusTextField
import com.example.ui.components.RoleChip
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.core.util.NexusFormatters

@Composable
fun AuditLogScreen(
    employee: EmployeeEntity,
    logs: List<AuditLogEntity>,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val role = remember(employee.role) { EmployeeRole.fromRaw(employee.role) }
    val allowed = remember(role) { RbacPolicy.hasPermission(role, Permission.VIEW_AUDIT_LOGS) }


    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SubScreenHeader(title = stringResource(R.string.audit_title), onBack = onBack)
            if (!allowed) {
                AccessRestrictedCard()
            } else if (logs.isEmpty()) {
                Text(stringResource(R.string.audit_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val groupedLogs = remember(logs) {
                    logs.groupBy { formatLedgerDateHeader(it.createdAtMs) }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    groupedLogs.forEach { (dateLabel, dayLogs) ->
                        item(key = "audit_group_$dateLabel") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                DateGroupHeader(
                                    dateLabel = dateLabel,
                                    summaryText = "${dayLogs.size} ${if (dayLogs.size == 1) "event" else "events"}"
                                )
                                InsetSectionCard {
                                    dayLogs.forEachIndexed { idx, entry ->
                                        Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                                            AuditRowCard(
                                                entry = entry,
                                                formattedTime = NexusFormatters.formatTimeSeconds(entry.createdAtMs)
                                            )
                                        }
                                        if (idx < dayLogs.lastIndex) {
                                            InsetRowDivider(startIndent = 16.dp)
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
}

@Composable
fun StaffScreen(
    actor: EmployeeEntity,
    employees: List<EmployeeEntity>,
    onAddEmployee: (name: String, role: EmployeeRole, phone: String, pin: String) -> Unit,
    onToggleActive: (EmployeeEntity, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val role = remember(actor.role) { EmployeeRole.fromRaw(actor.role) }
    val allowed = remember(role) { RbacPolicy.hasPermission(role, Permission.MANAGE_STAFF_AND_ROLES) }
    var showAdd by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SubScreenHeader(title = stringResource(R.string.staff_title), onBack = onBack, modifier = Modifier.weight(1f))
                if (allowed) {
                    Button(
                        onClick = { showAdd = true },
                        modifier = Modifier.testTag("staff_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            if (!allowed) {
                AccessRestrictedCard(description = "Managing employee accounts and PINs requires Owner / Admin role.")
            } else {
                val semantics = LocalNexusSemanticColors.current
                val activeCount = remember(employees) { employees.count { it.active } }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item {
                        InsetSectionHeader(title = "Team (${employees.size}) · $activeCount Active")
                    }
                    item {
                        InsetSectionCard {
                            employees.forEachIndexed { index, emp ->
                                val empRole = EmployeeRole.fromRaw(emp.role)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    NexusInitialAvatar(name = emp.displayName, size = 40.dp)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                emp.displayName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(NexusRadius.pill),
                                                color = if (emp.active) semantics.incomeContainer else semantics.tonalSurface
                                            ) {
                                                Text(
                                                    text = if (emp.active) "● Active" else "● Off",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = if (emp.active) semantics.income else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (emp.phone.isNotBlank()) {
                                            Text(
                                                emp.phone,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        RoleChip(empRole)
                                    }
                                    if (empRole != EmployeeRole.OWNER) {
                                        Switch(
                                            checked = emp.active,
                                            onCheckedChange = { onToggleActive(emp, it) }
                                        )
                                    }
                                }
                                if (index < employees.lastIndex) {
                                    InsetRowDivider(startIndent = 66.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddEmployeeDialog(
            onDismiss = { showAdd = false },
            onConfirm = { name, empRole, phone, pin ->
                showAdd = false
                onAddEmployee(name, empRole, phone, pin)
            }
        )
    }
}

@Composable
private fun AddEmployeeDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, EmployeeRole, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(EmployeeRole.CASHIER) }
    var error by remember { mutableStateOf<String?>(null) }

    NexusFormDialog(
        title = stringResource(R.string.staff_add),
        subtitle = "Create a counter profile and PIN",
        icon = Icons.Rounded.Person,
        confirmLabel = "Save Staff",
        errorMessage = error,
        onConfirm = {
            when {
                name.trim().length < 2 -> error = "Enter employee name."
                pin.length !in 4..6 -> error = "PIN must be 4–6 digits."
                else -> onConfirm(name, role, phone, pin)
            }
        },
        onDismiss = onDismiss
    ) {
        NexusTextField(
            value = name,
            onValueChange = { name = it; error = null },
            label = "Full Name *",
            infoText = "Staff member's display name printed on bills and shift logs.",
            infoExample = "Priya Patel",
            leadingIcon = Icons.Rounded.Person,
            modifier = Modifier.fillMaxWidth()
        )
        NexusTextField(
            value = pin,
            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; error = null } },
            label = "Counter PIN (4–6 digits) *",
            infoText = "Unique numeric PIN used to unlock the counter.",
            infoExample = "4321",
            leadingIcon = Icons.Rounded.Pin,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth()
        )
        Text("Role", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(EmployeeRole.MANAGER, EmployeeRole.CASHIER, EmployeeRole.INVENTORY).forEach { r ->
                CapsuleFilterChip(
                    label = r.label.substringBefore(" "),
                    selected = role == r,
                    onClick = { role = r }
                )
            }
        }
        NexusTextField(
            value = phone,
            onValueChange = { phone = it.take(18) },
            label = "Phone",
            placeholder = "Optional",
            infoText = "Optional contact number for staff coordination.",
            infoExample = "+91 98765 00000",
            leadingIcon = Icons.Rounded.Phone,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun SubScreenHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("subscreen_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.width(4.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
