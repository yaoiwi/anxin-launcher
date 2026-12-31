package io.github.yaoiwi.anxinlauncher

import android.content.Context
import java.time.LocalDate
import java.time.LocalTime

/**
 * v1.2.0：回到桌面时的每日任务（安心签到失联提醒 + 服药日报）。
 * 只在 [ElderHomeActivity.onResume] 触发，不占用闹钟资源；当天没用桌面就顺延，不补发。
 * 短信都发给与紧急求助相同的一组家人接收人（最多 3 位），需「发送短信」权限。
 */
object ElderDailyJobs {
    fun run(context: Context, nowMs: Long = System.currentTimeMillis()) {
        try {
            runCheckInAlert(context, nowMs)
        } catch (e: Throwable) {
            ElderLog.log(context, "CHECKIN", "失联提醒执行异常: ${e.javaClass.simpleName}: ${e.message}")
        }
        try {
            runMedReport(context, nowMs)
        } catch (e: Throwable) {
            ElderLog.log(context, "MEDREPORT", "服药日报执行异常: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    /** 送给家人短信的接收人号码（复用紧急求助的接收人选择，最多 3 位） */
    internal fun recipientPhones(context: Context): List<String> {
        val prefs = ElderPrefs(context)
        val contacts = ElderFamilyStore(context).load()
        return ElderSosSms.recipients(contacts, prefs.sosRecipientIds)
    }

    private fun runCheckInAlert(context: Context, nowMs: Long) {
        val prefs = ElderPrefs(context)
        if (!ElderCheckIn.shouldAlert(prefs.checkInEnabled, prefs.lastCheckInAtMs, prefs.lastCheckInAlertAtMs, nowMs)) {
            return
        }
        val phones = recipientPhones(context)
        if (phones.isEmpty()) {
            ElderLog.log(context, "CHECKIN", "长辈超过一天没签到，但家人都没有有效手机号，提醒发不出")
            return
        }
        var sent = 0
        for (phone in phones) {
            if (ElderRemoteSms.sendSms(context, phone, ElderCheckIn.alertBody())) sent++
        }
        if (sent > 0) {
            prefs.lastCheckInAlertAtMs = nowMs
            ElderLog.log(context, "CHECKIN", "长辈超过一天没签到，已给 $sent 位家人发提醒短信")
        } else {
            ElderLog.log(context, "CHECKIN", "失联提醒短信发送失败（缺权限或号码无效），下次回桌面再试")
        }
    }

    private fun runMedReport(context: Context, nowMs: Long) {
        val prefs = ElderPrefs(context)
        val today = LocalDate.now().toString()
        val hour = try { LocalTime.now().hour } catch (_: Throwable) { return }
        if (!ElderMedReport.isDue(prefs.medReportEnabled, prefs.medReportLastDate, today, hour)) return
        val meds = ElderMedsStore(context).load()
        val taken = ElderMedsStore(context).takenToday(today)
        val body = ElderMedReport.composeBody(meds.size, taken.size)
        val phones = recipientPhones(context)
        if (phones.isEmpty()) {
            ElderLog.log(context, "MEDREPORT", "服药日报时刻已到，但家人都没有有效手机号，报告发不出")
            return
        }
        var sent = 0
        for (phone in phones) {
            if (ElderRemoteSms.sendSms(context, phone, body)) sent++
        }
        // 无论发送结果如何都记日期：号码无效重试也不会成功，避免每次回桌面重复尝试
        prefs.medReportLastDate = today
        ElderLog.log(context, "MEDREPORT", "服药日报($today) 已给 $sent 位家人发送，正文=${body.take(50)}")
    }
}
