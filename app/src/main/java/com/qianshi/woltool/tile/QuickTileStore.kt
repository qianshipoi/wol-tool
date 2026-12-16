package com.qianshi.woltool.tile

import android.content.Context

/**
 * Persists the device bound to each pull-down quick setting tile.
 *
 * Quick Settings tiles must be declared statically in the manifest, so the app
 * exposes a fixed set of slots. Only the slots the user adds to the system
 * panel are visible there.
 */
object QuickTileStore {

    const val SLOT_COUNT = 8

    private const val PREFERENCES = "wol_quick_tiles"
    private const val DEVICE_PREFIX = "device_"
    private const val PENDING_PREFIX = "pending_at_"

    /** A pending timestamp older than this is treated as a stale send. */
    private const val PENDING_TTL_MILLIS = 45_000L

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun deviceId(context: Context, slot: Int): String? =
        preferences(context).getString(DEVICE_PREFIX + slot, null)

    /** Binds a slot to a device, or clears the binding when [deviceId] is null. */
    fun bind(context: Context, slot: Int, deviceId: String?) {
        val editor = preferences(context).edit()
        if (deviceId == null) {
            editor.remove(DEVICE_PREFIX + slot)
        } else {
            editor.putString(DEVICE_PREFIX + slot, deviceId)
        }
        editor.remove(PENDING_PREFIX + slot).apply()
    }

    fun bindings(context: Context): Map<Int, String?> =
        (0 until SLOT_COUNT).associateWith { deviceId(context, it) }

    fun pendingAt(context: Context, slot: Int): Long =
        preferences(context).getLong(PENDING_PREFIX + slot, 0L)

    fun markPending(context: Context, slot: Int, atMillis: Long = System.currentTimeMillis()) {
        preferences(context).edit().putLong(PENDING_PREFIX + slot, atMillis).apply()
    }

    fun clearPending(context: Context, slot: Int) {
        preferences(context).edit().remove(PENDING_PREFIX + slot).apply()
    }

    fun isPending(context: Context, slot: Int): Boolean {
        val pendingAt = pendingAt(context, slot)
        return pendingAt > 0L && System.currentTimeMillis() - pendingAt < PENDING_TTL_MILLIS
    }
}
