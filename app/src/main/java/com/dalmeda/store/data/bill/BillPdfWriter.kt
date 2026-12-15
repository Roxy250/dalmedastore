package com.dalmeda.store.data.bill

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.dalmeda.store.core.pdf.PdfFonts
import com.dalmeda.store.core.time.TimeFormat
import com.dalmeda.store.data.ledger.Quantity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZoneId

/**
 * Writes a bill as an A4 PDF with Android's built-in PdfDocument (no printer needed).
 *
 * Layout: coloured letterhead band with the shop name, bill and customer details, shaded item table (long
 * names wrap, the header row repeats on every page, a row is never split across pages), total, and a footer
 * with the payment details (UPI QR, note, UPI id), a thank-you and the page number.
 * Everything printed comes from the saved [Bill], never from live settings, so re-creating the file
 * of an old bill gives the same result. Kannada text uses the bundled Noto Sans Kannada font.
 */
class BillPdfWriter(private val context: Context) {

    private val fonts by lazy { PdfFonts(context) }

    /** Where bill PDFs are kept (app-private, listed in file_paths.xml for sharing). */
    fun fileFor(bill: Bill): File = File(File(context.filesDir, DIR), bill.pdfFileName)

    /** Writes (or rewrites) the bill's PDF and returns the file. The file appears only when complete. */
    suspend fun write(bill: Bill, zone: ZoneId): File = withContext(Dispatchers.IO) {
        val target = fileFor(bill)
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".tmp")
        val doc = PdfDocument()
        val renderer = Renderer(doc, bill, zone)
        try {
            renderer.render()
            temp.outputStream().use { doc.writeTo(it) }
        } finally {
            renderer.release()
            doc.close()
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        target
    }

    private class Row(
        val item: StaticLayout,
        val qty: StaticLayout,
        val rate: StaticLayout,
        val amount: StaticLayout,
        val height: Float,
    )

    private class Header(
        val name: StaticLayout,
        val lines: List<StaticLayout>,
        val left: List<StaticLayout>,
        val right: List<StaticLayout>,
        val bandH: Float,
        val boxH: Float,
        val height: Float,
    )

    private inner class Renderer(
        private val doc: PdfDocument,
        private val bill: Bill,
        private val zone: ZoneId,
    ) {
        private val pageW = 595
        private val pageH = 842
        private val margin = 40f
        private val contentW = pageW - 2 * margin
        private val pad = 6f

        // Table columns (x, width)
        private val colItemX = margin
        private val colItemW = 245f
        private val colQtyX = colItemX + colItemW
        private val colQtyW = 95f
        private val colRateX = colQtyX + colQtyW
        private val colRateW = 85f
        private val colAmtX = colRateX + colRateW
        private val colAmtW = contentW - colItemW - colQtyW - colRateW

        private val ink = Color.rgb(33, 37, 41)
        private val grey = Color.rgb(108, 117, 125)
        private val accent = Color.rgb(27, 94, 75)
        private val accentSoft = Color.rgb(230, 242, 238)
        private val gold = Color.rgb(201, 162, 39)
        private val zebra = Color.rgb(246, 248, 247)

        private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
        private val rule = Paint().apply { color = Color.rgb(205, 210, 207); strokeWidth = 0.8f }

        private fun tp(size: Float, bold: Boolean = false, color: Int = ink) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) fonts.bold else fonts.regular
        }

        private val shopNamePaint = tp(30f, bold = true, color = Color.WHITE)
        private val bandText = tp(12f, color = Color.rgb(232, 244, 239))
        private val textPaint = tp(10.5f)
        private val labelPaint = tp(8.5f, bold = true, color = grey)
        private val valuePaint = tp(12.5f, bold = true)
        private val smallGrey = tp(9f, color = grey)
        private val boldPaint = tp(10.5f, bold = true)
        private val headPaint = tp(10.5f, bold = true, color = Color.WHITE)
        private val totalLabel = tp(13f, bold = true, color = accent)
        private val totalAmount = tp(19f, bold = true, color = accent)
        private val thanksPaint = tp(12f, bold = true, color = accent)
        private val payHeadPaint = tp(10f, bold = true, color = accent)

        private val qrBitmap by lazy {
            bill.shop.payQrFile.takeIf { it.isNotBlank() }
                ?.let { ShopFiles.fileIn(context, it) }
                ?.takeIf { it.exists() }
                ?.let { BitmapFactory.decodeFile(it.path) }
        }

        fun release() {
            qrBitmap?.recycle()
        }

        private fun layout(
            text: CharSequence,
            paint: TextPaint,
            width: Float,
            align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        ): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
            .setAlignment(align)
            .setIncludePad(false)
            .build()

        private fun draw(canvas: Canvas, l: StaticLayout, x: Float, y: Float) {
            canvas.save()
            canvas.translate(x, y)
            l.draw(canvas)
            canvas.restore()
        }

        private val hasPayment = bill.shop.hasPaymentDetails
        private val qrSize = 74f
        private val footerH = if (hasPayment) 100f else 44f
        private val bottomLimit = pageH - margin - footerH

        // ---- Pre-layout all rows, then split into pages ----

        private val rows: List<Row> = bill.items.map { item ->
            val name = layout(item.name, textPaint, colItemW - 2 * pad)
            val qty = layout(Quantity.display(item.quantityMilli, item.unit), textPaint, colQtyW - 2 * pad, Layout.Alignment.ALIGN_OPPOSITE)
            val rateText = item.unitPrice.format(alwaysShowPaise = false) + (item.unit?.takeIf { it.isNotBlank() }?.let { "/$it" } ?: "")
            val rate = if (item.discount.isPositive) {
                // Discounted line: the list price struck through, the price actually charged under it.
                val listText = item.listPrice.format(alwaysShowPaise = false) + (item.unit?.takeIf { it.isNotBlank() }?.let { "/$it" } ?: "")
                val both = SpannableStringBuilder(listText + "\n" + rateText)
                both.setSpan(StrikethroughSpan(), 0, listText.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                both.setSpan(ForegroundColorSpan(grey), 0, listText.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                layout(both, textPaint, colRateW - 2 * pad, Layout.Alignment.ALIGN_OPPOSITE)
            } else {
                layout(rateText, textPaint, colRateW - 2 * pad, Layout.Alignment.ALIGN_OPPOSITE)
            }
            val amount = layout(item.lineTotal.format(), boldPaint, colAmtW - 2 * pad, Layout.Alignment.ALIGN_OPPOSITE)
            val h = maxOf(name.height, qty.height, rate.height, amount.height) + 2 * 6.5f
            Row(name, qty, rate, amount, h)
        }

        private val tableHeadH = 26f
        private val savings = bill.savings
        private val totalsH = if (savings.isPositive) 64f + 44f else 64f

        private val firstHeader: Header by lazy { buildFirstHeader() }

        private fun labelValue(label: String, value: String, width: Float): List<StaticLayout> =
            listOf(layout(label, labelPaint, width), layout(value, valuePaint, width))

        private fun buildFirstHeader(): Header {
            val s = bill.shop
            val name = layout(s.name, shopNamePaint, contentW, Layout.Alignment.ALIGN_CENTER)
            val lines = ArrayList<StaticLayout>()
            listOf(s.address, s.address2).filter { it.isNotBlank() }.forEach {
                lines += layout(it, bandText, contentW, Layout.Alignment.ALIGN_CENTER)
            }
            val contact = listOfNotNull(
                s.phoneDisplay.takeIf { it.isNotBlank() }?.let { "Mobile: $it" },
                s.email.takeIf { it.isNotBlank() },
            ).joinToString("    |    ")
            if (contact.isNotEmpty()) lines += layout(contact, bandText, contentW, Layout.Alignment.ALIGN_CENTER)

            val half = contentW / 2 - 24f
            val left = labelValue("BILL NO", bill.numberLabel, half) +
                labelValue("DATE", TimeFormat.dateTime(bill.createdAt, zone), half)
            val customerValue = bill.customerName
            val right = labelValue("BILLED TO", customerValue, half) +
                (bill.customerPhone?.let { listOf(layout(com.dalmeda.store.data.customer.PhoneNumber.display(it), textPaint, half)) } ?: emptyList())

            val bandH = 22f + name.height + 6f + lines.sumOf { it.height.toDouble() + 3.0 }.toFloat() + 16f
            fun colH(l: List<StaticLayout>) = l.sumOf { it.height.toDouble() }.toFloat() + 3f * l.size
            val boxH = maxOf(colH(left), colH(right)) + 22f
            return Header(name, lines, left, right, bandH, boxH, bandH + 4f + 14f + boxH + 16f)
        }

        private val contHeaderH = 44f

        private val pages: List<List<Row>> = run {
            val result = ArrayList<List<Row>>()
            var current = ArrayList<Row>()
            var y = firstHeader.height + tableHeadH
            for (row in rows) {
                if (y + row.height > bottomLimit && current.isNotEmpty()) {
                    result += current
                    current = ArrayList()
                    y = margin + contHeaderH + tableHeadH
                }
                current += row
                y += row.height
            }
            // Totals must stay together; if they don't fit, they go on a fresh page.
            if (y + totalsH > bottomLimit) {
                result += current
                current = ArrayList()
            }
            result += current
            result
        }

        fun render() {
            pages.forEachIndexed { index, pageRows ->
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create())
                val canvas = page.canvas
                var y = if (index == 0) drawFirstHeader(canvas) else drawContinuationHeader(canvas, margin)
                y = drawTableHead(canvas, y)
                pageRows.forEachIndexed { i, row -> y = drawRow(canvas, row, y, shaded = i % 2 == 1) }
                if (index == pages.lastIndex) drawTotals(canvas, y)
                drawFooter(canvas, index + 1)
                doc.finishPage(page)
            }
        }

        private fun drawFirstHeader(canvas: Canvas): Float {
            val h = firstHeader
            // Coloured band across the top of the page with a thin gold line under it.
            canvas.drawRect(0f, 0f, pageW.toFloat(), h.bandH, fill(accent))
            canvas.drawRect(0f, h.bandH, pageW.toFloat(), h.bandH + 4f, fill(gold))
            var y = 22f
            draw(canvas, h.name, margin, y)
            y += h.name.height + 6f
            h.lines.forEach {
                draw(canvas, it, margin, y)
                y += it.height + 3f
            }

            // Bill number / date on the left, customer on the right, in a soft box.
            val boxTop = h.bandH + 4f + 14f
            canvas.drawRoundRect(RectF(margin, boxTop, margin + contentW, boxTop + h.boxH), 8f, 8f, fill(accentSoft))
            var ly = boxTop + 11f
            h.left.forEach { draw(canvas, it, margin + 14f, ly); ly += it.height + 3f }
            var ry = boxTop + 11f
            h.right.forEach { draw(canvas, it, margin + contentW / 2 + 10f, ry); ry += it.height + 3f }
            return h.height
        }

        private fun drawContinuationHeader(canvas: Canvas, top: Float): Float {
            val title = layout("${bill.shop.name}  -  Bill No: ${bill.numberLabel} (continued)", tp(11f, bold = true, color = accent), contentW)
            draw(canvas, title, margin, top + 6f)
            val y = top + contHeaderH - 12f
            canvas.drawRect(margin, y, margin + contentW, y + 2f, fill(gold))
            return top + contHeaderH
        }

        private fun drawTableHead(canvas: Canvas, top: Float): Float {
            canvas.drawRoundRect(RectF(margin, top, margin + contentW, top + tableHeadH), 4f, 4f, fill(accent))
            val y = top + 6f
            draw(canvas, layout("Item", headPaint, colItemW - 2 * pad), colItemX + pad, y)
            draw(canvas, layout("Quantity", headPaint, colQtyW - 2 * pad, Layout.Alignment.ALIGN_OPPOSITE), colQtyX + pad, y)
            draw(canvas, layout("Rate", headPaint, colRateW - 2 * pad, Layout.Alignment.ALIGN_OPPOSITE), colRateX + pad, y)
            draw(canvas, layout("Amount", headPaint, colAmtW - 2 * pad, Layout.Alignment.ALIGN_OPPOSITE), colAmtX + pad, y)
            return top + tableHeadH
        }

        private fun drawRow(canvas: Canvas, row: Row, top: Float, shaded: Boolean): Float {
            if (shaded) canvas.drawRect(margin, top, margin + contentW, top + row.height, fill(zebra))
            val y = top + 6.5f
            draw(canvas, row.item, colItemX + pad, y)
            draw(canvas, row.qty, colQtyX + pad, y)
            draw(canvas, row.rate, colRateX + pad, y)
            draw(canvas, row.amount, colAmtX + pad, y)
            val bottom = top + row.height
            canvas.drawLine(margin, bottom, margin + contentW, bottom, rule)
            return bottom
        }

        private fun drawTotals(canvas: Canvas, top: Float) {
            var y = top + 14f
            val boxW = 250f
            val boxH = 42f
            val left = margin + contentW - boxW
            if (savings.isPositive) {
                // Items at list prices, then the discount, then the total below.
                val l1 = layout("Items total", textPaint, 110f)
                val a1 = layout(bill.subtotal.format(), textPaint, boxW - 110f - 28f, Layout.Alignment.ALIGN_OPPOSITE)
                draw(canvas, l1, left + 14f, y)
                draw(canvas, a1, left + 14f + 110f, y)
                y += l1.height + 4f
                val l2 = layout("Discount", tp(10.5f, bold = true, color = accent), 110f)
                val a2 = layout("-" + savings.format(), tp(10.5f, bold = true, color = accent), boxW - 110f - 28f, Layout.Alignment.ALIGN_OPPOSITE)
                draw(canvas, l2, left + 14f, y)
                draw(canvas, a2, left + 14f + 110f, y)
                y += l2.height + 10f
            }
            canvas.drawRoundRect(RectF(left, y, margin + contentW, y + boxH), 8f, 8f, fill(accentSoft))
            val label = layout("Total payable", totalLabel, 110f)
            val amount = layout(bill.total.format(alwaysShowPaise = false), totalAmount, boxW - 110f - 28f, Layout.Alignment.ALIGN_OPPOSITE)
            draw(canvas, label, left + 14f, y + (boxH - label.height) / 2f)
            draw(canvas, amount, left + 14f + 110f, y + (boxH - amount.height) / 2f)
            val count = layout("Items: ${bill.items.size}", smallGrey, 150f)
            draw(canvas, count, margin + pad, y + (boxH - count.height) / 2f)
        }

        /**
         * Footer on every page: payment details on the left (QR, note, UPI id), thank-you and page number
         * on the right. The shop's name and phone are already in the letterhead, so they are not repeated.
         */
        private fun drawFooter(canvas: Canvas, pageNumber: Int) {
            val top = pageH - margin - footerH + 8f
            canvas.drawRect(margin, top, margin + contentW, top + 1.5f, fill(gold))
            val inner = top + 10f

            var textLeft = margin
            if (hasPayment) {
                val qr = qrBitmap
                if (qr != null) {
                    canvas.drawBitmap(qr, null, RectF(margin, inner, margin + qrSize, inner + qrSize), Paint(Paint.FILTER_BITMAP_FLAG))
                    textLeft = margin + qrSize + 12f
                }
                val textW = contentW - 190f - 12f - (textLeft - margin)
                var y = inner + 2f
                val head = layout("Payment details", payHeadPaint, textW)
                draw(canvas, head, textLeft, y); y += head.height + 3f
                if (bill.shop.payNote.isNotBlank()) {
                    val note = layout(bill.shop.payNote, textPaint, textW)
                    draw(canvas, note, textLeft, y); y += note.height + 3f
                }
                if (bill.shop.upiId.isNotBlank()) {
                    val upi = layout("UPI: " + bill.shop.upiId, boldPaint, textW)
                    draw(canvas, upi, textLeft, y)
                }
            }

            val rightW = 190f
            val thanks = layout("Thank you for shopping with us!", thanksPaint, rightW, Layout.Alignment.ALIGN_OPPOSITE)
            val rightX = margin + contentW - rightW
            if (hasPayment) {
                draw(canvas, thanks, rightX, inner + 2f)
                val pageLabel = layout("Page $pageNumber of ${pages.size}", smallGrey, rightW, Layout.Alignment.ALIGN_OPPOSITE)
                draw(canvas, pageLabel, rightX, inner + 2f + thanks.height + 4f)
            } else {
                val centered = layout("Thank you for shopping with us!", thanksPaint, contentW, Layout.Alignment.ALIGN_CENTER)
                draw(canvas, centered, margin, inner)
                val pageLabel = layout("Page $pageNumber of ${pages.size}", smallGrey, contentW, Layout.Alignment.ALIGN_CENTER)
                draw(canvas, pageLabel, margin, inner + centered.height + 3f)
            }
        }
    }

    companion object {
        const val DIR = "bills"
    }
}
