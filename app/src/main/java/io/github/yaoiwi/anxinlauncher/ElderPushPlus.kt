package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL

/**
 * v1.4.11：微信通知改用 PushPlus（推送加）通道（默认关闭，子女显式开启），替代 v1.4.9 的 WxPusher。
 *
 * 家人操作更简单：微信扫码关注公众号「pushplus 推送加」→ 官网（https://www.pushplus.plus）
 * 微信登录后在首页复制自己的 token 填进设置页即可，不用安装任何 App。
 * 本 App 只发一条 HTTPS 请求，全程不登录、不读取微信。
 *
 *  - 报平安 / 每日自动报平安：微信优先，推送失败自动回落短信（省短信费且家人必看）；
 *  - 紧急求助：短信永远先发（保命消息不能赌微信），配置了微信时同时尽力推一条到家人微信；
 *  - 注意：PushPlus 要求完成实名认证后才能调用发送接口（2024-08 起），免费条数有限，
 *    超限由短信兜底，不影响保命链路；
 *  - 隐私：开启并配置 token 后，报平安/求助正文（含位置链接）经 PushPlus 服务器中转，
 *    未配置时完全不联网，与 v1.4.8 之前一致。见 COMPLIANCE.md。
 */
object ElderPushPlus {
    /** PushPlus 一对一消息接口（官方文档：https://pushplus.plus/push1.html） */
    const val API_SEND = "https://www.pushplus.plus/send"

    /** 消息标题截断上限（保守取值，避免超长被拒） */
    const val TITLE_MAX = 50

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    private val mainHandler: Handler by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { Handler(Looper.getMainLooper()) }

    // —— 纯函数（JVM 单测覆盖） ——

    /** PushPlus token 校验（纯函数）：8–64 位字母数字（官网 token 为 32 位十六进制，宽松接受），防手滑粘贴错内容 */
    fun isValidToken(token: String?): Boolean {
        val s = token?.trim().orEmpty()
        if (s.length !in 8..64) return false
        return s.all { it.isLetterOrDigit() }
    }

    /** JSON 字符串转义（纯函数）：手工拼请求体，不依赖 Android 的 org.json（JVM 单测可跑） */
    fun escapeJson(s: String): String = buildString(s.length + 8) {
        for (c in s) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> {
                    if (c < ' ') append(String.format(java.util.Locale.US, "\\u%04x", c.code))
                    else append(c)
                }
            }
        }
    }

    /** 组发送请求体（纯函数）：template=txt 纯文本；title 为空则不带 */
    fun buildSendBody(token: String, content: String, title: String? = null): String {
        val sb = StringBuilder("{\"token\":\"")
            .append(escapeJson(token.trim()))
            .append("\",\"content\":\"")
            .append(escapeJson(content))
            .append('"')
        val t = title?.trim().orEmpty()
        if (t.isNotEmpty()) {
            sb.append(",\"title\":\"").append(escapeJson(t.take(TITLE_MAX))).append('"')
        }
        sb.append(",\"template\":\"txt\"}")
        return sb.toString()
    }

    /**
     * 判断响应是否受理成功（纯函数）：取响应里第一个 "code" 字段（顶层），200 表示请求成功。
     * 失败时 PushPlus 顶层 code 为 903（token 无效）等；空响应 / 非 JSON 一律视为失败（回落短信）。
     */
    fun parseResponseOk(responseBody: String?): Boolean {
        val body = responseBody.orEmpty()
        if (body.isBlank()) return false
        val m = Regex("\"code\"\\s*:\\s*(\\d+)").find(body) ?: return false
        return m.groupValues[1] == "200"
    }

    /** 微信通道是否就绪（纯函数）：开关打开且 token 有效 */
    fun weChatReady(wxNotifyEnabled: Boolean, token: String): Boolean =
        wxNotifyEnabled && isValidToken(token)

    fun weChatReady(prefs: ElderPrefs): Boolean = try {
        weChatReady(prefs.wxNotifyEnabled, prefs.pushPlusToken)
    } catch (_: Throwable) {
        false
    }

    // —— Android 侧发送 ——

    /**
     * 异步发一条微信推送（结果回调在主线程）。
     * 任何失败（未配置 / 断网 / 超时 / 服务端拒绝）都回调 false，由调用方决定是否回落短信。
     */
    fun sendAsync(
        app: Context,
        content: String,
        title: String? = null,
        onResult: (Boolean) -> Unit,
    ) {
        val token = try {
            ElderPrefs(app.applicationContext).pushPlusToken
        } catch (_: Throwable) {
            ""
        }
        if (!isValidToken(token)) {
            mainHandler.post { try { onResult(false) } catch (_: Throwable) {} }
            return
        }
        Thread {
            val ok = postSend(app.applicationContext, token.trim(), content, title)
            mainHandler.post { try { onResult(ok) } catch (_: Throwable) {} }
        }.start()
    }

    /** 同步 HTTP POST（工作线程内调用）：成功并受理返回 true */
    private fun postSend(app: Context, token: String, content: String, title: String?): Boolean {
        return try {
            val conn = URL(API_SEND).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.getOutputStream().use {
                it.write(buildSendBody(token, content, title).toByteArray(Charsets.UTF_8))
            }
            val body = try {
                conn.inputStream.bufferedReader().readText()
            } catch (_: Throwable) {
                try { conn.errorStream?.bufferedReader()?.readText().orEmpty() } catch (_: Throwable) { "" }
            }
            val ok = parseResponseOk(body)
            ElderLog.log(app, "WX", "微信推送${if (ok) "已受理" else "未受理（HTTP ${conn.responseCode}）"}")
            ok
        } catch (t: Throwable) {
            ElderLog.log(app, "WX", "微信推送异常：${t.javaClass.simpleName}")
            false
        }
    }

    /** 紧急求助专用：短信已在前面发出，这里同时尽力推一条微信，失败只记日志不回落（避免重复短信） */
    fun sendBestEffort(app: Context, content: String, title: String) {
        sendAsync(app, content, title) { ok ->
            if (!ok) ElderLog.log(app, "WX", "求助微信推送未成功（短信已兜底）")
        }
    }

    /**
     * 报平安双通道发送：
     *  - 微信就绪 → 先推微信，受理成功则不再发短信（省钱且家人在微信里必看）；
     *  - 推送失败 / 未配置 → 回落短信逐位发送；
     *  - 回调在主线程：wxOk=微信是否受理，smsOkCount=短信实际发出位数。
     */
    fun sendCheckIn(
        app: Context,
        content: String,
        title: String,
        smsPhones: List<String>,
        onDone: (wxOk: Boolean, smsOkCount: Int) -> Unit,
    ) {
        val ready = try { weChatReady(ElderPrefs(app.applicationContext)) } catch (_: Throwable) { false }
        if (!ready) {
            val ok = sendSmsToAll(app, content, smsPhones)
            onDone(false, ok)
            return
        }
        sendAsync(app, content, title) { wxOk ->
            if (wxOk) {
                onDone(true, 0)
            } else {
                val ok = sendSmsToAll(app, content, smsPhones)
                onDone(false, ok)
            }
        }
    }

    private fun sendSmsToAll(app: Context, body: String, phones: List<String>): Int =
        phones.count { ElderRemoteSms.sendSms(app, it, body) }
}
