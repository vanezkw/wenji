package com.example.datealarm.model

data class DateAlarm(
    val id: Int,
    val title: String,
    val triggerAtMillis: Long,
    val source: String = "手动创建",
    val enabled: Boolean = true,
    val deletedAtMillis: Long? = null,
    val acknowledged: Boolean = false,
    val snoozeCount: Int = 0,
    val isRecordOnly: Boolean = false,
    val archived: Boolean = false
)
