package io.github.yaoiwi.anxinlauncher

import android.content.Context
import androidx.core.content.edit

/** v1.1.4：从 ElderGuard.kt 拆出的本地偏好存储（SharedPreferences），与 ElderGuard 纯函数配合 */
class ElderPrefs(context: Context) {
    private val sp =
        context.applicationContext.getSharedPreferences("elder_prefs", Context.MODE_PRIVATE)

    /** v0.15.31：同进程监听偏好变化（首页用事件替代每秒轮询） */
    fun registerPrefsListener(
        listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterPrefsListener(
        listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        sp.unregisterOnSharedPreferenceChangeListener(listener)
    }

    var pinEnabled: Boolean
        get() = sp.getBoolean("pinEnabled", false)
        set(v) {
            sp.edit { putBoolean("pinEnabled", v) }
        }

    /** 长辈桌面字号档位：0 标准 / 1 大 / 2 特大（ElderFontTier 负责解释） */
    var fontTier: Int
        get() = sp.getInt("elderFontTier", 0).coerceIn(0, 2)
        set(v) {
            sp.edit { putInt("elderFontTier", v.coerceIn(0, 2)) }
        }

    /**
     * v0.11.0：深色模式三态：system 跟随系统 / light 浅色 / dark 深色。默认跟随系统。 旧版布尔键 elderDarkMode
     * 读取时自动迁移：明确开/关过的沿用，没设过默认跟随系统。
     */
    var darkThemeMode: String
        get() {
            val saved = sp.getString("elderDarkModeMode", null)
            if (saved != null) return ElderGuard.normalizeDarkMode(saved)
            return ElderGuard.migrateLegacyDarkMode(
                hasLegacy = sp.contains("elderDarkMode"),
                legacyValue = sp.getBoolean("elderDarkMode", false),
            )
        }
        set(v) {
            sp.edit {
                putString("elderDarkModeMode", ElderGuard.normalizeDarkMode(v))
                remove("elderDarkMode")
            }
        }

    /** 一键直拨：默认 false（打开系统拨号盘并预填号码，老人再按绿色拨号键）；true 时请求 CALL_PHONE 后直接呼出 */
    var directDial: Boolean
        get() = sp.getBoolean("directDial", false)
        set(v) {
            sp.edit { putBoolean("directDial", v) }
        }

    /** v0.7.3：首次拨号时是否已自动问过「读取电话状态」（用于沿用系统默认电话卡） */
    var simPermissionPrompted: Boolean
        get() = sp.getBoolean("simPermissionPrompted", false)
        set(v) {
            sp.edit { putBoolean("simPermissionPrompted", v) }
        }

    /** v0.8.1：默认电话卡卡槽。-1 = 跟随系统默认卡（默认），0 = 卡1，1 = 卡2。 指定后拨号优先使用该卡槽；该卡槽没插卡时自动回落到系统默认卡。 */
    var preferredSimSlot: Int
        get() = sp.getInt("preferredSimSlot", -1).coerceIn(-1, 1)
        set(v) {
            sp.edit { putInt("preferredSimSlot", v.coerceIn(-1, 1)) }
        }

    /**
     * v0.4.1：微信来电自动接听（默认关闭，参考银杏 OldLauncher，只认「管理家人」里的 微信备注名/姓名）。开启且安心桌面通话助手（无障碍服务）已连接后，子女打微信语音/视频
     * 过来会自动点「接听」；非家人来电一律不代接，也绝不点「挂断」。
     */
    var wxAutoAnswer: Boolean
        get() = sp.getBoolean("wxAutoAnswer", false)
        set(v) {
            sp.edit { putBoolean("wxAutoAnswer", v) }
        }

    /**
     * v0.4.3：首页磁贴主题。0 = 简约卡片（白底圆角、一行一张，v0.4.1 及之前的样子）； 1 = Windows 磁贴（纯平色块、直角、大小混排、动态信息，v0.4.2 引入）；
     * 2 = 客厅大屏（v0.15.36：深色底 + 2 列圆角渐变大块 + 白色实心图标，替换原大字单列）。默认 1。
     */
    var homeStyle: Int
        get() = sp.getInt("homeStyle", ElderGuard.DEFAULT_HOME_STYLE).coerceIn(0, 2)
        set(v) {
            sp.edit { putInt("homeStyle", v.coerceIn(0, 2)) }
        }

    /** v0.5.0：紧急求助时自动给家人发含位置的求助短信（默认关，需显式授权） */
    var sosAutoSms: Boolean
        get() = sp.getBoolean("sosAutoSms", false)
        set(v) {
            sp.edit { putBoolean("sosAutoSms", v) }
        }

    /** v1.1.5：适老化系统设置清单的已完成项 id（逗号分隔），只存本机 */
    var elderCareChecklistDone: String
        get() = sp.getString("elderCareChecklistDone", "") ?: ""
        set(v) {
            sp.edit { putString("elderCareChecklistDone", v) }
        }

    /** v1.1.5：紧急求助 5 秒倒计时后自动免提拨打首选家人（默认开，倒计时内可取消） */
    var sosAutoCall: Boolean
        get() = sp.getBoolean("sosAutoCall", true)
        set(v) {
            sp.edit { putBoolean("sosAutoCall", v) }
        }

    // 以下三个 key 属于已移除的「安心签到」功能，仅保留读写以兼容旧数据与 v14 备份格式，不再有 UI 或业务逻辑使用
    /** 已停用：旧版安心签到开关（保留用于 v14 备份导出） */
    var checkInEnabled: Boolean
        get() = sp.getBoolean("checkInEnabled", true)
        set(v) {
            sp.edit { putBoolean("checkInEnabled", v) }
        }

    /** v1.2.0：服药日报给家人开关（默认关，需显式授权） */
    var medReportEnabled: Boolean
        get() = sp.getBoolean("medReportEnabled", false)
        set(v) {
            sp.edit { putBoolean("medReportEnabled", v) }
        }

    /** v1.2.0：最近一次服药日报的日期 key（yyyy-MM-dd），每天最多发一条 */
    var medReportLastDate: String
        get() = sp.getString("medReportLastDate", "") ?: ""
        set(v) {
            sp.edit { putString("medReportLastDate", v) }
        }

    /** v1.3.0：铃声静音保护（默认开），铃声为 0 时桌面提示一键调大 */
    var ringSilentGuardEnabled: Boolean
        get() = sp.getBoolean("ringSilentGuardEnabled", true)
        set(v) {
            sp.edit { putBoolean("ringSilentGuardEnabled", v) }
        }

    /** v1.3.0：家人短信大字提醒（默认关，需通知使用权，只计数不保存正文） */
    var familySmsAlertEnabled: Boolean
        get() = sp.getBoolean("familySmsAlertEnabled", false)
        set(v) {
            sp.edit { putBoolean("familySmsAlertEnabled", v) }
        }

    /** v1.3.0：家人未读短信条数（只存计数，正文留在系统短信应用里） */
    var familySmsUnread: Int
        get() = sp.getInt("familySmsUnread", 0)
        set(v) {
            sp.edit { putInt("familySmsUnread", v.coerceIn(0, 99)) }
        }

    /** v1.3.0：白天整点自动报时（默认关），07:00-21:00 整点播报一次 */
    var autoTimeSpeechEnabled: Boolean
        get() = sp.getBoolean("autoTimeSpeechEnabled", false)
        set(v) {
            sp.edit { putBoolean("autoTimeSpeechEnabled", v) }
        }

    /** v1.3.0：最近一次自动报时的小时 key（yyyy-MM-dd-HH），防同小时重复播报 */
    var lastAutoTimeSpeechKey: String
        get() = sp.getString("lastAutoTimeSpeechKey", "") ?: ""
        set(v) {
            sp.edit { putString("lastAutoTimeSpeechKey", v) }
        }

    /** v1.4.0：家人远程留言公告正文（空串 = 没有公告或已被「知道了」清掉）；不随备份恢复，避免旧公告复活 */
    var noticeText: String
        get() = sp.getString("noticeText", "") ?: ""
        set(v) {
            sp.edit { putString("noticeText", v) }
        }

    /** v1.4.0：公告设置时间，超过 72 小时自动不再显示 */
    var noticeSetAtMs: Long
        get() = sp.getLong("noticeSetAtMs", 0L)
        set(v) {
            sp.edit { putLong("noticeSetAtMs", v) }
        }

    /** v1.4.0：最近一次语音提醒过的公告设置时间；0 = 还没播过，避免每次回桌面都念 */
    var noticeAnnouncedAtMs: Long
        get() = sp.getLong("noticeAnnouncedAtMs", 0L)
        set(v) {
            sp.edit { putLong("noticeAnnouncedAtMs", v) }
        }

    /** v1.4.0：最近一次降温提醒的日期 key（yyyy-MM-dd），一天最多提醒一次 */
    var lastCoolingAlertDate: String
        get() = sp.getString("lastCoolingAlertDate", "") ?: ""
        set(v) {
            sp.edit { putString("lastCoolingAlertDate", v) }
        }

    /** v1.4.6：最近一次高温提醒的日期 key（yyyy-MM-dd），一天最多提醒一次 */
    var lastHeatAlertDate: String
        get() = sp.getString("lastHeatAlertDate", "") ?: ""
        set(v) {
            sp.edit { putString("lastHeatAlertDate", v) }
        }

    /** v0.15.3：紧急短信指定接收人 id（逗号分隔，最多 3 位；空串 = 默认按排序前 3 位） */
    var sosRecipientIds: String
        get() = sp.getString("sosRecipientIds", "") ?: ""
        set(v) {
            sp.edit { putString("sosRecipientIds", v) }
        }

    // —— v1.4.8：每日自动报平安（默认关闭，子女显式开启；接收人与紧急短信接收人共用） ——

    /** 每日自动报平安开关 */
    var autoCheckInEnabled: Boolean
        get() = sp.getBoolean("autoCheckInEnabled", false)
        set(v) {
            sp.edit { putBoolean("autoCheckInEnabled", v) }
        }

    /** 每日自动报平安发送时间（HH:mm，默认 20:00） */
    var autoCheckInTime: String
        get() = sp.getString("autoCheckInTime", ElderAutoCheckIn.DEFAULT_TIME) ?: ElderAutoCheckIn.DEFAULT_TIME
        set(v) {
            sp.edit { putString("autoCheckInTime", v) }
        }

    /** 最近一次自动报平安的日期 key（yyyy-MM-dd），一天最多发一次防重复 */
    var lastAutoCheckInDate: String
        get() = sp.getString("lastAutoCheckInDate", "") ?: ""
        set(v) {
            sp.edit { putString("lastAutoCheckInDate", v) }
        }

    // —— v1.4.9/v1.5.0：远程推送（多渠道，默认关闭；报平安全通道同时发，全失败回落短信；紧急求助短信与推送同时发） ——

    /** 远程推送总开关（默认关闭；v1.4.17 起覆盖所有推送通道，键名沿用 wxNotifyEnabled 兼容旧配置） */
    var wxNotifyEnabled: Boolean
        get() = sp.getBoolean("wxNotifyEnabled", false)
        set(v) {
            sp.edit { putBoolean("wxNotifyEnabled", v) }
        }

    /** PushPlus 推送令牌（家人在 pushplus.plus 官网复制；v1.4.11 起，替代 v1.4.9 的 wxPusherSpt） */
    var pushPlusToken: String
        get() = sp.getString("pushPlusToken", "") ?: ""
        set(v) {
            sp.edit { putString("pushPlusToken", v) }
        }

    // —— v1.4.17：多渠道推送（Bark / 企业微信 / 钉钉 / 飞书 / Server酱 / PushPlus / Telegram / Webhook） ——

    /** 某个推送通道是否启用；PushPlus 未单独设置过时沿用旧逻辑（填过有效 token 即视为启用） */
    fun isPushChannelEnabled(provider: PushProvider): Boolean {
        val key = "pushChannel_${provider.id}_enabled"
        if (sp.contains(key)) return sp.getBoolean(key, false)
        return provider == PushProvider.PUSHPLUS && ElderPushPlus.isValidToken(pushPlusToken)
    }

    fun setPushChannelEnabled(provider: PushProvider, enabled: Boolean) {
        sp.edit { putBoolean("pushChannel_${provider.id}_enabled", enabled) }
    }

    /** 读取通道的某个配置字段（PushPlus 的 token 沿用旧键 pushPlusToken，兼容已有用户） */
    fun pushField(provider: PushProvider, key: String): String {
        if (provider == PushProvider.PUSHPLUS && key == "token") return pushPlusToken
        return sp.getString("pushCfg_${provider.id}_$key", "") ?: ""
    }

    /** 读取通道完整配置（字段名 → 用户填写值） */
    fun pushConfig(provider: PushProvider): Map<String, String> =
        provider.fields.associate { it.key to pushField(provider, it.key) }

    /** 保存通道全部配置字段（末尾 trim）；PushPlus token 写回旧键保证兼容 */
    fun setPushFields(provider: PushProvider, values: Map<String, String>) {
        val clean = provider.fields.associate { it.key to values[it.key].orEmpty().trim() }
        if (provider == PushProvider.PUSHPLUS && clean.containsKey("token")) {
            pushPlusToken = clean["token"].orEmpty()
        }
        sp.edit {
            for ((k, v) in clean) {
                if (provider == PushProvider.PUSHPLUS && k == "token") continue
                putString("pushCfg_${provider.id}_$k", v)
            }
        }
    }

    /** v1.5.1：导出备份用——收集所有推送通道的启用状态与非空配置字段 */
    fun exportPushChannels(): Map<String, ElderBackup.PushChannelSnapshot> =
        PushProvider.values().associate { p ->
            p.id to ElderBackup.PushChannelSnapshot(
                enabled = isPushChannelEnabled(p),
                fields = pushConfig(p).filterValues { it.isNotBlank() },
            )
        }

    /**
     * v1.5.1：恢复备份里的推送通道配置（覆盖对应通道字段与启停）。
     * 旧备份没有通道块时保持现状，避免误清已有令牌。
     */
    fun restorePushChannels(channels: Map<String, ElderBackup.PushChannelSnapshot>) {
        if (channels.isEmpty()) return
        for (p in PushProvider.values()) {
            val ch = channels[p.id] ?: continue
            setPushFields(p, ch.fields)
            setPushChannelEnabled(p, ch.enabled)
        }
    }

    /** v0.15.9：双开应用按包名记住的默认启动目标（编码串由 ElderDualAppLogic 解析，v0.15.50 起随备份恢复） */
    var dualAppChoicesRaw: String
        get() = sp.getString("dualAppChoicesV1", "") ?: ""
        set(v) {
            sp.edit { putString("dualAppChoicesV1", v) }
        }

    fun getDualChoiceValue(pkg: String): String? =
        ElderDualAppLogic.choiceValueFor(dualAppChoicesRaw, pkg)

    fun setDualChoice(pkg: String, choice: ElderDualAppLogic.SavedChoice?) {
        dualAppChoicesRaw =
            if (choice == null) {
                ElderDualAppLogic.withoutPackage(dualAppChoicesRaw, pkg)
            } else {
                ElderDualAppLogic.withChoice(dualAppChoicesRaw, pkg, choice)
            }
    }

    /** 上一次实际提交求助短信的时间戳：防误触连续重发给家人造成骚扰（不存备份） */
    var lastSosSmsSentAtMs: Long
        get() = sp.getLong("lastSosSmsSentAtMs", 0L)
        set(v) {
            sp.edit { putLong("lastSosSmsSentAtMs", v) }
        }

    // —— v0.15.3：微信自动拨号失败兜底提示（跨进程持久化，服务记录后回桌面由首页弹大字框展示） ——
    var wxDialFailureAtMs: Long
        get() = sp.getLong(KEY_WX_DIAL_FAILURE_AT, 0L)
        set(v) {
            sp.edit { putLong(KEY_WX_DIAL_FAILURE_AT, v) }
        }

    var wxDialFailureMsg: String
        get() = sp.getString("wxDialFailureMsg", "") ?: ""
        set(v) {
            sp.edit { putString("wxDialFailureMsg", v) }
        }

    var wxDialFailurePhone: String
        get() = sp.getString("wxDialFailurePhone", "") ?: ""
        set(v) {
            sp.edit { putString("wxDialFailurePhone", v) }
        }

    var wxDialFailureContact: String
        get() = sp.getString("wxDialFailureContact", "") ?: ""
        set(v) {
            sp.edit { putString("wxDialFailureContact", v) }
        }

    var wxDialFailureDismissedAtMs: Long
        get() = sp.getLong(KEY_WX_DIAL_FAILURE_DISMISSED, 0L)
        set(v) {
            sp.edit { putLong(KEY_WX_DIAL_FAILURE_DISMISSED, v) }
        }

    fun saveWxDialFailure(message: String, phone: String, contact: String, atMs: Long) {
        sp.edit {
            putLong(KEY_WX_DIAL_FAILURE_AT, atMs)
            putString("wxDialFailureMsg", message.take(120))
            putString("wxDialFailurePhone", phone)
            putString("wxDialFailureContact", contact.take(20))
        }
    }

    fun dismissWxDialFailure() {
        sp.edit { putLong(KEY_WX_DIAL_FAILURE_DISMISSED, wxDialFailureAtMs) }
    }

    /** v0.5.0：首次子女设置向导是否已完成（或已跳过） */
    var setupWizardDone: Boolean
        get() = sp.getBoolean("setupWizardDone", false)
        set(v) {
            sp.edit { putBoolean("setupWizardDone", v) }
        }

    /** v0.10.0：首次进入长辈桌面时的「权限与保活」提醒是否已弹出过（避免每次按 Home 都弹） */
    var firstRunPromptShown: Boolean
        get() = sp.getBoolean("firstRunPromptShown", false)
        set(v) {
            sp.edit { putBoolean("firstRunPromptShown", v) }
        }

    /** v0.5.0：未接来电已读时间戳（打开未接来电浮层时更新） */
    var missedSeenAtMs: Long
        get() = sp.getLong("missedSeenAtMs", 0L)
        set(v) {
            sp.edit { putLong("missedSeenAtMs", v) }
        }

    /** v0.9.0：PIN 提示语（可选，最多 20 字），验证页可点「查看提示」，帮助子女回忆但不直接写密码 */
    var pinHint: String
        get() = sp.getString("pinHint", "").orEmpty()
        set(v) {
            sp.edit { putString("pinHint", v.trim().take(ElderGuard.PIN_HINT_MAX)) }
        }

    /** v0.9.0：最近一次导出备份的时间（0 表示从未导出过），用于备份超期提醒 */
    var lastBackupAtMs: Long
        get() = sp.getLong("lastBackupAtMs", 0L)
        set(v) {
            sp.edit { putLong("lastBackupAtMs", v) }
        }

    /** v0.9.0：家人来电语音播报（默认开启；只播报家人名单里的号码，非家人不播） */
    var announceCaller: Boolean
        get() = sp.getBoolean("announceCaller", true)
        set(v) {
            sp.edit { putBoolean("announceCaller", v) }
        }

    /** v0.11.1：陌生来电语音提醒（默认开启）：不在家人名单的号码也播报“陌生号码来电话了，请小心” */
    var warnStranger: Boolean
        get() = sp.getBoolean("warnStranger", true)
        set(v) {
            sp.edit { putBoolean("warnStranger", v) }
        }

    /** v0.9.0：提醒未确认重复响铃（默认开启）：首次响后仍未确认，每 10 分钟再响，最多 3 次 */
    var repeatUnconfirmed: Boolean
        get() = sp.getBoolean("repeatUnconfirmed", true)
        set(v) {
            sp.edit { putBoolean("repeatUnconfirmed", v) }
        }

    /** v0.12.0：提醒全屏页弹出时语音播报药名 / 日程（默认开启） */
    var speakReminders: Boolean
        get() = sp.getBoolean("speakReminders", true)
        set(v) {
            sp.edit { putBoolean("speakReminders", v) }
        }

    /** v0.12.0：夜间勿扰——22:00–07:00 的吃药 / 日程提醒推迟到早上 7:00（默认开启；紧急求助不受影响） */
    var quietHours: Boolean
        get() = sp.getBoolean("quietHours", true)
        set(v) {
            sp.edit { putBoolean("quietHours", v) }
        }

    /** v0.15.0：挂断电话 / 微信通话自动回到桌面（默认开启；用户主动切去别的 App 不拽回） */
    var returnHomeAfterCall: Boolean
        get() = sp.getBoolean("returnHomeAfterCall", true)
        set(v) {
            sp.edit { putBoolean("returnHomeAfterCall", v) }
        }

    // —— v0.15.0：免 Key 天气（Open-Meteo）——只存子女选定的城市与天气缓存，不存定位信息 ——
    var weatherEnabled: Boolean
        get() = sp.getBoolean("weatherEnabled", false)
        set(v) {
            sp.edit { putBoolean("weatherEnabled", v) }
        }

    var weatherCityCode: Int
        get() = sp.getInt("weatherCityCode", 0)
        set(v) {
            sp.edit { putInt("weatherCityCode", v) }
        }

    var weatherCityName: String
        get() = sp.getString("weatherCityName", "") ?: ""
        set(v) {
            sp.edit { putString("weatherCityName", v) }
        }

    var weatherCityLat: Double
        get() = sp.getString("weatherCityLat", "0")?.toDoubleOrNull() ?: 0.0
        set(v) {
            sp.edit { putString("weatherCityLat", v.toString()) }
        }

    var weatherCityLon: Double
        get() = sp.getString("weatherCityLon", "0")?.toDoubleOrNull() ?: 0.0
        set(v) {
            sp.edit { putString("weatherCityLon", v.toString()) }
        }

    var weatherCacheJson: String
        get() = sp.getString("weatherCacheJson", "") ?: ""
        set(v) {
            sp.edit { putString("weatherCacheJson", v) }
        }

    var weatherLastStatus: String
        get() = sp.getString("weatherLastStatus", "") ?: ""
        set(v) {
            sp.edit { putString("weatherLastStatus", v) }
        }

    /** v0.12.0：最近一次从安心桌面发起拨号的时间（接通校验窗口见 ElderCallReturn.DIAL_LINK_MS） */
    var callFromHomeAtMs: Long
        get() = sp.getLong("callFromHomeAtMs", 0L)
        set(v) {
            sp.edit { putLong("callFromHomeAtMs", v) }
        }

    /** v0.15.2：从桌面拨出的电话已接通（OFFHOOK）时间；持久化保存，防通话中进程被系统杀掉后挂断丢状态 */
    var callFromHomeOffhookAtMs: Long
        get() = sp.getLong("callFromHomeOffhookAtMs", 0L)
        set(v) {
            sp.edit { putLong("callFromHomeOffhookAtMs", v) }
        }

    /** v0.12.0：短信报平安 / 找手机（默认关闭，需先授予通知使用权与短信权限） */
    var remoteSms: Boolean
        get() = sp.getBoolean("remoteSms", false)
        set(v) {
            sp.edit { putBoolean("remoteSms", v) }
        }

    /** v0.13.0：锁定桌面布局（默认关闭，防老人长按误改卡片）。 开启后首页长按卡片只提示「桌面已锁定」，要改卡片须让子女到「子女设置 → 桌面 → 锁定桌面布局」关闭。 */
    var lockHomeLayout: Boolean
        get() = sp.getBoolean("lockHomeLayout", false)
        set(v) {
            sp.edit { putBoolean("lockHomeLayout", v) }
        }

    /** v0.14.4：Windows 开始屏幕磁贴大小模式：0 统一大磁贴（默认） / 1 大小混排 */
    var tileSizeMode: Int
        get() =
            ElderStartScreenLogic.normalizeSizeMode(
                sp.getInt("tileSizeMode", ElderStartScreenLogic.SIZE_UNIFORM)
            )
        set(v) {
            sp.edit { putInt("tileSizeMode", ElderStartScreenLogic.normalizeSizeMode(v)) }
        }

    /** v0.14.4：动态磁贴上半区慢速轮播（默认关；开启后在图标与信息间轮播，底部名称不变） */
    var liveTileRotate: Boolean
        get() = sp.getBoolean("liveTileRotate", false)
        set(v) {
            sp.edit { putBoolean("liveTileRotate", v) }
        }

    /** 单卡尺寸覆盖表（key → SPAN_SMALL/WIDE/LARGE），只保存显式设置的项 */
    fun tileSpanOverrides(): Map<String, Int> =
        ElderStartScreenLogic.parseSpans(sp.getString("tileSpanOverrides", null))

    fun tileSpanOverride(key: String): Int =
        ElderStartScreenLogic.normalizeSpanOverride(tileSpanOverrides()[key] ?: 0)

    fun setTileSpanOverride(key: String, span: Int) {
        val next = ElderStartScreenLogic.withSpanOverride(tileSpanOverrides(), key, span)
        sp.edit { putString("tileSpanOverrides", ElderStartScreenLogic.formatSpans(next)) }
    }

    /** v0.15.6：恢复备份时整体替换尺寸覆盖表，清掉备份之后新增的残留覆盖 */
    fun replaceTileSpanOverrides(map: Map<String, Int>) {
        val clean = ElderStartScreenLogic.sanitizeSpans(map)
        sp.edit { putString("tileSpanOverrides", ElderStartScreenLogic.formatSpans(clean)) }
    }

    val hasPin: Boolean
        get() = sp.getString("pinHash", "").orEmpty().isNotEmpty()

    fun savePin(pin: String) {
        val salt = ElderGuard.randomSaltHex()
        sp.edit {
            putString("pinSalt", salt)
            putString("pinHash", ElderGuard.hashPinPbkdf2(pin, salt))
            putString("pinAlgo", ElderGuard.PIN_ALGO_PBKDF2)
            putInt("pinIterations", ElderGuard.PIN_PBKDF2_ITERATIONS)
            putInt("failCount", 0)
            putLong("lockUntilMs", 0L)
        }
    }

    fun clearPin() {
        sp.edit {
            remove("pinSalt")
            remove("pinHash")
            remove("pinAlgo")
            remove("pinIterations")
            putInt("failCount", 0)
            putLong("lockUntilMs", 0L)
        }
    }

    private fun failState() =
        ElderGuard.PinFailState(sp.getInt("failCount", 0), sp.getLong("lockUntilMs", 0L))

    fun lockoutRemainingMs(nowMs: Long = System.currentTimeMillis()): Long =
        ElderGuard.lockoutRemainingMs(failState(), nowMs)

    /** 校验结果：unlocked / lockedOutMs / 剩余尝试次数 */
    sealed class VerifyResult {
        object Unlocked : VerifyResult()

        data class LockedOut(val remainingMs: Long) : VerifyResult()

        data class Wrong(val attemptsLeft: Int) : VerifyResult()
    }

    fun verify(pin: String, nowMs: Long = System.currentTimeMillis()): VerifyResult {
        val prev = failState()
        val locked = ElderGuard.lockoutRemainingMs(prev, nowMs)
        if (locked > 0L) return VerifyResult.LockedOut(locked)
        val salt = sp.getString("pinSalt", "").orEmpty()
        val hash = sp.getString("pinHash", "").orEmpty()
        val algo = sp.getString("pinAlgo", ElderGuard.PIN_ALGO_LEGACY).orEmpty()
        val storedIterations = sp.getInt("pinIterations", -1)
        val ok =
            if (algo == ElderGuard.PIN_ALGO_PBKDF2) {
                // 未记录 iterations 的旧 PBKDF2 哈希按 100k 轮校验，验证通过后升级到 310k
                ElderGuard.verifyPinPbkdf2(
                    pin,
                    salt,
                    hash,
                    ElderGuard.safePinIterations(storedIterations),
                )
            } else {
                ElderGuard.verifyPin(pin, salt, hash)
            }
        if (ok) {
            sp.edit {
                putInt("failCount", 0)
                putLong("lockUntilMs", 0L)
                // 老版本单次 SHA-256 或旧轮数 PBKDF2 在验证通过时静默升级，用户无感
                if (
                    algo != ElderGuard.PIN_ALGO_PBKDF2 ||
                        storedIterations != ElderGuard.PIN_PBKDF2_ITERATIONS
                ) {
                    val newSalt = ElderGuard.randomSaltHex()
                    putString("pinSalt", newSalt)
                    putString("pinHash", ElderGuard.hashPinPbkdf2(pin, newSalt))
                    putString("pinAlgo", ElderGuard.PIN_ALGO_PBKDF2)
                    putInt("pinIterations", ElderGuard.PIN_PBKDF2_ITERATIONS)
                }
            }
            sessionUnlockedUntilMs = nowMs + ElderGuard.SESSION_UNLOCK_MS
            return VerifyResult.Unlocked
        }
        val next = ElderGuard.nextFailState(prev, nowMs)
        sp.edit {
            putInt("failCount", next.failCount)
            putLong("lockUntilMs", next.lockUntilMs)
        }
        val remainLock = ElderGuard.lockoutRemainingMs(next, nowMs)
        return if (remainLock > 0L) VerifyResult.LockedOut(remainLock)
        else VerifyResult.Wrong(ElderGuard.PIN_MAX_FAILURES - next.failCount)
    }

    fun sessionValid(nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs < sessionUnlockedUntilMs

    fun needsGate(nowMs: Long = System.currentTimeMillis()): Boolean =
        ElderGuard.needsPinGate(pinEnabled, hasPin, sessionUnlockedUntilMs, nowMs)

    // ===== v0.8.0 新增本地状态（全部只存本机） =====

    /** 最近一次微信通话成功进入拨出页的时间（0 表示还没有成功记录），用于设置页状态与自检 */
    var wxLastSuccessAtMs: Long
        get() = sp.getLong("wxLastSuccessAtMs", 0L)
        set(v) {
            sp.edit { putLong("wxLastSuccessAtMs", v) }
        }

    /** 安心桌面通话助手自检：请求时间 / 结果时间 / 结果 JSON / 已展示时间 */
    var wxProbeRequestedAtMs: Long
        get() = sp.getLong("wxProbeRequestedAtMs", 0L)
        set(v) {
            sp.edit { putLong("wxProbeRequestedAtMs", v) }
        }

    var wxProbeResultAtMs: Long
        get() = sp.getLong("wxProbeResultAtMs", 0L)
        set(v) {
            sp.edit { putLong("wxProbeResultAtMs", v) }
        }

    var wxProbeResult: String
        get() = sp.getString("wxProbeResult", "").orEmpty()
        set(v) {
            sp.edit { putString("wxProbeResult", v) }
        }

    var wxProbeShownAtMs: Long
        get() = sp.getLong("wxProbeShownAtMs", 0L)
        set(v) {
            sp.edit { putLong("wxProbeShownAtMs", v) }
        }

    /** 错过提醒横幅当天「稍后再说」的日期（yyyy-MM-dd）；等于今天则当天不再显示 */
    var missedBannerDismissedDay: String
        get() = sp.getString("missedBannerDismissedDay", "").orEmpty()
        set(v) {
            sp.edit { putString("missedBannerDismissedDay", v) }
        }

    /** 通用提醒的「知道了」记录（键 "yyyy-MM-dd|提醒id"），只留最近 60 天 */
    fun isReminderAcked(key: String): Boolean =
        sp.getStringSet("reminderAcks", emptySet())?.contains(key) == true

    /** 当前全部通用提醒确认记录（用于首页「错过提醒」统计） */
    fun reminderAckKeys(): Set<String> =
        sp.getStringSet("reminderAcks", emptySet())?.toSet() ?: emptySet()

    fun ackReminder(key: String, todayKey: String) {
        val old = sp.getStringSet("reminderAcks", emptySet())?.toSet() ?: emptySet()
        val cutoff =
            try {
                java.time.LocalDate.parse(todayKey).minusDays(60).toString()
            } catch (_: Throwable) {
                todayKey
            }
        val kept = old.filter { it.length > 10 && it.substring(0, 10) >= cutoff }
        sp.edit { putStringSet("reminderAcks", (kept + key).toSet()) }
    }

    companion object {
        const val KEY_WX_DIAL_FAILURE_AT = "wxDialFailureAtMs"
        const val KEY_WX_DIAL_FAILURE_DISMISSED = "wxDialFailureDismissedAtMs"

        @Volatile private var sessionUnlockedUntilMs: Long = 0L
    }
}
