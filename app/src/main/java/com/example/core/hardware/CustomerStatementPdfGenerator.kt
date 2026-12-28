package com.example.core.hardware

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.core.data.AgeingBuckets
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.OrganisationEntity
import java.io.OutputStream
import com.example.core.util.NexusFormatters
import java.util.Date
import java.util.Locale

/**
 * Generates clean A4 PDF customer credit statements written directly to a SAF OutputStream
 * (zero broad storage permissions required).
 */
object CustomerStatementPdfGenerator {

    fun writeStatementPdf(
        outputStream: OutputStream,
        org: OrganisationEntity,
        customer: CustomerEntity,
        entriesAsc: List<CreditLedgerEntity>,
        ageing: AgeingBuckets,
        currencySymbol: String
    ) {
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 40f
        val doc = PdfDocument()

        val titlePaint = Paint().apply {
            color = Color.rgb(13, 110, 82)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.rgb(30, 41, 59)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(51, 65, 85)
            textSize = 10f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
        }

        try {
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 48f

        fun drawHeader() {
            canvas.drawText(org.businessName, margin, y, titlePaint)
            y += 16f
            val sub = listOfNotNull(
                org.address.takeIf { it.isNotBlank() },
                org.phone.takeIf { it.isNotBlank() },
                org.gstin.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
            ).joinToString("  ·  ")
            if (sub.isNotBlank()) {
                canvas.drawText(sub, margin, y, mutedPaint)
                y += 14f
            }
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 20f

            canvas.drawText("CUSTOMER CREDIT STATEMENT", margin, y, headingPaint)
            canvas.drawText("Generated: ${NexusFormatters.formatDateFull(System.currentTimeMillis())}", pageWidth - margin - 140f, y, mutedPaint)
            y += 18f

            canvas.drawText("Customer: ${customer.name} (${customer.customerCode})", margin, y, bodyPaint)
            y += 14f
            val custInfo = listOfNotNull(
                customer.phone.takeIf { it.isNotBlank() }?.let { "Phone: $it" },
                "Segment: ${customer.segment}",
                "Credit Limit: ${fmt(currencySymbol, customer.creditLimit)}"
            ).joinToString("  ·  ")
            canvas.drawText(custInfo, margin, y, mutedPaint)
            y += 18f

            val balance = entriesAsc.sumOf {
                (if (it.debit.isFinite()) it.debit else 0.0) - (if (it.credit.isFinite()) it.credit else 0.0)
            }
            canvas.drawRect(margin, y, pageWidth - margin, y + 38f, headerBgPaint)
            canvas.drawText("Closing Balance: ${fmt(currencySymbol, balance)}", margin + 10f, y + 16f, headingPaint)
            val ageingText = "0-30d: ${fmt(currencySymbol, ageing.days0To30)}  |  31-60d: ${fmt(currencySymbol, ageing.days31To60)}  |  61-90d: ${fmt(currencySymbol, ageing.days61To90)}  |  90+d: ${fmt(currencySymbol, ageing.days90Plus)}"
            canvas.drawText(ageingText, margin + 10f, y + 30f, mutedPaint)
            y += 52f

            // Table column headers
            canvas.drawText("Date", margin, y, headingPaint)
            canvas.drawText("Type / Note", margin + 80f, y, headingPaint)
            canvas.drawText("Debit", margin + 320f, y, headingPaint)
            canvas.drawText("Credit", margin + 390f, y, headingPaint)
            canvas.drawText("Balance", margin + 455f, y, headingPaint)
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f
        }

        drawHeader()

        var runningBalance = 0.0
        for (entry in entriesAsc) {
            if (y > pageHeight - 60f) {
                canvas.drawText("Page $pageNumber", pageWidth / 2f - 18f, pageHeight - 24f, mutedPaint)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 48f
                canvas.drawText("${customer.name} — Statement (cont.)", margin, y, headingPaint)
                y += 20f
            }
            val safeDebit = if (entry.debit.isFinite()) entry.debit else 0.0
            val safeCredit = if (entry.credit.isFinite()) entry.credit else 0.0
            runningBalance += safeDebit - safeCredit
            canvas.drawText(NexusFormatters.formatDateFull(entry.createdAtMs), margin, y, bodyPaint)
            val desc = "${entry.entryType.replace("_", " ")} - ${entry.note}".take(38)
            canvas.drawText(desc, margin + 80f, y, bodyPaint)
            if (safeDebit > 0.0) {
                canvas.drawText(fmt(currencySymbol, safeDebit), margin + 320f, y, bodyPaint)
            }
            if (safeCredit > 0.0) {
                canvas.drawText(fmt(currencySymbol, safeCredit), margin + 390f, y, bodyPaint)
            }
            canvas.drawText(fmt(currencySymbol, runningBalance), margin + 455f, y, bodyPaint)
            y += 16f
        }

        if (y > pageHeight - 72f) {
            canvas.drawText("Page $pageNumber", pageWidth / 2f - 18f, pageHeight - 24f, mutedPaint)
            doc.finishPage(page)
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = 48f
        }
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 18f
        canvas.drawText("All balances are derived from immutable append-only ledger records.", margin, y, mutedPaint)
        canvas.drawText("Page $pageNumber", pageWidth / 2f - 18f, pageHeight - 24f, mutedPaint)
        doc.finishPage(page)

        doc.writeTo(outputStream)
        } finally {
            doc.close()
        }
    }

    private fun fmt(symbol: String, value: Double): String =
        com.example.core.util.NexusFormatters.formatMoney(symbol, value)
}
