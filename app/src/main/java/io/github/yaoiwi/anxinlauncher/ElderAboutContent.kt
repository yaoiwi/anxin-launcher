package io.github.yaoiwi.anxinlauncher

import android.content.Context

/**
 * v1.3.2：关于页内容（纯逻辑，JVM 可测）。
 *
 * 参照同作者 VpnAutoSwitch 的关于页条目，但**不提供「第三方许可全文」**：
 * 许可协议与致谢统一收进「开源项目与许可」（[ElderCredits]），点单项可打开各项目主页。
 */
object ElderAboutContent {
    const val DEV_URL = "https://github.com/yaoiwi"
    const val REPO_URL = "https://github.com/yaoiwi/anxin-launcher"
    const val RELEASES_URL = "$REPO_URL/releases/latest"
    const val ISSUES_URL = "$REPO_URL/issues"

    /** 「开源项目与许可」一行的摘要，指向现有开源致谢弹窗 */
    const val OPEN_SOURCE_SUMMARY = "Miuix · Compose · Kotlin · Phosphor 等"

    /** 「检查更新」一行的摘要（版本号由调用方传入 BuildConfig.VERSION_NAME） */
    fun checkUpdateSummary(version: String): String = "当前版本 $version · 打开 GitHub Releases"

    /** 「使用说明与工作原理」长文本 */
    fun usageText(): String =
        "1. 桌面磁贴：点一下即执行——打电话、微信语音/视频、扫一扫、收付款码、手电筒、亮度、未接来电等；" +
            "长按可改名换色、调整顺序，800ms 内连点只响应一次，手抖不会重复启动。\n" +
            "2. 微信通话：点「微信语音 / 微信视频」磁贴即可直拨家人；可选开启「安心桌面通话助手」（无障碍，默认关闭），" +
            "由它在微信里代点对应通话按钮（兼容微信 8.0.52+），只点正向入口，不碰支付与转账界面；" +
            "点不到或超时会回落到打开聊天页由老人手动操作。\n" +
            "3. 家人与求助：「管理家人」添加家人（走系统通讯录选择器，免通讯录权限）后可一键直拨；" +
            "长按「紧急求助」先取一次当前位置（最多 8 秒，含 GPS 精确定位），自动给预设家人发位置短信；" +
            "紧急信息卡里填了血型 / 过敏 / 病史的，求助短信末尾还会附上「急救信息」摘要。\n" +
            "4. 提醒：吃药 / 日程到点锁屏全屏大字提醒并语音播报，没确认每 10 分钟再响，夜间（22:00–07:00）自动勿扰；" +
            "开机、改时间、换时区、升级后自动重排全部闹钟。\n" +
            "5. 短信报平安（可选，默认关）：家人发「报平安」自动回复电量、充电状态、今天吃药确认；" +
            "天气已开启时还会附一句明天降温 / 高温提醒；发「找手机」全屏响铃亮屏。只认家人号码。\n" +
            "6. 子女设置：首次使用有权限集中引导与 7 步向导，PIN 防误改，配置可备份/恢复（可选口令加密）。\n\n" +
            "工作原理：安心桌面是标准的 Android 桌面启动器（HOME 应用），全部数据保存在本机；" +
            "除子女手动开启天气外不联网；无障碍服务只在桌面触发微信 / 支付宝任务时短暂工作，" +
            "读取当前界面的节点定位按钮并点击，不截屏、不保存界面内容、不读取输入框里的密码或验证码。"

    /** 「隐私政策」长文本 */
    fun privacyText(): String =
        "安心桌面是一款纯本地长辈桌面：无账号、无登录、无广告、无统计 SDK、无云端同步、无远程控制。\n" +
            "• 所有个人数据（家人姓名号码、头像、住址、病史、用药、提醒与设置）只保存在手机应用私有目录，不上传、不共享。\n" +
            "• 唯一联网行为：子女手动开启天气并选择城市后，向 Open-Meteo 公共接口请求该城市天气，只发城市坐标，不含个人信息。\n" +
            "• 无障碍服务（默认关闭，需在系统设置手动开启）：仅在桌面触发微信 / 支付宝任务时读取当前界面节点并点击，" +
            "不保存屏幕内容、不记录聊天消息、不联网传输任何节点信息；可随时在系统无障碍设置里关闭。\n" +
            "• 通知使用权（默认关闭）：仅识别家人发来的「报平安 / 找手机」指令与家人新短信条数，不存储短信正文。\n" +
            "• 紧急求助 / 报平安短信只在长辈主动触发时发给预设家人，位置仅随该短信发出，不持续定位、不后台跟踪。\n" +
            "• 运行日志只存本机（自动轮转，姓名与号码已脱敏），可在子女设置里导出或一键清空。\n" +
            "• 子女设置 PIN 以 PBKDF2 31 万轮加盐哈希保存；备份文件可选口令加密。\n" +
            "• 删除数据：子女设置 → 数据与备份 → 清空全部数据，或系统「应用信息 → 清除数据」；卸载应用即全部删除。"

    /** 更新日志的一个版本块（纯数据，供界面按版本排版） */
    data class ChangelogEntry(val heading: String, val items: List<String>)

    private val VERSION_HEADING = Regex("^##\\s+(v\\d+\\.\\d+\\.\\d+.*)$")
    private val INLINE_LINK = Regex("\\[([^\\]]+)\\]\\([^)]+\\)")

    /** 清理行内 Markdown 标记（粗体、行内代码、链接），只留长辈能直接读的文字 */
    private fun plainLine(line: String): String = line
        .replace(INLINE_LINK) { it.groupValues[1] }
        .replace("**", "")
        .replace("`", "")
        .trim()

    /**
     * 更新日志展示：跳过 `# 更新日志` 与顶部维护说明（说明里也含 `## vX.Y.Z` 示例，不能用 indexOf("## ")），
     * 从第一个**行首**版本行 `## vX.Y.Z` 起展示；去掉空行与 Markdown 标记，列表项统一为「• 」。
     * 纯函数便于单测；assets 读取失败时由调用方使用 [changelogFallback]。
     */
    fun displayChangelog(raw: String): String {
        val lines = raw.lines()
        val start = lines.indexOfFirst { VERSION_HEADING.containsMatchIn(it.trim()) }
        if (start < 0) {
            return lines.map { plainLine(it) }.filter { it.isNotEmpty() }.joinToString("\n")
        }
        val body = lines.drop(start)
        val out = ArrayList<String>()
        for (line in body) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val heading = VERSION_HEADING.find(trimmed)?.groupValues?.get(1)
            if (heading != null) {
                out.add("## " + plainLine(heading))
                continue
            }
            val item = trimmed.removePrefix("- ").removePrefix("* ").let { plainLine(it) }
            if (item.isNotEmpty()) out.add("• $item")
        }
        return out.joinToString("\n")
    }

    /** 把 [displayChangelog] 的结果拆成按版本分组的条目，供界面分段展示 */
    fun parseChangelog(displayed: String): List<ChangelogEntry> {
        val entries = ArrayList<ChangelogEntry>()
        for (line in displayed.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("## ")) {
                entries.add(ChangelogEntry(trimmed.removePrefix("## ").trim(), emptyList()))
            } else if (entries.isNotEmpty()) {
                val text = trimmed.removePrefix("• ").trim()
                if (text.isNotEmpty()) {
                    val last = entries.removeAt(entries.size - 1)
                    entries.add(last.copy(items = last.items + text))
                }
            }
        }
        return entries
    }

    /** changelog 读不到（构建产物缺失等）时的兜底文案 */
    fun changelogFallback(): String = "读取更新日志失败，完整日志可在 GitHub Releases 页查看。"

    /** 从 APK assets 读取 CHANGELOG.md；任何异常退回兜底文案 */
    fun changelog(context: Context): String = try {
        displayChangelog(
            context.assets.open("CHANGELOG.md").bufferedReader().use { it.readText() },
        )
    } catch (_: Throwable) {
        changelogFallback()
    }
}
