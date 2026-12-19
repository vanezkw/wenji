package com.example.datealarm.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import com.example.datealarm.MainActivity
import com.example.datealarm.R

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
                manager.notifyAppWidgetViewDataChanged(ids, R.id.widgetList)
            }
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, widgetId: Int) {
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

            // 绑定动态列表适配器：自动按小组件实际高度展示对应条数，超出支持上下滑动
            val serviceIntent = Intent(context, WenjiWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widgetList, serviceIntent)
            views.setEmptyView(R.id.widgetList, R.id.widgetEmpty)

            // 列表项点击模板：点击任意待提醒条目直达「闻记 → 待提醒」
            val itemClickTemplate = PendingIntent.getActivity(
                context,
                102,
                Intent(context, MainActivity::class.java).apply {
                    putExtra(EXTRA_WIDGET_ACTION, ACTION_OPEN_UPCOMING)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widgetList, itemClickTemplate)

            manager.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateOne(context, appWidgetManager, id) }
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widgetList)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateOne(context, appWidgetManager, appWidgetId)
        appWidgetManager.notifyAppWidgetViewDataChanged(intArrayOf(appWidgetId), R.id.widgetList)
    }
}
