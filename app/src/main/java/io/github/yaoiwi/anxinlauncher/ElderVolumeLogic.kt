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
     * v1.4.1：点按后铃声/媒体两条流的百分比与「是否真的变了」（由调用方按 next != cur 显式记录）。
     * 旧版只看铃声流的百分比是否相等：铃声已满格、媒体没满时点按其实调大了媒体音量，
     * 却被误报成「已经是最大声了」。
     */
    data class VolumeChange(
        val ringAfterPct: Int,
        val musicAfterPct: Int,
        val ringChanged: Boolean,
        val musicChanged: Boolean,
    ) {
        val changed: Boolean get() = ringChanged || musicChanged

        /** 播报档位按两条流里音量较低的一条（短板），避免一条已满、另一条没满时误报「最大声」 */
        val reportPct: Int get() = minOf(ringAfterPct, musicAfterPct)
    }

    /** 点按「调大音量」后的提示与语音播报文案：先看有没有变化，再报调到了哪一档 */
    fun raisedText(change: VolumeChange): String {
        if (!change.changed) return "音量已经是最大声了，不用调"
        val label = levelLabel(change.reportPct)
        return if (label == "最大声") "音量已调到最大声" else "音量已调大，现在是$label"
    }
}
