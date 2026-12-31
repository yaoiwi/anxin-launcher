package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ElderTimeSpeechTest {
    private val zone = ZoneId.ofOffset("UTC", ZoneOffset.ofHours(8))

    private fun at(date: String, hour: Int, minute: Int): Long =
        LocalDate.parse(date).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `上午整点与下午带分播报自然且含农历`() {
        val morning = ElderTimeSpeech.spokenTime(at("2026-12-31", 9, 0), zone)
        assertTrue(morning, morning.startsWith("现在是上午9点整，12月31日，星期四，农历"))
        assertFalse(morning.contains(" · "))

        val afternoon = ElderTimeSpeech.spokenTime(at("2026-12-31", 14, 35), zone)
        assertTrue(afternoon, afternoon.startsWith("现在是下午2点35分，12月31日，星期四，农历"))
    }

    @Test
    fun `十二点半夜与凌晨时段不出现上午十二点`() {
        val noon = ElderTimeSpeech.spokenTime(at("2026-06-01", 12, 0), zone)
        assertTrue(noon, noon.startsWith("现在是中午12点整"))
        val midnight = ElderTimeSpeech.spokenTime(at("2026-06-01", 0, 5), zone)
        assertTrue(midnight, midnight.startsWith("现在是凌晨12点5分"))
        val lateNight = ElderTimeSpeech.spokenTime(at("2026-06-01", 23, 59), zone)
        assertTrue(lateNight, lateNight.startsWith("现在是晚上11点59分"))
    }

    @Test
    fun `播报不含完整年份数字与任何个人数据`() {
        val s = ElderTimeSpeech.spokenTime(at("2026-12-31", 8, 30), zone)
        assertFalse(s.contains("2026"))
        assertTrue(s.contains("农历"))
    }
}
