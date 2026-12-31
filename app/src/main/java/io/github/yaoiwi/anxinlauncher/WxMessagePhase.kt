package io.github.yaoiwi.anxinlauncher

import android.view.accessibility.AccessibilityNodeInfo

/**
 * v1.2.0：微信留言模式的最后一步（[WxCallTaskRunner] 扩展）。
 * 已经进入目标家人的聊天页：把话术预填进底部输入框就结束任务，绝不点「发送」——
 * 让长辈确认内容后自己按发送，避免误发或代发。
 */
internal fun WxCallTaskRunner.tickMessageInChat(
    t: WxCallTaskRunner.Task,
    nodes: List<AccessibilityNodeInfo>,
    h: Int,
    now: Long,
) {
    if (t.message.isEmpty()) {
        finish("留言内容为空，请回桌面重新选一句话", longToast = true)
        return
    }
    val editable =
        nodes
            .filter { n ->
                service.isEditableNode(n) &&
                    service.boundsOf(n).let { it.top > h * 0.5 && it.height() > 0 && it.width() > 0 }
            }
            .minByOrNull { service.boundsOf(it).top }
    if (editable == null) {
        // 聊天页已打开但输入框还没渲染出来（个别版本带键盘动画），等下一轮；总超时会兜底
        return
    }
    val current = editable.text?.toString().orEmpty()
    if (current.trim() == t.message) {
        finish("留言已写好，请点右下角「发送」发给${t.primaryName}", longToast = true)
        return
    }
    if (t.inputAttempts >= 10) {
        finish("没能把留言写进微信输入框，请在微信里手动输入后发送", longToast = true)
        return
    }
    val focused =
        editable.isFocused ||
            runCatching { editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS) }
                .getOrDefault(false)
    if (!focused && t.focusClickCount < 2 && now - t.lastClickAt >= 900L) {
        t.focusClickCount++
        t.lastClickAt = now
        val ok = service.clickNodeOrParent(editable)
        ElderLog.log(
            service.applicationContext,
            "WX",
            "留言输入框未聚焦，先点击聚焦第${t.focusClickCount}次 ${if (ok) "成功" else "失败"} " +
                "rect=${service.boundsOf(editable).toShortString()}",
        )
        return
    }
    if (now - t.lastClickAt < 400L) return
    val ok = setNodeText(editable, t.message)
    t.lastClickAt = now
    t.inputAttempts++
    // 日志会导出：话术是预设短句不算隐私，但家人姓名仍走脱敏
    ElderLog.log(
        service.applicationContext,
        "WX",
        "留言输入框写入第${t.inputAttempts}次: 当前字数=${current.length} 结果=$ok " +
            "focused=$focused rect=${service.boundsOf(editable).toShortString()}",
    )
    if (ok) {
        hint("留言已填好，请点右下角「发送」", 4_000L)
        return
    }
    // ACTION_SET_TEXT 失败时退一步用剪贴板粘贴到已聚焦的输入框
    val pasted = pasteText(editable, t.message)
    ElderLog.log(service.applicationContext, "WX", "留言 ACTION_SET_TEXT 失败，尝试粘贴结果=$pasted")
    if (pasted) hint("留言已填好，请点右下角「发送」", 4_000L)
}
