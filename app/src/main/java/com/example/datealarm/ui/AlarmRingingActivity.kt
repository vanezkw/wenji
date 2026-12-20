package com.example.datealarm.ui

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.datealarm.alarm.AlarmAudioService
import com.example.datealarm.alarm.AlarmScheduler
import com.example.datealarm.data.AlarmStore
import com.example.datealarm.model.DateAlarm
import com.example.datealarm.parser.ShareTextParser
import com.example.datealarm.ui.components.WenjiIcons
import com.example.datealarm.ui.theme.BorderDefault
import com.example.datealarm.ui.theme.BrandPrimary
import com.example.datealarm.ui.theme.BrandPrimaryBorder
import com.example.datealarm.ui.theme.GooglePlayTheme
import com.example.datealarm.ui.theme.SurfaceBg
import com.example.datealarm.ui.theme.SurfaceCard
import com.example.datealarm.ui.theme.TextOnPrimary
import com.example.datealarm.ui.theme.TextPrimary
import com.example.datealarm.ui.theme.TextSecondary
import com.example.datealarm.ui.theme.WenjiRadius
import com.example.datealarm.ui.theme.WenjiTextStyles
import com.example.datealarm.widget.WenjiWidgetProvider
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class AlarmRingingActivity : ComponentActivity() {
    private var alarmIdState by mutableIntStateOf(0)
    private var titleState by mutableStateOf("日程强提醒")
    private var sourceState by mutableStateOf("闻记")
    private var snoozeCountState by mutableIntStateOf(0)
    private var timeTextState by mutableStateOf("")
    private var dateTextState by mutableStateOf("")

    private val stopListener: () -> Unit = {
        runOnUiThread {
            if (!isFinishing) finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        AlarmAudioService.onRingingStopped = stopListener
        applyAlarmIntent(intent)

        setContent {
            GooglePlayTheme(darkTheme = false) {
                val canSnooze = snoozeCountState < AlarmScheduler.MAX_SNOOZE_COUNT
                val remainingSnoozes = (AlarmScheduler.MAX_SNOOZE_COUNT - snoozeCountState).coerceAtLeast(0)

                val pulseTransition = rememberInfiniteTransition(label = "ringing_halo")
                val haloScale by pulseTransition.animateFloat(
                    initialValue = 0.96f,
                    targetValue = 1.07f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "halo_scale"
                )

                val bgBrush = Brush.verticalGradient(
                    0f to Color(0xFFFFF2EC),
                    0.45f to Color(0xFFF9FAFB),
                    1f to SurfaceBg
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bgBrush)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // 顶部三层暖橙呼吸光晕 + 64sp 主时钟
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 36.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(120.dp)
                                    .scale(haloScale)
                                    .clip(CircleShape)
                                    .background(BrandPrimary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(92.dp)
                                        .clip(CircleShape)
                                        .background(BrandPrimary.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(66.dp)
                                            .shadow(
                                                elevation = 10.dp,
                                                shape = CircleShape,
                                                ambientColor = BrandPrimary.copy(alpha = 0.4f),
                                                spotColor = BrandPrimary.copy(alpha = 0.4f)
                                            )
                                            .clip(CircleShape)
                                            .background(BrandPrimary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = WenjiIcons.Bell,
                                            contentDescription = null,
                                            tint = TextOnPrimary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = timeTextState,
                                style = WenjiTextStyles.DisplayClock,
                                color = TextPrimary
                            )
                            Text(
                                text = "$dateTextState · 闻记强提醒",
                                style = WenjiTextStyles.BodyMedium,
                                color = TextSecondary
                            )
                        }

                        // 中央提醒内容卡片（24dp 圆角 + 1dp 浅橙描边 + 柔和投影）
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(WenjiRadius.Xl),
                            color = SurfaceCard,
                            border = BorderStroke(1.dp, BrandPrimaryBorder),
                            shadowElevation = 10.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp, vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = titleState,
                                    style = WenjiTextStyles.ModalTitle,
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // 底部 4 档白底稍后提醒按钮 + 全宽主 CTA
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (canSnooze) {
                                Text(
                                    text = "正在忙？稍后再次提醒（还可延迟 $remainingSnoozes 次）",
                                    style = WenjiTextStyles.CaptionMedium,
                                    color = TextSecondary
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(5 to "5分", 15 to "15分", 30 to "30分", 60 to "1小时").forEach { (mins, label) ->
                                        Surface(
                                            onClick = { snoozeMinutes(mins) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp),
                                            shape = RoundedCornerShape(WenjiRadius.Md),
                                            color = SurfaceCard,
                                            border = BorderStroke(1.dp, BorderDefault),
                                            shadowElevation = 2.dp
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = label,
                                                    style = WenjiTextStyles.BodyBold,
                                                    color = TextPrimary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "已达最大延迟次数（${AlarmScheduler.MAX_SNOOZE_COUNT}次），本次无法再次延迟",
                                    style = WenjiTextStyles.CaptionBold,
                                    color = BrandPrimary
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            val ctaShape = RoundedCornerShape(WenjiRadius.Pill)
                            Surface(
                                onClick = {
                                    stopAlarmService()
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .shadow(
                                        elevation = 10.dp,
                                        shape = ctaShape,
                                        ambientColor = BrandPrimary.copy(alpha = 0.35f),
                                        spotColor = BrandPrimary.copy(alpha = 0.35f)
                                    ),
                                shape = ctaShape,
                                color = BrandPrimary
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "知道了，关闭闹钟",
                                        style = WenjiTextStyles.CardTitle,
                                        color = TextOnPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (AlarmAudioService.onRingingStopped === stopListener) {
            AlarmAudioService.onRingingStopped = null
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyAlarmIntent(intent)
    }

    private fun applyAlarmIntent(intent: Intent?) {
        val id = intent?.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 0) ?: 0
        val stored = AlarmStore(this).getAll().find { it.id == id }
        alarmIdState = id
        val rawTitle = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_TITLE)?.takeIf { it.isNotBlank() }
            ?: stored?.title
            ?: "日程强提醒"
        titleState = ShareTextParser.convertWeChatEmojis(rawTitle)
        sourceState = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_SOURCE)?.takeIf { it.isNotBlank() }
            ?: stored?.source
            ?: "闻记"
        snoozeCountState = if (intent?.hasExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT) == true) {
            intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0)
        } else {
            stored?.snoozeCount ?: 0
        }
        val today = LocalDate.now()
        val weekday = when (today.dayOfWeek) {
            DayOfWeek.MONDAY -> "星期一"
            DayOfWeek.TUESDAY -> "星期二"
            DayOfWeek.WEDNESDAY -> "星期三"
            DayOfWeek.THURSDAY -> "星期四"
            DayOfWeek.FRIDAY -> "星期五"
            DayOfWeek.SATURDAY -> "星期六"
            DayOfWeek.SUNDAY -> "星期日"
        }
        timeTextState = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        dateTextState = "${today.format(DateTimeFormatter.ofPattern("M月d日"))} $weekday"
    }

    private fun snoozeMinutes(minutes: Int) {
        if (snoozeCountState >= AlarmScheduler.MAX_SNOOZE_COUNT) {
            Toast.makeText(
                this,
                "已达最大延迟次数（${AlarmScheduler.MAX_SNOOZE_COUNT}次），无法再延迟",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val nextCount = snoozeCountState + 1
        stopAlarmService()
        val snoozeAlarm = DateAlarm(
            id = alarmIdState,
            title = titleState,
            triggerAtMillis = System.currentTimeMillis() + minutes * 60_000L,
            source = sourceState,
            snoozeCount = nextCount
        )
        AlarmStore(this).upsert(snoozeAlarm)
        AlarmScheduler.schedule(this, snoozeAlarm)
        AlarmAudioService.onAlarmsChanged?.invoke()
        WenjiWidgetProvider.updateAll(this)
        Toast.makeText(
            this,
            "已延迟 $minutes 分钟（第 $nextCount/${AlarmScheduler.MAX_SNOOZE_COUNT} 次）",
            Toast.LENGTH_SHORT
        ).show()
        finish()
    }

    private fun stopAlarmService() {
        startService(Intent(this, AlarmAudioService::class.java).apply {
            action = AlarmAudioService.ACTION_STOP
        })
        WenjiWidgetProvider.updateAll(this)
    }
}
