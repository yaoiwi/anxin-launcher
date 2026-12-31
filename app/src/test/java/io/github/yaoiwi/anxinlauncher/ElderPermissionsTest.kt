package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.5.4：首次使用权限清单与授权结果推导 */
class ElderPermissionsTest {

    @Test
    fun `权限清单_Android13以下不含通知权限`() {
        assertEquals(5, ElderPermissions.itemsFor(26).size)
        assertEquals(6, ElderPermissions.itemsFor(33).size)
        assertFalse(ElderPermissions.itemsFor(32).any { it.key == "notification" })
        assertTrue(ElderPermissions.itemsFor(33).any { it.key == "notification" })
    }

    @Test
    fun `一次请求_汇总全部支持权限且不重复`() {
        val p26 = ElderPermissions.allPermissions(26)
        assertEquals(6, p26.size) // 定位项同时申请粗定位与精确定位
        assertEquals(6, p26.toSet().size)
        assertFalse(android.Manifest.permission.POST_NOTIFICATIONS in p26)
        assertTrue(android.Manifest.permission.ACCESS_FINE_LOCATION in p26)

        val p33 = ElderPermissions.allPermissions(33)
        assertEquals(7, p33.size)
        assertEquals(7, p33.toSet().size)
        assertTrue(android.Manifest.permission.POST_NOTIFICATIONS in p33)
    }

    @Test
    fun `授权结果_全部允许时开启一键直拨与SOS短信`() {
        val status = ElderPermissions.allPermissions(33).associateWith { true }
        val outcome = ElderPermissions.evaluate(33, status)
        assertTrue(outcome.directDial)
        assertTrue(outcome.sosAutoSms)
        assertEquals(6, outcome.grantedCount)
        assertEquals(6, outcome.totalCount)
    }

    @Test
    fun `精确定位补开_粗定位已允许但精定位缺失时提示升级`() {
        val loc = ElderPermissions.LOCATION
        val coarse = loc.permission
        val fine = android.Manifest.permission.ACCESS_FINE_LOCATION
        // v1.4.5：只允许了粗定位 → 提供补开精确定位入口
        assertTrue(ElderPermissions.needsUpgrade(loc, mapOf(coarse to true)))
        // 两项都允许 → 无需升级
        assertFalse(ElderPermissions.needsUpgrade(loc, mapOf(coarse to true, fine to true)))
        // 主权限还没给 → 走正常「允许」流程，不算升级
        assertFalse(ElderPermissions.needsUpgrade(loc, mapOf(coarse to false)))
        // 无附加权限的项永远不升级
        assertFalse(ElderPermissions.needsUpgrade(ElderPermissions.CALL, mapOf(ElderPermissions.CALL.permission to true)))
    }

    @Test
    fun `授权结果_部分允许时仅在对应权限就绪`() {
        val status = mapOf(
            android.Manifest.permission.SEND_SMS to true,
            android.Manifest.permission.CALL_PHONE to false,
        )
        val outcome = ElderPermissions.evaluate(33, status)
        assertFalse(outcome.directDial)
        assertTrue(outcome.sosAutoSms)
        assertEquals(1, outcome.grantedCount)
        assertEquals(6, outcome.totalCount)

        val none = ElderPermissions.evaluate(26, emptyMap())
        assertFalse(none.directDial)
        assertFalse(none.sosAutoSms)
        assertEquals(0, none.grantedCount)
        assertEquals(5, none.totalCount)
    }

    @Test
    fun `特殊授权清单_全屏提醒仅Android14以上且各项唯一`() {
        val s26 = ElderPermissions.specialItemsFor(26)
        val s33 = ElderPermissions.specialItemsFor(33)
        val s34 = ElderPermissions.specialItemsFor(34)
        assertEquals(3, s26.size)
        assertEquals(3, s33.size)
        assertEquals(4, s34.size)
        assertFalse(s33.any { it.key == "fullscreen" })
        assertTrue(s34.any { it.key == "fullscreen" })
        listOf("notification_access", "accessibility", "battery").forEach { key ->
            assertTrue(s26.any { it.key == key })
        }
        assertEquals(
            ElderPermissions.SPECIAL_ITEMS.size,
            ElderPermissions.SPECIAL_ITEMS.map { it.key }.distinct().size,
        )
        assertTrue(ElderPermissions.SPECIAL_ITEMS.all {
            it.title.isNotBlank() && it.reason.isNotBlank()
        })
    }

    @Test
    fun `单项状态_按权限判定`() {
        val status = mapOf(android.Manifest.permission.CALL_PHONE to true)
        assertTrue(ElderPermissions.isGranted(ElderPermissions.CALL, status))
        assertFalse(ElderPermissions.isGranted(ElderPermissions.LOCATION, status))
        assertFalse(ElderPermissions.isGranted(ElderPermissions.DEFAULT_SIM, status))
        assertTrue(
            ElderPermissions.isGranted(
                ElderPermissions.DEFAULT_SIM,
                mapOf(android.Manifest.permission.READ_PHONE_STATE to true),
            )
        )
    }
}
