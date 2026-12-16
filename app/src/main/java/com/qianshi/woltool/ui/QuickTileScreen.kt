package com.qianshi.woltool.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qianshi.woltool.data.Device
import com.qianshi.woltool.tile.QuickTileStore
import com.qianshi.woltool.tile.WolTileService

/**
 * Configuration screen for the pull-down Quick Settings tiles.
 *
 * Each of the [QuickTileStore.SLOT_COUNT] slots can be bound to one device.
 * Users add the slots they want to the system panel themselves.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickTileScreen(
    devices: List<Device>,
    bindings: Map<Int, String?>,
    pickerSlot: Int?,
    onRequestPicker: (Int) -> Unit,
    onDismissPicker: () -> Unit,
    onBind: (Int, String?) -> Unit,
    onAddToPanel: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var manualAddSlot by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("下拉快捷开关") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { scaffoldPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = scaffoldPadding.calculateTopPadding() + 4.dp,
                bottom = scaffoldPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "intro") {
                QuickTileIntroCard()
            }
            items(QuickTileStore.SLOT_COUNT, key = { "slot$it" }) { slot ->
                val deviceId = bindings[slot]
                QuickTileSlotCard(
                    slot = slot,
                    device = devices.firstOrNull { it.id == deviceId },
                    assigned = deviceId != null,
                    onSelectDevice = { onRequestPicker(slot) },
                    onAddToPanel = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            onAddToPanel(slot)
                        } else {
                            manualAddSlot = slot
                        }
                    },
                )
            }
            item(key = "hint") {
                Text(
                    text = "快捷开关不会被自动添加：点「添加到下拉面板」后按系统提示确认。Android 12 及以下需在快捷设置编辑页手动添加。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    val slotToPick = pickerSlot
    if (slotToPick != null) {
        QuickTileDeviceDialog(
            slot = slotToPick,
            devices = devices,
            selectedId = bindings[slotToPick],
            onSelect = { deviceId -> onBind(slotToPick, deviceId) },
            onClear = { onBind(slotToPick, null) },
            onDismiss = onDismissPicker,
        )
    }

    val slotToAddManually = manualAddSlot
    if (slotToAddManually != null) {
        AlertDialog(
            onDismissRequest = { manualAddSlot = null },
            title = { Text("手动添加快捷开关") },
            text = {
                Text(
                    "1. 下拉打开快捷设置，点编辑（铅笔图标）。\n" +
                        "2. 在可用磁贴中找到「${WolTileService.slotLabel(context, slotToAddManually)}」。\n" +
                        "3. 把它拖到快捷设置面板后保存。",
                )
            },
            confirmButton = {
                TextButton(onClick = { manualAddSlot = null }) {
                    Text("知道了")
                }
            },
        )
    }
}

@Composable
private fun QuickTileIntroCard() {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.primaryContainer, colors.secondaryContainer),
                ),
            )
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(Color.White.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Computer,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "下拉面板快捷按钮",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onPrimaryContainer,
                )
                Text(
                    text = "点按磁贴直接唤醒，无需打开 App",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onPrimaryContainer.copy(alpha = 0.78f),
                )
            }
        }
    }
}

@Composable
private fun QuickTileSlotCard(
    slot: Int,
    device: Device?,
    assigned: Boolean,
    onSelectDevice: () -> Unit,
    onAddToPanel: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Computer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device?.name ?: if (assigned) "设备已删除" else "快捷开关 ${slot + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            device != null -> "点按下拉按钮即可唤醒"
                            assigned -> "设备已被删除，请重新选择"
                            else -> "尚未绑定设备"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onSelectDevice) {
                    Text(if (device != null) "更换" else "选择设备")
                }
            }
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(
                onClick = onAddToPanel,
                enabled = device != null,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("添加到下拉面板")
            }
        }
    }
}

@Composable
private fun QuickTileDeviceDialog(
    slot: Int,
    devices: List<Device>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("快捷开关 ${slot + 1} · 选择设备") },
        text = {
            if (devices.isEmpty()) {
                Text("还没有设备，请先在主界面添加设备。")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(devices, key = { it.id }) { device ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect(device.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = device.id == selectedId,
                                onClick = null,
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = device.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = device.mac,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (selectedId != null) {
                TextButton(onClick = onClear) {
                    Text(
                        text = "清除绑定",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}
