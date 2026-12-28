package io.github.yaoiwi.anxinlauncher.ui

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderTileStore

/**
 * v0.15.50：从 ElderSettingsScreen 拆出的语义色板与系统设置跳转工具。
 * 与设置页同包，行为与调用点完全不变，仅降低单文件规模。
 */

// 设置页配色跟随 ElderTheme 的语义色板，深色模式下与长辈桌面保持同一套色阶。
internal val SettingsBg: Color
    @Composable @ReadOnlyComposable get() = elderColors.bg
internal val SettingsInk: Color
    @Composable @ReadOnlyComposable get() = elderColors.ink
internal val SettingsSubInk: Color
    @Composable @ReadOnlyComposable get() = elderColors.subInk
internal val SettingsAccent: Color
    @Composable @ReadOnlyComposable get() = elderColors.accent
internal val SettingsAccentFill: Color
    @Composable @ReadOnlyComposable get() = elderColors.accentFill
internal val SettingsOnAccent: Color
    @Composable @ReadOnlyComposable get() = elderColors.onAccent
internal val SettingsDivider: Color
    @Composable @ReadOnlyComposable get() = elderColors.hairline
internal val SettingsHintBg: Color
    @Composable @ReadOnlyComposable get() = elderColors.hintBg
internal val SettingsSegmentOff: Color
    @Composable @ReadOnlyComposable get() = elderColors.segmentOff

internal fun loadTileSnapshot(context: Context): ElderTileStore.Snapshot =
    try { ElderTileStore(context).load() } catch (_: Exception) { ElderTileStore.Snapshot(ElderGuard.DEFAULT_TILES, emptyMap()) }

internal fun elderToast(context: Context, msg: String) {
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}

internal fun openSystemSettings(context: Context, vararg actions: String) {
    for (action in actions) {
        try {
            context.startActivity(Intent(action))
            return
        } catch (_: Throwable) { /* 尝试下一个系统设置页 */ }
    }
    try {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    } catch (_: Throwable) { /* 忽略 */ }
}

internal fun openDefaultHomeSettings(
    context: Context,
    launcher: ActivityResultLauncher<Intent>,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        try {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                launcher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                return
            }
        } catch (_: Throwable) { /* 回落到系统设置页 */ }
    }
    try {
        context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    } catch (_: Throwable) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}
