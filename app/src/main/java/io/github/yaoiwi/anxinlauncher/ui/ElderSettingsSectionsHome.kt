package io.github.yaoiwi.anxinlauncher.ui

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderAutoTimeSpeech
import io.github.yaoiwi.anxinlauncher.ElderHomeActivity
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import io.github.yaoiwi.anxinlauncher.ElderSettingsKeywords as K
import io.github.yaoiwi.anxinlauncher.ElderSettingsTabs
import io.github.yaoiwi.anxinlauncher.ElderSpeech
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v1.1.3：子女设置页前半部分分组（常用 / 桌面 / 磁贴 / 家人 / 信息卡 / 吃药 / 长辈辅助）。
 *
 * 只做「从 ElderSettingsScreen 整块搬出」的机械重构：状态统一从 [ElderSettingsState] 读写；
 * 显示条件（当前 Tab 与搜索过滤）在各自函数开头判断，卡片文案与交互与拆分前逐字一致。
 */
/** v1.1.3：从 ElderSettingsScreen 拆出的「常用设置」分组（家属配置清单 / 权限管理 / 保活 / 磁贴）。 */
@Composable
internal fun ElderSettingsCommonSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_COMMON, search.active))
        return
    if (!state.sCommon) return
    Text("常用设置", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            var shown = false
            if (search.rowVisible(K.HEALTH, state.allCommon)) {
                val preview = state.buildCurrentChecklist()
                ActionRow(
                    title = "家属配置清单",
                    summary = preview.summaryLine + "（必要：联系人与打电话；已完成项自动收起）",
                    onClick = { state.openHealthCheck() },
                )
                shown = true
            }
            if (search.rowVisible(K.PERMISSIONS, state.allCommon)) {
                if (shown) SectionDivider()
                ActionRow(
                    title =
                        "权限管理（已允许 ${state.permissionStatus.values.count { it }}/${state.permissionItems.size} 项）",
                    summary = "首次使用集中列出的全部权限都在这里；可单独允许或到系统设置里关闭",
                    onClick = { state.showPermissionGuide = true },
                )
                shown = true
            }
            if (search.rowVisible(K.SELF_CHECK, state.allCommon)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "一键自检",
                    summary = "紧急求助 / 报平安 / 自动报平安三条短信链路的开关、权限、接收人与短信内容预览；只检查不发送",
                    onClick = { state.showSelfCheck = true },
                )
                shown = true
            }
            if (search.rowVisible(K.KEEP_ALIVE, state.allCommon)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "保持运行（保活检查）",
                    summary = ElderKeepAlive.summary(state.keepAliveStatus),
                    onClick = {
                        state.keepAliveStatus = ElderKeepAlive.status(state.context)
                        state.showKeepAlive = true
                    },
                )
                shown = true
            }
            if (search.rowVisible(K.TILES, state.allCommon)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "管理桌面磁贴",
                    summary = "当前 ${state.tiles.size} 张，可不限数量添加、改名、删除、调顺序",
                    onClick = { state.showTiles = true },
                )
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** v1.1.3：拆出的「桌面」分组（设为默认桌面 / 预览 / 返回系统桌面 / 锁定布局）。 */
@Composable
internal fun ElderSettingsDesktopSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_DESKTOP, search.active))
        return
    if (!state.sDesktop) return
    Text("桌面", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            var shown = false
            if (search.rowVisible(K.DEFAULT_HOME, state.allDesktop)) {
                ActionRow(
                    title = "设为默认桌面",
                    summary = "设为系统默认桌面后，按 Home 键就进入长辈桌面",
                    onClick = { openDefaultHomeSettings(state.context, state.roleLauncher) },
                )
                shown = true
            }
            if (search.rowVisible(K.PREVIEW_HOME, state.allDesktop)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "预览长辈桌面",
                    summary = "先看看长辈看到的界面长什么样",
                    onClick = {
                        state.context.startActivity(
                            Intent(state.context, ElderHomeActivity::class.java)
                        )
                    },
                )
                shown = true
            }
            if (search.rowVisible(K.RETURN_SYSTEM, state.allDesktop)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "返回系统桌面",
                    summary = "临时切回手机原来的桌面；该出口放在这里，避免老人首屏误触离开（设了 PIN 时需先验证）",
                    onClick = {
                        if (state.prefs.needsGate()) state.showExitPin = true
                        else returnToOriginalLauncher(state.context)
                    },
                )
                shown = true
            }
            // v0.13.0：锁定桌面布局（防老人长按误改卡片）
            if (search.rowVisible(K.LOCK_LAYOUT, state.allDesktop)) {
                if (shown) SectionDivider()
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "锁定桌面布局",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (state.lockLayout) "已锁定：桌面长按卡片不再进入编辑，老人不会误删或改乱卡片；要调整请先在这里关闭"
                            else "未锁定（默认）：桌面长按卡片可编辑；开启后长按只提示「桌面已锁定」，防老人误改",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    AppButton(
                        text = if (state.lockLayout) "关闭" else "开启",
                        onClick = {
                            val next = !state.lockLayout
                            state.prefs.lockHomeLayout = next
                            state.lockLayout = next
                            elderToast(
                                state.context,
                                if (next) "已锁定桌面：长按卡片不会进入编辑；要改卡片请回到这里关闭" else "已解锁桌面：回到桌面长按卡片可以编辑了",
                            )
                        },
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** v1.1.3：拆出的「桌面磁贴」分组。 */
@Composable
internal fun ElderSettingsTilesSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_TILES, search.active))
        return
    if (!state.sTiles) return
    Text("桌面磁贴", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            if (search.rowVisible(K.TILES, state.allTiles)) {
                ActionRow(
                    title = "管理桌面磁贴",
                    summary = "当前 ${state.tiles.size} 张，可不限数量添加、改名、删除、调顺序；桌面可上下滑动，首页长按卡片也能直接编辑",
                    onClick = { state.showTiles = true },
                )
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** v1.1.3：拆出的「家人」分组。 */
@Composable
internal fun ElderSettingsFamilySection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_FAMILY, search.active))
        return
    if (!state.sFamily) return
    Text("家人", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            if (search.rowVisible(K.FAMILY, state.allFamily)) {
                ActionRow(
                    title = "管理家人",
                    summary =
                        if (state.familyCount == 0) {
                            "还没有添加。添加后桌面「家人」磁贴、紧急求助页都能直接点，人数不限"
                        } else {
                            "已添加 ${state.familyCount} 位（人数不限）；点家人头像可换照片，不需要通讯录权限"
                        },
                    onClick = { state.showFamily = true },
                )
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** v1.1.3：拆出的「紧急信息卡」分组。 */
@Composable
internal fun ElderSettingsInfoSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_INFO, search.active)) return
    if (!state.sInfo) return
    Text("紧急信息卡", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            if (search.rowVisible(K.INFO_CARD, state.allInfo)) {
                ActionRow(
                    title =
                        if (io.github.yaoiwi.anxinlauncher.ElderInfoCards.isEmpty(state.infoCard))
                            "填写紧急信息卡"
                        else "编辑紧急信息卡（已填写）",
                    summary = "大字住址、血型、病史、过敏、常用药；住址支持一键导航回家。" + "桌面添加「信息卡」磁贴即可点开，紧急求助页也会出现入口",
                    onClick = { state.showInfoCardEdit = true },
                )
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** v1.1.3：拆出的「吃药提醒」分组。 */
@Composable
internal fun ElderSettingsMedsSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_MEDS, search.active)) return
    if (!state.sMeds) return
    Text("吃药提醒", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            if (search.rowVisible(K.MEDS, state.allMeds)) {
                ActionRow(
                    title = if (state.medsCount == 0) "设置吃药提醒" else "管理吃药提醒（已设 ${state.medsCount} 种）",
                    summary = "每天定时在锁屏上全屏大字提醒，老人点「已服用」即可；可选药盒照片（“照着这盒吃”）",
                    onClick = { state.showMeds = true },
                )
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** v1.1.3：拆出的「长辈辅助」分组（权限 / 保活 / 未接来电 / SOS 短信 / 提醒 / 勿扰 / 语音引擎 / 日志）。 */
@Composable
internal fun ElderSettingsAuxSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_AUX, search.active)) return
    if (!state.sAux) return
    // —— 长辈辅助（v0.5.0）——
    Text("长辈辅助", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            var shown = false
            if (search.rowVisible(K.PERMISSIONS, state.allAux)) {
                if (shown) SectionDivider()
                ActionRow(
                    title =
                        "权限管理（已允许 ${state.permissionStatus.values.count { it }}/${state.permissionItems.size} 项）",
                    summary = "首次使用集中列出的全部权限都在这里；可单独允许或到系统设置里关闭",
                    onClick = { state.showPermissionGuide = true },
                )
                shown = true
            }
            if (search.rowVisible(K.CARE_CHECKLIST, state.allAux)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "适老化系统设置清单",
                    summary =
                        io.github.yaoiwi.anxinlauncher.ElderCareChecklist.summary(
                            state.elderCareChecklistDone,
                        ) + "：触控时长、字体音量、防误装与微信关怀模式，逐项跳转并勾选",
                    onClick = { state.showCareChecklist = true },
                )
                shown = true
            }
            if (search.rowVisible(K.KEEP_ALIVE, state.allAux)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "保持运行（保活检查）",
                    summary = ElderKeepAlive.summary(state.keepAliveStatus),
                    onClick = {
                        state.keepAliveStatus = ElderKeepAlive.status(state.context)
                        state.showKeepAlive = true
                    },
                )
                shown = true
            }
            if (search.rowVisible(K.MISSED, state.allAux)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = if (state.callLogGranted) "未接来电提醒：已就绪" else "未接来电提醒：点此授权",
                    summary = "授权后可在「管理桌面磁贴」加「未接来电」卡；只提示真正没接、没回拨的电话，已接电话不显示，点一下直接回拨",
                    onClick = {
                        if (!state.callLogGranted)
                            state.callLogPermissionLauncher.launch(
                                android.Manifest.permission.READ_CALL_LOG
                            )
                        else elderToast(state.context, "已授权，去「管理桌面磁贴」添加「未接来电」卡片吧")
                    },
                )
                shown = true
            }
            if (search.rowVisible(K.SOS_SMS, state.allAux)) {
                if (shown) SectionDivider()
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "紧急求助自动短信",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            when {
                                state.sosAutoSms && !state.smsGranted ->
                                    "已开启但「发送短信」权限未允许（可能被系统收回）！短信发不出，请点右侧重新授权"
                                state.sosAutoSms ->
                                    "已开启：长按 2 秒进紧急求助时，自动给指定最多 3 位家人发求助短信并附位置（无定位附住址）"
                                else -> "未开启（默认）：仅打开紧急求助拨号页；开启需授权短信与粗略定位"
                            },
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color =
                                if (state.sosAutoSms && !state.smsGranted)
                                    MiuixTheme.colorScheme.error
                                else SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    AppButton(
                        text = if (state.sosAutoSms) "关闭" else "开启",
                        onClick = {
                            if (state.sosAutoSms) {
                                state.prefs.sosAutoSms = false
                                state.sosAutoSms = false
                                elderToast(state.context, "已关闭紧急求助自动短信")
                            } else {
                                state.sosPermissionLauncher.launch(
                                    arrayOf(
                                        android.Manifest.permission.SEND_SMS,
                                        android.Manifest.permission.ACCESS_COARSE_LOCATION,
                                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                                    )
                                )
                            }
                        },
                    )
                }
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "紧急求助自动免提拨号",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (state.sosAutoCall)
                                "已开启：进紧急求助页 5 秒内可取消，之后自动免提拨打首位家人"
                            else "未开启：仅显示家人拨号列表，由长辈手动拨打",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    AppButton(
                        text = if (state.sosAutoCall) "关闭" else "开启",
                        onClick = {
                            state.prefs.sosAutoCall = !state.sosAutoCall
                            state.sosAutoCall = !state.sosAutoCall
                            elderToast(
                                state.context,
                                if (state.sosAutoCall) "已开启自动免提拨号" else "已关闭自动免提拨号",
                            )
                        },
                    )
                }
                ActionRow(
                    title =
                        if (state.sosAutoSms && !state.smsGranted) "紧急短信接收人（注意：短信权限缺失）"
                        else "紧急短信接收人",
                    summary =
                        run {
                            val t = state.sosRecipientsTick
                            val _unused = t
                            try {
                                io.github.yaoiwi.anxinlauncher.ElderSosSms.recipientSummary(
                                    state.familyStore.load(),
                                    state.sosRecipientIds,
                                )
                            } catch (_: Throwable) {
                                "点这里选择最多 3 位接收求助短信的家人"
                            }
                        },
                    onClick = { state.showSosRecipients = true },
                )
                // v1.2.0：服药日报开关——每天 20 点后回桌面时给紧急短信接收人发一条当日服药统计
                AuxSwitchRow(
                    title = "服药日报给家人",
                    onText = "已开启：每天 20 点后回桌面时，给紧急短信接收人发一条「今日服药 N 次已服 M 次」",
                    offText = "未开启（默认）：不发服药报告",
                    enabled = state.medReportEnabled,
                    onToggle = {
                        state.prefs.medReportEnabled = !state.medReportEnabled
                        state.medReportEnabled = state.prefs.medReportEnabled
                        elderToast(
                            state.context,
                            if (state.medReportEnabled) "已开启服药日报" else "已关闭服药日报",
                        )
                    },
                )
                // v1.3.0：铃声静音保护——铃声为 0 时桌面提示一键调大
                AuxSwitchRow(
                    title = "铃声静音提醒",
                    onText = "已开启：来电铃声被调成静音时，桌面显示红条提示并一键调大，防漏接电话与提醒",
                    offText = "未开启：铃声静音时桌面不提示",
                    enabled = state.ringSilentGuardEnabled,
                    onToggle = {
                        state.prefs.ringSilentGuardEnabled = !state.ringSilentGuardEnabled
                        state.ringSilentGuardEnabled = state.prefs.ringSilentGuardEnabled
                        elderToast(
                            state.context,
                            if (state.ringSilentGuardEnabled) "已开启铃声静音提醒" else "已关闭铃声静音提醒",
                        )
                    },
                )
                // v1.3.0：家人新短信大字提醒（默认关，需通知使用权，只计数不存正文）
                AuxSwitchRow(
                    title = "家人新短信提醒",
                    onText = "已开启：收到家人短信时桌面大字提示条数，点一下打开系统短信查看；不保存正文、不朗读、不联网",
                    offText = "未开启（默认）：家人新短信只在系统短信里提示（需先授予通知使用权）",
                    enabled = state.familySmsAlertEnabled,
                    onToggle = {
                        val next = !state.familySmsAlertEnabled
                        state.prefs.familySmsAlertEnabled = next
                        state.familySmsAlertEnabled = next
                        if (!next) state.prefs.familySmsUnread = 0
                        elderToast(
                            state.context,
                            if (next) {
                                if (state.notificationAccess) "已开启家人新短信提醒"
                                else "已开启，还需到系统设置授予通知使用权才会提示"
                            } else "已关闭家人新短信提醒",
                        )
                    },
                )
                // v1.3.0：白天整点自动报时（默认关）
                AuxSwitchRow(
                    title = "白天整点自动报时",
                    onText = "已开启：每天 07:00-21:00 整点语音报时一次（含农历），夜间自动静默",
                    offText = "未开启（默认）：只在点桌面「语音报时」磁贴时播报",
                    enabled = state.autoTimeSpeechEnabled,
                    onToggle = {
                        val next = !state.autoTimeSpeechEnabled
                        state.prefs.autoTimeSpeechEnabled = next
                        state.autoTimeSpeechEnabled = next
                        if (next) ElderAutoTimeSpeech.scheduleNext(state.context)
                        else ElderAutoTimeSpeech.cancel(state.context)
                        elderToast(
                            state.context,
                            if (next) "已开启白天整点自动报时" else "已关闭白天整点自动报时",
                        )
                    },
                )
                shown = true
            }
            if (search.rowVisible(K.REMINDERS, state.allAux)) {
                if (shown) SectionDivider()
                ActionRow(
                    title =
                        if (state.remindersCount == 0) "通用提醒（复诊 / 缴费 / 生日）"
                        else "管理通用提醒（已设 ${state.remindersCount} 条）",
                    summary = "按仅一次 / 每天 / 每月 / 每年重复，到点锁屏全屏大字提醒；与吃药提醒相互独立",
                    onClick = { state.showReminders = true },
                )
                shown = true
            }
            if (search.rowVisible(K.REPEAT_RING, state.allAux)) {
                if (shown) SectionDivider()
                // v0.9.0：提醒未确认重复响铃（吃药与日程共用）
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "提醒没确认就重复响铃",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (state.repeatUnconfirmed)
                                "已开启：吃药 / 日程响铃后，没点「已服用」或「知道了」就每 10 分钟再响一次，最多 3 次"
                            else "未开启：每项提醒只响一次，错过后只在桌面顶部提示",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    AppButton(
                        text = if (state.repeatUnconfirmed) "关闭" else "开启",
                        onClick = {
                            val next = !state.repeatUnconfirmed
                            state.prefs.repeatUnconfirmed = next
                            state.repeatUnconfirmed = next
                            elderToast(
                                state.context,
                                if (next) "已开启：提醒未确认会每 10 分钟再响，最多 3 次" else "已关闭：提醒只响一次",
                            )
                        },
                    )
                }
                shown = true
            }
            if (search.rowVisible(K.SPEAK_REMINDERS, state.allAux)) {
                if (shown) SectionDivider()
                // v0.12.0：提醒到点语音播报（吃药 / 日程共用）
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "提醒到点语音播报",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (state.speakReminders) "已开启：吃药 / 日程提醒弹出时朗读「该吃药了，请服用：降压药」或「日程提醒：复诊」"
                            else "未开启：提醒只显示全屏大字，不朗读",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    AppButton(
                        text = if (state.speakReminders) "关闭" else "开启",
                        onClick = {
                            val next = !state.speakReminders
                            state.prefs.speakReminders = next
                            state.speakReminders = next
                            elderToast(state.context, if (next) "已开启提醒语音播报" else "已关闭提醒语音播报")
                        },
                    )
                }
                shown = true
            }
            if (search.rowVisible(K.QUIET_HOURS, state.allAux)) {
                if (shown) SectionDivider()
                // v0.12.0：夜间勿扰（22:00–07:00 推迟到早上 7:00）
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "夜间勿扰（22:00–07:00）",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            io.github.yaoiwi.anxinlauncher.ElderQuietHours.summary(
                                state.quietHours
                            ),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    AppButton(
                        text = if (state.quietHours) "关闭" else "开启",
                        onClick = {
                            val next = !state.quietHours
                            state.prefs.quietHours = next
                            state.quietHours = next
                            elderToast(
                                state.context,
                                if (next) "已开启夜间勿扰：夜里提醒推迟到早上 7:00" else "已关闭夜间勿扰：夜里提醒照常响铃",
                            )
                        },
                    )
                }
                shown = true
            }
            if (search.rowVisible(K.VOICE_ENGINE, state.allAux)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "语音播报引擎（提醒 / 来电播报）",
                    summary = ElderSpeech.diagnose(state.context),
                    onClick = { state.showVoiceEngine = true },
                )
                shown = true
            }
            if (search.rowVisible(K.LOG, state.allAux)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "运行日志（手机型号 / 微信版本 / 自动拨打步骤）",
                    summary = "点微信语音 / 视频磁贴后卡住或退出时，可在这里查看、复制日志发给子女排查；只存本机、不上传",
                    onClick = { state.showLog = true },
                )

                shown = true
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** 长辈辅助区统一的两态开关行（v1.3.0 抽公共样式，避免四组开关重复样板） */
@Composable
private fun AuxSwitchRow(
    title: String,
    onText: String,
    offText: String,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = SettingsInk,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                if (enabled) onText else offText,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = SettingsSubInk,
            )
        }
        Spacer(Modifier.padding(start = 8.dp))
        AppButton(text = if (enabled) "关闭" else "开启", onClick = onToggle)
    }
}
