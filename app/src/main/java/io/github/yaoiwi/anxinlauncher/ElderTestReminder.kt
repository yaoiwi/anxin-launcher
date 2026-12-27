package io.github.yaoiwi.anxinlauncher

import android.content.Context

/**
 * v0.15.47：提醒自检入口（子女设置 → 吃药提醒 / 通用提醒「发一条测试提醒」）。
 * 走与真实到点完全相同的通知渠道、全屏 Intent、震动与语音播报链路，
 * 但在全屏页里只显示「知道了」，不写服药记录、不确认日程、不排跟进闹钟；
 * 同时在日志里记下通知权限与全屏权限状态，方便远程排查「到点没弹」。
 */
object ElderTestReminder {
    const val KIND_MED = "med"
    const val KIND_REMINDER = "reminder"

    fun send(context: Context, kind: String) {
        val app = context.applicationContext
        ElderLog.init(app)
        ElderLog.log(app, "TEST", "发送测试提醒 kind=$kind | ${ElderLog.deviceSnapshot(app)}")
        when (kind) {
            KIND_MED -> ElderMedAlarmReceiver.notifyFullScreen(
                context = app,
                medNames = listOf("测试吃药提醒"),
                test = true,
            )
            KIND_REMINDER -> ElderReminderAlarmReceiver.notifyFullScreen(
                context = app,
                due = listOf(ElderReminder(id = "test", title = "测试日程提醒", time = "现在")),
                test = true,
            )
        }
    }
}
