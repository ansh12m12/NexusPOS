package com.example.core.hardware

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.core.data.AnalyticsSnapshot
import com.example.core.database.OrganisationEntity
import java.io.OutputStream
import com.example.core.util.NexusFormatters
import java.util.Date
import java.util.Locale

/**
 * Generates an A4 Business Analytics & Profit/Loss summary PDF via SAF OutputStream.
 */
object ReportPdfGenerator {
    fun writeReportPdf(
        outputStream: OutputStream,
        org: OrganisationEntity,
        snap: AnalyticsSnapshot,
        currencySymbol: String
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val doc = PdfDocument()
        try {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(8, 111, 82)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 10f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9f
        }
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }

        var y = 48f
        canvas.drawText(org.businessName, margin, y, titlePaint)
        y += 16f
        canvas.drawText("BUSINESS ANALYTICS & P&L REPORT (${snap.period.label.uppercase()})", margin, y, headingPaint)
        y += 14f
        canvas.drawText("Generated: ${NexusFormatters.formatDateTimeFull(System.currentTimeMillis())}", margin, y, mutedPaint)
        y += 12f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 22f

        val rows = listOf(
            "Gross Sales (${snap.metrics.billCount} bills)" to fmt(currencySymbol, snap.metrics.grossSales),
            "Tax Collected" to fmt(currencySymbol, snap.metrics.taxTotal),
            "Discounts Given" to fmt(currencySymbol, snap.metrics.discountTotal),
            "Cost of Goods Sold" to fmt(currencySymbol, snap.metrics.costTotal),
            "Gross Profit" to fmt(currencySymbol, snap.metrics.grossProfit),
            "Operating Expenses" to fmt(currencySymbol, snap.totalExpenses),
            "Net Profit" to fmt(currencySymbol, snap.netProfit),
            "Average Bill Value" to fmt(currencySymbol, snap.metrics.averageBill)
        )
        rows.forEach { (k, v) ->
            canvas.drawText(k, margin, y, if (k == "Net Profit") headingPaint else bodyPaint)
            canvas.drawText(v, pageWidth - margin - 110f, y, if (k == "Net Profit") headingPaint else bodyPaint)
            y += 18f
        }

        y += 10f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 20f
        canvas.drawText("PAYMENT COLLECTIONS", margin, y, headingPaint)
        y += 16f
        if (snap.paymentSplits.isEmpty()) {
            canvas.drawText("No payments recorded in this period.", margin, y, mutedPaint)
            y += 16f
        } else {
            val maxY = pageHeight - 52f
            var shown = 0
            for (sp in snap.paymentSplits) {
                if (y > maxY) {
                    canvas.drawText("...and ${snap.paymentSplits.size - shown} more", margin, y, mutedPaint)
                    y += 15f
                    break
                }
                canvas.drawText(sp.method, margin, y, bodyPaint)
                canvas.drawText(fmt(currencySymbol, sp.total), pageWidth - margin - 110f, y, bodyPaint)
                y += 15f
                shown++
            }
        }

        if (y < pageHeight - 90f) {
            y += 12f
            canvas.drawText("TOP SELLING PRODUCTS", margin, y, headingPaint)
            y += 16f
            if (snap.topProducts.isEmpty()) {
                canvas.drawText("No product sales in this period.", margin, y, mutedPaint)
                y += 16f
            } else {
                val maxY = pageHeight - 52f
                val items = snap.topProducts.take(10)
                var shown = 0
                for (tp in items) {
                    if (y > maxY) {
                        canvas.drawText("...and ${items.size - shown} more", margin, y, mutedPaint)
                        y += 15f
                        break
                    }
                    canvas.drawText("${tp.productName.take(34)}  (${NexusFormatters.formatQty(tp.qtySold)})", margin, y, bodyPaint)
                    canvas.drawText(fmt(currencySymbol, tp.revenue), pageWidth - margin - 110f, y, bodyPaint)
                    y += 15f
                    shown++
                }
            }
        }

        if (snap.expenseCategories.isNotEmpty() && y < pageHeight - 110f) {
            y += 12f
            canvas.drawText("EXPENSE BREAKDOWN", margin, y, headingPaint)
            y += 16f
            val maxY = pageHeight - 52f
            var shown = 0
            for (ec in snap.expenseCategories) {
                if (y > maxY) {
                    canvas.drawText("...and ${snap.expenseCategories.size - shown} more", margin, y, mutedPaint)
                    y += 15f
                    break
                }
                canvas.drawText(ec.category, margin, y, bodyPaint)
                canvas.drawText(fmt(currencySymbol, ec.total), pageWidth - margin - 110f, y, bodyPaint)
                y += 15f
                shown++
            }
        }

        canvas.drawText("NexusPOS Offline-First Retail OS · Figures derived from local ledger records.", margin, pageHeight - 32f, mutedPaint)
        doc.finishPage(page)
        doc.writeTo(outputStream)
        } finally {
            doc.close()
        }
    }

    private fun fmt(symbol: String, v: Double): String =
        com.example.core.util.NexusFormatters.formatMoney(symbol, v)
}
