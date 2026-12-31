package io.github.yaoiwi.anxinlauncher

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager

/**
 * 可选的「安心桌面通话助手」无障碍服务：只在老人/子女点击卡片后被显式启动。
 *
 * v1.1.3 起本类只保留生命周期、对外入口与通用窗口/节点辅助；具体状态机拆到同包 runner：
 *  - [AccessibilityTickerScheduler]：7 个循环与延迟任务的统一注册/调度/取消入口；
 *  - [WxCallTaskRunner] + WxCallContactPhase / WxCallMenuPhase：微信语音/视频呼叫；
 *  - [WxQrAutomationRunner]：微信/支付宝收款码与扫一扫；
 *  - [WxAutoAnswerWatcher] / [WxReturnWatcher] / [WxForegroundTracker]：来电自动接听与挂断回桌面；
 *  - [WxProbeRunner] / [WxDualPickRunner]：自检与 MIUI 双开选择框；
 *  - [VideoCallWatcher]：运营商高清视频通话按钮自动点。
 *
 * 安全边界：
 *  - 绝不在后台自己拨号：必须由界面层显式调用 [startCall]；
 *  - 绝不点击「挂断 / 取消 / 接听」（家人来电自动接听仅在用户明确开启后点「接听」）；
 *  - 用户按 Home / 返回离开微信超过约 4 秒，或总时长超过 45 秒，立即取消；
 *  - 不读取、不保存、不上传任何聊天内容；节点树只在内存里即时查找按钮。
 * 由 [com.google.android.accessibility.selecttospeak.SelectToSpeakService] 继承并注册到系统：
 * 微信 8.0.52+ 只向系统白名单同名类（SelectToSpeakService 等）开放真实界面节点，普通第三方服务
 * 读到的是被混淆/清空的节点树，所以清单里声明的子类必须保留这个类名（详见子类注释）。
 */
open class WeChatCallAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    internal val tickers = AccessibilityTickerScheduler(handler)

    private val hintOverlay by lazy { WxHintOverlay(this, handler) }

    private val foregroundTracker = WxForegroundTracker(this)
    private val autoAnswerWatcher = WxAutoAnswerWatcher(this, tickers)
    private val returnWatcher = WxReturnWatcher(this, tickers)
    private val callRunner = WxCallTaskRunner(this, tickers)
    private val qrRunner = WxQrAutomationRunner(this, tickers)
    private val probeRunner = WxProbeRunner(this, tickers)
    private val dualPickRunner = WxDualPickRunner(this, tickers)
    private val videoWatcher by lazy { VideoCallWatcher(this, tickers) }

    fun recentForegroundPackage(): String? = foregroundTracker.recentForegroundPackage()

    internal fun liveForegroundPackage(): String? = foregroundTracker.liveForegroundPackage()

    internal fun hasActiveTask(): Boolean =
        callRunner.isActive || qrRunner.isActive || probeRunner.isActive

    internal fun hasActiveCallTask(): Boolean = callRunner.isActive

    internal fun sampleForegroundFromEvent(nowUptimeMs: Long) =
        foregroundTracker.sampleFromEvent(nowUptimeMs)

    internal fun startWxReturnWatch(incoming: Boolean = false) = returnWatcher.start(incoming)

    internal fun maybeStartIncomingCallWatch(force: Boolean = false) =
        returnWatcher.maybeStartIncomingCallWatch(force)

    /** 设置页开关调这里：运行中的服务实例立即生效，无需重新开关无障碍 */
    fun setAutoAnswer(on: Boolean) = autoAnswerWatcher.setAutoAnswer(on)

    fun startCall(
        name: String,
        mode: WeChatCallMode,
        fallbackName: String? = null,
        fallbackPhone: String? = null,
        message: String = "",
    ) = callRunner.start(name, mode, fallbackName, fallbackPhone, message)

    /** v0.5.0：启动微信/支付宝收款码或扫一扫的自动点按（由 ElderQrLauncher 先拉起应用或 URI） */
    fun startQr(key: String) {
        stopInternal()
        stopVideoCallWatch(log = false)
        qrRunner.start(key)
    }

    fun expectDualChoice(wantDual: Boolean) = dualPickRunner.expectDualChoice(wantDual)

    /** 由 [VideoCallAuto.onDialStarted] 调用：等待「视频通话」按钮并点一次 */
    fun startVideoCallWatch(): Boolean {
        if (instance !== this) return false
        return videoWatcher.start()
    }

    /** v1.1.2：取消尚未触发的视频自动点（语音拨号 / 来电响铃 / 回到桌面时由 [VideoCallAuto.cancel] 调用） */
    fun cancelVideoCallWatch() {
        videoWatcher.cancel(log = true)
    }

    internal fun stopVideoCallWatch(log: Boolean) {
        videoWatcher.cancel(log = log)
    }

    /** 由子女设置页发起：只读检测微信界面，不点击、不输入、不拨出 */
    fun startProbe(): Boolean {
        if (instance !== this) return false
        return probeRunner.start()
    }

    /** 结束当前任务并把原因显示在屏幕顶部的状态条上 */
    internal fun finish(message: String, longToast: Boolean = true, isCallFailure: Boolean = false) {
        callRunner.finish(message, longToast, isCallFailure)
    }

    /** 在微信/支付宝界面上方显示一条不拦触摸的状态提示；具体实现见 WxHintOverlay */
    internal fun hint(text: String, durationMs: Long = 3_200L) =
        hintOverlay.show(text, durationMs)

    /** 统一清掉所有主动任务状态与循环（生命周期观察器不受影响） */
    internal fun stopInternal() {
        callRunner.stop()
        qrRunner.stop()
        probeRunner.stop()
        tickers.cancelTaskTickers()
    }

    /** 取微信窗口的根节点（全部微信应用窗口）：兼容输入法弹起与「+」二级弹层独立窗口 */
    internal fun findWeChatRoots(): List<AccessibilityNodeInfo>? = findAppRoots(WeChatCallLauncher.PKG)

    /** 按包名找应用全部窗口（扫码入口也复用，微信「+」菜单是独立窗口，只看活动窗口会找不到「扫一扫」） */
    internal fun findAppRoots(targetPkg: String): List<AccessibilityNodeInfo>? {
        val active = rootInActiveWindow
        val activePkg = try { active?.packageName?.toString() } catch (_: Throwable) { null }
        // 只有当前窗口是输入法（搜索键盘弹起）、本应用的提示浮层或拿不到包名时才回退找目标应用窗口；
        // 若当前是系统权限弹窗 / 其他 App，则如实按「离开应用」处理，不在弹窗背后盲点。
        if (activePkg != null && activePkg != targetPkg &&
            activePkg != packageName && !isImePackage(activePkg)
        ) return null
        val roots = ArrayList<AccessibilityNodeInfo>(4)
        val seenWindowIds = HashSet<Int>()
        fun addRoot(root: AccessibilityNodeInfo?) {
            if (root == null) return
            val pkg = try { root.packageName?.toString() } catch (_: Throwable) { null }
            if (pkg != targetPkg) return
            val windowId = try { root.windowId } catch (_: Throwable) { -1 }
            if (windowId != -1 && !seenWindowIds.add(windowId)) return
            if (windowId == -1 && roots.any { it === root }) return
            roots.add(root)
        }
        addRoot(active)
        try {
            for (w in windows) {
                if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                addRoot(w.root)
            }
        } catch (_: Throwable) {}
        return roots.ifEmpty { null }
    }

    internal fun isImePackage(pkg: String?): Boolean {
        if (pkg.isNullOrEmpty()) return false
        return try {
            val defaultId = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
            val defaultPkg = ComponentName.unflattenFromString(defaultId)?.packageName
            if (pkg == defaultPkg) return true
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            val enabled = imm?.enabledInputMethodList?.map { it.packageName }.orEmpty()
            pkg in enabled || pkg.contains("inputmethod", ignoreCase = true) || pkg.contains("keyboard", ignoreCase = true)
        } catch (_: Throwable) { false }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        ElderLog.init(applicationContext)
        val info = try { serviceInfo?.let { "eventTypes=${it.eventTypes} flags=${it.flags}" }.orEmpty() } catch (_: Throwable) { "" }
        ElderLog.log(
            applicationContext, "WX",
            "无障碍服务已连接 class=${javaClass.name} $info | ${ElderLog.deviceSnapshot(applicationContext)}",
        )
        setAutoAnswer(try { ElderPrefs(applicationContext).wxAutoAnswer } catch (_: Throwable) { false })
    }

    override fun onDestroy() {
        ElderLog.log(applicationContext, "WX", "无障碍服务已断开（onDestroy）")
        if (instance === this) instance = null
        stopInternal()
        stopVideoCallWatch(log = false)
        autoAnswerWatcher.stop()
        returnWatcher.stopForDestroy()
        dualPickRunner.stop()
        tickers.cancelAll()
        hintOverlay.destroy()
        super.onDestroy()
    }

    /**
     * v0.15.2：系统解绑无障碍服务时可能先走 onUnbind 而暂不销毁实例，
     * 必须在这里同步清掉 instance 与全部定时回调，否则「服务已解绑」会被误判成仍连接。
     */
    override fun onUnbind(intent: android.content.Intent?): Boolean {
        ElderLog.log(applicationContext, "WX", "无障碍服务已解绑（onUnbind）")
        if (instance === this) instance = null
        stopVideoCallWatch(log = false)
        autoAnswerWatcher.stop()
        returnWatcher.stopForUnbind()
        dualPickRunner.stop()
        tickers.cancelAll()
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {
        // v0.7.1：不因系统打断而静默取消用户刚点的拨号任务（以前会停在这里，界面没有任何后续提示）
        ElderLog.log(applicationContext, "WX", "无障碍服务 onInterrupt（任务继续）")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 步骤推进由统一 ticker 驱动，避免窗口动画期间的事件风暴触发连点；
        // 仅节流记录非输入法前台包名（v0.15.11 起不再限定 packageNames，由代码按目标包名过滤窗口）。
        val now = SystemClock.uptimeMillis()
        foregroundTracker.sampleFromEvent(now)
        // v0.15.1：微信窗口切换时顺带被动发现「已进入通话」（来电接听/微信内直拨），发现后才启动 1s 观察器
        try { maybeStartIncomingCallWatch() } catch (_: Throwable) {}
    }

    companion object {
        @SuppressLint("StaticFieldLeak")
        @Volatile var instance: WeChatCallAccessibilityService? = null
            private set
    }
}
