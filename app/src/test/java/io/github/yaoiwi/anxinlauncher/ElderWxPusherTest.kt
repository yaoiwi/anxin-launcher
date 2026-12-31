package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.9：微信通知（WxPusher 双通道）纯逻辑单测。
 * 令牌校验 / JSON 转义与请求体组装 / 响应受理判定 / 通道就绪判定。
 */
class ElderWxPusherTest {

    // —— isValidSpt ——

    @Test
    fun `spt_合法令牌通过`() {
        assertTrue(ElderWxPusher.isValidSpt("SPT_ab12CD34EF56"))
        assertTrue(ElderWxPusher.isValidSpt("  SPT_ab12CD34EF56  "))
    }

    @Test
    fun `spt_前缀不对一律拒绝`() {
        assertFalse(ElderWxPusher.isValidSpt(null))
        assertFalse(ElderWxPusher.isValidSpt(""))
        assertFalse(ElderWxPusher.isValidSpt("   "))
        assertFalse(ElderWxPusher.isValidSpt("AT_xxxxxxxx"))
        assertFalse(ElderWxPusher.isValidSpt("spt_ab12cd34"))
        assertFalse(ElderWxPusher.isValidSpt("SPT_ab"))
    }

    @Test
    fun `spt_内含空白或特殊字符拒绝`() {
        assertFalse(ElderWxPusher.isValidSpt("SPT_ab cd12"))
        assertFalse(ElderWxPusher.isValidSpt("SPT_ab\ncd"))
        assertFalse(ElderWxPusher.isValidSpt("SPT_ab+cd"))
    }

    // —— escapeJson ——

    @Test
    fun `转义_引号反斜杠换行制表符`() {
        assertEquals("a\\\"b", ElderWxPusher.escapeJson("a\"b"))
        assertEquals("a\\\\b", ElderWxPusher.escapeJson("a\\b"))
        assertEquals("a\\nb", ElderWxPusher.escapeJson("a\nb"))
        assertEquals("a\\rb", ElderWxPusher.escapeJson("a\rb"))
        assertEquals("a\\tb", ElderWxPusher.escapeJson("a\tb"))
    }

    @Test
    fun `转义_控制字符转unicode普通字符原样`() {
        assertEquals("\\u0001", ElderWxPusher.escapeJson("\u0001"))
        assertEquals("报平安 80% https://uri.amap.com", ElderWxPusher.escapeJson("报平安 80% https://uri.amap.com"))
    }

    // —— buildSimplePushBody ——

    @Test
    fun `请求体_spt内容摘要与纯文本类型`() {
        val body = ElderWxPusher.buildSimplePushBody("SPT_x1", "报平安\n电量 80%", "报平安")
        assertTrue(body.startsWith("{\"spt\":\"SPT_x1\""))
        assertTrue(body.contains("\"content\":\"报平安\\n电量 80%\""))
        assertTrue(body.contains("\"summary\":\"报平安\""))
        assertTrue(body.endsWith(",\"contentType\":1}"))
    }

    @Test
    fun `请求体_空摘要不带summary字段`() {
        val body = ElderWxPusher.buildSimplePushBody("SPT_x1", "hi", "   ")
        assertFalse(body.contains("summary"))
    }

    @Test
    fun `请求体_摘要截断到90字`() {
        val long = "长".repeat(120)
        val body = ElderWxPusher.buildSimplePushBody("SPT_x1", "hi", long)
        assertTrue(body.contains("\"summary\":\"" + "长".repeat(90)))
        assertFalse(body.contains("长".repeat(91)))
    }

    @Test
    fun `请求体_正文里的引号反斜杠被转义`() {
        val body = ElderWxPusher.buildSimplePushBody("SPT_x1", "a\"b\\c")
        assertTrue(body.contains("\"content\":\"a\\\"b\\\\c\""))
    }

    // —— parseResponseOk ——

    @Test
    fun `响应_顶层code为1000视为受理`() {
        assertTrue(ElderWxPusher.parseResponseOk("{\"code\":1000,\"msg\":\"处理成功\",\"success\":true}"))
        assertTrue(ElderWxPusher.parseResponseOk("{ \"code\" : 1000 }"))
    }

    @Test
    fun `响应_其余情况一律失败`() {
        assertFalse(ElderWxPusher.parseResponseOk("{\"code\":1001,\"msg\":\"令牌无效\"}"))
        assertFalse(ElderWxPusher.parseResponseOk(""))
        assertFalse(ElderWxPusher.parseResponseOk(null))
        assertFalse(ElderWxPusher.parseResponseOk("<html>Bad Gateway</html>"))
    }

    // —— weChatReady ——

    @Test
    fun `就绪_开关与令牌都要有效`() {
        assertTrue(ElderWxPusher.weChatReady(true, "SPT_valid1"))
        assertFalse(ElderWxPusher.weChatReady(false, "SPT_valid1"))
        assertFalse(ElderWxPusher.weChatReady(true, ""))
        assertFalse(ElderWxPusher.weChatReady(true, "AT_xxxxxxxx"))
    }
}
