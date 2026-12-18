package com.example.datealarm.util

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.example.datealarm.alarm.AlarmScheduler

data class PermissionStatus(
    val notificationsEnabled: Boolean,
    val exactAlarmEnabled: Boolean,
    val fullScreenIntentEnabled: Boolean,
    val batteryOptimizationIgnored: Boolean
) {
    val missingCount: Int
        get() = listOf(
            notificationsEnabled,
            exactAlarmEnabled,
            fullScreenIntentEnabled,
            batteryOptimizationIgnored
        ).count { !it }
}

object VendorSettingsHelper {
    fun checkStatus(context: Context): PermissionStatus {
        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val exactAlarmEnabled = AlarmScheduler.canScheduleExact(context)
        val fullScreenIntentEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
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
        val brand = Build.BRAND.lowercase()
        return when {
            brand.contains("oppo") || brand.contains("oneplus") || brand.contains("realme") ->
                "OPPO / 一加（ColorOS）：① 耗电管理选「完全允许后台行为」；② 设置 → 应用 → 自启动 → 打开「闻记」"
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") ->
                "小米 / 红米（HyperOS / MIUI）：建议开启「自启动」与「省电策略 → 无限制」"
            brand.contains("huawei") || brand.contains("honor") ->
                "华为 / 荣耀：建议在「应用启动管理」中关闭自动管理，开启「允许自启动」与「允许后台活动」"
            brand.contains("vivo") || brand.contains("iqoo") ->
                "vivo / iQOO：建议开启「允许自启动」与「允许后台高耗电」"
            else ->
                "建议在系统应用设置中关闭电池优化并允许后台自启动，防止划掉后台后漏响"
        }
    }

    private fun launchOrFallback(context: Context, intent: Intent) {
        if (!runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
            openAppDetails(context)
        }
    }
}
