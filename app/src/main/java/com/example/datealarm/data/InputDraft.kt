package com.example.datealarm.data

data class AddFormDraft(
    val recordOnlyMode: Boolean,
    val title: String,
    val dateTimeIso: String,
    val source: String,
    val detectedTimeHint: String?,
    val userManuallyPickedTime: Boolean,
    val errorHint: String?,
    val selectedTab: Int,
    val filterIndex: Int,
    val logDateIso: String,
    val logWeekMode: Boolean
)

data class EditAlarmDraft(
    val alarmId: Int,
    val editText: String,
    val editError: String?,
    val selectedTab: Int,
    val filterIndex: Int,
    val logDateIso: String,
    val logWeekMode: Boolean
)

sealed class InputDraft {
    data class AddForm(val draft: AddFormDraft) : InputDraft()
    data class EditAlarm(val draft: EditAlarmDraft) : InputDraft()
}
