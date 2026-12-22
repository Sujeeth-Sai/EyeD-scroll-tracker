package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.tracking.TrackedApp
import com.example.util.TimeFormatters

class NotificationHelper(private val context: Context) {

    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val limitsChannel = NotificationChannel(
            CHANNEL_LIMITS,
            context.getString(R.string.notification_channel_limits),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_limits_desc)
        }

        val breaksChannel = NotificationChannel(
            CHANNEL_BREAKS,
            context.getString(R.string.notification_channel_breaks),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_breaks_desc)
        }

        val healthChannel = NotificationChannel(
            CHANNEL_HEALTH,
            context.getString(R.string.notification_channel_health),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_health_desc)
        }

        manager.createNotificationChannels(listOf(limitsChannel, breaksChannel, healthChannel))
    }

    fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun postDailyLimitWarning80(totalMillis: Long, limitMinutes: Int) {
        if (!canPostNotifications()) return
        val used = TimeFormatters.formatDurationShort(totalMillis)
        val remainingMs = ((limitMinutes * 60_000L) - totalMillis).coerceAtLeast(0L)
        val remaining = TimeFormatters.formatDurationShort(remainingMs)
        notify(
            id = NOTIF_ID_LIMIT_80,
            channelId = CHANNEL_LIMITS,
            title = "Approaching your daily goal",
            body = "You've scrolled $used today — about $remaining left of your ${limitMinutes}m goal. Good moment to wind down."
        )
    }

    fun postDailyLimitReached100(totalMillis: Long, limitMinutes: Int) {
        if (!canPostNotifications()) return
        val used = TimeFormatters.formatDurationShort(totalMillis)
        notify(
            id = NOTIF_ID_LIMIT_100,
            channelId = CHANNEL_LIMITS,
            title = "Daily scrolling goal reached",
            body = "You've spent $used on Reels & Shorts today (goal: ${limitMinutes}m). Tomorrow is a fresh slate whenever you're ready to pause."
        )
    }

    fun postContinuousScrollingReminder(app: TrackedApp, continuousMinutes: Int) {
        if (!canPostNotifications()) return
        notify(
            id = NOTIF_ID_BREAK_REMINDER,
            channelId = CHANNEL_BREAKS,
            title = "Quick breather?",
            body = "You've been scrolling ${app.displayName} for about $continuousMinutes minutes straight. Stretch your eyes or take a short pause."
        )
    }

    fun postTrackingPausedNotice() {
        if (!canPostNotifications()) return
        notify(
            id = NOTIF_ID_SERVICE_HEALTH,
            channelId = CHANNEL_HEALTH,
            title = "EyeD tracking is paused",
            body = "Accessibility tracking was turned off by Android. Tap to re-enable it so your day stays accurate."
        )
    }

    private fun notify(id: Int, channelId: String, title: String, body: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_eye)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }

    companion object {
        const val CHANNEL_LIMITS = "daily_limit_alerts"
        const val CHANNEL_BREAKS = "mindful_breaks"
        const val CHANNEL_HEALTH = "tracking_status"

        const val NOTIF_ID_LIMIT_80 = 1001
        const val NOTIF_ID_LIMIT_100 = 1002
        const val NOTIF_ID_BREAK_REMINDER = 1003
        const val NOTIF_ID_SERVICE_HEALTH = 1004
    }
}
