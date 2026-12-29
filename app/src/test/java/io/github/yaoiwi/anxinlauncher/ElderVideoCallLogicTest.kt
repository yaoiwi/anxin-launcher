package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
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
    fun `诊断文本与等待常量在合理范围`() {
        assertTrue(VideoCallAutoLogic.looksVideoRelated("视频通话"))
        assertTrue(VideoCallAutoLogic.looksVideoRelated("高清视频通话"))
        assertFalse(VideoCallAutoLogic.looksVideoRelated("录音"))
        assertFalse(VideoCallAutoLogic.looksVideoRelated(null))
        assertTrue(VideoCallAutoLogic.WATCH_TIMEOUT_MS in 30_000L..120_000L)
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
    fun `备份往返保留高清视频通话开关_旧备份默认关闭`() {
        val data = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_DIAL),
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = emptyList(),
            prefs = ElderBackup.PrefsSnapshot(videoCallAuto = true),
        )
        val parsed = ElderBackup.parse(ElderBackup.build(data, "2026-12-29 13:00").toString())
        assertTrue(parsed != null)
        assertTrue(parsed!!.prefs.videoCallAuto)

        val old = JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE)
            .put("version", 11)
            .put("prefs", JSONObject().put("fontTier", 0))
        val parsedOld = ElderBackup.parse(old.toString())
        assertTrue(parsedOld != null)
        assertFalse(parsedOld!!.prefs.videoCallAuto)
    }
}
