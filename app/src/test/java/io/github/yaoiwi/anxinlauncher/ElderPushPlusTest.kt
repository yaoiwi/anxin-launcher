package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.11：微信通知（PushPlus 双通道）纯逻辑单测。
 * 令牌校验 / JSON 转义与请求体组装 / 响应受理判定 / 通道就绪判定。
 */
class ElderPushPlusTest {

    // —— isValidToken ——

    @Test
    fun `token_合法令牌通过`() {
        assertTrue(ElderPushPlus.isValidToken("ab12cd34ef567890ab12cd34ef567890"))
        assertTrue(ElderPushPlus.isValidToken("  ab12cd34ef567890ab12cd34ef567890  "))
        assertTrue(ElderPushPlus.isValidToken("ABCDEFGH"))
        assertTrue(ElderPushPlus.isValidToken("12345678"))
    }

    @Test
    fun `token_过短过长或空一律拒绝`() {
        assertFalse(ElderPushPlus.isValidToken(null))
        assertFalse(ElderPushPlus.isValidToken(""))
        assertFalse(ElderPushPlus.isValidToken("   "))
        assertFalse(ElderPushPlus.isValidToken("ab12cd3")) // 7 位，过短
        assertFalse(ElderPushPlus.isValidToken("a".repeat(65))) // 65 位，过长
    }

    @Test
    fun `token_内含空白或特殊字符拒绝`() {
        assertFalse(ElderPushPlus.isValidToken("ab12cd34 ef567890"))
        assertFalse(ElderPushPlus.isValidToken("ab12\ncd34ef5678"))
        assertFalse(ElderPushPlus.isValidToken("ab12+cd34ef5678"))
        assertFalse(ElderPushPlus.isValidToken("SPT_ab12cd34")) // 粘错成 WxPusher 的 SPT
    }

    // —— escapeJson ——

    @Test
    fun `转义_引号反斜杠换行制表符`() {
        assertEquals("a\\\"b", ElderPushPlus.escapeJson("a\"b"))
        assertEquals("a\\\\b", ElderPushPlus.escapeJson("a\\b"))
        assertEquals("a\\nb", ElderPushPlus.escapeJson("a\nb"))
        assertEquals("a\\rb", ElderPushPlus.escapeJson("a\rb"))
        assertEquals("a\\tb", ElderPushPlus.escapeJson("a\tb"))
    }

    @Test
    fun `转义_控制字符转unicode普通字符原样`() {
        assertEquals("\\u0001", ElderPushPlus.escapeJson("\u0001"))
        assertEquals("报平安 80% https://uri.amap.com", ElderPushPlus.escapeJson("报平安 80% https://uri.amap.com"))
    }

    // —— buildSendBody ——

    @Test
    fun `请求体_token内容标题与纯文本模板`() {
        val body = ElderPushPlus.buildSendBody("ab12cd34ef567890", "报平安\n电量 80%", "报平安")
        assertTrue(body.startsWith("{\"token\":\"ab12cd34ef567890\""))
        assertTrue(body.contains("\"content\":\"报平安\\n电量 80%\""))
        assertTrue(body.contains("\"title\":\"报平安\""))
        assertTrue(body.endsWith(",\"template\":\"txt\"}"))
    }

    @Test
    fun `请求体_空标题不带title字段`() {
        val body = ElderPushPlus.buildSendBody("ab12cd34ef567890", "hi", "   ")
        assertFalse(body.contains("title"))
    }

    @Test
    fun `请求体_标题截断到50字`() {
        val long = "长".repeat(60)
        val body = ElderPushPlus.buildSendBody("ab12cd34ef567890", "hi", long)
        assertTrue(body.contains("\"title\":\"" + "长".repeat(50)))
        assertFalse(body.contains("长".repeat(51)))
    }

    @Test
    fun `请求体_正文里的引号反斜杠被转义`() {
        val body = ElderPushPlus.buildSendBody("ab12cd34ef567890", "a\"b\\c")
        assertTrue(body.contains("\"content\":\"a\\\"b\\\\c\""))
    }

    // —— parseResponseOk ——

    @Test
    fun `响应_顶层code为200视为成功`() {
        assertTrue(ElderPushPlus.parseResponseOk("{\"code\":200,\"msg\":\"请求成功\",\"data\":\"x\"}"))
        assertTrue(ElderPushPlus.parseResponseOk("{ \"code\" : 200 }"))
    }

    @Test
    fun `响应_其余情况一律失败`() {
        assertFalse(ElderPushPlus.parseResponseOk("{\"code\":903,\"msg\":\"无效token\"}"))
        assertFalse(ElderPushPlus.parseResponseOk(""))
        assertFalse(ElderPushPlus.parseResponseOk(null))
        assertFalse(ElderPushPlus.parseResponseOk("<html>Bad Gateway</html>"))
    }

    // —— weChatReady ——

    @Test
    fun `就绪_开关与令牌都要有效`() {
        assertTrue(ElderPushPlus.weChatReady(true, "ab12cd34ef567890"))
        assertFalse(ElderPushPlus.weChatReady(false, "ab12cd34ef567890"))
        assertFalse(ElderPushPlus.weChatReady(true, ""))
        assertFalse(ElderPushPlus.weChatReady(true, "SPT_ab12cd34"))
    }

    // —— channelPlan（v1.4.14：优先级可配，成功即停）——

    @Test
    fun `顺序_微信优先且双通道就绪先微信后短信`() {
        assertEquals(
            listOf(ElderPushPlus.Channel.WECHAT, ElderPushPlus.Channel.SMS),
            ElderPushPlus.channelPlan(weChatFirst = true, weChatReady = true, smsReady = true),
        )
    }

    @Test
    fun `顺序_短信优先且双通道就绪先短信后微信`() {
        assertEquals(
            listOf(ElderPushPlus.Channel.SMS, ElderPushPlus.Channel.WECHAT),
            ElderPushPlus.channelPlan(weChatFirst = false, weChatReady = true, smsReady = true),
        )
    }

    @Test
    fun `顺序_微信优先但微信未就绪只发短信`() {
        assertEquals(
            listOf(ElderPushPlus.Channel.SMS),
            ElderPushPlus.channelPlan(weChatFirst = true, weChatReady = false, smsReady = true),
        )
    }

    @Test
    fun `顺序_短信优先但短信未就绪只推微信`() {
        assertEquals(
            listOf(ElderPushPlus.Channel.WECHAT),
            ElderPushPlus.channelPlan(weChatFirst = false, weChatReady = true, smsReady = false),
        )
    }

    @Test
    fun `顺序_两条都未就绪返回空计划`() {
        assertTrue(ElderPushPlus.channelPlan(true, false, false).isEmpty())
        assertTrue(ElderPushPlus.channelPlan(false, false, false).isEmpty())
    }

    // —— sosChannels（紧急求助：双通道同时发送，成功即停不适用）——

    @Test
    fun `求助_两条都就绪时短信与微信都要发`() {
        assertEquals(
            listOf(ElderPushPlus.Channel.SMS, ElderPushPlus.Channel.WECHAT),
            ElderSosSms.sosChannels(weChatReady = true, smsReady = true),
        )
    }

    @Test
    fun `求助_只有一条就绪时发那一条`() {
        assertEquals(
            listOf(ElderPushPlus.Channel.SMS),
            ElderSosSms.sosChannels(weChatReady = false, smsReady = true),
        )
        assertEquals(
            listOf(ElderPushPlus.Channel.WECHAT),
            ElderSosSms.sosChannels(weChatReady = true, smsReady = false),
        )
    }

    @Test
    fun `求助_两条都未就绪返回空计划`() {
        assertTrue(ElderSosSms.sosChannels(false, false).isEmpty())
    }
}
