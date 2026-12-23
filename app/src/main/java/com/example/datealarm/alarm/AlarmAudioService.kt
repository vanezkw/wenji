package com.example.datealarm.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import com.example.datealarm.R
import com.example.datealarm.data.AlarmStore
import com.example.datealarm.model.DateAlarm
import com.example.datealarm.parser.ShareTextParser
import com.example.datealarm.ui.AlarmRingingActivity
import com.example.datealarm.widget.WenjiWidgetProvider

data class RingingState(
    val alarmId: Int,
    val title: String,
    val source: String,
    val snoozeCount: Int
)

class AlarmAudioService : Service() {
    companion object {
        const val CHANNEL_ID = "strong_date_alarm_channel_v3"
        private const val LEGACY_CHANNEL_ID_V2 = "strong_date_alarm_channel_v2"
        private const val LEGACY_SERVICE_CHANNEL_ID = "wenji_alarm_service_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.example.datealarm.ACTION_STOP"
        const val ACTION_SNOOZE_5M = "com.example.datealarm.ACTION_SNOOZE_5M"
        const val ACTION_REPOST_NOTIFICATION = "com.example.datealarm.ACTION_REPOST_NOTIFICATION"

        var activeRingingState by mutableStateOf<RingingState?>(null)
            private set

        @Volatile
        var onRingingStopped: (() -> Unit)? = null

        @Volatile
        var onAlarmsChanged: (() -> Unit)? = null

        fun ensureNotificationChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.deleteNotificationChannel(LEGACY_CHANNEL_ID_V2)
            manager.deleteNotificationChannel(LEGACY_SERVICE_CHANNEL_ID)
            val silentSoundUri = Uri.parse(
                "android.resource://${context.packageName}/${R.raw.alarm_channel_silent}"
            )
            val alarmAudioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val alarmChannel = NotificationChannel(
                CHANNEL_ID,
                "闻记强提醒闹钟",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "用于指定日期闹钟的主屏横幅与全屏强提醒"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
                enableLights(true)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 200, 300)
                setSound(silentSoundUri, alarmAudioAttrs)
            }
            manager.createNotificationChannel(alarmChannel)
        }
    }

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var isRinging = false
    private var currentInCall = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRingingAndFinish()
                return START_NOT_STICKY
            }

            ACTION_SNOOZE_5M -> {
                handleSnoozeFiveMinutes(intent)
                return START_NOT_STICKY
            }

            ACTION_REPOST_NOTIFICATION -> {
                // Android 14+ 允许侧滑清除前台通知；只要闹钟仍在响铃，立刻重新挂回通知，避免丢失关闭入口
                val state = activeRingingState
                if (isRinging && state != null) {
                    createChannel()
                    val notification = buildAlarmNotification(state, currentInCall)
                    startForeground(NOTIFICATION_ID, notification)
                } else {
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }

        val alarmId = intent?.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 0) ?: 0
        val stored = AlarmStore(this).getAll().find { it.id == alarmId }
        val rawTitle = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_TITLE)?.takeIf { it.isNotBlank() }
            ?: stored?.title
            ?: "日程强提醒"
        val title = ShareTextParser.convertWeChatEmojis(rawTitle)
        val source = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_SOURCE)?.takeIf { it.isNotBlank() }
            ?: stored?.source
            ?: "闻记"
        val snoozeCount = if (intent?.hasExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT) == true) {
            intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0)
        } else {
            stored?.snoozeCount ?: 0
        }

        val wasAlreadyRinging = isRinging
        audioManager = getSystemService(AudioManager::class.java)
        val inCall = isInPhoneOrVoiceCall()
        currentInCall = inCall
        isRinging = true

        val state = RingingState(
            alarmId = alarmId,
            title = title,
            source = source,
            snoozeCount = snoozeCount
        )
        activeRingingState = state

        createChannel()
        acquireCpuWakeLock()
        if (wasAlreadyRinging) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        val notification = buildAlarmNotification(state, inCall)
        startForeground(NOTIFICATION_ID, notification)

        // 非通话中：尝试直接拉起全屏闹钟页（前台或系统允许时生效；锁屏场景主要由 USE_FULL_SCREEN_INTENT 触发）
        if (!inCall) {
            runCatching {
                startActivity(buildFullScreenIntent(state))
            }
        }

        if (inCall) {
            // 通话中：不播放刺耳外放闹钟铃声，只触发轻柔震动提示
            startGentleVibration()
        } else {
            // 非通话中：申请音频焦点（自动暂停音乐/视频播放器），并播放循环闹钟铃声 + 震动
            requestAlarmAudioFocus()
            startAlarmAudioAndVibration()
        }

        return START_NOT_STICKY
    }

    private fun handleSnoozeFiveMinutes(intent: Intent) {
        val current = activeRingingState
        val alarmId = current?.alarmId ?: intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 0)
        val stored = AlarmStore(this).getAll().find { it.id == alarmId }
        val title = current?.title
            ?: intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_TITLE)?.takeIf { it.isNotBlank() }
            ?: stored?.title
            ?: "日程强提醒"
        val source = current?.source
            ?: intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_SOURCE)?.takeIf { it.isNotBlank() }
            ?: stored?.source
            ?: "闻记"
        val snoozeCount = current?.snoozeCount
            ?: intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, stored?.snoozeCount ?: 0)

        if (snoozeCount < AlarmScheduler.MAX_SNOOZE_COUNT) {
            val nextCount = snoozeCount + 1
            val snoozeAlarm = DateAlarm(
                id = alarmId,
                title = title,
                triggerAtMillis = System.currentTimeMillis() + 5 * 60_000L,
                source = source,
                snoozeCount = nextCount
            )
            AlarmStore(this).upsert(snoozeAlarm)
            AlarmScheduler.schedule(this, snoozeAlarm)
            WenjiWidgetProvider.updateAll(this)
            onAlarmsChanged?.invoke()
            Toast.makeText(
                this,
                "已延迟 5 分钟（第 $nextCount/${AlarmScheduler.MAX_SNOOZE_COUNT} 次）",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                this,
                "已达最大延迟次数（${AlarmScheduler.MAX_SNOOZE_COUNT}次），无法再延迟",
                Toast.LENGTH_SHORT
            ).show()
        }
        stopRingingAndFinish()
    }

    private fun stopRingingAndFinish() {
        isRinging = false
        activeRingingState = null
        releaseWakeLock()
        onRingingStopped?.invoke()
        onAlarmsChanged?.invoke()
        WenjiWidgetProvider.updateAll(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildFullScreenIntent(state: RingingState): Intent {
        return Intent(this, AlarmRingingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, state.alarmId)
            putExtra(AlarmScheduler.EXTRA_ALARM_TITLE, state.title)
            putExtra(AlarmScheduler.EXTRA_ALARM_SOURCE, state.source)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, state.snoozeCount)
        }
    }

    private fun buildAlarmNotification(state: RingingState, inCall: Boolean): Notification {
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            state.alarmId,
            buildFullScreenIntent(state),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            state.alarmId + 1,
            Intent(this, AlarmAudioService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val repostIntent = PendingIntent.getService(
            this,
            state.alarmId + 2,
            Intent(this, AlarmAudioService::class.java).apply { action = ACTION_REPOST_NOTIFICATION },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canSnooze = state.snoozeCount < AlarmScheduler.MAX_SNOOZE_COUNT
        val remainingSnoozes = (AlarmScheduler.MAX_SNOOZE_COUNT - state.snoozeCount).coerceAtLeast(0)
        val contentText = when {
            inCall -> "通话中轻提醒（已自动静音并改用轻柔震动）"
            !canSnooze -> "闻记 · 已达最大延迟次数（${AlarmScheduler.MAX_SNOOZE_COUNT}次），请及时处理"
            state.snoozeCount > 0 -> "闻记 · 第 ${state.snoozeCount} 次延迟提醒（还可延迟 $remainingSnoozes 次）"
            else -> "闻记 · 点击查看全屏提醒"
        }

        val (badgeText, badgeBgRes, badgeTextColor) = when {
            inCall -> Triple("通话保护", R.drawable.notif_badge_success, 0xFF16A34A.toInt())
            !canSnooze -> Triple("不可再延迟", R.drawable.notif_badge_danger, 0xFFE53935.toInt())
            state.snoozeCount > 0 -> Triple("延迟 ${state.snoozeCount}/${AlarmScheduler.MAX_SNOOZE_COUNT}", R.drawable.notif_badge_brand, 0xFFC83B0E.toInt())
            else -> Triple("强提醒", R.drawable.notif_badge_brand, 0xFFC83B0E.toInt())
        }

        val snoozeIntent = if (canSnooze) {
            PendingIntent.getService(
                this,
                state.alarmId + 3,
                Intent(this, AlarmAudioService::class.java).apply {
                    action = ACTION_SNOOZE_5M
                    putExtra(AlarmScheduler.EXTRA_ALARM_ID, state.alarmId)
                    putExtra(AlarmScheduler.EXTRA_ALARM_TITLE, state.title)
                    putExtra(AlarmScheduler.EXTRA_ALARM_SOURCE, state.source)
                    putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, state.snoozeCount)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            null
        }

        // 折叠态与展开/高优横幅自定义品牌视图（闻记 2.1 Section 06）
        val compactView = RemoteViews(packageName, R.layout.notification_wenji_alarm_compact).apply {
            setTextViewText(R.id.notifTitle, state.title)
            setTextViewText(R.id.notifSubtitle, contentText)
            setTextViewText(R.id.notifBadge, badgeText)
            setInt(R.id.notifBadge, "setBackgroundResource", badgeBgRes)
            setTextColor(R.id.notifBadge, badgeTextColor)
        }

        val expandedView = RemoteViews(packageName, R.layout.notification_wenji_alarm).apply {
            setTextViewText(R.id.notifTitle, state.title)
            setTextViewText(R.id.notifSubtitle, contentText)
            setTextViewText(R.id.notifBadge, badgeText)
            setInt(R.id.notifBadge, "setBackgroundResource", badgeBgRes)
            setTextColor(R.id.notifBadge, badgeTextColor)
            if (snoozeIntent != null) {
                setViewVisibility(R.id.notifBtnSnooze, View.VISIBLE)
                setOnClickPendingIntent(R.id.notifBtnSnooze, snoozeIntent)
            } else {
                setViewVisibility(R.id.notifBtnSnooze, View.GONE)
            }
            setOnClickPendingIntent(R.id.notifBtnStop, stopIntent)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_alarm)
            .setColor(0xFFFF5C28.toInt())
            .setContentTitle(state.title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(compactView)
            .setCustomBigContentView(expandedView)
            .setCustomHeadsUpContentView(expandedView)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setDeleteIntent(repostIntent)

        // 通话中不强行弹出全屏覆盖通话界面，只发顶部高优横幅 + 轻震动
        if (!inCall) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        return builder.build().apply {
            flags = flags or Notification.FLAG_NO_CLEAR or Notification.FLAG_ONGOING_EVENT
        }
    }

    private fun isInPhoneOrVoiceCall(): Boolean {
        val mode = audioManager?.mode ?: return false
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
    }

    private fun requestAlarmAudioFocus() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { /* 闹钟为短暂独占焦点 */ }
            .build()

        audioFocusRequest = request
        audioManager?.requestAudioFocus(request)
    }

    private fun startAlarmAudioAndVibration() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            setDataSource(this@AlarmAudioService, uri)
            isLooping = true
            prepare()
            start()
        }

        vibrator = getVibratorCompat()
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 400), 0))
    }

    private fun startGentleVibration() {
        vibrator = getVibratorCompat()
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 200, 300, 200), -1))
    }

    private fun getVibratorCompat(): Vibrator {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    private fun createChannel() {
        ensureNotificationChannel(this)
    }

    private fun acquireCpuWakeLock() {
        releaseWakeLock()
        runCatching {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "wenji:AlarmCpuWakeLock"
            ).apply {
                setReferenceCounted(false)
                acquire(60_000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    override fun onDestroy() {
        isRinging = false
        activeRingingState = null
        releaseWakeLock()
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
        vibrator?.cancel()
        audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        audioFocusRequest = null
        super.onDestroy()
    }
}
