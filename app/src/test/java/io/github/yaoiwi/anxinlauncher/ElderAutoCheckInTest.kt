package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** v1.4.8：每日自动报平安的纯逻辑——时间归一化、下一次触发时刻、日期去重 key */
class ElderAutoCheckInTest {

    /** 固定「2026-12-31 10:30:00」为基准时刻 */
    private fun at(hour: Int, minute: Int, dayOffset: Int = 0): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31 + dayOffset, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun `时间归一化_宽松接受并统一两位非法回落默认20点`() {
        assertEquals("20:00", ElderAutoCheckIn.normalizeTime("20:00"))
        assertEquals("08:05", ElderAutoCheckIn.normalizeTime("8:05"))
        assertEquals("08:05", ElderAutoCheckIn.normalizeTime("08:5"))
        assertEquals("20:00", ElderAutoCheckIn.normalizeTime(""))
        assertEquals("20:00", ElderAutoCheckIn.normalizeTime("25:00"))
        assertEquals("20:00", ElderAutoCheckIn.normalizeTime("abc"))
        assertEquals("20:00", ElderAutoCheckIn.normalizeTime("8点"))
    }

    @Test
    fun `下次触发_今天未到排今天已过排明天`() {
        val now = at(10, 30)
        // 今天的 20:00 还没到 → 排今天
        assertEquals(at(20, 0), ElderAutoCheckIn.nextFireAtMs("20:00", now))
        // 今天的 8:00 已过 → 排明天
        assertEquals(at(8, 0, dayOffset = 1), ElderAutoCheckIn.nextFireAtMs("8:00", now))
        // 恰好等于现在 → 排明天（不会立刻连发）
        assertEquals(at(10, 30, dayOffset = 1), ElderAutoCheckIn.nextFireAtMs("10:30", now))
        // 非法时间按默认 20:00
        assertEquals(at(20, 0), ElderAutoCheckIn.nextFireAtMs("bad", now))        // 秒与毫秒被清零（闹钟触发时刻稳定）
        val fire = ElderAutoCheckIn.nextFireAtMs("20:00", now)
        val cal = Calendar.getInstance().apply { timeInMillis = fire }
        assertEquals(0, cal.get(Calendar.SECOND))
        assertEquals(0, cal.get(Calendar.MILLISECOND))
    }

    @Test
    fun `日期key按天去重`() {
        assertEquals("2026-12-31", ElderAutoCheckIn.dateKey(at(9, 0)))
        assertEquals("2027-01-01", ElderAutoCheckIn.dateKey(at(9, 0, dayOffset = 1)))
        // 同一天任意时刻 key 相同
        assertEquals(ElderAutoCheckIn.dateKey(at(0, 5)), ElderAutoCheckIn.dateKey(at(23, 55)))
        assertTrue(ElderAutoCheckIn.dateKey(at(9, 0)).length == 10)
    }
}
