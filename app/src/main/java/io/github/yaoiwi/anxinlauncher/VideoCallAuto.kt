package io.github.yaoiwi.anxinlauncher

import android.content.Context

/**
 * v1.1.0：从安心桌面拨出电话后，按子女设置决定是否启动「系统通话界面自动点视频通话」。
 *
 * 仅当：
 *  - 子女在设置里开启「高清视频通话（实验）」（默认关闭）；
 *  - 无障碍服务「安心桌面 · 微信通话助手」当前已连接。
 * 两个条件任一不满足就什么都不做，照常走普通语音电话。
 */
object VideoCallAuto {
    /** 在 dialPhone 成功拉起拨号后调用；返回 true 表示已开始等待视频通话按钮 */
    fun onDialStarted(context: Context): Boolean {
        val prefs = try { ElderPrefs(context) } catch (_: Throwable) { return false }
        if (!prefs.videoCallAuto) return false
        val service = WeChatCallAccessibilityService.instance ?: return false
        return try { service.startVideoCallWatch() } catch (_: Throwable) { false }
    }
}
