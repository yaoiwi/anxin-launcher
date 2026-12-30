package io.github.yaoiwi.anxinlauncher

/**
 * v1.1.5：参考华为长辈关怀 / 小米极简 / OPPO 关怀模式整理的「适老化系统设置清单」。 这些开关在系统设置或微信里，本应用不越权代改，只做勾选进度、跳转与文字指引（纯逻辑可测）。
 */
object ElderCareChecklist {
    data class CareItem(
        val id: String,
        val title: String,
        val detail: String,
        val actionLabel: String = "去设置",
        val settingsAction: String? = null,
        val packageName: String? = null,
    )

    val ITEMS: List<CareItem> =
        listOf(
            CareItem(
                id = "touch",
                title = "延长按住 / 触控时长",
                detail = "在「辅助功能 → 触摸和按住延迟」选最长，长辈手抖点按不易被当成长按",
                settingsAction = "android.settings.ACCESSIBILITY_SETTINGS",
            ),
            CareItem(
                id = "font",
                title = "放大字体与显示大小",
                detail = "在「显示与亮度」把字体、显示大小都调到最大档；微信字体还需在微信内单独调",
                settingsAction = "android.settings.DISPLAY_SETTINGS",
            ),
            CareItem(
                id = "volume",
                title = "铃声音量与通话音量拉满",
                detail = "在「声音与振动」调高铃声、通知与通话音量，避免漏接电话和提醒",
                settingsAction = "android.settings.SOUND_SETTINGS",
            ),
            CareItem(
                id = "install",
                title = "收紧应用安装来源",
                detail = "在「安全」关闭未知来源安装或开启纯净防护，减少误装「清理大师」类应用",
                settingsAction = "android.settings.SECURITY_SETTINGS",
            ),
            CareItem(
                id = "wechat_care",
                title = "开启微信关怀模式",
                detail = "微信 → 我 → 设置 → 关怀模式，字更大、按钮更大（开启后需重启微信）",
                packageName = "com.tencent.mm",
            ),
            CareItem(
                id = "no_password_pay",
                title = "关闭免密支付",
                detail = "微信「服务 → 钱包 → 支付设置」与支付宝「设置 → 支付设置」里关闭免密支付，防误点扣款",
                packageName = "com.eg.android.AlipayGphone",
            ),
            CareItem(
                id = "ad",
                title = "关闭个性化广告与推荐",
                detail = "在系统设置里关掉广告个性化推荐，并清理桌面推广弹窗",
                settingsAction = "android.settings.SETTINGS",
            ),
        )

    fun parseDone(raw: String): Set<String> =
        raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun formatDone(ids: Set<String>): String =
        ITEMS.map { it.id }.filter { it in ids }.joinToString(",")

    fun doneCount(raw: String): Int = parseDone(raw).count { id -> ITEMS.any { it.id == id } }

    fun summary(raw: String): String = "已完成 ${doneCount(raw)}/${ITEMS.size} 项"
}
