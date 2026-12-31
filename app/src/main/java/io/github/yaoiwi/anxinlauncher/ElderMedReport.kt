package io.github.yaoiwi.anxinlauncher

/**
 * v1.2.0：服药日报给家人的纯逻辑（JVM 单测可覆盖）。
 *
 * 开关开启后，每天过了报告时刻（默认 20:00）且当天还没发过，
 * 回到桌面时自动给家人发一条「今日服药 N 次已服 M 次」的短信。
 * 只在回桌面时触发，不需要额外闹钟权限；长辈当天没用桌面就顺延，不补发旧数据。
 */
object ElderMedReport {
    /** 每天报告时刻（小时），过了这个点才统计当天情况 */
    const val REPORT_HOUR = 20

    /** 今天是否该发报告（纯函数）：开关开 + 已过报告时刻 + 今天还没发过 */
    fun isDue(
        enabled: Boolean,
        lastSentDateKey: String,
        todayKey: String,
        hourOfDay: Int = REPORT_HOUR,
    ): Boolean {
        if (!enabled) return false
        if (hourOfDay < REPORT_HOUR) return false
        return lastSentDateKey != todayKey
    }

    /** 报告正文（发给家人） */
    fun composeBody(totalCount: Int, takenCount: Int): String {
        val total = totalCount.coerceAtLeast(0)
        val taken = takenCount.coerceIn(0, if (total == 0) 0 else total)
        return if (total == 0) {
            "【安心桌面】今天没有安排吃药提醒（每日服药报告）"
        } else if (taken >= total) {
            "【安心桌面】今日服药 $total 次已全部服用，请放心（每日服药报告）"
        } else {
            "【安心桌面】今日服药 $total 次已服用 $taken 次，还有 ${total - taken} 次未确认（每日服药报告）"
        }
    }
}
