package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL

/**
 * v1.4.9：微信通知（WxPusher 双通道，默认关闭，子女显式开启）。
 *
 * 微信没有给个人号发消息的官方 API，唯一合规通道是公众号/服务的推送平台。这里用 WxPusher
 * 的「极简推送 SPT」：家人在 WxPusher App 里绑定微信后复制自己的推送令牌（SPT_ 开头），
 * 填进设置页即可。本 App 只发一条 HTTPS 请求，全程不登录、不读取微信。
 *
 *  - 报平安 / 每日自动报平安：微信优先，推送失败自动回落短信（省短信费且家人必看）；
 *  - 紧急求助：短信永远先发（保命消息不能赌微信），配置了微信时同时尽力推一条到家人微信；
 *  - 注意：WxPusher 微信渠道每人每天约 10 条额度，超限由短信兜底，不影响保命链路；
 *  - 隐私：开启并配置 SPT 后，报平安/求助正文（含位置链接）经 WxPusher 服务器中转，
 *    未配置时完全不联网，与 v1.4.8 之前一致。见 COMPLIANCE.md。
 */
object ElderWxPusher {
    /** WxPusher 极简推送接口（官方文档：https://wxpusher.zjiecode.com/docs） */
    const val API_SIMPLE_PUSH = "https://wxpusher.zjiecode.com/api/send/message/simple-push"

    /** 通知摘要截断上限（WxPusher 限制 100 字，留余量） */
    const val SUMMARY_MAX = 90

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    private val mainHandler: Handler by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { Handler(Looper.getMainLooper()) }

    // —— 纯函数（JVM 单测覆盖） ——

    /** SPT 令牌校验（纯函数）：SPT_ 前缀 + 合法字符，防手滑粘贴错内容 */
    fun isValidSpt(spt: String?): Boolean {
        val s = spt?.trim().orEmpty()
        if (!s.startsWith("SPT_")) return false
        if (s.length !in 8..128) return false
        return s.all { it.isLetterOrDigit() || it == '_' }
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

    /** 组极简推送请求体（纯函数）：contentType=1 纯文本；summary 空则不带 */
    fun buildSimplePushBody(spt: String, content: String, summary: String? = null): String {
        val sb = StringBuilder("{\"spt\":\"")
            .append(escapeJson(spt.trim()))
            .append("\",\"content\":\"")
            .append(escapeJson(content))
            .append('"')
        val sm = summary?.trim().orEmpty()
        if (sm.isNotEmpty()) {
            sb.append(",\"summary\":\"").append(escapeJson(sm.take(SUMMARY_MAX))).append('"')
        }
        sb.append(",\"contentType\":1}")
        return sb.toString()
    }

    /**
     * 判断响应是否受理成功（纯函数）：取响应里第一个 "code" 字段（顶层），1000 表示任务已受理。
     * 失败时 WxPusher 顶层 code 为 1001 等；空响应 / 非 JSON 一律视为失败（回落短信）。
     */
    fun parseResponseOk(responseBody: String?): Boolean {
        val body = responseBody.orEmpty()
        if (body.isBlank()) return false
        val m = Regex("\"code\"\\s*:\\s*(\\d+)").find(body) ?: return false
        return m.groupValues[1] == "1000"
    }

    /** 微信通道是否就绪（纯函数）：开关打开且 SPT 有效 */
    fun weChatReady(wxNotifyEnabled: Boolean, spt: String): Boolean =
        wxNotifyEnabled && isValidSpt(spt)

    fun weChatReady(prefs: ElderPrefs): Boolean = try {
        weChatReady(prefs.wxNotifyEnabled, prefs.wxPusherSpt)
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
        summary: String? = null,
        onResult: (Boolean) -> Unit,
    ) {
        val spt = try {
            ElderPrefs(app.applicationContext).wxPusherSpt
        } catch (_: Throwable) {
            ""
        }
        if (!isValidSpt(spt)) {
            mainHandler.post { try { onResult(false) } catch (_: Throwable) {} }
            return
        }
        Thread {
            val ok = postSimplePush(app.applicationContext, spt.trim(), content, summary)
            mainHandler.post { try { onResult(ok) } catch (_: Throwable) {} }
        }.start()
    }

    /** 同步 HTTP POST（工作线程内调用）：成功并受理返回 true */
    private fun postSimplePush(app: Context, spt: String, content: String, summary: String?): Boolean {
        return try {
            val conn = URL(API_SIMPLE_PUSH).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.getOutputStream().use {
                it.write(buildSimplePushBody(spt, content, summary).toByteArray(Charsets.UTF_8))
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
    fun sendBestEffort(app: Context, content: String, summary: String) {
        sendAsync(app, content, summary) { ok ->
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
        summary: String,
        smsPhones: List<String>,
        onDone: (wxOk: Boolean, smsOkCount: Int) -> Unit,
    ) {
        val ready = try { weChatReady(ElderPrefs(app.applicationContext)) } catch (_: Throwable) { false }
        if (!ready) {
            val ok = sendSmsToAll(app, content, smsPhones)
            onDone(false, ok)
            return
        }
        sendAsync(app, content, summary) { wxOk ->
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
