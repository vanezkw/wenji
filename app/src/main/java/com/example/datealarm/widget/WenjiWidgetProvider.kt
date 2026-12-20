package com.example.datealarm.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.datealarm.MainActivity
import com.example.datealarm.R
import com.example.datealarm.data.AlarmStore
import com.example.datealarm.parser.ShareTextParser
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

        // 顶部栏 + 上下内边距（12+6+26+8 = 52dp）
        private const val CHROME_HEIGHT_DP = 52
        // 每条待提醒固定行高（34dp 卡片 + 6dp 间距）
        private const val ROW_HEIGHT_DP = 40

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WenjiWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                ids.forEach { id -> updateOne(context, manager, id) }
            }
        }

        private fun computeMaxRows(context: Context, options: Bundle): Int {
            val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val heightDp = if (isLandscape) {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            } else {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
                    .takeIf { it > 0 }
                    ?: options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            }.let { if (it > 0) it else 180 }

            return ((heightDp - CHROME_HEIGHT_DP) / ROW_HEIGHT_DP).coerceAtLeast(1)
        }

        private fun updateOne(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            overrideOptions: Bundle? = null
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_wenji)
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

            val options = overrideOptions ?: manager.getAppWidgetOptions(widgetId)
            val maxRows = computeMaxRows(context, options)
            val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)

            val now = System.currentTimeMillis()
            val upcoming = AlarmStore(context).getAll()
                .filter { !it.isRecordOnly && it.enabled && it.triggerAtMillis > now }
                .take(maxRows)

            views.setTextViewText(
                R.id.widgetHeader,
                if (upcoming.isNotEmpty() && widthDp >= 220) "闻记 · 待提醒" else "闻记"
            )

            views.removeAllViews(R.id.widgetRows)

            if (upcoming.isEmpty()) {
                views.setViewVisibility(R.id.widgetEmpty, View.VISIBLE)
                views.setViewVisibility(R.id.widgetRows, View.GONE)
            } else {
                views.setViewVisibility(R.id.widgetEmpty, View.GONE)
                views.setViewVisibility(R.id.widgetRows, View.VISIBLE)

                val today = LocalDate.now()
                val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
                val dateFmt = DateTimeFormatter.ofPattern("M/d HH:mm")

                upcoming.forEach { item ->
                    val rowView = RemoteViews(context.packageName, R.layout.widget_wenji_item)
                    val dt = Instant.ofEpochMilli(item.triggerAtMillis)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime()
                    val timeLabel = when (dt.toLocalDate()) {
                        today -> "今天 ${dt.format(timeFmt)}"
                        today.plusDays(1) -> "明天 ${dt.format(timeFmt)}"
                        today.plusDays(2) -> "后天 ${dt.format(timeFmt)}"
                        else -> dt.format(dateFmt)
                    }
                    rowView.setTextViewText(R.id.widgetItemTime, timeLabel)
                    rowView.setTextViewText(R.id.widgetItemTitle, ShareTextParser.convertWeChatEmojis(item.title))
                    rowView.setOnClickPendingIntent(R.id.widgetItemRoot, openAppIntent)
                    views.addView(R.id.widgetRows, rowView)
                }
            }

            manager.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateOne(context, appWidgetManager, id) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateOne(context, appWidgetManager, appWidgetId, newOptions)
    }
}
