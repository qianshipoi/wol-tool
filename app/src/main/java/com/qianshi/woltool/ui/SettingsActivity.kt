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
                )
            }
        }
    }
}
