package io.github.yaoiwi.anxinlauncher.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher

/** 特殊授权项的当前状态（首次权限清单、首次向导与设置页权限管理共用） */
internal fun specialPermissionStatus(context: Context): Map<String, Boolean> {
    val keep = ElderKeepAlive.status(context)
    return mapOf(
        ElderPermissions.NOTIFICATION_ACCESS.key to ElderRemoteSms.hasNotificationAccess(context),
        ElderPermissions.FULL_SCREEN.key to ElderKeepAlive.canUseFullScreenIntent(context),
        ElderPermissions.ACCESSIBILITY.key to WeChatCallLauncher.isAccessibilityEnabledInSettings(context),
        ElderPermissions.BATTERY.key to keep.batteryIgnored,
    )
}

/** 打开特殊授权项对应的系统设置入口 */
internal fun openSpecialPermissionSettings(context: Context, item: ElderPermissions.SpecialItem) {
    when (item.key) {
        ElderPermissions.NOTIFICATION_ACCESS.key ->
            ElderRemoteSms.openNotificationAccessSettings(context)
        ElderPermissions.FULL_SCREEN.key ->
            ElderKeepAlive.openFullScreenIntentSettings(context)
        ElderPermissions.ACCESSIBILITY.key ->
            try {
                context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Throwable) {
                ElderPermissions.openAppSettings(context)
            }
        ElderPermissions.BATTERY.key ->
            ElderKeepAlive.openBatteryOptimizationSettings(context)
    }
}
