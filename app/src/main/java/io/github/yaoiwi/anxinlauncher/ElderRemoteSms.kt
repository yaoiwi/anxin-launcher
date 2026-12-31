package io.github.yaoiwi.anxinlauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.SmsManager
import android.provider.Settings

/**
 * v0.12.0：短信「报平安 / 找手机」（参考乐龄桌面 LLZT 报平安与 Senioren 的短信指令）。
 *
 * 做法与限制（如实说明）：
 *  - Android 4.4 起，第三方应用收不到普通短信的 SMS_RECEIVED 广播（只有系统默认短信应用能收），
 *    所以这里通过「通知使用权」读取系统默认短信应用的短信通知；
 *  - 只识别「管理家人」里的号码 / 姓名发来的短信，其他短信一律忽略；
 *  - 指令必须很短：报平安 / 查状态 / 状态 → 回复电量、充电状态、今天吃药确认情况、当前位置（不附家庭住址）；
 *    找手机 / 响铃 → 全屏响铃并亮屏，老人点一下停止；
 *  - 不联网、不上传，只在本机读通知并调用系统短信发送回复。
 */
object ElderRemoteSms {
    enum class Command { STATUS, FIND }

    /** 单个指令的最大长度（含少量语气词，如「报平安」「找手机」）；过长的聊天短信一律不触发 */
    const val MAX_COMMAND_LEN = 14

    /** 通知标题 + 正文 → (发送人, 指令正文)。兼容「标题=号码/姓名、正文=指令」与「正文=姓名：指令」两种样式 */
    data class ParsedMessage(val sender: String, val body: String)

    private val STATUS_COMMANDS = setOf("报平安", "报个平安", "查状态", "查一下状态", "状态")
    private val FIND_COMMANDS = setOf("找手机", "找一下手机", "帮我找手机", "响铃", "让手机响铃")

    /** v1.4.0：远程留言公告的正文上限（字数）；超长视为聊天内容不触发 */
    const val MAX_NOTICE_LEN = 50

    /**
     * 解析远程留言（纯函数）：家人发「留言：内容」或「#公告 内容」可把大字公告贴到长辈桌面。
     * 前缀后必须有分隔符（冒号 / 逗号 / 空白），「留言给我改天说」这类聊天不会误触发；
     * 正文保留空格原样（不像 [parseCommand] 那样去空格），跨行内容压成一行。
     */
    fun parseNotice(text: String?): String? {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val cleaned = raw.trimStart('#', '＃').trim()
        val m = Regex("^(留言|公告)[：:，,、\\s　]+(.+)$", RegexOption.DOT_MATCHES_ALL).find(cleaned) ?: return null
        val content = m.groupValues[2]
            .replace(Regex("[\\r\\n]+"), " ")
            .replace(Regex("[\\s　]+"), " ")
            .trim()
        if (content.isEmpty() || content.length > MAX_NOTICE_LEN) return null
        return content
    }

    /** 留言送达回执（纯函数）：带上留言内容前 20 字，家人能核对贴到桌面上的是不是这条 */
    fun composeNoticeReply(content: String, ok: Boolean): String {
        if (!ok) return "【安心桌面】您的留言没贴成功（长辈手机缺少短信权限），请稍后再试或直接打电话"
        val brief = content.take(20)
        return "【安心桌面】留言已贴到桌面：「$brief」${if (content.length > 20) "…" else ""}，72 小时内有效，长辈点「知道了」立即消失"
    }

    /**
     * 解析指令（纯函数）：只认明确的短指令白名单，普通聊天内容不会误触发。
     * v0.15.7：去掉 startsWith 宽泛匹配——原先把「找手机的时候别挂电话」误判为找手机、
     * 把「报平安短信怎么收费」误判为查状态并自动回短信，惊扰家人与扣话费。
     */
    fun parseCommand(text: String?): Command? {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val normalized = raw.trimStart('#', '＃', ' ', '　')
            .replace(" ", "")
            .replace("　", "")
            .trimEnd('!', '！', '。', '.', '~', '～')
        if (normalized.isEmpty() || normalized.length > MAX_COMMAND_LEN) return null
        return when (normalized) {
            in STATUS_COMMANDS -> Command.STATUS
            in FIND_COMMANDS -> Command.FIND
            else -> null
        }
    }

    /** 报平安回复号码（纯函数）：优先回复实际发来短信的手机号，标题只有姓名时回落通讯录档案号码 */
    fun resolveReplyPhone(sender: String?, fallbackPhone: String): String {
        val raw = sender.orEmpty()
        val p = ElderFamily.normalizePhone(raw)
        // 防止把「号码+其他数字文本」拼错：sender 本身需以数字/+ 开头且整体像号码
        val looksLikeNumber = raw.trim().let { it.isNotEmpty() && (it.first() == '+' || it.first().isDigit()) }
        return if (looksLikeNumber && ElderFamily.isValidPhone(p)) p else ElderFamily.normalizePhone(fallbackPhone)
    }

    /** 从通知标题 / 正文里拆出发送人和指令正文（纯函数） */
    fun splitSenderAndBody(title: String?, text: String?): ParsedMessage? {
        val body = text?.trim().orEmpty()
        if (body.isEmpty()) return null
        val titleClean = title?.trim().orEmpty()
        // 取第一行判断「发送人：指令」，避免多行短信里的冒号干扰
        val firstLine = body.lineSequence().firstOrNull()?.trim().orEmpty()
        val idx = firstLine.indexOfFirst { it == ':' || it == '：' }
        if (idx in 1..20) {
            val head = firstLine.substring(0, idx).trim()
            val tail = firstLine.substring(idx + 1).trim()
            if (tail.isNotEmpty() && tail.length <= MAX_COMMAND_LEN && parseCommand(tail) != null) {
                return ParsedMessage(head, tail)
            }
        }
        return ParsedMessage(titleClean, body)
    }

    /** 发送人是否匹配家人：号码按尾号规则匹配，或姓名完全一致（纯函数） */
    fun matchSender(sender: String?, contacts: List<FamilyContact>): FamilyContact? {
        val s = sender?.trim().orEmpty()
        if (s.isEmpty()) return null
        val digits = s.filter { it.isDigit() }
        if (digits.length >= 4) {
            contacts.firstOrNull { it.phone.isNotBlank() && ElderCallerAnnouncer.matches(it.phone, digits) }
                ?.let { return it }
        }
        val clean = s.replace(Regex("[\\s　]"), "")
        if (clean.isEmpty()) return null
        return contacts.firstOrNull { c ->
            val n = c.name.trim().replace(Regex("[\\s　]"), "")
            n.isNotEmpty() && clean == n
        }
    }

    /** 取不到当前位置时如实提示，绝不回落到家庭住址 */
    const val LOCATION_UNAVAILABLE_TEXT = "当前位置：暂未获取到（请允许定位权限并打开手机定位开关）"

    /**
     * 组「报平安」回复短信（纯函数，便于单测）。
     * v0.15.48：只附当前位置，不再附家庭住址；[locationText] 为完整位置行（含「当前位置：」前缀），
     * 由 ElderSosSms.formatLocation* 生成；为空时输出 [LOCATION_UNAVAILABLE_TEXT]。
     */
    fun composeStatus(
        nowMs: Long,
        batteryPercent: Int,
        charging: Boolean,
        meds: List<ElderMed>,
        takenIds: Set<String>,
        locationText: String? = null,
        weatherAdvice: String? = null,
    ): String {
        val sb = StringBuilder("【安心桌面】报平安\n")
        sb.append("电量：")
        if (batteryPercent in 0..100) sb.append("$batteryPercent%") else sb.append("未知")
        if (charging) sb.append("（正在充电）")
        sb.append('\n')
        val taken = meds.filter { it.id in takenIds }
        val pending = meds.filter { it.id !in takenIds }
        when {
            meds.isEmpty() -> sb.append("今天没有吃药安排\n")
            pending.isEmpty() -> sb.append("今天吃药：已全部服用 ✓\n")
            taken.isEmpty() -> sb.append("今天吃药：还没确认（${pending.joinToString("、") { "${it.name} ${it.time}" }}）\n")
            else -> sb.append(
                "今天吃药：已服 ${taken.size} 种；还没确认：${pending.joinToString("、") { "${it.name} ${it.time}" }}\n"
            )
        }
        val loc = locationText?.trim().orEmpty()
        sb.append(if (loc.isNotEmpty()) loc else LOCATION_UNAVAILABLE_TEXT).append('\n')
        // v1.4.6：明天降温 / 高温提醒（天气已开启且数据可用时才附，让家人知道该嘱咐长辈什么）
        weatherAdvice?.trim()?.takeIf { it.isNotEmpty() }?.let { sb.append("提醒：").append(it).append('\n') }
        sb.append("时间：")
            .append(java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(nowMs)))
        return sb.toString()
    }

    // —— Android 侧小工具 ——

    fun hasNotificationAccess(context: Context): Boolean {
        return try {
            val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
            val component = ComponentName(context, ElderRemoteSmsService::class.java)
            val full = component.flattenToString()
            val short = component.flattenToShortString()
            enabled.split(':').any { it == full || it == short }
        } catch (_: Throwable) { false }
    }

    fun openNotificationAccessSettings(context: Context): Boolean {
        return try {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (_: Throwable) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: Throwable) { false }
        }
    }

    fun batteryStatus(context: Context): Pair<Int, Boolean> {
        return try {
            val bm = context.getSystemService(android.os.BatteryManager::class.java) ?: return -1 to false
            val pct = try { bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) } catch (_: Throwable) { -1 }
            val charging = try { bm.isCharging } catch (_: Throwable) { false }
            (if (pct in 0..100) pct else -1) to charging
        } catch (_: Throwable) { -1 to false }
    }

    /**
     * v1.4.8：现场组装一条完整报平安正文（电量 / 吃药 / 天气提醒 + 传入的位置文本）。
     * 家人短信指令回复与每日自动报平安共用，保证两种渠道内容一致；异常时返回 null（调用方跳过发送）。
     */
    fun composeStatusNow(context: Context, locationText: String?): String? = try {
        val app = context.applicationContext
        val (battery, charging) = batteryStatus(app)
        val today = java.time.LocalDate.now().toString()
        val taken = try { ElderMedsStore(app).takenToday(today) } catch (_: Throwable) { emptySet() }
        val meds = try { ElderMedsStore(app).load() } catch (_: Throwable) { emptyList() }
        // 天气已开启且有当天取到的「明天」数据时附一句降温 / 高温提醒（本地缓存，不额外联网）
        val advice = try {
            val p = ElderPrefs(app)
            if (p.weatherEnabled) {
                ElderWeatherLogic.smsAdviceText(
                    ElderWeatherLogic.fromCacheJson(p.weatherCacheJson),
                    System.currentTimeMillis(),
                )
            } else null
        } catch (_: Throwable) { null }
        composeStatus(
            nowMs = System.currentTimeMillis(),
            batteryPercent = battery,
            charging = charging,
            meds = meds,
            takenIds = taken,
            locationText = locationText,
            weatherAdvice = advice,
        )
    } catch (_: Throwable) {
        null
    }

    fun sendSms(context: Context, rawPhone: String, body: String): Boolean {
        val phone = ElderFamily.normalizePhone(rawPhone)
        if (!ElderFamily.isValidPhone(phone)) return false
        if (context.checkSelfPermission(android.Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) return false
        return try {
            val sms = context.getSystemService(SmsManager::class.java)
                ?: @Suppress("DEPRECATION") SmsManager.getDefault()
            val parts = sms.divideMessage(body)
            if (parts.size == 1) sms.sendTextMessage(phone, null, parts[0], null, null)
            else sms.sendMultipartTextMessage(phone, null, parts, null, null)
            true
        } catch (_: Throwable) { false }
    }
}
