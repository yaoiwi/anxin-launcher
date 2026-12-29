package io.github.yaoiwi.anxinlauncher

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo

/**
 * v1.1.3：微信/支付宝收款码与扫一扫自动点按状态机（v0.5.0 起，从 1975 行无障碍服务拆出）。 只点正向入口，不碰支付确认/转账等按钮；所有循环与延迟任务统一走
 * [tickers]。
 */
internal class WxQrAutomationRunner(
    internal val service: WeChatCallAccessibilityService,
    private val tickers: AccessibilityTickerScheduler,
) {
    private class QrTask(
        val key: String,
        val pkg: String,
        val startedAt: Long,
        var phase: Int = 0,
        var phaseStartedAt: Long = startedAt,
        var lastClickAt: Long = 0L,
        var lastClickSig: String = "",
        var sameClickCount: Int = 0,
        var leftPkgSince: Long = 0L,
        var enteredPkg: Boolean = false,
        var lastPermHintAt: Long = 0L,
        var lastWaitHintAt: Long = 0L,
        var lastNoStepLogAt: Long = 0L,
        // v0.15.11：微信扫一扫退回主界面与点击后确认阶段的计数
        var noMainSince: Long = 0L,
        var backCount: Int = 0,
        var lastBackAt: Long = 0L,
        var plusClickCount: Int = 0,
        var confirmClicks: Int = 0,
        var restartCount: Int = 0,
        var relaunchCount: Int = 0,
        var lastRelaunchAt: Long = 0L,
    )

    @Volatile private var qrTask: QrTask? = null

    private val qrTicker: Runnable =
        object : Runnable {
            override fun run() {
                val t = qrTask ?: return
                try {
                    tickQr(t)
                } catch (_: Throwable) {
                    /* 页面切换瞬间节点回收 */
                }
                if (qrTask != null) tickers.schedule(AccessibilityTickerScheduler.QR, TICK_MS)
            }
        }

    fun start(key: String) {
        val pkg = ElderQrUiLogic.packageOf(key) ?: return
        val now = SystemClock.uptimeMillis()
        qrTask = QrTask(key = key, pkg = pkg, startedAt = now)
        ElderLog.log(service.applicationContext, "QR", "开始扫码/付款码任务 key=$key 包名=$pkg")
        tickers.register(AccessibilityTickerScheduler.QR, qrTicker)
        tickers.schedule(AccessibilityTickerScheduler.QR, FIRST_DELAY_MS)
    }

    fun stop() {
        qrTask = null
        tickers.cancel(AccessibilityTickerScheduler.QR)
        tickers.cancel(AccessibilityTickerScheduler.QR_FINISH_DELAY)
    }

    val isActive: Boolean
        get() = qrTask != null

    companion object {
        private const val FIRST_DELAY_MS = 1_000L
        private const val TICK_MS = 500L
        private const val QR_TIMEOUT_MS = 40_000L
        private const val QR_ENTER_TIMEOUT_MS = 18_000L
        private const val LEAVE_CANCEL_MS = 4_000L
    }

    private fun finish(message: String) = service.finish(message)

    private fun hint(text: String, durationMs: Long = 3_200L) = service.hint(text, durationMs)

    private val WX_HOME_PLUS_LABELS = listOf("更多功能按钮", "+", "更多功能", "更多选项", "More")

    private fun isQrNodeUsable(n: AccessibilityNodeInfo, w: Int, h: Int): Boolean {
        val visible =
            try {
                n.isVisibleToUser
            } catch (_: Throwable) {
                true
            }
        if (!visible) return false
        if (!service.hasClickableSelfOrParent(n)) return false
        val b = service.boundsOf(n)
        return ElderQrUiLogic.isValidTargetBounds(b.left, b.top, b.right, b.bottom, w, h)
    }

    private fun qrTapClick(n: AccessibilityNodeInfo): Boolean {
        val anc =
            try {
                service.clickableAncestor(n)
            } catch (_: Throwable) {
                null
            }
        val rect = service.boundsOf(anc ?: n)
        service.recycleQuietly(anc)
        if (rect.width() > 0 && rect.height() > 0) {
            if (service.tapCenter(rect)) return true
        }
        return service.clickNodeOrParent(n)
    }

    private fun tickQr(t: QrTask) {
        val now = SystemClock.uptimeMillis()
        val appLabel = if (t.pkg == ElderQrUiLogic.WECHAT_PKG) "微信" else "支付宝"
        if (now - t.startedAt > QR_TIMEOUT_MS) {
            finish(ElderQrUiLogic.timeoutMessage(t.key))
            return
        }
        val roots = service.findAppRoots(t.pkg)
        if (roots == null) {
            val activePkg =
                try {
                    service.rootInActiveWindow?.packageName?.toString()
                } catch (_: Throwable) {
                    null
                }
            // 首次开扫一扫会弹系统相机权限：提示点「允许」并继续等，不误判成离开应用
            if (WeChatUiLogic.isPermissionDialogPackage(activePkg)) {
                t.leftPkgSince = 0L
                if (now - t.lastPermHintAt >= 4_000L) {
                    t.lastPermHintAt = now
                    hint("${appLabel}需要相机权限，请在弹窗里点「允许」", 4_000L)
                    ElderLog.log(
                        service.applicationContext,
                        "QR",
                        "等待系统权限弹窗 active=$activePkg key=${t.key}",
                    )
                }
                return
            }
            if (!t.enteredPkg) {
                // 冷启动微信/支付宝可能要好几秒，给足 18 秒，避免还没进应用就取消
                if (now - t.startedAt > QR_ENTER_TIMEOUT_MS) {
                    finish("没能打开${appLabel}，请点磁贴重试")
                    return
                }
                if (now - t.startedAt > 2_500L && now - t.lastWaitHintAt >= 4_000L) {
                    t.lastWaitHintAt = now
                    hint("正在启动${appLabel}，请稍候…", 3_500L)
                }
                return
            }
            // v0.15.11：安全返回过程中若系统返回把微信退到了桌面，自动把微信重新拉回一次（最多 2 次，防循环）
            if (
                t.key == ElderGuard.ACTION_WX_SCAN &&
                    t.backCount > 0 &&
                    t.relaunchCount < 2 &&
                    now - t.lastBackAt < 8_000L &&
                    now - t.lastRelaunchAt >= 2_500L
            ) {
                t.relaunchCount++
                t.lastRelaunchAt = now
                t.leftPkgSince = 0L
                t.noMainSince = 0L
                WeChatCallLauncher.openWeChatHome(service.applicationContext)
                ElderLog.log(
                    service.applicationContext,
                    "QR",
                    "返回过程中微信退到后台，重新拉回第${t.relaunchCount}次",
                )
                hint("正在回到微信…", 2_500L)
                return
            }
            if (t.leftPkgSince == 0L) t.leftPkgSince = now
            else if (now - t.leftPkgSince > LEAVE_CANCEL_MS) finish("已离开${appLabel}，自动操作已取消")
            return
        }
        if (!t.enteredPkg) {
            t.enteredPkg = true
            ElderLog.log(
                service.applicationContext,
                "QR",
                "进入${appLabel} +${now - t.startedAt}ms key=${t.key} 窗口=${roots.size}",
            )
        }
        t.leftPkgSince = 0L

        val nodes = ArrayList<AccessibilityNodeInfo>(256)
        try {
            // v0.12.1：合并应用全部窗口；微信「+」弹出菜单是独立窗口，只看活动窗口读不到里面的「扫一扫」
            for (r in roots) service.collectNodes(r, nodes, 0)
            val dm = service.resources.displayMetrics
            val w = dm.widthPixels
            val h = dm.heightPixels
            val labels = HashSet<String>()
            val texts = ArrayList<String>(nodes.size * 2)
            val clickableLabels = HashSet<String>()
            for (n in nodes) {
                val text = n.text?.toString()?.trim()
                val desc = n.contentDescription?.toString()?.trim()
                if (!text.isNullOrEmpty()) {
                    labels.add(text)
                    texts.add(text)
                }
                if (!desc.isNullOrEmpty()) {
                    labels.add(desc)
                    texts.add(desc)
                }
                if (!text.isNullOrEmpty() || !desc.isNullOrEmpty()) {
                    if (isQrNodeUsable(n, w, h)) {
                        if (!text.isNullOrEmpty()) clickableLabels.add(text)
                        if (!desc.isNullOrEmpty()) clickableLabels.add(desc)
                    }
                }
            }
            val atTarget =
                if (t.key == ElderGuard.ACTION_WX_SCAN) {
                    ElderQrUiLogic.isWeChatScanPage(texts, clickableLabels)
                } else {
                    ElderQrUiLogic.isAtTarget(t.key, texts)
                }
            if (atTarget) {
                finish(ElderQrUiLogic.successMessage(t.key))
                return
            }
            if (ElderQrUiLogic.isPayCode(t.key)) {
                // v0.15.33：付款码已通过启动参数 / scheme 直达，无障碍只负责监看与提示：
                // 不自动点按收付款页、支付确认等任何按钮；参数在个别版本失效时提示老人手动进入。
                if (now - t.lastNoStepLogAt >= 4_000L) {
                    t.lastNoStepLogAt = now
                    val sample =
                        texts
                            .asSequence()
                            .map { it.replace("\n", " ").take(18) }
                            .distinct()
                            .take(24)
                            .joinToString("|")
                    ElderLog.log(
                        service.applicationContext,
                        "QR",
                        "等待付款码页 窗口=${roots.size} 文案=[$sample] key=${t.key}",
                    )
                }
                if (now - t.startedAt > 8_000L && now - t.lastWaitHintAt >= 4_000L) {
                    t.lastWaitHintAt = now
                    hint("付款码还没自动打开，请手动点${appLabel}的「收付款」", 3_500L)
                }
                return
            }
            if (t.key == ElderGuard.ACTION_WX_SCAN) {
                tickWxScan(t, nodes, texts, clickableLabels, now, w, h)
                return
            }
            if (t.phase >= ElderQrUiLogic.stepCount(t.key)) {
                if (now - t.phaseStartedAt > 3_000L) finish(ElderQrUiLogic.successMessage(t.key))
                return
            }
            val step = ElderQrUiLogic.chooseStep(t.key, t.phase, labels)
            if (step != null) {
                val target =
                    nodes
                        .filter { n ->
                            WeChatUiLogic.matchesExact(
                                n.text?.toString(),
                                n.contentDescription?.toString(),
                                listOf(step),
                            ) && isQrNodeUsable(n, w, h)
                        }
                        .minByOrNull { service.boundsOf(it).top }
                if (target != null && now - t.lastClickAt >= 1_000L) {
                    val sig = "qr:$step:${service.boundsOf(target).toShortString()}"
                    t.sameClickCount = if (sig == t.lastClickSig) t.sameClickCount + 1 else 1
                    t.lastClickSig = sig
                    if (t.sameClickCount >= 3) {
                        finish("没能自动打开「${step}」，请在${appLabel}里手动点一下")
                        return
                    }
                    val ok = service.clickNodeOrParent(target)
                    t.lastClickAt = now
                    if (ok) {
                        t.phase = ElderQrUiLogic.phaseAfterClick(t.key, t.phase, step)
                        t.phaseStartedAt = now
                        ElderLog.log(
                            service.applicationContext,
                            "QR",
                            "点「${step}」成功 → 阶段${t.phase}/${ElderQrUiLogic.stepCount(t.key)} key=${t.key}",
                        )
                        if (t.phase >= ElderQrUiLogic.stepCount(t.key)) {
                            tickers.postOnce(AccessibilityTickerScheduler.QR_FINISH_DELAY, 900L) {
                                if (qrTask === t) finish(ElderQrUiLogic.successMessage(t.key))
                            }
                        }
                    }
                }
                return
            }
            // 找不到当前步骤：每 4 秒记一次诊断，方便从运行日志看当时界面有哪些文案（含加载页到首页的变化）
            if (now - t.lastNoStepLogAt >= 4_000L) {
                t.lastNoStepLogAt = now
                val sample =
                    texts
                        .asSequence()
                        .map { it.replace("\n", " ").take(18) }
                        .distinct()
                        .take(24)
                        .joinToString("|")
                ElderLog.log(
                    service.applicationContext,
                    "QR",
                    "未找到阶段${t.phase}候选(${ElderQrUiLogic.stepCandidates(t.key, t.phase).joinToString("/")}) " +
                        "窗口=${roots.size} 文案=[$sample] key=${t.key}",
                )
            }
            // 微信冷启动时可能先停在启动/加载页（只有 progressBar、更多信息 等极少文字），继续等并给老人明确反馈
            val loadingLike =
                texts.size <= 4 || texts.any { it.equals("progressBar", ignoreCase = true) }
            if (
                loadingLike && now - t.phaseStartedAt > 2_200L && now - t.lastWaitHintAt >= 3_500L
            ) {
                t.lastWaitHintAt = now
                hint("${appLabel}正在加载，请稍等…", 3_500L)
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

    private fun tickWxScan(
        t: QrTask,
        nodes: List<AccessibilityNodeInfo>,
        texts: List<String>,
        clickableLabels: Set<String>,
        now: Long,
        w: Int,
        h: Int,
    ) {
        val rawScanCandidates =
            nodes.filter { n ->
                WeChatUiLogic.matchesExact(
                    n.text?.toString(),
                    n.contentDescription?.toString(),
                    listOf("扫一扫"),
                ) &&
                    isQrNodeUsable(n, w, h) &&
                    service.boundsOf(n).let { b ->
                        ElderQrUiLogic.isPlusMenuItemBounds(b.left, b.top, b.right, b.bottom, w, h)
                    }
            }
        // 「+」弹窗菜单里文字排在图标右侧（通常 left > 0.4w）；底层「发现」列表的文字靠左（left ≈ 0.14w），据此优先选弹窗项
        val scanMenuCandidates =
            rawScanCandidates
                .filter { service.boundsOf(it).left >= w * 0.40f }
                .sortedBy { service.boundsOf(it).top } +
                rawScanCandidates
                    .filter { service.boundsOf(it).left < w * 0.40f }
                    .sortedBy { service.boundsOf(it).top }

        val menuOpen =
            ElderQrUiLogic.isWxPlusMenuOpen(clickableLabels) ||
                (ElderQrUiLogic.isWxPlusMenuOpen(nodes.mapNotNull { it.text?.toString() }) &&
                    scanMenuCandidates.isNotEmpty())

        // 1) 「+」菜单已展开（或正处于点完「扫一扫」但菜单又弹出的状态）：只点菜单区域内的「扫一扫」
        if (menuOpen) {
            if (now - t.lastClickAt < 1_500L) return
            if (t.confirmClicks >= 4) {
                if (now - t.lastWaitHintAt >= 4_000L) {
                    t.lastWaitHintAt = now
                    hint("菜单已打开，请手动点一下「扫一扫」", 3_500L)
                }
                return
            }
            val target =
                scanMenuCandidates.firstOrNull()
                    ?: nodes
                        .filter { n ->
                            // 个别大屏/平板菜单略靠下时的兜底：菜单已确认展开，放宽到上半屏 0.68 以内
                            WeChatUiLogic.matchesExact(
                                n.text?.toString(),
                                n.contentDescription?.toString(),
                                listOf("扫一扫"),
                            ) && isQrNodeUsable(n, w, h) && service.boundsOf(n).top < h * 0.68
                        }
                        .minByOrNull { service.boundsOf(it).top }
            if (target != null) {
                val rect = service.boundsOf(target)
                val ok = qrTapClick(target)
                t.lastClickAt = now
                t.phase = 2
                t.phaseStartedAt = now
                t.confirmClicks++
                ElderLog.log(
                    service.applicationContext,
                    "QR",
                    "菜单内手势点「扫一扫」ok=$ok 第${t.confirmClicks}次 rect=$rect",
                )
                hint("正在打开扫一扫…", 2_500L)
            } else {
                ElderLog.log(service.applicationContext, "QR", "已识别「+」菜单但未找到「扫一扫」节点")
                hint("请在弹出的菜单里手动点「扫一扫」", 3_000L)
            }
            return
        }

        // 2) 已点过「扫一扫」，菜单关闭但取景页特征尚未出现：给页面加载留 5 秒，再有限重试
        if (t.phase == 2) {
            if (now - t.phaseStartedAt < 5_000L) return
            if (t.restartCount < 2) {
                t.restartCount++
                t.phase = 0
                t.phaseStartedAt = now
                ElderLog.log(
                    service.applicationContext,
                    "QR",
                    "点「扫一扫」后 5 秒仍未进取景页，重新开始第${t.restartCount}次",
                )
                hint("扫一扫还没打开，再试一次…", 2_500L)
            } else {
                finish("还没打开微信扫一扫，请在微信里手动点右上角「+ → 扫一扫」（详情见运行日志 QR）")
            }
            return
        }

        val mainTabs = service.countMainTabs(nodes, h)
        val onMainTabs = mainTabs >= 2
        if (onMainTabs) {
            t.noMainSince = 0L
            t.backCount = 0
            if (now - t.lastClickAt < 1_200L) return

            val plusNamed =
                nodes.filter { n ->
                    WeChatUiLogic.matchesExact(
                        n.text?.toString(),
                        n.contentDescription?.toString(),
                        WX_HOME_PLUS_LABELS,
                    ) &&
                        isQrNodeUsable(n, w, h) &&
                        !service.isEditableNode(n) &&
                        service.boundsOf(n).let { b ->
                            ElderQrUiLogic.isTopRightPlusBounds(
                                b.left,
                                b.top,
                                b.right,
                                b.bottom,
                                w,
                                h,
                            )
                        }
                }
            // 图标字体无 contentDescription 的「+」兜底：同右上角区域里最靠右的可点按钮
            val plusFallback =
                nodes.filter { n ->
                    !service.isEditableNode(n) &&
                        isQrNodeUsable(n, w, h) &&
                        service.boundsOf(n).let { b ->
                            ElderQrUiLogic.isTopRightPlusBounds(
                                b.left,
                                b.top,
                                b.right,
                                b.bottom,
                                w,
                                h,
                            )
                        }
                }
            val plus =
                (plusNamed.ifEmpty { plusFallback }).maxByOrNull { service.boundsOf(it).right }
            if (plus != null && t.plusClickCount < 5) {
                val rect = service.boundsOf(plus)
                val ok = qrTapClick(plus)
                t.lastClickAt = now
                t.plusClickCount++
                ElderLog.log(
                    service.applicationContext,
                    "QR",
                    "主界面点右上角「+」 ok=$ok 第${t.plusClickCount}次 named=${plusNamed.isNotEmpty()} rect=$rect",
                )
                hint("正在点微信右上角「+」…", 2_000L)
                return
            }

            // 兜底：发现页正文里的「扫一扫」入口（要求不在底部 tab 栏）
            val discoverScan =
                nodes
                    .filter { n ->
                        WeChatUiLogic.matchesExact(
                            n.text?.toString(),
                            n.contentDescription?.toString(),
                            listOf("扫一扫"),
                        ) &&
                            isQrNodeUsable(n, w, h) &&
                            service.boundsOf(n).top in ((h * 0.15f).toInt()..(h * 0.75f).toInt())
                    }
                    .minByOrNull { service.boundsOf(it).top }
            if (discoverScan != null && now - t.phaseStartedAt > 3_000L) {
                val ok = qrTapClick(discoverScan)
                t.lastClickAt = now
                t.phase = 2
                t.phaseStartedAt = now
                t.confirmClicks++
                ElderLog.log(
                    service.applicationContext,
                    "QR",
                    "兜底点页面「扫一扫」入口 ok=$ok rect=${service.boundsOf(discoverScan)}",
                )
                hint("正在打开扫一扫…", 2_500L)
                return
            }

            if (now - t.phaseStartedAt > 12_000L || t.plusClickCount >= 5) {
                finish("没找到微信右上角「+」，请手动点微信右上角「+」再点「扫一扫」")
            } else if (now - t.lastNoStepLogAt >= 4_000L) {
                t.lastNoStepLogAt = now
                val sample =
                    texts
                        .asSequence()
                        .map { it.replace("\n", " ").take(18) }
                        .distinct()
                        .take(24)
                        .joinToString("|")
                ElderLog.log(
                    service.applicationContext,
                    "QR",
                    "主界面未找到可点的右上角「+」(plusClicks=${t.plusClickCount}) 文案=[$sample]",
                )
            }
            return
        }

        // 3) 不在微信主界面（聊天会话、公众号文章、小程序、搜索页等）：安全退回主界面，绝不乱点页面里的同名文字
        val loadingLike =
            texts.size <= 4 || texts.any { it.equals("progressBar", ignoreCase = true) }
        if (loadingLike && now - t.phaseStartedAt < 12_000L) {
            if (now - t.phaseStartedAt > 2_200L && now - t.lastWaitHintAt >= 3_500L) {
                t.lastWaitHintAt = now
                hint("微信正在加载，请稍等…", 3_500L)
            }
            return
        }
        if (now - t.lastClickAt < 1_500L) return
        if (t.noMainSince == 0L) {
            t.noMainSince = now
            ElderLog.log(
                service.applicationContext,
                "QR",
                "不在微信主界面（tabs=$mainTabs，可能在聊天/文章/小程序），准备安全退回首页",
            )
            hint("正在退回微信首页…", 2_500L)
            return
        }
        if (now - t.noMainSince < 1_500L) return

        if (t.backCount >= 5) {
            if (now - t.noMainSince > 8_000L) {
                finish("微信当前页面打不开扫一扫，请先手动退回微信首页后再点磁贴")
            }
            return
        }

        val backBtn = service.findBackButton(nodes, h)
        if (backBtn != null) {
            val ok = service.clickNodeOrParent(backBtn)
            t.lastClickAt = now
            t.lastBackAt = now
            t.backCount++
            t.noMainSince = now
            ElderLog.log(service.applicationContext, "QR", "点微信页面左上角「返回」ok=$ok 第${t.backCount}次")
            hint("正在返回微信首页…", 2_000L)
        } else if (now - t.lastBackAt >= 2_500L) {
            // 页面自带返回按钮没被无障碍暴露时才按系统返回；仅未退出微信二级页前使用，上限 5 次
            val ok =
                try {
                    service.performGlobalAction(
                        android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
                    )
                    true
                } catch (_: Throwable) {
                    false
                }
            t.lastBackAt = now
            t.lastClickAt = now
            t.backCount++
            t.noMainSince = now
            ElderLog.log(
                service.applicationContext,
                "QR",
                "页面无返回按钮，执行一次系统返回 ok=$ok 第${t.backCount}次",
            )
        }
    }
}
