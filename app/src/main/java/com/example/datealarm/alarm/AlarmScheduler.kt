package com.example.datealarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.datealarm.MainActivity
import com.example.datealarm.model.DateAlarm

object AlarmScheduler {
    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_ALARM_TITLE = "extra_alarm_title"
    const val EXTRA_ALARM_SOURCE = "extra_alarm_source"
    const val EXTRA_SNOOZE_COUNT = "extra_snooze_count"
    const val MAX_SNOOZE_COUNT = 3

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        return alarmManager.canScheduleExactAlarms()
    }

    /**
     * @return true if scheduled successfully, false if exact alarm permission is missing or time is in the past.
     */
    fun schedule(context: Context, alarm: DateAlarm): Boolean {
        if (alarm.triggerAtMillis <= System.currentTimeMillis()) return false
        if (!canScheduleExact(context)) return false

        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val serviceIntent = Intent(context, AlarmAudioService::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_ALARM_TITLE, alarm.title)
            putExtra(EXTRA_ALARM_SOURCE, alarm.source)
            putExtra(EXTRA_SNOOZE_COUNT, alarm.snoozeCount)
        }
        // 直接通过 getForegroundService 拉起响铃前台服务，省去 BroadcastReceiver 中转，降低国产 ROM 拦截概率
        val pendingIntent = PendingIntent.getForegroundService(
            context,
            alarm.id,
            serviceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            alarm.id,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return runCatching {
            val info = AlarmManager.AlarmClockInfo(alarm.triggerAtMillis, showIntent)
            alarmManager.setAlarmClock(info, pendingIntent)
            true
        }.getOrDefault(false)
    }

    fun cancel(context: Context, alarmId: Int) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, AlarmAudioService::class.java)
        val pendingIntent = PendingIntent.getForegroundService(
            context,
            alarmId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}
