package io.github.yaoiwi.anxinlauncher

/**
 * v1.4.11：微信通知改用 PushPlus（推送加）通道（默认关闭，子女显式开启），替代 v1.4.9 的 WxPusher。
 * v1.5.0：多通道推送拆到 ElderPush（Bark / 企业微信 / 钉钉 / 飞书 / Server酱 / PushPlus / Telegram / Webhook）；
 *          本文件保留 PushPlus 报文组装与双通道计划等纯函数，供 ElderPush 与历史单测复用。
 *
 * 家人操作更简单：微信扫码关注公众号「pushplus 推送加」→ 官网（https://www.pushplus.plus）
 * 微信登录后在首页复制自己的 token 填进设置页即可，不用安装任何 App。
 * 本 App 只发一条 HTTPS 请求，全程不登录、不读取微信。
 *
 *  - 报平安 / 每日自动报平安：所有已启用推送通道同时发、任一成功即不发短信、全部失败回落短信；
 *  - 紧急求助：短信与所有已启用推送通道同时发送、互不等待，任一通道未配置也不影响另一条；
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

    /** 双通道中的一条；v1.4.17 起 WECHAT 代表「任意已启用的远程推送通道」 */
    enum class Channel { WECHAT, SMS }
}
