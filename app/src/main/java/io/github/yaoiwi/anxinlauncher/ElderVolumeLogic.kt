package io.github.yaoiwi.anxinlauncher

/** v1.1.7：「调大音量」磁贴的音量步进与百分比换算（纯函数，JVM 可测） */
object ElderVolumeLogic {
    /** 每点一次提升约 25% 满格，至少 +1，封顶 max */
    fun stepUp(current: Int, max: Int): Int {
        if (max <= 0) return 0
        val step = maxOf(1, (max + 3) / 4)
        return minOf(max, maxOf(0, current) + step)
    }

    fun percent(current: Int, max: Int): Int =
        if (max <= 0) 0 else (maxOf(0, current) * 100 / max).coerceAtMost(100)
}
