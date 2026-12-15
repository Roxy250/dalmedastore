package com.dalmeda.store.feature.customer

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.dalmeda.store.R
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.pdf.PdfFonts
import com.dalmeda.store.core.time.TimeFormat
import com.dalmeda.store.data.customer.Customer
import com.dalmeda.store.data.ledger.EntryType
import com.dalmeda.store.data.ledger.Quantity
import com.dalmeda.store.data.ledger.Statement
import com.dalmeda.store.data.ledger.StatementLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZoneId

/**
 * Writes an A4 customer statement PDF using Android's built-in PdfDocument
 * (no extra library). Reversed entries are left out: the customer sees only
 * entries that count, oldest first, with a running balance.
 */
class StatementPdfWriter(private val context: Context) {

    private val fonts by lazy { PdfFonts(context) }

    suspend fun write(customer: Customer, statement: Statement, zone: ZoneId, now: Long): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "statements").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // keep only the latest
        val safeName = customer.name.filter { it.isLetterOrDigit() || it == ' ' }.trim().replace(' ', '_').ifEmpty { "Customer" }
        val file = File(dir, "Statement_${safeName}_${TimeFormat.date(now, zone).replace(' ', '_')}.pdf")

        val doc = PdfDocument()
        try {
            Renderer(doc, customer, statement, zone, now).render()
            file.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        file
    }

    private inner class Renderer(
        private val doc: PdfDocument,
        private val customer: Customer,
        private val statement: Statement,
        private val zone: ZoneId,
        private val now: Long,
    ) {
        private val pageW = 595
        private val pageH = 842
        private val margin = 40f
        private val rowH = 18f

        // Column right edges for amounts; details column between date and credit.
        private val xDate = margin
        private val xDetails = margin + 72f
        private val xCreditRight = 400f
        private val xPaymentRight = 478f
        private val xBalanceRight = pageW - margin

        private val title = paint(18f, bold = true)
        private val heading = paint(11f, bold = true)
        private val body = paint(10f)
        private val bodyRight = paint(10f).apply { textAlign = Paint.Align.RIGHT }
        private val headRight = paint(10f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        private val small = paint(8.5f).apply { color = Color.DKGRAY }
        private val rule = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.8f }

        private var pageNo = 0
        private lateinit var page: PdfDocument.Page
        private lateinit var canvas: Canvas
        private var y = 0f

        fun render() {
            newPage(first = true)
            val lines = statement.effectiveLinesOldestFirst
            if (lines.isEmpty()) {
                canvas.drawText("No entries.", xDate, y + rowH, body)
            }
            for (line in lines) {
                if (y + rowH > pageH - margin - 20f) {
                    finishPage()
                    newPage(first = false)
                }
                drawRow(line)
            }
            // Closing balance
            if (y + rowH * 2 > pageH - margin - 20f) {
                finishPage(); newPage(first = false)
            }
            y += 6f
            canvas.drawLine(margin, y, xBalanceRight, y, rule)
            y += rowH
            canvas.drawText("Balance as of ${TimeFormat.date(now, zone)}", xDetails, y, heading)
            canvas.drawText(balanceText(statement.balance), xBalanceRight, y, headRight)
            finishPage()
        }

        private fun newPage(first: Boolean) {
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            canvas = page.canvas
            y = margin

            if (first) {
                y += 18f
                canvas.drawText(context.getString(R.string.app_name), margin, y, title)
                y += 16f
                canvas.drawText("Customer statement", margin, y, body)
                y += 24f
                canvas.drawText(customer.name, margin, y, heading)
                customer.phoneDisplay?.let { canvas.drawText("Mobile: $it", xBalanceRight - 160f, y, body) }
                y += 14f
                canvas.drawText(
                    "Customer since ${TimeFormat.date(customer.createdAt, zone)}   ·   Printed ${TimeFormat.dateTime(now, zone)}",
                    margin, y, small,
                )
                y += 22f
                // Summary box
                canvas.drawText("Total credit: ${statement.totalCredit.format(alwaysShowPaise = true)}", margin, y, body)
                canvas.drawText("Total paid: ${statement.totalPaid.format(alwaysShowPaise = true)}", margin + 180f, y, body)
                canvas.drawText(balanceText(statement.balance), xBalanceRight, y, headRight)
                y += 22f
            } else {
                y += 10f
                canvas.drawText("${customer.name} — statement (continued)", margin, y, small)
                y += 16f
            }

            // Table header
            canvas.drawText("Date", xDate, y, heading)
            canvas.drawText("Details", xDetails, y, heading)
            canvas.drawText("Credit", xCreditRight, y, headRight)
            canvas.drawText("Payment", xPaymentRight, y, headRight)
            canvas.drawText("Balance", xBalanceRight, y, headRight)
            y += 5f
            canvas.drawLine(margin, y, xBalanceRight, y, rule)
            y += 3f
        }

        private fun drawRow(line: StatementLine) {
            val e = line.entry
            y += rowH
            canvas.drawText(TimeFormat.date(e.occurredAt, zone), xDate, y, body)
            canvas.drawText(fit(details(line), xCreditRight - 60f - xDetails), xDetails, y, body)
            val amount = e.amount.format(showSymbol = false, alwaysShowPaise = true)
            if (e.type == EntryType.CREDIT) canvas.drawText(amount, xCreditRight, y, bodyRight)
            else canvas.drawText(amount, xPaymentRight, y, bodyRight)
            line.balanceAfter?.let { canvas.drawText(it.format(showSymbol = false, alwaysShowPaise = true), xBalanceRight, y, bodyRight) }
        }

        private fun details(line: StatementLine): String {
            val e = line.entry
            val parts = ArrayList<String>()
            if (e.items.isNotEmpty()) {
                parts += e.items.joinToString(", ") { "${it.name} ×${Quantity.format(it.quantityMilli)}" }
            }
            e.note?.let { parts += it }
            if (parts.isEmpty()) parts += if (e.type == EntryType.PAYMENT) "Payment received" else "Credit"
            return parts.joinToString(" · ")
        }

        private fun balanceText(balance: Money): String = when {
            balance.isPositive -> "Amount due: ${balance.format(alwaysShowPaise = true)}"
            balance.isNegative -> "Advance: ${balance.abs().format(alwaysShowPaise = true)}"
            else -> "Settled: ₹0.00"
        }

        private fun fit(text: String, width: Float): String {
            if (body.measureText(text) <= width) return text
            var end = text.length
            while (end > 0 && body.measureText(text.substring(0, end) + "…") > width) end--
            return text.substring(0, end) + "…"
        }

        private fun finishPage() {
            canvas.drawText("Page $pageNo", xBalanceRight - 40f, pageH - margin / 2, small)
            doc.finishPage(page)
        }

        private fun paint(size: Float, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            color = Color.BLACK
            typeface = if (bold) fonts.bold else fonts.regular
        }
    }
}
