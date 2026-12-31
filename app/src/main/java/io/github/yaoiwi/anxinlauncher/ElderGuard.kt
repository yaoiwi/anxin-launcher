package io.github.yaoiwi.anxinlauncher

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * 长辈桌面与子女 PIN 保护、磁贴动作规则与主题策略的纯逻辑（无 Android 框架依赖）；
 * 本地偏好存储见 ElderPrefs.kt。
 * 设计约束：
 *  - 零 root / 零 Xposed / 零网络依赖，没 root 的手机上桌面照常完整可用；
 *  - PIN 哈希单独存 SharedPreferences（不进 Config JSON，避免导出配置/发给 hook 进程时泄露）；
 *  - 不锁死用户：只保护「进入安心桌面子女设置」，不拦截家人页、求助页和紧急拨号；退出出口在子女设置与系统默认桌面设置里。
 */
object ElderGuard {
    /** v0.10.0：从长辈桌面「首次提醒」直达子女设置某个面板的 Intent extra 与取值 */
    const val EXTRA_SETTINGS_PANEL = "open_panel"
    const val PANEL_PERMISSIONS = "permissions"
    const val PANEL_KEEPALIVE = "keepalive"

    /** 默认桌面主题：1 = Windows 磁贴（0 简约卡片 / 2 客厅大屏），全新安装与旧备份缺省均用此值 */
    const val DEFAULT_HOME_STYLE = 1

    // 内置动作磁贴的 key（用 @ 前缀与普通包名区分）
    const val ACTION_DIAL = "@action/dial"
    const val ACTION_SMS = "@action/sms"
    const val ACTION_CAMERA = "@action/camera"
    const val ACTION_FAMILY = "@action/family"
    /** v0.3.0：打开系统通讯录选人后拨号（不读整本通讯录），以及微信语音/视频入口 */
    const val ACTION_CONTACT_PICK = "@action/contact_pick"
    /** v0.7.9：通用「微信通话」入口：点开选人页；v0.10.1 起默认打视频（视频按钮在左），可切打语音 */
    const val ACTION_WX_CALL = "@action/wx_call"
    /** 旧版「微信语音 / 微信视频」通用键：只用于升级迁移，不再出现在可添加列表 */
    const val ACTION_WX_VOICE = "@action/wx_voice"
    const val ACTION_WX_VIDEO = "@action/wx_video"
    /** v0.4.0：紧急信息卡（大字住址/病史 + 一键导航回家）与手电筒 */
    const val ACTION_INFO = "@action/info"
    const val ACTION_TORCH = "@action/torch"
    /** v0.4.1：夜灯——全屏柔光，晚上起夜照明，不刺眼 */
    const val ACTION_NIGHT = "@action/night"
    /** v0.12.0：屏幕亮度快捷调档（25% / 50% / 75% / 100% 循环，需「修改系统设置」权限） */
    const val ACTION_BRIGHTNESS = "@action/brightness"
    /** v0.5.0：未接来电提醒、大字拨号盘（v0.7.0 起移除语音交互） */
    const val ACTION_MISSED = "@action/missed_calls"
    const val ACTION_DIALPAD = "@action/dialpad"
    /** v0.5.0：微信 / 支付宝 收款码与扫一扫（四个独立动作） */
    const val ACTION_WX_RECEIVE_QR = "@action/wx_receive_qr"
    const val ACTION_WX_SCAN = "@action/wx_scan"
    const val ACTION_ALIPAY_RECEIVE_QR = "@action/alipay_receive_qr"
    const val ACTION_ALIPAY_SCAN = "@action/alipay_scan"
    /** v0.15.33：微信 / 支付宝 付款码（向商家出示），用启动参数 / scheme 直达 */
    const val ACTION_WX_PAY = "@action/wx_pay"
    const val ACTION_ALIPAY_PAY = "@action/alipay_pay"
    /** v0.14.0：「今日提醒」动态磁贴——上半区轮播下次吃药/日程，底部名称常驻 */
    const val ACTION_TODAY = "@action/today_remind"
    /** v1.1.7：「语音报时」一键朗读当前时间、星期与农历 */
    const val ACTION_TIME_SPEECH = "@action/time_speech"
    /** v1.1.7：「调大音量」一键提升铃声与媒体音量（v1.4.2 起拆为两个独立磁贴，旧键保留兼容已放好的桌面） */
    const val ACTION_VOLUME_UP = "@action/volume_up"
    /** v1.4.2：「调大铃声」只调来电铃声，防止漏接电话 */
    const val ACTION_RING_UP = "@action/ring_up"
    /** v1.4.2：「调大媒体音量」只调微信语音/视频等媒体声音 */
    const val ACTION_MEDIA_UP = "@action/media_up"
    /** v1.4.8：「调小音量」两条流一起往下调，电视/视频太吵时一键减音 */
    const val ACTION_VOLUME_DOWN = "@action/volume_down"

    /** 绑定到具体人的卡片 key 前缀（参数化内置动作，键里只存号码或家人 id，姓名放标签覆盖表） */
    private const val PREFIX_CALL_PERSON = "@action/call_person/"
    private const val PREFIX_WX_VOICE_PERSON = "@action/wx_voice_person/"
    private const val PREFIX_WX_VIDEO_PERSON = "@action/wx_video_person/"

    /**
     * 预置磁贴顺序（位置固定，不随使用情况重排——老人靠肌肉记忆找位置）。
     * v0.15.29 按用户真机确认重设为 6 项：微信通话、抖音、家人、打电话、微信扫一扫、支付宝扫一扫；
     * 其余内置动作与普通应用一律不再默认放首页，仍可在「管理桌面磁贴」里手动添加。
     * 已有配置的磁贴列表不会被改动（不挪老人已记住的位置）。
     */
    val DEFAULT_TILES: List<String> = listOf(
        ACTION_WX_CALL,
        "com.ss.android.ugc.aweme",
        ACTION_FAMILY,
        ACTION_DIAL,
        ACTION_WX_SCAN,
        ACTION_ALIPAY_SCAN,
    )

    fun isActionKey(key: String): Boolean = key.startsWith("@action/")

    /** 磁贴显示名：内置动作给生活化中文名，普通应用交给 labelResolver 查系统名 */
    fun tileLabel(key: String, labelResolver: (String) -> String): String = when (key) {
        ACTION_DIAL -> "打电话"
        ACTION_SMS -> "发短信"
        ACTION_CAMERA -> "拍照"
        ACTION_FAMILY -> "家人"
        ACTION_CONTACT_PICK -> "找联系人"
        ACTION_WX_CALL, ACTION_WX_VOICE, ACTION_WX_VIDEO -> "微信通话"
        ACTION_INFO -> "信息卡"
        ACTION_TORCH -> "手电筒"
        ACTION_NIGHT -> "夜灯"
        ACTION_BRIGHTNESS -> "屏幕亮度"
        ACTION_MISSED -> "未接来电"
        ACTION_DIALPAD -> "大字拨号"
        ACTION_WX_RECEIVE_QR -> "微信收款码"
        ACTION_WX_SCAN -> "微信扫一扫"
        ACTION_ALIPAY_RECEIVE_QR -> "支付宝收款码"
        ACTION_ALIPAY_SCAN -> "支付宝扫一扫"
        ACTION_WX_PAY -> "微信付款码"
        ACTION_ALIPAY_PAY -> "支付宝付款码"
        ACTION_TODAY -> "今日提醒"
        ACTION_TIME_SPEECH -> "语音报时"
        ACTION_VOLUME_UP -> "调大音量"
        ACTION_RING_UP -> "调大铃声"
        ACTION_MEDIA_UP -> "调大媒体音量"
        ACTION_VOLUME_DOWN -> "调小音量"
        else -> callPersonPhone(key)
            ?: wxPersonTarget(key)?.let { if (it.first) "微信语音" else "微信视频" }
            ?: labelResolver(key).ifBlank { key }
    }

    /** 内置动作圆角徽标里的单字（与文字标签同时出现，不靠颜色单独传意） */
    fun tileBadge(key: String): String = when (key) {
        ACTION_DIAL -> "话"
        ACTION_SMS -> "信"
        ACTION_CAMERA -> "拍"
        ACTION_FAMILY -> "家"
        ACTION_CONTACT_PICK -> "联"
        ACTION_WX_CALL, ACTION_WX_VOICE, ACTION_WX_VIDEO -> "通"
        ACTION_INFO -> "急"
        ACTION_TORCH -> "灯"
        ACTION_NIGHT -> "夜"
        ACTION_BRIGHTNESS -> "亮"
        ACTION_MISSED -> "未"
        ACTION_DIALPAD -> "号"
        ACTION_WX_RECEIVE_QR -> "收"
        ACTION_WX_SCAN -> "扫"
        ACTION_ALIPAY_RECEIVE_QR -> "收"
        ACTION_ALIPAY_SCAN -> "扫"
        ACTION_WX_PAY -> "付"
        ACTION_ALIPAY_PAY -> "付"
        ACTION_TODAY -> "醒"
        ACTION_TIME_SPEECH -> "时"
        ACTION_VOLUME_UP -> "音"
        ACTION_RING_UP -> "铃"
        ACTION_MEDIA_UP -> "媒"
        ACTION_VOLUME_DOWN -> "小"
        else -> when {
            callPersonPhone(key) != null -> "拨"
            wxPersonTarget(key) != null -> if (wxPersonTarget(key)?.first == true) "语" else "视"
            else -> "·"
        }
    }

    /** 可在「添加磁贴」里直接挑选的内置动作（参数化的指定人卡片通过选择联系人/家人单独生成） */
    val ACTION_KEYS: List<String> = listOf(
        ACTION_DIAL,
        ACTION_CONTACT_PICK,
        ACTION_WX_CALL,
        ACTION_INFO,
        ACTION_TORCH,
        ACTION_NIGHT,
        ACTION_BRIGHTNESS,
        ACTION_SMS,
        ACTION_CAMERA,
        ACTION_FAMILY,
        ACTION_MISSED,
        ACTION_DIALPAD,
        ACTION_WX_RECEIVE_QR,
        ACTION_WX_SCAN,
        ACTION_ALIPAY_RECEIVE_QR,
        ACTION_ALIPAY_SCAN,
        ACTION_WX_PAY,
        ACTION_ALIPAY_PAY,
        ACTION_TODAY,
        ACTION_TIME_SPEECH,
        ACTION_RING_UP,
        ACTION_MEDIA_UP,
        ACTION_VOLUME_DOWN,
    )

    /** v0.5.0：哪些动作属于微信/支付宝收款码、付款码与扫一扫 */
    fun isQrAction(key: String): Boolean = key in setOf(
        ACTION_WX_RECEIVE_QR, ACTION_WX_SCAN, ACTION_ALIPAY_RECEIVE_QR, ACTION_ALIPAY_SCAN,
        ACTION_WX_PAY, ACTION_ALIPAY_PAY,
    )

    // —— v0.3.0 参数化卡片与排序/改名纯函数 ——

    /** 指定电话号码的快捷拨号卡 key；号码非法时返回 null */
    fun callPersonKey(phone: String): String? {
        val p = ElderFamily.normalizePhone(phone)
        return if (ElderFamily.isValidPhone(p)) PREFIX_CALL_PERSON + p else null
    }

    fun callPersonPhone(key: String): String? {
        if (!key.startsWith(PREFIX_CALL_PERSON)) return null
        val p = key.removePrefix(PREFIX_CALL_PERSON)
        return if (ElderFamily.isValidPhone(p)) p else null
    }

    /** 绑定某位家人的微信语音（voice=true）或视频（voice=false）卡片 key */
    fun wxPersonKey(voice: Boolean, contactId: String): String? {
        val id = contactId.trim()
        if (id.isEmpty()) return null
        return (if (voice) PREFIX_WX_VOICE_PERSON else PREFIX_WX_VIDEO_PERSON) + id
    }

    /** 解析个人微信卡：返回 (是否语音, 家人 contactId)；非个人微信卡返回 null */
    fun wxPersonTarget(key: String): Pair<Boolean, String>? = when {
        key.startsWith(PREFIX_WX_VOICE_PERSON) ->
            key.removePrefix(PREFIX_WX_VOICE_PERSON).trim().takeIf { it.isNotEmpty() }?.let { true to it }
        key.startsWith(PREFIX_WX_VIDEO_PERSON) ->
            key.removePrefix(PREFIX_WX_VIDEO_PERSON).trim().takeIf { it.isNotEmpty() }?.let { false to it }
        else -> null
    }

    fun isParameterizedAction(key: String): Boolean =
        callPersonPhone(key) != null || wxPersonTarget(key) != null

    fun isWeChatKey(key: String): Boolean =
        key == ACTION_WX_CALL || key == ACTION_WX_VOICE || key == ACTION_WX_VIDEO || wxPersonTarget(key) != null

    /** 旧版通用微信磁贴键（升级时自动并入 ACTION_WX_CALL） */
    fun isLegacyWxTile(key: String): Boolean = key == ACTION_WX_VOICE || key == ACTION_WX_VIDEO

    /**
     * v0.7.9 升级迁移：把旧版「微信语音」「微信视频」两个通用磁贴合并成一张「微信通话」。
     * 纯函数：保持首次出现的位置，合并后去重，其他卡片原样保留。
     */
    fun migrateLegacyWxTiles(tiles: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (raw in tiles) {
            val k = raw.trim()
            if (k.isEmpty()) continue
            out.add(if (isLegacyWxTile(k)) ACTION_WX_CALL else k)
        }
        return out.toList()
    }

    /** 卡片标签最多 12 个字，避免在 2 列大磁贴里挤爆 */
    fun sanitizeTileLabel(raw: String): String = raw.trim().take(12)

    /** 自定义名称优先，空则回落默认名 */
    fun effectiveTileLabel(key: String, customLabels: Map<String, String>, defaultLabel: (String) -> String): String =
        customLabels[key]?.trim()?.takeIf { it.isNotEmpty() } ?: defaultLabel(key)

    /** 保存/清除某个 key 的自定义名称（纯函数）；传空字符串表示恢复默认名称 */
    fun updateTileLabel(labels: Map<String, String>, key: String, rawLabel: String): Map<String, String> {
        val clean = sanitizeTileLabel(rawLabel)
        val next = labels.toMutableMap()
        if (clean.isEmpty()) next.remove(key) else next[key] = clean
        return next
    }

    /** 前移（delta=-1）或后移（delta=+1），越界钳制；找不到 key 原样返回（纯函数） */
    fun moveTile(tiles: List<String>, key: String, delta: Int): List<String> {
        val idx = tiles.indexOf(key)
        if (idx < 0) return tiles
        val target = (idx + delta).coerceIn(0, tiles.size - 1)
        if (target == idx) return tiles
        val m = tiles.toMutableList()
        val item = m.removeAt(idx)
        m.add(target, item)
        return m
    }

    fun removeTile(tiles: List<String>, key: String): List<String> = tiles.filterNot { it == key }

    /**
     * 原位替换某张卡片指向的 key（改名/换应用/绑定家人时用，位置不动）：
     * 若新 key 已存在于其他卡片，为避免重复 key 冲突，只移除被替换的旧卡片。
     */
    fun replaceTile(tiles: List<String>, oldKey: String, newKey: String): List<String> {
        val k = newKey.trim()
        val idx = tiles.indexOf(oldKey)
        if (k.isEmpty() || idx < 0) return tiles
        if (tiles.filterNot { it == oldKey }.contains(k)) return tiles.filterNot { it == oldKey }
        return tiles.map { if (it == oldKey) k else it }
    }

    /**
     * 过滤并规范化磁贴列表（纯函数便于单测）：
     *  - 去空白、去重、保持首次出现的顺序（位置固定）；
     *  - 内置动作仅保留系统里确实能打开的（availableActions）；
     *  - 普通包名仅保留已安装（installedPkgs）且非内置动作标识；
     *  - v0.5.2 起默认不设数量上限，桌面网格可上下滚动；[max] 仅用于显式截断的场景。
     */
    fun normalizeTiles(
        raw: List<String>,
        installedPkgs: Set<String>,
        availableActions: Set<String>,
        max: Int = Int.MAX_VALUE,
    ): List<String> {
        val out = LinkedHashSet<String>()
        for (item in raw) {
            val trimmed = item.trim()
            if (trimmed.isEmpty()) continue
            val k = if (isLegacyWxTile(trimmed)) ACTION_WX_CALL else trimmed
            if (out.contains(k)) continue
            val ok = if (isActionKey(k)) (k in availableActions || isParameterizedAction(k)) else k in installedPkgs
            if (ok) {
                out.add(k)
                if (out.size >= max) break
            }
        }
        return out.toList()
    }

    // —— PIN 纯函数（JVM 单测可直接跑）——

    /** v1.1.4：新设 PIN 最短 6 位；旧 4~5 位 PIN 仍可正常输入与校验 */
    const val PIN_MIN_LEN = 6
    /** 输入校验下限保持 4 位，兼容老用户已设的 4~5 位 PIN */
    const val PIN_INPUT_MIN_LEN = 4
    const val PIN_MAX_LEN = 8
    const val PIN_HINT_MAX = 20
    const val PIN_MAX_FAILURES = 5
    const val PIN_LOCKOUT_MS = 60_000L
    /** 验证通过后 5 分钟内重进子女设置免重复输 PIN（子女连续调几项设置不用反复输） */
    const val SESSION_UNLOCK_MS = 5 * 60_000L

    /** v0.2.0 起新 PIN 用 PBKDF2-HMAC-SHA256 存；老哈希仍可校验，验证通过后自动升级 */
    const val PIN_ALGO_PBKDF2 = "pbkdf2-sha256"
    const val PIN_ALGO_LEGACY = "sha256"
    /** v1.1.3 及以前未记录 iterations 的 PBKDF2 PIN 使用此轮数 */
    const val PIN_LEGACY_PBKDF2_ITERATIONS = 100_000
    /** v1.1.4：与备份口令对齐，提升至 310,000 轮 */
    const val PIN_PBKDF2_ITERATIONS = 310_000
    private const val MIN_PIN_ITERATIONS = 10_000
    private const val MAX_PIN_ITERATIONS = 600_000

    fun isValidPin(pin: String): Boolean =
        pin.length in PIN_MIN_LEN..PIN_MAX_LEN && pin.all { it in '0'..'9' }

    fun safePinIterations(stored: Int): Int =
        if (stored in MIN_PIN_ITERATIONS..MAX_PIN_ITERATIONS) stored else PIN_LEGACY_PBKDF2_ITERATIONS

    fun hashPin(pin: String, saltHex: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest((saltHex + ":" + pin).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { b -> "%02x".format(b.toInt() and 0xFF) }
    }

    fun verifyPin(pin: String, saltHex: String, expectedHash: String): Boolean {
        if (expectedHash.isEmpty()) return false
        return MessageDigest.isEqual(
            hashPin(pin, saltHex).toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8),
        )
    }

    /**
     * PBKDF2-HMAC-SHA256（纯 JVM 可测，Android API 26+ 自带）。
     * 6~8 位纯数字 PIN 熵仍有限，加盐慢哈希抬高离线爆破成本；轮数随信封/偏好记录，旧 PIN 可无损升级。
     */
    fun hashPinPbkdf2(pin: String, saltHex: String, iterations: Int = PIN_PBKDF2_ITERATIONS): String {
        val spec = PBEKeySpec(pin.toCharArray(), saltHex.toByteArray(Charsets.UTF_8), iterations, 256)
        return try {
            val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            key.joinToString("") { b -> "%02x".format(b.toInt() and 0xFF) }
        } finally {
            spec.clearPassword()
        }
    }

    fun verifyPinPbkdf2(
        pin: String,
        saltHex: String,
        expectedHash: String,
        iterations: Int = PIN_PBKDF2_ITERATIONS,
    ): Boolean {
        if (expectedHash.isEmpty()) return false
        val actual = hashPinPbkdf2(pin, saltHex, iterations)
        return MessageDigest.isEqual(actual.toByteArray(Charsets.UTF_8), expectedHash.toByteArray(Charsets.UTF_8))
    }

    fun randomSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { b -> "%02x".format(b.toInt() and 0xFF) }
    }

    data class PinFailState(val failCount: Int, val lockUntilMs: Long)

    /** 登记一次 PIN 输错（纯函数）：累计到上限触发锁定期，返回新状态 */
    fun nextFailState(prev: PinFailState, nowMs: Long, maxFailures: Int = PIN_MAX_FAILURES): PinFailState {
        // 已处于锁定中：不叠加顺延，避免越错锁越久把子女也锁住
        if (lockoutRemainingMs(prev, nowMs) > 0L) return prev
        val nextCount = prev.failCount + 1
        return if (nextCount >= maxFailures) PinFailState(0, nowMs + PIN_LOCKOUT_MS)
        else PinFailState(nextCount, 0L)
    }

    fun lockoutRemainingMs(state: PinFailState, nowMs: Long): Long =
        (state.lockUntilMs - nowMs).coerceAtLeast(0L)

    /**
     * 进入 MainActivity（子女设置）是否需要先过 PIN（纯函数）：
     * 必须同时满足「开关开启 + 已设 PIN + 当前不在免密会话内」。
     */
    fun needsPinGate(pinEnabled: Boolean, hasPin: Boolean, sessionUnlockedUntilMs: Long, nowMs: Long): Boolean =
        pinEnabled && hasPin && nowMs >= sessionUnlockedUntilMs

    /**
     * 从系统 HOME Activity 候选里挑一个「原桌面」（纯函数便于单测）：
     * [candidates] 为 (包名, Activity 类名) 列表；排除自己，保持系统返回顺序取第一个。
     */
    fun pickFallbackLauncher(
        candidates: List<Pair<String, String>>, selfPkg: String
    ): Pair<String, String>? =
        candidates.firstOrNull { it.first.isNotBlank() && it.first != selfPkg && it.second.isNotBlank() }

    // —— v0.11.0：深色模式三态（跟随系统 / 浅色 / 深色）——

    const val DARK_MODE_SYSTEM = "system"
    const val DARK_MODE_LIGHT = "light"
    const val DARK_MODE_DARK = "dark"

    /** 规范化深色模式值：空值或未知值一律回落「跟随系统」（纯函数） */
    fun normalizeDarkMode(raw: String?): String = when (raw?.trim()?.lowercase()) {
        DARK_MODE_LIGHT -> DARK_MODE_LIGHT
        DARK_MODE_DARK -> DARK_MODE_DARK
        else -> DARK_MODE_SYSTEM
    }

    /** 按设置与系统当前深浅色解析最终是否使用深色主题（纯函数） */
    fun isDarkTheme(mode: String?, systemDark: Boolean): Boolean = when (normalizeDarkMode(mode)) {
        DARK_MODE_DARK -> true
        DARK_MODE_LIGHT -> false
        else -> systemDark
    }

    /** 深色模式选项名：跟随系统 / 浅色 / 深色 */
    fun darkModeLabel(mode: String?): String = when (normalizeDarkMode(mode)) {
        DARK_MODE_LIGHT -> "浅色"
        DARK_MODE_DARK -> "深色"
        else -> "跟随系统"
    }

    /** 设置页显示用：跟随系统时带上当前实际生效的深浅色，如「跟随系统（当前深色）」 */
    fun darkModeSummary(mode: String?, systemDark: Boolean): String {
        val m = normalizeDarkMode(mode)
        return if (m == DARK_MODE_SYSTEM) {
            "跟随系统（当前${if (systemDark) "深色" else "浅色"}）"
        } else darkModeLabel(m)
    }

    /** 旧版只有布尔深色开关（elderDarkMode）：迁移时明确开/关过的沿用，没设过默认跟随系统 */
    fun migrateLegacyDarkMode(hasLegacy: Boolean, legacyValue: Boolean): String = when {
        !hasLegacy -> DARK_MODE_SYSTEM
        legacyValue -> DARK_MODE_DARK
        else -> DARK_MODE_LIGHT
    }

    /**
     * v0.13.0：手机（最小宽度 < 600dp）锁定竖屏，避免横屏时大磁贴被拉宽、顶部提示条挤占可视高度；
     * 平板 / 折叠屏展开（sw600dp 及以上）保留横屏能力，两列磁贴仍可读。
     */
    fun shouldLockPortrait(smallestWidthDp: Int): Boolean = smallestWidthDp < 600
}
