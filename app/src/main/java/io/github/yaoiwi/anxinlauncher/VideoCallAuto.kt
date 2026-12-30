package io.github.yaoiwi.anxinlauncher

/**
 * v1.1.1：老人在「家人」或「打电话 → 联系人」里明确选了「打视频」时，拨出电话后启动
 * 「系统通话界面自动点视频通话」。
 *
 * 不再有全局自动开关：默认「打语音」绝不会触发；只有无障碍服务「安心桌面通话助手」当前已连接
 * 才会开始等待，未连接时返回 false，调用方照常拨打语音并给出提示。
 */
object VideoCallAuto {
    /** 拨出后调用；返回 true 表示已开始等待视频通话按钮 */
    fun onDialStarted(videoRequested: Boolean): Boolean {
        val service = WeChatCallAccessibilityService.instance
        if (!VideoCallAutoLogic.shouldWatch(videoRequested, service != null)) return false
        return try { service?.startVideoCallWatch() ?: false } catch (_: Throwable) { false }
    }

    /**
     * v1.1.2：取消尚未触发的视频自动点。
     * 在下面这些时刻调用，避免把「刚才选了打视频」的等待串到别的电话上：
     *  - 发起任何新的拨号（尤其语音拨号）之前；
     *  - 回到长辈桌面（说明放弃了刚才的拨号）；
     *  - 来电响铃（是来电，不是刚才拨出的那通）。
     */
    fun cancel() {
        val service = WeChatCallAccessibilityService.instance ?: return
        try { service.cancelVideoCallWatch() } catch (_: Throwable) {}
    }
}
