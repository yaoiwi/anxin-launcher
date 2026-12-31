package io.github.yaoiwi.anxinlauncher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.time.LocalDate

/**
 * v0.12.0：短信「报平安 / 找手机」的通知监听服务。
 *
 * 仅在子女开启「短信报平安 / 找手机」并授予通知使用权后工作：
 *  - 只读「系统默认短信应用」的通知，其他应用的通知直接忽略；
 *  - 只认「管理家人」里的号码 / 姓名，陌生人短信一律忽略；
 *  - 报平安：回复电量、充电状态、今天吃药确认情况、当前位置（不附家庭住址）；
 *  - 找手机：弹全屏提醒并响铃，老人点「找到了」停止；
 *  - v1.4.0 留言：家人发「留言：内容」把大字公告贴到桌面顶部（72 小时有效），自动回执确认送达；
 *  - v1.3.0 家人新短信提醒（独立默认关开关）：只认家人号码、只累加未读计数，
 *    不保存正文、不朗读、不联网，点桌面横幅跳转系统短信查看。
 */
class ElderRemoteSmsService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val app = applicationContext
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { return }
        if (!prefs.remoteSms && !prefs.familySmsAlertEnabled) return
        val defaultSms = try { Telephony.Sms.getDefaultSmsPackage(app) } catch (_: Throwable) { null } ?: return
        if (sbn.packageName != defaultSms) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n")
        val parsed = ElderRemoteSms.splitSenderAndBody(title, text) ?: return

        val contacts = try { ElderFamilyStore(app).load() } catch (_: Throwable) { emptyList() }
        val hit = ElderRemoteSms.matchSender(parsed.sender, contacts)
            ?: ElderRemoteSms.matchSender(title, contacts)
            ?: return

        val now = System.currentTimeMillis()
        val dedupe = "${sbn.key.orEmpty()}|${parsed.body}"
        // v0.15.20 / v1.1.6：保留最近 8 条，同 key 且 20 秒内才视为重复；同步临界区防并发通知竞态
        if (!ElderRemoteSmsDedupe.shouldAccept(dedupe, now)) return

        // v1.3.0：家人新短信大字提醒，只计数不保存正文；与「报平安 / 找手机」指令相互独立
        if (prefs.familySmsAlertEnabled) {
            prefs.familySmsUnread = ElderFamilySmsInbox.nextUnread(prefs.familySmsUnread)
            ElderLog.log(app, "SMS", "收到家人${ElderLog.maskName(hit.name)}的新短信，桌面未读=${prefs.familySmsUnread}")
        }
        if (!prefs.remoteSms) return
        val cmd = ElderRemoteSms.parseCommand(parsed.body)
        if (cmd == null) {
            // v1.4.0：不是短指令时尝试解析「留言：内容」远程公告；两者互不影响
            val notice = ElderRemoteSms.parseNotice(parsed.body) ?: return
            handleNotice(app, hit, parsed.sender.ifBlank { title.orEmpty() }, notice)
            return
        }

        when (cmd) {
            ElderRemoteSms.Command.STATUS -> handleStatus(app, hit, parsed.sender.ifBlank { title.orEmpty() })
            ElderRemoteSms.Command.FIND -> handleFind(app, hit)
        }
    }

    /**
     * v1.4.0：远程留言公告——家人发「留言：内容」把大字公告贴到长辈桌面顶部，
     * 72 小时内有效或长辈点「知道了」消失；自动回执确认送达，让家人不用干等。
     */
    private fun handleNotice(app: Context, contact: FamilyContact, senderRaw: String, content: String) {
        val prefs = ElderPrefs(app)
        prefs.noticeText = content
        prefs.noticeSetAtMs = System.currentTimeMillis()
        prefs.noticeAnnouncedAtMs = 0L // 回桌面时语音提醒一次「家人给你留了言」
        val granted = app.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val replyPhone = ElderRemoteSms.resolveReplyPhone(senderRaw, contact.phone)
        val ok = granted && ElderRemoteSms.sendSms(app, replyPhone, ElderRemoteSms.composeNoticeReply(content, true))
        ElderLog.log(
            app, "SMS",
            "收到家人${ElderLog.maskName(contact.name)}的留言（${content.length} 字），${if (ok) "已贴到桌面并回执" else "已贴到桌面，回执未发出"}",
        )
    }

    private fun handleStatus(app: Context, contact: FamilyContact, senderRaw: String) {
        val granted = app.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) {
            ElderLog.log(app, "SMS", "收到家人${ElderLog.maskName(contact.name)}「报平安」，但没有短信权限，无法回复")
            return
        }
        // v0.15.7：优先回复实际发来「报平安」短信的号码，避免通讯录存的是家人另一号码时回错人
        val replyPhone = ElderRemoteSms.resolveReplyPhone(senderRaw, contact.phone)
        // v0.15.48：报平安只附「现在的定位」，不附紧急信息卡里的家庭住址；单次定位最多等 8 秒
        ElderSosSms.requestCurrentLocation(app) { location ->
            try {
                val (battery, charging) = ElderRemoteSms.batteryStatus(app)
                val taken = try { ElderMedsStore(app).takenToday(LocalDate.now().toString()) } catch (_: Throwable) { emptySet() }
                val meds = try { ElderMedsStore(app).load() } catch (_: Throwable) { emptyList() }
                // v1.4.6：天气已开启且有明天数据时，回复里附一句降温 / 高温提醒（本地缓存，不额外联网）
                val advice = try {
                    val p = ElderPrefs(app)
                    if (p.weatherEnabled) {
                        // v1.4.7：只信当天取到的「明天」预报，隔天旧缓存不再附提醒
                        ElderWeatherLogic.smsAdviceText(
                            ElderWeatherLogic.fromCacheJson(p.weatherCacheJson),
                            System.currentTimeMillis(),
                        )
                    } else null
                } catch (_: Throwable) { null }
                val body = ElderRemoteSms.composeStatus(
                    nowMs = System.currentTimeMillis(),
                    batteryPercent = battery,
                    charging = charging,
                    meds = meds,
                    takenIds = taken,
                    locationText = location,
                    weatherAdvice = advice,
                )
                val ok = ElderRemoteSms.sendSms(app, replyPhone, body)
                val locNote = if (location != null) "附当前位置" else "未获取到当前位置"
                ElderLog.log(app, "SMS", "收到家人${ElderLog.maskName(contact.name)}「报平安」，${if (ok) "已回复" else "回复失败"}（$locNote）")
            } catch (_: Throwable) {
                ElderLog.log(app, "SMS", "收到家人${ElderLog.maskName(contact.name)}「报平安」，回复异常")
            }
        }
    }

    private fun handleFind(app: Context, contact: FamilyContact) {
        ElderLog.log(app, "SMS", "收到家人${ElderLog.maskName(contact.name)}「找手机」，开始响铃")
        try { ElderFindPhoneActivity.trigger(app, contact.name) } catch (_: Throwable) {}
    }

}
