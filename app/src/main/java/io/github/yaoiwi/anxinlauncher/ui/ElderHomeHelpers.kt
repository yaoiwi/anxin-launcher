package io.github.yaoiwi.anxinlauncher.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.core.net.toUri
import io.github.yaoiwi.anxinlauncher.ElderCallReturn
import io.github.yaoiwi.anxinlauncher.ElderCallSim
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderSettingsActivity

/**
 * v0.15.50：从 ElderHomeScreen 拆出的顶层工具函数与页面枚举。
 * 与首页同包，行为与调用点完全不变，仅降低单文件规模。
 */

/** v0.10.0：打开子女设置并直达某个面板（未完成向导时由设置页跳到对应步骤） */
internal fun openSettingsPanel(context: Context, panel: String) {
    try {
        context.startActivity(
            Intent(context, ElderSettingsActivity::class.java)
                .putExtra(ElderGuard.EXTRA_SETTINGS_PANEL, panel)
        )
    } catch (_: Throwable) {
        elderToast(context, "打不开子女设置，请再试一次")
    }
}

internal enum class HomeOverlay {
    NONE, FAMILY, SOS, WX_CALL, INFO_CARD, NIGHT,
    MISSED, CALL,
}

/** 内置动作与名称解析（与 PackageManager 打交道，放 UI 层，纯过滤逻辑在 ElderGuard 单测） */
internal fun elderTileLabel(context: Context, key: String): String =
    ElderGuard.tileLabel(key) { pkg ->
        try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { pkg }
    }

internal fun launchElderTile(context: Context, key: String) {
    val intent: Intent = when (key) {
        ElderGuard.ACTION_DIAL -> Intent(Intent.ACTION_DIAL, "tel:".toUri())
        ElderGuard.ACTION_SMS -> Intent(Intent.ACTION_SENDTO, "smsto:".toUri())
        ElderGuard.ACTION_CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        else -> context.packageManager.getLaunchIntentForPackage(key)
            ?: Intent(Intent.ACTION_VIEW).apply { setPackage(key) }
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // v0.7.3：「打电话」磁贴也沿用系统默认电话卡，避免双卡弹窗
    if (key == ElderGuard.ACTION_DIAL) {
        ElderCallSim.applyDefaultSim(context, intent)
        // v0.12.0：从桌面打开拨号盘也记一次，挂断后自动回桌面
        ElderCallReturn.markLaunchedFromHome(context)
    }
    val pm = context.packageManager
    val canOpen = try { intent.resolveActivity(pm) != null } catch (_: Exception) { true }
    if (!canOpen) {
        Toast.makeText(context, "这个应用暂时打不开，请联系子女", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "找不到对应的应用，请联系子女", Toast.LENGTH_SHORT).show()
    } catch (t: Throwable) {
        Toast.makeText(context, "打开失败：${t.message ?: "未知原因"}", Toast.LENGTH_SHORT).show()
    }
}

/** 返回原桌面：直接拉起另一个 HOME 桌面 Activity；找不到就跳系统默认应用设置页。绝不锁死。 */
internal fun returnToOriginalLauncher(context: Context) {
    val pm = context.packageManager
    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val candidates: List<Pair<String, String>> = try {
        pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY).map {
            it.activityInfo.packageName to it.activityInfo.name
        }
    } catch (_: Exception) { emptyList() }
    val fallback = ElderGuard.pickFallbackLauncher(candidates, context.packageName)
    if (fallback != null) {
        try {
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .setComponent(ComponentName(fallback.first, fallback.second))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            Toast.makeText(context, "已回到原桌面；若不再使用长辈桌面，可在系统「默认桌面」里更换", Toast.LENGTH_LONG).show()
            return
        } catch (_: Throwable) { /* 回落到系统设置页 */ }
    }
    try {
        context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Throwable) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
