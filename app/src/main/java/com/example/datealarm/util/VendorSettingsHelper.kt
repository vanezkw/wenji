package com.example.datealarm.util

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.example.datealarm.alarm.AlarmAudioService
import com.example.datealarm.alarm.AlarmScheduler

enum class DeviceVendor {
    COLOROS,
    HYPEROS,
    ORIGINOS,
    HARMONYOS,
    SAMSUNG,
    GENERIC
}

data class PermissionStatus(
    val notificationsEnabled: Boolean,
    val exactAlarmEnabled: Boolean,
    val fullScreenIntentEnabled: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val vendor: DeviceVendor = VendorSettingsHelper.detectVendor()
) {
    val needsExactAlarmCheck: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val needsFullScreenIntentCheck: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    private val activeChecks: List<Boolean>
        get() = buildList {
            add(notificationsEnabled)
            if (needsExactAlarmCheck) add(exactAlarmEnabled)
            if (needsFullScreenIntentCheck) add(fullScreenIntentEnabled)
            add(batteryOptimizationIgnored)
        }

    val totalCount: Int
        get() = activeChecks.size

    val missingCount: Int
        get() = activeChecks.count { !it }
}

object VendorSettingsHelper {
    fun detectVendor(): DeviceVendor {
        val brand = "${Build.BRAND} ${Build.MANUFACTURER}".lowercase()
        return when {
            brand.contains("oppo") || brand.contains("oneplus") || brand.contains("realme") -> DeviceVendor.COLOROS
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> DeviceVendor.HYPEROS
            brand.contains("vivo") || brand.contains("iqoo") -> DeviceVendor.ORIGINOS
            brand.contains("huawei") || brand.contains("honor") -> DeviceVendor.HARMONYOS
            brand.contains("samsung") -> DeviceVendor.SAMSUNG
            else -> DeviceVendor.GENERIC
        }
    }

    fun vendorDisplayName(vendor: DeviceVendor = detectVendor()): String = when (vendor) {
        DeviceVendor.COLOROS -> "OPPO / 一加（ColorOS）"
        DeviceVendor.HYPEROS -> "小米 / 红米（HyperOS / MIUI）"
        DeviceVendor.ORIGINOS -> "vivo / iQOO（OriginOS）"
        DeviceVendor.HARMONYOS -> "华为 / 荣耀（HarmonyOS / MagicOS）"
        DeviceVendor.SAMSUNG -> "三星（One UI）"
        DeviceVendor.GENERIC -> "标准 Android"
    }
    fun checkStatus(context: Context): PermissionStatus {
        AlarmAudioService.ensureNotificationChannel(context)
        val nm = context.getSystemService(NotificationManager::class.java)
        val alarmChannel = nm.getNotificationChannel(AlarmAudioService.CHANNEL_ID)
        val channelReady = alarmChannel == null ||
            (alarmChannel.importance >= NotificationManager.IMPORTANCE_HIGH &&
                alarmChannel.lockscreenVisibility != Notification.VISIBILITY_SECRET)
        val notificationsEnabled =
            NotificationManagerCompat.from(context).areNotificationsEnabled() && channelReady
        val exactAlarmEnabled = AlarmScheduler.canScheduleExact(context)
        val fullScreenIntentEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            nm.canUseFullScreenIntent()
        } else {
            true
        }
        val pm = context.getSystemService(PowerManager::class.java)
        val batteryIgnored = pm.isIgnoringBatteryOptimizations(context.packageName)

        return PermissionStatus(
            notificationsEnabled = notificationsEnabled,
            exactAlarmEnabled = exactAlarmEnabled,
            fullScreenIntentEnabled = fullScreenIntentEnabled,
            batteryOptimizationIgnored = batteryIgnored
        )
    }

    fun openNotificationSettings(context: Context) {
        AlarmAudioService.ensureNotificationChannel(context)
        val appEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (appEnabled) {
            val channelIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, AlarmAudioService.CHANNEL_ID)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(channelIntent); true }.getOrDefault(false)) {
                return
            }
        }
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchOrFallback(context, intent)
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            launchOrFallback(context, intent)
        } else {
            openAppDetails(context)
        }
    }

    fun openAlarmChannelSettings(context: Context) {
        AlarmAudioService.ensureNotificationChannel(context)
        val channelIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, AlarmAudioService.CHANNEL_ID)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(channelIntent); true }.getOrDefault(false)) {
            return
        }
        openNotificationSettings(context)
    }

    fun openMiuiOtherPermissions(context: Context) {
        val intent = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            putExtra("extra_pkgname", context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchOrFallback(context, intent)
    }

    fun openVivoPermissions(context: Context) {
        val intent = Intent().apply {
            component = ComponentName(
                "com.vivo.permissionmanager",
                "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity"
            )
            putExtra("packagename", context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchOrFallback(context, intent)
    }

    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            launchOrFallback(context, intent)
        } else {
            openNotificationSettings(context)
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(directIntent); true }.getOrDefault(false)) return

        val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchOrFallback(context, listIntent)
    }

    fun openAutoStartSettings(context: Context) {
        val candidates = listOf(
            // OPPO / OnePlus / Realme (ColorOS 13/14/15+)
            ComponentName("com.oplus.battery", "com.oplus.startupapp.view.StartupAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            // Xiaomi / Redmi (MIUI / HyperOS)
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            // Huawei / Honor
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            // vivo / iQOO
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")
        )

        for (cn in candidates) {
            val intent = Intent().apply {
                component = cn
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                return
            }
        }
        // 若系统禁止第三方直跳自启动列表，则优先跳到「设置 → 应用」（自启动入口就在这一页）
        val appSettingsIntent = Intent(Settings.ACTION_APPLICATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(appSettingsIntent); true }.getOrDefault(false)) {
            return
        }
        openAppDetails(context)
    }

    fun openAppDetails(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun deviceBrandHint(): String {
        return when (detectVendor()) {
            DeviceVendor.COLOROS ->
                "OPPO / 一加（ColorOS）：① 开启「锁屏全屏提醒」；② 强提醒渠道开启锁屏与横幅通知；③ 耗电管理选「完全允许后台行为」并开启自启动"
            DeviceVendor.HYPEROS ->
                "小米 / 红米（HyperOS / MIUI）：建议开启「锁屏显示」「后台弹出界面」「自启动」与「省电策略 → 无限制」"
            DeviceVendor.HARMONYOS ->
                "华为 / 荣耀：建议在「应用启动管理」中关闭自动管理，开启「允许自启动」与「允许后台活动」"
            DeviceVendor.ORIGINOS ->
                "vivo / iQOO：建议开启「锁屏显示」「后台弹出界面」「允许自启动」与「允许后台高耗电」"
            DeviceVendor.SAMSUNG ->
                "三星（One UI）：建议在电池设置中将「闻记」设为「不受限制」，并从休眠应用列表中排除"
            DeviceVendor.GENERIC ->
                "建议关闭电池优化并保持通知与精确闹钟权限开启，防止后台被冻结导致漏响"
        }
    }

    private fun launchOrFallback(context: Context, intent: Intent) {
        if (!runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
            openAppDetails(context)
        }
    }
}
