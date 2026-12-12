package com.dalmeda.store.core

import android.content.Context
import java.util.UUID

/**
 * A random ID for this installation, stamped on every ledger entry so that,
 * once sync arrives (Phase 7), it is clear which phone recorded what.
 * Not tied to hardware and contains no personal data.
 */
class DeviceId(context: Context) {
    private val prefs = context.getSharedPreferences("device", Context.MODE_PRIVATE)

    val value: String by lazy {
        prefs.getString(KEY, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY, it).apply()
        }
    }

    private companion object {
        const val KEY = "device_id"
    }
}
