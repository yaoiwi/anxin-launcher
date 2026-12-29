package io.github.yaoiwi.anxinlauncher

import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo

/** v1.1.3：微信通话挂断后回桌面观察器（v0.15.0/v0.15.1 起，从服务拆出）。 防误拉回：看不清 / 小窗 / 遮挡不累计；来电也支持。 */
internal class WxReturnWatcher(
    private val service: WeChatCallAccessibilityService,
    private val tickers: AccessibilityTickerScheduler,
) {
    private val tracker = ElderCallReturn.WxCallReturnTracker()
    @Volatile private var lastIncomingCheckAtMs: Long = 0L

    private val ticker: Runnable =
        object : Runnable {
            override fun run() {
                if (!tracker.active) return
                try {
                    val fg =
                        try {
                            service.liveForegroundPackage()
                        } catch (_: Throwable) {
                            null
                        }
                    val neutral =
                        fg != null &&
                            (service.isImePackage(fg) ||
                                ElderCallReturn.isNeutralSystemOrPhonePkg(fg))
                    var inCall = false
                    // 默认 false：只有前台确为微信、成功读到根节点且有非空文字时才算「界面可读」
                    var uiReadable = false
                    var isFloating = false
                    if (fg == WeChatCallLauncher.PKG) {
                        val roots =
                            try {
                                service.findWeChatRoots()
                            } catch (_: Throwable) {
                                null
                            }
                        if (!roots.isNullOrEmpty()) {
                            val screenW = service.resources.displayMetrics.widthPixels
                            var anyReadable = false
                            var anyInCall = false
                            var anyFloating = false
                            for (r in roots) {
                                val nodes = ArrayList<AccessibilityNodeInfo>(128)
                                try {
                                    val rc = Rect()
                                    r.getBoundsInScreen(rc)
                                    if (ElderCallReturn.isFloatingWindowWidth(rc.width(), screenW))
                                        anyFloating = true
                                    service.collectNodes(r, nodes, 0)
                                    val rootTexts = ArrayList<String>(nodes.size)
                                    var hasHangup = false
                                    for (n in nodes) {
                                        n.text
                                            ?.toString()
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() }
                                            ?.let { rootTexts.add(it) }
                                        n.contentDescription
                                            ?.toString()
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() }
                                            ?.let { rootTexts.add(it) }
                                        if (
                                            !hasHangup &&
                                                service.hasClickableSelfOrParent(n) &&
                                                WeChatUiLogic.matchesExact(
                                                    n.text?.toString(),
                                                    n.contentDescription?.toString(),
                                                    WeChatUiLogic.HANGUP_BUTTON_LABELS,
                                                )
                                        ) {
                                            hasHangup = true
                                        }
                                    }
                                    if (rootTexts.isNotEmpty()) anyReadable = true
                                    if (
                                        WeChatUiLogic.isInCallForReturnTracker(rootTexts, hasHangup)
                                    )
                                        anyInCall = true
                                } catch (_: Throwable) {} finally {
                                    @Suppress("DEPRECATION")
                                    nodes.forEach { n ->
                                        try {
                                            n.recycle()
                                        } catch (_: Throwable) {}
                                    }
                                }
                            }
                            inCall = anyInCall
                            uiReadable = anyReadable
                            isFloating = anyFloating
                        }
                    }
                    val enabled =
                        try {
                            ElderPrefs(service.applicationContext).returnHomeAfterCall
                        } catch (_: Throwable) {
                            true
                        }
                    when (
                        tracker.step(
                            nowMs = System.currentTimeMillis(),
                            foregroundPkg = fg,
                            ownPkg = service.packageName,
                            wechatPkg = WeChatCallLauncher.PKG,
                            inCall = inCall,
                            isNeutralWindow = neutral,
                            enabled = enabled,
                            uiReadable = uiReadable,
                            isFloatingWindow = isFloating,
                        )
                    ) {
                        ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING -> {
                            tickers.register(AccessibilityTickerScheduler.WX_RETURN, ticker)
                            tickers.schedule(
                                AccessibilityTickerScheduler.WX_RETURN,
                                WX_RETURN_TICK_MS,
                            )
                        }
                        ElderCallReturn.WxCallReturnTracker.Action.RETURN_HOME -> {
                            val ok = ElderCallReturn.returnHome(service.applicationContext)
                            ElderLog.log(
                                service.applicationContext,
                                "WX",
                                if (ok) "微信通话结束，已自动回到安心桌面" else "微信通话结束，自动回桌面被系统拦截",
                            )
                        }
                        ElderCallReturn.WxCallReturnTracker.Action.STOP_TRACKING -> {
                            ElderLog.log(
                                service.applicationContext,
                                "WX",
                                "微信通话观察结束（未触发自动回桌面：用户主动切走/回到桌面/开关关闭）",
                            )
                        }
                    }
                } catch (_: Throwable) {
                    if (tracker.active) {
                        tickers.register(AccessibilityTickerScheduler.WX_RETURN, ticker)
                        tickers.schedule(AccessibilityTickerScheduler.WX_RETURN, WX_RETURN_TICK_MS)
                    }
                }
            }
        }

    fun start(incoming: Boolean = false) {
        tracker.markEnteredCall()
        tickers.register(AccessibilityTickerScheduler.WX_RETURN, ticker)
        tickers.schedule(AccessibilityTickerScheduler.WX_RETURN, WX_RETURN_TICK_MS)
        ElderLog.log(
            service.applicationContext,
            "WX",
            if (incoming) "检测到微信通话进行中（来电/微信内发起），开始观察挂断回桌面" else "已进入本桌面发起的微信呼叫页，开始观察挂断回桌面",
        )
    }

    /** 被动发现微信已进入通话状态（子女来电手动接听、自动接听、或老人直接在微信里接听/拨打） */
    fun maybeStartIncomingCallWatch(force: Boolean = false) {
        if (tracker.active || service.hasActiveTask()) return
        val enabled =
            try {
                ElderPrefs(service.applicationContext).returnHomeAfterCall
            } catch (_: Throwable) {
                false
            }
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastIncomingCheckAtMs < 1_500L) return
        lastIncomingCheckAtMs = now

        val roots =
            try {
                service.findWeChatRoots()
            } catch (_: Throwable) {
                null
            } ?: return
        val nodes = ArrayList<AccessibilityNodeInfo>(256)
        try {
            for (r in roots) {
                if (nodes.size >= 400) break
                service.collectNodes(r, nodes, 0)
            }
            val texts = ArrayList<String>(nodes.size * 2)
            var hasHangup = false
            for (n in nodes) {
                n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { texts.add(it) }
                n.contentDescription
                    ?.toString()
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { texts.add(it) }
                if (
                    !hasHangup &&
                        service.hasClickableSelfOrParent(n) &&
                        WeChatUiLogic.matchesExact(
                            n.text?.toString(),
                            n.contentDescription?.toString(),
                            WeChatUiLogic.HANGUP_BUTTON_LABELS,
                        )
                ) {
                    hasHangup = true
                }
            }
            if (WeChatUiLogic.looksLikeActiveWeChatCall(texts, hasHangup)) {
                start(incoming = true)
            }
        } finally {
            @Suppress("DEPRECATION")
            nodes.forEach { n ->
                try {
                    n.recycle()
                } catch (_: Throwable) {}
            }
        }
    }

    fun stopForUnbind() {
        tickers.cancel(AccessibilityTickerScheduler.WX_RETURN)
        tracker.reset()
    }

    fun stopForDestroy() {
        stopForUnbind()
    }

    companion object {
        private const val WX_RETURN_TICK_MS = 1_000L
    }
}
