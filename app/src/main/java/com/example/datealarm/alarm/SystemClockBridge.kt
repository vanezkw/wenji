package com.example.datealarm.alarm

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import java.time.Duration
import java.time.LocalDateTime

object SystemClockBridge {
    /**
     * Android 标准 AlarmClock.ACTION_SET_ALARM 仅支持 24 小时内的单次闹钟（时+分）。
     * 若目标时间在未来 24 小时内，自动写入系统自带时钟（白名单进程，杀后台也能必响）。
     */
    fun isWithin24Hours(target: LocalDateTime, now: LocalDateTime = LocalDateTime.now()): Boolean {
        val diff = Duration.between(now, target)
        return !diff.isNegative && diff.toHours() < 24
    }

    fun syncToSystemClock(context: Context, title: String, target: LocalDateTime): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, target.hour)
            putExtra(AlarmClock.EXTRA_MINUTES, target.minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, "【闻记】$title")
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
