package io.github.yaoiwi.anxinlauncher

/**
 * v1.2.0：微信快捷亲情消息的预设话术（纯 JVM 数据，可单测）。
 *
 * 长辈打字难，家人页 / 微信通话页选「发留言」后从这几句里挑一句，
 * 自动打开与该家人的微信聊天框并预填文字，长辈确认后自己点「发送」。
 */
object ElderWxMessagePhrases {
    /** 展示与预填都用这一份；顺序即弹窗里的顺序 */
    val phrases: List<String> = listOf(
        "我很好，别担心",
        "帮我买点药",
        "中午来接我",
        "记得按时吃饭",
        "我出门了，到地方再说",
        "请给我打个电话",
    )

    /** 按序号取话术，越界返回 null（防对话框状态错乱时填入空话） */
    fun at(index: Int): String? = phrases.getOrNull(index)

    /** 清洗预填文本：去空白、限 60 字，空则拒绝（微信输入框不接受纯空白消息） */
    fun sanitize(raw: String): String? {
        val s = raw.trim().replace(Regex("\\s+"), " ")
        if (s.isEmpty()) return null
        return s.take(60)
    }
}
