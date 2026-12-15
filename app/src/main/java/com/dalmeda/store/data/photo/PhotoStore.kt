package com.dalmeda.store.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Customer photos, kept in app-private storage (other apps cannot read them).
 *
 * Flow: camera/gallery -> [stage] (resize + fix rotation into cache) ->
 * on Save, [commit] moves it to files/customer_photos/. Only the file NAME is
 * stored in the database, so backups restored on another phone still work.
 */
class PhotoStore(private val context: Context) {

    private val photosDir: File get() = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
    private val stagingDir: File get() = File(context.cacheDir, STAGING_DIR).apply { mkdirs() }

    private val thumbCache = object : LruCache<String, ImageBitmap>(THUMB_CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun fileFor(fileName: String): File = File(photosDir, fileName)

    /** A content:// URI the camera app can write a full-size photo into. */
    fun newCaptureTarget(): Pair<Uri, File> {
        val file = File(stagingDir, "capture_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return uri to file
    }

    /** Decodes [source], fixes EXIF rotation, scales to [MAX_SIDE_PX] and writes a JPEG into staging. */
    suspend fun stage(source: Uri): File? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_SIDE_PX)
            }
            val decoded = resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@runCatching null

            val orientation = resolver.openInputStream(source)?.use { stream ->
                ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val scaled = scaleDown(decoded, MAX_SIDE_PX)
            val matrix = orientationMatrix(orientation)
            val upright = if (matrix != null) {
                Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, matrix, true)
            } else scaled

            val out = File(stagingDir, "staged_${UUID.randomUUID()}.jpg")
            out.outputStream().use { upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            out
        }.getOrNull()
    }

    /**
     * Copies a staged photo into permanent storage for [customerId]; returns the stored file name.
     * The staged file is kept until the caller confirms the database save succeeded.
     */
    suspend fun commit(customerId: String, staged: File): String = withContext(Dispatchers.IO) {
        // New name each time so cached thumbnails of an old photo are never shown.
        val name = "${customerId}_${System.currentTimeMillis()}.jpg"
        val target = File(photosDir, name)
        staged.copyTo(target, overwrite = true)
        name
    }

    suspend fun delete(fileName: String) = withContext(Dispatchers.IO) {
        thumbCache.snapshot().keys.filter { it.startsWith("$fileName@") }.forEach { thumbCache.remove(it) }
        File(photosDir, fileName).delete()
    }

    fun discard(file: File) {
        file.delete()
    }

    /** Clears abandoned captures/staged photos (e.g. form closed without saving). */
    suspend fun clearStaging() = withContext(Dispatchers.IO) {
        stagingDir.listFiles()?.forEach { it.delete() }
    }

    /** Small bitmap for avatars, cached in memory. */
    suspend fun loadThumbnail(file: File, maxSidePx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = "${file.name}@$maxSidePx"
        thumbCache.get(key)?.let { return@withContext it }
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            if (bounds.outWidth <= 0) return@runCatching null
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSidePx) }
            BitmapFactory.decodeFile(file.path, opts)?.asImageBitmap()
        }.getOrNull()?.also { thumbCache.put(key, it) }
    }

    /** Turns an EXIF orientation into the matrix that makes the picture upright (all 8 cases, including mirrored). */
    private fun orientationMatrix(orientation: Int): Matrix? {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            else -> return null
        }
        return m
    }

    private fun sampleSize(w: Int, h: Int, target: Int): Int {
        var sample = 1
        while (w / (sample * 2) >= target && h / (sample * 2) >= target) sample *= 2
        return sample
    }

    private fun scaleDown(src: Bitmap, maxSide: Int): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= maxSide) return src
        val ratio = maxSide.toFloat() / longest
        return Bitmap.createScaledBitmap(src, (src.width * ratio).toInt(), (src.height * ratio).toInt(), true)
    }

    companion object {
        const val PHOTOS_DIR = "customer_photos"
        private const val STAGING_DIR = "photo_staging"
        private const val MAX_SIDE_PX = 720
        private const val JPEG_QUALITY = 85
        private const val THUMB_CACHE_BYTES = 8 * 1024 * 1024
    }
}
