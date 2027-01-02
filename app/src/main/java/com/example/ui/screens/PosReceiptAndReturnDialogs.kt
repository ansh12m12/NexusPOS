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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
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
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.InsetSectionCard
import com.example.ui.components.NexusTextField
import com.example.ui.components.ThermalReceiptPaperCard
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val semantics = LocalNexusSemanticColors.current
    val context = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var widthChars by remember(defaultWidthChars) { mutableIntStateOf(if (defaultWidthChars == 48) 48 else 32) }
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
            shape = RoundedCornerShape(NexusRadius.xl),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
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
                            label = { Text("58mm") },
                            shape = CircleShape
                        )
                        FilterChip(
                            selected = widthChars == 48,
                            onClick = {
                                widthChars = 48
                                onWidthCharsChange(48)
                            },
                            label = { Text("80mm") },
                            shape = CircleShape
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
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = semantics.incomeContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Change due to customer: ${fmtMoney(currencySymbol, changeDue)}",
                            style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                            color = semantics.income,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (detail.sale.creditTotal > 0.009) {
                    Surface(
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = semantics.warningContainer,
                        modifier = Modifier.fillMaxWidth().testTag("receipt_credit_summary_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Billed to Khata Credit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantics.warning
                                )
                                if (detail.sale.paidTotal > 0.009) {
                                    Text(
                                        text = "Paid now: ${fmtMoney(currencySymbol, detail.sale.paidTotal)}",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = fmtMoney(currencySymbol, detail.sale.creditTotal),
                                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                color = semantics.warning
                            )
                        }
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
                        shape = CircleShape,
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
                    HorizontalDivider(color = semantics.borderSubtle)
                    Text("Select Paired Thermal Printer:", style = MaterialTheme.typography.labelLarge)
                    InsetSectionCard {
                        pairedDevices.forEachIndexed { idx, dev ->
                            Surface(
                                onClick = {
                                    scope.launch {
                                        val bytes = ThermalReceiptFormatter.buildEscPosBytes(org, detail, currencySymbol, widthChars)
                                        BluetoothThermalPrinterHelper.printRaw(context, dev.address, bytes)
                                            .onSuccess { onShowMessage("Sent to ${dev.name}") }
                                            .onFailure { onShowMessage(it.message ?: "Print failed") }
                                    }
                                },
                                color = androidx.compose.ui.graphics.Color.Transparent,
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
                            if (idx < pairedDevices.lastIndex) {
                                InsetRowDivider(startIndent = 44.dp)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { pdfLauncher.launch("${detail.sale.invoiceNo}.pdf") },
                        shape = CircleShape,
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
                            shape = CircleShape,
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
                            shape = CircleShape,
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
                        shape = CircleShape,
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
                        shape = CircleShape,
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

    val focusManager = LocalFocusManager.current
    val lineValidationErrors by remember(detail) {
        derivedStateOf {
            buildMap<String, String> {
                detail.items.forEach { item ->
                    val rem = (item.qty - item.returnedQty).coerceAtLeast(0.0)
                    val raw = qtyMap[item.id].orEmpty().trim()
                    if (raw.isNotEmpty()) {
                        val parsed = raw.toDoubleOrNull()
                        when {
                            parsed == null || !parsed.isFinite() -> put(item.id, "Enter a valid number")
                            parsed < 0.0 -> put(item.id, "Qty cannot be negative")
                            parsed > rem + 0.0001 -> put(item.id, "Max returnable is ${trimPosQty(rem)}")
                        }
                    }
                }
            }
        }
    }

    val estimatedRefund by remember(detail) {
        derivedStateOf {
            var total = 0.0
            detail.items.forEach { item ->
                val q = qtyMap[item.id]?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                if (q > 0.0 && item.qty > 0.0) {
                    // lineTotal already reflects allocated invoice discount and line tax (matches PosRepository.returnOrVoidInTx).
                    total += item.lineTotal * (q / item.qty)
                }
            }
            com.example.core.data.round2(total).coerceAtLeast(0.0)
        }
    }

    val paidRemaining = remember(detail.sale) { detail.sale.paidTotal.coerceAtLeast(0.0) }
    val creditRemaining = remember(detail.sale) { detail.sale.creditTotal.coerceAtLeast(0.0) }
    val alreadyRefunded = remember(detail.payments) {
        detail.payments.filter { it.amount < 0.0 }.sumOf { -it.amount }
    }

    val bucketError = remember(refundMethod, estimatedRefund, paidRemaining, creditRemaining) {
        if (estimatedRefund <= 0.005) null
        else if (refundMethod == "CREDIT_LEDGER" && estimatedRefund > creditRemaining + 0.05) {
            "Credit refund exceeds remaining credit balance (${fmtMoney(currencySymbol, creditRemaining)})."
        } else if (refundMethod != "CREDIT_LEDGER" && estimatedRefund > paidRemaining + 0.05) {
            "Paid refund exceeds remaining paid portion (${fmtMoney(currencySymbol, paidRemaining)})."
        } else null
    }

    val canConfirm = lineValidationErrors.isEmpty() &&
        estimatedRefund > 0.005 &&
        bucketError == null &&
        reason.trim().length >= 3

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Return / Void ${detail.sale.invoiceNo}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Stock is restored via append-only SALE_RETURN movements.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Remaining Paid: ${fmtMoney(currencySymbol, paidRemaining)} · Credit: ${fmtMoney(currencySymbol, creditRemaining)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (alreadyRefunded > 0.005) {
                            Text(
                                "Already refunded: ${fmtMoney(currencySymbol, alreadyRefunded)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                detail.items.forEach { item ->
                    val rem = (item.qty - item.returnedQty).coerceAtLeast(0.0)
                    val lineErr = lineValidationErrors[item.id]
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val title = if (item.variantName.isNotBlank()) "${item.productName} (${item.variantName})" else item.productName
                                Text(title, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Sold ${trimPosQty(item.qty)} ${item.unit} · Rem ${trimPosQty(rem)} · ${fmtMoney(currencySymbol, item.unitPriceSnapshot)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            NexusTextField(
                                value = qtyMap[item.id].orEmpty(),
                                onValueChange = {
                                    qtyMap[item.id] = com.example.core.util.NexusFormatters.sanitizeDecimalInput(it, maxDecimals = 3)
                                },
                                label = "Ret",
                                infoTitle = "Return Quantity",
                                infoText = "Units being returned for this line item (cannot exceed remaining returnable quantity: ${trimPosQty(rem)}).",
                                infoExample = "1",
                                isError = lineErr != null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                showClearButton = false,
                                enabled = rem > 0.0,
                                modifier = Modifier.width(120.dp)
                            )
                        }
                        if (lineErr != null) {
                            Text(lineErr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Estimated Refund", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            fmtMoney(currencySymbol, estimatedRefund),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    val methods = buildList {
                        add("CASH" to "Cash")
                        add("UPI" to "UPI")
                        if (detail.sale.customerId.isNotBlank()) add("CREDIT_LEDGER" to "Credit Ledger")
                    }
                    methods.forEach { (id, label) ->
                        FilterChip(
                            selected = refundMethod == id,
                            onClick = { refundMethod = id },
                            label = { Text(label) },
                            shape = CircleShape
                        )
                    }
                }
                if (bucketError != null) {
                    Text(bucketError, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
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
                shape = CircleShape,
                onClick = {
                    val parsed = qtyMap.mapValues {
                        it.value.toDoubleOrNull()?.takeIf { v -> v.isFinite() && v >= 0.0 } ?: 0.0
                    }
                    onConfirm(parsed, refundMethod, reason)
                },
                enabled = canConfirm,
                modifier = Modifier.testTag("confirm_return_button")
            ) { Text("Confirm Return") }
        }
    )
}
