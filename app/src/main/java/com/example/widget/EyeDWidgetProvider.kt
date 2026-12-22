package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import com.example.EyeDApp
import com.example.MainActivity
import com.example.R
import com.example.util.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class EyeDWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgetsInternal(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun requestRefresh(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, EyeDWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    updateAllWidgetsInternal(context, manager, ids)
                }
            }
        }

        private suspend fun updateAllWidgetsInternal(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val app = context.applicationContext as? EyeDApp ?: return
            val (totalMs, reelsMs, shortsMs) = app.container.sessionRepository.getTodayTotalsSnapshot()
            val prefs = app.container.preferencesRepository.getSnapshot()
            val limitMs = prefs.dailyLimitMinutes * 60_000L
            val ratio = if (limitMs > 0L) (totalMs.toFloat() / limitMs.toFloat()) else 0f
            val percent = (ratio * 100f).toInt().coerceAtLeast(0)
            val ringBitmap = drawProgressRingBitmap(ratio = ratio.coerceIn(0f, 1f))

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                2001,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val totalLabel = TimeFormatters.formatDurationShort(totalMs)
            val reelsLabel = "● Reels ${TimeFormatters.formatDurationShort(reelsMs)}"
            val shortsLabel = "● Shorts ${TimeFormatters.formatDurationShort(shortsMs)}"

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_eyed).apply {
                    setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                    setImageViewBitmap(R.id.widget_ring, ringBitmap)
                    setTextViewText(R.id.widget_percent, "${percent.coerceAtMost(999)}%")
                    setTextViewText(R.id.widget_total_time, totalLabel)
                    setTextViewText(R.id.widget_reels_split, reelsLabel)
                    setTextViewText(R.id.widget_shorts_split, shortsLabel)
                }
                manager.updateAppWidget(widgetId, views)
            }
        }

        private fun drawProgressRingBitmap(ratio: Float): Bitmap {
            val sizePx = 180
            val strokePx = 18f
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val pad = strokePx / 2f + 4f
            val oval = RectF(pad, pad, sizePx - pad, sizePx - pad)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokePx
                color = Color.parseColor("#2A2E39")
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(oval, 0f, 360f, false, trackPaint)

            val arcColor = when {
                ratio >= 1f -> Color.parseColor("#FF5A4F")
                ratio >= 0.8f -> Color.parseColor("#FFB547")
                else -> Color.parseColor("#3DD68C")
            }

            if (ratio > 0f) {
                val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = strokePx
                    color = arcColor
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawArc(oval, -90f, 360f * ratio, false, progressPaint)
            }
            return bitmap
        }
    }
}
