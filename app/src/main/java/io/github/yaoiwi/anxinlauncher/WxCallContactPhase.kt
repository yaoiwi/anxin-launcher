package io.github.yaoiwi.anxinlauncher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo

/**
 * v1.1.3：微信呼叫任务「找联系人并进入聊天」阶段（从 WxCallAccessibilityService 拆出）。 作为 [WxCallTaskRunner] 的扩展函数，直接复用其
 * Task 状态与安全边界（绝不点挂断/取消/接听）。
 */
internal fun WxCallTaskRunner.tickFindContact(
    t: WxCallTaskRunner.Task,
    nodes: List<AccessibilityNodeInfo>,
    texts: List<String>,
    now: Long,
) {
    val dm = service.resources.displayMetrics
    val h = dm.heightPixels
    val w = dm.widthPixels
    val name = t.name

    val attachBtn = service.findAttachButton(nodes, h)
    val searchEntry = service.findSearchEntry(nodes, h)
    val titleMatch =
        nodes.any { n ->
            !service.isEditableNode(n) &&
                WeChatUiLogic.matchesChatTitle(n.text?.toString(), name) &&
                service.boundsOf(n).let {
                    it.top < h * 0.22 && it.height() in 1..360 && it.width() > 0
                }
        }
    val bottomEditable =
        nodes.any { n ->
            service.isEditableNode(n) &&
                service.boundsOf(n).let { it.top > h * 0.5 && it.height() > 0 }
        }
    val chatTools =
        bottomEditable || attachBtn != null || texts.any { s -> s == "发送" || s.contains("按住") }
    val mainTabCount = service.countMainTabs(nodes, h)
    val onMainTabs =
        mainTabCount >= 2 ||
            (mainTabCount >= 1 && searchEntry != null) ||
            (mainTabCount == 0 && searchEntry != null && !titleMatch && !bottomEditable)
    val justOpenedChat = t.clickedContactAt > 0L && now - t.clickedContactAt < 5_000L

    // 1) 已在目标聊天页：点右下角「+」打开通话菜单。
    //    刚点过联系人且页面出现底部输入框时也视为已进入聊天，避免个别版本取不到标题节点时直接放弃。
    if ((titleMatch && chatTools) || (justOpenedChat && bottomEditable && !onMainTabs)) {
        // v1.2.0：留言模式不点「+」也不点发送，直接把话术预填进聊天输入框，由长辈自己点「发送」
        if (t.mode == WeChatCallMode.MESSAGE) {
            tickMessageInChat(t, nodes, h, now)
            return
        }
        t.noMainSince = 0L
        t.backCount = 0
        if (now - t.lastClickAt < 800L) return
        val plus = attachBtn ?: service.findAttachFallback(nodes, h, w)
        val ok = plus != null && service.clickNodeOrParent(plus)
        ElderLog.log(
            service.applicationContext,
            "WX",
            "确认聊天页(title=$titleMatch justOpened=$justOpenedChat) 点「+」${if (ok) "成功" else "失败"} " +
                "rect=${plus?.let { service.boundsOf(it).toShortString() } ?: "未找到"}",
        )
        if (ok) {
            t.lastClickAt = now
            t.phase = WxCallTaskRunner.PHASE_MENU
            t.phaseStartedAt = now
            t.lastClickRect = ""
            t.sameClickCount = 0
            t.clickedCallEntry = false
            t.openedVideoEntry = false
            t.lastSearchQuery = ""
            t.inputAttempts = 0
            t.menuOpenAttempts = 1
            t.lastMenuLabel = null
            t.lastMenuRectKey = null
            t.lastMenuClickByGesture = false
            t.lastMenuDiagSig = ""
            t.clickedContactAt = 0L
            t.searchSubmitClickCount = 0
            t.lastSearchSubmitAt = 0L
            t.focusClickCount = 0
            hint("已进入「$name」的聊天，正在打开通话菜单", 2_200L)
        }
        return
    }

    // 1.5) v0.7.5：有些微信版本点搜索结果会先打开「联系人资料页」（有「发消息」「音视频通话」）。
    //      确认页顶标题就是目标后，直接点「音视频通话 / 语音通话 / 视频通话」，同样进入菜单阶段。
    if (!onMainTabs && !bottomEditable && texts.any { WeChatUiLogic.normalizeLabel(it) == "发消息" }) {
        val profileTitle =
            nodes.any { n ->
                !service.isEditableNode(n) &&
                    WeChatUiLogic.matchesChatTitle(n.text?.toString(), name) &&
                    service.boundsOf(n).let {
                        it.top < h * 0.25 && it.height() in 1..360 && it.width() > 0
                    }
            }
        if (profileTitle) {
            // v1.2.0：留言模式在资料页点「发消息」进聊天；通话模式照旧点通话入口
            val directLabels =
                when (t.mode) {
                    WeChatCallMode.MESSAGE -> listOf("发消息")
                    WeChatCallMode.VOICE -> listOf("语音通话")
                    WeChatCallMode.VIDEO -> listOf("视频通话")
                }
            val direct =
                nodes
                    .filter { n ->
                        WeChatUiLogic.matchesExact(
                            n.text?.toString(),
                            n.contentDescription?.toString(),
                            directLabels,
                        ) &&
                            service.boundsOf(n).let {
                                it.top > h * 0.25 && it.height() in 1..400 && it.width() > 0
                            } &&
                            service.hasClickableSelfOrParent(n)
                    }
                    .minByOrNull { service.boundsOf(it).top }
            val anyCall =
                if (t.mode == WeChatCallMode.MESSAGE) {
                    null
                } else {
                    nodes
                        .filter { n ->
                            WeChatUiLogic.matchesExact(
                                n.text?.toString(),
                                n.contentDescription?.toString(),
                                listOf("音视频通话"),
                            ) &&
                                service.boundsOf(n).let {
                                    it.top > h * 0.25 && it.height() in 1..400 && it.width() > 0
                                } &&
                                service.hasClickableSelfOrParent(n)
                        }
                        .minByOrNull { service.boundsOf(it).top }
                }
            val target = direct ?: anyCall
            if (target != null && now - t.lastClickAt >= 900L) {
                val ok = service.clickNodeOrParent(target)
                val label = if (target === direct) directLabels.first() else "音视频通话"
                ElderLog.log(
                    service.applicationContext,
                    "WX",
                    "联系人资料页点「$label」${if (ok) "成功" else "失败"} rect=${service.boundsOf(target).toShortString()}",
                )
                if (ok) {
                    t.lastClickAt = now
                    t.noMainSince = 0L
                    t.phase = WxCallTaskRunner.PHASE_MENU
                    t.phaseStartedAt = now
                    t.sameClickCount = 0
                    t.lastClickRect = ""
                    t.lastMenuLabel = null
                    t.lastMenuRectKey = null
                    t.lastMenuClickByGesture = false
                    t.lastMenuDiagSig = ""
                    t.menuOpenAttempts = 1
                    t.openedVideoEntry = false
                    t.clickedCallEntry = direct != null
                    hint("正在点「$label」…", 2_200L)
                }
                return
            }
        }
    }

    // 2) 顶部搜索框：写入目标名字（底部聊天输入框不算搜索框，避免把名字打进聊天）
    val searchEditable =
        nodes
            .filter { n ->
                service.isEditableNode(n) &&
                    service.boundsOf(n).let {
                        it.top < h * 0.35 && it.height() > 0 && it.width() > 0
                    }
            }
            .minByOrNull { service.boundsOf(it).top }
    if (searchEditable != null) {
        t.noMainSince = 0L
        t.backCount = 0
        val current = searchEditable.text?.toString()?.trim().orEmpty()
        if (current != name) {
            if (t.lastSearchQuery == name && now - t.lastSearchAt < 1_600L) return
            if (t.inputAttempts >= 12) {
                finish("没能在微信搜索框输入「$name」，请手动在微信里搜索并拨号", isCallFailure = true)
                return
            }
            // 先让搜索框拿到焦点：单独一次点击后等下一轮再写，避免刚点开就写入失败；
            // 个别微信版本不回报 isFocused，所以最多补点 2 次后照样尝试写入。
            val focused =
                searchEditable.isFocused ||
                    runCatching { searchEditable.performAction(AccessibilityNodeInfo.ACTION_FOCUS) }
                        .getOrDefault(false)
            if (!focused && t.focusClickCount < 2 && now - t.lastClickAt >= 900L) {
                t.focusClickCount++
                t.lastClickAt = now
                val clickOk = service.clickNodeOrParent(searchEditable)
                ElderLog.log(
                    service.applicationContext,
                    "WX",
                    "搜索框未聚焦，先点击聚焦第${t.focusClickCount}次 ${if (clickOk) "成功" else "失败"} " +
                        "rect=${service.boundsOf(searchEditable).toShortString()}",
                )
                return
            }
            if (now - t.lastClickAt >= 400L) {
                val ok = setNodeText(searchEditable, name)
                t.lastClickAt = now
                t.inputAttempts++
                ElderLog.log(
                    service.applicationContext,
                    "WX",
                    "搜索框写入第${t.inputAttempts}次: " +
                        "当前='${if (current.isEmpty()) "" else ElderLog.maskName(current)}' " +
                        "目标='${ElderLog.maskName(name)}' focused=$focused 结果=$ok " +
                        "rect=${service.boundsOf(searchEditable).toShortString()}",
                )
                if (ok) {
                    t.lastSearchQuery = name
                    t.lastSearchAt = now
                    t.searchEntryClicks = 0
                    t.backCount = 0
                    t.searchSubmitClickCount = 0
                    t.lastSearchSubmitAt = 0L
                    hint("正在微信里搜索「$name」", 2_200L)
                    return
                }
                // ACTION_SET_TEXT 明确失败时，退一步用剪贴板粘贴到已聚焦的搜索框
                val pasted = pasteText(searchEditable, name)
                ElderLog.log(
                    service.applicationContext,
                    "WX",
                    "搜索框 ACTION_SET_TEXT 失败，尝试粘贴结果=$pasted",
                )
                if (pasted) {
                    t.lastSearchQuery = name
                    t.lastSearchAt = now
                    hint("正在微信里搜索「$name」", 2_200L)
                }
            }
            return
        }
        t.focusClickCount = 0
        if (t.lastSearchQuery != name) {
            t.lastSearchQuery = name
            t.lastSearchAt = now
            t.inputAttempts = 0
            t.searchSubmitClickCount = 0
            t.lastSearchSubmitAt = 0L
            ElderLog.log(
                service.applicationContext,
                "WX",
                "搜索框已有目标名字「${ElderLog.maskName(name)}」，开始等待搜索结果",
            )
            hint("正在微信里搜索「$name」", 2_200L)
        }
        if (now - t.lastSearchAt < 800L) return
    }

    // 3) 搜索不到：界面出现无结果提示，或搜索 13 秒仍没有可点联系人
    //    （先给结果页留足渲染时间；点过「搜索「名字」」提交项后从点击时刻重新计时）
    val rows = service.findContactRows(nodes, name, h)
    val rowPick = service.pickContactRow(rows, nodes, h, useSections = searchEditable != null)
    val waitedSinceSearch = now - maxOf(t.lastSearchAt, t.lastSearchSubmitAt)
    val noResultHint = WeChatUiLogic.hasNoResultHint(texts)
    if (searchEditable != null && t.lastSearchQuery == name && waitedSinceSearch > 1_500L) {
        if (noResultHint || waitedSinceSearch > 13_000L) {
            if (switchToAlternateName(t, now)) return
            finish("微信里没找到「$name」，请子女在「管理家人」里填对微信备注名", isCallFailure = true)
            return
        }
    }

    // 3.5) v0.7.5：部分微信版本输入名字后只显示「搜索「名字」」入口，需点一下才出完整结果列表。
    //      还没找到可点的联系人（含「只在聊天记录分区里」的情况）时补点，最多 2 次；无结果提示时不点。
    if (
        searchEditable != null &&
            t.lastSearchQuery == name &&
            rowPick?.node == null &&
            !noResultHint &&
            waitedSinceSearch in 1_800L..8_000L &&
            t.searchSubmitClickCount < 2 &&
            now - t.lastSearchSubmitAt >= 2_200L
    ) {
        val submit =
            nodes
                .filter { n ->
                    !service.isEditableNode(n) &&
                        (WeChatUiLogic.isSearchSubmitLabel(n.text?.toString(), name) ||
                            WeChatUiLogic.isSearchSubmitLabel(
                                n.contentDescription?.toString(),
                                name,
                            )) &&
                        service.boundsOf(n).let {
                            it.top < h * 0.55 && it.height() in 1..400 && it.width() > 0
                        } &&
                        service.hasClickableSelfOrParent(n)
                }
                .minByOrNull { service.boundsOf(it).top }
        if (submit != null) {
            val ok = service.clickNodeOrParent(submit)
            t.searchSubmitClickCount++
            t.lastSearchSubmitAt = now
            t.lastClickAt = now
            ElderLog.log(
                service.applicationContext,
                "WX",
                "点搜索页提交项「${(submit.text ?: submit.contentDescription)?.toString()?.take(24)}」" +
                    "${if (ok) "成功" else "失败"} rect=${service.boundsOf(submit).toShortString()}",
            )
            if (ok) {
                hint("正在打开微信搜索结果…", 2_000L)
                return
            }
        }
    }

    // 4) 会话列表 / 搜索结果 / 通讯录里点目标联系人（同名时取最靠上的那行）
    //    v0.7.4：在搜索结果页按分区挑——优先「联系人」分区；同名项只在「聊天记录/群聊」等
    //    分区里时（联系人里根本没这个人）不点，避免拨错人。
    if (rowPick?.blocked == true) {
        // 刚搜出来（或刚点过搜索提交项）可能还在陆续渲染，等稳定后再判定「只有非联系人分区」
        val settle = if (t.searchSubmitClickCount > 0) 3_000L else 1_500L
        if (waitedSinceSearch < settle) return
        if (switchToAlternateName(t, now)) return
        finish("微信联系人里没找到「$name」（同名只在聊天记录里），请子女核对「管理家人」里的微信备注名", isCallFailure = true)
        return
    }
    val candidate = rowPick?.node
    if (candidate != null) {
        if (now - t.lastClickAt < 1_000L) return
        val rect = service.boundsOf(candidate)
        val sig = rect.toShortString()
        t.sameClickCount = if (sig == t.lastClickRect) t.sameClickCount + 1 else 1
        t.lastClickRect = sig
        if (t.sameClickCount >= 4) {
            finish("点不开「$name」的聊天，请手动进入微信点 TA 后拨号", isCallFailure = true)
            return
        }
        val ok = service.clickNodeOrParent(candidate)
        // 日志可能导出给子女/开发者排障：只记姓名脱敏与节点文本长度，不写完整备注或聊天界面原文
        val nodeText = (candidate.text ?: candidate.contentDescription)?.toString().orEmpty()
        ElderLog.log(
            service.applicationContext,
            "WX",
            "命中联系人「${ElderLog.maskName(name)}」第${t.sameClickCount}次 " +
                "点击${if (ok) "成功" else "失败"} rect=$sig 文本字数=${nodeText.length}",
        )
        if (ok) {
            t.lastClickAt = now
            t.clickedContactAt = now
            t.noMainSince = 0L
            hint("正在打开「$name」的聊天…", 2_000L)
        }
        return
    }

    // 5) 微信主界面：点顶部「搜索」；找不到入口再点底部「通讯录」
    if (onMainTabs) {
        t.backCount = 0
        t.noMainSince = 0L
        if (now - t.lastClickAt >= 900L) {
            if (searchEntry != null) {
                if (t.searchEntryClicks >= 4) {
                    finish("微信搜索入口打不开，请手动在微信里点「搜索」找「$name」", isCallFailure = true)
                    return
                }
                val ok = service.clickNodeOrParent(searchEntry)
                ElderLog.log(
                    service.applicationContext,
                    "WX",
                    "主界面识别(tabs=$mainTabCount) 点「搜索」入口${if (ok) "成功" else "失败"} " +
                        "rect=${service.boundsOf(searchEntry).toShortString()} 第${t.searchEntryClicks + 1}次",
                )
                if (ok) {
                    t.lastClickAt = now
                    t.lastSearchEntryClickAt = now
                    t.searchEntryClicks++
                    t.lastSearchQuery = ""
                    hint("正在打开微信搜索…", 2_000L)
                }
                return
            }
            if (!t.clickedContactsTab) {
                val tab = service.findContactsTab(nodes, h)
                t.clickedContactsTab = true
                val ok = tab != null && service.clickNodeOrParent(tab)
                ElderLog.log(
                    service.applicationContext,
                    "WX",
                    "主界面识别(tabs=$mainTabCount) 未见搜索入口，点「通讯录」tab=${if (ok) "成功" else "失败"} " +
                        "found=${tab != null} rect=${tab?.let { service.boundsOf(it).toShortString() } ?: "-"}",
                )
                if (ok) {
                    t.lastClickAt = now
                    t.lastSearchEntryClickAt = now
                    hint("正在打开微信通讯录…", 2_000L)
                    return
                }
            }
            if (now - t.lastSearchEntryClickAt > 2_500L) {
                finish("没找到微信的搜索入口，请手动在微信里点「搜索」找「$name」", isCallFailure = true)
            }
        }
        return
    }

    // 6) 不在主界面（微信停在别的聊天 / 二级页 / 搜索页加载中 / 冷启动页）：
    //    先等页面稳定；随后只点页面左上角自带的「返回」按钮，
    //    v0.7.2 起绝不盲按系统返回键，避免把微信整个退出到桌面。
    if (t.lastSearchEntryClickAt > 0L && now - t.lastSearchEntryClickAt < 3_500L) return
    if (t.lastClickAt > 0L && now - t.lastClickAt < 1_200L) return
    if (t.enteredAt > 0L && now - t.enteredAt < 4_000L) return
    if (t.noMainSince == 0L) {
        t.noMainSince = now
        ElderLog.log(
            service.applicationContext,
            "WX",
            "未识别为聊天页或主界面(tabs=$mainTabCount 标题=$titleMatch 输入框=$bottomEditable 搜索入口=${searchEntry != null})，" +
                "先等待页面稳定，不按返回",
        )
        return
    }
    if (now - t.noMainSince < 2_000L) return

    val backBtn = service.findBackButton(nodes, h)
    if (backBtn != null) {
        if (t.backCount >= 3) {
            finish("没能回到微信首页，请手动在微信里点「搜索」找「$name」", isCallFailure = true)
            return
        }
        if (now - t.lastClickAt >= 1_200L) {
            val ok = service.clickNodeOrParent(backBtn)
            ElderLog.log(
                service.applicationContext,
                "WX",
                "点微信页面自带「返回」按钮${if (ok) "成功" else "失败"} 第${t.backCount + 1}次 " +
                    "rect=${service.boundsOf(backBtn).toShortString()}",
            )
            if (ok) {
                t.lastClickAt = now
                t.backCount++
                t.noMainSince = 0L
                hint("正在返回微信上一页…", 2_000L)
            }
        }
        return
    }
    if (now - t.noMainSince > 10_000L) {
        finish("没认出微信当前页面，已停在微信里；请手动在微信里点「搜索」找「$name」", isCallFailure = true)
    }
}

internal fun WxCallTaskRunner.switchToAlternateName(t: WxCallTaskRunner.Task, now: Long): Boolean {
    val alt = t.altName
    if (t.usingAlt || alt.isNullOrBlank() || alt == t.primaryName) return false
    t.usingAlt = true
    t.lastSearchQuery = ""
    t.lastSearchAt = 0L
    t.lastClickAt = 0L
    t.inputAttempts = 0
    t.sameClickCount = 0
    t.lastClickRect = ""
    t.lastBackAt = 0L
    t.backCount = 0
    t.clickedContactAt = 0L
    t.phaseStartedAt = now
    t.searchSubmitClickCount = 0
    t.lastSearchSubmitAt = 0L
    t.focusClickCount = 0
    t.emptyTreeSince = 0L
    t.lastMenuClickByGesture = false
    t.lastMenuDiagSig = ""
    ElderLog.log(
        service.applicationContext,
        "WX",
        "首名「${ElderLog.maskName(t.primaryName)}」未搜到，改用备用名「${ElderLog.maskName(alt)}」重搜",
    )
    hint("没搜到「${t.primaryName}」，改搜「$alt」", 3_000L)
    return true
}

internal fun WxCallTaskRunner.setNodeText(node: AccessibilityNodeInfo, text: String): Boolean {
    return try {
        val args =
            Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    } catch (_: Throwable) {
        false
    }
}

internal fun WxCallTaskRunner.pasteText(node: AccessibilityNodeInfo, text: String): Boolean {
    return try {
        val cm =
            service.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        cm.setPrimaryClip(ClipData.newPlainText("anxin_search", text))
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        if (ok) {
            tickers.postOnce(AccessibilityTickerScheduler.CALL_PASTE_CLEAR, 1_500L) {
                try {
                    val cur =
                        service.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clip = cur?.primaryClip
                    if (
                        clip != null &&
                            clip.itemCount > 0 &&
                            clip.getItemAt(0).text?.toString() == text
                    ) {
                        cur.setPrimaryClip(ClipData.newPlainText("", ""))
                    }
                } catch (_: Throwable) {}
            }
        }
        ok
    } catch (_: Throwable) {
        false
    }
}
