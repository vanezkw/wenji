package com.example.datealarm.ui

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.datealarm.alarm.AlarmAudioService
import com.example.datealarm.alarm.AlarmScheduler
import com.example.datealarm.data.AlarmStore
import com.example.datealarm.model.DateAlarm
import com.example.datealarm.parser.ShareTextParser
import com.example.datealarm.ui.theme.GooglePlayTheme
import com.example.datealarm.widget.WenjiWidgetProvider
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class AlarmRingingActivity : ComponentActivity() {
    private var alarmIdState by mutableIntStateOf(0)
    private var titleState by mutableStateOf("日程强提醒")
    private var sourceState by mutableStateOf("闻记")
    private var timeTextState by mutableStateOf("")
    private var dateTextState by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        applyAlarmIntent(intent)

        setContent {
            GooglePlayTheme(darkTheme = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 36.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = timeTextState,
                                fontSize = 64.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "$dateTextState · 日期强提醒",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = titleState,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "来源：$sourceState",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "正在忙？稍后再次提醒",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(5 to "5分", 15 to "15分", 30 to "30分", 60 to "1小时").forEach { (mins, label) ->
                                    FilledTonalButton(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(16.dp),
                                        onClick = { snoozeMinutes(mins) }
                                    ) {
                                        Text(label, maxLines = 1)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Button(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                shape = RoundedCornerShape(28.dp),
                                onClick = {
                                    stopAlarmService()
                                    finish()
                                }
                            ) {
                                Text("知道了，关闭闹钟", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }
        }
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
            ?: "日期闹钟"
        timeTextState = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        dateTextState = LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日"))
    }

    private fun snoozeMinutes(minutes: Int) {
        stopAlarmService()
        val snoozeAlarm = DateAlarm(
            id = alarmIdState,
            title = titleState,
            triggerAtMillis = System.currentTimeMillis() + minutes * 60_000L,
            source = sourceState
        )
        AlarmStore(this).upsert(snoozeAlarm)
        AlarmScheduler.schedule(this, snoozeAlarm)
        WenjiWidgetProvider.updateAll(this)
        Toast.makeText(this, "已延后 ${minutes} 分钟后再次提醒", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun stopAlarmService() {
        startService(Intent(this, AlarmAudioService::class.java).apply {
            action = AlarmAudioService.ACTION_STOP
        })
        WenjiWidgetProvider.updateAll(this)
    }
}
