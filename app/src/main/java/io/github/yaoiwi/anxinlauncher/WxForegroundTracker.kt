package io.github.yaoiwi.anxinlauncher

import android.view.accessibility.AccessibilityWindowInfo

/**
 * v1.1.3：前台包名采样与缓存（从 WeChatCallAccessibilityService 拆出）。
 *
 * 无障碍事件可能被 packageNames 过滤或风暴节流，这里以 400ms 节流采样当前非输入法前台包名， 给「挂断回桌面」等需要实时判断前台的场景提供 3 秒内的有效缓存。
 */
internal class WxForegroundTracker(private val service: WeChatCallAccessibilityService) {
    @Volatile private var lastNonImeForegroundPkg: String? = null
    @Volatile private var lastFgSampleWallMs: Long = 0L
    @Volatile private var lastFgPkgSampleAt: Long = 0L

    /** 给系统电话挂断回桌面做防拽回判断：优先实时读前台窗口，读不到才回退 3 秒内缓存 */
    fun recentForegroundPackage(): String? {
        val nowWall = System.currentTimeMillis()
        val live =
            try {
                liveForegroundPackage()
            } catch (_: Throwable) {
                null
            }
        if (!live.isNullOrBlank()) {
            lastNonImeForegroundPkg = live
            lastFgSampleWallMs = nowWall
            return live
        }
        val age = nowWall - lastFgSampleWallMs
        return ElderCallReturn.resolveCallEndForeground(null, lastNonImeForegroundPkg, age)
    }

    /** onAccessibilityEvent 里调用，节流采样前台包名 */
    fun sampleFromEvent(nowUptimeMs: Long) {
        if (nowUptimeMs - lastFgPkgSampleAt < 400L) return
        lastFgPkgSampleAt = nowUptimeMs
        try {
            val pkg = service.rootInActiveWindow?.packageName?.toString()
            if (!pkg.isNullOrBlank() && !service.isImePackage(pkg)) {
                lastNonImeForegroundPkg = pkg
                lastFgSampleWallMs = System.currentTimeMillis()
            }
        } catch (_: Throwable) {}
    }

    /** 实时读取当前非输入法前台包名：先看活动窗口，再按窗口层级从高到低找可见应用窗口 */
    @Suppress("DEPRECATION")
    fun liveForegroundPackage(): String? {
        val activePkg =
            try {
                service.rootInActiveWindow?.packageName?.toString()
            } catch (_: Throwable) {
                null
            }
        if (!activePkg.isNullOrBlank() && !service.isImePackage(activePkg)) return activePkg
        val ws =
            try {
                service.windows
            } catch (_: Throwable) {
                null
            } ?: return null
        val activeSorted =
            ws.filter { w ->
                    try {
                        w.isActive
                    } catch (_: Throwable) {
                        false
                    }
                }
                .sortedByDescending { w ->
                    try {
                        w.layer
                    } catch (_: Throwable) {
                        0
                    }
                }
        val appSorted =
            ws.filter { w ->
                    try {
                        !w.isActive && w.type == AccessibilityWindowInfo.TYPE_APPLICATION
                    } catch (_: Throwable) {
                        false
                    }
                }
                .sortedByDescending { w ->
                    try {
                        w.layer
                    } catch (_: Throwable) {
                        0
                    }
                }

        fun pkgOf(w: AccessibilityWindowInfo): String? {
            val root =
                try {
                    w.root
                } catch (_: Throwable) {
                    null
                } ?: return null
            return try {
                root.packageName?.toString()
            } finally {
                try {
                    service.recycleQuietly(root)
                } catch (_: Throwable) {}
            }
        }
        return WeChatUiLogic.pickForegroundWindowPkg(
            activeWindowPkgs = activeSorted.map { pkgOf(it) },
            appWindowPkgs = appSorted.map { pkgOf(it) },
            isImePkg = { service.isImePackage(it) },
        )
    }
}
