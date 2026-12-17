package com.dalmeda.store.data.backup

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import com.dalmeda.store.core.settings.AppSettings
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.data.bill.ShopDetails
import com.dalmeda.store.data.bill.ShopFiles
import com.dalmeda.store.data.db.AppDatabase
import com.dalmeda.store.data.photo.PhotoStore
import com.dalmeda.store.ui.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** What a restore found, shown to the person after it finishes. */
sealed interface RestoreResult {
    data class Success(val customers: Int, val entries: Int, val bills: Int, val products: Int) : RestoreResult
    /** The chosen file is not a D Almeda Store backup. */
    data object NotABackup : RestoreResult
    /** Made by a newer version of the app than this one. */
    data object NewerVersion : RestoreResult
    data object Failed : RestoreResult
}

/**
 * Backs up everything to ONE zip file and restores it again.
 *
 * The file contains every table (as JSON), customer photos, the shop's UPI QR picture and the shop details.
 * The person chooses where the file goes with Android's own file picker, so Google Drive (or a memory card,
 * or any other app that stores files) works with no sign-in code, no API keys and no server of ours.
 * Restore replaces ALL current data in one database transaction (all or nothing), after saving a
 * safety copy of the current data on the phone.
 *
 * The backup holds customer details, including Aadhaar numbers if they were entered. Keep the file private.
 */
class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: AppSettings,
    private val time: TimeProvider,
) {
    private val photosDir: File get() = File(context.filesDir, PhotoStore.PHOTOS_DIR).apply { mkdirs() }
    private val safetyFile: File get() = File(File(context.filesDir, "backups").apply { mkdirs() }, "before_last_restore.zip")

    /** "DAlmedaStore-backup-2026-12-13.zip" */
    fun suggestedFileName(): String =
        "DAlmedaStore-backup-" + java.time.Instant.ofEpochMilli(time.nowMillis()).atZone(time.zone()).toLocalDate() + ".zip"

    // ---------------------------------------------------------------- export

    suspend fun export(target: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(target, "wt") ?: return@runCatching false
            out.use { writeBackup(it) }
            settings.setLastBackupAt(time.nowMillis())
            true
        }.getOrDefault(false)
    }

    private fun writeBackup(out: OutputStream) {
        // Read all rows in one transaction so the file is a consistent snapshot even if the app is in use.
        val tables = LinkedHashMap<String, JSONArray>()
        db.runInTransaction(Runnable {
            val sdb = db.openHelper.readableDatabase
            for (table in TABLES) {
                val rows = JSONArray()
                sdb.query("SELECT * FROM `$table`").use { c ->
                    while (c.moveToNext()) rows.put(rowToJson(c))
                }
                tables[table] = rows
            }
        })

        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            val manifest = JSONObject()
                .put("app", "DAlmedaStore")
                .put("format", FORMAT)
                .put("dbVersion", DB_VERSION)
                .put("createdAt", time.nowMillis())
                .put("counts", JSONObject().also { m -> tables.forEach { (t, rows) -> m.put(t, rows.length()) } })
            zip.write(manifest.toString().toByteArray())
            zip.closeEntry()

            tables.forEach { (table, rows) ->
                zip.putNextEntry(ZipEntry("data/$table.json"))
                zip.write(rows.toString().toByteArray())
                zip.closeEntry()
            }

            zip.putNextEntry(ZipEntry(SETTINGS))
            zip.write(settingsToJson().toString().toByteArray())
            zip.closeEntry()

            photosDir.listFiles()?.filter { it.isFile }?.forEach { file ->
                zip.putNextEntry(ZipEntry("photos/${file.name}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            ShopFiles.dir(context).listFiles()?.filter { it.isFile }?.forEach { file ->
                zip.putNextEntry(ZipEntry("shop/${file.name}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private fun rowToJson(c: Cursor): JSONObject {
        val o = JSONObject()
        for (i in 0 until c.columnCount) {
            val name = c.getColumnName(i)
            when (c.getType(i)) {
                Cursor.FIELD_TYPE_NULL -> o.put(name, JSONObject.NULL)
                Cursor.FIELD_TYPE_INTEGER -> o.put(name, c.getLong(i))
                Cursor.FIELD_TYPE_FLOAT -> o.put(name, c.getDouble(i))
                else -> o.put(name, c.getString(i))
            }
        }
        return o
    }

    private fun settingsToJson(): JSONObject {
        val s = settings.shop.value
        return JSONObject()
            .put("language", settings.language.value.code)
            .put(
                "shop",
                JSONObject()
                    .put("name", s.name).put("phone", s.phone).put("address", s.address).put("address2", s.address2)
                    .put("email", s.email).put("upiId", s.upiId).put("payNote", s.payNote).put("payQrFile", s.payQrFile),
            )
    }

    // --------------------------------------------------------------- restore

    suspend fun restore(source: Uri): RestoreResult = withContext(Dispatchers.IO) {
        val work = File(context.cacheDir, "restore_work").apply { deleteRecursively(); mkdirs() }
        try {
            val input = context.contentResolver.openInputStream(source) ?: return@withContext RestoreResult.Failed
            val staged = input.use { unpack(it, work) } ?: return@withContext RestoreResult.NotABackup

            val manifest = runCatching { JSONObject(File(work, MANIFEST).readText()) }.getOrNull()
                ?: return@withContext RestoreResult.NotABackup
            if (manifest.optString("app") != "DAlmedaStore" || manifest.optInt("format", 0) != FORMAT) return@withContext RestoreResult.NotABackup
            val version = manifest.optInt("dbVersion", 0)
            if (version > DB_VERSION) return@withContext RestoreResult.NewerVersion
            if (version < 1 || !staged) return@withContext RestoreResult.NotABackup

            // Parse everything BEFORE touching the current data, so a damaged file changes nothing.
            val parsed = LinkedHashMap<String, JSONArray>()
            for (table in TABLES) {
                val f = File(work, "data/$table.json")
                parsed[table] = if (f.exists()) JSONArray(f.readText()) else JSONArray()
            }

            // Safety copy of what is on the phone now.
            runCatching { safetyFile.outputStream().use { writeBackup(it) } }

            db.runInTransaction(Runnable {
                val sdb = db.openHelper.writableDatabase
                sdb.execSQL("PRAGMA defer_foreign_keys = ON")
                for (table in TABLES.reversed()) sdb.execSQL("DELETE FROM `$table`")
                for (table in TABLES) {
                    val rows = parsed.getValue(table)
                    for (i in 0 until rows.length()) {
                        val row = rows.getJSONObject(i)
                        val values = ContentValues()
                        row.keys().forEach { key ->
                            when (val v = row.get(key)) {
                                JSONObject.NULL -> values.putNull(key)
                                is Int -> values.put(key, v.toLong())
                                is Long -> values.put(key, v)
                                is Double -> values.put(key, v)
                                is Boolean -> values.put(key, if (v) 1L else 0L)
                                else -> values.put(key, v.toString())
                            }
                        }
                        sdb.insert(table, android.database.sqlite.SQLiteDatabase.CONFLICT_ABORT, values)
                    }
                }
                // Backups from before variants (v7 and older) carry prices on the product row: convert them.
                if (version < 8) {
                    val products = parsed.getValue("products")
                    val now = System.currentTimeMillis()
                    for (i in 0 until products.length()) {
                        val row = products.getJSONObject(i)
                        val prices = com.dalmeda.store.data.product.ProductRules.legacyPrices(
                            row.optLong("price_paise"), row.optString("extra_prices", ""),
                        )
                        prices.forEachIndexed { n, paise ->
                            sdb.execSQL(
                                "INSERT INTO `product_variants` (`id`, `product_id`, `label`, `price_paise`, `barcode`, `sort_order`, `created_at`, `updated_at`) VALUES (?, ?, '', ?, NULL, ?, ?, ?)",
                                arrayOf<Any>(java.util.UUID.randomUUID().toString(), row.getString("id"), paise, n, now, now),
                            )
                        }
                        if (row.optString("extra_prices", "").isNotEmpty()) sdb.execSQL("UPDATE `products` SET `extra_prices` = '' WHERE `id` = ?", arrayOf<Any>(row.getString("id")))
                    }
                }
            })

            // Pictures and settings only after the database part succeeded.
            replaceFiles(File(work, "photos"), photosDir)
            replaceFiles(File(work, "shop"), ShopFiles.dir(context))
            File(work, SETTINGS).takeIf { it.exists() }?.let { applySettings(JSONObject(it.readText())) }

            RestoreResult.Success(
                customers = parsed.getValue("customers").length(),
                entries = parsed.getValue("ledger_entries").length(),
                bills = parsed.getValue("bills").length(),
                products = parsed.getValue("products").length(),
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            RestoreResult.Failed
        } finally {
            work.deleteRecursively()
        }
    }

    /** Unzips only the file names this app writes. Returns false if the manifest is missing; anything unexpected is skipped. */
    private fun unpack(input: InputStream, into: File): Boolean? {
        var sawManifest = false
        ZipInputStream(input.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                val allowed = !entry.isDirectory && isAllowedName(name)
                if (allowed) {
                    val target = File(into, name)
                    target.parentFile?.mkdirs()
                    target.outputStream().use { zip.copyTo(it) }
                    if (name == MANIFEST) sawManifest = true
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return if (sawManifest) true else null
    }

    private fun isAllowedName(name: String): Boolean {
        if (name == MANIFEST || name == SETTINGS) return true
        val parts = name.split('/')
        if (parts.size != 2) return false
        val (folder, file) = parts
        if (file.isEmpty() || file.startsWith(".") || file.contains('\\') || file.contains("..")) return false
        return when (folder) {
            "data" -> file.endsWith(".json") && file.removeSuffix(".json") in TABLES
            "photos", "shop" -> true
            else -> false
        }
    }

    private fun replaceFiles(from: File, to: File) {
        to.mkdirs()
        to.listFiles()?.forEach { if (it.isFile) it.delete() }
        from.listFiles()?.filter { it.isFile }?.forEach { it.copyTo(File(to, it.name), overwrite = true) }
    }

    private fun applySettings(json: JSONObject) {
        json.optJSONObject("shop")?.let { s ->
            settings.saveShop(
                ShopDetails(
                    name = s.optString("name").ifBlank { ShopDetails.DEFAULT.name },
                    phone = s.optString("phone"),
                    address = s.optString("address"),
                    address2 = s.optString("address2"),
                    email = s.optString("email"),
                    upiId = s.optString("upiId"),
                    payNote = s.optString("payNote"),
                    payQrFile = s.optString("payQrFile"),
                )
            )
        }
        json.optString("language").takeIf { it.isNotBlank() }?.let { settings.setLanguage(AppLanguage.fromCode(it)) }
    }

    private companion object {
        const val FORMAT = 1
        const val DB_VERSION = 8
        const val MANIFEST = "manifest.json"
        const val SETTINGS = "settings.json"

        /** Parents before children: restore inserts in this order and deletes in the reverse order. */
        val TABLES = listOf(
            "customers", "categories", "products", "product_variants",
            "ledger_entries", "ledger_entry_items",
            "bills", "bill_items",
        )
    }
}
