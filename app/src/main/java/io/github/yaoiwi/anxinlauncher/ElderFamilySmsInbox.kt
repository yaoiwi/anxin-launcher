package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.content.Intent

/**
 * v1.3.0：家人新短信大字提醒的纯逻辑（JVM 可测）。
 *
 * 默认关闭，需通知使用权；只识别「管理家人」名单内发来的系统默认短信应用通知，
 * 仅累加未读数，**不保存短信正文、不朗读、不联网**——正文仍留在系统短信应用里，
 * 长辈点桌面横幅直接跳转系统短信查看，兼顾大字提醒与隐私。
 */
object ElderFamilySmsInbox {
    const val MAX_UNREAD = 99

    fun nextUnread(current: Int): Int = (current + 1).coerceIn(0, MAX_UNREAD)

    fun bannerText(count: Int): String = "有 $count 条家人新短信，点这里打开短信查看 ›"

    /** 跳转到系统默认短信应用；失败返回 false 由调用方提示 */
    fun openSmsApp(context: Context): Boolean =
        try {
            val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
}
