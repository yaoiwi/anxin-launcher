package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.35：备份补齐漏项 + 磁贴连点节流 + 设置搜索关键词 */
class ElderV1535LogicTest {

    @Test
    fun backup_v10_roundTripsNewlyCoveredPrefs() {
        assertEquals(10, ElderBackup.BACKUP_VERSION)
        val data = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_WX_RECEIVE_QR),
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = emptyList(),
            prefs = ElderBackup.PrefsSnapshot(
                preferredSimSlot = 1,
                announceCaller = false,
                warnStranger = false,
                repeatUnconfirmed = false,
                hourlyChime = true,
                remoteSms = true,
            ),
        )
        val text = ElderBackup.build(data, "2026-12-27 10:00").toString()
        val parsed = ElderBackup.parse(text)
        assertNotNull(parsed)
        val p = parsed!!.prefs
        assertEquals(1, p.preferredSimSlot)
        assertFalse(p.announceCaller)
        assertFalse(p.warnStranger)
        assertFalse(p.repeatUnconfirmed)
        assertTrue(p.hourlyChime)
        assertTrue(p.remoteSms)
    }

    @Test
    fun backup_oldV9MissingFields_fallBackToAppDefaults() {
        val old = JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE)
            .put("version", 9)
            .put("tiles", org.json.JSONArray(listOf(ElderGuard.ACTION_FAMILY)))
            .put("prefs", JSONObject().put("fontTier", 1))
        val parsed = ElderBackup.parse(old.toString())
        assertNotNull(parsed)
        val p = parsed!!.prefs
        assertEquals(1, p.fontTier)
        // 旧备份没有这些字段：回落到应用默认值，不把默认电话卡选成卡1/卡2
        assertEquals(-1, p.preferredSimSlot)
        assertTrue(p.announceCaller)
        assertTrue(p.warnStranger)
        assertTrue(p.repeatUnconfirmed)
        assertFalse(p.hourlyChime)
        assertFalse(p.remoteSms)
    }

    @Test
    fun backup_simSlotIsClampedToValidRange() {
        val bad = JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE)
            .put("version", ElderBackup.BACKUP_VERSION)
            .put("tiles", org.json.JSONArray(listOf(ElderGuard.ACTION_FAMILY)))
            .put("prefs", JSONObject().put("preferredSimSlot", 99))
        val parsed = ElderBackup.parse(bad.toString())
        assertNotNull(parsed)
        assertEquals(1, parsed!!.prefs.preferredSimSlot)
    }

    @Test
    fun tileClickThrottle_acceptsFirstAndRejectsRapidBurst() {
        // 首次点击（无记录）总是接受
        assertTrue(ElderStartScreenLogic.shouldAcceptTileClick(0L, 1_000L))
        // 800ms 内连点被忽略
        assertFalse(ElderStartScreenLogic.shouldAcceptTileClick(1_000L, 1_200L))
        assertFalse(ElderStartScreenLogic.shouldAcceptTileClick(1_000L, 1_799L))
        // 达到窗口后恢复接受
        assertTrue(ElderStartScreenLogic.shouldAcceptTileClick(1_000L, 1_800L))
        assertTrue(ElderStartScreenLogic.shouldAcceptTileClick(1_000L, 2_500L))
        // 时间回拨时接受，避免卡死
        assertTrue(ElderStartScreenLogic.shouldAcceptTileClick(5_000L, 1_000L))
        // 窗口可配置
        assertFalse(ElderStartScreenLogic.shouldAcceptTileClick(1_000L, 1_500L, windowMs = 1_000L))
        assertTrue(ElderStartScreenLogic.shouldAcceptTileClick(1_000L, 2_000L, windowMs = 1_000L))
    }

    @Test
    fun settingsSearch_findsNewTileAndFullScreenKeywords() {
        val tileKeys = ElderSettingsKeywords.TILES
        for (word in listOf("付款码", "收款码", "扫一扫", "双开")) {
            assertTrue(word, ElderSettingsSearch(word).rowVisible(tileKeys, sectionAll = false))
        }
        assertTrue(ElderSettingsSearch("全屏提醒").rowVisible(ElderSettingsKeywords.KEEP_ALIVE, sectionAll = false))
        assertTrue(ElderSettingsSearch("全屏通知").rowVisible(ElderSettingsKeywords.KEEP_ALIVE, sectionAll = false))
    }
}
