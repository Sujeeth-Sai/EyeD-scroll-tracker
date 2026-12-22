package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.EyeDApp
import com.example.data.repository.SessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles inline notification actions (Snooze 10m, Snooze 30m, Mute today)
 * cleanly offline without opening the activity.
 */
class NudgeActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val app = context.applicationContext as? EyeDApp ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                when (action) {
                    ACTION_SNOOZE_10 -> {
                        app.container.preferencesRepository.snoozeNudgesUntil(
                            now + NudgePolicy.SNOOZE_SHORT_MINUTES * 60_000L
                        )
                    }
                    ACTION_SNOOZE_30 -> {
                        app.container.preferencesRepository.snoozeNudgesUntil(
                            now + NudgePolicy.SNOOZE_LONG_MINUTES * 60_000L
                        )
                    }
                    ACTION_MUTE_TODAY -> {
                        app.container.preferencesRepository.muteNudgesForDate(
                            SessionRepository.todayDateKey()
                        )
                    }
                }
                if (notifId > 0) {
                    runCatching {
                        NotificationManagerCompat.from(context).cancel(notifId)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE_10 = "com.example.action.SNOOZE_10"
        const val ACTION_SNOOZE_30 = "com.example.action.SNOOZE_30"
        const val ACTION_MUTE_TODAY = "com.example.action.MUTE_TODAY"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
