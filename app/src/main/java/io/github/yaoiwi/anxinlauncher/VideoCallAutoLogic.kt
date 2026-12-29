package io.github.yaoiwi.anxinlauncher

/**
 * v1.1.0：运营商「高清视频通话」自动点按的纯逻辑（JVM 单测覆盖）。
 * v1.1.1：改为只在联系人/家人页明确选「打视频」时触发，默认「打语音」不自动点。
 * v1.1.2：等待上限从 60 秒收窄到 40 秒；语音拨号 / 回到桌面 / 来电响铃会立即取消等待。
 *
 * 背景：小米 HyperOS 等系统通话界面上有运营商视频通话按钮（双方开通 VoLTE/ViLTE 后可用），
 * 但没有公开 API 供第三方 App 发起；只能拨出电话后由无障碍服务在系统通话界面点一次「视频通话」。
 * 这里只做「窗口包名是否像电话界面」「按钮文案是否是视频通话」的纯判定，不依赖 Android 类。
 */
object VideoCallAutoLogic {
    /** 从拨出到对方接通/切视频的等待上限（含拨号盘确认后再按拨号键的延迟；v1.1.2 由 60 秒收窄到 40 秒） */
    const val WATCH_TIMEOUT_MS = 40_000L
    /** 轮询间隔：太密会拖慢系统通话界面，太疏可能错过按钮出现瞬间 */
    const val WATCH_TICK_MS = 700L

    /**
     * v1.1.1：是否应当启动「等待点击视频通话」——必须同时满足：
     *  - 老人明确选择了「打视频」（默认的「打语音」永远不触发）；
     *  - 无障碍服务「安心桌面通话助手」当前已连接。
     */
    fun shouldWatch(videoRequested: Boolean, serviceConnected: Boolean): Boolean =
        videoRequested && serviceConnected

    /** 电话/通话界面包名特征（AOSP、小米、其他厂商） */
    private val PHONE_PKG_HINTS = listOf("incall", "dialer", "phone", "contacts", "telecom")

    /** 明确不是电话界面的包名（哪怕名字里带 phone，如支付宝） */
    private val EXCLUDED_PKGS = setOf(
        "io.github.yaoiwi.anxinlauncher",
        "com.tencent.mm",
        "com.eg.android.alipaygphone",
    )

    /**
     * 按钮文案白名单：只认「视频通话」及其明确变体。
     * 故意不把「高清通话」算进来——它是 VoLTE 状态文字，不是可点的视频按钮，点了可能跑进设置页。
     */
    private val VIDEO_LABELS = setOf(
        "视频通话",
        "高清视频通话",
        "5G视频通话",
        "5g视频通话",
    )

    /** 包名是否像系统电话 / 通话界面（排除本应用、微信、支付宝） */
    fun isPhoneUiPackage(pkg: String?): Boolean {
        val p = pkg?.trim()?.lowercase().orEmpty()
        if (p.isEmpty() || p in EXCLUDED_PKGS) return false
        return PHONE_PKG_HINTS.any { p.contains(it) }
    }

    /** 节点文本 / 无障碍描述是否是「视频通话」按钮文案（忽略空白，允许末尾带「按钮」） */
    fun isVideoCallLabel(raw: String?): Boolean {
        val compact = raw?.replace(Regex("\\s+"), "").orEmpty()
        if (compact.isEmpty() || compact.length > 12) return false
        val clean = compact.removeSuffix("按钮").removeSuffix("通话按钮")
        return clean in VIDEO_LABELS || compact in VIDEO_LABELS
    }

    /** 诊断用：短文本里是否含「视频」，便于真机日志排查按钮实际叫什么 */
    fun looksVideoRelated(raw: String?): Boolean {
        val s = raw?.trim().orEmpty()
        return s.isNotEmpty() && s.length <= 16 && s.contains("视频")
    }
}
