package io.github.yaoiwi.anxinlauncher

/**
 * v1.4.0：家人远程留言公告的纯逻辑（JVM 可测）。
 * 家人发「留言：内容」/「#公告 内容」（≤50 字）后，正文存进 [ElderPrefs.noticeText]，
 * 桌面顶部大字公告条显示；点「知道了」立即清掉，超过 72 小时自动不再显示。
 * 公告是临时信息：不随备份恢复，换机恢复备份不会让旧公告「复活」。
 */
object ElderNotice {

    /** 公告有效期：72 小时 */
    const val DURATION_MS: Long = 72L * 60 * 60 * 1000

    /** 是否应该显示公告（纯函数）：有正文且未过期 */
    fun shouldShow(text: String, setAtMs: Long, nowMs: Long): Boolean =
        text.isNotBlank() && setAtMs > 0 && nowMs - setAtMs < DURATION_MS

    /** 公告剩余时间文案（纯函数）：「还有 2 天」「今天内有效」 */
    fun remainText(setAtMs: Long, nowMs: Long): String {
        val remainMs = setAtMs + DURATION_MS - nowMs
        if (remainMs <= 0) return "已过期"
        val hours = remainMs / (60 * 60 * 1000)
        return when {
            hours >= 24 -> "还有 ${hours / 24} 天有效"
            else -> "今天内有效"
        }
    }

    /** 长辈点「知道了」后的确认文案（纯函数） */
    fun dismissConfirmText(text: String): String {
        val brief = text.take(12)
        return "已看完「$brief」${if (text.length > 12) "…" else ""}"
    }
}
