package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.2.0 纯逻辑单测：通讯录联系人来电识别、家人优先、日志脱敏 */
class ElderV200LogicTest {
    private val family = listOf(
        FamilyContact(id = "f1", name = "大女儿", phone = "13800138000", wechatName = "女儿"),
    )

    @Test
    fun `通讯录联系人来电报姓名而非陌生提醒`() {
        assertEquals("王阿姨来电话了，快接电话", ElderCallerAnnouncer.contactAnnouncement(" 王阿姨 "))
        assertEquals("", ElderCallerAnnouncer.contactAnnouncement(null))
        assertEquals("", ElderCallerAnnouncer.contactAnnouncement("   "))
        assertEquals(
            "一二三四五六七八九十十一来电话了，快接电话",
            ElderCallerAnnouncer.contactAnnouncement("一二三四五六七八九十十一十二三四"),
        )

        val text = ElderCallerAnnouncer.announcementFor(
            number = "010-8888-6666",
            contacts = family,
            announceFamily = true,
            warnStranger = true,
            contactName = "王阿姨",
        )
        assertEquals("王阿姨来电话了，快接电话", text)
        assertFalse(text.contains("陌生"))
        assertFalse(text.contains("转账"))

        // 关闭陌生提醒后，非家人（含通讯录联系人）都不播
        assertEquals(
            "",
            ElderCallerAnnouncer.announcementFor("01088886666", family, true, false, "王阿姨"),
        )
        // 通讯录查不到或未授权：回落陌生号码提醒
        assertEquals(
            ElderCallerAnnouncer.STRANGER_TEXT,
            ElderCallerAnnouncer.announcementFor("01088886666", family, true, true, null),
        )
        assertEquals(
            ElderCallerAnnouncer.STRANGER_TEXT,
            ElderCallerAnnouncer.announcementFor("01088886666", family, true, true, "  "),
        )
    }

    @Test
    fun `家人名单优先于通讯录姓名且受家人播报开关控制`() {
        assertEquals(
            "大女儿来电话了，快接电话",
            ElderCallerAnnouncer.announcementFor("13800138000", family, true, true, "另一个名字"),
        )
        assertEquals(
            "",
            ElderCallerAnnouncer.announcementFor("13800138000", family, false, true, "王阿姨"),
        )
        assertEquals(
            "",
            ElderCallerAnnouncer.announcementFor(null, family, true, true, "王阿姨"),
        )
        assertTrue(ElderCallerAnnouncer.normalize("+86 138-0013-8000").isNotEmpty())
    }

    @Test
    fun `来电日志按家人_通讯录_陌生分别脱敏`() {
        assertEquals("家人来电播报：大**（号码尾号 8000）", ElderCallerAnnouncer.logLine("大女儿", "8000", "王阿姨"))
        assertEquals("通讯录联系人来电播报：王**（号码尾号 6666）", ElderCallerAnnouncer.logLine(null, "6666", "王阿姨"))
        assertEquals("陌生来电播报（号码尾号 6666）", ElderCallerAnnouncer.logLine(null, "6666", null))
        assertEquals("陌生来电播报（号码尾号 6666）", ElderCallerAnnouncer.logLine("  ", "6666", "  "))
        assertFalse(ElderCallerAnnouncer.logLine(null, "6666", "王阿姨").contains("王阿姨"))
    }
}
