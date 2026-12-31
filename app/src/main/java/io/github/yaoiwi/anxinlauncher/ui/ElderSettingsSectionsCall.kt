package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderAutoCheckIn
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.ElderSettingsKeywords as K
import io.github.yaoiwi.anxinlauncher.ElderSettingsTabs
import io.github.yaoiwi.anxinlauncher.ElderWxPusher
import io.github.yaoiwi.anxinlauncher.WeChatCallAccessibilityService
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Text

/**
 * v1.1.3：子女设置页「通话与微信」「远程看护」两个分组。
 *
 * 机械拆分，界面文案与交互与拆分前一致；状态从 [ElderSettingsState] 读写。
 */
/** v1.1.3：拆出的「通话与微信」分组（一键直拨 / 默认电话卡 / 来电播报 / 通话助手 / 自动接听）。 */
@Composable
internal fun ElderSettingsCallSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_CALL, search.active)) return
    if (!state.sCall) return
    // —— 通话与微信（v0.3.0） ——
    Text("通话与微信", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            var shown = false
            if (search.rowVisible(K.DIRECT_DIAL, state.allCall)) {
                if (shown) SectionDivider()
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "一键直拨电话",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (state.directDial)
                                "已开启：家人页/联系人卡/「打电话」页直接呼出，双卡按默认电话卡拨打（紧急求助页仍需按绿色拨号键确认）"
                            else "未开启（默认）：自动打开系统拨号盘并填好号码，由老人按绿色拨号键确认",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    AppButton(
                        text = if (state.directDial) "关闭" else "开启",
                        onClick = {
                            if (state.directDial) {
                                state.prefs.directDial = false
                                state.directDial = false
                                elderToast(state.context, "已关闭一键直拨，恢复先打开拨号盘确认")
                            } else {
                                state.callPermissionLauncher.launch(
                                    arrayOf(
                                        android.Manifest.permission.CALL_PHONE,
                                        android.Manifest.permission.READ_PHONE_STATE,
                                    )
                                )
                            }
                        },
                    )
                }
                shown = true
            }
            if (search.rowVisible(K.SIM, state.allCall)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "默认电话卡（双卡不再每次选卡）",
                    summary =
                        io.github.yaoiwi.anxinlauncher.ElderCallSim.status(state.context) +
                            if (
                                io.github.yaoiwi.anxinlauncher.ElderCallSim.hasPhoneState(
                                    state.context
                                )
                            )
                                " · 点此选择卡1/卡2"
                            else "",
                    onClick = {
                        // v0.8.1：可主动选择「跟随系统 / 卡1 / 卡2」，不再只能沿用系统默认卡
                        if (
                            !io.github.yaoiwi.anxinlauncher.ElderCallSim.hasPhoneState(
                                state.context
                            )
                        ) {
                            state.simPickPermissionLauncher.launch(
                                android.Manifest.permission.READ_PHONE_STATE
                            )
                        } else {
                            state.showSimPick = true
                        }
                    },
                )
                shown = true
            }
            if (search.rowVisible(K.ANNOUNCE_CALLER, state.allCall)) {
                if (shown) SectionDivider()
                // v0.9.0：家人来电语音播报（只播报「管理家人」里的号码）
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "家人来电语音播报",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (state.announceCaller) "已开启：家人打来电话时播报「XX 来电话了，快接电话」；只播报家人名单里的号码"
                            else "未开启：来电时只响铃，不播报姓名",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    AppButton(
                        text = if (state.announceCaller) "关闭" else "开启",
                        onClick = {
                            if (state.announceCaller) {
                                state.prefs.announceCaller = false
                                state.announceCaller = false
                                elderToast(state.context, "已关闭来电语音播报")
                            } else {
                                val ok =
                                    state.context.checkSelfPermission(
                                        android.Manifest.permission.READ_PHONE_STATE
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED &&
                                        state.context.checkSelfPermission(
                                            android.Manifest.permission.READ_CALL_LOG
                                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                if (ok) {
                                    state.prefs.announceCaller = true
                                    state.announceCaller = true
                                    elderToast(state.context, "已开启家人来电播报")
                                } else {
                                    state.announcePermissionLauncher.launch(
                                        arrayOf(
                                            android.Manifest.permission.READ_PHONE_STATE,
                                            android.Manifest.permission.READ_CALL_LOG,
                                        )
                                    )
                                }
                            }
                        },
                    )
                }
                shown = true
            }
            if (search.rowVisible(K.WARN_STRANGER, state.allCall)) {
                if (shown) SectionDivider()
                // v0.11.1 / v1.0.0：非家人来电提醒（通讯录联系人报姓名，其余按陌生号码防诈骗提醒）
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "陌生来电语音提醒",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (state.warnStranger)
                                "已开启：家人以外的来电会语音提醒；已授权通讯录时联系人报姓名，通讯录外的号码播报「陌生号码来电话了，请小心，不要随便转账」"
                            else "未开启：家人以外的来电只响铃，不播报",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    AppButton(
                        text = if (state.warnStranger) "关闭" else "开启",
                        onClick = {
                            if (state.warnStranger) {
                                state.prefs.warnStranger = false
                                state.warnStranger = false
                                elderToast(state.context, "已关闭陌生来电语音提醒")
                            } else {
                                val ok =
                                    state.context.checkSelfPermission(
                                        android.Manifest.permission.READ_PHONE_STATE
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED &&
                                        state.context.checkSelfPermission(
                                            android.Manifest.permission.READ_CALL_LOG
                                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                if (ok) {
                                    state.prefs.warnStranger = true
                                    state.warnStranger = true
                                    elderToast(state.context, "已开启陌生来电提醒")
                                } else {
                                    state.strangerPermissionLauncher.launch(
                                        arrayOf(
                                            android.Manifest.permission.READ_PHONE_STATE,
                                            android.Manifest.permission.READ_CALL_LOG,
                                        )
                                    )
                                }
                            }
                        },
                    )
                }
                shown = true
            }
            if (search.rowVisible(K.RETURN_HOME_CALL, state.allCall)) {
                if (shown) SectionDivider()
                // v0.12.0：挂断电话自动回桌面（仅从安心桌面拨出的系统电话）
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "挂断电话自动回桌面",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (state.returnHomeAfterCall) {
                                val wxNote =
                                    if (state.wxHelperOn) "从桌面拨出的系统电话，以及本桌面发起或来电接通的微信语音/视频挂断后"
                                    else "从桌面拨出的系统电话挂断后（微信通话回桌面还需开启下方安心桌面通话助手）"
                                "已开启：${wxNote}自动回到桌面；若挂断前主动切去别的应用，不强行拉回"
                            } else "未开启：挂断后停在原应用，需要老人自己回到桌面",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    AppButton(
                        text = if (state.returnHomeAfterCall) "关闭" else "开启",
                        onClick = {
                            val next = !state.returnHomeAfterCall
                            state.prefs.returnHomeAfterCall = next
                            state.returnHomeAfterCall = next
                            elderToast(
                                state.context,
                                if (next) "已开启：挂断电话后自动回桌面" else "已关闭：挂断电话后不自动回桌面",
                            )
                        },
                    )
                }
                shown = true
            }
            if (search.rowVisible(K.WX_HELPER, state.allCall)) {
                if (shown) SectionDivider()
                val wxVersionText =
                    remember(state.wxHelperOn) { WeChatCallLauncher.weChatVersion(state.context) }
                val wxLastSuccessText =
                    remember(state.wxLastSuccessAt) {
                        if (state.wxLastSuccessAt > 0L)
                            SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                                .format(Date(state.wxLastSuccessAt))
                        else "还没有记录"
                    }
                ActionRow(
                    title =
                        when {
                            !state.wxHelperOn -> "安心桌面通话助手：未开启"
                            state.wxHelperConnected -> "安心桌面通话助手：已开启"
                            else -> "安心桌面通话助手：已开启（连接中）"
                        },
                    summary =
                        when {
                            !state.wxHelperOn ->
                                "微信语音/视频、收款码、付款码、扫一扫，以及联系人/家人里选「打视频」拨电话时自动点「视频通话」共用；点这里去系统无障碍开启「安心桌面通话助手」"
                            !state.wxHelperConnected ->
                                "系统开关还开着，服务正在自动重连（刚开机或刚更新后稍等片刻即可，无需反复开关）· 最近成功拨出：$wxLastSuccessText"
                            else -> "微信 $wxVersionText · 最近成功拨出：$wxLastSuccessText · 点这里去系统无障碍设置"
                        },
                    onClick = {
                        state.wxHelperOn =
                            WeChatCallLauncher.isAccessibilityEnabledInSettings(state.context)
                        state.wxHelperConnected =
                            WeChatCallLauncher.isAccessibilityConnected(state.context)
                        WeChatCallLauncher.openAccessibilitySettings(state.context)
                    },
                )
                // v0.8.0：自检（只读不点、不拨出）：检测服务、微信版本与能否读取微信界面
                shown = true
            }
            if (search.rowVisible(K.WX_PROBE, state.allCall)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "安心桌面通话助手自检",
                    summary = "检查无障碍服务、微信版本与能否读取微信界面；只读不点按钮、不拨出，结束后自动返回并显示结果",
                    onClick = {
                        val connected =
                            try {
                                WeChatCallLauncher.isAccessibilityConnected(state.context)
                            } catch (_: Throwable) {
                                false
                            }
                        state.wxHelperOn =
                            try {
                                WeChatCallLauncher.isAccessibilityEnabledInSettings(state.context)
                            } catch (_: Throwable) {
                                connected
                            }
                        state.wxHelperConnected = connected
                        when {
                            !connected -> state.showWxProbeNotReady = true
                            !WeChatCallLauncher.isWeChatInstalled(state.context) ->
                                elderToast(state.context, "还没有安装微信，请先安装微信")
                            else -> state.showWxProbeConfirm = true
                        }
                    },
                )
                shown = true
            }
            if (
                state.wxHelperOn &&
                    (search.rowVisible(K.WX_AUTO_ANSWER, state.allCall) ||
                        search.rowVisible(K.WX_DISABLE, state.allCall))
            ) {
                if (search.rowVisible(K.WX_AUTO_ANSWER, state.allCall)) {
                    if (shown) SectionDivider()
                    Row(
                        modifier =
                            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "微信来电自动接听",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SettingsInk,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                if (state.wxAutoAnswer) "已开启：子女打微信语音/视频过来会自动接听；只认「管理家人」里的微信备注名/姓名"
                                else "未开启（默认）：来电仍需老人自己点绿色接听键；开启后只自动接听家人来电",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = SettingsSubInk,
                            )
                        }
                        Spacer(Modifier.padding(start = 8.dp))
                        AppButton(
                            text = if (state.wxAutoAnswer) "关闭" else "开启",
                            onClick = {
                                val next = !state.wxAutoAnswer
                                state.prefs.wxAutoAnswer = next
                                WeChatCallAccessibilityService.instance?.setAutoAnswer(next)
                                state.wxAutoAnswer = next
                                elderToast(
                                    state.context,
                                    if (next) "已开启自动接听（需保持「安心桌面通话助手」开启）" else "已关闭自动接听，来电恢复手动接听",
                                )
                            },
                        )
                    }
                    shown = true
                }
                if (search.rowVisible(K.WX_DISABLE, state.allCall)) {
                    if (shown) SectionDivider()
                    ActionRow(
                        title = "关闭安心桌面通话助手",
                        summary = "跳到系统无障碍设置，将「安心桌面通话助手」开关关闭即可",
                        onClick = { WeChatCallLauncher.openAccessibilitySettings(state.context) },
                    )

                    shown = true
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** v1.1.3：拆出的「远程看护」分组（短信报平安 / 找手机）。 */
@Composable
internal fun ElderSettingsRemoteSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_REMOTE, search.active))
        return
    if (!state.sRemote) return
    // v1.4.8：每日自动报平安——开关与时间直接读写偏好，改动即重排闹钟
    val autoPrefs = remember { ElderPrefs(state.context) }
    var autoEnabled by remember { mutableStateOf(autoPrefs.autoCheckInEnabled) }
    var autoTime by remember { mutableStateOf(autoPrefs.autoCheckInTime) }
    // v1.4.9：微信通知（WxPusher 双通道）——开关与令牌状态
    var wxEnabled by remember { mutableStateOf(autoPrefs.wxNotifyEnabled) }
    var wxSptSet by remember { mutableStateOf(ElderWxPusher.isValidSpt(autoPrefs.wxPusherSpt)) }
    // —— 远程看护（v0.12.0：短信报平安 / 找手机） ——
    Text("远程看护", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            if (search.rowVisible(K.REMOTE_SMS, state.allRemote)) {
                ActionRow(
                    title = if (state.remoteSms) "短信报平安 / 找手机：已开启" else "短信报平安 / 找手机：未开启",
                    summary =
                        when {
                            state.remoteSms && state.smsGranted && state.notificationAccess ->
                                "家人发「报平安」自动回复电量、吃药确认与当前位置（不附家庭住址），天气开启时附明天降温/高温提醒${if (!state.locationGranted) "；定位未授权，暂无法附位置" else ""}；发「找手机」响铃亮屏。只认家人号码"
                            state.remoteSms ->
                                "已打开，但还缺${if (!state.smsGranted) "短信权限" else ""}${if (!state.smsGranted && !state.notificationAccess) "和" else ""}${if (!state.notificationAccess) "通知使用权" else ""}，点这里补齐${if (!state.locationGranted) "；定位权限可选，用于报平安附当前位置" else ""}"
                            else -> "家人发短信「报平安」自动回复电量、吃药情况与当前位置（不附住址）；发「找手机」响铃。需短信权限与通知使用权，默认关闭"
                        },
                            onClick = {
                        state.notificationAccess =
                            ElderRemoteSms.hasNotificationAccess(state.context)
                        state.showRemoteSms = true
                    },
                )
                // v1.4.8：每日自动报平安——开关与发送时间
                if (search.rowVisible(K.AUTO_CHECK_IN, state.allRemote)) {
                    SectionDivider()
                    ActionRow(
                        title = if (autoEnabled) "每日自动报平安：已开启" else "每日自动报平安：未开启",
                        summary = if (autoEnabled) {
                            "每天 $autoTime 自动给「紧急短信接收人」发报平安（电量、吃药、当前位置、天气提醒），不用家人主动问；重启 / 改时间后自动重排"
                        } else {
                            "开启后每天固定时间自动给家人发报平安，不用家人每天问「今天怎么样」；接收人与紧急短信接收人共用，需短信权限"
                        },
                        onClick = {
                            val next = !autoEnabled
                            autoPrefs.autoCheckInEnabled = next
                            autoEnabled = next
                            if (next) {
                                ElderAutoCheckIn.scheduleNext(state.context)
                                elderToast(state.context, "已开启，每天 $autoTime 自动发报平安")
                            } else {
                                ElderAutoCheckIn.cancel(state.context)
                                elderToast(state.context, "已关闭每日自动报平安")
                            }
                        },
                    )
                    if (autoEnabled) {
                        ActionRow(
                            title = "自动报平安发送时间：$autoTime",
                            summary = "点击修改每天自动发送的时间（24 小时制）",
                            onClick = { state.showAutoCheckInTime = true },
                        )
                    }
                }
            }
            // v1.4.9：微信通知（WxPusher 双通道）——报平安优先微信，求助短信照发外加微信推送
            if (search.rowVisible(K.WX_NOTIFY, state.allRemote)) {
                SectionDivider()
                ActionRow(
                    title = if (wxEnabled) "微信通知：已开启" else "微信通知：未开启",
                    summary = if (wxEnabled) {
                        "报平安 / 每日自动报平安优先发微信（家人必看、省短信费），发不出去自动回落短信；紧急求助短信照发，同时尽力推一条微信。开启时报平安正文（含位置）会经 WxPusher 服务器中转"
                    } else {
                        "开启后报平安和求助除了短信，还会推送到家人微信（免费、不容易漏看）。需家人在 WxPusher App 里复制自己的推送令牌（SPT）填到下面；默认关闭"
                    },
                    onClick = {
                        val next = !wxEnabled
                        if (next && !wxSptSet) {
                            state.showWxSpt = true
                            elderToast(state.context, "先设置微信推送令牌（SPT）再开启")
                        } else {
                            autoPrefs.wxNotifyEnabled = next
                            wxEnabled = next
                            elderToast(
                                state.context,
                                if (next) "已开启微信通知：报平安优先发微信，失败自动回落短信" else "已关闭微信通知，全部走短信",
                            )
                        }
                    },
                )
                if (wxEnabled) {
                    ActionRow(
                        title = if (wxSptSet) "微信推送令牌（SPT）：已设置" else "微信推送令牌（SPT）：未设置",
                        summary = "家人在 WxPusher App「我的 → SPT」复制令牌，点这里粘贴；发送测试可验证是否配置成功",
                        onClick = { state.showWxSpt = true },
                    )
                    ActionRow(
                        title = "发送测试微信",
                        summary = "给家人微信推一条测试消息，验证令牌与接收渠道；失败时短信兜底不受影响",
                        onClick = {
                            elderToast(state.context, "正在发送测试消息…")
                            ElderWxPusher.sendAsync(
                                state.context,
                                "【安心桌面】微信通知测试成功：报平安和紧急求助会先推送到这里；推送不成功时会自动回落短信。",
                                "微信通知测试",
                            ) { ok ->
                                elderToast(
                                    state.context,
                                    if (ok) "测试消息已受理，请在家人的微信 / WxPusher 里确认收到"
                                    else "测试消息未受理：请检查令牌（SPT）和网络；短信兜底不受影响",
                                )
                            }
                        },
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}
