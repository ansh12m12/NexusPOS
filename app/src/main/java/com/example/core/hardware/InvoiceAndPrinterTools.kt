package com.example.core.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.ContextCompat
import com.example.core.data.SaleDetail
import com.example.core.data.round2
import com.example.core.database.OrganisationEntity
import com.example.core.util.NexusFormatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.util.Locale
import java.util.UUID

/**
 * Generates GST-ready A4 PDF invoices written directly to a SAF OutputStream
 * (zero broad storage permissions required).
 */
object InvoicePdfGenerator {
    fun writeInvoicePdf(
        outputStream: OutputStream,
        org: OrganisationEntity,
        detail: SaleDetail,
        currencySymbol: String
    ) {
        val sale = detail.sale
        val pageWidth = 595
        val pageHeight = 842
        val margin = 38f
        val doc = PdfDocument()

        val titlePaint = Paint().apply {
            color = Color.rgb(13, 110, 82)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.rgb(30, 41, 59)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(51, 65, 85)
            textSize = 9.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }
        val fillPaint = Paint().apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
        }

        try {
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 46f

        canvas.drawText(org.businessName, margin, y, titlePaint)
        val docTitle = when (sale.docType) {
            "QUOTATION" -> "QUOTATION"
            "SALES_ORDER" -> "SALES ORDER"
            else -> if (org.taxScheme == "GST") "TAX INVOICE" else "INVOICE"
        }
        canvas.drawText(docTitle, pageWidth - margin - 105f, y, headingPaint)
        y += 15f

        val orgMeta = listOfNotNull(
            org.address.takeIf { it.isNotBlank() },
            org.phone.takeIf { it.isNotBlank() },
            org.gstin.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
        ).joinToString("  ·  ")
        if (orgMeta.isNotBlank()) {
            canvas.drawText(orgMeta, margin, y, mutedPaint)
            y += 14f
        }
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 18f

        canvas.drawText("Invoice No: ${sale.invoiceNo}", margin, y, headingPaint)
        canvas.drawText("Date: ${NexusFormatters.formatDateTimeFull(sale.createdAtMs)}", pageWidth - margin - 190f, y, bodyPaint)
        y += 14f
        canvas.drawText("Bill To: ${sale.customerName}", margin, y, bodyPaint)
        canvas.drawText("Cashier: ${sale.cashierName}", pageWidth - margin - 190f, y, bodyPaint)
        y += 14f
        canvas.drawText("Status: ${sale.status.replace("_", " ")} · Tax Mode: ${if (sale.taxInclusive) "Inclusive" else "Exclusive"}", margin, y, mutedPaint)
        y += 14f
        if (sale.amendedFrom.isNotBlank()) {
            canvas.drawText("Amended revision (from previous cancelled document)", margin, y, mutedPaint)
            y += 13f
        }
        if (sale.appliedPricingRuleSummary.isNotBlank()) {
            canvas.drawText("Promo Applied: ${sale.appliedPricingRuleSummary}", margin, y, mutedPaint)
            y += 13f
        }
        y += 4f

        canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 10f, fillPaint)
        canvas.drawText("Item (SKU / HSN)", margin + 4f, y + 3f, headingPaint)
        canvas.drawText("Qty", margin + 235f, y + 3f, headingPaint)
        canvas.drawText("Rate", margin + 285f, y + 3f, headingPaint)
        canvas.drawText("Disc", margin + 345f, y + 3f, headingPaint)
        canvas.drawText("Tax", margin + 400f, y + 3f, headingPaint)
        canvas.drawText("Total", margin + 462f, y + 3f, headingPaint)
        y += 22f

        for (item in detail.items) {
            if (y > pageHeight - 130f) {
                canvas.drawText("Page $pageNumber", pageWidth / 2f - 16f, pageHeight - 24f, mutedPaint)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 46f
                canvas.drawText("${sale.invoiceNo} (cont.)", margin, y, headingPaint)
                y += 18f
            }
            val label = buildString {
                append(item.productName.take(28))
                if (item.hsnCode.isNotBlank()) append(" [HSN:${item.hsnCode}]")
            }
            canvas.drawText(label, margin + 4f, y, bodyPaint)
            canvas.drawText("${trimQty(item.qty)} ${item.unit}", margin + 235f, y, bodyPaint)
            canvas.drawText(if (item.isFreeItem) "FREE" else fmt(currencySymbol, item.unitPriceSnapshot), margin + 285f, y, bodyPaint)
            canvas.drawText(fmt(currencySymbol, item.discountAmount), margin + 345f, y, bodyPaint)
            canvas.drawText("${trimQty(item.taxRatePercent)}%", margin + 400f, y, bodyPaint)
            canvas.drawText(fmt(currencySymbol, item.lineTotal), margin + 462f, y, bodyPaint)
            if (kotlin.math.abs(item.conversionFactor - 1.0) > 0.0001) {
                y += 11f
                canvas.drawText("Base stock: ${trimQty(item.stockQty)} (factor ×${trimQty(item.conversionFactor)})", margin + 12f, y, mutedPaint)
            }
            if (item.appliedRuleTitle.isNotBlank()) {
                y += 11f
                val tag = if (item.isFreeItem) "FREE promo: ${item.appliedRuleTitle}" else "Promo: ${item.appliedRuleTitle}"
                canvas.drawText(tag, margin + 12f, y, mutedPaint)
            }
            if (item.returnedQty > 0.0) {
                y += 11f
                canvas.drawText("Returned: ${trimQty(item.returnedQty)} ${item.unit}", margin + 12f, y, mutedPaint)
            }
            y += 16f
        }

        if (y > pageHeight - 170f) {
            canvas.drawText("Page $pageNumber", pageWidth / 2f - 16f, pageHeight - 24f, mutedPaint)
            doc.finishPage(page)
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = 46f
            canvas.drawText("${sale.invoiceNo} — Summary (cont.)", margin, y, headingPaint)
            y += 18f
        }
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 18f

        val cgst = round2(sale.taxTotal / 2.0)
        val sgst = round2(sale.taxTotal - cgst)
        canvas.drawText("Subtotal:", pageWidth - 200f, y, bodyPaint)
        canvas.drawText(fmt(currencySymbol, sale.subtotal), pageWidth - 115f, y, bodyPaint)
        y += 14f
        canvas.drawText("Discounts:", pageWidth - 200f, y, bodyPaint)
        canvas.drawText("-${fmt(currencySymbol, sale.discountTotal)}", pageWidth - 115f, y, bodyPaint)
        y += 14f
        if (org.taxScheme == "GST") {
            canvas.drawText("CGST:", pageWidth - 200f, y, mutedPaint)
            canvas.drawText(fmt(currencySymbol, cgst), pageWidth - 115f, y, mutedPaint)
            y += 13f
            canvas.drawText("SGST:", pageWidth - 200f, y, mutedPaint)
            canvas.drawText(fmt(currencySymbol, sgst), pageWidth - 115f, y, mutedPaint)
            y += 14f
        } else if (sale.taxTotal > 0.0) {
            canvas.drawText("Tax (${org.taxScheme}):", pageWidth - 200f, y, bodyPaint)
            canvas.drawText(fmt(currencySymbol, sale.taxTotal), pageWidth - 115f, y, bodyPaint)
            y += 14f
        }

        canvas.drawRect(pageWidth - 210f, y - 10f, pageWidth - margin, y + 12f, fillPaint)
        canvas.drawText("Grand Total:", pageWidth - 200f, y + 5f, headingPaint)
        canvas.drawText(fmt(currencySymbol, sale.grandTotal), pageWidth - 115f, y + 5f, headingPaint)
        y += 28f

        if (detail.payments.isNotEmpty()) {
            canvas.drawText("Payments", margin, y, headingPaint)
            y += 14f
            detail.payments.forEach { p ->
                val ref = p.reference.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                canvas.drawText("${p.method}$ref: ${fmt(currencySymbol, p.amount)}", margin, y, bodyPaint)
                y += 13f
            }
        }
        if (sale.notes.isNotBlank()) {
            y += 8f
            canvas.drawText("Notes: ${sale.notes}", margin, y, mutedPaint)
        }

        canvas.drawText("Thank you for your business! Powered by NexusPOS.", margin, pageHeight - 40f, mutedPaint)
        canvas.drawText("Page $pageNumber", pageWidth / 2f - 16f, pageHeight - 24f, mutedPaint)
        doc.finishPage(page)

        doc.writeTo(outputStream)
        } finally {
            doc.close()
        }
    }

    private fun fmt(symbol: String, value: Double): String =
        NexusFormatters.formatMoney(symbol, value)

    private fun trimQty(qty: Double): String =
        NexusFormatters.formatQty(qty)
}

/**
 * Formats thermal receipts for both 58 mm (32 columns) and 80 mm (48 columns) printers,
 * plus raw ESC/POS bytes for Bluetooth SPP printing.
 */
object ThermalReceiptFormatter {

    fun formatText(
        org: OrganisationEntity,
        detail: SaleDetail,
        currencySymbol: String,
        widthChars: Int = 32
    ): String {
        val w = widthChars.coerceIn(28, 64)
        val sep = "-".repeat(w)
        val sale = detail.sale
        val sb = StringBuilder()

        fun center(text: String) {
            val clean = text.take(w)
            val pad = ((w - clean.length) / 2).coerceAtLeast(0)
            sb.appendLine(" ".repeat(pad) + clean)
        }

        fun pair(left: String, right: String) {
            val maxLeft = (w - right.length - 1).coerceAtLeast(4)
            val l = left.take(maxLeft)
            val gap = (w - l.length - right.length).coerceAtLeast(1)
            sb.appendLine(l + " ".repeat(gap) + right)
        }

        center(org.businessName.uppercase())
        if (org.address.isNotBlank()) center(org.address)
        if (org.phone.isNotBlank()) center("Tel: ${org.phone}")
        if (org.gstin.isNotBlank()) center("GSTIN: ${org.gstin}")
        sb.appendLine(sep)
        pair("Doc: ${sale.invoiceNo}", sale.docType.take(7))
        if (sale.amendedFrom.isNotBlank()) pair("Revision:", "AMENDED")
        pair("Date:", NexusFormatters.formatCompactReceiptDate(sale.createdAtMs))
        pair("Customer:", sale.customerName)
        pair("Cashier:", sale.cashierName)
        if (sale.appliedPricingRuleSummary.isNotBlank()) {
            pair("Promo:", sale.appliedPricingRuleSummary)
        }
        sb.appendLine(sep)
        pair("Item / Qty x Rate", "Total")
        sb.appendLine(sep)

        for (item in detail.items) {
            val title = if (item.variantName.isNotBlank()) "${item.productName} (${item.variantName})" else item.productName
            sb.appendLine(title.take(w))
            val qtyStr = com.example.core.data.WeightUnitHelper.formatQty(item.qty)
            val unitLabel = com.example.core.data.WeightUnitHelper.shortUnitLabel(item.unit)
            val left = if (item.isFreeItem) {
                "  $qtyStr $unitLabel [FREE]"
            } else {
                "  $qtyStr $unitLabel x ${NexusFormatters.formatDecimal2(item.unitPriceSnapshot)}"
            }
            val right = NexusFormatters.formatMoney(currencySymbol, item.lineTotal)
            pair(left, right)
            if (kotlin.math.abs(item.conversionFactor - 1.0) > 0.0001) {
                pair("  Conv", "${com.example.core.data.WeightUnitHelper.formatQty(item.stockQty)} base units")
            }
            if (item.discountAmount > 0.0) {
                pair("  Disc", "-${NexusFormatters.formatDecimal2(item.discountAmount)}")
            }
            if (item.appliedRuleTitle.isNotBlank()) {
                sb.appendLine("  Promo: ${item.appliedRuleTitle}".take(w))
            }
            if (item.returnedQty > 0.0) {
                pair("  Returned", "${com.example.core.data.WeightUnitHelper.formatQty(item.returnedQty)} $unitLabel")
            }
        }

        sb.appendLine(sep)
        pair("Subtotal", money(currencySymbol, sale.subtotal))
        if (sale.discountTotal > 0.0) pair("Discount", "-${money(currencySymbol, sale.discountTotal)}")
        if (org.taxScheme == "GST" && sale.taxTotal > 0.0) {
            val cgst = round2(sale.taxTotal / 2.0)
            val sgst = round2(sale.taxTotal - cgst)
            pair("CGST", money(currencySymbol, cgst))
            pair("SGST", money(currencySymbol, sgst))
        } else if (sale.taxTotal > 0.0) {
            pair("Tax", money(currencySymbol, sale.taxTotal))
        }
        sb.appendLine("=".repeat(w))
        pair("GRAND TOTAL", money(currencySymbol, sale.grandTotal))
        sb.appendLine("=".repeat(w))

        detail.payments.forEach { p ->
            pair(p.method, money(currencySymbol, p.amount))
        }
        sb.appendLine(sep)
        center("Thank you! Visit again.")
        return sb.toString()
    }

    fun buildEscPosBytes(
        org: OrganisationEntity,
        detail: SaleDetail,
        currencySymbol: String,
        widthChars: Int = 32
    ): ByteArray {
        val out = ByteArrayOutputStream()
        // Initialize printer
        out.write(byteArrayOf(0x1B, 0x40))
        // Left align + normal text
        out.write(byteArrayOf(0x1B, 0x61, 0x00))
        val text = formatText(org, detail, currencySymbol, widthChars)
            .replace("₹", "Rs.")
            .replace("€", "EUR ")
            .replace("£", "GBP ")
        out.write(text.toByteArray(Charset.forName("ASCII")))
        // Feed 4 lines + partial cut
        out.write(byteArrayOf(0x1B, 0x64, 0x04))
        out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }

    private fun money(symbol: String, v: Double): String =
        NexusFormatters.formatMoney(symbol, v)

    private fun trimQty(q: Double): String =
        NexusFormatters.formatQty(q)
}

data class PairedPrinterDevice(
    val name: String,
    val address: String
)

object BluetoothThermalPrinterHelper {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun hasConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun listPairedDevices(context: Context): Result<List<PairedPrinterDevice>> {
        if (!hasConnectPermission(context)) {
            return Result.failure(SecurityException("Bluetooth permission is required to view paired printers."))
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter = manager?.adapter
            ?: return Result.failure(IllegalStateException("Bluetooth is not available on this device."))
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Turn on Bluetooth to connect to a thermal printer."))
        }
        val devices = adapter.bondedDevices
            .orEmpty()
            .map { PairedPrinterDevice(name = it.name ?: "Printer", address = it.address) }
            .sortedBy { it.name.lowercase() }
        return Result.success(devices)
    }

    @SuppressLint("MissingPermission")
    suspend fun printRaw(
        context: Context,
        deviceAddress: String,
        escPosBytes: ByteArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (deviceAddress.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Select a valid printer address."))
        }
        if (!hasConnectPermission(context)) {
            return@withContext Result.failure(SecurityException("Bluetooth permission denied."))
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter
            ?: return@withContext Result.failure(IllegalStateException("Bluetooth unavailable."))
        if (!adapter.isEnabled) {
            return@withContext Result.failure(IllegalStateException("Bluetooth is turned off."))
        }
        return@withContext try {
            val device = adapter.getRemoteDevice(deviceAddress)
            device.createRfcommSocketToServiceRecord(SPP_UUID).use { socket ->
                socket.connect()
                socket.outputStream.use { os ->
                    os.write(escPosBytes)
                    os.flush()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not print to $deviceAddress: ${e.message ?: "connection failed"}"))
        }
    }
}

/**
 * Native Android PrintManager bridge that sends GST-ready A4 PDF invoices
 * directly to Wi-Fi/Mopria printers or "Save as PDF" with zero extra permissions.
 */
object InvoicePrintHelper {
    fun printInvoice(
        context: Context,
        org: OrganisationEntity,
        detail: SaleDetail,
        currencySymbol: String
    ): Result<Unit> {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return Result.failure(IllegalStateException("System Print Service is unavailable on this device."))
        val jobName = "NexusPOS_${detail.sale.invoiceNo}"
        return try {
            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor?,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onWriteCancelled()
                        return
                    }
                    val fd = destination?.fileDescriptor
                    if (fd == null) {
                        callback?.onWriteFailed("Print destination unavailable.")
                        return
                    }
                    try {
                        FileOutputStream(fd).use { out ->
                            InvoicePdfGenerator.writeInvoicePdf(out, org, detail, currencySymbol)
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.message ?: "Unable to render invoice PDF.")
                    }
                }
            }
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not open print dialog: ${e.message ?: "unknown error"}"))
        }
    }
}

