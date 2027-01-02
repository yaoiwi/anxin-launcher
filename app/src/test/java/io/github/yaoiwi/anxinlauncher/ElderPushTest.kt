package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.17：多渠道推送（PushPlus / Bark / 企业微信 / 钉钉 / 飞书 / Server酱 / Telegram / Webhook）纯逻辑单测。
 */
class ElderPushTest {

    // —— 通道清单 ——

    @Test
    fun `通道清单_八种通道齐全且PushPlus排首位`() {
        val all = PushProvider.values()
        assertEquals(8, all.size)
        assertEquals(8, all.map { it.id }.toSet().size)
        assertEquals(8, all.map { it.label }.toSet().size)
        assertTrue(all.all { it.fields.isNotEmpty() && it.guide.isNotBlank() && it.summary.isNotBlank() })
        assertEquals(PushProvider.PUSHPLUS, all.first())
    }

    // —— Bark 解析 ——

    @Test
    fun `Bark_只填密钥使用官方服务器`() {
        val t = ElderPush.parseBarkTarget("AbCdEf123456")
        assertNotNull(t)
        assertEquals("https://api.day.app", t!!.baseUrl)
        assertEquals("AbCdEf123456", t.key)
    }

    @Test
    fun `Bark_完整地址提取服务器与首段密钥`() {
        val t = ElderPush.parseBarkTarget("https://api.day.app/AbCdEf123456/报平安")
        assertNotNull(t)
        assertEquals("https://api.day.app", t!!.baseUrl)
        assertEquals("AbCdEf123456", t.key)
    }

    @Test
    fun `Bark_自建服务器保留端口`() {
        val t = ElderPush.parseBarkTarget("https://push.example.com:8443/AbCdEf123456")
        assertNotNull(t)
        assertEquals("https://push.example.com:8443", t!!.baseUrl)
        assertEquals("AbCdEf123456", t.key)
    }

    @Test
    fun `Bark_非法输入拒绝`() {
        assertNull(ElderPush.parseBarkTarget(""))
        assertNull(ElderPush.parseBarkTarget("short"))
        assertNull(ElderPush.parseBarkTarget("AbCdEf123456 额外"))
        assertNull(ElderPush.parseBarkTarget("http://api.day.app/AbCdEf123456"))
        assertNull(ElderPush.parseBarkTarget("https://api.day.app/"))
        assertNull(ElderPush.parseBarkTarget("https://api.day.app/bad key!"))
    }

    // —— 配置校验 ——

    @Test
    fun `校验_各通道合法配置通过`() {
        val ok = mapOf(
            PushProvider.BARK to mapOf("key" to "AbCdEf123456"),
            PushProvider.WECOM to mapOf("webhook" to "https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=abc"),
            PushProvider.DINGTALK to mapOf("webhook" to "https://oapi.dingtalk.com/robot/send?access_token=abc"),
            PushProvider.FEISHU to mapOf("webhook" to "https://open.feishu.cn/open-apis/bot/v2/hook/abc"),
            PushProvider.SERVERCHAN to mapOf("sendkey" to "SCT123456Tabcdef"),
            PushProvider.PUSHPLUS to mapOf("token" to "ab12cd34ef567890ab12cd34ef567890"),
            PushProvider.TELEGRAM to mapOf("token" to "123456789:ABCdefGHIjklMNOpqrSTUvwx", "chat_id" to "-1001234567890"),
            PushProvider.WEBHOOK to mapOf("url" to "https://example.com/hook", "secret" to ""),
        )
        for ((p, cfg) in ok) {
            assertNull("${p.label} 应通过校验", ElderPush.validateConfig(p, cfg))
            assertTrue(ElderPush.isConfigured(p, cfg))
        }
    }

    @Test
    fun `校验_必填缺失或格式错误给出原因`() {
        assertNotNull(ElderPush.validateConfig(PushProvider.BARK, mapOf("key" to "x")))
        assertNotNull(ElderPush.validateConfig(PushProvider.WECOM, mapOf("webhook" to "http://example.com/hook")))
        assertNotNull(ElderPush.validateConfig(PushProvider.DINGTALK, mapOf("webhook" to "")))
        assertNotNull(ElderPush.validateConfig(PushProvider.FEISHU, mapOf("webhook" to "not-a-url")))
        assertNotNull(ElderPush.validateConfig(PushProvider.SERVERCHAN, mapOf("sendkey" to "短")))
        assertNotNull(ElderPush.validateConfig(PushProvider.PUSHPLUS, mapOf("token" to "SPT_ab12cd34")))
        assertNotNull(ElderPush.validateConfig(PushProvider.WEBHOOK, mapOf("url" to "http://example.com/hook")))
    }

    @Test
    fun `校验_Telegram令牌与聊天ID`() {
        val token = "123456789:ABCdefGHIjklMNOpqrSTUvwx"
        assertNull(ElderPush.validateConfig(PushProvider.TELEGRAM, mapOf("token" to token, "chat_id" to "123456789")))
        assertNull(ElderPush.validateConfig(PushProvider.TELEGRAM, mapOf("token" to token, "chat_id" to "@mychannel")))
        assertNotNull(ElderPush.validateConfig(PushProvider.TELEGRAM, mapOf("token" to "bad", "chat_id" to "123456789")))
        assertNotNull(ElderPush.validateConfig(PushProvider.TELEGRAM, mapOf("token" to token, "chat_id" to "含 空格")))
        assertNotNull(ElderPush.validateConfig(PushProvider.TELEGRAM, mapOf("token" to token, "chat_id" to "")))
    }

    // —— 请求组装 ——

    @Test
    fun `Bark_请求地址与JSON字段`() {
        val req = ElderPush.buildRequest(
            PushProvider.BARK,
            mapOf("key" to "https://api.day.app/AbCdEf123456"),
            "报平安",
            "电量 80%\n位置 https://uri.amap.com/marker?position=116,39",
            1_700_000_000_000L,
        )
        assertNotNull(req)
        assertEquals("https://api.day.app/push", req!!.url)
        assertTrue(req.body.contains("\"device_key\":\"AbCdEf123456\""))
        assertTrue(req.body.contains("\"title\":\"报平安\""))
        assertTrue(req.body.contains("\"body\":\"电量 80%\\n位置"))
        assertTrue(req.body.contains("\"group\":\"安心桌面\""))
    }

    @Test
    fun `企业微信与钉钉_文本消息包含标题与正文`() {
        for (p in listOf(PushProvider.WECOM, PushProvider.DINGTALK)) {
            val url = "https://example.com/hook?key=abc"
            val req = ElderPush.buildRequest(p, mapOf("webhook" to url), "紧急求助", "当前位置：abc", 0L)
            assertNotNull(req)
            assertEquals(url, req!!.url)
            assertTrue(req.body.contains("\"msgtype\":\"text\""))
            assertTrue(req.body.contains("\"content\":\"紧急求助\\n当前位置：abc\""))
        }
    }

    @Test
    fun `飞书_请求体使用msg_type与text`() {
        val req = ElderPush.buildRequest(
            PushProvider.FEISHU,
            mapOf("webhook" to "https://open.feishu.cn/open-apis/bot/v2/hook/abc"),
            "报平安",
            "一切都好",
            0L,
        )
        assertNotNull(req)
        assertTrue(req!!.body.contains("\"msg_type\":\"text\""))
        assertTrue(req.body.contains("\"text\":\"报平安\\n一切都好\""))
    }

    @Test
    fun `Server酱_SCT用新域名并表单编码`() {
        val req = ElderPush.buildRequest(
            PushProvider.SERVERCHAN,
            mapOf("sendkey" to "SCT123456Tabcdef"),
            "报平安",
            "电量 80%",
            0L,
        )
        assertNotNull(req)
        assertEquals("https://sctapi.ftqq.com/SCT123456Tabcdef.send", req!!.url)
        assertTrue(req.contentType.startsWith("application/x-www-form-urlencoded"))
        assertTrue(req.body.startsWith("title="))
        assertTrue(req.body.contains("&desp="))
        assertTrue(req.body.contains("80%25"))

        // v1.5.1：非 SCT 开头的旧 key 不再放行（旧 sc.ftqq.com 已停用，避免静默失败）
        val legacy = ElderPush.buildRequest(PushProvider.SERVERCHAN, mapOf("sendkey" to "abcdef123456"), "t", "c", 0L)
        assertNull(legacy)
        assertNotNull(ElderPush.validateConfig(PushProvider.SERVERCHAN, mapOf("sendkey" to "abcdef123456")))
        // 大小写不敏感也要放行并统一走新域名
        val lower = ElderPush.buildRequest(PushProvider.SERVERCHAN, mapOf("sendkey" to "sct123456tabcdef"), "t", "c", 0L)
        assertEquals("https://sctapi.ftqq.com/sct123456tabcdef.send", lower!!.url)
    }

    @Test
    fun `PushPlus_沿用原有请求体`() {
        val req = ElderPush.buildRequest(
            PushProvider.PUSHPLUS,
            mapOf("token" to "ab12cd34ef567890"),
            "报平安",
            "hi",
            0L,
        )
        assertNotNull(req)
        assertEquals(ElderPushPlus.API_SEND, req!!.url)
        assertEquals(ElderPushPlus.buildSendBody("ab12cd34ef567890", "hi", "报平安"), req.body)
    }

    @Test
    fun `Telegram_请求地址与chat_id`() {
        val req = ElderPush.buildRequest(
            PushProvider.TELEGRAM,
            mapOf("token" to "123456789:ABCdefGHIjklMNOpqrSTUvwx", "chat_id" to "-1001234567890"),
            "紧急求助",
            "请尽快联系",
            0L,
        )
        assertNotNull(req)
        assertEquals("https://api.telegram.org/bot123456789:ABCdefGHIjklMNOpqrSTUvwx/sendMessage", req!!.url)
        assertTrue(req.body.contains("\"chat_id\":\"-1001234567890\""))
        assertTrue(req.body.contains("\"text\":\"紧急求助\\n请尽快联系\""))
    }

    @Test
    fun `Webhook_请求体与可选认证头`() {
        val req = ElderPush.buildRequest(
            PushProvider.WEBHOOK,
            mapOf("url" to "https://example.com/hook", "secret" to "s3cret"),
            "报平安",
            "电量 80%",
            1_700_000_000_000L,
        )
        assertNotNull(req)
        assertEquals("https://example.com/hook", req!!.url)
        assertEquals("Bearer s3cret", req.headers["Authorization"])
        assertTrue(req.body.contains("\"title\":\"报平安\""))
        assertTrue(req.body.contains("\"content\":\"电量 80%\""))
        assertTrue(req.body.contains("\"source\":\"anxin-launcher\""))
        assertTrue(req.body.contains("\"timestamp\":1700000000000"))

        val noSecret = ElderPush.buildRequest(
            PushProvider.WEBHOOK,
            mapOf("url" to "https://example.com/hook", "secret" to "   "),
            "t", "c", 0L,
        )
        assertTrue(noSecret!!.headers.isEmpty())
    }

    @Test
    fun `配置不完整时不组装请求`() {
        for (p in PushProvider.values()) {
            assertNull(ElderPush.buildRequest(p, emptyMap(), "t", "c", 0L))
        }
    }

    // —— 响应判定 ——

    @Test
    fun `响应判定_各平台成功与失败`() {
        assertTrue(ElderPush.isAccepted(PushProvider.PUSHPLUS, 200, "{\"code\":200}"))
        assertFalse(ElderPush.isAccepted(PushProvider.PUSHPLUS, 200, "{\"code\":903}"))

        assertTrue(ElderPush.isAccepted(PushProvider.BARK, 200, "{\"code\":200,\"message\":\"success\"}"))
        assertFalse(ElderPush.isAccepted(PushProvider.BARK, 200, "{\"code\":400,\"message\":\"bad key\"}"))

        assertTrue(ElderPush.isAccepted(PushProvider.WECOM, 200, "{\"errcode\":0,\"errmsg\":\"ok\"}"))
        assertFalse(ElderPush.isAccepted(PushProvider.WECOM, 200, "{\"errcode\":93000,\"errmsg\":\"invalid\"}"))
        assertTrue(ElderPush.isAccepted(PushProvider.DINGTALK, 200, "{\"errcode\":0,\"errmsg\":\"ok\"}"))
        assertFalse(ElderPush.isAccepted(PushProvider.DINGTALK, 200, "{\"errcode\":310000}"))

        assertTrue(ElderPush.isAccepted(PushProvider.FEISHU, 200, "{\"code\":0,\"msg\":\"success\"}"))
        assertTrue(ElderPush.isAccepted(PushProvider.FEISHU, 200, "{\"StatusCode\":0,\"StatusMessage\":\"success\"}"))
        assertFalse(ElderPush.isAccepted(PushProvider.FEISHU, 200, "{\"code\":19001}"))

        assertTrue(ElderPush.isAccepted(PushProvider.SERVERCHAN, 200, "{\"code\":0,\"message\":\"\"}"))
        assertTrue(ElderPush.isAccepted(PushProvider.SERVERCHAN, 200, "{\"errno\":0,\"errmsg\":\"success\"}"))
        assertFalse(ElderPush.isAccepted(PushProvider.SERVERCHAN, 200, "{\"code\":40001}"))

        assertTrue(ElderPush.isAccepted(PushProvider.TELEGRAM, 200, "{\"ok\":true,\"result\":{}}"))
        assertFalse(ElderPush.isAccepted(PushProvider.TELEGRAM, 401, "{\"ok\":false}"))
        assertFalse(ElderPush.isAccepted(PushProvider.TELEGRAM, 200, "{\"ok\":false}"))

        assertTrue(ElderPush.isAccepted(PushProvider.WEBHOOK, 200, ""))
        assertTrue(ElderPush.isAccepted(PushProvider.WEBHOOK, 204, ""))
        assertFalse(ElderPush.isAccepted(PushProvider.WEBHOOK, 500, "error"))
        assertFalse(ElderPush.isAccepted(PushProvider.WEBHOOK, 302, ""))
    }

    @Test
    fun `响应判定_非2xx一律失败`() {
        for (p in PushProvider.values()) {
            assertFalse(ElderPush.isAccepted(p, 404, "{\"code\":0,\"errcode\":0,\"ok\":true}"))
            assertFalse(ElderPush.isAccepted(p, 0, ""))
        }
    }
}
