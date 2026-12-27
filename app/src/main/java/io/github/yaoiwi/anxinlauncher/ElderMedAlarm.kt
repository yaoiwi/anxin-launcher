package io.github.yaoiwi.anxinlauncher

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 吃药提醒闹钟（v0.4.1，v0.9.0 加未确认重复响铃）：
 *  - 用 AlarmManager.setAlarmClock 精确触发（免 SCHEDULE_EXACT_ALARM 特殊权限，系统把它当
 *    用户闹钟对待，锁定/省电下也尽量准时）；
 *  - 到点发「全屏提醒」通知（USE_FULL_SCREEN_INTENT）：锁屏亮屏直接进入
 *    [ElderMedReminderActivity] 全屏大字页面；
 *  - 触发后自动排下一个最近的服药时间；重启后由 [ElderBootReceiver] 重排；
 *  - v0.9.0：「稍后提醒」与「未确认重复响铃」都走带药 id 的跟进闹钟，到点按 id 提醒
 *    （不再依赖时间精确匹配，修复了「点稍后再提醒后到点不响」的问题）；
 *    老人没点「已服用」就每 10 分钟再响一次，最多 3 次（含首次），可由设置页开关关闭。
 */
object ElderMedAlarm {
    private const val REQUEST_CODE = 4001
    private const val REQUEST_CODE_FOLLOW = 4002
    private const val FOLLOW_REQUEST_BASE = 40_000
    private const val FOLLOW_TAG = "med"
    const val CHANNEL_ID = "med_reminder"
    const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"
    /** v0.9.0：跟进闹钟（稍后再提醒 / 未确认重复响铃） */
    const val ACTION_FOLLOW = "io.github.yaoiwi.anxinlauncher.action.MED_FOLLOW"
    const val EXTRA_IDS = "med_ids"
    const val EXTRA_KEY = "follow_key"
    const val EXTRA_FOLLOW = "follow_up"
    /** v0.15.47：测试提醒标记（走同一条通知/全屏/震动/播报链路，但不改真实服药记录） */
    const val EXTRA_TEST = "test_reminder"
    /** v0.15.47：排程时写入 PendingIntent 的计划触发时刻；深睡延迟触发时按计划时刻还原药名 */
    const val EXTRA_PLANNED_AT = "planned_at"

    fun scheduleNext(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        val meds = try { ElderMedsStore(app).load() } catch (_: Throwable) { emptyList() }
        if (meds.isEmpty()) {
            ElderLog.log(app, "MED", "排程：无药单，取消闹钟")
            cancel(app)
            return
        }
        val fireAt = ElderMeds.soonestFireAt(meds.map { it.time }, nowMillis)
        if (fireAt == null) {
            ElderLog.log(app, "MED", "排程：无合法服药时间，取消闹钟")
            cancel(app)
            return
        }
        val pi = PendingIntent.getBroadcast(
            app,
            REQUEST_CODE,
            Intent(app, ElderMedAlarmReceiver::class.java).putExtra(EXTRA_PLANNED_AT, fireAt),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val am = app.getSystemService(AlarmManager::class.java)
            if (am == null) {
                ElderLog.log(app, "MED", "排程失败：AlarmManager 不可用")
                return
            }
            am.setAlarmClock(AlarmManager.AlarmClockInfo(fireAt, pi), pi)
            ElderLog.log(app, "MED", "排程成功：药单=${meds.size} 种，下次触发=$fireAt")
        } catch (e: Throwable) {
            ElderLog.log(app, "MED", "排程失败：${e.javaClass.simpleName} ${e.message.orEmpty()}")
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            val pi = PendingIntent.getBroadcast(
                app,
                REQUEST_CODE,
                Intent(app, ElderMedAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            am.cancel(pi)
            cancelFollowUp(app)
            ElderLog.log(app, "MED", "已取消吃药主闹钟与跟进闹钟")
        } catch (e: Throwable) {
            ElderLog.log(app, "MED", "取消闹钟失败：${e.javaClass.simpleName} ${e.message.orEmpty()}")
        }
    }

    /** v0.9.0：排一个带药 id 的跟进闹钟（稍后再提醒 / 未确认重复响铃） */
    fun scheduleFollowUp(context: Context, medIds: List<String>, atMs: Long, key: String) {
        if (medIds.isEmpty()) return
        val app = context.applicationContext
        val realKey = ElderFollowUp.effectiveKey(key, medIds)
        val intent = Intent(app, ElderMedAlarmReceiver::class.java).apply {
            action = ACTION_FOLLOW
            putStringArrayListExtra(EXTRA_IDS, ArrayList(medIds))
            putExtra(EXTRA_KEY, realKey)
        }
        val rc = ElderFollowUp.followRequestCode(FOLLOW_REQUEST_BASE, realKey)
        val pi = PendingIntent.getBroadcast(
            app,
            rc,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val am = app.getSystemService(AlarmManager::class.java)
            if (am == null) {
                ElderLog.log(app, "MED", "跟进排程失败：AlarmManager 不可用 key=$realKey")
                return
            }
            am.setAlarmClock(AlarmManager.AlarmClockInfo(atMs, pi), pi)
            try { ElderFollowStore(app).addActiveFollowKey(FOLLOW_TAG, realKey) } catch (_: Throwable) {}
            ElderLog.log(app, "MED", "跟进排程：key=$realKey 药=$medIds 触发=$atMs")
        } catch (e: Throwable) {
            ElderLog.log(app, "MED", "跟进排程失败：key=$realKey ${e.javaClass.simpleName} ${e.message.orEmpty()}")
        }
    }

    /**
     * 取消跟进闹钟：[key] 非空时只取消这一批，绝不影响其他药/其他时间批次的跟进；
     * [key] 为空时取消所有已登记的跟进批次（供清空药品/旧版兼容兜底）。
     */
    fun cancelFollowUp(context: Context, key: String? = null) {
        val app = context.applicationContext
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            val store = try { ElderFollowStore(app) } catch (_: Throwable) { null }
            fun cancelOne(k: String?) {
                val rc = if (k.isNullOrEmpty()) REQUEST_CODE_FOLLOW
                    else ElderFollowUp.followRequestCode(FOLLOW_REQUEST_BASE, k)
                val pi = PendingIntent.getBroadcast(
                    app,
                    rc,
                    Intent(app, ElderMedAlarmReceiver::class.java).apply { action = ACTION_FOLLOW },
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (pi != null) {
                    am.cancel(pi)
                    try { pi.cancel() } catch (_: Throwable) {}
                }
            }
            if (!key.isNullOrEmpty()) {
                cancelOne(key)
                store?.removeActiveFollowKey(FOLLOW_TAG, key)
            } else {
                val allKeys = store?.activeFollowKeys(FOLLOW_TAG).orEmpty()
                for (k in allKeys) cancelOne(k)
                cancelOne(null) // 旧版共用 requestCode 的残留兜底取消
                store?.removeActiveFollowKey(FOLLOW_TAG, null)
            }
        } catch (_: Throwable) {}
    }

    /** 稍后提醒：从现在起 [minutes] 分钟后再次全屏提醒（按药 id，不再依赖时间匹配） */
    fun snooze(context: Context, minutes: Int, medIds: List<String> = emptyList(), key: String = "") {
        val app = context.applicationContext
        val fireAt = System.currentTimeMillis() + minutes.coerceIn(1, 120) * 60_000L
        if (medIds.isNotEmpty()) {
            scheduleFollowUp(app, medIds, fireAt, key)
            return
        }
        val pi = PendingIntent.getBroadcast(
            app,
            REQUEST_CODE,
            Intent(app, ElderMedAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            am.setAlarmClock(AlarmManager.AlarmClockInfo(fireAt, pi), pi)
        } catch (_: Throwable) {}
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "吃药提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "到吃药时间时的全屏提醒"
            setBypassDnd(true)
            enableVibration(true)
        }
        nm.createNotificationChannel(channel)
    }
}

/** 闹钟到点：发全屏提醒通知、按需排未确认重复响铃并排下一个 */
class ElderMedAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val meds = try { ElderMedsStore(app).load() } catch (_: Throwable) { emptyList() }
        val today = java.time.LocalDate.now().toString()
        val store = ElderFollowStore(app)
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { null }
        val repeatOn = prefs?.repeatUnconfirmed ?: true
        val quietOn = prefs?.quietHours ?: true
        val morningAt = ElderQuietHours.deferToMorning(now, quietOn)
        val isFollow = intent.action == ElderMedAlarm.ACTION_FOLLOW
        // v0.15.47：深睡/ROM 延迟触发时，用排程时写入的计划时刻还原这批药，
        // 不再依赖「实际触发时刻 ±2 分钟」，避免晚到超过 2 分钟两头落空
        val plannedAt = if (isFollow) 0L else intent.getLongExtra(ElderMedAlarm.EXTRA_PLANNED_AT, 0L)
        ElderLog.init(app)
        ElderLog.log(
            app, "MED", "闹钟触发：follow=$isFollow 计划=$plannedAt 实际=$now 药单=${meds.size} " +
                "重复=$repeatOn 勿扰=$quietOn 推迟到=$morningAt",
        )
        if (isFollow) {
            val ids = intent.getStringArrayListExtra(ElderMedAlarm.EXTRA_IDS)?.toList().orEmpty()
            val key = intent.getStringExtra(ElderMedAlarm.EXTRA_KEY).orEmpty()
            val taken = try { ElderMedsStore(app).takenToday(today) } catch (_: Throwable) { emptySet() }
            val pending = ElderFollowUp.pendingIds(ids, taken)
            val dueMeds = meds.filter { it.id in pending }
            if (pending.isEmpty() || dueMeds.isEmpty()) {
                ElderLog.log(app, "MED", "跟进结束：已确认或药已删除 key=$key")
                store.clear(key)
                ElderMedAlarm.cancelFollowUp(app, key)
            } else if (morningAt > now) {
                // v0.12.0 夜间勿扰：不响铃，推迟到早上 7:00（不计入重复次数）
                ElderLog.log(app, "MED", "跟进落入夜间勿扰，推迟到 $morningAt key=$key")
                ElderMedAlarm.scheduleFollowUp(app, pending, morningAt, key)
            } else {
                val attempts = store.bump(key)
                ElderLog.log(app, "MED", "跟进提醒：第 $attempts 次，药=${dueMeds.map { it.name }} key=$key")
                notifyFullScreen(app, dueMeds.map { it.name }, pending, key, followUp = true)
                if (repeatOn && ElderFollowUp.shouldRepeat(attempts)) {
                    ElderMedAlarm.scheduleFollowUp(app, pending, ElderFollowUp.nextFireAt(now), key)
                } else {
                    ElderMedAlarm.cancelFollowUp(app, key)
                }
            }
        } else {
            val due = dueMedNames(meds, if (plannedAt > 0L) plannedAt else now)
            if (due.isNotEmpty()) {
                val dueMeds = meds.filter { it.name in due }
                val ids = dueMeds.map { it.id }.distinct()
                val key = ElderFollowUp.medKey(today, dueMeds.firstOrNull()?.time ?: "")
                store.start(key)
                if (morningAt > now) {
                    // v0.12.0 夜间勿扰：夜里到点的药推迟到早上 7:00 提醒
                    ElderLog.log(app, "MED", "到点落入夜间勿扰，推迟到 $morningAt 药=$due")
                    ElderMedAlarm.scheduleFollowUp(app, ids, morningAt, key)
                } else {
                    ElderLog.log(app, "MED", "到点发全屏通知：药=$due key=$key 延迟=${now - plannedAt}ms")
                    notifyFullScreen(app, due, ids, key, followUp = false)
                    if (repeatOn && ElderFollowUp.shouldRepeat(1)) {
                        ElderMedAlarm.scheduleFollowUp(app, ids, ElderFollowUp.nextFireAt(now), key)
                    }
                }
            } else {
                ElderLog.log(app, "MED", "到点但没有匹配到药名（可能已删除或时间已改），不弹通知")
            }
        }
        // 通知里已排「稍后提醒」；这里同时恢复常规节奏，防止用户忽略通知后链条断裂
        ElderMedAlarm.scheduleNext(app, now + 60_000L)
    }

    companion object {
        /**
         * 计算此刻该吃哪些药，返回药名列表（纯函数便于单测）。
         * v0.15.20 修复：旧实现按 "HH:mm" 精确字符串匹配，闹钟晚触发哪怕 1 秒跨了分钟
         * （省电/Doze 下可能延迟），这顿药就完全漏提醒且不再补响。现改为 ±[toleranceMinutes]
         * 分钟容差，只容忍「晚到」（闹钟不会提前触发），跨午夜按环形分钟差处理。
         */
        fun dueMedNames(meds: List<ElderMed>, nowMillis: Long, toleranceMinutes: Int = 2): List<String> {
            val cal = java.util.Calendar.getInstance()
            cal.timeInMillis = nowMillis
            val nowMsOfDay = (cal.get(java.util.Calendar.HOUR_OF_DAY) * 3600 +
                cal.get(java.util.Calendar.MINUTE) * 60 + cal.get(java.util.Calendar.SECOND)) * 1000L +
                cal.get(java.util.Calendar.MILLISECOND)
            return meds.filter { m ->
                val t = ElderMeds.normalizeTime(m.time) ?: return@filter false
                val h = t.substringBefore(':').toIntOrNull() ?: return@filter false
                val min = t.substringAfter(':').toIntOrNull() ?: return@filter false
                val medMsOfDay = (h * 3600 + min * 60) * 1000L
                val lateMs = (nowMsOfDay - medMsOfDay + 86_400_000L) % 86_400_000L
                lateMs <= toleranceMinutes * 60_000L
            }.map { it.name }
        }

        fun notifyFullScreen(
            context: Context,
            medNames: List<String>,
            medIds: List<String> = emptyList(),
            key: String = "",
            followUp: Boolean = false,
            test: Boolean = false,
        ) {
            val app = context.applicationContext
            ElderLog.init(app)
            ElderMedAlarm.ensureChannel(app)
            val launchIntent = Intent(app, ElderMedReminderActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putStringArrayListExtra(ElderMedAlarm.EXTRA_IDS, ArrayList(medIds))
                .putExtra(ElderMedAlarm.EXTRA_KEY, key)
                .putExtra(ElderMedAlarm.EXTRA_FOLLOW, followUp)
                .putExtra(ElderMedAlarm.EXTRA_TEST, test)
            val launch = PendingIntent.getActivity(
                app,
                if (test) 2003 else if (followUp) 2002 else 2001,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val title = if (test) "测试吃药提醒" else if (followUp) "该吃药了（还没确认）" else "该吃药了"
            val text = if (test) {
                "点开确认通知、全屏、震动与语音播报是否正常（不会改动真实服药记录）"
            } else {
                "今天 ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())} 要吃：${medNames.joinToString("、")}"
            }
            // minSdk 26：直接用 NotificationChannel（App 自带渠道），无需旧版分支
            val notification: Notification = Notification.Builder(app, ElderMedAlarm.CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setSmallIcon(android.R.drawable.ic_notification_overlay)
                .setCategory(Notification.CATEGORY_ALARM)
                .setFullScreenIntent(launch, true)
                .setAutoCancel(true)
                .build()
            val nm = try { app.getSystemService(NotificationManager::class.java) } catch (_: Throwable) { null }
            val notifyOn = try { nm?.areNotificationsEnabled() } catch (_: Throwable) { null }
            val fullScreenOn = ElderKeepAlive.canUseFullScreenIntent(app)
            try {
                nm?.notify(if (test) 3002 else 3001, notification)
                ElderLog.log(
                    app, "MED",
                    "通知已发送：test=$test 药=$medNames 通知权限=$notifyOn 全屏权限=$fullScreenOn",
                )
            } catch (e: Throwable) {
                ElderLog.log(
                    app, "MED",
                    "通知发送失败：test=$test ${e.javaClass.simpleName} ${e.message.orEmpty()} 通知权限=$notifyOn 全屏权限=$fullScreenOn",
                )
            }
        }
    }
}

/**
 * 开机 / 改时间 / 换时区 / 覆盖升级后重排全部闹钟（清单里 exported=false，仅系统广播）。
 *
 * v0.15.47：原先只监听 BOOT_COMPLETED，手动改时间、换时区或 App 升级后按本地时间计算的
 * 吃药 / 日程 / 整点报时闹钟不会自动重排，容易出现「到点没弹」。现在监听：
 *  - BOOT_COMPLETED：开机重排（保留未确认跟进批次，系统会自动恢复 setAlarmClock）
 *  - TIME_SET / TIMEZONE_CHANGED：时钟变动，除重排主闹钟外还要取消旧绝对时刻的跟进闹钟，
 *    防止旧跟进在时间跳转后错点甚至立刻连响
 *  - MY_PACKAGE_REPLACED：覆盖安装升级后重排（单独 intent-filter，带 package scheme）
 */
class ElderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (!shouldReschedule(action)) return
        val app = context.applicationContext
        ElderLog.init(app)
        val clockChanged = isClockChange(action)
        if (clockChanged) {
            ElderMedAlarm.cancelFollowUp(app)
            ElderReminderAlarm.cancelFollowUp(app)
        }
        ElderMedAlarm.scheduleNext(app)
        ElderReminderAlarm.scheduleNext(app)
        // v0.8.0：整点自动报时（开关关闭时 scheduleNext 内部会自动取消）
        ElderHourlyChime.scheduleNext(app)
        ElderLog.log(app, "BOOT", "重排闹钟 action=$action 时钟变动=$clockChanged")
    }

    companion object {
        fun shouldReschedule(action: String?): Boolean =
            action == Intent.ACTION_BOOT_COMPLETED ||
                action == Intent.ACTION_TIME_CHANGED ||
                action == Intent.ACTION_TIMEZONE_CHANGED ||
                action == Intent.ACTION_MY_PACKAGE_REPLACED

        fun isClockChange(action: String?): Boolean =
            action == Intent.ACTION_TIME_CHANGED || action == Intent.ACTION_TIMEZONE_CHANGED
    }
}
