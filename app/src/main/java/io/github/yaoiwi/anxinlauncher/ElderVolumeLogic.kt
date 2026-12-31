package io.github.yaoiwi.anxinlauncher

/**
 * v1.3.1：「调大音量」磁贴的均匀步进与听感档位文案（纯函数，JVM 可测）。
 *
 * 旧版按「满格 1/4 向上取整」逐次加格，满 15 格时序列 4→8→12→15，
 * 最后一下只涨 3 格；且整数除法向下取整报出的百分比与听感、滑条都对不上。
 * 现在把 0..max 均匀分成 4 段，每次跳到下一段边界，播报改成人耳好判断的档位词。
 */
object ElderVolumeLogic {
    private const val STEPS = 4

    /** 四段边界（不含 0、含 max），四舍五入到整数格并去重 */
    private fun stops(max: Int): List<Int> =
        (1..STEPS).map { ((max * it + STEPS / 2) / STEPS).coerceIn(1, max) }.distinct()

    /** 点一下跳到大于当前值的最小均匀边界；已到顶保持 max */
    fun stepUp(current: Int, max: Int): Int {
        if (max <= 0) return 0
        val cur = current.coerceIn(0, max)
        return stops(max).firstOrNull { it > cur } ?: max
    }

    /** v1.4.8：点一下跳到小于当前值的最大均匀边界；已到底归 0（静音） */
    fun stepDown(current: Int, max: Int): Int {
        if (max <= 0) return 0
        val cur = current.coerceIn(0, max)
        return stops(max).lastOrNull { it < cur } ?: 0
    }

    /** 四舍五入百分比（均匀边界正好对应 25 / 50 / 75 / 100 附近） */
    fun percent(current: Int, max: Int): Int =
        if (max <= 0) 0 else ((current.coerceAtLeast(0) * 100 + max / 2) / max).coerceAtMost(100)

    /** 听感档位，与长辈对「声音大小」的直观看法对齐，不纠结数字 */
    fun levelLabel(percent: Int): String = when {
        percent <= 0 -> "静音"
        percent <= 35 -> "有点小"
        percent <= 70 -> "适中"
        percent < 100 -> "比较响"
        else -> "最大声"
    }

    /**
     * v1.4.2：一次点按后的播报信息。afterPct 是要报的百分比
     * （只调一条流时就是该流，旧「调大音量」磁贴两条流一起调时取较低一条）；
     * changed 由调用方按 next != cur 显式记录，表示这次是否真的调了。
     */
    data class VolumeChange(val afterPct: Int, val changed: Boolean)

    /**
     * 点按「调大音量」类磁贴后的提示与语音播报文案：先看有没有变化，再报调到了哪一档。
     * what 区分播报对象：「音量」「铃声」「媒体音量」。
     */
    fun raisedText(change: VolumeChange, what: String = "音量"): String {
        if (!change.changed) return "${what}已经是最大声了，不用调"
        val label = levelLabel(change.afterPct)
        return if (label == "最大声") "${what}已调到最大声" else "${what}已调大，现在是$label"
    }

    /**
     * v1.4.8：点按「调小音量」磁贴后的提示与语音播报文案，与 [raisedText] 对偶。
     * 调到 0 报「已调到静音」；已到底再点提示「已经是最小声了」。
     */
    fun loweredText(change: VolumeChange, what: String = "音量"): String {
        if (!change.changed) return "${what}已经是最小声了，不用调"
        val label = levelLabel(change.afterPct)
        return if (label == "静音") "${what}已调到静音" else "${what}已调小，现在是$label"
    }
}
