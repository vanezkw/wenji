package com.example.datealarm

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.datealarm.alarm.AlarmAudioService
import com.example.datealarm.alarm.AlarmScheduler
import com.example.datealarm.data.AlarmStore
import com.example.datealarm.model.DateAlarm
import com.example.datealarm.parser.ShareTextParser
import com.example.datealarm.ui.components.WenjiDateOnlyWheelPicker
import com.example.datealarm.ui.components.WenjiDatePickerDialog
import com.example.datealarm.ui.components.WenjiDateTimeWheelPicker
import com.example.datealarm.ui.components.WenjiIcons
import com.example.datealarm.ui.components.WenjiPageTitleBar
import com.example.datealarm.ui.components.WenjiSegmentedControl
import com.example.datealarm.ui.theme.BorderDefault
import com.example.datealarm.ui.theme.BrandPrimary
import com.example.datealarm.ui.theme.BrandPrimaryBorder
import com.example.datealarm.ui.theme.BrandPrimaryDark
import com.example.datealarm.ui.theme.BrandPrimaryTint
import com.example.datealarm.ui.theme.GooglePlayTheme
import com.example.datealarm.ui.theme.StatusDanger
import com.example.datealarm.ui.theme.StatusDangerBg
import com.example.datealarm.ui.theme.StatusSuccess
import com.example.datealarm.ui.theme.StatusSuccessBg
import com.example.datealarm.ui.theme.StatusWarning
import com.example.datealarm.ui.theme.StatusWarningBg
import com.example.datealarm.ui.theme.SurfaceBg
import com.example.datealarm.ui.theme.SurfaceCard
import com.example.datealarm.ui.theme.SurfaceVariant
import com.example.datealarm.ui.theme.TextOnPrimary
import com.example.datealarm.ui.theme.TextPrimary
import com.example.datealarm.ui.theme.TextSecondary
import com.example.datealarm.ui.theme.TextTertiary
import com.example.datealarm.ui.theme.WenjiRadius
import com.example.datealarm.ui.theme.WenjiTextStyles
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
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    companion object {
        private const val MAX_TITLE_LENGTH = 100
    }

    private lateinit var store: AlarmStore
    private var selectedTab by mutableIntStateOf(0) // 0=闻记, 1=日志, 2=防漏响
    private var filterIndex by mutableIntStateOf(0) // 0=待提醒, 1=已提醒, 2=回收站
    private var logDateState by mutableStateOf(LocalDate.now())
    private var logWeekMode by mutableStateOf(false)
    private var showAddSheet by mutableStateOf(false)
    private var addRecordOnlyMode by mutableStateOf(false)
    private var pendingClipboardImport by mutableStateOf(false)
    private var showLogDatePicker by mutableStateOf(false)
    private var detailAlarm by mutableStateOf<DateAlarm?>(null)
    private var pendingDeleteAlarm by mutableStateOf<DateAlarm?>(null)
    private var showEmptyTrashDialog by mutableStateOf(false)
    private var lastBackPressMillis = 0L

    private var titleState by mutableStateOf("")
    private var dateTimeState by mutableStateOf(LocalDateTime.now().plusMinutes(5).withSecond(0).withNano(0))
    private var sourceState by mutableStateOf("手动创建")
    private var detectedTimeHintState by mutableStateOf<String?>(null)
    private var userManuallyPickedTime by mutableStateOf(false)
    private var errorHintState by mutableStateOf<String?>(null)
    private var alarmsState by mutableStateOf<List<DateAlarm>>(emptyList())
    private var trashState by mutableStateOf<List<DateAlarm>>(emptyList())
    private var autoStartConfirmedState by mutableStateOf(false)
    private var permissionStatus by mutableStateOf(
        PermissionStatus(
            notificationsEnabled = true,
            exactAlarmEnabled = true,
            fullScreenIntentEnabled = true,
            batteryOptimizationIgnored = false
        )
    )

    private val alarmsChangedListener: () -> Unit = {
        runOnUiThread { refreshAlarms() }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissionStatus = VendorSettingsHelper.checkStatus(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        autoStartConfirmedState = store.isAutoStartConfirmed()
        AlarmAudioService.onAlarmsChanged = alarmsChangedListener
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

    override fun onDestroy() {
        if (AlarmAudioService.onAlarmsChanged === alarmsChangedListener) {
            AlarmAudioService.onAlarmsChanged = null
        }
        super.onDestroy()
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

        addRecordOnlyMode = false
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

    private fun cleanWeChatChatTranscript(raw: String): String {
        val dividerRegex = Regex("^[—\\-=*_]{3,}.*$")
        val senderLineRegex = Regex("^[·•・●▪.]\\s*\\S.*$")
        val timestampLineRegex = Regex(
            "^(\\d{4}[-/.年]\\d{1,2}[-/.月]\\d{1,2}日?(\\s+\\d{1,2}:\\d{2}(:\\d{2})?)?|\\d{1,2}[-/.月]\\d{1,2}日?\\s+\\d{1,2}:\\d{2}(:\\d{2})?)$"
        )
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
        val now = LocalDateTime.now()
        userManuallyPickedTime = false
        if (addRecordOnlyMode) {
            if (parsed.hasDetectedTime && !parsed.dateTime.isAfter(now)) {
                dateTimeState = parsed.dateTime
                detectedTimeHintState = parsed.detectedSummary
            } else {
                detectedTimeHintState = null
            }
        } else {
            if (parsed.hasDetectedTime && parsed.dateTime.isAfter(now)) {
                dateTimeState = roundUpTo5Min(parsed.dateTime)
                detectedTimeHintState = parsed.detectedSummary
            } else {
                dateTimeState = roundUpTo5Min(now.plusMinutes(10))
                detectedTimeHintState = null
            }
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
        val hint = detectedTimeHintState?.let { "已识别：$it" } ?: "已粘贴剪贴板内容"
        Toast.makeText(this, hint, Toast.LENGTH_SHORT).show()
    }

    private fun roundUpTo5Min(dt: LocalDateTime): LocalDateTime {
        val rem = dt.minute % 5
        val adjusted = if (rem == 0) dt else dt.plusMinutes((5 - rem).toLong())
        return adjusted.withSecond(0).withNano(0)
    }

    private fun resetAddForm(recordOnly: Boolean = false, defaultDate: LocalDate? = null) {
        addRecordOnlyMode = recordOnly
        titleState = ""
        detectedTimeHintState = null
        userManuallyPickedTime = false
        dateTimeState = if (recordOnly) {
            val now = LocalDateTime.now().withSecond(0).withNano(0)
            if (defaultDate != null && defaultDate != LocalDate.now()) {
                LocalDateTime.of(defaultDate, now.toLocalTime())
            } else {
                now
            }
        } else {
            roundUpTo5Min(LocalDateTime.now().plusMinutes(10))
        }
        sourceState = if (recordOnly) "事件记录" else "手动创建"
        errorHintState = null
    }

    // =========================================================================
    // 闻记 2.1 全量 UI
    // =========================================================================

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun AppRoot() {
        val missingCount = permissionStatus.missingCount

        BackHandler(
            enabled = !showAddSheet && !showLogDatePicker && detailAlarm == null &&
                pendingDeleteAlarm == null && !showEmptyTrashDialog
        ) {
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
            containerColor = SurfaceBg,
            bottomBar = {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = BorderDefault)
                    NavigationBar(
                        containerColor = SurfaceCard,
                        tonalElevation = 0.dp
                    ) {
                        val navColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BrandPrimary,
                            selectedTextColor = BrandPrimary,
                            indicatorColor = BrandPrimaryTint,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        )
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            colors = navColors,
                            icon = { Icon(WenjiIcons.Bell, contentDescription = null, modifier = Modifier.size(22.dp)) },
                            label = { Text("闻记", style = WenjiTextStyles.LabelBadge) }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            colors = navColors,
                            icon = { Icon(WenjiIcons.Calendar, contentDescription = null, modifier = Modifier.size(22.dp)) },
                            label = { Text("日志", style = WenjiTextStyles.LabelBadge) }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            colors = navColors,
                            icon = { Icon(WenjiIcons.ShieldCheck, contentDescription = null, modifier = Modifier.size(22.dp)) },
                            label = {
                                Text(
                                    text = if (missingCount > 0) "防漏响($missingCount)" else "防漏响",
                                    style = WenjiTextStyles.LabelBadge
                                )
                            }
                        )
                    }
                }
            },
            floatingActionButton = {
                when (selectedTab) {
                    0 -> Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 次级浅橙 FAB：记事件
                        Surface(
                            onClick = {
                                resetAddForm(recordOnly = true)
                                showAddSheet = true
                            },
                            shape = RoundedCornerShape(WenjiRadius.Lg),
                            color = BrandPrimaryTint,
                            border = BorderStroke(1.dp, BrandPrimaryBorder),
                            shadowElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = WenjiIcons.Calendar,
                                    contentDescription = null,
                                    tint = BrandPrimaryDark,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("记事件", style = WenjiTextStyles.BodyBold, color = BrandPrimaryDark)
                            }
                        }

                        // 主品牌橙 FAB：新建提醒
                        val primaryFabShape = RoundedCornerShape(WenjiRadius.Lg)
                        Surface(
                            onClick = {
                                resetAddForm(recordOnly = false)
                                showAddSheet = true
                            },
                            modifier = Modifier.shadow(
                                elevation = 8.dp,
                                shape = primaryFabShape,
                                ambientColor = BrandPrimary.copy(alpha = 0.35f),
                                spotColor = BrandPrimary.copy(alpha = 0.35f)
                            ),
                            shape = primaryFabShape,
                            color = BrandPrimary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = WenjiIcons.Plus,
                                    contentDescription = null,
                                    tint = TextOnPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("新建提醒", style = WenjiTextStyles.BodyBold, color = TextOnPrimary)
                            }
                        }
                    }

                    1 -> {
                        val fabShape = RoundedCornerShape(WenjiRadius.Lg)
                        Surface(
                            onClick = {
                                resetAddForm(
                                    recordOnly = true,
                                    defaultDate = if (logWeekMode) LocalDate.now() else logDateState
                                )
                                showAddSheet = true
                            },
                            modifier = Modifier.shadow(
                                elevation = 8.dp,
                                shape = fabShape,
                                ambientColor = BrandPrimary.copy(alpha = 0.35f),
                                spotColor = BrandPrimary.copy(alpha = 0.35f)
                            ),
                            shape = fabShape,
                            color = BrandPrimary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = WenjiIcons.Plus,
                                    contentDescription = null,
                                    tint = TextOnPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("记事件", style = WenjiTextStyles.BodyBold, color = TextOnPrimary)
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // App 内正在响铃横幅（01D）
                AlarmAudioService.activeRingingState?.let { ringing ->
                    val canSnooze = ringing.snoozeCount < AlarmScheduler.MAX_SNOOZE_COUNT
                    val bannerShape = RoundedCornerShape(WenjiRadius.Lg)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = bannerShape,
                                ambientColor = BrandPrimary.copy(alpha = 0.35f),
                                spotColor = BrandPrimary.copy(alpha = 0.35f)
                            ),
                        shape = bannerShape,
                        color = BrandPrimary
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = WenjiIcons.Bell,
                                    contentDescription = null,
                                    tint = TextOnPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "正在响铃：${ringing.title}",
                                    style = WenjiTextStyles.BodyBold,
                                    color = TextOnPrimary,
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
                                        shape = RoundedCornerShape(WenjiRadius.Sm),
                                        color = TextOnPrimary.copy(alpha = 0.22f)
                                    ) {
                                        Text(
                                            text = "延迟5分钟 (${ringing.snoozeCount}/${AlarmScheduler.MAX_SNOOZE_COUNT})",
                                            style = WenjiTextStyles.CaptionBold,
                                            color = TextOnPrimary,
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
                                    shape = RoundedCornerShape(WenjiRadius.Sm),
                                    color = SurfaceCard
                                ) {
                                    Text(
                                        text = "关闭闹钟",
                                        style = WenjiTextStyles.CaptionBold,
                                        color = BrandPrimary,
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

        // 新建提醒 / 记事件 底部抽屉（02A / 02B）
        if (showAddSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = {
                    showAddSheet = false
                    resetAddForm()
                },
                modifier = Modifier.statusBarsPadding(),
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = WenjiRadius.Xxl, topEnd = WenjiRadius.Xxl),
                containerColor = SurfaceCard,
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(WenjiRadius.Pill))
                                .background(BorderDefault)
                        )
                    }
                }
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

        // 历史日期定制日历弹窗（02C）
        if (showLogDatePicker) {
            WenjiDatePickerDialog(
                initialDate = logDateState,
                onDismiss = { showLogDatePicker = false },
                onConfirm = { chosen ->
                    logWeekMode = false
                    logDateState = chosen
                    showLogDatePicker = false
                }
            )
        }

        // 提醒详情与内容修改弹窗（06A / 06B）
        detailAlarm?.let { alarm ->
            AlarmDetailAndEditDialog(
                alarm = alarm,
                onDismiss = { detailAlarm = null },
                onSaveEdit = { updated ->
                    store.upsert(updated)
                    if (!updated.isRecordOnly && updated.enabled && updated.triggerAtMillis > System.currentTimeMillis()) {
                        AlarmScheduler.schedule(this@MainActivity, updated)
                    }
                    refreshAlarms()
                    detailAlarm = null
                    Toast.makeText(
                        this@MainActivity,
                        if (updated.isRecordOnly) "已更新事件内容" else "已更新提醒内容",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onRestore = {
                    restoreAlarm(alarm)
                    detailAlarm = null
                },
                onRequestDelete = {
                    detailAlarm = null
                    pendingDeleteAlarm = alarm
                }
            )
        }

        // 删除二次确认弹窗（06B）
        pendingDeleteAlarm?.let { alarm ->
            val isTrashItem = alarm.deletedAtMillis != null
            WenjiConfirmDialog(
                title = if (isTrashItem) "彻底删除这条提醒？" else "移入回收站？",
                message = if (isTrashItem) {
                    "彻底删除后将无法恢复：「${alarm.title.take(30)}」"
                } else {
                    "「${alarm.title.take(30)}」将停止提醒并移入回收站，7 天内可随时恢复，到期自动清理。"
                },
                confirmText = if (isTrashItem) "彻底删除" else "移入回收站",
                isDanger = isTrashItem,
                onDismiss = { pendingDeleteAlarm = null },
                onConfirm = {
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
                }
            )
        }

        // 清空回收站二次确认弹窗
        if (showEmptyTrashDialog) {
            WenjiConfirmDialog(
                title = "清空回收站？",
                message = "将彻底删除回收站里的全部 ${trashState.size} 条记录，删除后无法恢复。",
                confirmText = "全部清空",
                isDanger = true,
                onDismiss = { showEmptyTrashDialog = false },
                onConfirm = {
                    store.emptyTrash()
                    refreshAlarms()
                    showEmptyTrashDialog = false
                    Toast.makeText(this@MainActivity, "回收站已清空", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    private fun restoreAlarm(alarm: DateAlarm) {
        val restored = store.restoreFromTrash(alarm.id)
        if (restored != null && !restored.isRecordOnly && restored.triggerAtMillis > System.currentTimeMillis()) {
            AlarmScheduler.schedule(this, restored)
            Toast.makeText(this, "已恢复并重新开启闹钟", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "已恢复到已提醒列表", Toast.LENGTH_SHORT).show()
        }
        refreshAlarms()
    }

    private fun dismissSnoozeEarly(alarm: DateAlarm) {
        AlarmScheduler.cancel(this, alarm.id)
        store.dismissSnoozeEarly(alarm.id)
        refreshAlarms()
        Toast.makeText(this, "已提前关闭本次提醒", Toast.LENGTH_SHORT).show()
    }

    // =========================================================================
    // 模块 01 · 闻记主页（待提醒 / 已提醒 / 回收站 / 空态）
    // =========================================================================

    @Composable
    private fun HomeAlarmsScreen(missingCount: Int) {
        var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
        val hasUpcoming = alarmsState.any { !it.isRecordOnly && it.enabled && it.triggerAtMillis > nowMillis }
        LaunchedEffect(hasUpcoming, alarmsState) {
            nowMillis = System.currentTimeMillis()
            if (hasUpcoming) {
                while (true) {
                    delay(1000L)
                    nowMillis = System.currentTimeMillis()
                }
            }
        }

        val upcomingAlarms = alarmsState.filter { !it.isRecordOnly && it.enabled && it.triggerAtMillis > nowMillis }
        val remindedAlarms = alarmsState.filter { it.isRecordOnly || !it.enabled || it.triggerAtMillis <= nowMillis }
        val displayed = when (filterIndex) {
            0 -> upcomingAlarms
            1 -> remindedAlarms
            else -> trashState
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                WenjiPageTitleBar(
                    title = "闻记",
                    trailing = if (filterIndex == 2 && trashState.isNotEmpty()) {
                        {
                            Surface(
                                onClick = { showEmptyTrashDialog = true },
                                shape = RoundedCornerShape(WenjiRadius.Sm),
                                color = StatusDangerBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = WenjiIcons.Trash,
                                        contentDescription = "清空回收站",
                                        tint = StatusDanger,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text("清空", style = WenjiTextStyles.CaptionBold, color = StatusDanger)
                                }
                            }
                        }
                    } else null
                )
            }

            item {
                WenjiSegmentedControl(
                    options = listOf(
                        "待提醒 (${upcomingAlarms.size})",
                        "已提醒 (${remindedAlarms.size})",
                        "回收站 (${trashState.size})"
                    ),
                    selectedIndex = filterIndex,
                    onSelect = { filterIndex = it }
                )
            }

            if (missingCount > 0 && filterIndex == 0) {
                item {
                    Surface(
                        onClick = { selectedTab = 2 },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WenjiRadius.Lg),
                        color = BrandPrimaryTint,
                        border = BorderStroke(1.dp, BrandPrimaryBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = WenjiIcons.ShieldAlert,
                                contentDescription = null,
                                tint = BrandPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "还有 $missingCount 项防漏响权限未完成",
                                    style = WenjiTextStyles.CaptionBold,
                                    color = BrandPrimaryDark
                                )
                                Text(
                                    text = "一键配置，确保息屏与跨天提醒准时响铃",
                                    style = WenjiTextStyles.LabelBadge,
                                    color = TextSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(WenjiRadius.Pill),
                                color = SurfaceCard
                            ) {
                                Text(
                                    text = "去配置",
                                    style = WenjiTextStyles.CaptionBold,
                                    color = BrandPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (filterIndex == 2) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WenjiRadius.Md),
                        color = SurfaceVariant
                    ) {
                        Text(
                            text = "删除的提醒会在此保留 7 天，到期自动清理，支持随时恢复",
                            style = WenjiTextStyles.CaptionRegular,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            if (displayed.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WenjiRadius.Lg),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, BorderDefault)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 44.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(BrandPrimaryTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = WenjiIcons.Bell,
                                    contentDescription = null,
                                    tint = BrandPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = when (filterIndex) {
                                    1 -> "暂无已提醒记录"
                                    2 -> "回收站为空"
                                    else -> "暂无待提醒闹钟"
                                },
                                style = WenjiTextStyles.CardTitle,
                                color = TextPrimary
                            )
                            Text(
                                text = when (filterIndex) {
                                    2 -> "删除的提醒会在这里保留 7 天，随时可以恢复"
                                    else -> "点击右下角「新建提醒」或「记事件」快速添加"
                                },
                                style = WenjiTextStyles.CaptionRegular,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else if (filterIndex == 1) {
                val today = LocalDate.now()
                val zone = ZoneId.systemDefault()
                val todayReminded = remindedAlarms
                    .filter { Instant.ofEpochMilli(it.triggerAtMillis).atZone(zone).toLocalDate() == today }
                    .sortedByDescending { it.triggerAtMillis }
                val earlierReminded = remindedAlarms
                    .filter { Instant.ofEpochMilli(it.triggerAtMillis).atZone(zone).toLocalDate() != today }
                    .sortedByDescending { it.triggerAtMillis }

                if (todayReminded.isNotEmpty()) {
                    item {
                        Text(
                            text = "今天已提醒 (${todayReminded.size}) · 长按可标已阅变灰",
                            style = WenjiTextStyles.CaptionBold,
                            color = BrandPrimary
                        )
                    }
                    items(todayReminded, key = { it.id }) { alarm ->
                        PlayStyleAlarmCard(
                            alarm = alarm,
                            isExpired = true,
                            isTrash = false,
                            nowMillis = nowMillis,
                            highlightTodayExpired = !alarm.acknowledged && !alarm.isRecordOnly,
                            allowLongPressAck = !alarm.isRecordOnly
                        )
                    }
                }

                if (earlierReminded.isNotEmpty()) {
                    item {
                        Text(
                            text = "更早以前 (${earlierReminded.size})",
                            style = WenjiTextStyles.CaptionMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(top = if (todayReminded.isNotEmpty()) 6.dp else 0.dp)
                        )
                    }
                    items(earlierReminded, key = { it.id }) { alarm ->
                        PlayStyleAlarmCard(
                            alarm = alarm,
                            isExpired = true,
                            isTrash = false,
                            nowMillis = nowMillis,
                            highlightTodayExpired = false
                        )
                    }
                }
            } else {
                items(displayed, key = { it.id }) { alarm ->
                    PlayStyleAlarmCard(
                        alarm = alarm,
                        isExpired = alarm.isRecordOnly || !alarm.enabled || alarm.triggerAtMillis <= nowMillis,
                        isTrash = filterIndex == 2,
                        nowMillis = nowMillis,
                        highlightTodayExpired = false,
                        onEarlyDismiss = if (filterIndex == 0 && alarm.snoozeCount > 0) {
                            { dismissSnoozeEarly(alarm) }
                        } else {
                            null
                        }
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
        nowMillis: Long = System.currentTimeMillis(),
        highlightTodayExpired: Boolean = false,
        allowLongPressAck: Boolean = false,
        onEarlyDismiss: (() -> Unit)? = null
    ) {
        val haptic = LocalHapticFeedback.current
        val dt = Instant.ofEpochMilli(alarm.triggerAtMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDateTime()
        val today = LocalDate.now()
        val datePrefix = when (dt.toLocalDate()) {
            today -> "今天"
            today.minusDays(1) -> "昨天"
            today.minusDays(2) -> "前天"
            today.plusDays(1) -> "明天"
            today.plusDays(2) -> "后天"
            else -> if (dt.year == today.year) {
                dt.format(DateTimeFormatter.ofPattern("M月d日"))
            } else {
                dt.format(DateTimeFormatter.ofPattern("yyyy年M月d日"))
            }
        }
        val dateTimeText = if (alarm.isRecordOnly) {
            datePrefix
        } else {
            "$datePrefix ${dt.format(DateTimeFormatter.ofPattern("HH:mm"))}"
        }
        val isSnoozedUpcoming = !isExpired && !isTrash && !alarm.isRecordOnly && alarm.snoozeCount > 0
        val isHighlighted = highlightTodayExpired || isSnoozedUpcoming
        val isMuted = (isExpired || isTrash) && !highlightTodayExpired

        val cardShape = RoundedCornerShape(WenjiRadius.Lg)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 2.dp,
                    shape = cardShape,
                    ambientColor = Color(0x0D171A24),
                    spotColor = Color(0x0D171A24)
                )
                .clip(cardShape)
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
            shape = cardShape,
            color = if (isHighlighted) BrandPrimaryTint else SurfaceCard,
            border = BorderStroke(1.dp, if (isHighlighted) BrandPrimaryBorder else BorderDefault)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 顶部元信息行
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
                        if (highlightTodayExpired) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(BrandPrimary)
                            )
                        }
                        Text(
                            text = dateTimeText,
                            style = WenjiTextStyles.CardTitle,
                            color = if (isMuted) TextSecondary else BrandPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(WenjiRadius.Xs),
                            color = if (isHighlighted) SurfaceCard else SurfaceBg
                        ) {
                            Text(
                                text = alarm.source,
                                style = WenjiTextStyles.LabelBadge,
                                color = if (isHighlighted) BrandPrimaryDark else TextSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isTrash) {
                            Surface(
                                onClick = { restoreAlarm(alarm) },
                                shape = RoundedCornerShape(WenjiRadius.Sm),
                                color = BrandPrimaryTint
                            ) {
                                Box(
                                    modifier = Modifier.size(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = WenjiIcons.Refresh,
                                        contentDescription = "恢复",
                                        tint = BrandPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = { pendingDeleteAlarm = alarm },
                            shape = RoundedCornerShape(WenjiRadius.Sm),
                            color = if (isHighlighted) SurfaceCard else SurfaceBg
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = WenjiIcons.Trash,
                                    contentDescription = if (isTrash) "彻底删除" else "删除",
                                    tint = if (isTrash) StatusDanger else TextTertiary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                // 主体文字
                Text(
                    text = ShareTextParser.convertWeChatEmojis(alarm.title),
                    style = WenjiTextStyles.BodyMedium,
                    color = if (isMuted) TextSecondary else TextPrimary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                // 稍后提醒倒计时与「提前关闭」
                if (isSnoozedUpcoming) {
                    val remainSec = ((alarm.triggerAtMillis - nowMillis) / 1000L).coerceAtLeast(0L)
                    val hours = remainSec / 3600
                    val mins = (remainSec % 3600) / 60
                    val secs = remainSec % 60
                    val countdownText = if (hours > 0) {
                        String.format("%d:%02d:%02d", hours, mins, secs)
                    } else {
                        String.format("%02d:%02d", mins, secs)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(WenjiRadius.Sm),
                            color = SurfaceCard
                        ) {
                            Text(
                                text = "稍后提醒 (${alarm.snoozeCount}/${AlarmScheduler.MAX_SNOOZE_COUNT}) · $countdownText 后响铃",
                                style = WenjiTextStyles.CaptionBold,
                                color = BrandPrimaryDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        if (onEarlyDismiss != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = onEarlyDismiss,
                                shape = RoundedCornerShape(WenjiRadius.Sm),
                                color = BrandPrimary
                            ) {
                                Text(
                                    text = "提前关闭",
                                    style = WenjiTextStyles.CaptionBold,
                                    color = TextOnPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // 模块 02 · 新建提醒 / 记事件 底部抽屉（02A / 02B）
    // =========================================================================

    @Composable
    private fun AddAlarmSheetContent(onDismiss: () -> Unit) {
        val interactionSource = remember { MutableInteractionSource() }
        val isFocused by interactionSource.collectIsFocusedAsState()
        val hasError = errorHintState != null

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 顶部标题栏 + 右侧智能粘贴识别胶囊
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (addRecordOnlyMode) "记事件" else "新建提醒",
                        style = WenjiTextStyles.ModalTitle,
                        color = TextPrimary
                    )
                    if (addRecordOnlyMode) {
                        Surface(
                            shape = RoundedCornerShape(WenjiRadius.Xs),
                            color = SurfaceVariant
                        ) {
                            Text(
                                text = "归档至工作日志",
                                style = WenjiTextStyles.LabelBadge,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Surface(
                    onClick = { importFromClipboard() },
                    shape = RoundedCornerShape(WenjiRadius.Pill),
                    color = BrandPrimaryTint
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = WenjiIcons.Clipboard,
                            contentDescription = null,
                            tint = BrandPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (addRecordOnlyMode) "粘贴" else "智能粘贴识别",
                            style = WenjiTextStyles.CaptionBold,
                            color = BrandPrimary
                        )
                    }
                }
            }

            // 浅灰底多行输入框（默认 / 聚焦橙框 / 校验红框）+ 实时智能识别联动
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val borderColor = when {
                    hasError -> StatusDanger
                    isFocused -> BrandPrimary
                    else -> BorderDefault
                }
                val borderWidth = if (hasError || isFocused) 1.5.dp else 1.dp
                val labelColor = when {
                    hasError -> StatusDanger
                    isFocused -> BrandPrimary
                    else -> TextSecondary
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(WenjiRadius.Md))
                        .background(SurfaceBg)
                        .border(borderWidth, borderColor, RoundedCornerShape(WenjiRadius.Md))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (addRecordOnlyMode) "事件内容" else "提醒内容",
                            style = WenjiTextStyles.LabelBadge,
                            color = labelColor
                        )
                        BasicTextField(
                            value = titleState,
                            onValueChange = { raw ->
                                val clipped = raw.take(MAX_TITLE_LENGTH)
                                titleState = clipped
                                errorHintState = null
                                // 手动输入实时智能识别（仅新建提醒模式且用户未手动改滚轮）
                                if (!addRecordOnlyMode && !userManuallyPickedTime) {
                                    val parsed = ShareTextParser.parse(clipped)
                                    val now = LocalDateTime.now()
                                    if (parsed.hasDetectedTime && parsed.dateTime.isAfter(now)) {
                                        dateTimeState = roundUpTo5Min(parsed.dateTime)
                                        detectedTimeHintState = parsed.detectedSummary
                                    } else {
                                        detectedTimeHintState = null
                                    }
                                }
                            },
                            interactionSource = interactionSource,
                            textStyle = WenjiTextStyles.BodyMedium.copy(color = TextPrimary),
                            cursorBrush = SolidColor(BrandPrimary),
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (titleState.isEmpty()) {
                                    Text(
                                        text = if (addRecordOnlyMode) {
                                            "例如：临时协助排查线上问题并完成修复"
                                        } else {
                                            "例如：明天下午3点产品设计评审会议"
                                        },
                                        style = WenjiTextStyles.BodyRegular,
                                        color = TextTertiary
                                    )
                                }
                                inner()
                            }
                        )
                    }
                }

                // 字数统计 + 智能识别状态回显 + 清空
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val statusLine = when {
                        errorHintState != null -> errorHintState!!
                        detectedTimeHintState != null -> "${titleState.length} / $MAX_TITLE_LENGTH 字 · 已识别：$detectedTimeHintState"
                        else -> "${titleState.length} / $MAX_TITLE_LENGTH 字"
                    }
                    Text(
                        text = statusLine,
                        style = WenjiTextStyles.CaptionRegular,
                        color = when {
                            errorHintState != null -> StatusDanger
                            detectedTimeHintState != null -> BrandPrimaryDark
                            else -> TextTertiary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (titleState.isNotEmpty()) {
                        Text(
                            text = "清空",
                            style = WenjiTextStyles.CaptionBold,
                            color = TextSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(WenjiRadius.Xs))
                                .clickable {
                                    titleState = ""
                                    detectedTimeHintState = null
                                    userManuallyPickedTime = false
                                    sourceState = if (addRecordOnlyMode) "事件记录" else "手动创建"
                                    errorHintState = null
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // 快捷时间/日期选项
            if (addRecordOnlyMode) {
                val today = LocalDate.now()
                val presets = listOf(today, today.minusDays(1), today.minusDays(2))
                val selIdx = presets.indexOf(dateTimeState.toLocalDate())
                WenjiSegmentedControl(
                    options = listOf("今天", "昨天", "前天"),
                    selectedIndex = selIdx,
                    onSelect = { idx ->
                        dateTimeState = LocalDateTime.of(presets[idx], dateTimeState.toLocalTime())
                        errorHintState = null
                    }
                )
            } else {
                val quickPresets = listOf(
                    10L to "10分钟后",
                    30L to "半小时后",
                    60L to "1小时后",
                    120L to "2小时后"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPresets.forEach { (mins, label) ->
                        Surface(
                            onClick = {
                                userManuallyPickedTime = true
                                detectedTimeHintState = null
                                dateTimeState = roundUpTo5Min(LocalDateTime.now().plusMinutes(mins))
                                errorHintState = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                            shape = RoundedCornerShape(WenjiRadius.Sm),
                            color = SurfaceCard,
                            border = BorderStroke(1.dp, BorderDefault)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = WenjiTextStyles.CaptionMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // 闻记 2.1 Compose 自绘居中吸附滚轮（02A / 02B）
            if (addRecordOnlyMode) {
                WenjiDateOnlyWheelPicker(
                    selectedDate = dateTimeState.toLocalDate(),
                    onDateChange = { updatedDate ->
                        dateTimeState = LocalDateTime.of(updatedDate, dateTimeState.toLocalTime())
                        errorHintState = null
                    }
                )
            } else {
                WenjiDateTimeWheelPicker(
                    dateTime = dateTimeState,
                    onDateTimeChange = { updated ->
                        userManuallyPickedTime = true
                        detectedTimeHintState = null
                        dateTimeState = updated
                        errorHintState = null
                    }
                )
            }

            // 全宽胶囊主按钮 CTA（50dp 高度 + 品牌橙投影）
            val ctaShape = RoundedCornerShape(WenjiRadius.Pill)
            Surface(
                onClick = { submitAddForm(onDismiss) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = ctaShape,
                        ambientColor = BrandPrimary.copy(alpha = 0.35f),
                        spotColor = BrandPrimary.copy(alpha = 0.35f)
                    ),
                shape = ctaShape,
                color = BrandPrimary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (addRecordOnlyMode) "保存到日志" else "保存日期强闹钟",
                        style = WenjiTextStyles.CardTitle,
                        color = TextOnPrimary
                    )
                }
            }
        }
    }

    private fun submitAddForm(onDismiss: () -> Unit) {
        val cleanTitle = ShareTextParser.convertWeChatEmojis(titleState.trim())
        if (cleanTitle.isEmpty()) {
            errorHintState = if (addRecordOnlyMode) "请先填写事件内容" else "请先填写提醒内容"
            return
        }

        val now = System.currentTimeMillis()
        if (addRecordOnlyMode) {
            val today = LocalDate.now()
            val selectedDate = dateTimeState.toLocalDate()
            if (selectedDate.isAfter(today)) {
                errorHintState = "事件记录仅支持今天或过去的日期"
                return
            }
            val recordMillis = if (selectedDate == today) {
                now
            } else {
                LocalDateTime.of(selectedDate, LocalDateTime.now().toLocalTime())
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }
            val record = DateAlarm(
                id = (now % Int.MAX_VALUE).toInt(),
                title = cleanTitle,
                triggerAtMillis = recordMillis,
                source = if (sourceState == "手动创建") "事件记录" else sourceState,
                enabled = false,
                acknowledged = true,
                isRecordOnly = true
            )
            store.upsert(record)
            refreshAlarms()
            onDismiss()
            Toast.makeText(this, "已记录事件并汇总到日志", Toast.LENGTH_SHORT).show()
            return
        }

        val triggerMillis = dateTimeState.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (triggerMillis <= now) {
            errorHintState = "所选时间已过期，请重新选择未来的日期和时间"
            return
        }
        if (!AlarmScheduler.canScheduleExact(this)) {
            Toast.makeText(this, "请先授予精确闹钟权限", Toast.LENGTH_LONG).show()
            VendorSettingsHelper.openExactAlarmSettings(this)
            return
        }

        val targetMinute = triggerMillis / 60_000L
        val existingSameTime = store.getAll().find {
            !it.isRecordOnly && it.enabled && it.triggerAtMillis > now && it.triggerAtMillis / 60_000L == targetMinute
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

        if (AlarmScheduler.schedule(this, alarm)) {
            store.upsert(alarm)
            refreshAlarms()
            onDismiss()
            val msg = if (existingSameTime != null) "已合并到同一时间的提醒中" else "已设置闻记闹钟"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        } else {
            errorHintState = "设置闹钟失败，请检查权限"
        }
    }

    // =========================================================================
    // 模块 03 · 工作日志（03A / 03B）
    // =========================================================================

    @Composable
    private fun WorkLogScreen() {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val weekStart = today.with(java.time.DayOfWeek.MONDAY)
        val nowMillis = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
        val weekTimeFmt = DateTimeFormatter.ofPattern("M月d日 HH:mm")
        val mdFmt = DateTimeFormatter.ofPattern("M月d日")
        val shortMdFmt = DateTimeFormatter.ofPattern("M/d")
        val fullDateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日")

        val dayTriggered = alarmsState
            .filter { alarm ->
                if (!alarm.isRecordOnly && alarm.enabled && alarm.triggerAtMillis > nowMillis) return@filter false
                val d = Instant.ofEpochMilli(alarm.triggerAtMillis).atZone(zone).toLocalDate()
                if (logWeekMode) {
                    !d.isBefore(weekStart) && !d.isAfter(today)
                } else {
                    d == logDateState
                }
            }
            .sortedBy { it.triggerAtMillis }

        val dateTitle = if (logWeekMode) {
            "本周 ${weekStart.format(shortMdFmt)}-${today.format(shortMdFmt)}"
        } else {
            when (logDateState) {
                today -> "今天 · ${logDateState.format(mdFmt)}"
                yesterday -> "昨天 · ${logDateState.format(mdFmt)}"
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
                Toast.makeText(this@MainActivity, "暂无记录可复制", Toast.LENGTH_SHORT).show()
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

        val isCustom = !logWeekMode && logDateState != today && logDateState != yesterday
        val activeSegIdx = when {
            logWeekMode -> 2
            logDateState == today -> 0
            logDateState == yesterday -> 1
            else -> 3
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { WenjiPageTitleBar("工作日志") }

            item {
                WenjiSegmentedControl(
                    options = listOf(
                        "今天",
                        "昨天",
                        "本周",
                        if (isCustom) logDateState.format(shortMdFmt) else "更早"
                    ),
                    selectedIndex = activeSegIdx,
                    onSelect = { idx ->
                        when (idx) {
                            0 -> { logWeekMode = false; logDateState = today }
                            1 -> { logWeekMode = false; logDateState = yesterday }
                            2 -> { logWeekMode = true }
                            3 -> { showLogDatePicker = true }
                        }
                    }
                )
            }

            item {
                val cardShape = RoundedCornerShape(WenjiRadius.Lg)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 2.dp,
                            shape = cardShape,
                            ambientColor = Color(0x0D171A24),
                            spotColor = Color(0x0D171A24)
                        ),
                    shape = cardShape,
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, BorderDefault)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = dateTitle,
                                    style = WenjiTextStyles.CardTitle,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = RoundedCornerShape(WenjiRadius.Pill),
                                    color = SurfaceBg
                                ) {
                                    Text(
                                        text = "${dayTriggered.size} 项",
                                        style = WenjiTextStyles.LabelBadge,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (dayTriggered.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    onClick = { copyDailyLog() },
                                    shape = RoundedCornerShape(WenjiRadius.Sm),
                                    color = BrandPrimaryTint
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = WenjiIcons.Copy,
                                            contentDescription = null,
                                            tint = BrandPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "一键复制",
                                            style = WenjiTextStyles.CaptionBold,
                                            color = BrandPrimary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = BorderDefault)

                        if (dayTriggered.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "暂无记录，可点击右下角「记事件」补录",
                                    style = WenjiTextStyles.BodyRegular,
                                    color = TextSecondary
                                )
                            }
                        } else {
                            dayTriggered.forEachIndexed { index, alarm ->
                                val zdt = Instant.ofEpochMilli(alarm.triggerAtMillis).atZone(zone)
                                val timeDisplay = when {
                                    alarm.isRecordOnly && logWeekMode -> zdt.format(mdFmt)
                                    alarm.isRecordOnly -> null
                                    logWeekMode -> zdt.format(weekTimeFmt)
                                    else -> zdt.toLocalTime().format(timeFmt)
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { detailAlarm = alarm }
                                        .padding(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        // 圆形浅橙数字编号徽标
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(BrandPrimaryTint),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${index + 1}",
                                                style = WenjiTextStyles.LabelBadge,
                                                color = BrandPrimary
                                            )
                                        }
                                        Text(
                                            text = ShareTextParser.convertWeChatEmojis(alarm.title),
                                            style = WenjiTextStyles.BodyMedium,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (alarm.isRecordOnly || timeDisplay != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (alarm.isRecordOnly) {
                                                Surface(
                                                    shape = RoundedCornerShape(WenjiRadius.Xs),
                                                    color = SurfaceBg
                                                ) {
                                                    Text(
                                                        text = "事件记录",
                                                        style = WenjiTextStyles.LabelBadge,
                                                        color = TextSecondary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (timeDisplay != null) {
                                                Text(
                                                    text = timeDisplay,
                                                    style = WenjiTextStyles.LabelBadge,
                                                    color = TextTertiary
                                                )
                                            }
                                        }
                                    }
                                }
                                if (index < dayTriggered.lastIndex) {
                                    HorizontalDivider(color = BorderDefault)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // 模块 04 · 防漏响权限配置（体检进度条 + 3 态语义卡片）
    // =========================================================================

    @Composable
    private fun PermissionGuideScreen(status: PermissionStatus) {
        val doneCount = 4 - status.missingCount
        val progress = (doneCount / 4f).coerceIn(0f, 1f)
        val percent = (doneCount * 25).coerceIn(0, 100)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    WenjiPageTitleBar("防漏响权限配置")
                    Text(
                        text = "按顺序完成以下设置，发给朋友装机也能 1 分钟配好",
                        style = WenjiTextStyles.CaptionRegular,
                        color = TextSecondary
                    )
                }
            }

            // 防漏响体检进度卡片
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WenjiRadius.Lg),
                    color = BrandPrimaryTint,
                    border = BorderStroke(1.dp, BrandPrimaryBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "自动体检权限 · 已完成 $doneCount/4 项",
                                style = WenjiTextStyles.BodyBold,
                                color = BrandPrimaryDark
                            )
                            Text(
                                text = "$percent%",
                                style = WenjiTextStyles.BodyBold,
                                color = BrandPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(WenjiRadius.Pill))
                                .background(BrandPrimary.copy(alpha = 0.18f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(WenjiRadius.Pill))
                                    .background(BrandPrimary)
                            )
                        }
                        Text(
                            text = "当前机型适配建议：${VendorSettingsHelper.deviceBrandHint()}",
                            style = WenjiTextStyles.CaptionRegular,
                            color = TextSecondary
                        )
                    }
                }
            }

            item {
                GuideStepCard(
                    stepTitle = "1. 允许通知权限",
                    description = "到点弹出顶部横幅和锁屏提醒，必须开启。",
                    statusText = if (status.notificationsEnabled) "已开启" else "未开启",
                    badgeState = if (status.notificationsEnabled) StepBadgeState.Done else StepBadgeState.Danger,
                    buttonText = "去设置",
                    onAction = { VendorSettingsHelper.openNotificationSettings(this@MainActivity) }
                )
            }
            item {
                GuideStepCard(
                    stepTitle = "2. 允许精确闹钟权限",
                    description = "确保任意指定日期到点准时触发，不被系统省电合并延迟。",
                    statusText = if (status.exactAlarmEnabled) "已开启" else "未开启",
                    badgeState = if (status.exactAlarmEnabled) StepBadgeState.Done else StepBadgeState.Danger,
                    buttonText = "去开启",
                    onAction = { VendorSettingsHelper.openExactAlarmSettings(this@MainActivity) }
                )
            }
            item {
                GuideStepCard(
                    stepTitle = "3. 锁屏全屏提醒（Android 14+）",
                    description = "锁屏状态下直接亮屏弹出全屏响铃与多档稍后提醒按钮。",
                    statusText = if (status.fullScreenIntentEnabled) "已开启" else "未开启",
                    badgeState = if (status.fullScreenIntentEnabled) StepBadgeState.Done else StepBadgeState.Danger,
                    buttonText = "去开启",
                    onAction = { VendorSettingsHelper.openFullScreenIntentSettings(this@MainActivity) }
                )
            }
            item {
                GuideStepCard(
                    stepTitle = "4. 关闭电池优化（后台白名单）",
                    description = if (status.batteryOptimizationIgnored) {
                        "已加入白名单。如需核对请前往：设置 → 应用 → 闻记 → 耗电管理 →「完全允许后台行为」。"
                    } else {
                        "防止息屏后被系统冻结，保障超过 24 小时的远期日期闹钟。"
                    },
                    statusText = if (status.batteryOptimizationIgnored) "已开启" else "建议开启",
                    badgeState = if (status.batteryOptimizationIgnored) StepBadgeState.Done else StepBadgeState.Danger,
                    buttonText = if (status.batteryOptimizationIgnored) null else "一键允许",
                    onAction = if (status.batteryOptimizationIgnored) null else {
                        { VendorSettingsHelper.openBatteryOptimizationSettings(this@MainActivity) }
                    }
                )
            }
            item {
                Text(
                    text = "手动核对项（系统无法自动检测）",
                    style = WenjiTextStyles.CaptionBold,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                )
            }
            item {
                ManualAutoStartCard(
                    confirmed = autoStartConfirmedState,
                    onToggleConfirmed = { next ->
                        autoStartConfirmedState = next
                        store.setAutoStartConfirmed(next)
                        Toast.makeText(
                            this@MainActivity,
                            if (next) "已标记自启动为已开启" else "已取消手动确认",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
            item {
                TechSupportWeChatCard(
                    wechatId = "vanezkw",
                    onCopy = {
                        val cm = getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(ClipData.newPlainText("闻记技术支持微信", "vanezkw"))
                        Toast.makeText(this@MainActivity, "已复制技术支持微信号：vanezkw", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }

    @Composable
    private fun ManualAutoStartCard(
        confirmed: Boolean,
        onToggleConfirmed: (Boolean) -> Unit
    ) {
        val cardShape = RoundedCornerShape(WenjiRadius.Lg)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 2.dp,
                    shape = cardShape,
                    ambientColor = Color(0x0D171A24),
                    spotColor = Color(0x0D171A24)
                ),
            shape = cardShape,
            color = SurfaceCard,
            border = BorderStroke(1.dp, BorderDefault)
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
                        text = "5. 开启「允许自启动」（手动）",
                        style = WenjiTextStyles.BodyBold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(WenjiRadius.Xs),
                        color = if (confirmed) StatusSuccessBg else StatusWarningBg
                    ) {
                        Text(
                            text = if (confirmed) "已确认" else "需手动",
                            style = WenjiTextStyles.LabelBadge,
                            color = if (confirmed) StatusSuccess else StatusWarning,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "系统限制第三方直接跳转，请手动前往：\n设置 → 应用 → 自启动 → 找到「闻记」打开开关。\n开启后即使划掉后台，跨天闹钟也能准时唤醒。",
                    style = WenjiTextStyles.CaptionRegular,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (confirmed) "已确认手动开启自启动" else "开启后可手动勾选确认，不再提示",
                        style = WenjiTextStyles.LabelBadge,
                        color = if (confirmed) StatusSuccess else TextTertiary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = { onToggleConfirmed(!confirmed) },
                        shape = RoundedCornerShape(WenjiRadius.Sm),
                        color = if (confirmed) StatusSuccessBg else SurfaceBg,
                        border = BorderStroke(
                            1.dp,
                            if (confirmed) StatusSuccess.copy(alpha = 0.35f) else BorderDefault
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (confirmed) StatusSuccess else SurfaceCard)
                                    .border(
                                        1.5.dp,
                                        if (confirmed) StatusSuccess else TextTertiary,
                                        RoundedCornerShape(4.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (confirmed) {
                                    Icon(
                                        imageVector = WenjiIcons.Check,
                                        contentDescription = null,
                                        tint = TextOnPrimary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                            Text(
                                text = "我已手动开启",
                                style = WenjiTextStyles.CaptionBold,
                                color = if (confirmed) StatusSuccess else TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun TechSupportWeChatCard(
        wechatId: String,
        onCopy: () -> Unit
    ) {
        val cardShape = RoundedCornerShape(WenjiRadius.Lg)
        Surface(
            onClick = onCopy,
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 2.dp,
                    shape = cardShape,
                    ambientColor = Color(0x0D171A24),
                    spotColor = Color(0x0D171A24)
                ),
            shape = cardShape,
            color = SurfaceCard,
            border = BorderStroke(1.dp, BorderDefault)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(WenjiRadius.Sm))
                        .background(StatusSuccessBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = WenjiIcons.WeChat,
                        contentDescription = null,
                        tint = StatusSuccess,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "技术支持微信：$wechatId",
                        style = WenjiTextStyles.CaptionBold,
                        color = TextPrimary
                    )
                    Text(
                        text = "配置遇阻或反馈建议，欢迎联系",
                        style = WenjiTextStyles.LabelBadge,
                        color = TextSecondary
                    )
                }
                Surface(
                    onClick = onCopy,
                    shape = RoundedCornerShape(WenjiRadius.Sm),
                    color = BrandPrimaryTint
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = WenjiIcons.Copy,
                            contentDescription = null,
                            tint = BrandPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "复制",
                            style = WenjiTextStyles.CaptionBold,
                            color = BrandPrimary
                        )
                    }
                }
            }
        }
    }

    private enum class StepBadgeState { Done, Danger, Warning }

    @Composable
    private fun GuideStepCard(
        stepTitle: String,
        description: String,
        statusText: String,
        badgeState: StepBadgeState,
        buttonText: String?,
        onAction: (() -> Unit)?
    ) {
        val cardShape = RoundedCornerShape(WenjiRadius.Lg)
        val borderColor = if (badgeState == StepBadgeState.Danger) BrandPrimaryBorder else BorderDefault
        val (badgeBg, badgeFg) = when (badgeState) {
            StepBadgeState.Done -> StatusSuccessBg to StatusSuccess
            StepBadgeState.Danger -> StatusDangerBg to StatusDanger
            StepBadgeState.Warning -> StatusWarningBg to StatusWarning
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 2.dp,
                    shape = cardShape,
                    ambientColor = Color(0x0D171A24),
                    spotColor = Color(0x0D171A24)
                ),
            shape = cardShape,
            color = SurfaceCard,
            border = BorderStroke(1.dp, borderColor)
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
                        style = WenjiTextStyles.BodyBold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(WenjiRadius.Xs),
                        color = badgeBg
                    ) {
                        Text(
                            text = statusText,
                            style = WenjiTextStyles.LabelBadge,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = description,
                    style = WenjiTextStyles.CaptionRegular,
                    color = TextSecondary
                )
                if (buttonText != null && onAction != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        when (badgeState) {
                            StepBadgeState.Done -> {
                                Text(
                                    text = "查看设置",
                                    style = WenjiTextStyles.CaptionBold,
                                    color = TextSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(WenjiRadius.Sm))
                                        .clickable { onAction() }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            StepBadgeState.Warning -> {
                                Surface(
                                    onClick = onAction,
                                    shape = RoundedCornerShape(WenjiRadius.Pill),
                                    color = BrandPrimaryTint
                                ) {
                                    Text(
                                        text = buttonText,
                                        style = WenjiTextStyles.CaptionBold,
                                        color = BrandPrimaryDark,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            StepBadgeState.Danger -> {
                                Surface(
                                    onClick = onAction,
                                    shape = RoundedCornerShape(WenjiRadius.Pill),
                                    color = BrandPrimary
                                ) {
                                    Text(
                                        text = buttonText,
                                        style = WenjiTextStyles.CaptionBold,
                                        color = TextOnPrimary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // 弹窗组件（06A 详情 / 06B 修改与删除确认）
    // =========================================================================

    @Composable
    private fun AlarmDetailAndEditDialog(
        alarm: DateAlarm,
        onDismiss: () -> Unit,
        onSaveEdit: (DateAlarm) -> Unit,
        onRestore: () -> Unit,
        onRequestDelete: () -> Unit
    ) {
        val dt = Instant.ofEpochMilli(alarm.triggerAtMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDateTime()
        val formatted = if (alarm.isRecordOnly) {
            dt.format(DateTimeFormatter.ofPattern("yyyy年M月d日"))
        } else {
            dt.format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm"))
        }
        val inTrash = alarm.deletedAtMillis != null
        val isUpcoming = !inTrash && !alarm.isRecordOnly && alarm.enabled && alarm.triggerAtMillis > System.currentTimeMillis()
        val canEdit = !inTrash && (isUpcoming || alarm.isRecordOnly)

        var isEditing by remember(alarm.id) { mutableStateOf(false) }
        var editText by remember(alarm.id) { mutableStateOf(alarm.title) }
        var editError by remember(alarm.id) { mutableStateOf<String?>(null) }

        Dialog(onDismissRequest = onDismiss) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WenjiRadius.Xl),
                color = SurfaceCard,
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = when {
                                isEditing -> if (alarm.isRecordOnly) "修改事件内容" else "修改提醒内容"
                                inTrash -> "回收站记录详情"
                                alarm.isRecordOnly -> "事件记录详情"
                                else -> "提醒详情"
                            },
                            style = WenjiTextStyles.ModalTitle,
                            color = TextPrimary
                        )
                        Text(
                            text = if (isEditing) {
                                if (alarm.isRecordOnly) "$formatted（日期不可修改）" else "$formatted（时间不可修改）"
                            } else {
                                "$formatted · 来源：${alarm.source}"
                            },
                            style = WenjiTextStyles.CaptionBold,
                            color = BrandPrimary
                        )
                    }

                    if (isEditing) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(WenjiRadius.Md))
                                    .background(SurfaceBg)
                                    .border(
                                        1.5.dp,
                                        if (editError != null) StatusDanger else BrandPrimary,
                                        RoundedCornerShape(WenjiRadius.Md)
                                    )
                                    .padding(12.dp)
                            ) {
                                BasicTextField(
                                    value = editText,
                                    onValueChange = {
                                        editText = it.take(MAX_TITLE_LENGTH)
                                        editError = null
                                    },
                                    textStyle = WenjiTextStyles.BodyMedium.copy(color = TextPrimary),
                                    cursorBrush = SolidColor(BrandPrimary),
                                    minLines = 3,
                                    maxLines = 6,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            editError?.let { err ->
                                Text(text = err, style = WenjiTextStyles.CaptionRegular, color = StatusDanger)
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            shape = RoundedCornerShape(WenjiRadius.Md),
                            color = SurfaceBg
                        ) {
                            Text(
                                text = ShareTextParser.convertWeChatEmojis(alarm.title),
                                style = WenjiTextStyles.BodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    // 语义化操作按钮行
                    if (isEditing) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "取消",
                                style = WenjiTextStyles.BodyMedium,
                                color = TextSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(WenjiRadius.Sm))
                                    .clickable {
                                        editText = alarm.title
                                        editError = null
                                        isEditing = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                            Surface(
                                onClick = {
                                    val trimmed = editText.trim()
                                    if (trimmed.isEmpty()) {
                                        editError = "提醒内容不能为空"
                                        return@Surface
                                    }
                                    onSaveEdit(alarm.copy(title = trimmed))
                                },
                                shape = RoundedCornerShape(WenjiRadius.Pill),
                                color = BrandPrimary
                            ) {
                                Text(
                                    text = "保存",
                                    style = WenjiTextStyles.CaptionBold,
                                    color = TextOnPrimary,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp)
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (inTrash) {
                                Text(
                                    text = "恢复闹钟",
                                    style = WenjiTextStyles.BodyBold,
                                    color = BrandPrimary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(WenjiRadius.Sm))
                                        .clickable { onRestore() }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            } else {
                                Text(
                                    text = "删除",
                                    style = WenjiTextStyles.BodyBold,
                                    color = StatusDanger,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(WenjiRadius.Sm))
                                        .clickable { onRequestDelete() }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (canEdit) {
                                    Surface(
                                        onClick = {
                                            editText = alarm.title
                                            editError = null
                                            isEditing = true
                                        },
                                        shape = RoundedCornerShape(WenjiRadius.Sm),
                                        color = BrandPrimaryTint
                                    ) {
                                        Text(
                                            text = "修改",
                                            style = WenjiTextStyles.CaptionBold,
                                            color = BrandPrimary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(WenjiRadius.Sm),
                                    color = SurfaceVariant
                                ) {
                                    Text(
                                        text = "关闭",
                                        style = WenjiTextStyles.CaptionBold,
                                        color = TextPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun WenjiConfirmDialog(
        title: String,
        message: String,
        confirmText: String,
        isDanger: Boolean = false,
        onDismiss: () -> Unit,
        onConfirm: () -> Unit
    ) {
        Dialog(onDismissRequest = onDismiss) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WenjiRadius.Xl),
                color = SurfaceCard,
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = title, style = WenjiTextStyles.ModalTitle, color = TextPrimary)
                    Text(text = message, style = WenjiTextStyles.CaptionRegular, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "取消",
                            style = WenjiTextStyles.BodyMedium,
                            color = TextSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(WenjiRadius.Sm))
                                .clickable { onDismiss() }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                        Surface(
                            onClick = onConfirm,
                            shape = RoundedCornerShape(WenjiRadius.Pill),
                            color = if (isDanger) StatusDanger else BrandPrimary
                        ) {
                            Text(
                                text = confirmText,
                                style = WenjiTextStyles.CaptionBold,
                                color = TextOnPrimary,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
