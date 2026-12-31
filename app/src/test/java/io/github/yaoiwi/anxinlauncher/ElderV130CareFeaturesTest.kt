package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.3.0 纯逻辑单测：铃声静音保护 / 家人新短信提醒 */
class ElderV130CareFeaturesTest {
    @Test
    fun `铃声静音判定与目标音量`() {
        assertTrue(ElderVolumeGuard.isRingSilent(0))
        assertTrue(ElderVolumeGuard.isRingSilent(-1))
        assertFalse(ElderVolumeGuard.isRingSilent(1))
        assertFalse(ElderVolumeGuard.isRingSilent(10))

        assertEquals(8, ElderVolumeGuard.targetVolume(0, 15))
        assertEquals(1, ElderVolumeGuard.targetVolume(0, 1))
        assertEquals(0, ElderVolumeGuard.targetVolume(0, 0))
        // 未静音时沿用「调大音量」磁贴步进
        assertEquals(8, ElderVolumeGuard.targetVolume(5, 15))
        assertEquals(15, ElderVolumeGuard.targetVolume(14, 15))
        assertTrue(ElderVolumeGuard.bannerText().contains("铃声"))
        assertTrue(ElderVolumeGuard.spokenText().contains("调大"))
    }

    @Test
    fun `家人短信未读计数有上限且不保存正文`() {
        assertEquals(1, ElderFamilySmsInbox.nextUnread(0))
        assertEquals(99, ElderFamilySmsInbox.nextUnread(98))
        assertEquals(99, ElderFamilySmsInbox.nextUnread(99))
        assertEquals(0, ElderFamilySmsInbox.nextUnread(-1))
        assertTrue(ElderFamilySmsInbox.bannerText(3).contains("3 条"))
    }
}
