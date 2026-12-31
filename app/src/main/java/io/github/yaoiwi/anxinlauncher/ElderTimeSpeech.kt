package io.github.yaoiwi.anxinlauncher

import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * v1.1.7：「语音报时」磁贴朗读文案（纯函数，JVM 可测）。
 * 播报中文时段 + 12 小时制时间 + 日期星期 + 离线农历，不联网、不读取个人信息。
 */
object ElderTimeSpeech {

    fun spokenTime(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val dt = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val hour = dt.hour
        val period = when (hour) {
            in 0..4 -> "凌晨"
            in 5..7 -> "早上"
            in 8..10 -> "上午"
            11, 12 -> "中午"
            in 13..17 -> "下午"
            in 18..23 -> "晚上"
            else -> "半夜"
        }
        val hour12 = if (hour % 12 == 0) 12 else hour % 12
        val minute = dt.minute
        val timePart = if (minute == 0) "$period${hour12}点整" else "$period${hour12}点${minute}分"
        val week = dt.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.CHINESE)
        val datePart = "${dt.monthValue}月${dt.dayOfMonth}日，$week"
        val lunar = ElderLunar.desktopText(dt.toLocalDate()).replace(" · ", "，")
        return "现在是$timePart，$datePart，$lunar"
    }
}
