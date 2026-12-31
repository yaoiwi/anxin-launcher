package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.0：明天降温穿衣提醒纯逻辑测试（解析明天最低温、降温阈值与文案）。
 */
class ElderWeatherCoolingTest {

    // —— parseOpenMeteo 的明天最低温 ——
    @Test
    fun `两天预报解析出明天最低温`() {
        val body = """
            {"current":{"temperature_2m":2.4,"weather_code":1},
             "daily":{"temperature_2m_max":[6.0,4.0],"temperature_2m_min":[-2.0,-8.3]}}
        """.trimIndent()
        val r = ElderWeatherLogic.parseOpenMeteo(body, "101010100", "北京", 39.9, 116.4, 1000L)!!
        assertEquals(-2, r.lowC)
        assertEquals(-8, r.tomorrowLowC)
    }

    @Test
    fun `旧样式单天预报明天最低温为缺失`() {
        val body = """
            {"current":{"temperature_2m":2.4,"weather_code":1},
             "daily":{"temperature_2m_max":[6.0],"temperature_2m_min":[-2.0]}}
        """.trimIndent()
        val r = ElderWeatherLogic.parseOpenMeteo(body, "k", "c", 0.0, 0.0, 1000L)!!
        assertEquals(Int.MIN_VALUE, r.tomorrowLowC)
    }

    @Test
    fun `缓存往返保留明天最低温且兼容旧缓存`() {
        val r = ElderWeatherLogic.WeatherReading(
            cityKey = "k", cityName = "c", lat = 0.0, lon = 0.0,
            tempC = 2, code = 1, text = "少云", highC = 6, lowC = -2,
            fetchedAtMs = 1000L, tomorrowLowC = -8,
        )
        val back = ElderWeatherLogic.fromCacheJson(ElderWeatherLogic.toCacheJson(r))!!
        assertEquals(-8, back.tomorrowLowC)
        // 旧缓存没有 tomorrowLowC 字段 → 缺失值，不触发降温提醒
        val legacy = ElderWeatherLogic.fromCacheJson("""{"cityKey":"k","code":1,"lowC":-2}""")!!
        assertEquals(Int.MIN_VALUE, legacy.tomorrowLowC)
    }

    @Test
    fun `URL 请求两天预报`() {
        assertTrue(ElderWeatherLogic.buildUrl(39.9, 116.4).contains("forecast_days=2"))
    }

    // —— 降温阈值与文案 ——
    @Test
    fun `低于阈值不提醒`() {
        assertNull(ElderWeatherLogic.coolingAlertText(-2, 0)) // 升温
        assertNull(ElderWeatherLogic.coolingAlertText(-2, -6)) // 降 4 度
        assertNull(ElderWeatherLogic.coolingBannerText(-2, -6))
    }

    @Test
    fun `降 5 度及以上提醒`() {
        assertEquals("明天降温5 度，最低 -7 度，记得多穿衣服", ElderWeatherLogic.coolingAlertText(-2, -7))
        assertEquals("明天最低 -7°，比今天低 5 度，记得添衣 ›", ElderWeatherLogic.coolingBannerText(-2, -7))
        val big = ElderWeatherLogic.coolingBannerText(10, -1)!!
        assertTrue(big.contains("低 11 度"))
    }

    @Test
    fun `明天数据缺失不提醒`() {
        assertNull(ElderWeatherLogic.coolingAlertText(-2, Int.MIN_VALUE))
        assertNull(ElderWeatherLogic.coolingBannerText(Int.MIN_VALUE, -7))
    }
}
