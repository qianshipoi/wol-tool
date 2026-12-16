package com.qianshi.woltool.tile

import android.app.StatusBarManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qianshi.woltool.R
import com.qianshi.woltool.data.DeviceRepository
import com.qianshi.woltool.ui.QuickTileScreen
import com.qianshi.woltool.ui.theme.WolToolTheme

/**
 * Settings screen for the pull-down quick tiles. Opened from the main list, or
 * directly from an unbound tile so the user can pick its device.
 */
class QuickTileActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = DeviceRepository.get(applicationContext)
        val initialSlot = intent?.getIntExtra(EXTRA_SLOT, -1)
            ?.takeIf { it in 0 until QuickTileStore.SLOT_COUNT }

        setContent {
            WolToolTheme {
                val devices by repository.devices.collectAsStateWithLifecycle()
                var bindings by remember { mutableStateOf(QuickTileStore.bindings(this)) }
                var pickerSlot by rememberSaveable { mutableStateOf(initialSlot) }

                QuickTileScreen(
                    devices = devices,
                    bindings = bindings,
                    pickerSlot = pickerSlot,
                    onRequestPicker = { pickerSlot = it },
                    onDismissPicker = { pickerSlot = null },
                    onBind = { slot, deviceId ->
                        QuickTileStore.bind(this, slot, deviceId)
                        bindings = QuickTileStore.bindings(this)
                        pickerSlot = null
                        WolTileService.requestRefresh(this, slot)
                        // Launched from an unbound tile: return to the panel now
                        // that the tile has a device.
                        if (slot == initialSlot && deviceId != null) finish()
                    },
                    onAddToPanel = { slot -> requestAddTile(slot) },
                    onBack = { finish() },
                )
            }
        }
    }

    private fun requestAddTile(slot: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val manager = getSystemService(StatusBarManager::class.java)
        val component = WolTileService.componentFor(this, slot)
        if (manager == null || component == null) {
            Toast.makeText(this, "当前系统不支持添加快捷开关", Toast.LENGTH_SHORT).show()
            return
        }

        val device = QuickTileStore.deviceId(this, slot)?.let {
            DeviceRepository.get(applicationContext).device(it)
        }
        val label = device?.name ?: WolTileService.slotLabel(this, slot)

        manager.requestAddTileService(
            component,
            label,
            Icon.createWithResource(this, R.drawable.ic_tile_wake),
            mainExecutor,
        ) { result ->
            Toast.makeText(this, addTileResultMessage(result), Toast.LENGTH_SHORT).show()
        }
    }

    private fun addTileResultMessage(result: Int): String = when (result) {
        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "已添加到下拉面板"
        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "这个快捷开关已在面板中"
        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> "已取消，尚未添加到面板"
        StatusBarManager.TILE_ADD_REQUEST_ERROR_APP_NOT_IN_FOREGROUND -> "请保持应用在前台后重试"
        StatusBarManager.TILE_ADD_REQUEST_ERROR_REQUEST_IN_PROGRESS -> "正在处理上一次请求，请稍后再试"
        StatusBarManager.TILE_ADD_REQUEST_ERROR_NO_STATUS_BAR_SERVICE -> "系统快捷设置不可用"
        else -> "无法添加（错误码 $result）"
    }

    companion object {
        /** Slot whose device picker should open immediately. */
        const val EXTRA_SLOT = "com.qianshi.woltool.extra.SLOT"
    }
}
