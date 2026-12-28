package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.53：日志姓名脱敏、未接来电查询上限、定位权限文案与当前行为一致 */
class ElderV1553LogicTest {

    @Test
    fun maskName_hidesPersonalName() {
        assertEquals("张**", ElderLog.maskName("张阿姨"))
        assertEquals("张**", ElderLog.maskName(" 张 "))
        assertEquals("家人", ElderLog.maskName(""))
        assertEquals("家人", ElderLog.maskName("   "))
        assertEquals("家人", ElderLog.maskName(null))
    }

    @Test
    fun missedCallQueryLimit_isBounded() {
        assertTrue(ElderMissedCalls.MAX_QUERY_RECORDS in 100..1000)
    }

    @Test
    fun locationPermissionCopy_mentionsActiveCurrentLocation() {
        val reason = ElderPermissions.LOCATION.reason
        assertTrue(reason.contains("当前位置"))
        assertTrue(reason.contains("5 秒"))
        assertTrue(reason.contains("最后已知位置"))
    }
}
