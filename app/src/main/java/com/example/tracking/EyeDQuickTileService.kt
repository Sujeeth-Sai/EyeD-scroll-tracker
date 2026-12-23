package com.example.tracking

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.EyeDApp
import com.example.util.PermissionUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Quick Settings tile letting users pause EyeD's AccessibilityService in one tap
 * before opening UPI / banking apps (PhonePe, GPay, Paytm, etc.), and jump right
 * back to Accessibility Settings to turn it back on afterward.
 */
class EyeDQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        val enabled = PermissionUtils.isAccessibilityServiceEnabled(this)
        if (enabled) {
            val disabledDirectly = TrackingStateStore.requestDisableService("Paused from Quick Settings for UPI")
            if (!disabledDirectly) {
                // Fallback if service isn't bound in-process right now
                val app = application as? EyeDApp
                if (app != null) {
                    CoroutineScope(Dispatchers.IO).launch {
                        app.container.preferencesRepository.recordServiceHeartbeat(
                            System.currentTimeMillis(),
                            enabled = false
                        )
                    }
                }
                openAccessibilitySettings()
            } else {
                syncTile(forcedActive = false)
            }
        } else {
            openAccessibilitySettings()
        }
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                501,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun syncTile(forcedActive: Boolean? = null) {
        val tile = qsTile ?: return
        val active = forcedActive ?: PermissionUtils.isAccessibilityServiceEnabled(this)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "EyeD Active" else "EyeD Paused"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "Tap to pause for UPI" else "Tap to re-enable"
        }
        tile.updateTile()
    }
}
