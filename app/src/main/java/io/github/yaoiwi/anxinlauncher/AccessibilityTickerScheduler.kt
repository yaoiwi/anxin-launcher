package io.github.yaoiwi.anxinlauncher

import android.os.Handler

/**
 * v1.1.3：无障碍服务所有定时轮询与延迟任务的统一注册、调度与取消入口。
 *
 * 此前 7 个循环（微信拨号、扫码、自检、自动接听、挂断回桌面、双开弹窗、视频看护） 各自直接调用 `handler.postDelayed(this, ...)`，取消时靠逐个
 * `removeCallbacks` 容易漏掉， 且重复启动时可能排队多个同名回调。这里按名称登记回调，保证：
 * - 同名循环同时最多排一个回调（调度前先移除旧的）；
 * - 任务类循环、生命周期类循环、全部循环分别可一键取消；
 * - 服务 onDestroy / onUnbind 调 [cancelAll]，不再有「服务已解绑但旧回调还在跑」的残留。
 */
internal class AccessibilityTickerScheduler(private val clock: Clock) {
    interface Clock {
        fun postDelayed(runnable: Runnable, delayMs: Long)

        fun removeCallbacks(runnable: Runnable)
    }

    class HandlerClock(private val handler: Handler) : Clock {
        override fun postDelayed(runnable: Runnable, delayMs: Long) {
            handler.postDelayed(runnable, delayMs)
        }

        override fun removeCallbacks(runnable: Runnable) {
            handler.removeCallbacks(runnable)
        }
    }

    constructor(handler: Handler) : this(HandlerClock(handler))

    private val registry = LinkedHashMap<String, Runnable>()

    /** 注册一个可循环调度的回调；同名替换时先撤销旧回调 */
    fun register(name: String, runnable: Runnable) {
        val old = registry.put(name, runnable)
        if (old != null && old !== runnable) clock.removeCallbacks(old)
    }

    /** 调度已注册回调；重复调度不会造成同名回调排队多次 */
    fun schedule(name: String, delayMs: Long) {
        val runnable = registry[name] ?: return
        clock.removeCallbacks(runnable)
        clock.postDelayed(runnable, delayMs)
    }

    /** 调度一次性延迟任务；可被 [cancel] / [cancelTaskTickers] / [cancelAll] 撤销 */
    fun postOnce(name: String, delayMs: Long, block: () -> Unit) {
        registry.remove(name)?.let { clock.removeCallbacks(it) }
        lateinit var runnable: Runnable
        runnable = Runnable {
            if (registry[name] === runnable) registry.remove(name)
            block()
        }
        registry[name] = runnable
        clock.postDelayed(runnable, delayMs)
    }

    fun cancel(name: String) {
        registry.remove(name)?.let { clock.removeCallbacks(it) }
    }

    fun cancelTaskTickers() {
        TASK_TICKERS.forEach(::cancel)
    }

    fun cancelAll() {
        registry.values.forEach { clock.removeCallbacks(it) }
        registry.clear()
    }

    /** 当前仍在排队/已注册的回调名，供测试与诊断使用 */
    fun activeNames(): Set<String> = registry.keys.toSet()

    companion object {
        const val CALL = "call"
        const val QR = "qr"
        const val PROBE = "probe"
        const val AUTO_ANSWER = "autoAnswer"
        const val WX_RETURN = "wxReturn"
        const val DUAL_PICK = "dualPick"
        const val VIDEO = "video"
        const val CALL_FAILURE_FALLBACK = "callFailureFallback"
        const val PROBE_RETURN = "probeReturn"
        const val AUTO_ANSWER_RETURN_CHECK = "autoAnswerReturnCheck"
        const val QR_FINISH_DELAY = "qrFinishDelay"
        const val CALL_PASTE_CLEAR = "callPasteClear"

        /** 主动任务及其一次性兜底：开始新任务 / 结束时统一清掉 */
        val TASK_TICKERS =
            setOf(
                CALL,
                QR,
                PROBE,
                CALL_FAILURE_FALLBACK,
                PROBE_RETURN,
                QR_FINISH_DELAY,
                CALL_PASTE_CLEAR,
            )
    }
}
