package com.qianshi.woltool.tile

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.qianshi.woltool.data.DeviceRepository
import com.qianshi.woltool.notification.WakeNotifier
import com.qianshi.woltool.wol.WolSender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Sends the magic packet requested by a Quick Settings tile.
 *
 * A dedicated receiver with goAsync() keeps the process alive long enough for
 * the packets to leave, even after the Quick Settings panel collapses.
 */
class TileWakeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_WAKE) return
        val slot = intent.getIntExtra(EXTRA_SLOT, -1)
        if (slot !in 0 until QuickTileStore.SLOT_COUNT) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(TIMEOUT_MILLIS) { wake(appContext, slot) }
            } catch (timeout: TimeoutCancellationException) {
                recordFailure(appContext, slot, "发送超时")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                recordFailure(appContext, slot, exception.message ?: "发送失败")
            } finally {
                QuickTileStore.clearPending(appContext, slot)
                runCatching { WolTileService.requestRefresh(appContext, slot) }
                pendingResult.finish()
            }
        }
    }

    private suspend fun wake(context: Context, slot: Int) {
        val device = currentDevice(context, slot) ?: return
        val result = WolSender(context).wake(device)
        DeviceRepository.get(context).recordWake(device.id, result.success)
        WakeNotifier.notifyResult(
            context = context,
            slot = slot,
            deviceName = device.name,
            success = result.success,
            message = result.message,
        )
    }

    private fun currentDevice(context: Context, slot: Int) =
        QuickTileStore.deviceId(context, slot)?.let { DeviceRepository.get(context).device(it) }

    private fun recordFailure(context: Context, slot: Int, message: String) {
        val device = currentDevice(context, slot) ?: return
        runCatching { DeviceRepository.get(context).recordWake(device.id, false) }
        WakeNotifier.notifyResult(
            context = context,
            slot = slot,
            deviceName = device.name,
            success = false,
            message = message,
        )
    }

    companion object {
        private const val ACTION_WAKE = "com.qianshi.woltool.action.TILE_WAKE"
        private const val EXTRA_SLOT = "com.qianshi.woltool.extra.TILE_SLOT"
        private const val TIMEOUT_MILLIS = 8_000L

        fun requestWake(context: Context, slot: Int) {
            val intent = Intent(context, TileWakeReceiver::class.java).apply {
                action = ACTION_WAKE
                putExtra(EXTRA_SLOT, slot)
            }
            context.sendBroadcast(intent)
        }
    }
}
