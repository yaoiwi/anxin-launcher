package io.github.yaoiwi.anxinlauncher

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo

/**
 * v1.1.3：微信呼叫任务「点 + 与通话菜单」阶段（从 WxCallAccessibilityService 拆出）。 作为 [WxCallTaskRunner]
 * 的扩展函数，通话已建立即停手，绝不点挂断或接听。
 */
internal fun WxCallTaskRunner.tickMenu(
    t: WxCallTaskRunner.Task,
    nodes: List<AccessibilityNodeInfo>,
    texts: List<String>,
    now: Long,
    weChatWindows: Int,
) {
    val h = service.resources.displayMetrics.heightPixels
    // 通话已建立/呼叫中：立即停手，把挂断/接听完全留给老人
    if (t.clickedCallEntry && WeChatUiLogic.isInCall(texts)) {
        try {
            service.startWxReturnWatch()
        } catch (_: Throwable) {}
        // v0.8.0：记录最近一次成功进入拨出页的时间（设置页状态与自检展示用）
        try {
            ElderPrefs(service.applicationContext).wxLastSuccessAtMs = System.currentTimeMillis()
        } catch (_: Throwable) {}
        finish(
            if (t.mode.isVoice) "正在呼叫「${t.name}」（微信语音），请留意接听提醒"
            else "正在呼叫「${t.name}」（微信视频），请留意接听提醒",
            longToast = false,
        )
        return
    }

    // 只把「可点击控件」上的文案当作菜单候选项，避免聊天记录里恰好有「语音通话」四个字被误判成菜单
    val menuLabels = HashSet<String>()
    for (n in nodes) {
        val text = n.text?.toString()?.trim()
        val desc = n.contentDescription?.toString()?.trim()
        if (text.isNullOrEmpty() && desc.isNullOrEmpty()) continue
        if (!service.hasClickableSelfOrParent(n)) continue
        if (!text.isNullOrEmpty()) menuLabels.add(text)
        if (!desc.isNullOrEmpty()) menuLabels.add(desc)
    }
    val menuLabel =
        WeChatUiLogic.chooseCallMenuLabel(menuLabels, t.mode.isVoice, t.openedVideoEntry)
    // v0.7.6：标签集合没变时最多每 2 秒写一行，避免 500ms 一条把运行日志刷满
    val menuSig = "${menuLabels.sorted().take(20)}|${t.openedVideoEntry}|${t.clickedCallEntry}"
    if (menuSig != t.lastMenuDiagSig || now - t.lastMenuDiagAt >= 2_000L) {
        t.lastMenuDiagSig = menuSig
        t.lastMenuDiagAt = now
        ElderLog.log(
            service.applicationContext,
            "WX",
            "菜单页(窗口=$weChatWindows): 可点标签=${menuLabels.take(20)} 已展开视频=${t.openedVideoEntry} " +
                "已点通话=${t.clickedCallEntry} 选择=$menuLabel",
        )
    }
    if (menuLabel != null) {
        if (now - t.lastClickAt < 1_100L) return
        // v0.7.4：候选 = 满足条件的全部同名项，先排除「上一次点过的同一位置」再取最靠上的。
        // 二级弹层出现后旧面板里的同名项还在原位置，资格被排除；新弹层里的项才会被选中。
        val all =
            nodes.filter { n ->
                WeChatUiLogic.matchesExact(
                    n.text?.toString(),
                    n.contentDescription?.toString(),
                    listOf(menuLabel),
                ) &&
                    service.boundsOf(n).let {
                        it.top > h * 0.12 && it.height() in 1..700 && it.width() > 0
                    } &&
                    service.hasClickableSelfOrParent(n)
            }
        val freshKeys =
            WeChatUiLogic.filterFreshMenuTargets(
                    all.map {
                        WeChatUiLogic.MenuTarget(menuLabel, service.boundsOf(it).toShortString())
                    },
                    t.lastMenuLabel,
                    t.lastMenuRectKey,
                )
                .map { it.label to it.rectKey }
                .toSet()
        val target =
            all.filter { (menuLabel to service.boundsOf(it).toShortString()) in freshKeys }
                .minByOrNull { service.boundsOf(it).top }
        // 有同名项但全部是上次点过的旧位置：等二级弹层/页面变化，超时则走恢复流程
        val staleOnly = target == null && all.isNotEmpty()

        if (target != null) {
            val rect = service.boundsOf(target)
            val sig = "menu:$menuLabel:${rect.toShortString()}"
            t.sameClickCount = if (sig == t.lastClickRect) t.sameClickCount + 1 else 1
            t.lastClickRect = sig
            if (t.sameClickCount >= 4) {
                recoverFromStuck(t, nodes)
                return
            }
            val clicked = service.clickNodeOrParent(target)
            ElderLog.log(
                service.applicationContext,
                "WX",
                "点菜单「$menuLabel」${if (clicked) "成功" else "失败"} 第${t.sameClickCount}次 " +
                    "rect=${rect.toShortString()} 旧位置已排除=${t.lastMenuRectKey ?: "-"}",
            )
            if (clicked) {
                t.lastClickAt = now
                t.lastMenuLabel = menuLabel
                t.lastMenuRectKey = rect.toShortString()
                if (menuLabel == "视频通话" && t.mode.isVoice) {
                    // 语音模式下先点「视频通话」只是展开二级弹层，还没真正拨出；此时不启用呼叫页判定
                    t.openedVideoEntry = true
                    hint("正在选择「语音通话」…", 2_200L)
                } else {
                    t.clickedCallEntry = true
                    hint("正在点「$menuLabel」…", 2_200L)
                }
                return
            }
        } else if (staleOnly) {
            // v0.7.6：上次 ACTION_CLICK 返回成功，但界面完全没变化（没有二级弹层 / 没进呼叫页）。
            // 个别微信控件会「假成功」，这里改成手势在旧位置补点一次再等 2.6 秒。
            if (!t.lastMenuClickByGesture && now - t.lastClickAt >= 1_200L) {
                val retry = all.minByOrNull { service.boundsOf(it).top }
                if (retry != null) {
                    val rect = service.boundsOf(retry)
                    val ok = service.tapCenter(rect)
                    t.lastMenuClickByGesture = true
                    t.lastClickAt = now
                    ElderLog.log(
                        service.applicationContext,
                        "WX",
                        "菜单「$menuLabel」点了界面无变化，改手势补点一次 ${if (ok) "已派发" else "失败"} " +
                            "rect=${rect.toShortString()}",
                    )
                    hint("正在再点一次「$menuLabel」…", 2_000L)
                    return
                }
            }
            if (now - t.lastClickAt > 2_600L) {
                ElderLog.log(
                    service.applicationContext,
                    "WX",
                    "菜单只有已点过的旧项(label=$menuLabel)，没有新弹层，进入恢复",
                )
                recoverFromStuck(t, nodes)
                return
            }
        }
    }

    // 附件面板是否已展开：只统计屏幕中下部的提示词，避免聊天记录里出现「相册」「转账」误判
    val lowerLabels = HashSet<String>()
    for (n in nodes) {
        if (service.boundsOf(n).top < h * 0.35) continue
        n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { lowerLabels.add(it) }
        n.contentDescription
            ?.toString()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { lowerLabels.add(it) }
    }
    val panelOpen = WeChatUiLogic.isAttachPanelOpen(lowerLabels)

    // 面板没打开：再试一次聊天页右下角「+」（等过面板动画）。
    // v0.7.6：进入菜单阶段前已点过一次「+」，这里最多再试 2 次；首次用无障碍点击，第 2 次改用手势点
    // （个别微信版本 ACTION_CLICK 返回成功但界面无反应），仍打不开就明确结束，不再「恢复→回聊天页→再点」
    // 地循环，避免一直重复「正在打开聊天菜单…」。
    if (!panelOpen && now - t.phaseStartedAt > 1_800L && now - t.lastClickAt >= 1_800L) {
        if (t.menuOpenAttempts >= 3) {
            finish(
                "微信聊天菜单没能打开，请手动点聊天页右下角的「+」，再选「" + (if (t.mode.isVoice) "语音通话" else "视频通话") + "」",
                isCallFailure = true,
            )
            return
        }
        val dm = service.resources.displayMetrics
        val attachBtn =
            service.findAttachButton(nodes, h)
                ?: service.findAttachFallback(nodes, h, dm.widthPixels)
        val byGesture = t.menuOpenAttempts >= 2 && attachBtn != null
        val plusClicked =
            when {
                attachBtn == null -> false
                byGesture -> service.tapCenter(service.boundsOf(attachBtn))
                else -> service.clickNodeOrParent(attachBtn)
            }
        ElderLog.log(
            service.applicationContext,
            "WX",
            "附件面板未展开，${if (byGesture) "手势" else "按钮"}重点「+」${if (plusClicked) "成功" else "失败"} " +
                "第${t.menuOpenAttempts + 1}次 窗口=$weChatWindows rect=${attachBtn?.let { service.boundsOf(it).toShortString() } ?: "未找到"}",
        )
        t.menuOpenAttempts++
        t.lastClickAt = now
        t.phaseStartedAt = now
        if (plusClicked) {
            // 面板重新打开：新面板的菜单位置可以与之前相同，清掉「已点旧位置」标记
            t.lastMenuLabel = null
            t.lastMenuRectKey = null
            t.lastMenuClickByGesture = false
            hint("正在打开聊天菜单…", 2_000L)
        }
        return
    }

    // 新版菜单里先点了「视频通话」但二级弹层迟迟没出现「语音通话」
    if (t.openedVideoEntry && now - t.lastClickAt > 2_800L) {
        recoverFromStuck(t, nodes)
    }
}

internal fun WxCallTaskRunner.recoverFromStuck(
    t: WxCallTaskRunner.Task,
    nodes: List<AccessibilityNodeInfo>,
) {
    if (t.recoveryCount >= 2) {
        finish("没找到「${t.name}」的${t.mode.label}按钮，请手动点微信「+」选择", isCallFailure = true)
        return
    }
    t.recoveryCount++
    val h = service.resources.displayMetrics.heightPixels
    val atHome = service.countMainTabs(nodes, h) >= 2
    val inChat =
        nodes.any { n -> service.isEditableNode(n) && service.boundsOf(n).top > h * 0.5 } ||
            service.findAttachButton(nodes, h) != null ||
            nodes.any { n ->
                WeChatUiLogic.isAttachButton(
                    n.text?.toString(),
                    n.contentDescription?.toString(),
                ) ||
                    WeChatUiLogic.matchesExact(
                        n.text?.toString(),
                        n.contentDescription?.toString(),
                        listOf("视频通话", "语音通话", "语音聊天", "视频聊天"),
                    )
            }
    if (!atHome && inChat) {
        ElderLog.log(
            service.applicationContext,
            "WX",
            "菜单操作无反应，按一次系统返回收起面板/回聊天页（第${t.recoveryCount}次）",
        )
        service.performGlobalAction(
            android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
        )
    } else {
        // 无法确认仍在聊天页：绝不按系统返回，避免把微信整个退出
        ElderLog.log(
            service.applicationContext,
            "WX",
            "菜单操作无反应，但无法确认仍在聊天页(atHome=$atHome inChat=$inChat)，不按返回",
        )
    }
    t.openedVideoEntry = false
    t.phase = WxCallTaskRunner.PHASE_FIND_CONTACT
    t.clickedContactsTab = true
    t.lastClickRect = ""
    t.sameClickCount = 0
    t.lastSearchQuery = ""
    t.clickedCallEntry = false
    t.inputAttempts = 0
    t.menuOpenAttempts = 0
    t.lastMenuLabel = null
    t.lastMenuRectKey = null
    t.lastMenuClickByGesture = false
    t.lastMenuDiagSig = ""
    t.clickedContactAt = 0L
    t.searchSubmitClickCount = 0
    t.lastSearchSubmitAt = 0L
    t.focusClickCount = 0
    t.phaseStartedAt = SystemClock.uptimeMillis()
    t.lastClickAt = t.phaseStartedAt
}
