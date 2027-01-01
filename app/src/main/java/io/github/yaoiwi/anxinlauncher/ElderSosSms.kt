package io.github.yaoiwi.anxinlauncher

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * 紧急求助自动短信（v0.5.0 起，默认关闭，需子女显式开启并授予 SEND_SMS / 定位权限）：
 *  - 老人长按 2 秒进紧急求助页时，自动给「管理家人」里最多 3 位有手机号的家人发同一条求助短信；
 *    v0.15.3 起支持子女在「紧急短信接收人」里勾选指定最多 3 位，未指定时沿用「排序最前 3 位」默认规则；
 *  - v0.15.50：紧急求助与报平安一致，也先主动取一次「现在的定位」（最多 8 秒），
 *    v1.4.5 起定位精度优先：窗口期内同时收 GPS 与网络定位、挑精度最高的一次 fix（精度 ≤50 米提前收尾），
 *    拿不到再回落系统「最后已知位置」（不持续定位、不上传），
 *    仍没有时回落到紧急信息卡里的家庭住址；
 *  - v0.15.3：发送时带 sentIntent 结果回执，求助页能区分「已提交发送 / 发送失败（无信号、飞行模式等）」，
 *    不再把「调用了发送接口」当成一定发出去了；短信正文与状态文案均为纯函数，JVM 单测可覆盖。
 */
object ElderSosSms {
    const val MAX_RECIPIENTS = 3
    const val ACTION_SOS_SMS_SENT = "io.github.yaoiwi.anxinlauncher.action.SOS_SMS_SENT"
    const val EXTRA_BATCH_ID = "batchId"
    const val EXTRA_NUMBER_INDEX = "numberIndex"
    /** 部分 ROM 不回调 sentIntent 时的兜底收尾时间，避免状态永远停在「正在发送」 */
    private const val RESULT_TIMEOUT_MS = 30_000L

    /** 两次自动求助短信的最小间隔：防长按抖动/误连按在几秒内重复给多位家人群发 */
    const val RESEND_COOLDOWN_MS = 30_000L

    /** 系统最后已知位置超过此时长视为偏旧，短信里附位置更新时间提醒家属 */
    const val LOCATION_STALE_MS = 30 * 60_000L

    /** 主动取一次当前位置的等待上限；超时回落到系统最后已知位置（仍附更新时间提示） */
    const val LOCATION_REQUEST_TIMEOUT_MS = 10_000L

    /** 紧急求助主动定位的等待上限：比报平安更短，避免耽误紧急拨号；v1.4.5 起放宽到 8 秒给 GPS 一次机会 */
    const val SOS_LOCATION_TIMEOUT_MS = 8_000L

    /** 精度好于等于该值（米）即提前采用，不再等更准的 fix（网络定位在市区常可到这个量级） */
    const val GOOD_ACCURACY_M = 50f

    /**
     * 纯函数：候选 fix 是否比当前已记录的更优（精度优先，精度相同取更新的）。
     * accuracy 为系统上报的定位半径（米，越小越准）；<= 0 视为未知，排在任何有精度值的 fix 之后。
     */
    fun isBetterFix(newAccuracyM: Float, newTimeMs: Long, curAccuracyM: Float?, curTimeMs: Long): Boolean {
        if (curAccuracyM == null) return true
        val newAcc = if (newAccuracyM > 0f) newAccuracyM else Float.MAX_VALUE
        val curAcc = if (curAccuracyM > 0f) curAccuracyM else Float.MAX_VALUE
        if (newAcc != curAcc) return newAcc < curAcc
        return newTimeMs >= curTimeMs
    }

    data class SosSmsStatus(val text: String, val isError: Boolean)

    private class Batch(
        val id: Long,
        val expectedRecipients: Int,
        val partsPerRecipient: Int,
    ) {
        val partsDone = IntArray(expectedRecipients)
        val partsOk = IntArray(expectedRecipients)
        var recipientsFinished = 0
        var okRecipients = 0
        var failedRecipients = 0
        var finished = false
        var submittedSync = 0
        var lastStatus: SosSmsStatus? = null
    }

    private val batchSeq = AtomicLong(1L)
    private val reqCodeSeq = java.util.concurrent.atomic.AtomicInteger(10)
    private val locatingInProgress = AtomicBoolean(false)
    private val mainHandler: Handler by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { Handler(Looper.getMainLooper()) }
    private val lock = Any()
    private var currentBatch: Batch? = null

    /** 求助页状态刷新回调（始终在主线程触发）；离开首页时由调用方置空 */
    @Volatile
    var onStatusUpdate: ((SosSmsStatus) -> Unit)? = null

    /** v1.4.14：微信优先成功时的状态，供 30 秒冷却期内再次进入求助页展示 */
    @Volatile
    private var lastWeChatStatus: SosSmsStatus? = null

    /** 微信通道是否就绪（v1.4.14）：开关打开且 PushPlus token 有效 */
    private fun weChatReadyForSos(app: Context): Boolean = try {
        val p = ElderPrefs(app)
        p.wxNotifyEnabled && ElderPushPlus.weChatReady(p)
    } catch (_: Throwable) {
        false
    }

    /** 紧急求助双通道计划（v1.4.14）：按 sosWeChatFirst 排序，任一成功即停 */
    private fun sosChannelPlan(
        app: Context,
        prefs: ElderPrefs,
        autoSmsEnabled: Boolean,
        permissionGranted: Boolean,
        targets: List<String>,
    ): List<ElderPushPlus.Channel> = ElderPushPlus.channelPlan(
        weChatFirst = try { prefs.sosWeChatFirst } catch (_: Throwable) { false },
        weChatReady = weChatReadyForSos(app),
        smsReady = autoSmsEnabled && permissionGranted && targets.isNotEmpty(),
    )

    fun hasSmsPermission(context: Context): Boolean = try {
        context.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun formatLocation(lat: Double, lon: Double): String =
        "当前位置：https://uri.amap.com/marker?position=$lon,$lat"

    /** 位置过旧时如实附上位置时间，避免家属把几小时前的坐标当成老人此刻所在位置 */
    fun formatLocationWithFreshness(lat: Double, lon: Double, fixTimeMs: Long, nowMs: Long): String {
        val base = formatLocation(lat, lon)
        val age = nowMs - fixTimeMs
        if (fixTimeMs <= 0L || age !in (LOCATION_STALE_MS + 1L)..Long.MAX_VALUE) return base
        val hm = java.text.SimpleDateFormat("HH:mm", java.util.Locale.CHINESE)
            .format(java.util.Date(fixTimeMs))
        return base + "（该位置更新于 $hm，可能不是最新位置）"
    }

    fun isWithinResendCooldown(lastSentAtMs: Long, nowMs: Long): Boolean =
        lastSentAtMs > 0L && nowMs >= lastSentAtMs && nowMs - lastSentAtMs < RESEND_COOLDOWN_MS

    fun resendCooldownStatus(): SosSmsStatus = SosSmsStatus(
        "30 秒内已发过求助短信，本次不重复群发以免打扰家人；需要紧急帮助请直接点下方电话拨打",
        isError = false,
    )

    /**
     * v0.15.6：冷却期内再次进入求助页时，优先展示本批次真实进度/回执结果（含失败红字告警），
     * 不再用「30 秒内已发过」把「未发出」的紧急警告盖掉；进程重启无内存批次时才显示冷却提示。
     */
    fun cooldownStatus(lastBatchStatus: SosSmsStatus?): SosSmsStatus =
        lastWeChatStatus ?: lastBatchStatus ?: resendCooldownStatus()

    /** 主动定位 → 最后已知位置 → 家庭住址，逐级回落（纯函数，便于单测） */
    fun resolveSosPlace(current: String?, lastKnown: String?, addressFallback: String?): String? =
        current?.trim()?.takeIf { it.isNotEmpty() }
            ?: lastKnown?.trim()?.takeIf { it.isNotEmpty() }
            ?: addressFallback?.trim()?.takeIf { it.isNotEmpty() }

    fun composeBody(place: String?, medicalSummary: String? = null): String {
        val base = "紧急求助！我在使用「安心桌面」，请尽快给我打电话或来找我。"
        val tail = place?.trim()?.takeIf { it.isNotEmpty() }?.let { "\n$it" }.orEmpty()
        val med = medicalSummary?.trim()?.takeIf { it.isNotEmpty() }?.let { "\n$it" }.orEmpty()
        return base + tail + med
    }

    /** 短信摘要里每个急救字段的截断上限：求助短信贵在发得出，信息贵在精 */
    private const val MED_FIELD_MAX = 16

    /**
     * v1.4.6：从紧急信息卡提取「急救信息」摘要行（纯函数）。
     * 只取已填写的血型 / 过敏 / 病史三项（每一项截断到 [MED_FIELD_MAX] 字），
     * 全空返回 null 不附——不往求助短信里塞「血型：」这类空字段凑数。
     */
    fun medicalSummaryText(card: ElderInfoCard?): String? {
        if (card == null) return null
        val parts = ArrayList<String>(3)
        card.bloodType.trim().takeIf { it.isNotEmpty() }?.let { parts.add("血型 ${it.take(MED_FIELD_MAX)}") }
        card.allergies.trim().takeIf { it.isNotEmpty() }?.let { parts.add("过敏 ${it.take(MED_FIELD_MAX)}") }
        card.diseases.trim().takeIf { it.isNotEmpty() }?.let { parts.add("病史 ${it.take(MED_FIELD_MAX)}") }
        if (parts.isEmpty()) return null
        return "急救信息：" + parts.joinToString("；")
    }

    private fun hasUsablePhone(c: FamilyContact): Boolean =
        ElderFamily.isValidPhone(c.phone)

    /** 清洗子女勾选的接收人 id：只保留当前存在的联系人 id，去重，最多 3 位（纯函数） */
    fun sanitizeRecipientIds(ids: List<String>, contacts: List<FamilyContact>): List<String> {
        val validIds = contacts.map { it.id }.toSet()
        val out = ArrayList<String>(MAX_RECIPIENTS)
        for (raw in ids) {
            val id = raw.trim()
            if (id.isEmpty() || id !in validIds || id in out) continue
            out.add(id)
            if (out.size >= MAX_RECIPIENTS) break
        }
        return out
    }

    fun parseRecipientIds(raw: String): List<String> =
        raw.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }

    fun formatRecipientIds(ids: List<String>): String =
        ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_RECIPIENTS).joinToString(",")

    /** 默认接收人：家人排序最靠前、且手机号合法的最多 3 位（纯函数） */
    fun defaultRecipientContacts(contacts: List<FamilyContact>): List<FamilyContact> =
        contacts.filter { hasUsablePhone(it) }.take(MAX_RECIPIENTS)

    /**
     * 实际生效的接收人（纯函数）：
     *  - 若勾选的 id 能解析出至少 1 位有合法手机号的联系人，按勾选顺序发这几人；
     *  - 若未勾选或勾选的人都被删除/号码失效，安全起见回落到默认前 3 位，绝不让求助短信无人可发。
     */
    fun recipientContacts(contacts: List<FamilyContact>, selectedIdsRaw: String = ""): List<FamilyContact> {
        val ids = sanitizeRecipientIds(parseRecipientIds(selectedIdsRaw), contacts)
        if (ids.isNotEmpty()) {
            val picked = ids.mapNotNull { id -> contacts.firstOrNull { it.id == id } }.filter { hasUsablePhone(it) }
            if (picked.isNotEmpty()) return picked
        }
        return defaultRecipientContacts(contacts)
    }

    fun recipients(contacts: List<FamilyContact>, selectedIdsRaw: String = ""): List<String> =
        recipientContacts(contacts, selectedIdsRaw)
            .map { ElderFamily.normalizePhone(it.phone) }
            .distinct()
            .take(MAX_RECIPIENTS)

    fun recipientSummary(contacts: List<FamilyContact>, selectedIdsRaw: String): String {
        if (contacts.isEmpty()) return "还没添加家人：先添加家人后才能自动发求助短信"
        val ids = sanitizeRecipientIds(parseRecipientIds(selectedIdsRaw), contacts)
        val target = recipientContacts(contacts, selectedIdsRaw)
        if (target.isEmpty()) return "家人都没有有效手机号，无法发送求助短信"
        val names = target.joinToString("、") { it.name }
        return if (ids.isEmpty()) "默认发排序前 ${target.size} 位：$names（点这里指定接收人）"
        else "已指定 ${target.size} 位：$names（点这里修改）"
    }

    // —— 求助页状态文案（纯函数） ——

    fun initialStatus(autoSmsEnabled: Boolean, permissionGranted: Boolean, targetCount: Int): SosSmsStatus = when {
        !autoSmsEnabled -> SosSmsStatus("自动求助短信未开启：紧急时请直接拨打 120/110 或下方家人电话", false)
        !permissionGranted -> SosSmsStatus("「发送短信」权限未允许，求助短信发不出！请直接点下方家人电话拨打", true)
        targetCount <= 0 -> SosSmsStatus("没有可接收求助短信的家人手机号！请直接拨打 120/110 或紧急电话", true)
        else -> SosSmsStatus("正在给 $targetCount 位家人发送求助短信…紧急时请同时拨打 120/110", false)
    }

    /** v0.15.50：等待一次当前定位时的求助页状态，明确告诉家属短信正在路上 */
    fun locatingStatus(targetCount: Int): SosSmsStatus = SosSmsStatus(
        "正在获取当前位置并给 $targetCount 位家人发送求助短信…紧急时请同时拨打 120/110",
        isError = false,
    )

    fun afterResultsStatus(expected: Int, ok: Int, failed: Int, timedOut: Boolean = false): SosSmsStatus = when {
        expected <= 0 -> SosSmsStatus("没有可接收求助短信的家人手机号！请直接拨打紧急电话", true)
        ok <= 0 -> SosSmsStatus("求助短信未能发出（可能无信号、飞行模式或欠费），请直接点下方家人电话拨打！", true)
        failed > 0 || timedOut ->
            SosSmsStatus("部分求助短信未确认发出（已提交 $ok/$expected 位），请直接拨打电话确认！", true)
        else -> SosSmsStatus("已尝试给 $expected 位家人提交求助短信，请再直接拨打电话确认是否收到", false)
    }

    /** 取最后一次已知位置（不主动发起定位请求，不后台跟踪） */
    fun lastKnownLocationText(context: Context): String? {
        val granted = context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val network = try { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) } catch (_: Throwable) { null }
            val gps = try { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) } catch (_: Throwable) { null }
            val best: Location? = listOfNotNull(network, gps).maxByOrNull { it.time }
            if (best != null && best.latitude in -90.0..90.0 && best.longitude in -180.0..180.0) {
                formatLocationWithFreshness(best.latitude, best.longitude, best.time, System.currentTimeMillis())
            } else null
        } catch (_: Throwable) { null }
    }

    /**
     * 主动取一次「现在的定位」（v0.15.48，供短信报平安使用；v1.4.5 起改为精度优先）：
     *  - 只在这一小段时间内收位置，不持续定位、不后台跟踪、不上传；
     *  - 网络定位与 GPS 同时监听；旧的「第一个 fix 就用」会几乎总被先到的网络定位（几百米到几公里误差）占住，
     *    GPS 再准也轮不上——现在改为**在窗口期内挑精度最高的一次 fix**；
     *  - 拿到精度 ≤ [GOOD_ACCURACY_M] 的 fix 提前收尾，不白等；
     *  - 超时或全部失败时回落系统最后已知位置（带更新时间提示），再拿不到则回调 null；
     *  - 回调最多执行一次，且始终在主线程。
     */
    @Suppress("DEPRECATION")
    fun requestCurrentLocation(
        context: Context,
        timeoutMs: Long = LOCATION_REQUEST_TIMEOUT_MS,
        onResult: (String?) -> Unit,
    ) {
        val app = context.applicationContext
        val granted = app.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED ||
            app.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val lm = try { app.getSystemService(Context.LOCATION_SERVICE) as? LocationManager } catch (_: Throwable) { null }
        if (!granted || lm == null) {
            onResult(null)
            return
        }
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { try { lm.isProviderEnabled(it) } catch (_: Throwable) { false } }
        if (providers.isEmpty()) {
            onResult(lastKnownLocationText(app))
            return
        }
        val handler = Handler(Looper.getMainLooper())
        val done = AtomicBoolean(false)
        val listeners = ArrayList<android.location.LocationListener>()
        var best: Location? = null
        lateinit var timeoutTask: Runnable
        val finish: (Location?) -> Unit = { fix ->
            if (done.compareAndSet(false, true)) {
                handler.removeCallbacks(timeoutTask)
                listeners.forEach { l -> try { lm.removeUpdates(l) } catch (_: Throwable) {} }
                val chosen = fix ?: best
                val valid = chosen?.takeIf { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
                val text = if (valid != null) {
                    formatLocationWithFreshness(valid.latitude, valid.longitude, valid.time, System.currentTimeMillis())
                } else {
                    lastKnownLocationText(app)
                }
                onResult(text)
            }
        }
        timeoutTask = Runnable { finish(null) }
        var registered = 0
        for (provider in providers) {
            val listener = object : android.location.LocationListener {
                override fun onLocationChanged(location: Location) {
                    val cur = best
                    if (cur == null ||
                        isBetterFix(location.accuracy, location.time, cur.accuracy, cur.time)
                    ) {
                        best = location
                    }
                    // 足够准了提前收尾；否则继续等窗口期内更准的 fix（如 GPS 冷启动后续 fix）
                    val picked = best ?: location
                    if (picked.accuracy in 0.1f..GOOD_ACCURACY_M) {
                        finish(picked)
                    }
                }

                @Suppress("DEPRECATION")
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}

                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            listeners.add(listener)
            try {
                // 持续收一小段窗口内的多次 fix（GPS 首个 fix 往往偏差大，后续会收敛），收尾时统一注销
                lm.requestLocationUpdates(provider, 1_000L, 0f, listener, Looper.getMainLooper())
                registered++
            } catch (_: Throwable) { /* 单个 provider 不可用不影响其他 provider */ }
        }
        if (registered == 0) {
            finish(null)
        } else {
            handler.postDelayed(timeoutTask, timeoutMs.coerceAtLeast(1_000L))
        }
    }

    /** 系统 sentIntent 回执到达（同一收件人可能有多条分片，须等该收件人所有分片都回调后再计一次成败） */
    fun onSentResult(batchId: Long, numberIndex: Int, resultCode: Int) {
        onPartResult(batchId, numberIndex, resultCode, isSyncFailure = false)
    }

    private fun onPartResult(batchId: Long, numberIndex: Int, resultCode: Int, isSyncFailure: Boolean) {
        val snapshot: SosSmsStatus? = synchronized(lock) {
            val b = currentBatch ?: return@synchronized null
            if (b.finished || b.id != batchId || numberIndex !in 0 until b.expectedRecipients) return@synchronized null
            if (b.partsDone[numberIndex] >= b.partsPerRecipient) return@synchronized null
            if (isSyncFailure) {
                b.partsDone[numberIndex] = b.partsPerRecipient
            } else {
                b.partsDone[numberIndex]++
                // SmsManager.RESULT_OK = 已交给系统基带；其余错误码（无信号/飞行模式/欠费等）视为未发出
                if (resultCode == android.app.Activity.RESULT_OK) b.partsOk[numberIndex]++
            }
            if (b.partsDone[numberIndex] >= b.partsPerRecipient) {
                b.recipientsFinished++
                if (!isSyncFailure && b.partsOk[numberIndex] == b.partsPerRecipient) b.okRecipients++
                else b.failedRecipients++
            }
            if (b.recipientsFinished >= b.expectedRecipients) {
                b.finished = true
                val final = afterResultsStatus(b.expectedRecipients, b.okRecipients, b.failedRecipients)
                b.lastStatus = final
                final
            } else null
        }
        if (snapshot != null) notifyStatus(snapshot)
    }

    private fun notifyStatus(status: SosSmsStatus) {
        mainHandler.post { try { onStatusUpdate?.invoke(status) } catch (_: Throwable) {} }
    }

    /**
     * 发送求助短信并返回给求助页立即展示的状态；后续基带发送结果通过 [onStatusUpdate] 异步更新。
     * 返回值类型从 Int 改为 SosSmsStatus（唯一调用方首页已同步更新）。
     */
    fun send(
        context: Context,
        contacts: List<FamilyContact>,
        addressFallback: String?,
        selectedIdsRaw: String = "",
        autoSmsEnabled: Boolean = true,
        locationOverride: String? = null,
        medicalSummary: String? = null,
    ): SosSmsStatus {
        val app = context.applicationContext
        val prefs = ElderPrefs(app)
        val nowMs = System.currentTimeMillis()
        val permissionGranted = hasSmsPermission(app)
        val targets = if (permissionGranted && autoSmsEnabled) recipients(contacts, selectedIdsRaw) else emptyList()
        val plan = sosChannelPlan(app, prefs, autoSmsEnabled, permissionGranted, targets)
        val initial = initialStatus(autoSmsEnabled, permissionGranted, targets.size)
        if (!autoSmsEnabled || plan.isEmpty()) {
            synchronized(lock) { currentBatch = null }
            return initial
        }
        // 冷却期内不取消正在发送的批次跟踪，也不重复群发；继续保留原批次回执更新与真实结果展示
        if (isWithinResendCooldown(prefs.lastSosSmsSentAtMs, nowMs)) {
            return cooldownStatus(synchronized(lock) { currentBatch?.lastStatus })
        }

        val body = composeBody(resolveSosPlace(locationOverride, lastKnownLocationText(app), addressFallback), medicalSummary)

        // v1.4.14：微信优先——先推微信，受理成功即停（不再发短信）；失败才回落短信
        if (plan.first() == ElderPushPlus.Channel.WECHAT) {
            val waiting = SosSmsStatus("正在通过微信发送紧急求助…", false)
            lastWeChatStatus = waiting
            notifyStatus(waiting)
            try {
                ElderPushPlus.sendAsync(app, body, "紧急求助") { wxOk ->
                    if (wxOk) {
                        try { prefs.lastSosSmsSentAtMs = System.currentTimeMillis() } catch (_: Throwable) {}
                        val done = SosSmsStatus(
                            "紧急求助已推送到家人微信，不再重复发短信；紧急时请直接拨打电话确认",
                            false,
                        )
                        lastWeChatStatus = done
                        notifyStatus(done)
                    } else {
                        lastWeChatStatus = null
                        if (ElderPushPlus.Channel.SMS in plan) {
                            try {
                                sendSmsBatch(app, prefs, autoSmsEnabled, targets, body, fallbackWeChat = false)
                            } catch (_: Throwable) {}
                        } else {
                            notifyStatus(afterResultsStatus(targets.size, 0, targets.size))
                        }
                    }
                }
            } catch (_: Throwable) {
                lastWeChatStatus = null
                if (ElderPushPlus.Channel.SMS in plan) {
                    sendSmsBatch(app, prefs, autoSmsEnabled, targets, body, fallbackWeChat = false)
                }
            }
            return waiting
        }

        // 短信优先（默认）：先发短信，只要至少一位提交成功即停；全部失败才尽力推微信
        return sendSmsBatch(
            app, prefs, autoSmsEnabled, targets, body,
            fallbackWeChat = ElderPushPlus.Channel.WECHAT in plan,
        )
    }

    /** 原有短信批次发送（带 sentIntent 回执跟踪）；v1.4.14 抽出以便微信优先失败时复用 */
    private fun sendSmsBatch(
        app: Context,
        prefs: ElderPrefs,
        autoSmsEnabled: Boolean,
        targets: List<String>,
        body: String,
        fallbackWeChat: Boolean,
    ): SosSmsStatus {
        val nowMs = System.currentTimeMillis()
        val permissionGranted = hasSmsPermission(app)
        val initial = initialStatus(autoSmsEnabled, permissionGranted, targets.size)
        if (!autoSmsEnabled || !permissionGranted || targets.isEmpty()) {
            synchronized(lock) { currentBatch = null }
            return initial
        }
        if (isWithinResendCooldown(prefs.lastSosSmsSentAtMs, nowMs)) {
            return cooldownStatus(synchronized(lock) { currentBatch?.lastStatus })
        }
        val batchId = batchSeq.getAndIncrement()
        val sms = try {
            app.getSystemService(SmsManager::class.java) ?: @Suppress("DEPRECATION") SmsManager.getDefault()
        } catch (_: Throwable) { null }
        if (sms == null) {
            return afterResultsStatus(targets.size, 0, targets.size)
        }
        val parts = try { sms.divideMessage(body) } catch (_: Throwable) { null }
        if (parts.isNullOrEmpty()) {
            return afterResultsStatus(targets.size, 0, targets.size)
        }
        val batch = Batch(batchId, targets.size, parts.size)
        synchronized(lock) { currentBatch = batch }

        targets.forEachIndexed { index, number ->
            try {
                val sentList = ArrayList<PendingIntent>(parts.size)
                for (p in parts.indices) {
                    sentList.add(
                        PendingIntent.getBroadcast(
                            app,
                            reqCodeSeq.getAndIncrement(),
                            Intent(app, ElderSosSmsSentReceiver::class.java)
                                .setAction(ACTION_SOS_SMS_SENT)
                                .putExtra(EXTRA_BATCH_ID, batchId)
                                .putExtra(EXTRA_NUMBER_INDEX, index),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                    )
                }
                if (parts.size == 1) sms.sendTextMessage(number, null, parts[0], sentList[0], null)
                else sms.sendMultipartTextMessage(number, null, parts, sentList, null)
                synchronized(lock) { batch.submittedSync++ }
            } catch (_: Throwable) {
                // 同步抛异常（如权限刚被收回）：直接按该收件人失败计入同一批次
                onPartResult(batchId, index, android.app.Activity.RESULT_CANCELED, isSyncFailure = true)
            }
        }

        // v0.15.6：只有至少一位家人真正提交给了系统发送服务才进入 30 秒冷却；
        // 若全部同步抛异常（一条都没交出去），不写冷却时间，允许老人立刻重试。
        if (batch.submittedSync > 0) {
            try { prefs.lastSosSmsSentAtMs = nowMs } catch (_: Throwable) {}
        } else if (fallbackWeChat) {
            // v1.4.14：短信优先但一条都没交出去 → 才切微信，成功即不再补发短信
            try { ElderPushPlus.sendBestEffort(app, body, "紧急求助") } catch (_: Throwable) {}
        }

        // 超时兜底：若 ROM 没回调部分 sentIntent，按未确认收尾，避免界面一直停在「正在发送」
        mainHandler.postDelayed({
            val timeoutStatus: SosSmsStatus? = synchronized(lock) {
                val b = currentBatch
                if (b != null && b.id == batchId && !b.finished) {
                    b.finished = true
                    val pendingRecipients = b.expectedRecipients - b.recipientsFinished
                    val st = afterResultsStatus(
                        b.expectedRecipients, b.okRecipients, b.failedRecipients + pendingRecipients,
                        timedOut = true,
                    )
                    b.lastStatus = st
                    st
                } else null
            }
            if (timeoutStatus != null) notifyStatus(timeoutStatus)
        }, RESULT_TIMEOUT_MS)

        return afterSendSubmittedStatus(batchId)
    }

    /**
     * v0.15.50：紧急求助也先主动取一次「现在的定位」，再发求助短信。
     *  - 前置校验（开关 / 短信权限 / 家人号码 / 30 秒冷却）失败时立即返回原状态，不白等定位；
     *  - 等待定位期间给求助页推送「正在获取当前位置…」，并防止连点重复发起；
     *  - 定位最多等 [timeoutMs]（默认 8 秒），期间挑精度最高的 fix；超时或失败由 [send] 自动回落最后已知位置 → 家庭住址。
     */
    fun sendWithCurrentLocation(
        context: Context,
        contacts: List<FamilyContact>,
        addressFallback: String?,
        selectedIdsRaw: String = "",
        autoSmsEnabled: Boolean = true,
        timeoutMs: Long = SOS_LOCATION_TIMEOUT_MS,
        medicalSummary: String? = null,
    ): SosSmsStatus {
        val app = context.applicationContext
        val prefs = ElderPrefs(app)
        val nowMs = System.currentTimeMillis()
        val permissionGranted = hasSmsPermission(app)
        val targets = if (permissionGranted && autoSmsEnabled) recipients(contacts, selectedIdsRaw) else emptyList()
        val plan = sosChannelPlan(app, prefs, autoSmsEnabled, permissionGranted, targets)
        val initial = initialStatus(autoSmsEnabled, permissionGranted, targets.size)
        if (!autoSmsEnabled || plan.isEmpty()) {
            synchronized(lock) { currentBatch = null }
            return initial
        }
        if (isWithinResendCooldown(prefs.lastSosSmsSentAtMs, nowMs)) {
            return cooldownStatus(synchronized(lock) { currentBatch?.lastStatus })
        }
        if (!locatingInProgress.compareAndSet(false, true)) {
            return locatingStatus(targets.size)
        }
        val status = if (plan.first() == ElderPushPlus.Channel.WECHAT) {
            SosSmsStatus("正在获取当前位置并通过微信发送紧急求助…", false)
        } else locatingStatus(targets.size)
        notifyStatus(status)
        requestCurrentLocation(app, timeoutMs) { location ->
            try {
                val sent = send(
                    app, contacts, addressFallback,
                    selectedIdsRaw = selectedIdsRaw,
                    autoSmsEnabled = autoSmsEnabled,
                    locationOverride = location,
                    medicalSummary = medicalSummary,
                )
                notifyStatus(sent)
            } catch (_: Throwable) {
                notifyStatus(
                    if (plan.first() == ElderPushPlus.Channel.WECHAT)
                        SosSmsStatus("紧急求助微信发送失败，请直接拨打紧急电话", true)
                    else afterResultsStatus(targets.size, 0, targets.size),
                )
            } finally {
                locatingInProgress.set(false)
            }
        }
        return status
    }

    private fun afterSendSubmittedStatus(batchId: Long): SosSmsStatus = synchronized(lock) {
        val b = currentBatch
        if (b != null && b.id == batchId) {
            val st = b.lastStatus
                ?: if (b.finished) afterResultsStatus(b.expectedRecipients, b.okRecipients, b.failedRecipients)
                else initialStatus(true, true, b.expectedRecipients)
            b.lastStatus = st
            st
        } else initialStatus(true, true, 0)
    }
}

/** 接收系统短信基带发送结果回执（显式 Intent，不导出，只能由本应用创建的 PendingIntent 触发） */
class ElderSosSmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent == null) return
        val batchId = intent.getLongExtra(ElderSosSms.EXTRA_BATCH_ID, -1L)
        if (batchId <= 0L) return
        val idx = intent.getIntExtra(ElderSosSms.EXTRA_NUMBER_INDEX, -1)
        try { ElderSosSms.onSentResult(batchId, idx, resultCode) } catch (_: Throwable) {}
    }
}
