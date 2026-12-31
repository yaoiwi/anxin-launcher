package io.github.yaoiwi.anxinlauncher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * v1.3.0：白天整点自动报时（默认关，子女设置可开）。
 *
 * 复用 [ElderTimeSpeech] 的中文时段/农历播报文案与 [ElderSpeech] 语音通道，
 * 只在 07:00-21:00 整点播报一次，夜间自动静默；沿用 [ElderMedAlarm] 的
 * setAlarmClock 精确排程方式，免 SCHEDULE_EXACT_ALARM 特殊权限。
 */
object ElderAutoTimeSpeech {
    const val START_HOUR = 7
    const val END_HOUR = 21
    private const val REQUEST_CODE = 19031

    /** 纯逻辑：是否该播报这一小时（防同小时重复、夜间不打扰） */
    fun shouldSpeak(
        enabled: Boolean,
        hour: Int,
        minute: Int,
        lastKey: String,
        today: String,
    ): Boolean {
        if (!enabled) return false
        if (minute != 0) return false
        if (hour < START_HOUR || hour > END_HOUR) return false
        return lastKey != hourKey(today, hour)
    }

    fun hourKey(today: String, hour: Int): String = "$today-$hour"

    /** 下一次整点触发时刻；落在夜间时段时顺延到次日 07:00 */
    fun nextFireAt(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val now = Instant.ofEpochMilli(nowMs).atZone(zone)
        val next = now.withMinute(0).withSecond(0).withNano(0).plusHours(1)
        if (next.hour in START_HOUR..END_HOUR) return next.toInstant().toEpochMilli()
        val day = if (next.hour < START_HOUR) next.toLocalDate() else next.toLocalDate().plusDays(1)
        return ZonedDateTime.of(day, LocalTime.of(START_HOUR, 0), zone).toInstant().toEpochMilli()
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context.applicationContext,
            REQUEST_CODE,
            Intent(context.applicationContext, ElderTimeSpeechAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun scheduleNext(context: Context) {
        val app = context.applicationContext
        val am = app.getSystemService(AlarmManager::class.java) ?: return
        try {
            if (!ElderPrefs(app).autoTimeSpeechEnabled) {
                am.cancel(pendingIntent(app))
                return
            }
            val fireAt = nextFireAt(System.currentTimeMillis())
            val pi = pendingIntent(app)
            am.setAlarmClock(AlarmManager.AlarmClockInfo(fireAt, pi), pi)
            ElderLog.log(app, "TIME", "整点报时已排程，下次=$fireAt")
        } catch (_: Throwable) {}
    }

    fun cancel(context: Context) {
        try {
            context.applicationContext.getSystemService(AlarmManager::class.java)
                ?.cancel(pendingIntent(context))
        } catch (_: Throwable) {}
    }
}

class ElderTimeSpeechAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { return }
        if (!prefs.autoTimeSpeechEnabled) return
        ElderLog.init(app)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(now).atZone(zone)
        val today = LocalDate.now(zone).toString()
        // 闹钟按整点排程；系统偶尔延迟几分钟触发不改变「这一小时」的报时语义
        if (!ElderAutoTimeSpeech.shouldSpeak(true, zdt.hour, 0, prefs.lastAutoTimeSpeechKey, today)) {
            ElderAutoTimeSpeech.scheduleNext(app)
            return
        }
        prefs.lastAutoTimeSpeechKey = ElderAutoTimeSpeech.hourKey(today, zdt.hour)
        ElderLog.log(app, "TIME", "整点自动报时触发：$today ${zdt.hour}点")
        ElderSpeech.speak(app, ElderTimeSpeech.spokenTime(now, zone))
        ElderAutoTimeSpeech.scheduleNext(app)
    }
}
