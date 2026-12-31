package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.0：远程留言公告纯逻辑测试（指令解析、有效期、回执文案）。
 */
class ElderNoticeTest {

    // —— parseNotice ——
    @Test
    fun `留言指令带全角冒号可解析`() {
        assertEquals("明天上午9点去医院复查", ElderRemoteSms.parseNotice("留言：明天上午9点去医院复查"))
        assertEquals("#留言：明天上午9点去医院复查".let { ElderRemoteSms.parseNotice(it) }, "明天上午9点去医院复查")
    }

    @Test
    fun `公告指令带空格分隔可解析且保留内容空格`() {
        assertEquals("周三 上午 体检", ElderRemoteSms.parseNotice("公告 周三 上午 体检"))
    }

    @Test
    fun `井号加逗号分隔也认`() {
        assertEquals("记得吃药", ElderRemoteSms.parseNotice("#留言，记得吃药"))
    }

    @Test
    fun `跨行内容压成一行`() {
        assertEquals("第一行 第二行", ElderRemoteSms.parseNotice("留言：第一行\n第二行"))
    }

    @Test
    fun `聊天内容不误触发`() {
        assertNull(ElderRemoteSms.parseNotice("留言给我改天说")) // 前缀后没有分隔符
        assertNull(ElderRemoteSms.parseNotice("我不想留言了")) // 留言不在开头
        assertNull(ElderRemoteSms.parseNotice("留言：")) // 空正文
        assertNull(ElderRemoteSms.parseNotice(null))
        assertNull(ElderRemoteSms.parseNotice(""))
    }

    @Test
    fun `超长正文不触发`() {
        val long = "留言：" + "很".repeat(51)
        assertNull(ElderRemoteSms.parseNotice(long))
        assertEquals("很".repeat(50), ElderRemoteSms.parseNotice("留言：" + "很".repeat(50)))
    }

    @Test
    fun `普通短指令不被当成留言`() {
        assertNull(ElderRemoteSms.parseNotice("报平安"))
        assertNull(ElderRemoteSms.parseNotice("找手机"))
        assertEquals(ElderRemoteSms.Command.STATUS, ElderRemoteSms.parseCommand("报平安"))
    }

    // —— composeNoticeReply ——
    @Test
    fun `回执带正文前20字与省略号`() {
        val reply = ElderRemoteSms.composeNoticeReply("很".repeat(25), ok = true)
        assertTrue(reply.contains("「" + "很".repeat(20) + "」…"))
        assertTrue(reply.contains("72 小时"))
        val short = ElderRemoteSms.composeNoticeReply("记得吃药", ok = true)
        assertTrue(short.contains("「记得吃药」"))
        assertFalse(short.contains("…"))
    }

    @Test
    fun `回执失败时如实说明`() {
        val reply = ElderRemoteSms.composeNoticeReply("记得吃药", ok = false)
        assertTrue(reply.contains("没贴成功"))
    }

    // —— ElderNotice 有效期与文案 ——
    @Test
    fun `72小时内显示过期不显示`() {
        val setAt = 1_000_000_000L
        val dur = ElderNotice.DURATION_MS
        assertTrue(ElderNotice.shouldShow("内容", setAt, setAt + dur - 1))
        assertFalse(ElderNotice.shouldShow("内容", setAt, setAt + dur))
        assertFalse(ElderNotice.shouldShow("", setAt, setAt + 1))
        assertFalse(ElderNotice.shouldShow("内容", 0, setAt))
    }

    @Test
    fun `剩余时间文案分档`() {
        val setAt = 1_000_000_000L
        val h = 60 * 60 * 1000L
        assertEquals("还有 2 天有效", ElderNotice.remainText(setAt, setAt + 20 * h))
        assertEquals("还有 1 天有效", ElderNotice.remainText(setAt, setAt + 30 * h))
        assertEquals("今天内有效", ElderNotice.remainText(setAt, setAt + 50 * h))
        assertEquals("已过期", ElderNotice.remainText(setAt, setAt + ElderNotice.DURATION_MS))
    }

    @Test
    fun `看完确认文案截断`() {
        assertEquals("已看完「记得吃药」", ElderNotice.dismissConfirmText("记得吃药"))
        assertEquals("已看完「" + "早".repeat(12) + "」…", ElderNotice.dismissConfirmText("早".repeat(15)))
    }
}
