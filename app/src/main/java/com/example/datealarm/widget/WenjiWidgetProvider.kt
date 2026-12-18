package com.example.datealarm.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.datealarm.MainActivity
import com.example.datealarm.R
import com.example.datealarm.data.AlarmStore
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class WenjiWidgetProvider : AppWidgetProvider() {
    companion object {
        const val EXTRA_WIDGET_ACTION = "extra_widget_action"
        const val ACTION_OPEN_ADD = "open_add"
        const val ACTION_OPEN_PASTE = "open_paste"
        const val ACTION_OPEN_UPCOMING = "open_upcoming"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WenjiWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                ids.forEach { id -> updateOne(context, manager, id) }
            }
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_wenji)
            val now = System.currentTimeMillis()
            val upcoming = AlarmStore(context).getAll().filter { it.triggerAtMillis > now }
            val top3 = upcoming.take(3)

            views.setTextViewText(R.id.widgetHeader, "闻记")

            val openAppIntent = PendingIntent.getActivity(
                context,
                100,
                Intent(context, MainActivity::class.java).apply {
                    putExtra(EXTRA_WIDGET_ACTION, ACTION_OPEN_UPCOMING)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetRoot, openAppIntent)

            val openAddIntent = PendingIntent.getActivity(
                context,
                101,
                Intent(context, MainActivity::class.java).apply {
                    putExtra(EXTRA_WIDGET_ACTION, ACTION_OPEN_ADD)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetBtnAdd, openAddIntent)

            if (top3.isEmpty()) {
                views.setViewVisibility(R.id.widgetEmpty, View.VISIBLE)
                views.setViewVisibility(R.id.widgetRows, View.GONE)
            } else {
                views.setViewVisibility(R.id.widgetEmpty, View.GONE)
                views.setViewVisibility(R.id.widgetRows, View.VISIBLE)

                val rowIds = listOf(
                    Triple(R.id.row1, R.id.row1Time, R.id.row1Title),
                    Triple(R.id.row2, R.id.row2Time, R.id.row2Title),
                    Triple(R.id.row3, R.id.row3Time, R.id.row3Title)
                )
                val today = LocalDate.now()
                val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
                val dateFmt = DateTimeFormatter.ofPattern("M/d HH:mm")

                rowIds.forEachIndexed { idx, (rowId, timeId, titleId) ->
                    val item = top3.getOrNull(idx)
                    if (item == null) {
                        views.setViewVisibility(rowId, View.GONE)
                    } else {
                        val dt = Instant.ofEpochMilli(item.triggerAtMillis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDateTime()
                        val timeLabel = when (dt.toLocalDate()) {
                            today -> "今天 ${dt.format(timeFmt)}"
                            today.plusDays(1) -> "明天 ${dt.format(timeFmt)}"
                            today.plusDays(2) -> "后天 ${dt.format(timeFmt)}"
                            else -> dt.format(dateFmt)
                        }
                        views.setViewVisibility(rowId, View.VISIBLE)
                        views.setTextViewText(timeId, timeLabel)
                        views.setTextViewText(titleId, item.title)
                    }
                }
            }

            manager.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateOne(context, appWidgetManager, id) }
    }
}
