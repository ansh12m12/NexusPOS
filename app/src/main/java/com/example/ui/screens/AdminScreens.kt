package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.AuditLogEntity
import com.example.core.database.EmployeeEntity
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.components.NexusTextField
import com.example.ui.components.RoleChip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AuditLogScreen(
    employee: EmployeeEntity,
    logs: List<AuditLogEntity>,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val role = remember(employee.role) { EmployeeRole.fromRaw(employee.role) }
    val allowed = remember(role) { RbacPolicy.hasPermission(role, Permission.VIEW_AUDIT_LOGS) }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault()) }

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
                Text(stringResource(R.string.audit_empty), style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(logs, key = { it.id }) { entry ->
                        AuditRowCard(entry = entry, formattedTime = fmt.format(Date(entry.createdAtMs)))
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
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(employees, key = { it.id }) { emp ->
                        val empRole = EmployeeRole.fromRaw(emp.role)
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(emp.displayName, style = MaterialTheme.typography.titleMedium)
                                    if (emp.phone.isNotBlank()) {
                                        Text(emp.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    RoleChip(empRole)
                                }
                                if (empRole != EmployeeRole.OWNER) {
                                    Switch(
                                        checked = emp.active,
                                        onCheckedChange = { onToggleActive(emp, it) }
                                    )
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.staff_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NexusTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = "Full Name",
                    infoText = "Staff member's display name printed on bills, shift logs, and the lock screen profile selector.",
                    infoExample = "Priya Patel",
                    leadingIcon = Icons.Rounded.Person,
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = phone,
                    onValueChange = { phone = it.take(18) },
                    label = "Phone (Optional)",
                    infoText = "Contact number for staff coordination. Optional and kept private inside your store.",
                    infoExample = "+91 98765 00000",
                    leadingIcon = Icons.Rounded.Phone,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                NexusTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; error = null } },
                    label = "4–6 Digit Counter PIN",
                    infoText = "Unique numeric PIN used by this staff member to unlock the counter and record actions under their role.",
                    infoExample = "4321",
                    leadingIcon = Icons.Rounded.Pin,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(EmployeeRole.MANAGER, EmployeeRole.CASHIER, EmployeeRole.INVENTORY).forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(r.label.substringBefore(" ")) }
                        )
                    }
                }
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.trim().length < 2 -> error = "Enter employee name"
                        pin.length !in 4..6 -> error = "PIN must be 4–6 digits"
                        else -> onConfirm(name, role, phone, pin)
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun SubScreenHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("subscreen_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.width(4.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}
