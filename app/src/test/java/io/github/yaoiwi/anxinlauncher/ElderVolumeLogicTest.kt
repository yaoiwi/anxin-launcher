package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderVolumeLogicTest {
    @Test
    fun `均匀四步到顶且最后一步不缩水`() {
        val seq15 = generateSequence(0) { ElderVolumeLogic.stepUp(it, 15) }.takeWhile { it < 15 }.plus(15).toList()
        assertEquals(listOf(0, 4, 8, 11, 15), seq15)
        val steps15 = seq15.zipWithNext().map { (a, b) -> b - a }
        assertTrue(steps15.last() >= steps15.min())

        val seq7 = generateSequence(0) { ElderVolumeLogic.stepUp(it, 7) }.takeWhile { it < 7 }.plus(7).toList()
        assertEquals(listOf(0, 2, 4, 5, 7), seq7)
        val steps7 = seq7.zipWithNext().map { (a, b) -> b - a }
        assertTrue(steps7.last() >= steps7.min())

        assertEquals(15, ElderVolumeLogic.stepUp(15, 15))
        assertEquals(15, ElderVolumeLogic.stepUp(99, 15))
    }

    @Test
    fun `音量档位随四下点按逐档上升`() {
        val labels = listOf(4, 8, 11, 15).map { ElderVolumeLogic.levelLabel(ElderVolumeLogic.percent(it, 15)) }
        assertEquals(listOf("有点小", "适中", "比较响", "最大声"), labels)
        assertEquals("静音", ElderVolumeLogic.levelLabel(0))
    }

    /** 两参便捷构造：两条流同步变化，供老用例书写 */
    private fun vc(ringAfterPct: Int, musicAfterPct: Int, ringChanged: Boolean = ringAfterPct != 100, musicChanged: Boolean = musicAfterPct != 100) =
        ElderVolumeLogic.VolumeChange(ringAfterPct, musicAfterPct, ringChanged, musicChanged)

    @Test
    fun `播报先判断有无变化再报档位`() {
        assertEquals("音量已调大，现在是有点小", ElderVolumeLogic.raisedText(vc(27, 27)))
        assertEquals("音量已调大，现在是适中", ElderVolumeLogic.raisedText(vc(53, 53)))
        assertEquals("音量已调到最大声", ElderVolumeLogic.raisedText(vc(100, 100, ringChanged = true, musicChanged = true)))
        // 两条流都已在满格再点不变化，不再误报「已调到」
        assertEquals("音量已经是最大声了，不用调", ElderVolumeLogic.raisedText(vc(100, 100)))
        assertFalse(ElderVolumeLogic.VolumeChange(100, 100, false, false).changed)
        assertTrue(ElderVolumeLogic.VolumeChange(53, 73, true, true).changed)
    }

    @Test
    fun `铃声已满媒体没满时不误报最大声`() {
        // v1.4.1 回归：铃声满格、媒体没满，点按实际调大了媒体音量
        val change = ElderVolumeLogic.VolumeChange(ringAfterPct = 100, musicAfterPct = 53, ringChanged = false, musicChanged = true)
        assertTrue(change.changed)
        assertEquals("音量已调大，现在是适中", ElderVolumeLogic.raisedText(change))
        // 反过来：媒体满、铃声没满，按较低的铃声档位报
        val reverse = ElderVolumeLogic.VolumeChange(ringAfterPct = 27, musicAfterPct = 100, ringChanged = true, musicChanged = false)
        assertEquals("音量已调大，现在是有点小", ElderVolumeLogic.raisedText(reverse))
        // 一条已满另一条也调到满，才报「已调到最大声」
        val bothMax = ElderVolumeLogic.VolumeChange(ringAfterPct = 100, musicAfterPct = 100, ringChanged = true, musicChanged = false)
        assertEquals("音量已调到最大声", ElderVolumeLogic.raisedText(bothMax))
    }

    @Test
    fun `静音保护恢复到半格后步进与磁贴衔接`() {
        assertEquals(8, ElderVolumeGuard.targetVolume(0, 15))
        assertEquals(11, ElderVolumeLogic.stepUp(8, 15))
        assertEquals(15, ElderVolumeLogic.stepUp(11, 15))
        assertEquals(1, ElderVolumeGuard.targetVolume(0, 1))
    }

    @Test
    fun `异常上限安全回落`() {
        assertEquals(0, ElderVolumeLogic.stepUp(3, 0))
        assertEquals(0, ElderVolumeLogic.percent(3, 0))
        assertEquals(0, ElderVolumeLogic.stepUp(-5, 0))
        assertEquals(100, ElderVolumeLogic.percent(99, 15))
    }

    @Test
    fun `百分比四舍五入按满格换算`() {
        assertEquals(0, ElderVolumeLogic.percent(0, 15))
        assertEquals(47, ElderVolumeLogic.percent(7, 15))
        assertEquals(27, ElderVolumeLogic.percent(4, 15))
        assertEquals(100, ElderVolumeLogic.percent(15, 15))
    }
}
