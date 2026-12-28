package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.core.automation.MessageDispatcher
import com.example.core.automation.UpiLinkBuilder
import com.example.core.data.SaleDetail
import com.example.core.database.HeldBillEntity
import com.example.core.database.OrganisationEntity
import com.example.core.domain.ValidationGuards
import com.example.core.hardware.BluetoothThermalPrinterHelper
import com.example.core.hardware.InvoicePdfGenerator
import com.example.core.hardware.InvoicePrintHelper
import com.example.core.hardware.PairedPrinterDevice
import com.example.core.hardware.ThermalReceiptFormatter
import com.example.core.util.NexusFormatters
import com.example.ui.components.NexusTextField
import com.example.ui.components.ThermalReceiptPaperCard
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HeldBillsDialog(
    bills: List<HeldBillEntity>,
    onResume: (HeldBillEntity) -> Unit,
    onDiscard: (HeldBillEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var pendingDiscardBill by remember { mutableStateOf<HeldBillEntity?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Held Bills (${bills.size})") },
        text = {
            if (bills.isEmpty()) {
                Text("No held bills on this device.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(bills, key = { it.id }) { b ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(b.label, style = MaterialTheme.typography.titleSmall)
                                    Text("${b.customerName} · ${NexusFormatters.formatDateTimeShort(b.createdAtMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(
                                    onClick = { onResume(b) },
                                    modifier = Modifier.testTag("held_bill_resume_${b.id}")
                                ) {
                                    Icon(Icons.Rounded.Restore, contentDescription = "Resume bill", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(
                                    onClick = { pendingDiscardBill = b },
                                    modifier = Modifier.testTag("held_bill_discard_${b.id}")
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Discard bill", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )

    pendingDiscardBill?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDiscardBill = null },
            title = { Text(stringResource(R.string.held_bill_discard_title)) },
            text = {
                Text(stringResource(R.string.held_bill_discard_body, target.label, target.customerName))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDiscardBill = null
                        onDiscard(target)
                    },
                    modifier = Modifier.testTag("confirm_discard_held_bill_button")
                ) {
                    Text(stringResource(R.string.held_bill_discard), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDiscardBill = null }) {
                    Text(stringResource(R.string.held_bill_keep))
                }
            }
        )
    }
}

@Composable
fun ReceiptPreviewAndPrintDialog(
    org: OrganisationEntity,
    detail: SaleDetail,
    changeDue: Double,
    currencySymbol: String,
    customerPhone: String = "",
    defaultCountryCode: String = "91",
    upiVpa: String = "",
    footerNote: String = "",
    defaultWidthChars: Int = 32,
    onWidthCharsChange: (Int) -> Unit = {},
    whatsappEnabled: Boolean = true,
    shareEnabled: Boolean = true,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var widthChars by remember(defaultWidthChars) { mutableStateOf(if (defaultWidthChars == 48) 48 else 32) }
    var pairedDevices by remember { mutableStateOf<List<PairedPrinterDevice>>(emptyList()) }
    var showPrinterList by remember { mutableStateOf(false) }

    val receiptText = remember(org, detail, currencySymbol, widthChars, footerNote) {
        val base = ThermalReceiptFormatter.formatText(org, detail, currencySymbol, widthChars)
        if (footerNote.isNotBlank()) "$base\n${footerNote.trim()}" else base
    }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            scope.launch {
                ValidationGuards.runGuarded {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            InvoicePdfGenerator.writeInvoicePdf(out, org, detail, currencySymbol)
                        } ?: error("Could not open destination file.")
                    }
                }.onSuccess {
                    onShowMessage("Saved PDF invoice ${detail.sale.invoiceNo}")
                }.onFailure {
                    onShowMessage("PDF export failed: ${it.message}")
                }
            }
        }
    }

    val btPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            BluetoothThermalPrinterHelper.listPairedDevices(context)
                .onSuccess { list ->
                    pairedDevices = list
                    showPrinterList = true
                    if (list.isEmpty()) onShowMessage("No paired Bluetooth printers found. Pair one in Android Settings first.")
                }
                .onFailure { onShowMessage(it.message ?: "Bluetooth error.") }
        } else {
            onShowMessage("Bluetooth permission denied. You can still save PDF or share receipt text.")
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Receipt · ${detail.sale.invoiceNo}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = widthChars == 32,
                            onClick = {
                                widthChars = 32
                                onWidthCharsChange(32)
                            },
                            label = { Text("58mm") }
                        )
                        FilterChip(
                            selected = widthChars == 48,
                            onClick = {
                                widthChars = 48
                                onWidthCharsChange(48)
                            },
                            label = { Text("80mm") }
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(receiptText))
                                onShowMessage("Receipt copied to clipboard")
                            },
                            modifier = Modifier.testTag("receipt_copy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy receipt text",
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                if (changeDue > 0.009) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Change due to customer: ${fmtMoney(currencySymbol, changeDue)}",
                            style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                val qrData = remember(org.businessName, org.currencyCode, detail.sale, upiVpa) {
                    val pendingAmt = if (detail.sale.creditTotal > 0.009) detail.sale.creditTotal else detail.sale.grandTotal
                    val upiUri = if (upiVpa.isNotBlank() && detail.sale.creditTotal > 0.009) {
                        UpiLinkBuilder.buildPayUri(
                            vpa = upiVpa,
                            payeeName = org.businessName,
                            amount = pendingAmt,
                            currencyCode = org.currencyCode,
                            note = detail.sale.invoiceNo
                        )
                    } else ""
                    if (upiUri.isNotBlank()) {
                        upiUri to "Scan to pay ${fmtMoney(currencySymbol, pendingAmt)} via UPI"
                    } else {
                        "NPOS|INV:${detail.sale.invoiceNo}|TOTAL:${NexusFormatters.formatDecimal2(detail.sale.grandTotal)}|STORE:${org.businessName.take(24)}" to
                            "Invoice ref: ${detail.sale.invoiceNo}"
                    }
                }

                ThermalReceiptPaperCard(
                    receiptText = receiptText,
                    badgeText = if (widthChars == 32) "58mm Thermal" else "80mm Thermal",
                    title = org.businessName.uppercase(),
                    subtitle = detail.sale.invoiceNo,
                    qrPayload = qrData.first,
                    qrCaption = qrData.second,
                    testTag = "receipt_paper_preview"
                )

                if (qrData.first.startsWith("upi://pay?")) {
                    val ctx = LocalContext.current
                    OutlinedButton(
                        onClick = {
                            UpiLinkBuilder.openPaymentApp(ctx, qrData.first)
                                .onFailure { onShowMessage(it.message ?: "No UPI payment app found on this device.") }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("receipt_open_upi_app_button")
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open UPI Payment App")
                    }
                }

                if (showPrinterList && pairedDevices.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Select Paired Thermal Printer:", style = MaterialTheme.typography.labelLarge)
                    pairedDevices.forEach { dev ->
                        Surface(
                            onClick = {
                                scope.launch {
                                    val bytes = ThermalReceiptFormatter.buildEscPosBytes(org, detail, currencySymbol, widthChars)
                                    BluetoothThermalPrinterHelper.printRaw(context, dev.address, bytes)
                                        .onSuccess { onShowMessage("Sent to ${dev.name}") }
                                        .onFailure { onShowMessage(it.message ?: "Print failed") }
                                }
                            },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(dev.name, style = MaterialTheme.typography.bodyMedium)
                                    Text(dev.address, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { pdfLauncher.launch("${detail.sale.invoiceNo}.pdf") },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", maxLines = 1)
                    }
                    if (whatsappEnabled) {
                        OutlinedButton(
                            onClick = {
                                if (customerPhone.isNotBlank()) {
                                    val opened = MessageDispatcher.openWhatsApp(
                                        context = context,
                                        phone = customerPhone,
                                        defaultCountryCode = defaultCountryCode,
                                        message = receiptText
                                    )
                                    if (!opened && shareEnabled) {
                                        onShowMessage("WhatsApp not available — opening share sheet")
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Invoice ${detail.sale.invoiceNo}")
                                            putExtra(Intent.EXTRA_TEXT, receiptText)
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(send, "Share Receipt"))
                                        }.onFailure { onShowMessage("No share app available on this device.") }
                                    } else if (!opened) {
                                        onShowMessage("WhatsApp not available on this device.")
                                    }
                                } else {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Invoice ${detail.sale.invoiceNo}")
                                        putExtra(Intent.EXTRA_TEXT, receiptText)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(send, "Send via WhatsApp"))
                                    }.onFailure { onShowMessage("No share app available on this device.") }
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("receipt_whatsapp_button")
                        ) {
                            Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp", maxLines = 1)
                        }
                    }
                    if (shareEnabled) {
                        OutlinedButton(
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Invoice ${detail.sale.invoiceNo}")
                                    putExtra(Intent.EXTRA_TEXT, receiptText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(send, "Share Receipt"))
                                }.onFailure { onShowMessage("No share app available on this device.") }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("receipt_share_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share", maxLines = 1)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            InvoicePrintHelper.printInvoice(context, org, detail, currencySymbol)
                                .onFailure { onShowMessage(it.message ?: "System print unavailable") }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("receipt_system_print_button")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !BluetoothThermalPrinterHelper.hasConnectPermission(context)) {
                                btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                BluetoothThermalPrinterHelper.listPairedDevices(context)
                                    .onSuccess { list ->
                                        pairedDevices = list
                                        showPrinterList = true
                                        if (list.isEmpty()) onShowMessage("No paired Bluetooth printers found.")
                                    }
                                    .onFailure { onShowMessage(it.message ?: "Bluetooth unavailable") }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("receipt_bt_print_button")
                    ) {
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("BT Print", maxLines = 1)
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) { Text("Done") }
                }
            }
        }
    }
}

@Composable
fun ReturnSaleDialog(
    detail: SaleDetail,
    currencySymbol: String,
    onConfirm: (Map<String, Double>, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val qtyMap = remember(detail) {
        mutableStateMapOf<String, String>().apply {
            detail.items.forEach {
                val rem = (it.qty - it.returnedQty).coerceAtLeast(0.0)
                put(it.id, if (rem > 0.0) trimPosQty(rem) else "0")
            }
        }
    }
    var refundMethod by remember {
        mutableStateOf(if (detail.sale.creditTotal > 0.0 && detail.sale.customerId.isNotBlank()) "CREDIT_LEDGER" else "CASH")
    }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Return / Void ${detail.sale.invoiceNo}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stock is restored via append-only SALE_RETURN movements.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                detail.items.forEach { item ->
                    val rem = (item.qty - item.returnedQty).coerceAtLeast(0.0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val title = if (item.variantName.isNotBlank()) "${item.productName} (${item.variantName})" else item.productName
                            Text(title, style = MaterialTheme.typography.bodyMedium)
                            Text("Sold ${trimPosQty(item.qty)} ${item.unit} · Rem ${trimPosQty(rem)} · ${fmtMoney(currencySymbol, item.unitPriceSnapshot)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        NexusTextField(
                            value = qtyMap[item.id].orEmpty(),
                            onValueChange = { qtyMap[item.id] = it },
                            label = "Ret",
                            infoTitle = "Return Quantity",
                            infoText = "Units being returned for this line item (cannot exceed remaining returnable quantity: ${trimPosQty(rem)}).",
                            infoExample = "1",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            showClearButton = false,
                            enabled = rem > 0.0,
                            modifier = Modifier.width(120.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    val methods = buildList {
                        add("CASH" to "Cash")
                        add("UPI" to "UPI")
                        add("CARD" to "Card")
                        if (detail.sale.customerId.isNotBlank()) add("CREDIT_LEDGER" to "Credit Ledger")
                    }
                    methods.forEach { (id, label) ->
                        FilterChip(selected = refundMethod == id, onClick = { refundMethod = id }, label = { Text(label) })
                    }
                }
                NexusTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Reason (required for audit log)",
                    infoTitle = "Return Reason",
                    infoText = "Brief mandatory reason saved permanently in the audit log and stock return ledger.",
                    infoExample = "Damaged packaging",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = qtyMap.mapValues { it.value.toDoubleOrNull() ?: 0.0 }
                    onConfirm(parsed, refundMethod, reason)
                },
                enabled = reason.trim().length >= 3
            ) { Text("Confirm Return") }
        }
    )
}
