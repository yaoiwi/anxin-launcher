package io.github.yaoiwi.anxinlauncher

/**
 * v1.4.8：一键自检（纯逻辑，JVM 可测）。
 *
 * 把分散在各处的「能不能正常工作」检查收进一个弹窗：紧急求助、报平安 / 找手机、
 * 每日自动报平安三大链路的开关、权限与接收人状态一目了然，并预览将要发出的短信内容，
 * 子女装好 App 后不真发短信就能确认链路是通的。
 */

data class SelfCheckItem(
    val key: String,
    val title: String,
    val ok: Boolean,
    val detail: String,
)

data class SelfCheckSection(
    val key: String,
    val title: String,
    val items: List<SelfCheckItem>,
) {
    /** 该组全部就绪 */
    val allOk: Boolean get() = items.all { it.ok }
    /** 未就绪项数量 */
    val pendingCount: Int get() = items.count { !it.ok }
}

object ElderSelfCheck {

    /** 紧急求助链路：开关 / 短信权限 / 定位（含精确定位建议）/ 接收人 */
    fun sosSection(
        sosEnabled: Boolean,
        smsGranted: Boolean,
        locationGranted: Boolean,
        fineGranted: Boolean,
        targetNames: List<String>,
    ): SelfCheckSection = SelfCheckSection(
        key = "sos",
        title = "紧急求助（长按桌面 2 秒）",
        items = listOf(
            SelfCheckItem(
                key = "sos_switch",
                title = "紧急求助自动短信开关",
                ok = sosEnabled,
                detail = if (sosEnabled) "已开启，长按桌面 2 秒进求助页时自动给家人发求助短信"
                else "未开启：老人进求助页不会自动发短信，只能手动拨打电话",
            ),
            SelfCheckItem(
                key = "sos_sms",
                title = "发送短信权限",
                ok = smsGranted,
                detail = if (smsGranted) "已允许，可以发出求助短信"
                else "未允许：求助短信发不出去！请到「权限管理」允许",
            ),
            SelfCheckItem(
                key = "sos_location",
                title = "定位权限（求助附当前位置）",
                ok = locationGranted,
                detail = if (locationGranted) {
                    if (fineGranted) "已允许精确定位（GPS），求助短信位置可到楼栋级别"
                    else "已允许粗略定位；建议补开精确定位，位置更准（权限管理里点「补开精确定位」）"
                } else "未允许：求助短信照发，但只回落家庭住址，不带地图位置",
            ),
            SelfCheckItem(
                key = "sos_targets",
                title = "求助短信接收人",
                ok = targetNames.isNotEmpty(),
                detail = if (targetNames.isEmpty()) "没有可接收的家人手机号！请先到「管理家人」添加并填手机号"
                else "将发给 ${targetNames.size} 位：${targetNames.joinToString("、")}",
            ),
        ),
    )

    /** 报平安 / 找手机链路：开关 / 短信权限 / 通知使用权 / 定位（可选） */
    fun remoteSection(
        remoteSmsEnabled: Boolean,
        smsGranted: Boolean,
        notificationAccess: Boolean,
        locationGranted: Boolean,
    ): SelfCheckSection = SelfCheckSection(
        key = "remote",
        title = "短信报平安 / 找手机（家人发短信指令）",
        items = listOf(
            SelfCheckItem(
                key = "remote_switch",
                title = "远程看护开关",
                ok = remoteSmsEnabled,
                detail = if (remoteSmsEnabled) "已开启，家人发「报平安」自动回复、发「找手机」响铃亮屏"
                else "未开启：家人发的「报平安 / 找手机」短信不会有任何回应",
            ),
            SelfCheckItem(
                key = "remote_sms",
                title = "发送短信权限",
                ok = smsGranted,
                detail = if (smsGranted) "已允许，可以自动回复报平安" else "未允许：无法自动回复，请到「权限管理」允许",
            ),
            SelfCheckItem(
                key = "remote_notification",
                title = "通知使用权（找手机必需）",
                ok = notificationAccess,
                detail = if (notificationAccess) "已允许，收到「找手机」能立即响铃亮屏"
                else "未允许：「找手机」不会响铃，请到「权限管理」允许",
            ),
            SelfCheckItem(
                key = "remote_location",
                title = "定位权限（报平安附当前位置，可选）",
                ok = locationGranted,
                detail = if (locationGranted) "已允许，报平安回复附当前位置"
                else "未允许：报平安回复会如实提示未获取到位置，其余功能不受影响",
            ),
        ),
    )

    /**
     * 每日自动报平安链路：开关 / 时间 / 短信权限 / 接收人。
     * [nextFireText] 传格式化好的「下次发送」时间；开关未开启时传 null 显示「—」。
     */
    fun autoSection(
        autoEnabled: Boolean,
        timeRaw: String,
        smsGranted: Boolean,
        targetNames: List<String>,
        nextFireText: String?,
    ): SelfCheckSection {
        val time = ElderAutoCheckIn.normalizeTime(timeRaw)
        return SelfCheckSection(
            key = "auto",
            title = "每日自动报平安（不用家人主动问）",
            items = listOf(
                SelfCheckItem(
                    key = "auto_switch",
                    title = "自动报平安开关",
                    ok = autoEnabled,
                    detail = if (autoEnabled) "已开启，每天 $time 自动给家人发报平安（下次：${nextFireText ?: "—"}）"
                    else "未开启：需要家人发「报平安」指令才会收到回复",
                ),
                SelfCheckItem(
                    key = "auto_sms",
                    title = "发送短信权限",
                    ok = smsGranted,
                    detail = if (smsGranted) "已允许" else "未允许：到点发不出，请到「权限管理」允许",
                ),
                SelfCheckItem(
                    key = "auto_targets",
                    title = "接收人（与紧急短信接收人共用）",
                    ok = targetNames.isNotEmpty(),
                    detail = if (targetNames.isEmpty()) "没有可接收的家人手机号，到点会跳过发送"
                    else "将发给 ${targetNames.size} 位：${targetNames.joinToString("、")}",
                ),
            ),
        )
    }

    /**
     * 求助短信内容预览（纯函数）：位置与急救信息都用发送时的真实值，这里用占位说明展示结构。
     */
    fun sosPreviewBody(medicalSummary: String?): String = ElderSosSms.composeBody(
        "当前位置：高德地图链接（发送时实时获取）",
        medicalSummary,
    )

    /** 需要权限才就绪的检查项 key（定位 / 通知使用权），任一缺了就在弹窗里给「去权限管理」按钮 */
    private val PERMISSION_ITEM_KEYS = setOf(
        "sos_sms", "remote_sms", "auto_sms",
        "sos_location", "remote_notification",
    )

    /** 汇总是否需要引导去权限管理 */
    fun anyPermissionMissing(sections: List<SelfCheckSection>): Boolean =
        sections.flatMap { it.items }.any { !it.ok && it.key in PERMISSION_ITEM_KEYS }
}
