package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.1.0/v1.1.1：高清视频通话自动点按的纯逻辑单测 */
class ElderVideoCallLogicTest {

    @Test
    fun `电话界面包名识别_包含厂商通话界面且排除本应用与微信支付宝`() {
        listOf(
            "com.android.incallui",
            "com.android.contacts",
            "com.android.phone",
            "com.android.server.telecom",
            "com.miui.incallui",
            "com.samsung.android.dialer",
        ).forEach { assertTrue("应识别电话界面: $it", VideoCallAutoLogic.isPhoneUiPackage(it)) }
        listOf(
            null,
            "",
            "   ",
            "com.tencent.mm",
            "com.eg.android.AlipayGphone",
            "io.github.yaoiwi.anxinlauncher",
            "com.miui.home",
        ).forEach { assertFalse("不应识别: $it", VideoCallAutoLogic.isPhoneUiPackage(it)) }
    }

    @Test
    fun `视频通话按钮文案匹配_只认视频通话不误点高清通话状态`() {
        listOf("视频通话", "高清视频通话", "5G视频通话", "视频通话按钮", " 视频 通话 ").forEach {
            assertTrue("应命中按钮文案: $it", VideoCallAutoLogic.isVideoCallLabel(it))
        }
        listOf(
            null,
            "",
            "高清通话",
            "视频",
            "视频通话记录",
            "录音",
            "挂断",
            "视频通话设置",
            "语音通话",
        ).forEach { assertFalse("不应命中: $it", VideoCallAutoLogic.isVideoCallLabel(it)) }
    }

    @Test
    fun `设置搜索能用打视频等词搜到通话助手`() {
        listOf("打视频", "打语音", "高清视频", "电话视频").forEach {
            assertTrue("搜索词应命中: $it", ElderSettingsKeywords.WX_HELPER.contains(it))
        }
    }

    @Test
    fun `诊断文本与等待常量在合理范围`() {
        assertTrue(VideoCallAutoLogic.looksVideoRelated("视频通话"))
        assertTrue(VideoCallAutoLogic.looksVideoRelated("高清视频通话"))
        assertFalse(VideoCallAutoLogic.looksVideoRelated("录音"))
        assertFalse(VideoCallAutoLogic.looksVideoRelated(null))
        // v1.1.2：等待上限收窄到 40 秒，避免长时间残留把后面的语音电话/来电误点成视频
        assertTrue(VideoCallAutoLogic.WATCH_TIMEOUT_MS in 30_000L..45_000L)
        assertTrue(VideoCallAutoLogic.WATCH_TICK_MS in 300L..1_500L)
        assertTrue(VideoCallAutoLogic.WATCH_TICK_MS < VideoCallAutoLogic.WATCH_TIMEOUT_MS)
    }

    @Test
    fun `只有明确选择打视频且无障碍已连接才启动视频等待`() {
        assertTrue(VideoCallAutoLogic.shouldWatch(videoRequested = true, serviceConnected = true))
        assertFalse(VideoCallAutoLogic.shouldWatch(videoRequested = false, serviceConnected = true))
        assertFalse(VideoCallAutoLogic.shouldWatch(videoRequested = true, serviceConnected = false))
        assertFalse(VideoCallAutoLogic.shouldWatch(videoRequested = false, serviceConnected = false))
    }

    @Test
    fun `旧备份含已废弃的videoCallAuto字段仍可解析_新导出不再包含`() {
        // v11 旧备份带 videoCallAuto 字段：解析时直接忽略，其余字段照常恢复
        val old = JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE)
            .put("version", 11)
            .put("prefs", JSONObject().put("fontTier", 1).put("videoCallAuto", true))
        val parsedOld = ElderBackup.parse(old.toString())
        assertTrue(parsedOld != null)
        assertEquals(1, parsedOld!!.prefs.fontTier)

        // v12 新导出的备份不再写入该废弃字段
        val built = ElderBackup.build(
            ElderBackup.BackupData(
                tiles = listOf(ElderGuard.ACTION_DIAL),
                labels = emptyMap(),
                infoCard = ElderInfoCard(),
                family = emptyList(),
                prefs = ElderBackup.PrefsSnapshot(),
            ),
            "2026-12-29 13:00",
        )
        assertFalse(built.getJSONObject("prefs").has("videoCallAuto"))
    }
}
