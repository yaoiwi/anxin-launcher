package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.54：日志脱敏、首页刷新节奏与备份口令强度的纯逻辑回归 */
class ElderV1554LogicTest {

    @Test
    fun callerLogLine_masksFamilyName() {
        assertEquals("家人来电播报：张**（号码尾号 5678）", ElderCallerAnnouncer.logLine("张阿姨", "5678"))
        assertEquals("家人来电播报：李**（号码尾号 0000）", ElderCallerAnnouncer.logLine(" 李叔叔 ", "0000"))
        assertEquals("陌生来电播报（号码尾号 1234）", ElderCallerAnnouncer.logLine(null, "1234"))
        assertEquals("陌生来电播报（号码尾号 1234）", ElderCallerAnnouncer.logLine("   ", "1234"))
        assertFalse(ElderCallerAnnouncer.logLine("张阿姨", "5678").contains("张阿姨"))
    }

    @Test
    fun homeTickDelay_windows3s_othersAlignMinute() {
        assertEquals(3_000L, ElderStartScreenLogic.homeTickDelayMs(true, 0L))
        assertEquals(3_000L, ElderStartScreenLogic.homeTickDelayMs(true, 39_999L))
        // 非 Windows 主题对齐到下一分钟边界并留 100ms 余量
        assertEquals(60_100L, ElderStartScreenLogic.homeTickDelayMs(false, 0L))
        assertEquals(101L, ElderStartScreenLogic.homeTickDelayMs(false, 59_999L))
        assertEquals(30_101L, ElderStartScreenLogic.homeTickDelayMs(false, 29_999L))
    }

    @Test
    fun backupPassword_requiresSixToTwelveAlphanumeric() {
        assertTrue(ElderBackup.isValidPassword("123456"))
        assertTrue(ElderBackup.isValidPassword("12a456"))
        assertTrue(ElderBackup.isValidPassword("AnXin2026"))
        assertFalse(ElderBackup.isValidPassword("12345"))
        assertFalse(ElderBackup.isValidPassword("1234567890123"))
        assertFalse(ElderBackup.isValidPassword("12a456!"))
    }
}
