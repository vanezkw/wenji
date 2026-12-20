package com.example.datealarm.data

import android.content.Context
import com.example.datealarm.model.DateAlarm
import org.json.JSONArray
import org.json.JSONObject

class AlarmStore(context: Context) {
    companion object {
        const val TRASH_RETENTION_MILLIS = 7L * 24 * 60 * 60 * 1000 // 回收站保留 7 天
    }

    private val prefs = context.getSharedPreferences("date_alarms", Context.MODE_PRIVATE)

    /**
     * 读取所有未彻底过期清理的记录，并自动清理超过 7 天的回收站记录。
     */
    fun getAllRaw(): List<DateAlarm> {
        val raw = prefs.getString("items", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val now = System.currentTimeMillis()
        var needsPurge = false

        val items = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val deletedAt = if (obj.has("deletedAtMillis") && !obj.isNull("deletedAtMillis")) {
                    obj.getLong("deletedAtMillis")
                } else {
                    null
                }
                if (deletedAt != null && now - deletedAt >= TRASH_RETENTION_MILLIS) {
                    needsPurge = true
                    continue
                }
                add(
                    DateAlarm(
                        id = obj.getInt("id"),
                        title = obj.getString("title"),
                        triggerAtMillis = obj.getLong("triggerAtMillis"),
                        source = obj.optString("source", "手动创建"),
                        enabled = obj.optBoolean("enabled", true),
                        deletedAtMillis = deletedAt,
                        acknowledged = obj.optBoolean("acknowledged", false),
                        snoozeCount = obj.optInt("snoozeCount", 0),
                        isRecordOnly = obj.optBoolean("isRecordOnly", false)
                    )
                )
            }
        }.sortedBy { it.triggerAtMillis }

        if (needsPurge) {
            save(items)
        }
        return items
    }

    /** 仅返回未删除的正常闹钟（供开机恢复、响铃回查使用） */
    fun getAll(): List<DateAlarm> = getAllRaw().filter { it.deletedAtMillis == null }

    fun getTrash(): List<DateAlarm> = getAllRaw()
        .filter { it.deletedAtMillis != null }
        .sortedByDescending { it.deletedAtMillis }

    fun upsert(alarm: DateAlarm) {
        val updated = getAllRaw().filterNot { it.id == alarm.id } + alarm
        save(updated)
    }

    fun moveToTrash(id: Int) {
        val now = System.currentTimeMillis()
        val updated = getAllRaw().map { item ->
            if (item.id == id) item.copy(deletedAtMillis = now, enabled = false) else item
        }
        save(updated)
    }

    fun restoreFromTrash(id: Int): DateAlarm? {
        var restored: DateAlarm? = null
        val updated = getAllRaw().map { item ->
            if (item.id == id) {
                val next = item.copy(
                    deletedAtMillis = null,
                    enabled = !item.isRecordOnly,
                    snoozeCount = 0
                )
                restored = next
                next
            } else {
                item
            }
        }
        save(updated)
        return restored
    }

    fun toggleAcknowledged(id: Int): Boolean {
        var newState = false
        val updated = getAllRaw().map { item ->
            if (item.id == id) {
                newState = !item.acknowledged
                item.copy(acknowledged = newState)
            } else {
                item
            }
        }
        save(updated)
        return newState
    }

    fun dismissSnoozeEarly(id: Int): DateAlarm? {
        var updatedItem: DateAlarm? = null
        val now = System.currentTimeMillis()
        val updated = getAllRaw().map { item ->
            if (item.id == id) {
                val next = item.copy(
                    triggerAtMillis = minOf(item.triggerAtMillis, now),
                    enabled = false,
                    snoozeCount = 0
                )
                updatedItem = next
                next
            } else {
                item
            }
        }
        save(updated)
        return updatedItem
    }

    fun deletePermanently(id: Int) {
        save(getAllRaw().filterNot { it.id == id })
    }

    fun emptyTrash() {
        save(getAllRaw().filter { it.deletedAtMillis == null })
    }

    fun isAutoStartConfirmed(): Boolean = prefs.getBoolean("auto_start_confirmed", false)

    fun setAutoStartConfirmed(confirmed: Boolean) {
        prefs.edit().putBoolean("auto_start_confirmed", confirmed).apply()
    }

    private fun save(list: List<DateAlarm>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("triggerAtMillis", item.triggerAtMillis)
                    put("source", item.source)
                    put("enabled", item.enabled)
                    put("acknowledged", item.acknowledged)
                    put("snoozeCount", item.snoozeCount)
                    put("isRecordOnly", item.isRecordOnly)
                    if (item.deletedAtMillis != null) {
                        put("deletedAtMillis", item.deletedAtMillis)
                    } else {
                        put("deletedAtMillis", JSONObject.NULL)
                    }
                }
            )
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }
}
