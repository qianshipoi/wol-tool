package com.qianshi.woltool.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.qianshi.woltool.R
import com.qianshi.woltool.data.DeviceRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Base for the pull-down Quick Settings tiles. Every concrete subclass is one
 * slot that the user can bind to a device; a tap sends the magic packet without
 * opening the app.
 */
abstract class WolTileService : TileService() {

    protected abstract val slot: Int

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        refreshTile()
    }

    override fun onClick() {
        val context = applicationContext
        val deviceId = QuickTileStore.deviceId(context, slot)
        val device = deviceId?.let { DeviceRepository.get(context).device(it) }
        if (device == null) {
            openDevicePicker()
            return
        }
        QuickTileStore.markPending(context, slot)
        refreshTile()
        TileWakeReceiver.requestWake(context, slot)
    }

    private fun openDevicePicker() {
        val intent = Intent(this, QuickTileActivity::class.java).apply {
            putExtra(QuickTileActivity.EXTRA_SLOT, slot)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (isLocked) {
            // Configuring a slot needs the app UI, so the device has to be unlocked.
            unlockAndRun { launchTileActivity(intent) }
        } else {
            launchTileActivity(intent)
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun launchTileActivity(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQUEST_CODE_OFFSET + slot,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            // The PendingIntent overload only exists on Android 14+; older
            // systems still need the deprecated Intent overload.
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val context = applicationContext
        val deviceId = QuickTileStore.deviceId(context, slot)
        val device = deviceId?.let { DeviceRepository.get(context).device(it) }

        val label: String
        val subtitle: String
        if (device != null) {
            label = device.name
            subtitle = statusLabel(context, device.lastWakeAt, device.lastWakeSuccess)
        } else if (deviceId != null) {
            label = "设备已删除"
            subtitle = "点按重新选择"
        } else {
            label = slotLabel(context, slot)
            subtitle = "点按选择设备"
        }

        tile.label = label
        tile.contentDescription = "$label，$subtitle"
        tile.state = Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tile.stateDescription = subtitle
        }
        tile.updateTile()
    }

    private fun statusLabel(
        context: Context,
        lastWakeAt: Long?,
        lastWakeSuccess: Boolean?,
    ): String {
        if (QuickTileStore.isPending(context, slot)) return "正在发送…"
        if (lastWakeAt == null) return "点按唤醒"
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(lastWakeAt))
        return if (lastWakeSuccess == true) "已发送 · $time" else "发送失败 · $time"
    }

    companion object {
        private const val REQUEST_CODE_OFFSET = 3_000

        private val serviceClasses: List<Class<out WolTileService>> = listOf(
            WolTileService1::class.java,
            WolTileService2::class.java,
            WolTileService3::class.java,
            WolTileService4::class.java,
            WolTileService5::class.java,
            WolTileService6::class.java,
            WolTileService7::class.java,
            WolTileService8::class.java,
        )

        fun componentFor(context: Context, slot: Int): ComponentName? {
            val service = serviceClasses.getOrNull(slot) ?: return null
            return ComponentName(context, service)
        }

        /** Asks the system to refresh the tile label/status for one slot. */
        fun requestRefresh(context: Context, slot: Int) {
            val component = componentFor(context, slot) ?: return
            runCatching { TileService.requestListeningState(context, component) }
        }

        /** Refreshes every declared slot, e.g. after a device is renamed or deleted. */
        fun requestRefreshAll(context: Context) {
            serviceClasses.forEach { service ->
                runCatching {
                    TileService.requestListeningState(
                        context,
                        ComponentName(context, service),
                    )
                }
            }
        }

        /** Label shown before a slot is bound, also used in the tile-edit list. */
        fun slotLabel(context: Context, slot: Int): String =
            context.getString(R.string.quick_tile_label, slot + 1)
    }
}

class WolTileService1 : WolTileService() {
    override val slot: Int = 0
}

class WolTileService2 : WolTileService() {
    override val slot: Int = 1
}

class WolTileService3 : WolTileService() {
    override val slot: Int = 2
}

class WolTileService4 : WolTileService() {
    override val slot: Int = 3
}

class WolTileService5 : WolTileService() {
    override val slot: Int = 4
}

class WolTileService6 : WolTileService() {
    override val slot: Int = 5
}

class WolTileService7 : WolTileService() {
    override val slot: Int = 6
}

class WolTileService8 : WolTileService() {
    override val slot: Int = 7
}
