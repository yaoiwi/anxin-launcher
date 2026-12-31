package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.4.8：一键自检纯逻辑——三大链路检查项、缺权限汇总与求助短信预览 */
class ElderSelfCheckTest {

    @Test
    fun `紧急求助链路_全部就绪时四项全过`() {
        val s = ElderSelfCheck.sosSection(
            sosEnabled = true, smsGranted = true, locationGranted = true, fineGranted = true,
            targetNames = listOf("老伴", "大儿子"),
        )
        assertTrue(s.allOk)
        assertEquals(0, s.pendingCount)
        assertTrue(s.items.first { it.key == "sos_targets" }.detail.contains("老伴"))
        assertTrue(s.items.first { it.key == "sos_location" }.detail.contains("精确定位"))
    }

    @Test
    fun `紧急求助链路_缺权限与缺接收人给出明确提示`() {
        val s = ElderSelfCheck.sosSection(
            sosEnabled = false, smsGranted = false, locationGranted = false, fineGranted = false,
            targetNames = emptyList(),
        )
        assertFalse(s.allOk)
        assertEquals(4, s.pendingCount)
        val sms = s.items.first { it.key == "sos_sms" }
        assertTrue(sms.detail.contains("权限管理"))
        assertTrue(s.items.first { it.key == "sos_targets" }.detail.contains("管理家人"))
        // 粗定位已给、精定位没给：算就绪（求助可用），但提示补开
        val coarse = ElderSelfCheck.sosSection(true, true, true, false, listOf("老伴"))
        assertTrue(coarse.items.first { it.key == "sos_location" }.ok)
        assertTrue(coarse.items.first { it.key == "sos_location" }.detail.contains("补开"))
    }

    @Test
    fun `报平安与自动报平安链路_状态与提示`() {
        val remote = ElderSelfCheck.remoteSection(
            remoteSmsEnabled = true, smsGranted = true,
            notificationAccess = false, locationGranted = false,
        )
        assertFalse(remote.allOk)
        assertTrue(remote.items.first { it.key == "remote_notification" }.detail.contains("找手机"))

        val autoOff = ElderSelfCheck.autoSection(false, "20:00", true, listOf("老伴"), null)
        assertTrue(autoOff.items.first { it.key == "auto_switch" }.detail.contains("未开启"))
        val autoOn = ElderSelfCheck.autoSection(true, "8:30", true, listOf("老伴"), "1月1日 20:00")
        assertTrue(autoOn.allOk)
        assertTrue(autoOn.items.first { it.key == "auto_switch" }.detail.contains("每天 08:30"))
        assertTrue(autoOn.items.first { it.key == "auto_switch" }.detail.contains("下次"))
    }

    @Test
    fun `缺权限汇总_只认权限类检查项`() {
        val sections = listOf(
            ElderSelfCheck.sosSection(true, false, true, true, listOf("老伴")),
            ElderSelfCheck.remoteSection(true, false, false, true),
            ElderSelfCheck.autoSection(true, "20:00", true, listOf("老伴"), "x"),
        )
        assertTrue(ElderSelfCheck.anyPermissionMissing(sections))
        // 接收人缺失不算权限问题
        val noTargets = listOf(ElderSelfCheck.sosSection(true, true, true, true, emptyList()))
        assertFalse(ElderSelfCheck.anyPermissionMissing(noTargets))
        // 全部就绪
        val allOk = listOf(
            ElderSelfCheck.sosSection(true, true, true, true, listOf("老伴")),
            ElderSelfCheck.remoteSection(true, true, true, true),
            ElderSelfCheck.autoSection(true, "20:00", true, listOf("老伴"), "x"),
        )
        assertFalse(ElderSelfCheck.anyPermissionMissing(allOk))
    }

    @Test
    fun `求助短信预览_结构与急救信息`() {
        // 无急救信息：只有求助与位置两段
        val plain = ElderSelfCheck.sosPreviewBody(null)
        assertTrue(plain.startsWith("紧急求助！"))
        assertTrue(plain.contains("当前位置"))
        assertFalse(plain.contains("急救信息"))
        // 信息卡填了内容：预览附「急救信息」行
        val withMed = ElderSelfCheck.sosPreviewBody("急救信息：血型 O；过敏 青霉素")
        assertTrue(withMed.contains("急救信息：血型 O"))
        // 与真实发送同源：composeBody 产出，保证预览即所得
        assertEquals(
            ElderSosSms.composeBody("当前位置：高德地图链接（发送时实时获取）", "急救信息：血型 O；过敏 青霉素"),
            withMed,
        )
    }
}
