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
    fun locationFixChoice_prefersHigherAccuracy() {
        // v1.4.5：窗口期内挑精度最高的 fix，不再「第一个就用」被先到的网络定位占住
        // 800 米的网络定位 vs 25 米的 GPS：选 GPS
        assertTrue(ElderSosSms.isBetterFix(25f, 2_000L, curAccuracyM = 800f, curTimeMs = 1_000L))
        // 反过来：已有 25 米的好结果，晚到的 300 米网络定位不该顶掉它
        assertFalse(ElderSosSms.isBetterFix(300f, 3_000L, curAccuracyM = 25f, curTimeMs = 2_000L))
        // 精度相同取更新的
        assertTrue(ElderSosSms.isBetterFix(40f, 5_000L, curAccuracyM = 40f, curTimeMs = 4_000L))
        // 精度未知（<=0）排在任何有精度值的 fix 之后
        assertFalse(ElderSosSms.isBetterFix(0f, 6_000L, curAccuracyM = 60f, curTimeMs = 5_000L))
        assertTrue(ElderSosSms.isBetterFix(60f, 6_000L, curAccuracyM = 0f, curTimeMs = 5_000L))
        // 无任何已记录 fix 时接受第一个
        assertTrue(ElderSosSms.isBetterFix(500f, 1_000L, curAccuracyM = null, curTimeMs = 0L))
    }

    @Test
    fun locationGoodAccuracyThreshold_isSane() {
        // 精度阈值应在「比网络定位典型误差小、比室内 GPS 噪声大」的合理区间
        assertTrue(ElderSosSms.GOOD_ACCURACY_M in 20f..100f)
        assertTrue(ElderSosSms.SOS_LOCATION_TIMEOUT_MS >= 8_000L) // 给 GPS 冷启动留出时间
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
        assertEquals(15, ElderBackup.BACKUP_VERSION)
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
