package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
