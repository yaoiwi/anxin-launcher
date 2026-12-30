package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.50：紧急求助主动定位、首次权限向导去重、备份双开记忆的纯逻辑单测 */
class ElderV1500LogicTest {

    @Test
    fun sosResolvePlace_currentLocationTakesPriorityThenLastKnownThenAddress() {
        val current = "当前位置：https://uri.amap.com/marker?position=121.5,31.2"
        val lastKnown = "当前位置：https://uri.amap.com/marker?position=116.4,39.9（该位置更新于 09:00，可能不是最新位置）"
        val address = "幸福路 1 号"
        assertEquals(current, ElderSosSms.resolveSosPlace(current, lastKnown, address))
        assertEquals(lastKnown, ElderSosSms.resolveSosPlace(null, lastKnown, address))
        assertEquals(lastKnown, ElderSosSms.resolveSosPlace("   ", lastKnown, address))
        assertEquals(address, ElderSosSms.resolveSosPlace(null, null, address))
        assertEquals(null, ElderSosSms.resolveSosPlace(null, null, "  "))
        assertTrue(ElderSosSms.composeBody(current).contains(current))
    }

    @Test
    fun sosLocatingStatus_tellsFamilySmsIsOnTheWay() {
        val st = ElderSosSms.locatingStatus(3)
        assertFalse(st.isError)
        assertTrue(st.text.contains("正在获取当前位置"))
        assertTrue(st.text.contains("3 位家人"))
        assertTrue(st.text.contains("120/110"))
        assertTrue(ElderSosSms.SOS_LOCATION_TIMEOUT_MS > 0L &&
            ElderSosSms.SOS_LOCATION_TIMEOUT_MS < ElderSosSms.LOCATION_REQUEST_TIMEOUT_MS)
    }

    @Test
    fun firstRunPermissionsDone_wizardOnlyShowsUngrantedItems() {
        val items = ElderPermissions.itemsFor(34) // Android 14：含通知与全屏提醒
        val special = ElderPermissions.specialItemsFor(34)
        val grantedRuntime = items.associate { it.permission to true }
        val grantedSpecial = special.associate { it.key to true }
        assertTrue(ElderPermissions.pendingItems(items, grantedRuntime).isEmpty())
        assertTrue(ElderPermissions.pendingSpecialItems(special, grantedSpecial).isEmpty())

        val partial = mapOf(ElderPermissions.CALL.permission to true, ElderPermissions.CALL_LOG.permission to true)
        val pending = ElderPermissions.pendingItems(items, partial)
        assertEquals(items.size - 2, pending.size)
        assertFalse(pending.any { it.key == ElderPermissions.CALL.key })
        assertTrue(pending.any { it.key == ElderPermissions.LOCATION.key })
        val pendingSpecial = ElderPermissions.pendingSpecialItems(special, mapOf(ElderPermissions.BATTERY.key to true))
        assertEquals(special.size - 1, pendingSpecial.size)
        assertFalse(pendingSpecial.any { it.key == ElderPermissions.BATTERY.key })
    }

    @Test
    fun backupV11_roundTripsDualAppChoicesAndCleansBadData() {
        assertEquals(13, ElderBackup.BACKUP_VERSION)
        val raw = ElderDualAppLogic.withChoice(
            "", "com.tencent.mm", ElderDualAppLogic.SavedChoice(999, "com.tencent.mm/.ui.LauncherUI")
        )
        val data = ElderBackup.BackupData(
            tiles = listOf("@action/call"),
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = emptyList(),
            prefs = ElderBackup.PrefsSnapshot(dualAppChoicesRaw = raw),
        )
        val json = ElderBackup.build(data, "2026-12-27 20:00")
        assertEquals(ElderBackup.BACKUP_VERSION, json.optInt("version"))
        val parsed = ElderBackup.parse(json.toString())
        assertEquals(raw, parsed?.prefs?.dualAppChoicesRaw)

        // 旧版备份没有双开字段，回落空串；坏字符串被清洗掉
        json.optJSONObject("prefs")?.remove("dualAppChoicesRaw")
        assertEquals("", ElderBackup.parse(json.toString())?.prefs?.dualAppChoicesRaw)
        assertEquals("", ElderBackup.sanitizeDualAppChoices("x".repeat(9_000)))
        assertEquals("", ElderBackup.sanitizeDualAppChoices("bad\tline\nonly"))
    }
}
