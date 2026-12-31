package io.github.yaoiwi.anxinlauncher.ui

import android.os.Build
import androidx.compose.runtime.Composable
import io.github.yaoiwi.anxinlauncher.ElderAutoCheckIn
import io.github.yaoiwi.anxinlauncher.ElderBackup
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import io.github.yaoiwi.anxinlauncher.ElderMedAlarm
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderReminderAlarm
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.ElderSpeech
import io.github.yaoiwi.anxinlauncher.ElderTileStore
import io.github.yaoiwi.anxinlauncher.FamilyAvatars
import io.github.yaoiwi.anxinlauncher.WeChatCallAccessibilityService
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v1.1.3：从 ElderSettingsScreen 拆出的「全部设置弹窗」渲染入口。
 *
 * 只负责按 [ElderSettingsState] 里的弹窗开关显示对应弹窗并回调状态；备份导入真正执行恢复逻辑的闭包 仍在本文件（与拆分前一致，只是状态改为从 state 读写）。
 *
 * 同时修正此处原有的结构错误：`showSosRecipients`（紧急短信接收人）弹窗此前被误嵌在 `showHealthCheck` 的 `familyChecklist?.let`
 * 内，导致单独点「紧急短信接收人」时弹窗不出现； 现已移回与其它弹窗同级。
 */
@Composable
internal fun ElderSettingsDialogs(state: ElderSettingsState, onDarkModeChange: (String) -> Unit) {
    // v0.13.0：备份口令加密导出 / 加密信封导入
    if (state.showExportDialog) {
        ElderBackupExportDialog(
            onExport = { pwd ->
                state.showExportDialog = false
                state.exportPassword = pwd
                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
                state.exportLauncher.launch("安心桌面备份-$stamp.json")
            },
            onDismiss = { state.showExportDialog = false },
        )
    }
    state.pendingEncryptedText?.let { encText ->
        ElderBackupImportPasswordDialog(
            onDecrypt = { pwd ->
                val data =
                    try {
                        ElderBackup.parseEncrypted(encText, pwd)
                    } catch (_: Throwable) {
                        null
                    }
                if (data != null) {
                    state.pendingEncryptedText = null
                    state.pendingImport = data
                    true
                } else false
            },
            onDismiss = { state.pendingEncryptedText = null },
        )
    }
    if (state.showPinEdit) {
        ElderPinEditDialog(
            onSaved = {
                state.pinEnabled = true
                state.pinHintSaved = state.prefs.pinHint
                elderToast(state.context, "PIN 已保存并开启保护")
            },
            onDismiss = { state.showPinEdit = false },
        )
    }
    // v0.9.0：返回系统桌面前的 PIN 验证（防老人误触离开桌面）
    if (state.showExitPin) {
        ElderPinVerifyDialog(
            title = "返回系统桌面需验证子女密码",
            hintText = "输入 PIN 后点「确认」返回系统桌面",
            onVerified = {
                state.showExitPin = false
                returnToOriginalLauncher(state.context)
            },
            onDismiss = { state.showExitPin = false },
        )
    }
    if (state.showTiles) {
        ElderTilesDialog(
            initialTiles = state.tiles,
            initialLabels = state.tileLabels,
            initialColors = state.tileColors,
            onSave = { newTiles, newLabels, newColors ->
                val saved =
                    try {
                        ElderTileStore(state.context).save(newTiles, newLabels, newColors)
                    } catch (_: Throwable) {
                        ElderTileStore.Snapshot(newTiles, newLabels, newColors)
                    }
                state.tiles = saved.tiles
                state.tileLabels = saved.labels
                state.tileColors = saved.colors
                elderToast(state.context, "卡片已保存，回到长辈桌面即生效")
            },
            onDismiss = { state.showTiles = false },
        )
    }
    if (state.showFamily) {
        ElderFamilyDialog(
            onDismiss = { state.showFamily = false },
            onCountChanged = { state.familyCount = it },
        )
    }
    if (state.showInfoCardEdit) {
        ElderInfoCardDialog(
            initial = state.infoCard,
            onSave = {
                state.infoCard = state.infoCardStore.save(it)
                elderToast(state.context, "信息卡已保存")
            },
            onDismiss = { state.showInfoCardEdit = false },
        )
    }
    if (state.showMeds) {
        ElderMedsDialog(
            onChanged = { state.medsCount = it.size },
            onDismiss = { state.showMeds = false },
        )
    }
    if (state.showReminders) {
        ElderRemindersDialog(
            initial = state.remindersStore.load(),
            onSave = { list ->
                val saved = state.remindersStore.save(list)
                state.remindersCount = saved.size
                ElderReminderAlarm.scheduleNext(state.context)
                elderToast(state.context, "通用提醒已保存（${saved.size} 条）")
            },
            onDismiss = { state.showReminders = false },
        )
    }
    if (state.showCareChecklist) {
        ElderCareChecklistDialog(
            doneRaw = state.elderCareChecklistDone,
            onDoneChange = { raw ->
                state.prefs.elderCareChecklistDone = raw
                state.elderCareChecklistDone = raw
            },
            onDismiss = { state.showCareChecklist = false },
        )
    }
    if (state.showSosRecipients) {
        ElderSosRecipientsDialog(
            contacts =
                try {
                    state.familyStore.load()
                } catch (_: Throwable) {
                    emptyList()
                },
            initialSelectedRaw = state.sosRecipientIds,
            onSave = { raw ->
                state.prefs.sosRecipientIds = raw
                state.sosRecipientIds = state.prefs.sosRecipientIds
                state.sosRecipientsTick++
                state.showSosRecipients = false
                elderToast(state.context, "已保存紧急短信接收人")
            },
            onDismiss = { state.showSosRecipients = false },
        )
    }

    // v0.15.0：家属配置清单弹窗（只列缺项，已完成折叠）
    if (state.showHealthCheck) {
        state.familyChecklist?.let { checklist ->
            ElderFamilyChecklistDialog(
                checklist = checklist,
                onAction = { key ->
                    state.showHealthCheck = false
                    when (key) {
                        "contacts" -> state.showFamily = true
                        "dial",
                        "permissions" -> state.showPermissionGuide = true
                        "defaultHome" -> openDefaultHomeSettings(state.context, state.roleLauncher)
                        "keepalive" -> {
                            state.keepAliveStatus = ElderKeepAlive.status(state.context)
                            state.showKeepAlive = true
                        }
                        "accessibility" ->
                            WeChatCallLauncher.openAccessibilitySettings(state.context)
                        "sosSms" ->
                            state.sosPermRepairLauncher.launch(android.Manifest.permission.SEND_SMS)
                        "backup" -> {
                            state.exportPassword = null
                            val stamp =
                                SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault())
                                    .format(Date())
                            state.exportLauncher.launch("安心桌面备份-$stamp.json")
                        }
                        "pin" -> state.showPinEdit = true
                        "wizard" -> state.showWizard = true
                        else -> {}
                    }
                },
                onDismiss = {
                    state.showHealthCheck = false
                    state.wxHelperOn =
                        WeChatCallLauncher.isAccessibilityEnabledInSettings(state.context)
                    state.wxHelperConnected =
                        WeChatCallLauncher.isAccessibilityConnected(state.context)
                    state.keepAliveStatus = ElderKeepAlive.status(state.context)
                    state.weatherTick = state.weatherTick + 1
                },
            )
        }
    }
    if (state.showWeatherSettings) {
        ElderWeatherSettingsDialog(
            onChanged = { state.weatherTick = state.weatherTick + 1 },
            onDismiss = {
                state.showWeatherSettings = false
                state.weatherTick = state.weatherTick + 1
            },
        )
    }
    if (state.showKeepAlive) {
        ElderKeepAliveDialog(
            status = state.keepAliveStatus,
            onOpenDefaultHome = { openDefaultHomeSettings(state.context, state.roleLauncher) },
            onIgnoreBattery = {
                if (!ElderKeepAlive.requestIgnoreBatteryOptimization(state.context)) {
                    elderToast(state.context, "打不开电池优化页面，请到系统设置 → 电池 → 电池优化里把「安心桌面」设为「不限制」")
                }
            },
            onOpenAutoStart = {
                if (!ElderKeepAlive.openAutoStartSettings(state.context)) {
                    elderToast(state.context, "已打开应用信息页，请在里面找「自启动 / 后台管理」允许安心桌面")
                }
            },
            onOpenAppDetails = { ElderKeepAlive.openAppDetails(state.context) },
            onOpenFullScreenSettings = {
                if (!ElderKeepAlive.openFullScreenIntentSettings(state.context)) {
                    elderToast(state.context, "打不开全屏提醒设置页，请到系统设置 → 应用 → 特殊应用权限 → 全屏通知里允许安心桌面")
                }
            },
            onDismiss = { state.showKeepAlive = false },
        )
    }
    if (state.showPermissionGuide) {
        ElderPermissionGuideDialog(
            items = state.permissionItems,
            status = state.permissionStatus,
            specialItems = state.specialItems,
            specialStatus = state.specialStatus,
            onGrantAll = {
                state.permissionLauncher.launch(
                    ElderPermissions.allPermissions(Build.VERSION.SDK_INT)
                )
            },
            onGrantItem = { state.permissionLauncher.launch(arrayOf(it.permission)) },
            onOpenSpecial = { openSpecialPermissionSettings(state.context, it) },
            onOpenAppSettings = { ElderPermissions.openAppSettings(state.context) },
            onDismiss = { state.showPermissionGuide = false },
        )
    }
    // v1.4.8：一键自检（紧急求助 / 报平安 / 自动报平安统一检查，只看不发）
    if (state.showSelfCheck) {
        ElderSelfCheckDialog(
            onOpenPermissions = { state.showPermissionGuide = true },
            onDismiss = { state.showSelfCheck = false },
        )
    }
    // v1.4.8：每日自动报平安的发送时间设置
    if (state.showAutoCheckInTime) {
        ElderAutoCheckInTimeDialog(
            currentTime = try { ElderPrefs(state.context).autoCheckInTime } catch (_: Throwable) { ElderAutoCheckIn.DEFAULT_TIME },
            onSave = { t ->
                try {
                    val prefs = ElderPrefs(state.context)
                    prefs.autoCheckInTime = t
                    if (prefs.autoCheckInEnabled) ElderAutoCheckIn.scheduleNext(state.context)
                    elderToast(state.context, "已保存，每天 $t 自动发报平安")
                } catch (_: Throwable) {
                    elderToast(state.context, "保存失败，请重试")
                }
                state.showAutoCheckInTime = false
            },
            onDismiss = { state.showAutoCheckInTime = false },
        )
    }
    // v1.4.9：微信通知（WxPusher 双通道）SPT 令牌设置
    if (state.showWxSpt) {
        ElderWxSptDialog(
            currentSpt = try { ElderPrefs(state.context).wxPusherSpt } catch (_: Throwable) { "" },
            onSave = { spt ->
                try {
                    ElderPrefs(state.context).wxPusherSpt = spt
                    elderToast(state.context, "微信推送令牌已保存；报平安将优先发微信，失败自动回落短信")
                } catch (_: Throwable) {
                    elderToast(state.context, "保存失败，请重试")
                }
                state.showWxSpt = false
            },
            onDismiss = { state.showWxSpt = false },
        )
    }
    if (state.showVoiceEngine) {
        ElderVoiceEngineDialog(
            diagnosis = ElderSpeech.diagnose(state.context),
            onOpenTtsSettings = {
                openSystemSettings(state.context, "android.settings.TTS_SETTINGS")
            },
            onDismiss = { state.showVoiceEngine = false },
        )
    }
    if (state.showSimPick) {
        ElderSimPickDialog(
            current = state.prefs.preferredSimSlot,
            statusText = io.github.yaoiwi.anxinlauncher.ElderCallSim.status(state.context),
            onPick = { slot ->
                state.prefs.preferredSimSlot = slot
                state.showSimPick = false
                elderToast(
                    state.context,
                    if (slot < 0)
                        "默认电话卡：${io.github.yaoiwi.anxinlauncher.ElderCallSim.status(state.context)}"
                    else
                        "已选卡${slot + 1}；${io.github.yaoiwi.anxinlauncher.ElderCallSim.status(state.context)}",
                )
            },
            onDismiss = { state.showSimPick = false },
        )
    }
    if (state.showLog) {
        ElderLogDialog(onDismiss = { state.showLog = false })
    }
    if (state.showCredits) {
        ElderCreditsDialog(onDismiss = { state.showCredits = false })
    }
    // v1.3.2：关于页长文本弹窗（使用说明 / 更新日志 / 隐私政策）
    state.aboutText?.let { (title, body) ->
        ElderAboutTextDialog(title = title, body = body, onDismiss = { state.aboutText = null })
    }
    if (state.showWizard) {
        ElderSetupWizardDialog(
            permissionItems = state.permissionItems,
            permissionStatus = state.permissionStatus,
            specialItems = state.specialItems,
            specialStatus = state.specialStatus,
            onOpenSpecial = { openSpecialPermissionSettings(state.context, it) },
            keepAliveStatus = state.keepAliveStatus,
            onGrantAllPermissions = {
                state.permissionLauncher.launch(
                    ElderPermissions.allPermissions(Build.VERSION.SDK_INT)
                )
            },
            onGrantPermissionItem = { state.permissionLauncher.launch((arrayOf(it.permission) + it.extraPermissions.toTypedArray())) },
            onOpenDefaultHome = { openDefaultHomeSettings(state.context, state.roleLauncher) },
            onIgnoreBattery = {
                if (!ElderKeepAlive.requestIgnoreBatteryOptimization(state.context)) {
                    elderToast(state.context, "打不开电池优化页面，请到系统设置 → 电池 → 电池优化里把「安心桌面」设为「不限制」")
                }
            },
            onOpenAutoStart = {
                if (!ElderKeepAlive.openAutoStartSettings(state.context)) {
                    elderToast(state.context, "已打开应用信息页，请在里面找「自启动 / 后台管理」允许安心桌面")
                }
            },
            onOpenAppDetails = { ElderKeepAlive.openAppDetails(state.context) },
            onOpenFullScreenSettings = {
                if (!ElderKeepAlive.openFullScreenIntentSettings(state.context)) {
                    elderToast(state.context, "打不开全屏提醒设置页，请到系统设置 → 应用 → 特殊应用权限 → 全屏通知里允许安心桌面")
                }
            },
            onOpenFamily = { state.showFamily = true },
            onOpenTiles = { state.showTiles = true },
            onOpenPin = { state.showPinEdit = true },
            initialStep = state.wizardInitialStep,
            firstRunPermissionsDone = state.prefs.firstRunPromptShown,
            onFinish = {
                state.prefs.setupWizardDone = true
                state.showWizard = false
                elderToast(state.context, "配置完成，祝长辈用得顺手")
            },
            onDismiss = {
                state.prefs.setupWizardDone = true
                state.showWizard = false
            },
        )
    }
    if (state.showRemoteSms) {
        ElderRemoteSmsDialog(
            enabled = state.remoteSms,
            smsGranted = state.smsGranted,
            notificationAccess = state.notificationAccess,
            locationGranted = state.locationGranted,
            onRequestSms = {
                state.remoteSmsPermissionLauncher.launch(android.Manifest.permission.SEND_SMS)
            },
            onOpenNotificationAccess = {
                if (!ElderRemoteSms.openNotificationAccessSettings(state.context)) {
                    elderToast(state.context, "打不开通知使用权页面，请到系统设置 → 通知 → 通知使用权里开启")
                }
            },
            onRequestLocation = {
                state.remoteSmsLocationLauncher.launch(
                    arrayOf(
                        android.Manifest.permission.ACCESS_COARSE_LOCATION,
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                    )
                )
            },
            onEnable = {
                state.prefs.remoteSms = true
                state.remoteSms = true
                elderToast(state.context, "已开启短信报平安 / 找手机，可让家人发一条「报平安」试一下")
            },
            onDisable = {
                state.prefs.remoteSms = false
                state.remoteSms = false
                elderToast(state.context, "已关闭短信报平安 / 找手机")
            },
            onDismiss = {
                state.showRemoteSms = false
                state.notificationAccess = ElderRemoteSms.hasNotificationAccess(state.context)
            },
        )
    }
    state.pendingImport?.let { data ->
        ElderImportConfirmDialog(
            data = data,
            onDismiss = { state.pendingImport = null },
            onConfirm = {
                state.pendingImport = null
                try {
                    // v0.15.35：合并为一次写入（顺序 + 名称 + 配色），避免导入时重复落盘
                    val saved =
                        ElderTileStore(state.context).save(data.tiles, data.labels, data.tileColors)
                    state.tiles = saved.tiles
                    state.tileLabels = saved.labels
                    state.tileColors = data.tileColors
                    // v0.8.0：家人头像一并恢复（坏图/无数据时保留原状，界面回落姓名首字）
                    val restoredFamily =
                        data.family.map { c ->
                            val b64 = data.avatars[c.id]
                            val newFile =
                                if (!b64.isNullOrBlank()) {
                                    try {
                                        FamilyAvatars.restoreFromBase64(state.context, c.id, b64)
                                    } catch (_: Throwable) {
                                        null
                                    }
                                } else null
                            if (newFile != null) {
                                if (c.avatarFile.isNotBlank() && c.avatarFile != newFile) {
                                    FamilyAvatars.delete(state.context, c.avatarFile)
                                }
                                c.copy(avatarFile = newFile)
                            } else c
                        }
                    state.familyStore.save(restoredFamily)
                    state.familyCount = restoredFamily.size
                    state.infoCard = state.infoCardStore.save(data.infoCard)
                    state.medsStore.save(data.meds)
                    state.medsCount = data.meds.size
                    ElderMedAlarm.scheduleNext(state.context)
                    state.remindersStore.save(data.reminders)
                    state.remindersCount = data.reminders.size
                    ElderReminderAlarm.scheduleNext(state.context)
                    state.prefs.sosAutoSms = data.prefs.sosAutoSms && state.smsGranted
                    state.sosAutoSms = state.prefs.sosAutoSms
                    state.prefs.sosRecipientIds = data.prefs.sosRecipientIds
                    state.sosRecipientIds = state.prefs.sosRecipientIds
                    state.sosRecipientsTick++
                    state.prefs.wxAutoAnswer = data.prefs.wxAutoAnswer
                    WeChatCallAccessibilityService.instance?.setAutoAnswer(data.prefs.wxAutoAnswer)
                    state.wxAutoAnswer = data.prefs.wxAutoAnswer
                    state.prefs.fontTier = data.prefs.fontTier
                    state.fontTier = state.prefs.fontTier
                    state.prefs.homeStyle = data.prefs.homeStyle
                    state.homeStyle = state.prefs.homeStyle
                    // v0.15.6：直拨无 CALL_PHONE 权限时 state.prefs 也要落 false，否则下次进来开关又显示开
                    val restoredDirect =
                        data.prefs.directDial &&
                            state.context.checkSelfPermission(
                                android.Manifest.permission.CALL_PHONE
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    state.prefs.directDial = restoredDirect
                    state.directDial = restoredDirect
                    state.prefs.speakReminders = data.prefs.speakReminders
                    state.speakReminders = data.prefs.speakReminders
                    state.prefs.quietHours = data.prefs.quietHours
                    state.quietHours = data.prefs.quietHours
                    state.prefs.returnHomeAfterCall = data.prefs.returnHomeAfterCall
                    state.returnHomeAfterCall = data.prefs.returnHomeAfterCall
                    // v0.15.35：同步恢复此前漏掉的偏好
                    state.prefs.preferredSimSlot = data.prefs.preferredSimSlot
                    state.prefs.announceCaller = data.prefs.announceCaller
                    state.announceCaller = state.prefs.announceCaller
                    state.prefs.warnStranger = data.prefs.warnStranger
                    state.warnStranger = state.prefs.warnStranger
                    state.prefs.repeatUnconfirmed = data.prefs.repeatUnconfirmed
                    state.repeatUnconfirmed = state.prefs.repeatUnconfirmed
                    state.prefs.remoteSms = data.prefs.remoteSms
                    state.remoteSms = state.prefs.remoteSms
                    state.prefs.dualAppChoicesRaw =
                        ElderBackup.sanitizeDualAppChoices(data.prefs.dualAppChoicesRaw)
                    // v1.1.6：恢复 SOS 自动免提与适老化清单完成进度，并同步设置页状态
                    state.prefs.sosAutoCall = data.prefs.sosAutoCall
                    state.sosAutoCall = state.prefs.sosAutoCall
                    // v1.2.0：恢复服药日报开关
                    state.prefs.medReportEnabled = data.prefs.medReportEnabled
                    state.medReportEnabled = state.prefs.medReportEnabled
                    // v1.3.0：恢复铃声静音提醒、家人新短信提醒、白天整点自动报时开关
                    state.prefs.ringSilentGuardEnabled = data.prefs.ringSilentGuardEnabled
                    state.ringSilentGuardEnabled = state.prefs.ringSilentGuardEnabled
                    state.prefs.familySmsAlertEnabled = data.prefs.familySmsAlertEnabled
                    state.familySmsAlertEnabled = state.prefs.familySmsAlertEnabled
                    if (!state.familySmsAlertEnabled) state.prefs.familySmsUnread = 0
                    state.prefs.autoTimeSpeechEnabled = data.prefs.autoTimeSpeechEnabled
                    state.autoTimeSpeechEnabled = state.prefs.autoTimeSpeechEnabled
                    if (state.autoTimeSpeechEnabled) {
                        io.github.yaoiwi.anxinlauncher.ElderAutoTimeSpeech.scheduleNext(state.context)
                    } else {
                        io.github.yaoiwi.anxinlauncher.ElderAutoTimeSpeech.cancel(state.context)
                    }
                    state.prefs.elderCareChecklistDone = data.prefs.elderCareChecklistDone
                    state.elderCareChecklistDone = state.prefs.elderCareChecklistDone
                    state.prefs.lockHomeLayout = data.prefs.lockHomeLayout
                    state.lockLayout = state.prefs.lockHomeLayout
                    state.prefs.tileSizeMode = data.prefs.tileSizeMode
                    state.tileSizeMode = state.prefs.tileSizeMode
                    state.prefs.liveTileRotate = data.prefs.liveTileRotate
                    state.liveTileRotate = state.prefs.liveTileRotate
                    state.prefs.weatherEnabled = data.prefs.weatherEnabled
                    state.prefs.weatherCityCode = data.prefs.weatherCityCode
                    state.prefs.weatherCityName = data.prefs.weatherCityName
                    state.prefs.weatherCityLat = data.prefs.weatherCityLat
                    state.prefs.weatherCityLon = data.prefs.weatherCityLon
                    state.weatherTick = state.weatherTick + 1
                    state.prefs.replaceTileSpanOverrides(data.prefs.tileSpanOverrides)
                    if (data.prefs.darkModeMode != state.prefs.darkThemeMode)
                        onDarkModeChange(data.prefs.darkModeMode)
                    elderToast(
                        state.context,
                        "已恢复备份：${saved.tiles.size} 张卡片、${data.family.size} 位家人",
                    )
                } catch (_: Throwable) {
                    elderToast(state.context, "恢复失败，请重试")
                }
            },
        )
    }

    // v0.9.0：自检相关弹窗抽到 ElderSettingsProbeDialogs.kt，本页只保留状态与触发
    if (state.showWxProbeNotReady) {
        WxProbeNotReadyDialog(
            switchAlreadyOn = state.wxHelperOn,
            onDismiss = { state.showWxProbeNotReady = false },
            onOpenSettings = {
                state.showWxProbeNotReady = false
                WeChatCallLauncher.openAccessibilitySettings(state.context)
            },
        )
    }
    if (state.showWxProbeConfirm) {
        WxProbeConfirmDialog(
            onDismiss = { state.showWxProbeConfirm = false },
            onStart = {
                state.showWxProbeConfirm = false
                val started =
                    try {
                        WeChatCallAccessibilityService.instance?.startProbe() == true
                    } catch (_: Throwable) {
                        false
                    }
                if (!started) {
                    elderToast(state.context, "安心桌面通话助手未连接，请先到系统无障碍关闭再重新打开")
                    WeChatCallLauncher.openAccessibilitySettings(state.context)
                } else {
                    state.prefs.wxProbeRequestedAtMs = System.currentTimeMillis()
                    if (!WeChatCallLauncher.openWeChatHome(state.context)) {
                        elderToast(state.context, "微信打不开，请确认已安装微信后再试")
                    }
                }
            },
        )
    }
    state.wxProbeOutcome?.let { outcome ->
        WxProbeResultDialog(
            outcome = outcome,
            onDismiss = { state.wxProbeOutcome = null },
            onOpenWeChat = {
                state.wxProbeOutcome = null
                WeChatCallLauncher.openWeChatHome(state.context)
            },
        )
    }
}
