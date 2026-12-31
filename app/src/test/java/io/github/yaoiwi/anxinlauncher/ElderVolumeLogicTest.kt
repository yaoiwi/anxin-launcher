package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class ElderVolumeLogicTest {
    @Test
    fun `每步提升约四分之一并封顶`() {
        assertEquals(4, ElderVolumeLogic.stepUp(0, 15))
        assertEquals(8, ElderVolumeLogic.stepUp(4, 15))
        assertEquals(12, ElderVolumeLogic.stepUp(8, 15))
        assertEquals(15, ElderVolumeLogic.stepUp(12, 15))
        assertEquals(15, ElderVolumeLogic.stepUp(15, 15))
    }

    @Test
    fun `异常上限安全回落`() {
        assertEquals(0, ElderVolumeLogic.stepUp(3, 0))
        assertEquals(0, ElderVolumeLogic.percent(3, 0))
        assertEquals(100, ElderVolumeLogic.percent(99, 15))
    }

    @Test
    fun `百分比按满格换算`() {
        assertEquals(0, ElderVolumeLogic.percent(0, 15))
        assertEquals(46, ElderVolumeLogic.percent(7, 15))
        assertEquals(100, ElderVolumeLogic.percent(15, 15))
    }
}
