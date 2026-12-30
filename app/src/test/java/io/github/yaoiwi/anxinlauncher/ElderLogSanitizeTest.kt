package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.1.4：日志导出脱敏的纯逻辑测试 */
class ElderLogSanitizeTest {
    private val header =
        "===== 安心桌面日志 12-30 10:00:00 =====" +
            "\n手机=Xiaomi 14 Ultra(brand=Xiaomi,device=aurora,hardware=qcom) | " +
            "Android=16(SDK 36) | 构建=OS1.0.3.0.TNCNXM/2.0 | " +
            "屏幕=1440x3200@3.00 | 安心桌面=1.1.3(104) | 微信=8.0.52(2800) | " +
            "电话卡=账户=[tel:+8613800138000(卡槽1)] 选中=tel:+8613800138000(卡1,默认)"

    @Test
    fun hidesDeviceIdentifiersButKeepsTroubleshootingContext() {
        val out = ElderLog.sanitizeForExport(header)
        assertFalse(out.contains("device=aurora"))
        assertFalse(out.contains("hardware=qcom"))
        assertFalse(out.contains("OS1.0.3.0.TNCNXM"))
        assertFalse(out.contains("tel:+8613800138000"))
        assertFalse(out.contains("电话卡=账户="))
        assertTrue(out.contains("手机=Xiaomi 14 Ultra"))
        assertTrue(out.contains("Android=16(SDK 36)"))
        assertTrue(out.contains("安心桌面=1.1.3(104)"))
        assertTrue(out.contains("微信=8.0.52(2800)"))
        assertTrue(out.contains("电话卡=***"))
    }

    @Test
    fun masksPhoneTailAndFullMobileNumbers() {
        val raw = "12-30 [CALL] 家人来电播报：张**（号码尾号 8000）\n" + "12-30 [SMS] 联系人 13800138000 报平安"
        val out = ElderLog.sanitizeForExport(raw)
        assertTrue(out.contains("号码尾号 ****"))
        assertFalse(out.contains("8000）"))
        assertFalse(out.contains("13800138000"))
        assertTrue(out.contains("1**********"))
    }

    @Test
    fun stripsSchemeQueryButKeepsSchemeAndPath() {
        val raw =
            "12-30 [QR] 支付宝：scheme 直达 alipays://platformapi/startapp?appId=20000067&saId=20000123\n" +
                "12-30 [QR] scheme 打开失败(alipayqr://platformapi/startapp?appId=20000067)：ActivityNotFound"
        val out = ElderLog.sanitizeForExport(raw)
        assertTrue(out.contains("alipays://platformapi/startapp?<已隐藏>"))
        assertTrue(out.contains("alipayqr://platformapi/startapp?<已隐藏>"))
        assertFalse(out.contains("appId="))
        assertFalse(out.contains("saId="))
    }

    @Test
    fun masksWeChatContactNamesAndNodeTexts() {
        val raw =
            "12-30 [WX] 搜索框写入第1次: 当前='王秀兰' 目标='王秀兰' focused=true 结果=true rect=[0,0][100,50]\n" +
                "12-30 [WX] 命中联系人「王秀兰」第1次 点击成功 rect=[1,2][3,4] 文本字数=3\n" +
                "12-30 [WX] 任务结束(用时 900ms): 微信里没找到「王秀兰」，请子女在「管理家人」里填对微信备注名\n" +
                "12-30 [WX] 命中联系人「李建国」第2次 点击成功 rect=[1,2][3,4] 文本='李建国(妈妈)'"
        val out = ElderLog.sanitizeForExport(raw)
        assertFalse(out.contains("王秀兰"))
        assertFalse(out.contains("李建国"))
        assertFalse(out.contains("妈妈"))
        assertTrue(out.contains("当前='***'"))
        assertTrue(out.contains("rect=[0,0][100,50]"))
        assertTrue(out.contains("文本字数=3"))
        assertTrue(out.contains("管理家人"))
        // 源头未脱敏的旧日志也能在导出时兜住
        assertEquals(raw, ElderLog.sanitizeForExport(raw, hideDevice = false))
        assertFalse(ElderLog.maskSensitiveFields(raw).contains("王秀兰"))
    }

    @Test
    fun optOutReturnsOriginalText() {
        assertEquals(header, ElderLog.sanitizeForExport(header, hideDevice = false))
        assertEquals("", ElderLog.sanitizeForExport(""))
    }
}
