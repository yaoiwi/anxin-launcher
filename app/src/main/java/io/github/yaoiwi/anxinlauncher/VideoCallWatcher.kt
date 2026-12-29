package io.github.yaoiwi.anxinlauncher

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo

/**
 * v1.1.0 / v1.1.2：运营商高清视频通话「自动点一次视频通话」的看护器。
 *
 * 背景：HyperOS / MIUI 通话界面提供「视频通话」按钮（运营商 ViLTE/VoNR），没有公开 API，
 * 只能由无障碍在通话界面找到按钮点一次；点不到/超时就继续普通语音通话，绝不打挂断或别的按钮。
 *
 * 从 [WeChatCallAccessibilityService] 拆出（v1.1.2），只做「等待 → 找按钮 → 点一次」，
 * 由服务在生命周期（onDestroy/onUnbind）与新的拨号/来电/回桌面时通过 [cancel] 统一取消。
 */
internal class VideoCallWatcher(
    private val service: WeChatCallAccessibilityService,
    private val tickers: AccessibilityTickerScheduler,
) {
    /** 当前是否在等待「视频通话」按钮 */
    var active: Boolean = false
        private set

    private var startedAt = 0L
    private var lastAttemptAt = 0L
    private var lastDiagAt = 0L
    private var diagCount = 0

    private val app
        get() = service.applicationContext

    private val ticker: Runnable =
        object : Runnable {
            override fun run() {
                if (!active) return
                try {
                    tick()
                } catch (_: Throwable) {}
                if (active)
                    tickers.schedule(
                        AccessibilityTickerScheduler.VIDEO,
                        VideoCallAutoLogic.WATCH_TICK_MS,
                    )
            }
        }

    /** 开始等待：最多等 [VideoCallAutoLogic.WATCH_TIMEOUT_MS] 毫秒，找到「视频通话」按钮点一次即结束 */
    fun start(): Boolean {
        cancel(log = false)
        active = true
        startedAt = SystemClock.uptimeMillis()
        lastAttemptAt = 0L
        lastDiagAt = 0L
        diagCount = 0
        ElderLog.log(
            app,
            "VIDEO",
            "开始等待「视频通话」按钮：最多 ${VideoCallAutoLogic.WATCH_TIMEOUT_MS / 1000} 秒，" +
                ElderLog.deviceSnapshot(app),
        )
        tickers.register(AccessibilityTickerScheduler.VIDEO, ticker)
        tickers.schedule(AccessibilityTickerScheduler.VIDEO, 500L)
        return true
    }

    /** 取消等待（已点击成功 / 超时 / 语音拨号 / 来电响铃 / 回到桌面 / 服务断开时调用） */
    fun cancel(log: Boolean = true) {
        if (log && active) ElderLog.log(app, "VIDEO", "取消等待视频通话按钮")
        active = false
        tickers.cancel(AccessibilityTickerScheduler.VIDEO)
    }

    private fun endSilently() {
        active = false
        tickers.cancel(AccessibilityTickerScheduler.VIDEO)
    }

    private fun tick() {
        val now = SystemClock.uptimeMillis()
        if (now - startedAt > VideoCallAutoLogic.WATCH_TIMEOUT_MS) {
            if (diagCount < 20) {
                ElderLog.log(
                    app,
                    "VIDEO",
                    "超时：${VideoCallAutoLogic.WATCH_TIMEOUT_MS / 1000} 秒内没点到「视频通话」，继续普通语音通话",
                )
            }
            endSilently()
            return
        }
        val ws =
            try {
                service.windows
            } catch (_: Throwable) {
                null
            } ?: return
        var foundNode: AccessibilityNodeInfo? = null
        var foundLabel: String? = null
        var foundPkg: String? = null
        val phonePkgs = LinkedHashSet<String>()
        val videoTexts = LinkedHashSet<String>()
        val collected = ArrayList<AccessibilityNodeInfo>()
        try {
            for (w in ws) {
                val root =
                    try {
                        w.root
                    } catch (_: Throwable) {
                        null
                    } ?: continue
                val pkg =
                    try {
                        root.packageName?.toString()
                    } catch (_: Throwable) {
                        null
                    }
                if (!VideoCallAutoLogic.isPhoneUiPackage(pkg)) {
                    service.recycleQuietly(root)
                    continue
                }
                phonePkgs.add(pkg.orEmpty())
                val nodes = ArrayList<AccessibilityNodeInfo>()
                service.collectNodes(root, nodes, 0)
                collected.addAll(nodes)
                for (n in nodes) {
                    val text =
                        try {
                            n.text?.toString()
                        } catch (_: Throwable) {
                            null
                        }
                    val desc =
                        try {
                            n.contentDescription?.toString()
                        } catch (_: Throwable) {
                            null
                        }
                    val label =
                        when {
                            VideoCallAutoLogic.isVideoCallLabel(text) -> text
                            VideoCallAutoLogic.isVideoCallLabel(desc) -> desc
                            else -> null
                        }
                    if (label != null) {
                        if (foundNode == null && isNodeUsable(n)) {
                            foundNode = n
                            foundLabel = label
                            foundPkg = pkg
                        }
                    } else if (videoTexts.size < 8) {
                        if (VideoCallAutoLogic.looksVideoRelated(text)) videoTexts.add("text=$text")
                        if (VideoCallAutoLogic.looksVideoRelated(desc)) videoTexts.add("desc=$desc")
                    }
                }
            }
            if (foundNode != null) {
                // 同一按钮 1.8 秒内不重复尝试，避免连点两次把视频通话又切回去
                if (now - lastAttemptAt >= 1_800L) {
                    lastAttemptAt = now
                    val rect = service.boundsOf(foundNode)
                    val ok = service.clickNodeOrParent(foundNode)
                    ElderLog.log(
                        app,
                        "VIDEO",
                        "点「${foundLabel.orEmpty()}」${if (ok) "成功" else "失败"} " +
                            "pkg=${foundPkg.orEmpty()} rect=${rect.toShortString()}",
                    )
                    if (ok) {
                        endSilently()
                        return
                    }
                }
            } else if (
                phonePkgs.isNotEmpty() &&
                    diagCount < 20 &&
                    now - startedAt > 3_000L &&
                    now - lastDiagAt >= 3_000L
            ) {
                // 每 3 秒记一次现场（最多 20 条）：窗口包名 + 含「视频」的短文本，便于真机排查按钮实际叫什么
                lastDiagAt = now
                diagCount++
                ElderLog.log(app, "VIDEO", "等待中：电话窗口=$phonePkgs 视频相关文本=$videoTexts")
            }
        } finally {
            collected.forEach { service.recycleQuietly(it) }
        }
    }

    private fun isNodeUsable(n: AccessibilityNodeInfo): Boolean {
        val visible =
            try {
                n.isVisibleToUser
            } catch (_: Throwable) {
                true
            }
        if (!visible) return false
        val r = service.boundsOf(n)
        if (r.width() <= 0 || r.height() <= 0) return false
        // 排除整屏容器：避免把带「视频通话」文字的整块布局当按钮点中心
        val dm = service.resources.displayMetrics
        if (r.width() >= dm.widthPixels * 0.95f && r.height() >= dm.heightPixels * 0.5f)
            return false
        return service.hasClickableSelfOrParent(n)
    }
}
