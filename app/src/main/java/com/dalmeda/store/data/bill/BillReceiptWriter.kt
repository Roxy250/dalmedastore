package com.dalmeda.store.data.bill

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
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
 * Draws a saved bill as a slim black-and-white shop receipt (a PNG image, like the till slips at a
 * supermarket). Pure black on white, no colour. The height follows the content. Everything printed comes
 * from the saved [Bill] (names, prices, discounts, payment details), never from live settings or the price
 * list, so an old bill always looks the same. Kannada names use the bundled Noto Sans Kannada font.
 */
class BillReceiptWriter(private val context: Context) {

    private val fonts by lazy { PdfFonts(context) }

    fun fileFor(bill: Bill): File = File(File(context.filesDir, BillPdfWriter.DIR), "Receipt_${bill.numberLabel}_${bill.id.take(8)}.png")

    /** Writes (or rewrites) the receipt image and returns the file. The file appears only when complete. */
    suspend fun write(bill: Bill, zone: ZoneId): File = withContext(Dispatchers.IO) {
        val target = fileFor(bill)
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".tmp")
        val bitmap = render(bill, zone)
        try {
            temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            bitmap.recycle()
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        target
    }

    // Logical size in "points"; the image is drawn SCALE times larger so text stays sharp when shared.
    private val width = 384f
    private val margin = 16f
    private val contentW = width - 2 * margin
    private val scale = 2f

    private fun tp(size: Float, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        color = Color.BLACK
        typeface = if (bold) fonts.bold else fonts.regular
    }

    private fun layout(text: CharSequence, paint: TextPaint, w: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL) =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, w.toInt().coerceAtLeast(1))
            .setAlignment(align)
            .setIncludePad(false)
            .build()

    /** One thing to draw, positioned from the top. Measured first so the bitmap can be the right height. */
    private sealed interface Block {
        val height: Float
    }

    private class Text(val layout: StaticLayout, val x: Float, override val height: Float = layout.height.toFloat()) : Block
    private class TwoCols(val left: StaticLayout, val right: StaticLayout, override val height: Float) : Block
    private class Rule(override val height: Float = 12f) : Block
    private class Gap(override val height: Float) : Block
    private class Qr(val bitmap: Bitmap, val size: Float, override val height: Float = size) : Block

    private fun render(bill: Bill, zone: ZoneId): Bitmap {
        val small = tp(10f)
        val normal = tp(11f)
        val bold = tp(11f, bold = true)
        val shopName = tp(18f, bold = true)
        val totalPaint = tp(16f, bold = true)
        val center = Layout.Alignment.ALIGN_CENTER
        val right = Layout.Alignment.ALIGN_OPPOSITE
        val blocks = ArrayList<Block>()

        fun centered(text: String, paint: TextPaint) {
            if (text.isNotBlank()) blocks += Text(layout(text, paint, contentW, center), margin)
        }
        fun twoCols(l: String, r: String, lp: TextPaint, rp: TextPaint = lp, rightW: Float = 110f) {
            val rl = layout(r, rp, rightW, right)
            val ll = layout(l, lp, contentW - rightW - 8f)
            blocks += TwoCols(ll, rl, maxOf(ll.height, rl.height).toFloat())
        }

        // ---- Shop ----
        centered(bill.shop.name, shopName)
        blocks += Gap(2f)
        centered(bill.shop.address, small)
        centered(bill.shop.address2, small)
        val contact = listOf(bill.shop.phone, bill.shop.email).filter { it.isNotBlank() }.joinToString("  ")
        centered(contact, small)
        blocks += Rule()

        // ---- Bill and customer ----
        twoCols("Bill No: ${bill.numberLabel}", TimeFormat.dateTime(bill.createdAt, zone), bold, small, rightW = 150f)
        blocks += Gap(2f)
        val who = bill.customerName + (bill.customerPhone?.takeIf { it.isNotBlank() }?.let { "  $it" } ?: "")
        blocks += Text(layout(who, normal, contentW), margin)
        blocks += Rule()

        // ---- Items: name on its own line (wraps), then "qty x rate" on the left and the amount on the right ----
        bill.items.forEach { item ->
            blocks += Text(layout(item.name, bold, contentW), margin)
            val per = item.unit?.takeIf { it.isNotBlank() }?.let { "/$it" } ?: ""
            val qtyRate = Quantity.display(item.quantityMilli, item.unit) + "  x  " + item.unitPrice.format(alwaysShowPaise = false) + per
            twoCols(qtyRate, item.lineTotal.format(), normal, bold)
            if (item.discount.isPositive) {
                val was = item.listPrice.format(alwaysShowPaise = false) + per
                blocks += Text(layout("Price list $was, saved ${item.discount.format()}", small, contentW), margin)
            }
            blocks += Gap(6f)
        }
        blocks += Rule()

        // ---- Totals ----
        twoCols("Items: ${bill.items.size}", "", small)
        if (bill.savings.isPositive) {
            twoCols("Items total", bill.subtotal.format(), normal)
            twoCols("Discount", "-" + bill.savings.format(), normal)
        }
        blocks += Gap(2f)
        twoCols("TOTAL", bill.total.format(), totalPaint, rightW = 180f)
        blocks += Rule()

        // ---- Payment details, if the shop has set them up ----
        val shop = bill.shop
        val qr = shop.payQrFile.takeIf { it.isNotBlank() }
            ?.let { ShopFiles.fileIn(context, it) }?.takeIf { it.exists() }
            ?.let { BitmapFactory.decodeFile(it.path) }
            ?.let { blackAndWhite(it) }
        if (shop.hasPaymentDetails) {
            centered("Payment details", bold)
            centered(shop.payNote, small)
            if (qr != null) {
                blocks += Gap(4f)
                blocks += Qr(qr, 130f)
                blocks += Gap(2f)
            }
            if (shop.upiId.isNotBlank()) centered("UPI: ${shop.upiId}", normal)
            blocks += Rule()
        }
        centered("Thank you for shopping with us!", bold)
        centered("Please visit again", small)

        val totalH = margin + blocks.sumOf { it.height.toDouble() }.toFloat() + margin
        val bitmap = Bitmap.createBitmap((width * scale).toInt(), (totalH * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        val dash = Paint().apply {
            color = Color.BLACK
            strokeWidth = 1f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
        }
        var y = margin
        for (b in blocks) {
            when (b) {
                is Text -> drawLayout(canvas, b.layout, b.x, y)
                is TwoCols -> {
                    drawLayout(canvas, b.left, margin, y)
                    drawLayout(canvas, b.right, width - margin - b.right.width, y)
                }
                is Rule -> canvas.drawLine(margin, y + b.height / 2f, width - margin, y + b.height / 2f, dash)
                is Gap -> Unit
                is Qr -> {
                    val left = (width - b.size) / 2f
                    canvas.drawBitmap(b.bitmap, null, android.graphics.RectF(left, y, left + b.size, y + b.size), Paint().apply { isFilterBitmap = false })
                }
            }
            y += b.height
        }
        qr?.recycle()
        return bitmap
    }

    private fun drawLayout(canvas: Canvas, l: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        l.draw(canvas)
        canvas.restore()
    }

    /** Pure black and white, so the QR prints and looks right on a plain receipt. */
    private fun blackAndWhite(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val luma = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
            val visible = Color.alpha(c) > 127
            pixels[i] = if (visible && luma < 128) Color.BLACK else Color.WHITE
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        src.recycle()
        return out
    }
}
