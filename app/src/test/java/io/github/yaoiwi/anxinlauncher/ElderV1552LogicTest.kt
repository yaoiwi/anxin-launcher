package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.52：未接来电同步系统通话状态——已接/已回拨的未接不再显示，首次导入只看最近 24 小时 */
class ElderV1552LogicTest {

    private fun r(number: String, at: Long, kind: Int) = ElderMissedCalls.Record(number, at, kind)

    @Test
    fun genuineMissed_filtersAnsweredAndCalledBack() {
        val records = listOf(
            // 138 未接后回拨 → 已处理
            r("138", 1_000, ElderMissedCalls.RECORD_MISSED),
            r("138", 2_000, ElderMissedCalls.RECORD_HANDLED),
            // 139 一直未接 → 保留
            r("139", 3_000, ElderMissedCalls.RECORD_MISSED),
            // 137 先接过，之后又未接 → 只保留后面的新未接
            r("137", 1_500, ElderMissedCalls.RECORD_HANDLED),
            r("137", 2_500, ElderMissedCalls.RECORD_MISSED),
            // 136 两次未接，没有接/拨 → 两条都保留
            r("136", 500, ElderMissedCalls.RECORD_MISSED),
            r("136", 600, ElderMissedCalls.RECORD_MISSED),
        )
        val kept = ElderMissedCalls.genuineMissed(records)
        assertEquals(listOf("139" to 3_000L, "137" to 2_500L, "136" to 500L, "136" to 600L), kept)
        val grouped = ElderMissedCalls.group(kept)
        assertEquals(3, grouped.size)
        assertEquals("139", grouped[0].number)
        assertEquals(2, grouped.first { it.number == "136" }.count)
        assertTrue(grouped.none { it.number == "138" })
    }

    @Test
    fun genuineMissed_blankNumberHandledBySameRule() {
        val kept = ElderMissedCalls.genuineMissed(
            listOf(
                r("", 1_000, ElderMissedCalls.RECORD_MISSED),
                r("  ", 2_000, ElderMissedCalls.RECORD_HANDLED),
            )
        )
        assertTrue(kept.isEmpty())
    }

    @Test
    fun effectiveSince_firstImportOnlyLooksBack24Hours() {
        val now = 10_000_000L
        assertEquals(now - ElderMissedCalls.FIRST_IMPORT_WINDOW_MS, ElderMissedCalls.effectiveSince(0L, now))
        assertEquals(now - ElderMissedCalls.FIRST_IMPORT_WINDOW_MS, ElderMissedCalls.effectiveSince(-5L, now))
        assertEquals(12_345L, ElderMissedCalls.effectiveSince(12_345L, now))
    }
}
