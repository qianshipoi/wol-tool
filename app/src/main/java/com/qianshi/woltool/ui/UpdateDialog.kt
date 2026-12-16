package com.qianshi.woltool.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qianshi.woltool.update.UpdateManager

private val HeadingPattern = Regex("^#{1,6}\\s+(.+)$")
private val BulletPattern = Regex("^[-*]\\s+(.+)$")
private val InlineCodePattern = Regex("`([^`]+)`")

@Composable
fun UpdateDialog(
    release: UpdateManager.ReleaseInfo,
    currentVersion: String,
    downloading: Boolean,
    progress: Float?,
    downloaded: Boolean,
    error: String?,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenReleasePage: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = { Text("发现新版本 ${release.tagName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "当前版本 $currentVersion",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "更新内容",
                    style = MaterialTheme.typography.titleSmall,
                )
                if (release.notes.isBlank()) {
                    Text(
                        text = "暂无更新说明",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    ReleaseNotes(release.notes)
                }
                if (downloading) {
                    val downloadProgress = progress
                    if (downloadProgress != null) {
                        LinearProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "正在下载 ${(downloadProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "正在下载…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (downloaded && !downloading) {
                    Text(
                        text = "下载完成，点击「安装更新」继续。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            when {
                downloading -> {
                    TextButton(onClick = onCancelDownload) {
                        Text("取消下载")
                    }
                }
                downloaded -> {
                    TextButton(onClick = onInstall) {
                        Text("安装更新")
                    }
                }
                release.apkUrl == null -> {
                    TextButton(onClick = onOpenReleasePage) {
                        Text("打开发布页面")
                    }
                }
                else -> {
                    TextButton(onClick = onDownload) {
                        Text("下载并安装")
                    }
                }
            }
        },
        dismissButton = {
            if (!downloading) {
                TextButton(onClick = onDismiss) {
                    Text("稍后")
                }
            }
        },
    )
}

@Composable
private fun ReleaseNotes(notes: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        notes.lines().forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.isEmpty() -> Spacer(Modifier.height(4.dp))
                HeadingPattern.matches(line) -> Text(
                    text = cleanNoteText(HeadingPattern.find(line)!!.groupValues[1]),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                BulletPattern.matches(line) -> Row {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = cleanNoteText(BulletPattern.find(line)!!.groupValues[1]),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                else -> Text(
                    text = cleanNoteText(line),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun cleanNoteText(text: String): String =
    text.replace("**", "").replace(InlineCodePattern, "$1").trim()
