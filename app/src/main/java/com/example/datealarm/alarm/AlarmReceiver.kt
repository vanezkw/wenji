package com.example.datealarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val serviceIntent = Intent(context, AlarmAudioService::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 0))
            putExtra(AlarmScheduler.EXTRA_ALARM_TITLE, intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_TITLE))
            putExtra(AlarmScheduler.EXTRA_ALARM_SOURCE, intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_SOURCE))
            putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0))
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
