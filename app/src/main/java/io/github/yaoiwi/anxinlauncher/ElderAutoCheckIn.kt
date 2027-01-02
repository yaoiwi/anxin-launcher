package io.github.yaoiwi.anxinlauncher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean

/**
 * v1.4.8：每日自动报平安（默认关闭，子女显式开启）。
 *
 * 老人不会主动发「报平安」，家人只能每天主动问。开启后每天固定时间（默认 20:00）自动给
 * 「紧急短信接收人」（最多 3 位，未指定时取排序前 3 位家人）发一条报平安，内容与家人
 * 发「报平安」指令的回复完全一致（[ElderRemoteSms.composeStatusNow]：电量 / 吃药确认 /
 * 当前位置）；v1.5.0 起所有已启用推送通道同时发送，任一成功即不发短信，全部失败才回落短信。
 *
 *  - 用 AlarmManager.setAlarmClock 精确触发（与吃药提醒同一模式，免特殊权限，锁定/省电也尽量准时）；
 *  - 触发后自动排下一天；重启 / 改时间 / 换时区 / 覆盖升级后由 [ElderBootReceiver] 重排；
 *  - 一天最多发一次（lastAutoCheckInDate 去重，深睡延迟触发跨天后也不重复发）；
 *  - v1.5.1：广播用 goAsync 保持存活到定位 + 推送结束，并提前占位当天，进程被回收也不漏发；
 *  - 不发不吃药确认之外的新数据：只读本机状态，不联网不上传（天气提醒用本地缓存）。
 */
object ElderAutoCheckIn {
    const val DEFAULT_TIME = "20:00"
    private const val REQUEST_CODE = 5001

    /** 每日一次的日期 key（yyyy-MM-dd），与吃药/降温提醒同一去重模式 */
    fun dateKey(nowMs: Long): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(nowMs))

    /**
     * 归一化发送时间（纯函数）：比吃药时间更宽松，接受 1~2 位小时（"8:05" / "08:05" 都行），
     * 统一归一成两位 HH:mm；非法回落 [DEFAULT_TIME]。
     */
    fun normalizeTime(raw: String): String {
        val m = Regex("^(\\d{1,2}):(\\d{1,2})$").find(raw.trim()) ?: return DEFAULT_TIME
        val h = m.groupValues[1].toIntOrNull() ?: return DEFAULT_TIME
        val min = m.groupValues[2].toIntOrNull() ?: return DEFAULT_TIME
        if (h !in 0..23 || min !in 0..59) return DEFAULT_TIME
        return String.format(java.util.Locale.US, "%02d:%02d", h, min)
    }

    /**
     * 下一次触发时刻（纯函数）：今天 [time] 已过则排明天同一时刻。
     * [time] 非法时按 [DEFAULT_TIME] 计算，保证永远有下一个触发点。
     */
    fun nextFireAtMs(time: String, nowMs: Long): Long {
        val t = normalizeTime(time)
        val h = t.substringBefore(':').toIntOrNull()?.coerceIn(0, 23) ?: 20
        val m = t.substringAfter(':').toIntOrNull()?.coerceIn(0, 59) ?: 0
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMs) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    fun scheduleNext(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { null } ?: return
        if (!prefs.autoCheckInEnabled) {
            cancel(app)
            return
        }
        val fireAt = nextFireAtMs(prefs.autoCheckInTime, nowMs)
        val pi = PendingIntent.getBroadcast(
            app,
            REQUEST_CODE,
            Intent(app, ElderAutoCheckInReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            am.setAlarmClock(AlarmManager.AlarmClockInfo(fireAt, pi), pi)
            ElderLog.log(app, "SMS", "自动报平安排程：${prefs.autoCheckInTime} 下次触发=$fireAt")
        } catch (e: Throwable) {
            ElderLog.log(app, "SMS", "自动报平安排程失败：${e.javaClass.simpleName} ${e.message.orEmpty()}")
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            val pi = PendingIntent.getBroadcast(
                app,
                REQUEST_CODE,
                Intent(app, ElderAutoCheckInReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            am.cancel(pi)
            ElderLog.log(app, "SMS", "自动报平安闹钟已取消")
        } catch (_: Throwable) {}
    }

    /** 接收人手机号（与紧急短信接收人同一配置）；无有效号码返回空列表（当日跳过不发送） */
    fun targetPhones(context: Context): List<String> {
        val app = context.applicationContext
        val family = try { ElderFamilyStore(app).load() } catch (_: Throwable) { emptyList() }
        val selected = try { ElderPrefs(app).sosRecipientIds } catch (_: Throwable) { "" }
        return ElderSosSms.recipients(family, selected)
    }
}

/** 闹钟到点：取一次当前位置后给家人发报平安，并排下一天（一天最多一次） */
class ElderAutoCheckInReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        ElderLog.init(app)
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { null } ?: return
        if (!prefs.autoCheckInEnabled) return
        val today = ElderAutoCheckIn.dateKey(System.currentTimeMillis())
        if (prefs.lastAutoCheckInDate == today) {
            // 深睡延迟 / 重复触发：今天已发过，只排下一天
            ElderLog.log(app, "SMS", "自动报平安今日已发过，跳过（$today）")
            ElderAutoCheckIn.scheduleNext(app, System.currentTimeMillis() + 60_000L)
            return
        }
        val targets = ElderAutoCheckIn.targetPhones(app)
        // v1.5.0：所有已启用推送通道同时发，任一成功就不发短信；全部失败才回落短信
        val smsReady = targets.isNotEmpty() && ElderSosSms.hasSmsPermission(app)
        val pushReady = try { ElderPush.pushReady(prefs) } catch (_: Throwable) { false }
        val pushChannels = try { ElderPush.enabledProviders(prefs).size } catch (_: Throwable) { 0 }
        if (!smsReady && !pushReady) {
            ElderLog.log(app, "SMS", "自动报平安跳过：没有可用通道（无家人手机号 / 无短信权限 / 推送未配置）")
            ElderAutoCheckIn.scheduleNext(app, System.currentTimeMillis() + 60_000L)
            return
        }
        // v1.5.1：先占位当天防止定位期间重复触发双发；goAsync 让进程在定位 + 推送期间保持存活，
        // 否则 onReceive 返回后进程可能被回收，当天的报平安就丢了（且排好的下一次已是明天，不会补发）
        prefs.lastAutoCheckInDate = today
        val pending = goAsync()
        val main = Handler(Looper.getMainLooper())
        val finished = AtomicBoolean(false)
        val finish: () -> Unit = {
            if (finished.compareAndSet(false, true)) {
                try { pending.finish() } catch (_: Throwable) {}
            }
        }
        // 兜底：定位 + 推送全部超时也要结束广播，避免系统等待超时
        main.postDelayed(finish, 25_000L)
        ElderLog.log(app, "SMS", "自动报平安触发：推送通道 $pushChannels 个 + 短信目标 ${targets.size} 位（仅推送全部失败时回落短信）")
        // 与「报平安」指令回复一致：先取一次当前位置（最多 10 秒），拿不到照发（附「未获取到」）
        ElderSosSms.requestCurrentLocation(app) { location ->
            try {
                val body = ElderRemoteSms.composeStatusNow(app, location)
                if (body == null) {
                    ElderLog.log(app, "SMS", "自动报平安发送失败：正文组装异常")
                    finish()
                } else {
                    // v1.5.0：所有已启用推送通道同时发，任一成功即不发短信；无论成败都记当天并排下一天
                    val locNote = if (location != null) "附当前位置" else "未获取到当前位置"
                    ElderPush.sendCheckIn(
                        app, body, "每日报平安",
                        if (smsReady) targets else emptyList(),
                    ) { pushOkCount, smsOk ->
                        val via = when {
                            pushOkCount > 0 -> "推送成功 $pushOkCount 个通道，未发短信"
                            smsOk > 0 -> "推送全部失败，已回落短信 $smsOk/${targets.size} 位"
                            else -> "推送和短信均未成功"
                        }
                        ElderLog.log(app, "SMS", "自动报平安：$via（$locNote）")
                        finish()
                    }
                }
            } catch (e: Throwable) {
                ElderLog.log(app, "SMS", "自动报平安异常：${e.javaClass.simpleName} ${e.message.orEmpty()}")
                finish()
            } finally {
                // 无论成败都排下一天，链条不断
                ElderAutoCheckIn.scheduleNext(app, System.currentTimeMillis() + 60_000L)
            }
        }
    }
}
