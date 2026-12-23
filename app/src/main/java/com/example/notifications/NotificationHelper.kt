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
            body = "You've scrolled $used today — about $remaining left of your ${limitMinutes}m goal. Good moment to wind down.",
            actions = listOf(
                buildAction(NOTIF_ID_LIMIT_80, 101, NudgeActionReceiver.ACTION_SNOOZE_10, "Snooze 10m")
            )
        )
    }

    fun postDailyLimitReachedOrEscalation(
        totalMillis: Long,
        limitMinutes: Int,
        nudgeCount: Int
    ) {
        if (!canPostNotifications()) return
        val msg = NudgePolicy.buildOverLimitMessage(totalMillis, limitMinutes, nudgeCount)
        val priority = if (nudgeCount >= 2) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
        notify(
            id = NOTIF_ID_LIMIT_100,
            channelId = CHANNEL_LIMITS,
            title = msg.title,
            body = msg.body,
            priority = priority,
            actions = listOf(
                buildAction(NOTIF_ID_LIMIT_100, 201, NudgeActionReceiver.ACTION_SNOOZE_10, "Snooze 10m"),
                buildAction(NOTIF_ID_LIMIT_100, 202, NudgeActionReceiver.ACTION_SNOOZE_30, "Snooze 30m"),
                buildAction(NOTIF_ID_LIMIT_100, 203, NudgeActionReceiver.ACTION_MUTE_TODAY, "Mute today")
            )
        )
    }

    fun postContinuousScrollingReminder(
        app: TrackedApp,
        continuousMinutes: Int,
        streakCount: Int
    ) {
        if (!canPostNotifications()) return
        val msg = NudgePolicy.buildContinuousMessage(app, continuousMinutes, streakCount)
        val priority = if (streakCount >= 2) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
        notify(
            id = NOTIF_ID_BREAK_REMINDER,
            channelId = CHANNEL_BREAKS,
            title = msg.title,
            body = msg.body,
            priority = priority,
            actions = listOf(
                buildAction(NOTIF_ID_BREAK_REMINDER, 301, NudgeActionReceiver.ACTION_SNOOZE_10, "Snooze 10m"),
                buildAction(NOTIF_ID_BREAK_REMINDER, 302, NudgeActionReceiver.ACTION_MUTE_TODAY, "Mute today")
            )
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

    fun postUpiPauseReminder() {
        if (!canPostNotifications()) return
        val a11yIntent = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pi = PendingIntent.getActivity(
            context,
            401,
            a11yIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_HEALTH)
            .setSmallIcon(R.drawable.ic_notification_eye)
            .setContentTitle("EyeD paused for UPI / banking")
            .setContentText("Accessibility is turned off so payment apps work normally. Tap to turn EyeD back on when you're done.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Accessibility is turned off so payment apps work normally. Tap to turn EyeD back on when you're done.")
            )
            .setContentIntent(pi)
            .addAction(NotificationCompat.Action.Builder(0, "Turn back on", pi).build())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_UPI_PAUSE, notification)
        }
    }

    private fun buildAction(
        notifId: Int,
        requestCode: Int,
        action: String,
        label: String
    ): NotificationCompat.Action {
        val intent = Intent(context, NudgeActionReceiver::class.java).apply {
            this.action = action
            putExtra(NudgeActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(0, label, pi).build()
    }

    private fun notify(
        id: Int,
        channelId: String,
        title: String,
        body: String,
        priority: Int = NotificationCompat.PRIORITY_DEFAULT,
        actions: List<NotificationCompat.Action> = emptyList()
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_eye)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(priority)

        actions.forEach { builder.addAction(it) }

        runCatching {
            NotificationManagerCompat.from(context).notify(id, builder.build())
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
        const val NOTIF_ID_UPI_PAUSE = 1005
    }
}
