package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderWxMessagePhrasesTest {
    @Test
    fun `预设话术非空且可按序取用`() {
        assertTrue(ElderWxMessagePhrases.phrases.isNotEmpty())
        assertEquals(ElderWxMessagePhrases.phrases.first(), ElderWxMessagePhrases.at(0))
        assertNull(ElderWxMessagePhrases.at(-1))
        assertNull(ElderWxMessagePhrases.at(ElderWxMessagePhrases.phrases.size))
    }

    @Test
    fun `清洗去空白并限制长度`() {
        assertEquals("我很好，别担心", ElderWxMessagePhrases.sanitize(" 我很好，别担心 "))
        assertEquals("a b", ElderWxMessagePhrases.sanitize("a\n  b"))
        assertNull(ElderWxMessagePhrases.sanitize("   "))
        assertEquals(60, ElderWxMessagePhrases.sanitize("啊".repeat(80))!!.length)
    }
}

class ElderCheckInTest {
    private val day = 24 * 60 * 60 * 1000L

    @Test
    fun `开关关闭或从未签到时不提醒`() {
        val now = 1_000_000_000_000L
        assertFalse(ElderCheckIn.shouldAlert(false, now - 2 * day, 0L, now))
        assertFalse(ElderCheckIn.shouldAlert(true, 0L, 0L, now))
    }

    @Test
    fun `签到未超一天不提醒`() {
        val now = 1_000_000_000_000L
        assertFalse(ElderCheckIn.shouldAlert(true, now - day + 60_000L, 0L, now))
    }

    @Test
    fun `超一天未签到且冷却已过则提醒`() {
        val now = 1_000_000_000_000L
        assertTrue(ElderCheckIn.shouldAlert(true, now - day - 1L, 0L, now))
        // 上次提醒刚过不久，还在冷却内
        assertFalse(ElderCheckIn.shouldAlert(true, now - day - 1L, now - day / 2, now))
    }

    @Test
    fun `提醒正文不包含隐私`() {
        val body = ElderCheckIn.alertBody()
        assertFalse(body.contains("位置"))
        assertFalse(body.contains("http"))
    }
}

class ElderMedReportTest {
    @Test
    fun `开关关闭或未到时刻不发`() {
        assertFalse(ElderMedReport.isDue(false, "", "2026-12-31", 21))
        assertFalse(ElderMedReport.isDue(true, "", "2026-12-31", 19))
    }

    @Test
    fun `过了时刻且当天未发则发`() {
        assertTrue(ElderMedReport.isDue(true, "", "2026-12-31", 20))
        assertTrue(ElderMedReport.isDue(true, "2026-12-30", "2026-12-31", 23))
        assertFalse(ElderMedReport.isDue(true, "2026-12-31", "2026-12-31", 21))
    }

    @Test
    fun `报告正文按进度区分`() {
        assertTrue(ElderMedReport.composeBody(0, 0).contains("没有安排"))
        assertTrue(ElderMedReport.composeBody(3, 3).contains("已全部服用"))
        assertTrue(ElderMedReport.composeBody(3, 2).contains("3 次已服用 2 次"))
        // 异常输入不崩溃也不说反话
        assertTrue(ElderMedReport.composeBody(-1, 5).contains("没有安排"))
    }
}
