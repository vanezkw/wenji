package com.example.datealarm.data

import android.content.Context
import com.example.datealarm.model.DateAlarm
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AlarmStore(context: Context) {
    companion object {
        const val TRASH_RETENTION_MILLIS = 7L * 24 * 60 * 60 * 1000 // 回收站保留 7 天
        private const val KEY_UI_DRAFT = "ui_draft"
    }

    private val prefs = context.getSharedPreferences("date_alarms", Context.MODE_PRIVATE)

    /**
     * 读取所有未彻底过期清理的记录：
     * 1) 自动清理回收站中超过 7 天的记录；
     * 2) 自动归档「已提醒」中超过 3 天（早于前天）的记录，并标为已读。
     */
    fun getAllRaw(): List<DateAlarm> {
        val raw = prefs.getString("items", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        // 仅保留今天、昨天、前天在「已提醒」，更早的数据自动归档
        val recentCutoffDate = LocalDate.now(zone).minusDays(2)
        var needsSave = false

        val items = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val deletedAt = if (obj.has("deletedAtMillis") && !obj.isNull("deletedAtMillis")) {
                    obj.getLong("deletedAtMillis")
                } else {
                    null
                }
                if (deletedAt != null && now - deletedAt >= TRASH_RETENTION_MILLIS) {
                    needsSave = true
                    continue
                }
                val triggerAt = obj.getLong("triggerAtMillis")
                val enabled = obj.optBoolean("enabled", true)
                val isRecordOnly = obj.optBoolean("isRecordOnly", false)
                var acknowledged = obj.optBoolean("acknowledged", false)
                var archived = obj.optBoolean("archived", false)

                if (deletedAt == null) {
                    val isReminded = isRecordOnly || !enabled || triggerAt <= now
                    if (!archived && isReminded) {
                        val triggerDate = Instant.ofEpochMilli(triggerAt).atZone(zone).toLocalDate()
                        if (triggerDate.isBefore(recentCutoffDate)) {
                            archived = true
                            acknowledged = true
                            needsSave = true
                        }
                    } else if (archived && !acknowledged) {
                        acknowledged = true
                        needsSave = true
                    }
                }

                add(
                    DateAlarm(
                        id = obj.getInt("id"),
                        title = obj.getString("title"),
                        triggerAtMillis = triggerAt,
                        source = obj.optString("source", "手动创建"),
                        enabled = enabled,
                        deletedAtMillis = deletedAt,
                        acknowledged = acknowledged,
                        snoozeCount = obj.optInt("snoozeCount", 0),
                        isRecordOnly = isRecordOnly,
                        archived = archived
                    )
                )
            }
        }.sortedBy { it.triggerAtMillis }

        if (needsSave) {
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
            // 归档数据仅支持查看，禁止删除
            if (item.id == id && !item.archived) item.copy(deletedAtMillis = now, enabled = false) else item
        }
        save(updated)
    }

    fun archive(id: Int) {
        val updated = getAllRaw().map { item ->
            if (item.id == id && item.deletedAtMillis == null) {
                item.copy(archived = true, acknowledged = true, enabled = false)
            } else {
                item
            }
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

    fun saveDraft(draft: InputDraft) {
        val obj = when (draft) {
            is InputDraft.AddForm -> JSONObject().apply {
                val d = draft.draft
                put("type", "add_form")
                put("recordOnlyMode", d.recordOnlyMode)
                put("title", d.title)
                put("dateTimeIso", d.dateTimeIso)
                put("source", d.source)
                put("detectedTimeHint", d.detectedTimeHint ?: JSONObject.NULL)
                put("userManuallyPickedTime", d.userManuallyPickedTime)
                put("errorHint", d.errorHint ?: JSONObject.NULL)
                put("selectedTab", d.selectedTab)
                put("filterIndex", d.filterIndex)
                put("logDateIso", d.logDateIso)
                put("logWeekMode", d.logWeekMode)
            }
            is InputDraft.EditAlarm -> JSONObject().apply {
                val d = draft.draft
                put("type", "edit_alarm")
                put("alarmId", d.alarmId)
                put("editText", d.editText)
                put("editError", d.editError ?: JSONObject.NULL)
                put("selectedTab", d.selectedTab)
                put("filterIndex", d.filterIndex)
                put("logDateIso", d.logDateIso)
                put("logWeekMode", d.logWeekMode)
            }
        }
        prefs.edit().putString(KEY_UI_DRAFT, obj.toString()).apply()
    }

    fun loadDraft(): InputDraft? {
        val raw = prefs.getString(KEY_UI_DRAFT, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            when (obj.optString("type")) {
                "add_form" -> InputDraft.AddForm(
                    AddFormDraft(
                        recordOnlyMode = obj.optBoolean("recordOnlyMode", false),
                        title = obj.optString("title", ""),
                        dateTimeIso = obj.optString("dateTimeIso", ""),
                        source = obj.optString("source", "手动创建"),
                        detectedTimeHint = if (obj.isNull("detectedTimeHint")) null else obj.optString("detectedTimeHint"),
                        userManuallyPickedTime = obj.optBoolean("userManuallyPickedTime", false),
                        errorHint = if (obj.isNull("errorHint")) null else obj.optString("errorHint"),
                        selectedTab = obj.optInt("selectedTab", 0),
                        filterIndex = obj.optInt("filterIndex", 0),
                        logDateIso = obj.optString("logDateIso", ""),
                        logWeekMode = obj.optBoolean("logWeekMode", false)
                    )
                )
                "edit_alarm" -> InputDraft.EditAlarm(
                    EditAlarmDraft(
                        alarmId = obj.getInt("alarmId"),
                        editText = obj.optString("editText", ""),
                        editError = if (obj.isNull("editError")) null else obj.optString("editError"),
                        selectedTab = obj.optInt("selectedTab", 0),
                        filterIndex = obj.optInt("filterIndex", 0),
                        logDateIso = obj.optString("logDateIso", ""),
                        logWeekMode = obj.optBoolean("logWeekMode", false)
                    )
                )
                else -> null
            }
        }.getOrNull()
    }

    fun clearDraft() {
        if (prefs.contains(KEY_UI_DRAFT)) {
            prefs.edit().remove(KEY_UI_DRAFT).apply()
        }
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
                    put("archived", item.archived)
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
