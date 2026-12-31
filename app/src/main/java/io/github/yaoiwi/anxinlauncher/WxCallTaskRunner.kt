package io.github.yaoiwi.anxinlauncher

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo

/**
 * v1.1.3：微信语音/视频呼叫任务总控（v0.4.1 起，从 1975 行无障碍服务拆出）。 负责任务的启动、取消、每轮调度与失败兜底；「找联系人」「通话菜单」两个阶段分别放在
 * [WxCallContactPhase.kt] 与 [WxCallMenuPhase.kt] 的扩展函数里，逻辑与原文一致。
 */
internal class WxCallTaskRunner(
    internal val service: WeChatCallAccessibilityService,
    internal val tickers: AccessibilityTickerScheduler,
) {
    internal class Task(
        val primaryName: String,
        /** 家人姓名（备注名与姓名不同时的备用搜索词） */
        val altName: String?,
        val mode: WeChatCallMode,
        val startedAt: Long,
        /** v0.15.3：失败兜底时给老人「一键改打普通电话」的号码（未提供则空） */
        val fallbackPhone: String = "",
        /** v1.2.0：留言模式要预填进微信聊天输入框的话术（其他模式为空） */
        val message: String = "",
    ) {
        /** v0.7.1：备注名搜不到时自动改用家人姓名重搜 */
        var usingAlt: Boolean = false
        val name: String
            get() = if (usingAlt && altName != null) altName else primaryName

        var phase: Int = 0 // 0 = 找联系人并进聊天；1 = 在聊天页点 + 与菜单
        var phaseStartedAt: Long = startedAt
        var clickedContactsTab: Boolean = false
        var openedVideoEntry: Boolean = false
        var lastSearchQuery: String = ""
        var lastSearchAt: Long = 0L
        var lastClickAt: Long = 0L
        var lastClickRect: String = ""
        var sameClickCount: Int = 0
        var recoveryCount: Int = 0
        var leftWeChatSince: Long = 0L
        var enteredWeChat: Boolean = false
        var clickedCallEntry: Boolean = false
        /** v0.7.1：搜索框写入尝试次数与进入搜索流程的时间，用于避免死循环等待 */
        var inputAttempts: Int = 0
        var searchEntryClicks: Int = 0
        var lastSearchEntryClickAt: Long = 0L
        var lastBackAt: Long = 0L
        var backCount: Int = 0
        /** tickMenu 里已点「+」的次数，避免面板动画慢时反复开关 */
        var menuOpenAttempts: Int = 0
        /** v0.7.4：上次点过的菜单项（文案 + 屏幕区域），用于排除二级弹层出现后旧面板里的同一项 */
        var lastMenuLabel: String? = null
        var lastMenuRectKey: String? = null
        /** v0.7.6：菜单项点了但界面没变化时，是否已经改用手势补点过一次 */
        var lastMenuClickByGesture: Boolean = false
        /** v0.7.6：菜单阶段诊断日志节流（可点标签没变且 2 秒内不重复写） */
        var lastMenuDiagSig: String = ""
        var lastMenuDiagAt: Long = 0L
        /** v0.7.1：刚点开联系人行的时间；聊天页标题识别不利时靠它确认已进入聊天 */
        var clickedContactAt: Long = 0L
        /** v0.7.2：首次拿到微信根节点的时间（冷启动保护，避免把启动页/加载页当成二级页） */
        var enteredAt: Long = 0L
        /** v0.7.2：连续多久没认出主界面/聊天页（只有页面稳定且见到页面自带「返回」才尝试返回） */
        var noMainSince: Long = 0L
        /** v0.7.2：诊断日志计数与节流 */
        var tickCount: Int = 0
        var lastDiagSig: String = ""
        var lastDiagLogAt: Long = 0L
        var lastPermHintAt: Long = 0L
        /** v0.7.5：连续多久微信界面一个文字节点都读不到（微信节点树被限制时的特征） */
        var emptyTreeSince: Long = 0L
        /** v0.7.5：搜索框点过几次以申请焦点（个别微信版本不回报 isFocused） */
        var focusClickCount: Int = 0
        /** v0.7.5：是否点过搜索页的「搜索「名字」」提交项，以及点击时间 */
        var searchSubmitClickCount: Int = 0
        var lastSearchSubmitAt: Long = 0L
    }

    @Volatile private var task: Task? = null

    private val ticker: Runnable =
        object : Runnable {
            override fun run() {
                val t = task ?: return
                try {
                    tick(t)
                } catch (e: Throwable) {
                    ElderLog.log(
                        service.applicationContext,
                        "WX",
                        "tick异常: ${e.javaClass.name}: ${e.message}",
                    )
                }
                if (task != null) tickers.schedule(AccessibilityTickerScheduler.CALL, TICK_MS)
            }
        }

    fun start(
        name: String,
        mode: WeChatCallMode,
        fallbackName: String? = null,
        fallbackPhone: String? = null,
        message: String = "",
    ) {
        service.stopInternal()
        service.stopVideoCallWatch(log = false)
        val now = SystemClock.uptimeMillis()
        val primary = name.trim()
        val alt = fallbackName?.trim()?.takeIf { it.isNotEmpty() && it != primary }
        task =
            Task(
                primaryName = primary,
                altName = alt,
                mode = mode,
                startedAt = now,
                fallbackPhone = fallbackPhone?.trim().orEmpty(),
                message = ElderWxMessagePhrases.sanitize(message).orEmpty(),
            )
        hint("正在打开微信找「$primary」…", 4_000L)
        val opened = WeChatCallLauncher.openWeChatHome(service.applicationContext)
        ElderLog.init(service.applicationContext)
        ElderLog.log(
            service.applicationContext,
            "WX",
            "开始任务 mode=${mode.label} 首选=「$primary」 备用=「${alt ?: "无"}」 openWeChat=$opened | " +
                ElderLog.deviceSnapshot(service.applicationContext),
        )
        tickers.register(AccessibilityTickerScheduler.CALL, ticker)
        tickers.schedule(AccessibilityTickerScheduler.CALL, FIRST_DELAY_MS)
    }

    fun stop() {
        task = null
        tickers.cancel(AccessibilityTickerScheduler.CALL)
        tickers.cancel(AccessibilityTickerScheduler.CALL_FAILURE_FALLBACK)
        tickers.cancel(AccessibilityTickerScheduler.CALL_PASTE_CLEAR)
    }

    val isActive: Boolean
        get() = task != null

    internal fun hint(text: String, durationMs: Long = 3_200L) = service.hint(text, durationMs)

    /** 结束当前任务并把原因显示在屏幕顶部的状态条上；自动拨号最终失败时兜底拉回桌面 */
    internal fun finish(
        message: String,
        longToast: Boolean = true,
        isCallFailure: Boolean = false,
    ) {
        val t = task
        val elapsed = t?.let { SystemClock.uptimeMillis() - it.startedAt }
        // hint 给老人看需要完整姓名；日志会导出分享，先把任务里的姓名脱敏再落盘
        val logMessage = listOfNotNull(t?.primaryName, t?.altName).fold(message) { acc, raw ->
            if (raw.length >= 2) acc.replace(raw, ElderLog.maskName(raw)) else acc
        }
        ElderLog.log(
            service.applicationContext,
            "WX",
            "任务结束(用时 ${elapsed ?: -1}ms): $logMessage" + if (isCallFailure) " [自动拨号失败]" else "",
        )
        service.stopInternal()
        hint(message, if (longToast) 6_000L else 3_000L)
        if (isCallFailure && t != null) scheduleCallFailureFallback(t, message)
    }

    private fun scheduleCallFailureFallback(t: Task, message: String) {
        val app = service.applicationContext
        val failAt = System.currentTimeMillis()
        try {
            val prefs = ElderPrefs(app)
            prefs.saveWxDialFailure(
                message = message,
                phone = t.fallbackPhone,
                contact = t.primaryName,
                atMs = failAt,
            )
        } catch (_: Throwable) {}
        tickers.postOnce(
            AccessibilityTickerScheduler.CALL_FAILURE_FALLBACK,
            WX_FAIL_RETURN_DELAY_MS,
        ) {
            try {
                if (WeChatCallAccessibilityService.instance !== service) return@postOnce
                val prefs = ElderPrefs(app)
                // 期间若已有更新的一次失败，或老人已经手动点掉了这条提示，就不再重复拉回
                if (prefs.wxDialFailureAtMs != failAt || prefs.wxDialFailureDismissedAtMs >= failAt)
                    return@postOnce
                val fg =
                    try {
                        service.liveForegroundPackage()
                    } catch (_: Throwable) {
                        null
                    }
                if (
                    WxDialFailureLogic.shouldPullHomeAfterFailure(
                        fg,
                        service.packageName,
                        WeChatCallLauncher.PKG,
                    )
                ) {
                    val ok = ElderCallReturn.returnHome(app)
                    if (!ok)
                        try {
                            service.performGlobalAction(
                                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
                            )
                        } catch (_: Throwable) {}
                    ElderLog.log(app, "WX", "自动拨号失败兜底回桌面结果=$ok（前台=$fg）")
                } else {
                    ElderLog.log(app, "WX", "自动拨号失败，但老人已切到 $fg，不强行拉回（下次回桌面显示原因）")
                }
            } catch (_: Throwable) {}
        }
    }

    private fun tick(t: Task) {
        val now = SystemClock.uptimeMillis()
        t.tickCount++
        if (now - t.startedAt > TIMEOUT_MS) {
            finish("微信自动操作已超时，已停在当前页面，可手动点微信「+」继续", isCallFailure = true)
            return
        }

        val roots = service.findWeChatRoots()
        if (roots == null) {
            val activePkg =
                try {
                    service.rootInActiveWindow?.packageName?.toString()
                } catch (_: Throwable) {
                    null
                }
            val winSum = service.windowSummary()
            val sig = "null|$activePkg|$winSum"
            if (sig != t.lastDiagSig || now - t.lastDiagLogAt >= 2_000L) {
                t.lastDiagSig = sig
                t.lastDiagLogAt = now
                ElderLog.log(
                    service.applicationContext,
                    "WX",
                    "tick#${t.tickCount} +${now - t.startedAt}ms 根节点为空 active=${activePkg ?: "null"} " +
                        "windows=[$winSum] entered=${t.enteredWeChat}",
                )
            }
            if (!t.enteredWeChat) {
                if (now - t.startedAt > 12_000L) finish("没能打开微信，请点卡片重试", isCallFailure = true)
                return
            }
            // 首次开微信语音/视频会弹系统麦克风/相机权限：提示点「允许」并继续等待，不再误判成离开微信
            if (WeChatUiLogic.isPermissionDialogPackage(activePkg)) {
                t.leftWeChatSince = 0L
                if (now - t.lastPermHintAt >= 4_000L) {
                    t.lastPermHintAt = now
                    hint("微信需要系统权限，请在弹窗里点「允许」", 4_000L)
                    ElderLog.log(service.applicationContext, "WX", "等待系统权限弹窗 active=$activePkg")
                }
                return
            }
            val waiting =
                activePkg == null ||
                    activePkg == "android" ||
                    service.isImePackage(activePkg) ||
                    activePkg.contains("systemui", ignoreCase = true) ||
                    // 刚切到微信的瞬间可能短暂回到本桌面，给 6 秒宽限，不急着当成「离开微信」
                    (activePkg == service.packageName &&
                        t.enteredAt > 0L &&
                        now - t.enteredAt < 6_000L)
            if (waiting) {
                t.leftWeChatSince = 0L
                return
            }
            if (t.leftWeChatSince == 0L) {
                t.leftWeChatSince = now
                ElderLog.log(
                    service.applicationContext,
                    "WX",
                    "未取到微信窗口，active=$activePkg，等待 ${LEAVE_CANCEL_MS}ms 后再判断是否离开",
                )
                return
            }
            if (now - t.leftWeChatSince > LEAVE_CANCEL_MS) {
                finish("已离开微信，自动拨打已取消（当前前台：$activePkg）")
            }
            return
        }
        if (!t.enteredWeChat) {
            t.enteredWeChat = true
            t.enteredAt = now
            ElderLog.log(service.applicationContext, "WX", "首次取到微信界面 +${now - t.startedAt}ms")
        }
        t.leftWeChatSince = 0L

        val nodes = ArrayList<AccessibilityNodeInfo>(512)
        try {
            for (r in roots) service.collectNodes(r, nodes, 0)
            val texts = ArrayList<String>(nodes.size * 2)
            for (n in nodes) {
                val text = n.text?.toString()?.trim()
                val desc = n.contentDescription?.toString()?.trim()
                if (!text.isNullOrEmpty()) texts.add(text)
                if (!desc.isNullOrEmpty()) texts.add(desc)
            }
            val h = service.resources.displayMetrics.heightPixels
            logSnapshot(t, nodes, h, now, roots.size)

            // v0.7.5：微信 8.0.52+ 会对普通无障碍服务隐藏/混淆节点。若进微信后一直读不到任何文字，
            // 说明兼容组件名没生效或服务没重新开启，直接给出可操作的提示，不再空等 45 秒。
            if (t.phase == PHASE_FIND_CONTACT) {
                val sinceEnter = if (t.enteredAt > 0L) now - t.enteredAt else 0L
                if (texts.isEmpty() && sinceEnter > 3_500L) {
                    if (t.emptyTreeSince == 0L) t.emptyTreeSince = now
                    if (now - t.emptyTreeSince > 3_500L) {
                        ElderLog.log(
                            service.applicationContext,
                            "WX",
                            "微信界面读不到任何文字（nodes=${nodes.size}，可能是节点树被微信限制）",
                        )
                        finish(
                            "微信没有向无障碍服务开放界面：请到系统设置 → 无障碍，把「安心桌面通话助手」关闭后重新打开一次",
                            isCallFailure = true,
                        )
                        return
                    }
                } else {
                    t.emptyTreeSince = 0L
                }
            }

            if (t.phase == PHASE_FIND_CONTACT) {
                tickFindContact(t, nodes, texts, now)
            } else {
                tickMenu(t, nodes, texts, now, roots.size)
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

    private fun logSnapshot(
        t: Task,
        nodes: List<AccessibilityNodeInfo>,
        h: Int,
        now: Long,
        weChatWindows: Int,
    ) {
        try {
            val tabs = service.countMainTabs(nodes, h)
            val search = service.findSearchEntry(nodes, h) != null
            val attach = service.findAttachButton(nodes, h) != null
            val edits = ArrayList<String>(3)
            for (n in nodes) {
                if (!service.isEditableNode(n)) continue
                val b = service.boundsOf(n)
                edits.add(
                    "('${n.text?.toString()?.replace("\n", " ")?.take(20).orEmpty()}' top=${b.top} focus=${n.isFocused})"
                )
                if (edits.size >= 3) break
            }
            val top = service.regionLabels(nodes, h, 0f, 0.32f, 10)
            val bottom = service.regionLabels(nodes, h, 0.70f, 1.01f, 12)
            ElderLog.log(
                service.applicationContext,
                "WX",
                "tick#${t.tickCount} +${now - t.startedAt}ms phase=${if (t.phase == PHASE_FIND_CONTACT) "找人" else "菜单"} " +
                    "name=「${t.name}」 nodes=${nodes.size} 微信窗口=$weChatWindows tabs=$tabs search=$search attach=$attach " +
                    "edit=[${edits.joinToString(",")}] 顶=[$top] 底=[$bottom]",
            )
        } catch (_: Throwable) {}
    }

    companion object {
        private const val FIRST_DELAY_MS = 1_000L
        private const val TICK_MS = 500L
        private const val TIMEOUT_MS = 45_000L
        private const val LEAVE_CANCEL_MS = 4_000L
        internal const val PHASE_FIND_CONTACT = 0
        internal const val PHASE_MENU = 1
        private const val WX_FAIL_RETURN_DELAY_MS = 2_500L
    }
}
