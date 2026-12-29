package io.github.yaoiwi.anxinlauncher

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/**
 * v1.1.3：微信家人来电自动接听观察器（默认关闭，从 WeChatCallAccessibilityService 拆出）。
 * 只观察前台微信来电页并点「接听」，主动拨号任务执行期间让路；所有循环统一走 [tickers]。
 */
internal class WxAutoAnswerWatcher(
    private val service: WeChatCallAccessibilityService,
    private val tickers: AccessibilityTickerScheduler,
) {
    @Volatile private var enabled: Boolean = false
    @Volatile private var lastAnswerAt: Long = 0L
    @Volatile private var familyNamesCache: List<String> = emptyList()
    @Volatile private var familyNamesLoadedAt: Long = 0L

    private val ticker: Runnable =
        object : Runnable {
            override fun run() {
                if (!enabled) return
                try {
                    tick()
                } catch (_: Throwable) {
                    /* 界面切换瞬间节点回收，等下一轮 */
                }
                if (enabled)
                    tickers.schedule(AccessibilityTickerScheduler.AUTO_ANSWER, WATCHER_TICK_MS)
            }
        }

    /** 设置页开关调这里：运行中的服务实例立即生效，无需重新开关无障碍 */
    fun setAutoAnswer(on: Boolean) {
        enabled = on
        if (on) {
            tickers.register(AccessibilityTickerScheduler.AUTO_ANSWER, ticker)
            tickers.schedule(AccessibilityTickerScheduler.AUTO_ANSWER, WATCHER_TICK_MS)
        } else {
            tickers.cancel(AccessibilityTickerScheduler.AUTO_ANSWER)
            tickers.cancel(AccessibilityTickerScheduler.AUTO_ANSWER_RETURN_CHECK)
        }
    }

    /** 服务销毁时同步停止 */
    fun stop() {
        enabled = false
        tickers.cancel(AccessibilityTickerScheduler.AUTO_ANSWER)
        tickers.cancel(AccessibilityTickerScheduler.AUTO_ANSWER_RETURN_CHECK)
    }

    private fun tick() {
        // 正在执行「主动拨打」任务时让路，不观察来电
        if (service.hasActiveCallTask()) return
        val now = SystemClock.uptimeMillis()
        if (now - lastAnswerAt < WeChatUiLogic.AUTO_ANSWER_COOLDOWN_MS) return

        val root = service.rootInActiveWindow ?: return
        if (root.packageName?.toString() != WeChatCallLauncher.PKG) return
        val nodes = ArrayList<AccessibilityNodeInfo>(256)
        try {
            service.collectNodes(root, nodes, 0)
            val texts = ArrayList<String>(nodes.size * 2)
            for (n in nodes) {
                n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { texts.add(it) }
                n.contentDescription
                    ?.toString()
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { texts.add(it) }
            }
            val names = loadFamilyNames(now)
            if (!WeChatUiLogic.shouldAutoAnswer(texts, names)) return

            val answer =
                nodes.firstOrNull { n ->
                    WeChatUiLogic.matchesExact(
                        n.text?.toString(),
                        n.contentDescription?.toString(),
                        WeChatUiLogic.ANSWER_LABELS,
                    ) && service.hasClickableSelfOrParent(n)
                } ?: return
            val matchedName = texts.firstOrNull { t -> names.any { it == t.trim() } } ?: "家人"
            if (service.clickNodeOrParent(answer)) {
                lastAnswerAt = SystemClock.uptimeMillis()
                // 自动接听后 3 秒补查一次进入通话状态（窗口切换事件万一被节流错过时兜底）
                tickers.postOnce(AccessibilityTickerScheduler.AUTO_ANSWER_RETURN_CHECK, 3_000L) {
                    try {
                        service.maybeStartIncomingCallWatch(force = true)
                    } catch (_: Throwable) {}
                }
                Toast.makeText(
                        service.applicationContext,
                        "已自动接听「$matchedName」的微信来电（仅限家人列表）",
                        Toast.LENGTH_LONG,
                    )
                    .show()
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

    /** 家人微信备注名/姓名缓存：10 秒刷新一次，避免每 800ms 读一次存储 */
    private fun loadFamilyNames(now: Long): List<String> {
        if (familyNamesLoadedAt > 0L && now - familyNamesLoadedAt < 10_000L) return familyNamesCache
        familyNamesCache =
            try {
                ElderFamilyStore(service.applicationContext).load().map {
                    ElderFamily.wechatSearchName(it)
                }
            } catch (_: Throwable) {
                emptyList()
            }
        familyNamesLoadedAt = now
        return familyNamesCache
    }

    companion object {
        /** 来电观察节奏：800ms 一次足够跟上微信来电弹窗 */
        private const val WATCHER_TICK_MS = 800L
    }
}
