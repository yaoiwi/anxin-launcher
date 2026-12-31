package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.4.6：明天高温提醒（与 v1.4.0 降温提醒对偶）；v1.4.11 起报平安不再附天气提醒 */
class ElderWeatherHeatTest {

    private val MISSING = Int.MIN_VALUE

    @Test
    fun `高温提醒_明天最高温达到35度才提醒`() {
        val t = ElderWeatherLogic.heatAlertText(30, 36)
        assertTrue(t!!.contains("36"))
        assertTrue(t.contains("少出门") && t.contains("多喝水"))
        // 34 度不提醒
        assertNull(ElderWeatherLogic.heatAlertText(30, 34))
        // 明天数据缺失（旧缓存 / 接口只给一天）不提醒
        assertNull(ElderWeatherLogic.heatAlertText(30, MISSING))
        // 今天已热也照样提醒（持续高温更需要口头提示）
        assertTrue(ElderWeatherLogic.heatAlertText(37, 35) != null)
    }

    @Test
    fun `高温横幅_与提醒同阈值且带温度`() {
        assertTrue(ElderWeatherLogic.heatBannerText(30, 36)!!.contains("36°"))
        assertNull(ElderWeatherLogic.heatBannerText(30, 34))
        assertNull(ElderWeatherLogic.heatBannerText(30, MISSING))
    }

    @Test
    fun `解析_明天最高温从接口取出并随缓存往返`() {
        val body = """
            {"current":{"temperature_2m":28.4,"weather_code":0},
             "daily":{"temperature_2m_max":[31.2,37.6],"temperature_2m_min":[22.0,21.4]}}
        """.trimIndent()
        val r = ElderWeatherLogic.parseOpenMeteo(body, "city", "城市", 30.0, 120.0, 1_000L)!!
        assertEquals(38, r.tomorrowHighC)
        // 缓存往返保留
        val cached = ElderWeatherLogic.fromCacheJson(ElderWeatherLogic.toCacheJson(r))!!
        assertEquals(38, cached.tomorrowHighC)
        // 旧缓存没有该字段 → MISSING，不误报高温
        val legacy = ElderWeatherLogic.fromCacheJson(
            ElderWeatherLogic.toCacheJson(r).replace("\"tomorrowHighC\":38,", "")
        )
        assertEquals(MISSING, legacy!!.tomorrowHighC)
        assertNull(ElderWeatherLogic.heatBannerText(legacy.highC, legacy.tomorrowHighC))
    }

    @Test
    fun `提醒新鲜度守卫_隔天旧缓存不再提醒`() {
        // v1.4.7 回归：缓存里的「明天」只在取数当天有效（守卫桌面横幅与语音提醒）
        val fresh = ElderWeatherLogic.WeatherReading("c", "城", 20.0, 120.0, 20, 0, "晴", 25, 18, 1_000L, tomorrowLowC = 5, tomorrowHighC = 36)
        // 当天取到 → 可用
        assertTrue(ElderWeatherLogic.alertsUsable(fresh, 1_000L + 60_000L))
        // 跨天（哪怕只过了 1 秒到第二天边界场景，用 24h 模拟）→ 不可用，降温/高温都不再提醒
        val nextDay = 1_000L + 24 * 60 * 60_000L
        assertFalse(ElderWeatherLogic.alertsUsable(fresh, nextDay))
        // fetchedAtMs 缺失（0）→ 不可用；reading 为 null → 不可用
        val noTime = fresh.copy(fetchedAtMs = 0L)
        assertFalse(ElderWeatherLogic.alertsUsable(noTime, 1_000L))
        assertFalse(ElderWeatherLogic.alertsUsable(null, 1_000L))
    }

    @Test
    fun `报平安正文_不含天气提醒`() {
        // v1.4.11：报平安就是报平安，降温/高温提醒只在长辈桌面横幅与语音里出现，不再发给家人
        val body = ElderRemoteSms.composeStatus(
            1_700_000_000_000L, 80, false, emptyList(), emptySet(), "当前位置：x",
        )
        assertFalse(body.contains("提醒："))
        assertTrue(body.contains("时间："))
    }
}
