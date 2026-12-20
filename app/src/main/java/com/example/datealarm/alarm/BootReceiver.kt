package com.example.datealarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.datealarm.data.AlarmStore

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val now = System.currentTimeMillis()
        AlarmStore(context)
            .getAll()
            .filter { !it.isRecordOnly && it.enabled && it.triggerAtMillis > now }
            .forEach { AlarmScheduler.schedule(context, it) }
    }
}
