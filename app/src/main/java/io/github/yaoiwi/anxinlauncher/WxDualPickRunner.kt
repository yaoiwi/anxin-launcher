package io.github.yaoiwi.anxinlauncher

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo

/** v1.1.3：MIUI/HyperOS 双开系统选择框自动点选（v0.15.32 起，从服务拆出）。 仅在用户点双开卡片后的短时间窗内生效，按精确文案点一次。 */
internal class WxDualPickRunner(
    private val service: WeChatCallAccessibilityService,
    private val tickers: AccessibilityTickerScheduler,
) {
    private class DualPick(val wantDual: Boolean, val expiresAt: Long)

    @Volatile private var dualPick: DualPick? = null
    @Volatile private var lastWindowLogAt: Long = 0L

    private val ticker: Runnable =
        object : Runnable {
            override fun run() {
                val p = dualPick ?: return
                if (SystemClock.uptimeMillis() > p.expiresAt) {
                    dualPick = null
                    ElderLog.log(
                        service.applicationContext,
                        "AnxDualApp",
                        "等待 MIUI 双开选择框超时（未出现，或已被系统/用户处理）",
                    )
                    return
                }
                val ok =
                    try {
                        tryPickMiuiDualResolver(p)
                    } catch (_: Throwable) {
                        false
                    }
                if (ok) {
                    dualPick = null
                    return
                }
                tickers.schedule(
                    AccessibilityTickerScheduler.DUAL_PICK,
                    ElderDualResolverLogic.PICK_TICK_MS,
                )
            }
        }

    /** 由 launchPackageTarget 在点击双开/分身目标前调用：登记期望点选的空间 */
    fun expectDualChoice(wantDual: Boolean) {
        dualPick =
            DualPick(wantDual, SystemClock.uptimeMillis() + ElderDualResolverLogic.PICK_WINDOW_MS)
        lastWindowLogAt = 0L
        tickers.register(AccessibilityTickerScheduler.DUAL_PICK, ticker)
        tickers.schedule(
            AccessibilityTickerScheduler.DUAL_PICK,
            ElderDualResolverLogic.PICK_TICK_MS,
        )
        ElderLog.log(
            service.applicationContext,
            "AnxDualApp",
            "双开系统选择框自动点选已待命：期望=${if (wantDual) "双开应用" else "原始应用"}",
        )
    }

    fun stop() {
        dualPick = null
        tickers.cancel(AccessibilityTickerScheduler.DUAL_PICK)
    }

    /** 扫描所有可见应用窗口，只处理 com.miui.securitycore（XSpaceResolveActivity），按精确文案点一次 */
    private fun tryPickMiuiDualResolver(p: DualPick): Boolean {
        val ws =
            try {
                service.windows
            } catch (_: Throwable) {
                null
            } ?: return false
        for (w in ws) {
            val root =
                try {
                    w.root
                } catch (_: Throwable) {
                    null
                } ?: continue
            try {
                val pkg = root.packageName?.toString()
                if (!ElderDualResolverLogic.isMiuiResolverWindow(pkg)) continue
                val nodes = ArrayList<AccessibilityNodeInfo>(64)
                service.collectNodes(root, nodes, 0)
                val visible = ArrayList<String>(nodes.size)
                for (n in nodes) {
                    n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { visible.add(it) }
                    n.contentDescription
                        ?.toString()
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { visible.add(it) }
                }
                val label = ElderDualResolverLogic.pickLabel(visible, p.wantDual)
                if (label == null) {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastWindowLogAt >= 1_000L) {
                        lastWindowLogAt = now
                        ElderLog.log(
                            service.applicationContext,
                            "AnxDualApp",
                            "检测到 $pkg 窗口但未见双开选项，可见文案=${visible.take(12)}",
                        )
                    }
                    continue
                }
                val target =
                    nodes.firstOrNull { n ->
                        WeChatUiLogic.matchesExact(
                            n.text?.toString(),
                            n.contentDescription?.toString(),
                            listOf(label),
                        ) && service.boundsOf(n).let { it.width() > 0 && it.height() > 0 }
                    } ?: continue
                val ok = service.clickNodeOrParent(target)
                ElderLog.log(
                    service.applicationContext,
                    "AnxDualApp",
                    "检测到 MIUI 双开系统选择框($pkg)，自动点「$label」${if (ok) "成功" else "失败"} " +
                        "rect=${service.boundsOf(target).toShortString()}",
                )
                if (ok) return true
            } catch (_: Throwable) {
                // 选择框关闭瞬间节点可能失效，下一轮再试
            } finally {
                service.recycleQuietly(root)
            }
        }
        return false
    }
}
