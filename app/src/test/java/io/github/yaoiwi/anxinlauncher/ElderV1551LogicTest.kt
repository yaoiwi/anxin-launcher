package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.51：移除点一下报时与整点报时；旧备份 hourlyChime 字段兼容且不再导出 */
class ElderV1551LogicTest {

    @Test
    fun oldBackupWithHourlyChime_parsesAndIsNotExported() {
        val old = JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE)
            .put("version", ElderBackup.BACKUP_VERSION)
            .put("tiles", org.json.JSONArray(listOf(ElderGuard.ACTION_FAMILY)))
            .put("prefs", JSONObject().put("hourlyChime", true).put("fontTier", 1))
        val parsed = ElderBackup.parse(old.toString())
        assertNotNull(parsed)
        assertEquals(1, parsed!!.prefs.fontTier)
        val rebuilt = ElderBackup.build(parsed, "2026-12-27 21:00")
        assertFalse(rebuilt.getJSONObject("prefs").has("hourlyChime"))
    }

    @Test
    fun voiceEngineSearchNoLongerMentionsChime() {
        val kw = ElderSettingsKeywords.VOICE_ENGINE
        assertTrue(kw.contains("语音"))
        assertFalse(kw.contains("报时"))
        assertFalse(kw.contains("整点"))
        assertFalse(kw.contains("时钟"))
    }
}
