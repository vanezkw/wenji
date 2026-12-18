package com.example.datealarm.alarm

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
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.datealarm.parser.ShareTextParser
import com.example.datealarm.ui.AlarmRingingActivity

class AlarmAudioService : Service() {
    companion object {
        const val CHANNEL_ID = "strong_date_alarm_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.example.datealarm.ACTION_STOP"
    }

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val alarmId = intent?.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 0) ?: 0
        val title = ShareTextParser.convertWeChatEmojis(
            intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_TITLE) ?: "日程强提醒"
        )
        val source = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_SOURCE) ?: "闻记"

        audioManager = getSystemService(AudioManager::class.java)
        val inCall = isInPhoneOrVoiceCall()

        createChannel()

        val fullScreenIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmScheduler.EXTRA_ALARM_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_ALARM_SOURCE, source)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            alarmId,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            alarmId + 1,
            Intent(this, AlarmAudioService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(
                if (inCall) "通话中轻提醒（来源：$source）" else "来源：$source · 点击查看全屏提醒"
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "关闭闹钟", stopIntent)

        // 通话中不强行弹出全屏覆盖通话界面，只发顶部高优通知 + 轻震动
        if (!inCall) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        startForeground(NOTIFICATION_ID, builder.build())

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
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "日期强提醒闹钟",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "用于指定日期闹钟的全屏弹窗强提醒"
            setBypassDnd(true)
            enableVibration(true)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
        vibrator?.cancel()
        audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        audioFocusRequest = null
        super.onDestroy()
    }
}
