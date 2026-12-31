package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** v1.3.0 纯逻辑单测：白天整点自动报时 */
class ElderAutoTimeSpeechTest {
    @Test
    fun `整点报时只在白天整点且同一小时不重复`() {
        val today = "2026-12-31"
        assertFalse(ElderAutoTimeSpeech.shouldSpeak(false, 10, 0, "", today))
        assertFalse(ElderAutoTimeSpeech.shouldSpeak(true, 10, 5, "", today))
        assertFalse(ElderAutoTimeSpeech.shouldSpeak(true, 6, 0, "", today))
        assertFalse(ElderAutoTimeSpeech.shouldSpeak(true, 22, 0, "", today))
        assertTrue(ElderAutoTimeSpeech.shouldSpeak(true, 7, 0, "", today))
        assertTrue(ElderAutoTimeSpeech.shouldSpeak(true, 21, 0, "", today))
        assertFalse(ElderAutoTimeSpeech.shouldSpeak(true, 10, 0, "2026-12-31-10", today))
        assertEquals("2026-12-31-10", ElderAutoTimeSpeech.hourKey(today, 10))
    }

    @Test
    fun `下次报时时刻白天顺延一小时夜间跳到次日七点`() {
        val zone = ZoneId.of("Asia/Shanghai")
        fun at(h: Int, min: Int, day: Int = 31, month: Int = 12, year: Int = 2026): Long =
            ZonedDateTime.of(LocalDateTime.of(year, month, day, h, min), zone).toInstant().toEpochMilli()

        assertEquals(at(7, 0), ElderAutoTimeSpeech.nextFireAt(at(6, 30), zone))
        assertEquals(at(11, 0), ElderAutoTimeSpeech.nextFireAt(at(10, 0), zone))
        assertEquals(at(21, 0), ElderAutoTimeSpeech.nextFireAt(at(20, 30), zone))
        // 21 点报完后，下一次是次日 07:00，夜间不打扰
        assertEquals(at(7, 0, day = 1, month = 1, year = 2027), ElderAutoTimeSpeech.nextFireAt(at(21, 0), zone))
    }
}
