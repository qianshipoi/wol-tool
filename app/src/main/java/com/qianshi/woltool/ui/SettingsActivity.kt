package com.qianshi.woltool.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.qianshi.woltool.notification.WakeNotifier
import com.qianshi.woltool.ui.theme.WolToolTheme
import com.qianshi.woltool.update.ApkInstaller
import com.qianshi.woltool.update.UpdateManager
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WolToolTheme {
                val context = LocalContext.current
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                var notificationsEnabled by remember {
                    mutableStateOf(WakeNotifier.isEnabled(context))
                }
                var canPostNotifications by remember {
                    mutableStateOf(WakeNotifier.canPost(context))
                }
                val currentVersion = remember {
                    UpdateManager.currentVersionName(context)
                }
                var checkingUpdate by remember { mutableStateOf(false) }
                var availableRelease by remember {
                    mutableStateOf<UpdateManager.ReleaseInfo?>(null)
                }
                var downloading by remember { mutableStateOf(false) }
                var downloadProgress by remember { mutableStateOf<Float?>(null) }
                var downloadedApk by remember { mutableStateOf<File?>(null) }
                var updateError by remember { mutableStateOf<String?>(null) }
                var downloadJob by remember { mutableStateOf<Job?>(null) }

                fun openSystemNotificationSettings() {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    } else {
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        )
                    }
                    context.startActivity(intent)
                }

                fun showPermissionSnackbar() {
                    scope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = "未获得通知权限，通知不会显示",
                            actionLabel = "去设置",
                            withDismissAction = true,
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            openSystemNotificationSettings()
                        }
                    }
                }

                fun showMessage(message: String) {
                    scope.launch { snackbarHostState.showSnackbar(message) }
                }

                fun checkForUpdates() {
                    if (checkingUpdate) return
                    checkingUpdate = true
                    scope.launch {
                        try {
                            val result = UpdateManager.checkLatestRelease()
                            val release = result.getOrNull()
                            if (release == null) {
                                snackbarHostState.showSnackbar(
                                    "检查更新失败：${result.exceptionOrNull()?.message ?: "网络错误"}",
                                )
                            } else if (UpdateManager.isNewerVersion(release.tagName, currentVersion)) {
                                availableRelease = release
                                downloadedApk = null
                                updateError = null
                                downloadProgress = null
                            } else {
                                snackbarHostState.showSnackbar(
                                    "当前已是最新版本（$currentVersion）",
                                )
                            }
                        } finally {
                            checkingUpdate = false
                        }
                    }
                }

                fun startDownload() {
                    val release = availableRelease ?: return
                    if (downloading || release.apkUrl == null) return
                    downloading = true
                    downloadProgress = 0f
                    downloadedApk = null
                    updateError = null
                    downloadJob = scope.launch {
                        try {
                            val file = UpdateManager.downloadApk(context, release) { progress ->
                                downloadProgress = progress
                            }
                            downloadedApk = file
                            downloading = false
                            downloadJob = null
                            if (!ApkInstaller.canInstall(context)) {
                                ApkInstaller.openInstallPermissionSettings(context)
                                snackbarHostState.showSnackbar(
                                    "请允许本应用安装更新，返回后点击「安装更新」",
                                )
                            } else if (!ApkInstaller.install(context, file)) {
                                updateError = "无法打开系统安装器"
                            }
                        } catch (cancellation: CancellationException) {
                            downloading = false
                            downloadJob = null
                            throw cancellation
                        } catch (exception: Exception) {
                            downloading = false
                            downloadJob = null
                            updateError = exception.message ?: "下载失败"
                        }
                    }
                }

                fun cancelDownload() {
                    downloadJob?.cancel()
                    downloadJob = null
                    downloading = false
                    downloadProgress = null
                }

                fun installDownloaded() {
                    val file = downloadedApk ?: return
                    if (!ApkInstaller.canInstall(context)) {
                        ApkInstaller.openInstallPermissionSettings(context)
                        showMessage("请允许本应用安装更新，返回后点击「安装更新」")
                        return
                    }
                    if (!ApkInstaller.install(context, file)) {
                        updateError = "无法打开系统安装器"
                    }
                }

                fun dismissUpdateDialog() {
                    if (downloading) return
                    availableRelease = null
                    downloadedApk = null
                    updateError = null
                    downloadProgress = null
                }

                fun openReleasePage(url: String) {
                    if (url.isBlank()) return
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }.onFailure {
                        showMessage("无法打开发布页面")
                    }
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    canPostNotifications = WakeNotifier.canPost(context)
                    if (granted && WakeNotifier.canPost(context)) {
                        WakeNotifier.setEnabled(context, true)
                        notificationsEnabled = true
                    } else {
                        showPermissionSnackbar()
                    }
                }

                LifecycleResumeEffect(Unit) {
                    notificationsEnabled = WakeNotifier.isEnabled(context)
                    canPostNotifications = WakeNotifier.canPost(context)
                    onPauseOrDispose { }
                }

                SettingsScreen(
                    notificationsEnabled = notificationsEnabled,
                    canPostNotifications = canPostNotifications,
                    onNotificationsToggle = { enabled ->
                        if (enabled) {
                            if (WakeNotifier.canPost(context)) {
                                WakeNotifier.setEnabled(context, true)
                                notificationsEnabled = true
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                showPermissionSnackbar()
                            }
                        } else {
                            WakeNotifier.setEnabled(context, false)
                            notificationsEnabled = false
                        }
                    },
                    onOpenSystemNotificationSettings = { openSystemNotificationSettings() },
                    onBack = { finish() },
                    snackbarHostState = snackbarHostState,
                    currentVersion = currentVersion,
                    checkingUpdate = checkingUpdate,
                    onCheckUpdate = { checkForUpdates() },
                )

                val release = availableRelease
                if (release != null) {
                    UpdateDialog(
                        release = release,
                        currentVersion = currentVersion,
                        downloading = downloading,
                        progress = downloadProgress,
                        downloaded = downloadedApk != null,
                        error = updateError,
                        onDownload = { startDownload() },
                        onInstall = { installDownloaded() },
                        onOpenReleasePage = { openReleasePage(release.htmlUrl) },
                        onCancelDownload = { cancelDownload() },
                        onDismiss = { dismissUpdateDialog() },
                    )
                }
            }
        }
    }
}
