package com.example.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.EyeDApp
import com.example.util.PermissionUtils
import com.example.widget.EyeDWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles device reboot, app updates, date rollover, and timezone changes.
 * Refreshes the widget and alerts the user gently if tracking was previously enabled but stopped.
 */
class SystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = context.applicationContext as? EyeDApp ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        val prefs = app.container.preferencesRepository.getSnapshot()
                        val enabled = PermissionUtils.isAccessibilityServiceEnabled(context)
                        TrackingStateStore.setServiceConnected(
                            connected = enabled && TrackingStateStore.liveState.value.isServiceConnected,
                            enabledInSettings = enabled
                        )
                        if (prefs.wasTrackingPreviouslyEnabled && !enabled) {
                            app.container.notificationHelper.postTrackingPausedNotice()
                        }
                        EyeDWidgetProvider.requestRefresh(context)
                    }
                    Intent.ACTION_DATE_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    Intent.ACTION_TIME_CHANGED -> {
                        EyeDWidgetProvider.requestRefresh(context)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
