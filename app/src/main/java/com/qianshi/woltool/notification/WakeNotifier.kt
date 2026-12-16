package com.qianshi.woltool.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qianshi.woltool.MainActivity
import com.qianshi.woltool.R

/**
 * Controls the result notifications for wake requests started from a Quick
 * Settings tile, where the app has no on-screen surface to report the result.
 */
object WakeNotifier {

    private const val PREFERENCES = "wol_notifications"
    private const val KEY_ENABLED = "wake_result_notifications"
    private const val CHANNEL_ID = "wake_results"
    private const val NOTIFICATION_ID_BASE = 5_000
    private const val REQUEST_OPEN_APP_BASE = 5_100
    private const val TAG = "WakeNotifier"

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        preferences(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** True when the saved setting and the system notification permission allow posting. */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission") // canPost() checks POST_NOTIFICATIONS and the app switch.
    fun notifyResult(
        context: Context,
        slot: Int,
        deviceName: String,
        success: Boolean,
        message: String,
    ) {
        if (!isEnabled(context) || !canPost(context)) return

        runCatching {
            createChannel(context)
            val openApp = PendingIntent.getActivity(
                context,
                REQUEST_OPEN_APP_BASE + slot,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val title = if (success) {
                "「$deviceName」唤醒指令已发送"
            } else {
                "「$deviceName」唤醒失败"
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_tile_wake)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build()
            NotificationManagerCompat.from(context).notify(
                NOTIFICATION_ID_BASE + slot,
                notification,
            )
        }.onFailure { exception ->
            // Feedback is best-effort; a notification failure must not break wake handling.
            Log.w(TAG, "Unable to post wake-result notification", exception)
        }
    }

    private fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "唤醒结果",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "快捷开关发送唤醒指令后，显示成功或失败结果"
        }
        manager.createNotificationChannel(channel)
    }
}
