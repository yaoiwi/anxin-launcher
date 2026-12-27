package io.github.yaoiwi.anxinlauncher

import io.github.yaoiwi.anxinlauncher.ui.ElderHomeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.36：「客厅大屏」主题（原名「大图标」，替换大字单列）纯逻辑与数据兼容 */
class ElderV1536LogicTest {

    @Test
    fun homeStyle_replacesSingleWithBigIcon_andKeepsRange() {
        assertEquals(0, ElderHomeStyle.CLASSIC)
        assertEquals(1, ElderHomeStyle.WINDOWS)
        assertEquals(2, ElderHomeStyle.BIG_ICON)
        assertEquals("简约卡片", ElderHomeStyle.label(ElderHomeStyle.CLASSIC))
        assertEquals("Windows 开始屏幕", ElderHomeStyle.label(ElderHomeStyle.WINDOWS))
        assertEquals("客厅大屏", ElderHomeStyle.label(ElderHomeStyle.BIG_ICON))
        assertEquals(0, ElderHomeStyle.clamp(-5))
        assertEquals(2, ElderHomeStyle.clamp(99))
        assertEquals(2, ElderHomeStyle.clamp(2))
    }

    @Test
    fun homeStyle_renamedToLivingRoomLargeScreen_andSearchable() {
        // v0.15.37：显示名「大图标」改为「客厅大屏」，枚举值与 homeStyle=2 兼容不变
        assertEquals("客厅大屏", ElderHomeStyle.label(ElderHomeStyle.BIG_ICON))
        assertTrue(ElderSettingsSearch("客厅大屏").matches(ElderSettingsKeywords.HOME_STYLE))
        assertTrue(ElderSettingsSearch("客厅").matches(ElderSettingsKeywords.HOME_STYLE))
        assertTrue(ElderSettingsSearch("大图标").matches(ElderSettingsKeywords.HOME_STYLE))
        assertTrue(ElderBigIconCreditsContainsNewName())
    }

    private fun ElderBigIconCreditsContainsNewName(): Boolean =
        ElderCredits.libraries.any { it.name.contains("客厅大屏") && it.license == "MIT" }

    @Test
    fun glyphPath_coversEveryBuiltInAction_andLeavesAppsToTheirRealIcon() {
        ElderGuard.ACTION_KEYS.forEach { key ->
            assertNotNull("内置动作缺少客厅大屏图形：$key", ElderBigTileLogic.glyphPath(key))
        }
        val callPerson = ElderGuard.callPersonKey("13800138000")
        val wxVoicePerson = ElderGuard.wxPersonKey(voice = true, contactId = "c1")
        val wxVideoPerson = ElderGuard.wxPersonKey(voice = false, contactId = "c2")
        assertNotNull(ElderBigTileLogic.glyphPath(callPerson!!))
        assertNotNull(ElderBigTileLogic.glyphPath(wxVoicePerson!!))
        assertNotNull(ElderBigTileLogic.glyphPath(wxVideoPerson!!))
        // 第三方应用不画通用图形，直接显示已安装 App 的官方图标
        assertNull(ElderBigTileLogic.glyphPath("com.ss.android.ugc.aweme"))
        assertNull(ElderBigTileLogic.glyphPath("com.tencent.mm"))
        // 未知自定义动作回落到通用窗口图形，不会空白
        val fallbackAction = ElderBigTileLogic.glyphPath("@action/something_new")
        assertNotNull(fallbackAction)
        // 指定家人的快捷拨号 / 微信卡必须用电话类图形，不能落到通用窗口兜底
        assertEquals(
            ElderBigTileLogic.glyphPath(ElderGuard.ACTION_DIAL),
            ElderBigTileLogic.glyphPath(callPerson),
        )
        assertNotEquals(fallbackAction, ElderBigTileLogic.glyphPath(callPerson))
        // 微信扫一扫 / 支付宝扫一扫 / 付款码必须用不同图形，避免两块扫一扫分不清
        val wxScan = ElderBigTileLogic.glyphPath(ElderGuard.ACTION_WX_SCAN)
        val aliScan = ElderBigTileLogic.glyphPath(ElderGuard.ACTION_ALIPAY_SCAN)
        val wxPay = ElderBigTileLogic.glyphPath(ElderGuard.ACTION_WX_PAY)
        assertNotEquals(wxScan, aliScan)
        assertNotEquals(wxScan, wxPay)
        assertNotEquals(aliScan, wxPay)
    }

    @Test
    fun gradientFor_usesSemanticColors_andOverridePaletteWins() {
        val family = ElderBigTileLogic.gradientFor(ElderGuard.ACTION_FAMILY)
        val dial = ElderBigTileLogic.gradientFor(ElderGuard.ACTION_DIAL)
        assertNotEquals(family, dial)
        assertNotEquals(family.startArgb, family.endArgb)
        assertEquals(0xFF31D982L, ElderBigTileLogic.gradientFor(ElderGuard.ACTION_WX_CALL).startArgb)
        assertEquals(0xFF0A8A4EL, ElderBigTileLogic.gradientFor(ElderGuard.ACTION_WX_CALL).endArgb)
        // 微信 / 支付宝同是付款码：图形相同但品牌底色不同
        assertNotEquals(
            ElderBigTileLogic.gradientFor(ElderGuard.ACTION_WX_PAY),
            ElderBigTileLogic.gradientFor(ElderGuard.ACTION_ALIPAY_PAY),
        )
        // 手动配色优先：同一色板序号对任何卡片都给出同一组渐变，且由图块纯色派生成亮 → 深
        val overrideFamily = ElderBigTileLogic.gradientFor(ElderGuard.ACTION_FAMILY, 0)
        val overrideDial = ElderBigTileLogic.gradientFor(ElderGuard.ACTION_DIAL, 0)
        assertEquals(overrideFamily, overrideDial)
        assertNotEquals(overrideFamily.startArgb, overrideFamily.endArgb)
        assertNotEquals(0xFF0074D2L, overrideFamily.startArgb)
        // 非法色板序号忽略，回落默认语义色
        assertEquals(
            family,
            ElderBigTileLogic.gradientFor(ElderGuard.ACTION_FAMILY, 99),
        )
        // 第三方应用默认深色底，真实应用图标保持彩色
        val app = ElderBigTileLogic.gradientFor("com.ss.android.ugc.aweme")
        assertTrue(app.startArgb != app.endArgb)
    }

    @Test
    fun blendArgb_mixesChannelsWithClamp() {
        assertEquals(0xFF7F7F7FL, ElderBigTileLogic.blendArgb(0xFF000000L, 0xFFFFFFFFL, 0.5f))
        assertEquals(0xFFCFD6DDL, ElderBigTileLogic.blendArgb(0xFF123456L, 0xFFFFFFFFL, 0.8f))
        assertEquals(0xFF000000L, ElderBigTileLogic.blendArgb(0xFF000000L, 0xFFFFFFFFL, -1f))
        assertEquals(0xFFFFFFFFL, ElderBigTileLogic.blendArgb(0xFF000000L, 0xFFFFFFFFL, 2f))
    }

    @Test
    fun grid_twoColumnsSquareTiles_andLabelBlockGeometry() {
        assertEquals(0, ElderBigTileLogic.rows(0))
        assertEquals(1, ElderBigTileLogic.rows(1))
        assertEquals(1, ElderBigTileLogic.rows(2))
        assertEquals(3, ElderBigTileLogic.rows(6))
        assertEquals(4, ElderBigTileLogic.rows(7))
        assertEquals(158f, ElderBigTileLogic.tileWidthDp(328f, 12f), 0.001f)
        assertEquals(60f, ElderBigTileLogic.tileWidthDp(0f), 0.001f)
        assertEquals(16f, ElderBigTileLogic.labelSp(0), 0.001f)
        assertEquals(18.56f, ElderBigTileLogic.labelSp(1), 0.001f)
        assertEquals(21.12f, ElderBigTileLogic.labelSp(2), 0.001f)
        val rowH = ElderBigTileLogic.rowHeightDp(158f, 0)
        assertEquals(158f + 7f + 20f, rowH, 0.001f)
        val bounds = ElderBigTileLogic.rowBounds(158f, 0, 3, 16f)
        assertEquals(3, bounds.size)
        assertEquals(0f, bounds[0].first, 0.001f)
        assertEquals(rowH, bounds[0].second, 0.001f)
        assertEquals(rowH + 16f, bounds[1].first, 0.001f)
        assertEquals(2 * (rowH + 16f) + rowH, bounds[2].second, 0.001f)
    }

    @Test
    fun backup_value2NowMeansBigIcon_withoutBumpingBackupVersion() {
        // 不升级备份版本：旧备份里 homeStyle = 2 仍合法，在新版直接按「客厅大屏」生效
        val data = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_WX_CALL),
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = emptyList(),
            prefs = ElderBackup.PrefsSnapshot(homeStyle = ElderHomeStyle.BIG_ICON),
        )
        val parsed = ElderBackup.parse(ElderBackup.build(data, "2026-12-27 14:00").toString())
        assertNotNull(parsed)
        assertEquals(ElderHomeStyle.BIG_ICON, parsed!!.prefs.homeStyle)
        val bad = parsed.copy(prefs = parsed.prefs.copy(homeStyle = 9))
        val clamped = ElderBackup.parse(ElderBackup.build(bad, "2026-12-27 14:00").toString())
        assertEquals(ElderHomeStyle.BIG_ICON, clamped!!.prefs.homeStyle)
    }

    @Test
    fun credits_listPhosphorIconsUnderMit() {
        assertTrue(
            ElderCredits.libraries.any { it.name.contains("Phosphor") && it.license == "MIT" }
        )
    }
}
