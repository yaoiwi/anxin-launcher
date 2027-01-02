package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger

/** 推送通道的一个输入项（纯数据，供设置页与校验复用） */
data class PushField(
    val key: String,
    val label: String,
    val placeholder: String,
)

/** 组装好的 HTTP 请求（纯数据，方便 JVM 单测断言） */
data class PushHttpRequest(
    val url: String,
    val contentType: String,
    val body: String,
    val headers: Map<String, String> = emptyMap(),
)

/**
 * v1.5.0：支持的远程推送通道；可同时启用多个，报平安与紧急求助都会发往所有已启用通道。
 */
enum class PushProvider(
    val id: String,
    val label: String,
    val summary: String,
    val guide: String,
    val fields: List<PushField>,
) {
    BARK(
        id = "bark",
        label = "Bark（iPhone 推送）",
        summary = "推送到 iPhone 的 Bark App，免费、直达通知栏",
        guide = "iPhone 安装 Bark App，复制首页的推送地址（如 https://api.day.app/你的密钥）粘贴到下面；也可只填密钥，默认用官方服务器。",
        fields = listOf(
            PushField("key", "Bark 推送地址或设备密钥", "https://api.day.app/你的密钥"),
        ),
    ),
    WECOM(
        id = "wecom",
        label = "企业微信机器人",
        summary = "推送到企业微信群里的机器人",
        guide = "在企业微信群添加「群机器人」，复制 Webhook 地址粘贴到下面；消息会发到该群。",
        fields = listOf(
            PushField("webhook", "机器人 Webhook 地址", "https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=..."),
        ),
    ),
    DINGTALK(
        id = "dingtalk",
        label = "钉钉机器人",
        summary = "推送到钉钉群里的自定义机器人",
        guide = "在钉钉群添加「自定义机器人」，安全设置选「自定义关键词」并填「安心桌面」，复制 Webhook 地址粘贴到下面。",
        fields = listOf(
            PushField("webhook", "机器人 Webhook 地址", "https://oapi.dingtalk.com/robot/send?access_token=..."),
        ),
    ),
    FEISHU(
        id = "feishu",
        label = "飞书机器人",
        summary = "推送到飞书群里的自定义机器人",
        guide = "在飞书群添加「自定义机器人」，复制 Webhook 地址粘贴到下面；消息会发到该群。",
        fields = listOf(
            PushField("webhook", "机器人 Webhook 地址", "https://open.feishu.cn/open-apis/bot/v2/hook/..."),
        ),
    ),
    SERVERCHAN(
        id = "serverchan",
        label = "Server酱",
        summary = "推送到微信（Server酱），免费额度有限",
        guide = "在 sct.ftqq.com 用微信扫码登录，复制 SendKey（SCT 开头）粘贴到下面；消息会发到你的微信。",
        fields = listOf(
            PushField("sendkey", "Server酱 SendKey", "SCT 开头的 SendKey"),
        ),
    ),
    PUSHPLUS(
        id = "pushplus",
        label = "PushPlus（微信）",
        summary = "推送到微信公众号「pushplus 推送加」",
        guide = "1. 家人用微信关注公众号「pushplus 推送加」；\n2. 在官网 www.pushplus.plus 微信登录，首页复制推送令牌（token）；\n3. 粘贴到下面保存。注意：需完成实名认证后才能发消息。",
        fields = listOf(
            PushField("token", "PushPlus 推送令牌（token）", "pushplus.plus 官网复制的 token"),
        ),
    ),
    TELEGRAM(
        id = "telegram",
        label = "Telegram",
        summary = "通过 Telegram 机器人推送到私聊、群或频道",
        guide = "在 Telegram 找 @BotFather 创建机器人拿到 Bot Token；给机器人发一条消息或把它拉进群，再填 Chat ID（个人可找 @userinfobot 查询，群 ID 为负数，频道也可填 @频道名）。国内网络可能需要特殊网络环境。",
        fields = listOf(
            PushField("token", "机器人 Token", "123456789:ABCdef..."),
            PushField("chat_id", "Chat ID 或 @频道名", "如 123456789、-1001234567890 或 @mychannel"),
        ),
    ),
    WEBHOOK(
        id = "webhook",
        label = "自定义 Webhook",
        summary = "POST JSON 到你自己的地址（可接自建服务 / 自动化）",
        guide = "填写你自己的 https 地址，会以 POST 发送 JSON：{\"title\":\"标题\",\"content\":\"正文\",\"source\":\"anxin-launcher\",\"timestamp\":毫秒时间戳}；可选填 Bearer 令牌，会放进 Authorization 请求头。",
        fields = listOf(
            PushField("url", "Webhook 地址（必须 https）", "https://example.com/hook"),
            PushField("secret", "可选：Authorization Bearer 令牌", "留空则不带认证头"),
        ),
    );

    companion object {
        fun fromId(id: String): PushProvider? = values().firstOrNull { it.id == id }
    }
}

/** Bark 推送目标：服务器根地址 + 设备密钥 */
data class BarkTarget(val baseUrl: String, val key: String)

/**
 * v1.4.17：多渠道推送的纯函数与派发器。
 *
 *  - 报平安 / 每日自动报平安：所有已启用且配置完整的推送通道同时发送，任一通道成功就不再发短信，全部失败才回落短信；
 *  - 紧急求助：短信与所有已启用推送通道同时发送（互不等待），任一通道失败不影响其它通道；
 *  - 新增通道：Bark、企业微信机器人、钉钉机器人、飞书机器人、Server酱、PushPlus、Telegram、自定义 Webhook。
 */
object ElderPush {
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 12_000

    private val mainHandler: Handler by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { Handler(Looper.getMainLooper()) }

    // —— 纯函数：校验 / 解析 ——

    private val KEY_RE = Regex("[A-Za-z0-9_-]{8,128}")
    private val TELEGRAM_TOKEN_RE = Regex("\\d{5,}:[A-Za-z0-9_-]{20,}")
    private val TELEGRAM_CHAT_RE = Regex("-?\\d{1,20}|@[A-Za-z0-9_]{3,64}")
    private val SERVERCHAN_KEY_RE = Regex("[A-Za-z0-9_-]{8,80}")

    private fun isHttpsUrl(raw: String): Boolean {
        val s = raw.trim()
        if (s.isEmpty() || s.any { it.isWhitespace() }) return false
        return try {
            val u = URI(s)
            u.scheme.equals("https", ignoreCase = true) && !u.host.isNullOrBlank()
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * 解析 Bark 输入（纯函数）：
     *  - 只填密钥（8–128 位字母数字下划线短横线）→ 官方服务器 https://api.day.app；
     *  - 填完整地址 https://api.day.app/密钥（可带后面的标题路径）或自建服务器地址 → 取第一个路径段作密钥。
     */
    fun parseBarkTarget(raw: String): BarkTarget? {
        val s = raw.trim()
        if (s.isEmpty() || s.any { it.isWhitespace() }) return null
        if (!s.contains("://")) {
            return if (KEY_RE.matches(s)) BarkTarget("https://api.day.app", s) else null
        }
        return try {
            val u = URI(s)
            if (!u.scheme.equals("https", ignoreCase = true)) return null
            val host = u.host ?: return null
            if (host.isBlank()) return null
            val key = u.path.orEmpty().trim('/').split('/').firstOrNull().orEmpty()
            if (!KEY_RE.matches(key)) return null
            val port = if (u.port > 0) ":${u.port}" else ""
            BarkTarget("https://$host$port", key)
        } catch (_: Throwable) {
            null
        }
    }

    /** 校验通道配置（纯函数）：返回 null 表示配置完整可用，否则返回给用户看的具体原因 */
    fun validateConfig(provider: PushProvider, cfg: Map<String, String>): String? {
        fun v(key: String) = cfg[key].orEmpty().trim()
        return when (provider) {
            PushProvider.BARK ->
                if (parseBarkTarget(v("key")) != null) null
                else "请填写 Bark 推送地址（https://api.day.app/密钥）或 8 位以上设备密钥"
            PushProvider.WECOM ->
                if (isHttpsUrl(v("webhook"))) null else "请填写以 https:// 开头的企业微信机器人 Webhook 地址"
            PushProvider.DINGTALK ->
                if (isHttpsUrl(v("webhook"))) null else "请填写以 https:// 开头的钉钉机器人 Webhook 地址"
            PushProvider.FEISHU ->
                if (isHttpsUrl(v("webhook"))) null else "请填写以 https:// 开头的飞书机器人 Webhook 地址"
            PushProvider.SERVERCHAN ->
                if (SERVERCHAN_KEY_RE.matches(v("sendkey"))) null else "请填写 Server酱 SendKey（SCT 开头，8 位以上字母数字）"
            PushProvider.PUSHPLUS ->
                if (ElderPushPlus.isValidToken(v("token"))) null
                else "令牌格式不对：应为 pushplus.plus 官网复制的 token（8–64 位字母数字）"
            PushProvider.TELEGRAM -> when {
                !TELEGRAM_TOKEN_RE.matches(v("token")) -> "机器人 Token 格式不对，应类似 123456789:ABCdef..."
                !TELEGRAM_CHAT_RE.matches(v("chat_id")) -> "Chat ID 格式不对，应类似 123456789、-1001234567890 或 @mychannel"
                else -> null
            }
            PushProvider.WEBHOOK ->
                if (isHttpsUrl(v("url"))) null else "请填写以 https:// 开头的 Webhook 地址"
        }
    }

    fun isConfigured(provider: PushProvider, cfg: Map<String, String>): Boolean =
        validateConfig(provider, cfg) == null

    /** 组装推送 HTTP 请求（纯函数）；配置不完整返回 null */
    fun buildRequest(
        provider: PushProvider,
        cfg: Map<String, String>,
        title: String,
        content: String,
        nowMs: Long = System.currentTimeMillis(),
    ): PushHttpRequest? {
        if (validateConfig(provider, cfg) != null) return null
        fun v(key: String) = cfg[key].orEmpty().trim()
        val esc = ElderPushPlus::escapeJson
        val t = title.trim()
        val combined = if (t.isEmpty()) content else "$t\n$content"
        return when (provider) {
            PushProvider.BARK -> {
                val target = parseBarkTarget(v("key")) ?: return null
                val title2 = t.ifEmpty { "安心桌面" }.take(50)
                PushHttpRequest(
                    url = "${target.baseUrl}/push",
                    contentType = "application/json; charset=utf-8",
                    body = "{\"device_key\":\"${esc(target.key)}\",\"title\":\"${esc(title2)}\"," +
                        "\"body\":\"${esc(content)}\",\"group\":\"安心桌面\"}",
                )
            }
            PushProvider.WECOM -> PushHttpRequest(
                url = v("webhook"),
                contentType = "application/json; charset=utf-8",
                body = "{\"msgtype\":\"text\",\"text\":{\"content\":\"${esc(combined)}\"}}",
            )
            PushProvider.DINGTALK -> PushHttpRequest(
                url = v("webhook"),
                contentType = "application/json; charset=utf-8",
                body = "{\"msgtype\":\"text\",\"text\":{\"content\":\"${esc(combined)}\"}}",
            )
            PushProvider.FEISHU -> PushHttpRequest(
                url = v("webhook"),
                contentType = "application/json; charset=utf-8",
                body = "{\"msg_type\":\"text\",\"content\":{\"text\":\"${esc(combined)}\"}}",
            )
            PushProvider.SERVERCHAN -> {
                val key = v("sendkey")
                val host = if (key.startsWith("sct", ignoreCase = true)) "https://sctapi.ftqq.com" else "https://sc.ftqq.com"
                val form = "title=" + URLEncoder.encode(t.ifEmpty { "安心桌面" }.take(50), "UTF-8") +
                    "&desp=" + URLEncoder.encode(content, "UTF-8")
                PushHttpRequest(
                    url = "$host/$key.send",
                    contentType = "application/x-www-form-urlencoded; charset=utf-8",
                    body = form,
                )
            }
            PushProvider.PUSHPLUS -> PushHttpRequest(
                url = ElderPushPlus.API_SEND,
                contentType = "application/json; charset=utf-8",
                body = ElderPushPlus.buildSendBody(v("token"), content, title),
            )
            PushProvider.TELEGRAM -> PushHttpRequest(
                url = "https://api.telegram.org/bot${v("token")}/sendMessage",
                contentType = "application/json; charset=utf-8",
                body = "{\"chat_id\":\"${esc(v("chat_id"))}\",\"text\":\"${esc(combined)}\"}",
            )
            PushProvider.WEBHOOK -> {
                val headers = v("secret").let { if (it.isEmpty()) emptyMap() else mapOf("Authorization" to "Bearer $it") }
                PushHttpRequest(
                    url = v("url"),
                    contentType = "application/json; charset=utf-8",
                    body = "{\"title\":\"${esc(t)}\",\"content\":\"${esc(content)}\"," +
                        "\"source\":\"anxin-launcher\",\"timestamp\":$nowMs}",
                    headers = headers,
                )
            }
        }
    }

    /** 判定渠道响应是否受理成功（纯函数）：先看 HTTP 状态码，再按各平台返回体约定判断 */
    fun isAccepted(provider: PushProvider, httpCode: Int, responseBody: String?): Boolean {
        if (httpCode !in 200..299) return false
        val body = responseBody.orEmpty()
        return when (provider) {
            PushProvider.PUSHPLUS -> ElderPushPlus.parseResponseOk(body)
            PushProvider.BARK -> Regex("\"code\"\\s*:\\s*(\\d+)").find(body)?.groupValues?.get(1) == "200"
            PushProvider.WECOM, PushProvider.DINGTALK ->
                Regex("\"errcode\"\\s*:\\s*(-?\\d+)").find(body)?.groupValues?.get(1) == "0"
            PushProvider.FEISHU -> {
                val m = Regex("\"(?:code|StatusCode)\"\\s*:\\s*(-?\\d+)").find(body)
                m != null && m.groupValues[1] == "0"
            }
            PushProvider.SERVERCHAN -> {
                val m = Regex("\"(?:code|errno)\"\\s*:\\s*(-?\\d+)").find(body)
                m != null && m.groupValues[1] == "0"
            }
            PushProvider.TELEGRAM -> Regex("\"ok\"\\s*:\\s*true").containsMatchIn(body)
            PushProvider.WEBHOOK -> true
        }
    }

    // —— Android 侧：读取配置与发送 ——

    fun enabledProviders(prefs: ElderPrefs): List<PushProvider> = try {
        PushProvider.values().filter { p ->
            prefs.isPushChannelEnabled(p) && isConfigured(p, prefs.pushConfig(p))
        }
    } catch (_: Throwable) {
        emptyList()
    }

    /** 远程推送是否可用：总开关打开且至少有一个已启用、配置完整的通道 */
    fun pushReady(prefs: ElderPrefs): Boolean =
        try { prefs.wxNotifyEnabled && enabledProviders(prefs).isNotEmpty() } catch (_: Throwable) { false }

    fun pushReady(context: Context): Boolean = try {
        pushReady(ElderPrefs(context.applicationContext))
    } catch (_: Throwable) {
        false
    }

    /** 单个通道发送（测试按钮也走这里）；回调在主线程 */
    fun sendToProvider(
        app: Context,
        provider: PushProvider,
        cfg: Map<String, String>,
        content: String,
        title: String? = null,
        onResult: (Boolean) -> Unit = {},
    ) {
        val ctx = app.applicationContext
        val t = title.orEmpty()
        val req = buildRequest(provider, cfg, t, content)
        if (req == null) {
            mainHandler.post { try { onResult(false) } catch (_: Throwable) {} }
            return
        }
        Thread {
            val ok = execute(ctx, provider, req)
            mainHandler.post { try { onResult(ok) } catch (_: Throwable) {} }
        }.start()
    }

    /**
     * 紧急求助：所有已启用通道并行发送、互不等待；回调在主线程给出成功通道数 / 尝试通道数。
     */
    fun sendAll(app: Context, content: String, title: String, onDone: (okCount: Int, total: Int) -> Unit) {
        val ctx = app.applicationContext
        val requests = try {
            val prefs = ElderPrefs(ctx)
            enabledProviders(prefs).mapNotNull { p ->
                buildRequest(p, prefs.pushConfig(p), title, content)?.let { p to it }
            }
        } catch (_: Throwable) {
            emptyList()
        }
        if (requests.isEmpty()) {
            mainHandler.post { try { onDone(0, 0) } catch (_: Throwable) {} }
            return
        }
        val total = requests.size
        val remaining = AtomicInteger(total)
        val okCount = AtomicInteger(0)
        for ((provider, req) in requests) {
            Thread {
                if (execute(ctx, provider, req)) okCount.incrementAndGet()
                if (remaining.decrementAndGet() == 0) {
                    val ok = okCount.get()
                    mainHandler.post { try { onDone(ok, total) } catch (_: Throwable) {} }
                }
            }.start()
        }
    }

    /** 紧急求助专用：所有推送通道并行尽力发送，结果只记日志，不影响短信通道 */
    fun sendSos(app: Context, content: String, title: String, onDone: ((okCount: Int, total: Int) -> Unit)? = null) {
        sendAll(app, content, title) { ok, total ->
            if (total > 0) {
                ElderLog.log(app, "PUSH", "求助推送：成功 $ok/$total 个通道")
            }
            onDone?.invoke(ok, total)
        }
    }

    /**
     * 报平安 / 每日自动报平安（v1.5.0）：
     *  - 所有已启用推送通道**同时发送**；
     *  - 任一通道受理成功就不发短信；
     *  - 全部失败或未配置推送通道时，才回落到短信。
     * 回调在主线程：pushOkCount=成功的推送通道数，smsOkCount=回落短信实际发出位数。
     */
    fun sendCheckIn(
        app: Context,
        content: String,
        title: String,
        smsPhones: List<String>,
        onDone: (pushOkCount: Int, smsOkCount: Int) -> Unit,
    ) {
        val ctx = app.applicationContext
        if (!pushReady(ctx)) {
            onDone(0, sendSmsToAll(app, content, smsPhones))
            return
        }
        sendAll(app, content, title) { okCount, _ ->
            if (okCount > 0) {
                ElderLog.log(ctx, "PUSH", "报平安推送：成功 $okCount 个通道，不再发短信")
                onDone(okCount, 0)
            } else {
                ElderLog.log(ctx, "PUSH", "报平安推送全部失败，回落短信")
                onDone(0, sendSmsToAll(app, content, smsPhones))
            }
        }
    }

    private fun sendSmsToAll(app: Context, body: String, phones: List<String>): Int =
        phones.count { ElderRemoteSms.sendSms(app, it, body) }

    /** 同步执行一条推送请求（工作线程内调用） */
    private fun execute(app: Context, provider: PushProvider, req: PushHttpRequest): Boolean {
        return try {
            val conn = URL(req.url).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", req.contentType)
            for ((k, v) in req.headers) conn.setRequestProperty(k, v)
            conn.outputStream.use { it.write(req.body.toByteArray(Charsets.UTF_8)) }
            val code = try { conn.responseCode } catch (_: Throwable) { -1 }
            val body = try {
                conn.inputStream.bufferedReader().readText()
            } catch (_: Throwable) {
                try { conn.errorStream?.bufferedReader()?.readText().orEmpty() } catch (_: Throwable) { "" }
            }
            val ok = isAccepted(provider, code, body)
            ElderLog.log(app, "PUSH", "${provider.label}推送${if (ok) "已受理" else "未受理（HTTP $code）"}")
            ok
        } catch (t: Throwable) {
            ElderLog.log(app, "PUSH", "${provider.label}推送异常：${t.javaClass.simpleName}")
            false
        }
    }
}
