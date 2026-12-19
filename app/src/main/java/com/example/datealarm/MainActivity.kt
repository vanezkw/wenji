package com.example.datealarm

import android.Manifest
import android.app.DatePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.ContextThemeWrapper
import android.widget.NumberPicker
import android.widget.Toast
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.datealarm.alarm.AlarmAudioService
import com.example.datealarm.alarm.AlarmScheduler
import com.example.datealarm.alarm.SystemClockBridge
import com.example.datealarm.data.AlarmStore
import com.example.datealarm.model.DateAlarm
import com.example.datealarm.parser.ShareTextParser
import com.example.datealarm.ui.theme.GooglePlayTheme
import com.example.datealarm.util.PermissionStatus
import com.example.datealarm.util.VendorSettingsHelper
import com.example.datealarm.widget.WenjiWidgetProvider
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipInputStream
import kotlin.math.ceil

class MainActivity : ComponentActivity() {
    companion object {
        private const val MAX_TITLE_LENGTH = 100
    }

    private lateinit var store: AlarmStore
    private var selectedTab by mutableIntStateOf(0) // 0=闻记, 1=日志, 2=防漏响
    private var filterIndex by mutableIntStateOf(0) // 0=待提醒, 1=已过期, 2=回收站
    private var logDateState by mutableStateOf(LocalDate.now())
    private var logWeekMode by mutableStateOf(false)
    private var showAddSheet by mutableStateOf(false)
    private var pendingClipboardImport by mutableStateOf(false)
    private var detailAlarm by mutableStateOf<DateAlarm?>(null)
    private var pendingDeleteAlarm by mutableStateOf<DateAlarm?>(null)
    private var showEmptyTrashDialog by mutableStateOf(false)
    private var lastBackPressMillis = 0L

    private var titleState by mutableStateOf("")
    private var dateTimeState by mutableStateOf(LocalDateTime.now().plusMinutes(5).withSecond(0).withNano(0))
    private var sourceState by mutableStateOf("手动创建")
    private var errorHintState by mutableStateOf<String?>(null)
    private var alarmsState by mutableStateOf<List<DateAlarm>>(emptyList())
    private var trashState by mutableStateOf<List<DateAlarm>>(emptyList())
    private var permissionStatus by mutableStateOf(
        PermissionStatus(
            notificationsEnabled = true,
            exactAlarmEnabled = true,
            fullScreenIntentEnabled = true,
            batteryOptimizationIgnored = false
        )
    )

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissionStatus = VendorSettingsHelper.checkStatus(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 强制浅色沉浸式全面屏状态栏/导航栏（深色文字图标），避免系统深色模式下状态栏白字撞白底
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        store = AlarmStore(this)
        refreshAlarms()
        permissionStatus = VendorSettingsHelper.checkStatus(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        handleShareIntent(intent)

        setContent {
            GooglePlayTheme {
                AppRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshAlarms()
        permissionStatus = VendorSettingsHelper.checkStatus(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && pendingClipboardImport) {
            pendingClipboardImport = false
            importFromClipboard()
        }
    }

    private fun refreshAlarms() {
        alarmsState = store.getAll()
        trashState = store.getTrash()
        WenjiWidgetProvider.updateAll(this)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return

        // 处理桌面小组件点击事件（默认进待提醒 / + 新建 / 粘贴）
        when (intent.getStringExtra(WenjiWidgetProvider.EXTRA_WIDGET_ACTION)) {
            WenjiWidgetProvider.ACTION_OPEN_UPCOMING -> {
                selectedTab = 0
                filterIndex = 0
                showAddSheet = false
                return
            }
            WenjiWidgetProvider.ACTION_OPEN_ADD -> {
                selectedTab = 0
                filterIndex = 0
                resetAddForm()
                showAddSheet = true
                return
            }
            WenjiWidgetProvider.ACTION_OPEN_PASTE -> {
                selectedTab = 0
                resetAddForm()
                showAddSheet = true
                // Android 10+ 需等窗口获得焦点后才允许读取剪贴板，延迟到 onWindowFocusChanged 执行
                pendingClipboardImport = true
                return
            }
        }

        val incomingText = when (intent.action) {
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                if (!text.isNullOrBlank()) {
                    text
                } else {
                    getUriExtra(intent, Intent.EXTRA_STREAM)?.let { extractSharedUriContent(it) }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val textList = intent.getStringArrayListExtra(Intent.EXTRA_TEXT)
                    ?.filter { it.isNotBlank() }
                    ?.joinToString("\n")
                if (!textList.isNullOrBlank()) {
                    textList
                } else {
                    getUriListExtra(intent, Intent.EXTRA_STREAM)
                        ?.mapNotNull { extractSharedUriContent(it) }
                        ?.takeIf { it.isNotEmpty() }
                        ?.joinToString("\n")
                }
            }
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            else -> null
        } ?: return

        val refHost = referrer?.host.orEmpty()
        val streamAuth = getUriExtra(intent, Intent.EXTRA_STREAM)?.authority.orEmpty()
        val detectedSource = when {
            refHost.contains("tencent.mm", ignoreCase = true) || streamAuth.contains("tencent.mm", ignoreCase = true) -> "微信"
            refHost.contains("wework", ignoreCase = true) || streamAuth.contains("wework", ignoreCase = true) -> "企业微信"
            else -> "外部分享"
        }

        applyParsedText(incomingText, detectedSource)
        selectedTab = 0
        showAddSheet = true
    }

    @Suppress("DEPRECATION")
    private fun getUriExtra(intent: Intent, key: String): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(key, Uri::class.java)
        } else {
            intent.getParcelableExtra(key)
        }
    }

    @Suppress("DEPRECATION")
    private fun getUriListExtra(intent: Intent, key: String): ArrayList<Uri>? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(key, Uri::class.java)
        } else {
            intent.getParcelableArrayListExtra(key)
        }
    }

    private fun extractSharedUriContent(uri: Uri): String? {
        val displayName = resolveDisplayName(uri)
        val mime = runCatching { contentResolver.getType(uri) }.getOrNull().orEmpty()
        val isZip = displayName?.endsWith(".zip", ignoreCase = true) == true ||
            mime.contains("zip", ignoreCase = true)
        val isTxt = displayName?.endsWith(".txt", ignoreCase = true) == true ||
            mime.equals("text/plain", ignoreCase = true)

        if (isZip) {
            val extracted = extractTxtFromZip(uri)
            if (!extracted.isNullOrBlank()) return extracted
        } else if (isTxt) {
            val extracted = readSmallTextStream(uri)
            if (!extracted.isNullOrBlank()) return extracted
        }
        return displayName
    }

    private fun extractTxtFromZip(uri: Uri): String? {
        return runCatching {
            val parts = mutableListOf<String>()
            contentResolver.openInputStream(uri)?.use { raw ->
                ZipInputStream(raw).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name.endsWith(".txt", ignoreCase = true)) {
                            val bytes = readBoundedBytes(zis, maxBytes = 64 * 1024)
                            val decoded = cleanWeChatChatTranscript(decodeTextBytes(bytes))
                            if (decoded.isNotEmpty()) {
                                parts.add(decoded)
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            parts.joinToString("\n").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /**
     * 清理微信合并转发 txt 的元数据与非文本占位行：
     * 1. 分隔线、以点开头的发件人昵称行、独立的消息日期时间行
     * 2. 微信媒体/非文本占位符（如 [图片]、[视频通话]、[语音]、[视频]、[文件]、[动画表情]、[位置]、[链接]、[小程序] 等）
     * 仅保留纯文本消息正文（正文里提到的日期与微信表情均保留），再由 100 字符上限截取。
     */
    private fun cleanWeChatChatTranscript(raw: String): String {
        val dividerRegex = Regex("^[—\\-=*_]{3,}.*$")
        // 以点/圆点开头的发件人昵称行（如 "· 张三" / "• 李四" / ". 王五"）
        val senderLineRegex = Regex("^[·•・●▪.]\\s*\\S.*$")
        // 整行仅为消息发送日期/时间的元数据行（如 "2026-12-19 16:30:12"、"2026/12/19 16:30"、"12-19 16:30"）
        val timestampLineRegex = Regex(
            "^(\\d{4}[-/.年]\\d{1,2}[-/.月]\\d{1,2}日?(\\s+\\d{1,2}:\\d{2}(:\\d{2})?)?|\\d{1,2}[-/.月]\\d{1,2}日?\\s+\\d{1,2}:\\d{2}(:\\d{2})?)$"
        )
        // 微信非文本媒体/系统消息占位行（中括号 [] 或 【】）
        val mediaPlaceholderRegex = Regex(
            "^[\\[【](图片|视频|视频通话|语音|语音通话|动画表情|表情包|文件|位置|名片|个人名片|链接|小程序|音乐|转账|聊天记录|合并转发的聊天记录|视频号|直播|通话|不支持的消息类型|引用消息)[^\\]】]*[\\]】].*$"
        )
        return raw.lineSequence()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !dividerRegex.matches(line) &&
                    !senderLineRegex.matches(line) &&
                    !timestampLineRegex.matches(line) &&
                    !mediaPlaceholderRegex.matches(line)
            }
            .joinToString("\n")
    }

    private fun readSmallTextStream(uri: Uri): String? {
        return runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                decodeTextBytes(readBoundedBytes(input, maxBytes = 64 * 1024)).trim()
            }?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun readBoundedBytes(input: java.io.InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var remaining = maxBytes
        while (remaining > 0) {
            val n = input.read(buf, 0, minOf(buf.size, remaining))
            if (n <= 0) break
            out.write(buf, 0, n)
            remaining -= n
        }
        return out.toByteArray()
    }

    private fun decodeTextBytes(bytes: ByteArray): String {
        val utf8 = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
        return if (utf8.contains('\uFFFD')) {
            runCatching { String(bytes, Charset.forName("GB18030")) }.getOrDefault(utf8)
        } else {
            utf8
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)?.trim()
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    }

    private fun applyParsedText(rawText: String, sourceLabel: String) {
        val parsed = ShareTextParser.parse(rawText)
        titleState = parsed.title.take(MAX_TITLE_LENGTH)
        dateTimeState = if (parsed.dateTime.isAfter(LocalDateTime.now())) {
            parsed.dateTime
        } else {
            LocalDateTime.now().plusMinutes(5).withSecond(0).withNano(0)
        }
        sourceState = sourceLabel
        errorHintState = null
    }

    private fun importFromClipboard() {
        val cm = getSystemService(ClipboardManager::class.java)
        val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
        if (clipText.isNullOrEmpty()) {
            Toast.makeText(this, "剪贴板为空，请先复制文本内容", Toast.LENGTH_SHORT).show()
            return
        }
        applyParsedText(clipText, "剪贴板")
        Toast.makeText(this, "已从剪贴板识别时间与内容", Toast.LENGTH_SHORT).show()
    }

    private fun roundUpTo5Min(dt: LocalDateTime): LocalDateTime {
        val rem = dt.minute % 5
        val adjusted = if (rem == 0) dt else dt.plusMinutes((5 - rem).toLong())
        return adjusted.withSecond(0).withNano(0)
    }

    private fun resetAddForm() {
        titleState = ""
        dateTimeState = roundUpTo5Min(LocalDateTime.now().plusMinutes(10))
        sourceState = "手动创建"
        errorHintState = null
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun AppRoot() {
        val missingCount = permissionStatus.missingCount

        // 防误触返回退出：非首页先切回首页；首页首次返回 Toast 提示「再按一次退出」，1 秒内再按一次直接退出
        BackHandler(enabled = !showAddSheet && detailAlarm == null && pendingDeleteAlarm == null && !showEmptyTrashDialog) {
            if (selectedTab != 0) {
                selectedTab = 0
            } else {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMillis <= 1000L) {
                    finish()
                } else {
                    lastBackPressMillis = now
                    Toast.makeText(this@MainActivity, "再按一次退出", Toast.LENGTH_SHORT).show()
                }
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
                        label = { Text("闻记") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Rounded.DateRange, contentDescription = null) },
                        label = { Text("日志") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        label = {
                            Text(if (missingCount > 0) "防漏响($missingCount)" else "防漏响")
                        }
                    )
                }
            },
            floatingActionButton = {
                if (selectedTab == 0) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            resetAddForm()
                            showAddSheet = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("新建闹钟", fontWeight = FontWeight.Medium) }
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AlarmAudioService.activeRingingState?.let { ringing ->
                    val canSnooze = ringing.snoozeCount < AlarmScheduler.MAX_SNOOZE_COUNT
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "正在响铃：${ringing.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                            ) {
                                if (canSnooze) {
                                    Surface(
                                        onClick = {
                                            startService(Intent(this@MainActivity, AlarmAudioService::class.java).apply {
                                                action = AlarmAudioService.ACTION_SNOOZE_5M
                                                putExtra(AlarmScheduler.EXTRA_ALARM_ID, ringing.alarmId)
                                                putExtra(AlarmScheduler.EXTRA_ALARM_TITLE, ringing.title)
                                                putExtra(AlarmScheduler.EXTRA_ALARM_SOURCE, ringing.source)
                                                putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, ringing.snoozeCount)
                                            })
                                            refreshAlarms()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "延迟5分钟 (${ringing.snoozeCount}/${AlarmScheduler.MAX_SNOOZE_COUNT})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        startService(Intent(this@MainActivity, AlarmAudioService::class.java).apply {
                                            action = AlarmAudioService.ACTION_STOP
                                        })
                                        refreshAlarms()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                ) {
                                    Text(
                                        text = "关闭闹钟",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> HomeAlarmsScreen(missingCount)
                        1 -> WorkLogScreen()
                        else -> PermissionGuideScreen(permissionStatus)
                    }
                }
            }
        }

        // 新建闹钟底部弹窗
        if (showAddSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = {
                    showAddSheet = false
                    resetAddForm()
                },
                modifier = Modifier.statusBarsPadding(),
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                val sheetView = LocalView.current
                SideEffect {
                    (sheetView.parent as? DialogWindowProvider)?.window?.let { dialogWindow ->
                        WindowCompat.getInsetsController(dialogWindow, sheetView).apply {
                            isAppearanceLightStatusBars = true
                            isAppearanceLightNavigationBars = true
                        }
                    }
                }
                AddAlarmSheetContent(onDismiss = {
                    showAddSheet = false
                    resetAddForm()
                })
            }
        }

        // 长文本完整详情弹窗（待提醒支持仅修改内容，不可修改时间）
        detailAlarm?.let { alarm ->
            val dt = Instant.ofEpochMilli(alarm.triggerAtMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime()
            val formatted = dt.format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm"))
            val inTrash = alarm.deletedAtMillis != null
            val isUpcoming = !inTrash && alarm.triggerAtMillis > System.currentTimeMillis()
            var isEditing by remember(alarm.id) { mutableStateOf(false) }
            var editText by remember(alarm.id) { mutableStateOf(alarm.title) }
            var editError by remember(alarm.id) { mutableStateOf<String?>(null) }

            AlertDialog(
                onDismissRequest = { detailAlarm = null },
                title = {
                    Text(
                        text = when {
                            isEditing -> "修改提醒内容"
                            inTrash -> "回收站提醒详情"
                            else -> "提醒详情"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isEditing) {
                                "$formatted（时间不可修改）"
                            } else {
                                "$formatted · 来源：${alarm.source}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (isEditing) {
                            OutlinedTextField(
                                value = editText,
                                onValueChange = {
                                    editText = it
                                    editError = null
                                },
                                label = { Text("提醒内容") },
                                minLines = 3,
                                maxLines = 6,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            editError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = ShareTextParser.convertWeChatEmojis(alarm.title),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    if (isEditing) {
                        Button(onClick = {
                            val trimmed = editText.trim()
                            if (trimmed.isEmpty()) {
                                editError = "提醒内容不能为空"
                                return@Button
                            }
                            val updated = alarm.copy(title = trimmed)
                            store.upsert(updated)
                            if (updated.triggerAtMillis > System.currentTimeMillis()) {
                                AlarmScheduler.schedule(this@MainActivity, updated)
                            }
                            refreshAlarms()
                            detailAlarm = null
                            Toast.makeText(this@MainActivity, "已更新提醒内容", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("保存")
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (isUpcoming) {
                                TextButton(onClick = {
                                    editText = alarm.title
                                    editError = null
                                    isEditing = true
                                }) {
                                    Text("修改")
                                }
                            }
                            TextButton(onClick = { detailAlarm = null }) {
                                Text("关闭")
                            }
                        }
                    }
                },
                dismissButton = {
                    if (isEditing) {
                        TextButton(onClick = {
                            editText = alarm.title
                            editError = null
                            isEditing = false
                        }) { Text("取消") }
                    } else if (inTrash) {
                        TextButton(onClick = {
                            restoreAlarm(alarm)
                            detailAlarm = null
                        }) { Text("恢复闹钟") }
                    } else {
                        TextButton(onClick = {
                            detailAlarm = null
                            pendingDeleteAlarm = alarm
                        }) { Text("删除") }
                    }
                }
            )
        }

        // 删除二次确认对话框（移入 7 天回收站）
        pendingDeleteAlarm?.let { alarm ->
            val isTrashItem = alarm.deletedAtMillis != null
            AlertDialog(
                onDismissRequest = { pendingDeleteAlarm = null },
                title = {
                    Text(if (isTrashItem) "彻底删除这条提醒？" else "移入回收站？")
                },
                text = {
                    Text(
                        if (isTrashItem) {
                            "彻底删除后将无法恢复：「${alarm.title.take(30)}」"
                        } else {
                            "「${alarm.title.take(30)}」将停止提醒并移入回收站，7 天内可随时恢复，到期自动清理。"
                        }
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        if (isTrashItem) {
                            store.deletePermanently(alarm.id)
                            Toast.makeText(this@MainActivity, "已彻底删除", Toast.LENGTH_SHORT).show()
                        } else {
                            AlarmScheduler.cancel(this@MainActivity, alarm.id)
                            store.moveToTrash(alarm.id)
                            Toast.makeText(this@MainActivity, "已移入回收站（保留7天）", Toast.LENGTH_SHORT).show()
                        }
                        refreshAlarms()
                        pendingDeleteAlarm = null
                    }) {
                        Text(if (isTrashItem) "彻底删除" else "移入回收站")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteAlarm = null }) {
                        Text("取消")
                    }
                }
            )
        }

        // 清空回收站二次确认弹窗
        if (showEmptyTrashDialog) {
            AlertDialog(
                onDismissRequest = { showEmptyTrashDialog = false },
                title = { Text("清空回收站？") },
                text = { Text("将彻底删除回收站里的全部 ${trashState.size} 条记录，删除后无法恢复。") },
                confirmButton = {
                    Button(onClick = {
                        store.emptyTrash()
                        refreshAlarms()
                        showEmptyTrashDialog = false
                        Toast.makeText(this@MainActivity, "回收站已清空", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("全部清空")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEmptyTrashDialog = false }) {
                        Text("取消")
                    }
                }
            )
        }
    }

    private fun restoreAlarm(alarm: DateAlarm) {
        val restored = store.restoreFromTrash(alarm.id)
        if (restored != null && restored.triggerAtMillis > System.currentTimeMillis()) {
            AlarmScheduler.schedule(this, restored)
            Toast.makeText(this, "已恢复并重新开启闹钟", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "已恢复到已过期列表", Toast.LENGTH_SHORT).show()
        }
        refreshAlarms()
    }

    @Composable
    private fun HomeAlarmsScreen(missingCount: Int) {
        val nowMillis = System.currentTimeMillis()
        val upcomingAlarms = alarmsState.filter { it.triggerAtMillis > nowMillis }
        val expiredAlarms = alarmsState.filter { it.triggerAtMillis <= nowMillis }
        val displayed = when (filterIndex) {
            0 -> upcomingAlarms
            1 -> expiredAlarms
            else -> trashState
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 简洁清爽的首页标题（固定 48.dp 高度，切到回收站显示「清空回收站」时绝不跳动）
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "闻记",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (filterIndex == 2 && trashState.isNotEmpty()) {
                        IconButton(onClick = { showEmptyTrashDialog = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "清空回收站",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 顶部三等分分类栏：均分整行宽度，无需滚动
            item {
                val tabs = listOf(
                    "待提醒 (${upcomingAlarms.size})",
                    "已过期 (${expiredAlarms.size})",
                    "回收站 (${trashState.size})"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { idx, label ->
                        SegmentPill(
                            text = label,
                            selected = filterIndex == idx,
                            onClick = { filterIndex = idx },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (missingCount > 0 && filterIndex == 0) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ),
                        onClick = { selectedTab = 2 }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "还有 $missingCount 项防漏响权限未完成",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "点击一键配置，确保息屏与跨天提醒准时响铃",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "去配置",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (displayed.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = when (filterIndex) {
                                    1 -> "暂无已过期记录"
                                    2 -> "回收站为空"
                                    else -> "暂无待提醒闹钟"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when (filterIndex) {
                                    2 -> "删除的闹钟会在这里保留 7 天，随时可以恢复"
                                    else -> "点击右下角「新建闹钟」添加提醒，支持在弹窗内一键粘贴识别"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (filterIndex == 1) {
                val today = LocalDate.now()
                val zone = ZoneId.systemDefault()
                val todayExpired = expiredAlarms
                    .filter { Instant.ofEpochMilli(it.triggerAtMillis).atZone(zone).toLocalDate() == today }
                    .sortedByDescending { it.triggerAtMillis }
                val earlierExpired = expiredAlarms
                    .filter { Instant.ofEpochMilli(it.triggerAtMillis).atZone(zone).toLocalDate() != today }
                    .sortedByDescending { it.triggerAtMillis }

                if (todayExpired.isNotEmpty()) {
                    item {
                        Text(
                            text = "今天已过期 (${todayExpired.size}) · 长按可标已阅变灰",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(todayExpired, key = { it.id }) { alarm ->
                        PlayStyleAlarmCard(
                            alarm = alarm,
                            isExpired = true,
                            isTrash = false,
                            highlightTodayExpired = !alarm.acknowledged,
                            allowLongPressAck = true
                        )
                    }
                }

                if (earlierExpired.isNotEmpty()) {
                    item {
                        Text(
                            text = "更早以前 (${earlierExpired.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = if (todayExpired.isNotEmpty()) 6.dp else 0.dp)
                        )
                    }
                    items(earlierExpired, key = { it.id }) { alarm ->
                        PlayStyleAlarmCard(
                            alarm = alarm,
                            isExpired = true,
                            isTrash = false,
                            highlightTodayExpired = false
                        )
                    }
                }
            } else {
                items(displayed, key = { it.id }) { alarm ->
                    PlayStyleAlarmCard(
                        alarm = alarm,
                        isExpired = alarm.triggerAtMillis <= nowMillis,
                        isTrash = filterIndex == 2,
                        highlightTodayExpired = false
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun PlayStyleAlarmCard(
        alarm: DateAlarm,
        isExpired: Boolean,
        isTrash: Boolean,
        highlightTodayExpired: Boolean = false,
        allowLongPressAck: Boolean = false
    ) {
        val haptic = LocalHapticFeedback.current
        val dt = Instant.ofEpochMilli(alarm.triggerAtMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDateTime()
        val today = LocalDate.now()
        val datePrefix = when (dt.toLocalDate()) {
            today -> "今天"
            today.plusDays(1) -> "明天"
            today.plusDays(2) -> "后天"
            else -> if (dt.year == today.year) {
                dt.format(DateTimeFormatter.ofPattern("M月d日"))
            } else {
                dt.format(DateTimeFormatter.ofPattern("yyyy年M月d日"))
            }
        }
        val dateTimeText = "$datePrefix ${dt.format(DateTimeFormatter.ofPattern("HH:mm"))}"

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = { detailAlarm = alarm },
                    onLongClick = {
                        if (allowLongPressAck) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val ack = store.toggleAcknowledged(alarm.id)
                            refreshAlarms()
                            Toast.makeText(
                                this@MainActivity,
                                if (ack) "已标为已阅" else "已恢复高亮提醒",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (highlightTodayExpired) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(
                width = 1.dp,
                color = if (highlightTodayExpired) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outline
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 顶部通栏：左侧日期时间 + 来源标签，最右侧紧凑操作图标（回收站为恢复+彻底删除，其余为删除）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = dateTimeText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if ((!isExpired && !isTrash) || highlightTodayExpired) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = alarm.source,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (isTrash) {
                            IconButton(
                                onClick = { restoreAlarm(alarm) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "恢复",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { pendingDeleteAlarm = alarm },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = if (isTrash) "彻底删除" else "删除",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // 主体文字：占满整张卡片宽度，不再被左右挤压
                Text(
                    text = ShareTextParser.convertWeChatEmojis(alarm.title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if ((!isExpired && !isTrash) || highlightTodayExpired) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                )
            }
        }
    }

    @Composable
    private fun AddAlarmSheetContent(onDismiss: () -> Unit) {
        val displayDateTime = dateTimeState.format(DateTimeFormatter.ofPattern("yyyy年M月d日  HH:mm"))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "闻记闹钟",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            // 默认 3 行高度的多行输入框（最多 100 字符），右下角放「清空 / 粘贴」
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                OutlinedTextField(
                    value = titleState,
                    onValueChange = {
                        titleState = it.take(MAX_TITLE_LENGTH)
                        errorHintState = null
                    },
                    label = { Text("提醒内容") },
                    placeholder = { Text("例如：下周二上午10点项目评审") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${titleState.length} / $MAX_TITLE_LENGTH 字",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (titleState.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    titleState = ""
                                    sourceState = "手动创建"
                                    errorHintState = null
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("清空", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        TextButton(
                            onClick = { importFromClipboard() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("粘贴", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // 快捷时间选项：4 项单行铺满，无需横向滑动（10分钟后 / 半小时后 / 1小时后 / 2小时后）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val quickPresets = listOf(
                    10L to "10分钟",
                    30L to "半小时",
                    60L to "1小时",
                    120L to "2小时"
                )
                quickPresets.forEach { (mins, label) ->
                    OutlinedButton(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        onClick = {
                            dateTimeState = roundUpTo5Min(LocalDateTime.now().plusMinutes(mins))
                            errorHintState = null
                        }
                    ) {
                        Text(
                            text = "${label}后",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }

            // 极简三列数字滚轮选择器（日期 / 时 / 分），直接滑动选数字，不再弹复杂日历与表盘
            InlineDateTimeWheelPicker(
                dateTime = dateTimeState,
                onDateTimeChange = { updated ->
                    dateTimeState = updated
                    errorHintState = null
                }
            )

            errorHintState?.let { hint ->
                Text(
                    text = hint,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                onClick = {
                    val triggerMillis = dateTimeState.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    if (triggerMillis <= System.currentTimeMillis()) {
                        errorHintState = "所选时间已过期，请重新选择未来的日期和时间"
                        return@Button
                    }
                    if (!AlarmScheduler.canScheduleExact(this@MainActivity)) {
                        Toast.makeText(this@MainActivity, "请先授予精确闹钟权限", Toast.LENGTH_LONG).show()
                        VendorSettingsHelper.openExactAlarmSettings(this@MainActivity)
                        return@Button
                    }

                    val cleanTitle = ShareTextParser.convertWeChatEmojis(titleState.trim())
                    if (cleanTitle.isEmpty()) {
                        errorHintState = "请先填写提醒内容"
                        return@Button
                    }

                    val now = System.currentTimeMillis()
                    val targetMinute = triggerMillis / 60_000L
                    val existingSameTime = store.getAll().find {
                        it.triggerAtMillis > now && it.triggerAtMillis / 60_000L == targetMinute
                    }

                    val alarm = if (existingSameTime != null) {
                        existingSameTime.copy(title = "${existingSameTime.title}\n$cleanTitle")
                    } else {
                        DateAlarm(
                            id = (now % Int.MAX_VALUE).toInt(),
                            title = cleanTitle,
                            triggerAtMillis = triggerMillis,
                            source = sourceState
                        )
                    }

                    if (AlarmScheduler.schedule(this@MainActivity, alarm)) {
                        store.upsert(alarm)
                        refreshAlarms()
                        onDismiss()
                        val msg = if (existingSameTime != null) "已合并到同一时间的提醒中" else "已设置闻记闹钟"
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    } else {
                        errorHintState = "设置闹钟失败，请检查权限"
                    }
                }
            ) {
                Text("保存日期强闹钟", style = MaterialTheme.typography.titleSmall)
            }
        }
    }

    @Composable
    private fun InlineDateTimeWheelPicker(
        dateTime: LocalDateTime,
        onDateTimeChange: (LocalDateTime) -> Unit
    ) {
        val today = LocalDate.now()
        val daysCount = 90
        val dateLabels = Array(daysCount) { offset ->
            val d = today.plusDays(offset.toLong())
            when (offset) {
                0 -> "今天"
                1 -> "明天"
                2 -> "后天"
                else -> d.format(DateTimeFormatter.ofPattern("M月d日"))
            }
        }
        val hourLabels = Array(24) { String.format("%02d时", it) }
        val minuteLabels = Array(12) { String.format("%02d分", it * 5) }
        val selectedDayIndex = java.time.temporal.ChronoUnit.DAYS.between(today, dateTime.toLocalDate())
            .toInt()
            .coerceIn(0, daysCount - 1)
        val selectedMinuteIndex = (dateTime.minute / 5).coerceIn(0, 11)

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AndroidView(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(132.dp),
                    factory = { ctx ->
                        NumberPicker(ContextThemeWrapper(ctx, android.R.style.Theme_Material_Light)).apply {
                            minValue = 0
                            maxValue = daysCount - 1
                            displayedValues = dateLabels
                            wrapSelectorWheel = false
                            descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                textColor = 0xFF1A1A1A.toInt()
                                textSize = 44f
                            }
                        }
                    },
                    update = { picker ->
                        if (picker.value != selectedDayIndex) picker.value = selectedDayIndex
                        picker.setOnValueChangedListener { _, _, newVal ->
                            val nextDate = today.plusDays(newVal.toLong())
                            onDateTimeChange(LocalDateTime.of(nextDate, dateTime.toLocalTime()))
                        }
                    }
                )
                AndroidView(
                    modifier = Modifier
                        .weight(1f)
                        .height(132.dp),
                    factory = { ctx ->
                        NumberPicker(ContextThemeWrapper(ctx, android.R.style.Theme_Material_Light)).apply {
                            minValue = 0
                            maxValue = 23
                            displayedValues = hourLabels
                            wrapSelectorWheel = true
                            descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                textColor = 0xFF1A1A1A.toInt()
                                textSize = 44f
                            }
                        }
                    },
                    update = { picker ->
                        if (picker.value != dateTime.hour) picker.value = dateTime.hour
                        picker.setOnValueChangedListener { _, _, newVal ->
                            onDateTimeChange(dateTime.withHour(newVal))
                        }
                    }
                )
                AndroidView(
                    modifier = Modifier
                        .weight(1f)
                        .height(132.dp),
                    factory = { ctx ->
                        NumberPicker(ContextThemeWrapper(ctx, android.R.style.Theme_Material_Light)).apply {
                            minValue = 0
                            maxValue = 11
                            displayedValues = minuteLabels
                            wrapSelectorWheel = true
                            descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                textColor = 0xFF1A1A1A.toInt()
                                textSize = 44f
                            }
                        }
                    },
                    update = { picker ->
                        if (picker.value != selectedMinuteIndex) picker.value = selectedMinuteIndex
                        picker.setOnValueChangedListener { _, _, newVal ->
                            onDateTimeChange(dateTime.withMinute(newVal * 5))
                        }
                    }
                )
            }
        }
    }

    @Composable
    private fun WorkLogScreen() {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val dayBefore = today.minusDays(2)
        val weekStart = today.with(java.time.DayOfWeek.MONDAY)
        val nowMillis = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
        val weekTimeFmt = DateTimeFormatter.ofPattern("M月d日 HH:mm")
        val mdFmt = DateTimeFormatter.ofPattern("M月d日")
        val fullDateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日")

        // 筛选「今天 / 昨天 / 前天 / 本周 / 指定日期」中已提醒过的记录（按时间正序）
        val dayTriggered = alarmsState
            .filter { alarm ->
                if (alarm.triggerAtMillis > nowMillis) return@filter false
                val d = Instant.ofEpochMilli(alarm.triggerAtMillis).atZone(zone).toLocalDate()
                if (logWeekMode) {
                    !d.isBefore(weekStart) && !d.isAfter(today)
                } else {
                    d == logDateState
                }
            }
            .sortedBy { it.triggerAtMillis }

        val dateTitle = if (logWeekMode) {
            "本周 · ${weekStart.format(mdFmt)} - ${today.format(mdFmt)}"
        } else {
            when (logDateState) {
                today -> "今天 · ${logDateState.format(mdFmt)}"
                yesterday -> "昨天 · ${logDateState.format(mdFmt)}"
                dayBefore -> "前天 · ${logDateState.format(mdFmt)}"
                else -> logDateState.format(fullDateFmt)
            }
        }

        val copyHeader = if (logWeekMode) {
            "本周工作日志（${weekStart.format(mdFmt)} - ${today.format(mdFmt)}）"
        } else {
            "工作日志（${logDateState.format(fullDateFmt)}）"
        }

        fun copyDailyLog() {
            if (dayTriggered.isEmpty()) {
                Toast.makeText(this@MainActivity, "暂无提醒记录可复制", Toast.LENGTH_SHORT).show()
                return
            }
            val lines = buildString {
                appendLine(copyHeader)
                dayTriggered.forEachIndexed { index, item ->
                    appendLine("${index + 1}. ${ShareTextParser.convertWeChatEmojis(item.title)}")
                }
            }.trimEnd()
            val cm = getSystemService(ClipboardManager::class.java)
            cm?.setPrimaryClip(ClipData.newPlainText("闻记工作日志", lines))
            Toast.makeText(this@MainActivity, "已复制工作日志（共 ${dayTriggered.size} 条）", Toast.LENGTH_SHORT).show()
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "工作日志",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // 快捷日期选择：五等分不滚动（今天 / 昨天 / 前天 / 本周 / 更早）
            item {
                val isCustom = !logWeekMode &&
                    logDateState != today &&
                    logDateState != yesterday &&
                    logDateState != dayBefore
                val shortMdFmt = DateTimeFormatter.ofPattern("M/d")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SegmentPill(
                        text = "今天",
                        selected = !logWeekMode && logDateState == today,
                        onClick = {
                            logWeekMode = false
                            logDateState = today
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentPill(
                        text = "昨天",
                        selected = !logWeekMode && logDateState == yesterday,
                        onClick = {
                            logWeekMode = false
                            logDateState = yesterday
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentPill(
                        text = "前天",
                        selected = !logWeekMode && logDateState == dayBefore,
                        onClick = {
                            logWeekMode = false
                            logDateState = dayBefore
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentPill(
                        text = "本周",
                        selected = logWeekMode,
                        onClick = { logWeekMode = true },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentPill(
                        text = if (isCustom) logDateState.format(shortMdFmt) else "更早",
                        selected = isCustom,
                        onClick = {
                            val dialog = DatePickerDialog(
                                this@MainActivity,
                                { _, y, m, d ->
                                    logWeekMode = false
                                    logDateState = LocalDate.of(y, m + 1, d)
                                },
                                logDateState.year,
                                logDateState.monthValue - 1,
                                logDateState.dayOfMonth
                            )
                            dialog.datePicker.maxDate = System.currentTimeMillis()
                            dialog.show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 一体化汇报内容卡片：左上角日期与条数，右上角「一键复制」（明确复制的就是这张卡片的内容）
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = dateTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "${dayTriggered.size} 项",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (dayTriggered.isNotEmpty()) {
                                TextButton(
                                    onClick = { copyDailyLog() },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "一键复制",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(top = 8.dp)
                        )

                        if (dayTriggered.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "暂无提醒记录",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            dayTriggered.forEachIndexed { index, alarm ->
                                val zdt = Instant.ofEpochMilli(alarm.triggerAtMillis).atZone(zone)
                                val t = if (logWeekMode) zdt.format(weekTimeFmt) else zdt.toLocalTime().format(timeFmt)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "${index + 1}.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = ShareTextParser.convertWeChatEmojis(alarm.title),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Text(
                                            text = t,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                        )
                                    }
                                }
                                if (index < dayTriggered.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SegmentPill(
        text: String,
        selected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        Surface(
            onClick = onClick,
            modifier = modifier.height(36.dp),
            shape = RoundedCornerShape(12.dp),
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outline
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    @Composable
    private fun PermissionGuideScreen(status: PermissionStatus) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "防漏响权限配置",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "按顺序完成以下设置，发给朋友装机也能 1 分钟配好",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "当前机型适配建议",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = VendorSettingsHelper.deviceBrandHint(),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                GuideStepCard(
                    stepTitle = "1. 允许通知权限",
                    description = "用于到点弹出顶部横幅和锁屏提醒，必须开启。",
                    statusText = if (status.notificationsEnabled) "已开启" else "未开启",
                    isDone = status.notificationsEnabled,
                    buttonText = "去设置",
                    onAction = { VendorSettingsHelper.openNotificationSettings(this@MainActivity) }
                )
            }
            item {
                GuideStepCard(
                    stepTitle = "2. 允许精确闹钟权限",
                    description = "确保任意指定日期到点准时触发，不被系统省电合并延迟。",
                    statusText = if (status.exactAlarmEnabled) "已开启" else "未开启",
                    isDone = status.exactAlarmEnabled,
                    buttonText = "去开启",
                    onAction = { VendorSettingsHelper.openExactAlarmSettings(this@MainActivity) }
                )
            }
            item {
                GuideStepCard(
                    stepTitle = "3. 允许锁屏全屏提醒（Android 14+）",
                    description = "锁屏状态下直接亮屏弹出全屏响铃与多档稍后提醒按钮。",
                    statusText = if (status.fullScreenIntentEnabled) "已开启" else "未开启",
                    isDone = status.fullScreenIntentEnabled,
                    buttonText = "去开启",
                    onAction = { VendorSettingsHelper.openFullScreenIntentSettings(this@MainActivity) }
                )
            }
            item {
                GuideStepCard(
                    stepTitle = "4. 关闭电池优化（后台白名单）",
                    description = if (status.batteryOptimizationIgnored) {
                        "已加入白名单。如需核对请手动前往：设置 → 应用 → 应用管理 → 闻记 → 耗电管理 → 选择「完全允许后台行为」。"
                    } else {
                        "防止息屏后被系统冻结，保障超过 24 小时的远期日期闹钟。若点击无反应，请手动在「耗电管理」中选择「完全允许后台行为」。"
                    },
                    statusText = if (status.batteryOptimizationIgnored) "已加入白名单" else "建议开启",
                    isDone = status.batteryOptimizationIgnored,
                    buttonText = if (status.batteryOptimizationIgnored) null else "一键允许",
                    onAction = if (status.batteryOptimizationIgnored) null else {
                        { VendorSettingsHelper.openBatteryOptimizationSettings(this@MainActivity) }
                    }
                )
            }
            item {
                GuideStepCard(
                    stepTitle = "5. 开启「允许自启动」（手动操作）",
                    description = "系统限制第三方直接跳转，请手动前往：\n设置 → 应用 → 自启动 → 找到「闻记」打开开关。\n开启后即使划掉后台，跨天闹钟也能准时唤醒。",
                    statusText = "需手动开启",
                    isDone = false,
                    buttonText = null,
                    onAction = null
                )
            }
        }
    }

    @Composable
    private fun GuideStepCard(
        stepTitle: String,
        description: String,
        statusText: String,
        isDone: Boolean,
        buttonText: String?,
        onAction: (() -> Unit)?
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stepTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDone) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (isDone) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (buttonText != null && onAction != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (isDone) {
                            TextButton(onClick = onAction) { Text("查看设置") }
                        } else {
                            Button(
                                onClick = onAction,
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)
                            ) {
                                Text(buttonText)
                            }
                        }
                    }
                }
            }
        }
    }
}
