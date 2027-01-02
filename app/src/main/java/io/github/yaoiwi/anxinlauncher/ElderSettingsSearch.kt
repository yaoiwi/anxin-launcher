package io.github.yaoiwi.anxinlauncher

/**
 * v0.13.0：子女设置页搜索（纯逻辑，便于 JVM 单测）。
 *
 * 设置项已超过 30 个，子女找「夜间勿扰 / 通知使用权 / 默认电话卡」要往下翻很久。
 * 规则：
 *  - 空搜索词 = 未搜索，所有分组与设置行原样显示；
 *  - 搜索词按空格拆成多个词，全部命中才算匹配（AND），不区分大小写；
 *  - 分组标题命中时整组显示，否则只显示命中关键词的设置行。
 */
class ElderSettingsSearch(rawQuery: String) {
    private val terms: List<String> = rawQuery.trim().lowercase()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }

    val active: Boolean get() = terms.isNotEmpty()

    fun matches(text: String): Boolean {
        if (terms.isEmpty()) return true
        val lower = text.lowercase()
        return terms.all { lower.contains(it) }
    }

    /** 分组标题本身命中搜索词：整组都显示 */
    fun sectionAll(title: String): Boolean = active && matches(title)

    fun sectionVisible(title: String, rowKeywords: List<String>): Boolean =
        !active || matches(title) || rowKeywords.any { matches(it) }

    fun rowVisible(keywords: String, sectionAll: Boolean): Boolean =
        !active || sectionAll || matches(keywords)
}

/**
 * 设置页各分组标题与设置行的搜索关键词。同一行在「显示条件」和「行内容」里共用同一常量，
 * 避免出现「分组显示了但行被过滤掉」的不一致。
 */
object ElderSettingsKeywords {
    const val TITLE_COMMON = "常用设置"
    const val TITLE_DESKTOP = "桌面"
    const val TITLE_TILES = "桌面磁贴"
    const val TITLE_FAMILY = "家人"
    const val TITLE_INFO = "紧急信息卡"
    const val TITLE_MEDS = "吃药提醒"
    const val TITLE_AUX = "长辈辅助"
    const val TITLE_CALL = "通话与微信"
    const val TITLE_REMOTE = "远程看护"
    const val TITLE_LOOK = "长辈界面"
    const val TITLE_PIN = "子女设置 PIN 保护"
    const val TITLE_BACKUP = "备份与恢复"
    const val TITLE_ABOUT = "关于"

    const val HEALTH = "家属配置清单 配置清单 一键体检 体检 检查 诊断 自检 状态 必要设置 缺项"
    const val SELF_CHECK = "一键自检 自检 体检 检查 紧急求助 求助 报平安 自动报平安 找手机 短信预览 预览 权限 接收人 状态"
    const val PERMISSIONS = "权限管理 权限 授权 允许 申请"
    const val KEEP_ALIVE = "保持运行 保活 电池优化 自启动 后台限制 后台运行 默认桌面 通知 清理 全屏提醒 全屏通知 全屏"
    const val TILES = "管理桌面磁贴 磁贴 卡片 桌面 添加 删除 改名 顺序 配色 排列 付款码 收款码 扫一扫 双开 微信收款码 支付宝 二维码"
    const val DEFAULT_HOME = "设为默认桌面 默认桌面 默认应用 主页 系统桌面"
    const val PREVIEW_HOME = "预览长辈桌面 预览 桌面 界面"
    const val RETURN_SYSTEM = "返回系统桌面 返回 系统桌面 退出 原桌面 切回"
    const val LOCK_LAYOUT = "锁定桌面布局 锁定 防误改 长按 编辑 卡片 误触"
    const val FAMILY = "管理家人 家人 联系人 头像 照片 添加 排序"
    const val INFO_CARD = "紧急信息卡 信息卡 住址 血型 病史 过敏 常用药 导航 急救 家庭住址"
    const val MEDS = "吃药提醒 吃药 药物 用药 药盒 药单 服药"
    const val MISSED = "未接来电 未接 漏接 回拨 通话记录"
    const val SOS_SMS = "紧急求助自动短信 紧急求助 求助短信 自动短信 定位 求助 接收人 紧急短信联系人 服药日报 铃声静音 调大铃声 家人新短信提醒 白天整点自动报时 整点报时"
    const val REMINDERS = "通用提醒 复诊 缴费 生日 日程 提醒 纪念日"
    const val REPEAT_RING = "提醒没确认就重复响铃 重复响铃 没确认 未确认 重复 响铃 再响"
    const val SPEAK_REMINDERS = "提醒到点语音播报 语音播报 朗读 播报 语音 到点"
    const val QUIET_HOURS = "夜间勿扰 夜间 勿扰 晚上 夜里 22:00 07:00 推迟 勿扰模式"
    const val VOICE_ENGINE = "语音播报引擎 语音 引擎 文字转语音 播报 音色 提醒 来电"
    const val LOG = "运行日志 日志 排查 导出 微信版本 问题反馈 崩溃 异常"
    const val DIRECT_DIAL = "一键直拨 一键直拨电话 直拨 直接拨打 拨号 确认"
    const val SIM = "默认电话卡 电话卡 双卡 卡1 卡2 sim 卡槽"
    const val ANNOUNCE_CALLER = "家人来电语音播报 家人来电 来电 播报 语音 姓名 来电播报"
    const val WARN_STRANGER = "陌生来电语音提醒 陌生来电 陌生号码 防诈骗 诈骗 小心 提醒"
    const val RETURN_HOME_CALL = "挂断电话自动回桌面 挂断 回桌面 自动回桌面 电话 微信视频 语音通话 挂电话"
    const val WX_HELPER = "安心桌面通话助手 微信通话助手 通话助手 微信 无障碍 助手 微信通话 高清视频通话 视频通话 运营商 自动点 打视频 打语音 高清视频 电话视频 电话视频通话 服务"
    const val WX_PROBE = "安心桌面通话助手自检 微信通话助手自检 自检 检测 微信 无障碍 测试"
    const val WX_AUTO_ANSWER = "微信来电自动接听 自动接听 微信 来电 接听 代接"
    const val WX_DISABLE = "关闭安心桌面通话助手 关闭微信通话助手 关闭 无障碍"
    const val REMOTE_SMS = "短信报平安 找手机 报平安 远程看护 短信 定位 通知使用权 看护"
    const val AUTO_CHECK_IN = "每日自动报平安 自动报平安 定时报平安 每天报平安 报平安 发送时间"
    const val WX_NOTIFY = "消息推送 微信通知 微信推送 PushPlus 推送加 微信公众号 推送令牌 token pushplus Bark 企业微信 机器人 钉钉 飞书 Server酱 ServerChan Telegram 电报 自定义 Webhook 报平安推送 求助推送 微信提醒 双通道 多渠道"
    const val WEATHER = "天气 天气预报 气温 温度 城市 晴天 下雨 Open-Meteo 定位"
    const val FONT = "桌面字号 字号 字体 大字 特大 大小"
    const val DARK_MODE = "界面颜色 深色模式 深色 浅色 夜间 跟随系统 颜色 主题 暗色 黑色"
    const val HOME_STYLE = "磁贴主题 主题 卡片 风格 windows 开始屏幕 简约 大图标 客厅 客厅大屏 大屏 电视 影院 图标 大块 tvos 圆角 样式 磁贴大小 统一大磁贴 大小混排 动态磁贴 轮播" // v0.15.37 起显示名「客厅大屏」，保留旧称「大图标」便于搜索
    const val PIN = "pin 密码 保护 子女设置 设置密码 修改密码 开启密码 关闭密码"
    const val EXPORT_BACKUP = "导出备份 备份 导出 加密 口令 文件"
    const val IMPORT_BACKUP = "导入恢复 导入 恢复 备份 口令 文件"
    const val CARE_CHECKLIST = "适老化系统设置清单 长辈关怀 简易模式 触控时长 音量 防误装 关怀模式"
    const val CREDITS = "开源致谢 开源 致谢 关于 许可 协议 版权 检查更新 版本 问题反馈 issue 更新日志 隐私政策 使用说明 项目主页"

    val COMMON_ROWS = listOf(HEALTH, SELF_CHECK, PERMISSIONS, KEEP_ALIVE, TILES)
    val DESKTOP_ROWS = listOf(DEFAULT_HOME, PREVIEW_HOME, RETURN_SYSTEM, LOCK_LAYOUT)
    val TILE_ROWS = listOf(TILES)
    val FAMILY_ROWS = listOf(FAMILY)
    val INFO_ROWS = listOf(INFO_CARD)
    val MEDS_ROWS = listOf(MEDS)
    val AUX_ROWS = listOf(
        PERMISSIONS, CARE_CHECKLIST, KEEP_ALIVE, MISSED, SOS_SMS, REMINDERS,
        REPEAT_RING, SPEAK_REMINDERS, QUIET_HOURS, VOICE_ENGINE, LOG,
    )
    val CALL_ROWS = listOf(
        DIRECT_DIAL, SIM, ANNOUNCE_CALLER, WARN_STRANGER, RETURN_HOME_CALL,
        WX_HELPER, WX_PROBE, WX_AUTO_ANSWER, WX_DISABLE,
    )
    val REMOTE_ROWS = listOf(REMOTE_SMS, AUTO_CHECK_IN, WX_NOTIFY)
    val LOOK_ROWS = listOf(FONT, DARK_MODE, HOME_STYLE, WEATHER)
    val PIN_ROWS = listOf(PIN)
    val BACKUP_ROWS = listOf(EXPORT_BACKUP, IMPORT_BACKUP)
    val ABOUT_ROWS = listOf(CREDITS)
}
