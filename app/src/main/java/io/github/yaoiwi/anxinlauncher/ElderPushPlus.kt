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
 *  - 报平安 / 每日自动报平安：默认微信优先，可改短信优先，成功即停、失败才切另一条；
 *  - 紧急求助：短信与微信两条可用通道同时发送、互不等待，任一通道未配置也不影响另一条；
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

    /** 双通道中的一条（v1.4.14） */
    enum class Channel { WECHAT, SMS }

    /**
     * v1.4.14：双通道发送计划（纯函数）——按优先级排出尝试顺序，**任一通道成功即停**，只有失败才走下一条。
     * - 微信优先且微信就绪 → [WECHAT, SMS]；
     * - 短信优先且短信就绪 → [SMS, WECHAT]；
     * - 只就绪一条 → 只排那一条；都没就绪 → 空列表。
     */
    fun channelPlan(
        weChatFirst: Boolean,
        weChatReady: Boolean,
        smsReady: Boolean,
    ): List<Channel> {
        val first = when {
            weChatFirst && weChatReady -> Channel.WECHAT
            smsReady -> Channel.SMS
            weChatReady -> Channel.WECHAT
            else -> null
        }
        val second = when (first) {
            Channel.WECHAT -> if (smsReady) Channel.SMS else null
            Channel.SMS -> if (weChatReady) Channel.WECHAT else null
            else -> null
        }
        return listOfNotNull(first, second)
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

    /** 紧急求助专用：与短信并行发送，不等待、不依赖短信结果；失败只记日志，不重复补发短信 */
    fun sendSosWeChat(app: Context, content: String, title: String, onDone: ((Boolean) -> Unit)? = null) {
        sendAsync(app, content, title) { ok ->
            if (!ok) ElderLog.log(app, "WX", "求助微信推送未成功（短信通道独立发送，不受影响）")
            onDone?.invoke(ok)
        }
    }

    /**
     * 报平安双通道发送（v1.4.14：优先级可配，成功即停，只失败才切另一条）：
     *  - 按 [channelPlan] 读取 [ElderPrefs.checkInWeChatFirst] 排出顺序（默认微信优先）；
     *  - 任一通道成功立即结束，不再发另一条；只有失败才尝试下一条；
     *  - 回调在主线程：wxOk=微信是否受理，smsOkCount=短信实际发出位数，weChatFirst=本次优先顺序。
     */
    fun sendCheckIn(
        app: Context,
        content: String,
        title: String,
        smsPhones: List<String>,
        onDone: (wxOk: Boolean, smsOkCount: Int, weChatFirst: Boolean) -> Unit,
    ) {
        val prefs = try { ElderPrefs(app.applicationContext) } catch (_: Throwable) { null }
        val weChatFirst = prefs?.checkInWeChatFirst ?: true
        val plan = channelPlan(
            weChatFirst = weChatFirst,
            weChatReady = prefs?.let { weChatReady(it) } ?: false,
            smsReady = smsPhones.isNotEmpty(),
        )
        fun step(index: Int, wxOk: Boolean, smsOk: Int) {
            if (index >= plan.size) {
                onDone(wxOk, smsOk, weChatFirst)
                return
            }
            val afterAttempt: (Boolean, Int) -> Unit = { nextWx, nextSms ->
                if (nextWx || nextSms > 0) onDone(nextWx, nextSms, weChatFirst)
                else step(index + 1, nextWx, nextSms)
            }
            when (plan[index]) {
                Channel.WECHAT -> sendAsync(app, content, title) { ok -> afterAttempt(wxOk || ok, smsOk) }
                Channel.SMS -> afterAttempt(wxOk, smsOk + sendSmsToAll(app, content, smsPhones))
            }
        }
        step(0, false, 0)
    }

    private fun sendSmsToAll(app: Context, body: String, phones: List<String>): Int =
        phones.count { ElderRemoteSms.sendSms(app, it, body) }
}
