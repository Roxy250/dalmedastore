package com.dalmeda.store.data.bill

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Pictures that belong to the shop itself (today: the UPI QR code printed on bills).
 * Each QR is saved under a new name, so bills made earlier keep printing the QR they were made with.
 */
class ShopFiles(private val context: Context) {

    fun fileFor(name: String): File = fileIn(context, name)

    /** Reads a picture the user chose (a screenshot or photo of their QR), shrinks it and saves it as PNG. Returns the file name. */
    suspend fun importQr(source: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE * 2) sample *= 2
            val decoded = resolver.openInputStream(source)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching null

            val longest = maxOf(decoded.width, decoded.height)
            val bitmap = if (longest > MAX_SIDE) {
                val scale = MAX_SIDE.toFloat() / longest
                Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true)
            } else decoded

            val name = "upi_qr_${System.currentTimeMillis()}.png"
            fileFor(name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            name
        }.getOrNull()
    }

    /** Removes a QR picture nobody uses any more (one picked in the form and then cancelled). */
    fun delete(name: String) {
        if (name.isNotBlank()) fileFor(name).delete()
    }

    companion object {
        const val DIR = "shop"
        private const val MAX_SIDE = 900

        fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }
        fun fileIn(context: Context, name: String): File = File(dir(context), name)
    }
}
