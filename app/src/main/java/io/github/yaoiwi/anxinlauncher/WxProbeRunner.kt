package io.github.yaoiwi.anxinlauncher

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo

/** v1.1.3：安心桌面通话助手自检（v0.8.0 起，从服务拆出）。 只读检测微信界面文字，不点击、不输入、不拨出；结束后自动回桌面并回到设置页。 */
internal class WxProbeRunner(
    private val service: WeChatCallAccessibilityService,
    private val tickers: AccessibilityTickerScheduler,
) {
    @Volatile private var active: Boolean = false
    private var startedAt: Long = 0L
    private var bestTexts: Int = 0

    private val ticker: Runnable =
        object : Runnable {
            override fun run() {
                if (!active) return
                try {
                    tick()
                } catch (_: Throwable) {
                    /* 页面切换瞬间节点可能回收 */
                }
                if (active) tickers.schedule(AccessibilityTickerScheduler.PROBE, PROBE_TICK_MS)
            }
        }

    fun start(): Boolean {
        service.stopInternal()
        active = true
        startedAt = SystemClock.uptimeMillis()
        bestTexts = 0
        ElderLog.log(service.applicationContext, "WX", "自检开始：只读微信界面，不点击任何按钮")
        tickers.register(AccessibilityTickerScheduler.PROBE, ticker)
        tickers.schedule(AccessibilityTickerScheduler.PROBE, PROBE_FIRST_DELAY_MS)
        return true
    }

    fun stop() {
        active = false
        tickers.cancel(AccessibilityTickerScheduler.PROBE)
        tickers.cancel(AccessibilityTickerScheduler.PROBE_RETURN)
    }

    val isActive: Boolean
        get() = active

    private fun tick() {
        val now = SystemClock.uptimeMillis()
        val roots = service.findWeChatRoots()
        val texts = ArrayList<String>(64)
        var textCount = 0
        if (roots != null) {
            val nodes = ArrayList<AccessibilityNodeInfo>(256)
            try {
                for (r in roots) service.collectNodes(r, nodes, 0)
                for (n in nodes) {
                    val t = n.text?.toString()?.trim()
                    val d = n.contentDescription?.toString()?.trim()
                    if (!t.isNullOrEmpty()) texts.add(t)
                    if (!d.isNullOrEmpty()) texts.add(d)
                }
                textCount = texts.size
            } finally {
                @Suppress("DEPRECATION")
                nodes.forEach { n ->
                    try {
                        n.recycle()
                    } catch (_: Throwable) {}
                }
            }
        }
        if (textCount > bestTexts) bestTexts = textCount
        val timedOut = now - startedAt >= PROBE_TIMEOUT_MS
        if (textCount > 0) {
            val outcome = WxProbeOutcome.fromTexts(texts, timedOut = false)
            if (outcome.ok || timedOut) {
                completeProbe(
                    if (outcome.ok) outcome
                    else outcome.copy(textCount = bestTexts, timedOut = true)
                )
            }
        } else if (timedOut) {
            completeProbe(
                WxProbeOutcome.fromTexts(emptyList(), timedOut = true).copy(textCount = bestTexts)
            )
        }
    }

    private fun completeProbe(outcome: WxProbeOutcome) {
        active = false
        tickers.cancel(AccessibilityTickerScheduler.PROBE)
        val app = service.applicationContext
        try {
            val prefs = ElderPrefs(app)
            prefs.wxProbeResult = outcome.toJson()
            prefs.wxProbeResultAtMs = System.currentTimeMillis()
        } catch (_: Throwable) {}
        ElderLog.log(app, "WX", "自检完成：${outcome.toJson()}")
        try {
            service.performGlobalAction(
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
            )
        } catch (_: Throwable) {}
        tickers.postOnce(AccessibilityTickerScheduler.PROBE_RETURN, 900L) {
            if (
                WeChatCallAccessibilityService.instance === service &&
                    !service.hasActiveTask() &&
                    !active
            ) {
                WeChatCallLauncher.openSettingsBack(app)
            }
        }
    }

    companion object {
        private const val PROBE_FIRST_DELAY_MS = 1_200L
        private const val PROBE_TICK_MS = 500L
        private const val PROBE_TIMEOUT_MS = 8_000L
    }
}
