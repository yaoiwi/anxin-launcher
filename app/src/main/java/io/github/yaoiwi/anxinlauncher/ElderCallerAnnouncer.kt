package io.github.yaoiwi.anxinlauncher

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * v0.9.0：家人来电语音播报；v0.11.1 增加陌生来电提醒；v1.0.0 识别通讯录联系人。
 *
 * 系统来电响起（PHONE_STATE = RINGING）时，读取来电号码并依次判断：
 *  - 命中「管理家人」：家人播报开启时播报「XX 来电话了，快接电话」；
 *  - 不在家人名单但系统通讯录里有（需已授权 READ_CONTACTS）：陌生提醒开启时播报「XX 来电话了」，
 *    不再把熟人当陌生号码警示；
 *  - 通讯录也查不到（或未授权通讯录）：陌生提醒开启时播报「陌生号码来电话了，请小心，不要随便转账」；
 *  - 无号码（对方隐藏号码或未允许读取通话记录）一律静默，不打扰也不泄露。纯本地，不联网。
 */
object ElderCallerAnnouncer {
    const val STRANGER_TEXT = "陌生号码来电话了，请小心，不要随便转账"
    /** 号码规整：只保留数字，去掉 +86 / 0086 前缀；不足 4 位视为无效 */
    fun normalize(number: String?): String {
        val digits = number?.filter { it.isDigit() }.orEmpty()
        if (digits.length < 4) return ""
        return when {
            digits.startsWith("0086") && digits.length > 7 -> digits.drop(4)
            digits.startsWith("86") && digits.length > 7 -> digits.drop(2)
            else -> digits
        }
    }

    /**
     * 两个号码是否算同号：短号（<7 位）必须完全一致；
     * 长号（手机 11 位 / 带区号座机）比较末 8 位，兼容 +86、区号写法差异。
     */
    fun matches(a: String?, b: String?): Boolean {
        val x = normalize(a)
        val y = normalize(b)
        if (x.isEmpty() || y.isEmpty()) return false
        if (x.length < 7 || y.length < 7) return x == y
        return x.takeLast(8) == y.takeLast(8)
    }

    /** 到来电号码匹配家人，命中返回该家人（纯函数，便于单测） */
    fun matchFamily(number: String?, contacts: List<FamilyContact>): FamilyContact? =
        contacts.firstOrNull { it.phone.isNotBlank() && matches(it.phone, number) }

    /** 播报文本；空名返回空串（不播） */
    fun contactAnnouncement(name: String?): String {
        val trimmed = name?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return "${trimmed.take(12)}来电话了，快接电话"
    }

    /** 家人播报文本；非家人或空名返回空串（不播） */
    fun announcement(contact: FamilyContact?): String = contactAnnouncement(contact?.name)

    /** 是否应按陌生号码提醒：开关开启、号码有效、且不在家人名单 */
    fun shouldWarnStranger(number: String?, contacts: List<FamilyContact>, warnStranger: Boolean): Boolean =
        warnStranger && normalize(number).isNotEmpty() && matchFamily(number, contacts) == null

    /** 陌生来电播报文本；号码无效（隐藏号码）返回空串，不播 */
    fun strangerAnnouncement(number: String?): String =
        if (normalize(number).isEmpty()) "" else STRANGER_TEXT

    /** 来电播报日志行：姓名脱敏、只留号码尾号（纯函数，便于单测） */
    fun logLine(hitName: String?, tail: String, contactName: String? = null): String = when {
        !hitName.isNullOrBlank() -> "家人来电播报：${ElderLog.maskName(hitName)}（号码尾号 $tail）"
        !contactName.isNullOrBlank() -> "通讯录联系人来电播报：${ElderLog.maskName(contactName)}（号码尾号 $tail）"
        else -> "陌生来电播报（号码尾号 $tail）"
    }

    /**
     * 决定这次来电要播报什么：
     *  - 命中家人：按家人播报（受 [announceFamily] 控制），即使通讯录也能查到也以家人名单为准；
     *  - 非家人但通讯录命中（[contactName] 非空）：按「XX 来电话了」播报（受 [warnStranger] 控制）；
     *  - 其余有效号码：按陌生号码提醒（受 [warnStranger] 控制）；
     *  - 都没有或号码无效返回空串。
     */
    fun announcementFor(
        number: String?,
        contacts: List<FamilyContact>,
        announceFamily: Boolean,
        warnStranger: Boolean,
        contactName: String? = null,
    ): String {
        val hit = matchFamily(number, contacts)
        if (hit != null) return if (announceFamily) announcement(hit) else ""
        if (!warnStranger || normalize(number).isEmpty()) return ""
        return contactAnnouncement(contactName).ifEmpty { STRANGER_TEXT }
    }

    /**
     * 按来电号码查系统通讯录里的联系人姓名。仅在已授权 READ_CONTACTS 时查询，
     * 实时读取、不落库、不进备份；未授权、查不到或出错返回 null（调用方回落陌生提醒）。
     */
    fun lookupContactName(context: Context, number: String?): String? {
        val normalized = normalize(number)
        if (normalized.isEmpty()) return null
        val granted = try {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            return null
        }
        if (!granted) return null
        // 先按原始写法查，查不到再用规整后的号码（去掉 +86 等前缀）兜底
        val candidates = listOfNotNull(number?.trim()?.takeIf { it.isNotEmpty() }, normalized).distinct()
        for (candidate in candidates) {
            try {
                val uri = Uri.withAppendedPath(
                    ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    Uri.encode(candidate),
                )
                val cursor = context.contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                    null,
                    null,
                    null,
                ) ?: continue
                try {
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)?.trim()
                        if (!name.isNullOrEmpty()) return name
                    }
                } finally {
                    cursor.close()
                }
            } catch (_: Throwable) { /* 尝试下一个写法 */ }
        }
        return null
    }
}

/** 来电状态广播：响铃时播报家人或通讯录联系人姓名（清单里只接收系统 PHONE_STATE） */
class ElderCallerAnnounceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        // v0.12.0：从安心桌面拨出的系统电话挂断后自动回桌面（其他状态正常处理播报）
        if (state == TelephonyManager.EXTRA_STATE_OFFHOOK) {
            lastCallState = state
            val app = context.applicationContext
            // 拨号后 10 分钟内接通，才算「从桌面拨出的电话」；无论是否算都清掉拨号标记，避免过期误判
            lastCallFromLauncher = ElderCallReturn.isLauncherCall(
                ElderCallReturn.dialAtMs(app), System.currentTimeMillis(), ElderCallReturn.enabled(app)
            )
            // v0.15.2：持久化本次接通记录，通话中途进程被杀后挂断广播仍能恢复「从桌面拨出」状态
            if (lastCallFromLauncher) ElderCallReturn.markCallConnectedFromHome(app)
            else ElderCallReturn.clearCallConnected(app)
            ElderCallReturn.clear(app)
            return
        }
        if (state == TelephonyManager.EXTRA_STATE_IDLE) {
            lastCallState = state
            lastNumber = ""
            val app = context.applicationContext
            val nowMs = System.currentTimeMillis()
            // v0.15.2：进程被杀后内存 lastCallFromLauncher 丢失，用持久化 OFFHOOK 记录兜底；
            // 同时无论本次是否拉回，都清掉拨号/接通标记（修复未接通就取消拨号时 dialAtMs 残留 10 分钟的漏洞）
            val persistedMatch = ElderCallReturn.shouldReturnForPersistedCall(
                try { ElderPrefs(app).callFromHomeOffhookAtMs } catch (_: Throwable) { 0L },
                nowMs,
                true,
            )
            val shouldHandle = try { ElderCallReturn.enabled(app) && (lastCallFromLauncher || persistedMatch) } catch (_: Throwable) { false }
            lastCallFromLauncher = false
            ElderCallReturn.clear(app)
            ElderCallReturn.clearCallConnected(app)
            if (shouldHandle) {
                try {
                    val pending = goAsync()
                    val idleAtMs = nowMs
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        try {
                            if (!ElderCallReturn.enabled(app)) {
                                pending.finish()
                                return@postDelayed
                            }
                            // v0.15.6：延迟这 1 秒内若有新来电响铃/新拨号，不拽回来电界面
                            val ep = ElderPrefs(app)
                            if (!ElderCallReturn.shouldRunDelayedCallReturn(
                                    lastCallState,
                                    ep.callFromHomeAtMs,
                                    idleAtMs,
                                    ep.callFromHomeOffhookAtMs,
                                )
                            ) {
                                try { pending.finish() } catch (_: Throwable) {}
                                return@postDelayed
                            }
                            // v0.15.1：挂断后 1 秒从服务实时窗口读取前台包名（服务未连时回退 3 秒内新鲜缓存）
                            val fg = WeChatCallAccessibilityService.instance?.recentForegroundPackage()
                            if (ElderCallReturn.shouldPullHomeForCallEnd(fg, app.packageName)) {
                                val ok = ElderCallReturn.returnHome(app)
                                ElderLog.log(app, "CALL", (if (ok) "通话结束，已自动回到安心桌面" else "通话结束，自动回桌面被系统拦截") + "（前台=$fg）")
                            } else {
                                ElderLog.log(app, "CALL", "通话结束，但用户已主动切到其他应用（$fg），不强行拉回")
                            }
                        } catch (_: Throwable) {}
                        try { pending.finish() } catch (_: Throwable) {}
                    }, 1_000L)
                } catch (_: Throwable) {}
            }
            return
        }
        if (state != TelephonyManager.EXTRA_STATE_RINGING) return
        // v1.1.2：来电话响起时取消尚未触发的「打视频」自动点，避免把来电接通界面误点成视频通话
        try { VideoCallAuto.cancel() } catch (_: Throwable) {}
        val app = context.applicationContext
        // v0.15.4：呼叫等待（本机通话中又有来电响铃）不清除已接通标记，否则挂断后不再自动回桌面
        val persistedOffhook = try { ElderPrefs(app).callFromHomeOffhookAtMs } catch (_: Throwable) { 0L }
        if (ElderCallReturn.shouldClearTrackingOnRinging(lastCallState, persistedOffhook)) {
            lastCallFromLauncher = false // 全新来电，之前的未接通拨号标记作废
            ElderCallReturn.clear(app)
            ElderCallReturn.clearCallConnected(app)
        }
        lastCallState = state
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { return }
        // v0.11.1：家人播报和陌生提醒任一开启都需要读取来电号码
        if (!prefs.announceCaller && !prefs.warnStranger) return
        val number = try {
            @Suppress("DEPRECATION")
            intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        } catch (_: Throwable) { null }
        if (number.isNullOrBlank()) return
        val now = System.currentTimeMillis()
        // 同一次来电系统可能重复发 RINGING，1 分钟内同号只播一次
        if (number == lastNumber && now - lastAt < 60_000L) return
        val contacts = try { ElderFamilyStore(app).load() } catch (_: Throwable) { emptyList() }
        val hit = ElderCallerAnnouncer.matchFamily(number, contacts)
        val announceFamily = prefs.announceCaller
        val warnStranger = prefs.warnStranger
        // 家人命中但关闭家人播报，或非家人关闭陌生提醒 / 号码无效：直接不播
        if (hit != null && !announceFamily) return
        if (hit == null && (!warnStranger || ElderCallerAnnouncer.normalize(number).isEmpty())) return
        lastNumber = number
        lastAt = now
        val tail = number.filter { it.isDigit() }.takeLast(4)
        try {
            val pending = goAsync()
            // 来电时屏幕刚亮、系统可能正处于省电策略：短暂持有唤醒锁，避免 TTS 刚读一半被打断
            val wakeLock = try {
                (app.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager)
                    ?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "anxin:callerAnnounce")
                    ?.apply { acquire(16_000L) }
            } catch (_: Throwable) { null }
            val done = {
                try { wakeLock?.release() } catch (_: Throwable) {}
                try { pending.finish() } catch (_: Throwable) {}
            }
            // 通讯录查询放后台线程，不阻塞广播主线程；未授权或查不到时回落陌生提醒
            Thread {
                try {
                    val contactName = if (hit == null) ElderCallerAnnouncer.lookupContactName(app, number) else null
                    val text = ElderCallerAnnouncer.announcementFor(
                        number = number,
                        contacts = contacts,
                        announceFamily = announceFamily,
                        warnStranger = warnStranger,
                        contactName = contactName,
                    )
                    if (text.isEmpty()) return@Thread
                    ElderLog.log(app, "CALL", ElderCallerAnnouncer.logLine(hit?.name, tail, contactName))
                    android.os.Handler(android.os.Looper.getMainLooper()).post { ElderSpeech.speak(app, text) {} }
                } catch (_: Throwable) {}
            }.start()
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ done() }, 15_000L)
        } catch (_: Throwable) {
            val fallback = ElderCallerAnnouncer.announcementFor(number, contacts, announceFamily, warnStranger)
            ElderLog.log(app, "CALL", ElderCallerAnnouncer.logLine(hit?.name, tail))
            ElderSpeech.speak(app, fallback)
        }
    }

    private companion object {
        @Volatile private var lastNumber: String = ""
        @Volatile private var lastAt: Long = 0L
        @Volatile private var lastCallState: String = ""
        @Volatile private var lastCallFromLauncher: Boolean = false
    }
}
