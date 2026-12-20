package com.example.datealarm.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.datealarm.R
import com.example.datealarm.data.AlarmStore
import com.example.datealarm.model.DateAlarm
import com.example.datealarm.parser.ShareTextParser
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class WenjiWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return WenjiWidgetFactory(applicationContext)
    }
}

private class WenjiWidgetFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<DateAlarm> = emptyList()
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
    private val dateFmt = DateTimeFormatter.ofPattern("M/d HH:mm")

    override fun onCreate() {
        loadData()
    }

    override fun onDataSetChanged() {
        loadData()
    }

    private fun loadData() {
        val now = System.currentTimeMillis()
        items = AlarmStore(context).getAll().filter { !it.isRecordOnly && it.enabled && it.triggerAtMillis > now }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_wenji_item)
        val item = items.getOrNull(position) ?: return views

        val today = LocalDate.now()
        val dt = Instant.ofEpochMilli(item.triggerAtMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDateTime()
        val timeLabel = when (dt.toLocalDate()) {
            today -> "今天 ${dt.format(timeFmt)}"
            today.plusDays(1) -> "明天 ${dt.format(timeFmt)}"
            today.plusDays(2) -> "后天 ${dt.format(timeFmt)}"
            else -> dt.format(dateFmt)
        }

        views.setTextViewText(R.id.widgetItemTime, timeLabel)
        views.setTextViewText(R.id.widgetItemTitle, ShareTextParser.convertWeChatEmojis(item.title))

        val fillInIntent = Intent().apply {
            putExtra(WenjiWidgetProvider.EXTRA_WIDGET_ACTION, WenjiWidgetProvider.ACTION_OPEN_UPCOMING)
        }
        views.setOnClickFillInIntent(R.id.widgetItemRoot, fillInIntent)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = items.getOrNull(position)?.id?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true
}
