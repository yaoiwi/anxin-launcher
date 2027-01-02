package io.github.yaoiwi.anxinlauncher.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import io.github.yaoiwi.anxinlauncher.ElderBackup
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import io.github.yaoiwi.anxinlauncher.ElderMedsStore
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import io.github.yaoiwi.anxinlauncher.ElderRemindersStore
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.FamilyAvatars
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import io.github.yaoiwi.anxinlauncher.WxProbeOutcome
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v1.1.3：从 ElderSettingsScreen 拆出的全部 ActivityResult 启动器与 ON_RESUME 刷新逻辑。
 *
 * 只把「原来写在主 Composable 里的启动器定义」原样搬过来，创建后回填到 [ElderSettingsState] 的 `lateinit`
 * 字段，供各分组与弹窗直接调用；行为、文案、权限申请顺序完全不变。
 */
@Composable
internal fun rememberElderSettingsState(
    context: Context,
    requestedPanel: String?,
): ElderSettingsState {
    val state = remember(context) { ElderSettingsState(context, requestedPanel) }
    val prefs = state.prefs

    state.remoteSmsPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            state.smsGranted = granted
            elderToast(context, if (granted) "已允许发送短信，可回复家人「报平安」" else "未允许发送短信，报平安无法回复")
        }
    state.remoteSmsLocationLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            // FINE 授权后系统会连带授予 COARSE；任一授予即可用（有 FINE 则定位更准）
            state.locationGranted =
                result[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                    result[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
            elderToast(
                context,
                if (state.locationGranted) "已允许定位，报平安将附当前位置（含 GPS 精确定位）"
                else "未允许定位，报平安会提示未获取到位置",
            )
        }

    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                state.wxHelperOn = WeChatCallLauncher.isAccessibilityEnabledInSettings(context)
                state.wxHelperConnected = WeChatCallLauncher.isAccessibilityConnected(context)
                state.directDial =
                    prefs.directDial &&
                        context.checkSelfPermission(android.Manifest.permission.CALL_PHONE) ==
                            android.content.pm.PackageManager.PERMISSION_GRANTED
                state.wxAutoAnswer = prefs.wxAutoAnswer
                state.medsCount =
                    try {
                        ElderMedsStore(context).load().size
                    } catch (_: Throwable) {
                        state.medsCount
                    }
                state.remindersCount =
                    try {
                        ElderRemindersStore(context).load().size
                    } catch (_: Throwable) {
                        state.remindersCount
                    }
                state.sosAutoSms = prefs.sosAutoSms
                state.sosAutoCall = prefs.sosAutoCall
                state.elderCareChecklistDone = prefs.elderCareChecklistDone
                state.sosRecipientIds = prefs.sosRecipientIds
                state.sosRecipientsTick++
                state.callLogGranted =
                    context.checkSelfPermission(android.Manifest.permission.READ_CALL_LOG) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                state.smsGranted =
                    context.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                state.locationGranted =
                    context.checkSelfPermission(
                        android.Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                state.permissionVersion++
                state.specialStatus = specialPermissionStatus(context)
                // v0.8.0：刷新最近成功拨出时间；自检完成回到本页时自动弹结果
                state.wxLastSuccessAt = prefs.wxLastSuccessAtMs
                state.announceCaller = prefs.announceCaller
                state.warnStranger = prefs.warnStranger
                state.repeatUnconfirmed = prefs.repeatUnconfirmed
                state.speakReminders = prefs.speakReminders
                state.quietHours = prefs.quietHours
                state.returnHomeAfterCall = prefs.returnHomeAfterCall
                state.remoteSms = prefs.remoteSms
                state.notificationAccess = ElderRemoteSms.hasNotificationAccess(context)
                state.lastBackupAt = prefs.lastBackupAtMs
                state.lockLayout = prefs.lockHomeLayout
                state.tileSizeMode = prefs.tileSizeMode
                state.liveTileRotate = prefs.liveTileRotate
                state.pinHintSaved = prefs.pinHint
                state.keepAliveStatus = ElderKeepAlive.status(context)
                val probeAt = prefs.wxProbeResultAtMs
                if (probeAt > prefs.wxProbeShownAtMs) {
                    WxProbeOutcome.parse(prefs.wxProbeResult)?.let { state.wxProbeOutcome = it }
                    prefs.wxProbeShownAtMs = probeAt
                }
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }

    state.callPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            result ->
            val granted = result[android.Manifest.permission.CALL_PHONE] == true
            val simGranted = result[android.Manifest.permission.READ_PHONE_STATE] == true
            prefs.directDial = granted
            state.directDial = granted
            prefs.simPermissionPrompted = true
            state.permissionVersion++
            elderToast(
                context,
                when {
                    granted && simGranted -> "已开启一键直拨：双卡按默认电话卡拨打，不再弹窗选卡"
                    granted -> "已开启一键直拨；未允许读取电话状态，双卡可能仍会弹窗选卡"
                    else -> "未授予通话权限，保持「先填好号码、再按拨号键」"
                },
            )
        }
    state.callLogPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            state.callLogGranted = granted
            elderToast(context, if (granted) "已授权读取通话记录，桌面可显示未接来电磁贴" else "未授权通话记录，未接来电提醒不会显示")
        }
    // v0.8.1：选择默认电话卡前先确认读取电话状态权限（识别卡槽用）
    state.announcePermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            result ->
            val ok =
                result[android.Manifest.permission.READ_PHONE_STATE] == true &&
                    result[android.Manifest.permission.READ_CALL_LOG] == true
            state.permissionVersion++
            if (ok) {
                prefs.announceCaller = true
                state.announceCaller = true
                elderToast(context, "已开启家人来电播报：家人来电会报出姓名")
            } else {
                prefs.announceCaller = false
                state.announceCaller = false
                elderToast(context, "需要「读取电话状态」和「读取通话记录」才能识别来电号码，已保持关闭")
            }
        }
    // v0.11.1：陌生来电提醒（与家人播报共用读取来电号码的两项权限）
    state.strangerPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            result ->
            val ok =
                result[android.Manifest.permission.READ_PHONE_STATE] == true &&
                    result[android.Manifest.permission.READ_CALL_LOG] == true
            state.permissionVersion++
            if (ok) {
                prefs.warnStranger = true
                state.warnStranger = true
                elderToast(context, "已开启陌生来电提醒：通讯录联系人报姓名，其余号码提示「请小心」")
            } else {
                prefs.warnStranger = false
                state.warnStranger = false
                elderToast(context, "需要「读取电话状态」和「读取通话记录」才能识别来电号码，已保持关闭")
            }
        }
    state.simPickPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            state.permissionVersion++
            if (granted) {
                state.showSimPick = true
            } else {
                elderToast(context, "未允许读取电话状态，暂时无法识别卡1/卡2；可到「权限管理」补开后重试")
            }
        }
    state.sosPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            result ->
            state.smsGranted = result[android.Manifest.permission.SEND_SMS] == true
            // FINE 授权后系统会连带授予 COARSE；只查 COARSE 即可同时覆盖两种授权结果
            val locGranted = result[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
            prefs.sosAutoSms = state.smsGranted
            state.sosAutoSms = state.smsGranted
            elderToast(
                context,
                if (state.smsGranted)
                    "已开启 SOS 自动求助短信${if (locGranted) "（含位置）" else "（无定位权限，将附家庭住址）"}"
                else "未授予短信权限，SOS 自动短信保持关闭",
            )
        }
    // v0.15.4：仅补修「发送短信」权限用——不改动 prefs.sosAutoSms 开关（拒绝权限不能把原本开着的 SOS 自动短信关掉）
    state.sosPermRepairLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            state.smsGranted = granted
            state.permissionVersion++
            elderToast(
                context,
                if (granted) "已重新允许「发送短信」，求助短信权限恢复正常" else "未允许「发送短信」权限，紧急求助自动短信暂时发不出",
            )
        }
    state.permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            result ->
            val merged = state.permissionStatus + result
            val outcome = ElderPermissions.evaluate(android.os.Build.VERSION.SDK_INT, merged)
            prefs.directDial = outcome.directDial
            state.directDial = outcome.directDial
            prefs.sosAutoSms = outcome.sosAutoSms
            state.sosAutoSms = outcome.sosAutoSms
            state.callLogGranted = merged[android.Manifest.permission.READ_CALL_LOG] == true
            state.smsGranted = merged[android.Manifest.permission.SEND_SMS] == true
            state.permissionVersion++
            val activity = context as? androidx.activity.ComponentActivity
            val hardDenied =
                result.any { (perm, granted) ->
                    !granted && activity?.shouldShowRequestPermissionRationale(perm) == false
                }
            elderToast(
                context,
                when {
                    outcome.grantedCount == outcome.totalCount -> "权限已全部允许，可继续配置"
                    hardDenied -> "有权限被设为「不再询问」，请点「权限管理 → 去系统设置」开启"
                    else -> "已允许 ${outcome.grantedCount}/${outcome.totalCount} 项，其余可在「权限管理」补开"
                },
            )
        }

    state.roleLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            elderToast(context, "若未切换成功，可到系统「默认应用 → 桌面」里选择「安心桌面」")
        }

    // 备份导出：走系统 SAF「新建文件」，免存储权限；文件名带时间戳。
    // v0.13.0：导出前可在弹窗里设口令加密（口令为空则明文导出）
    state.exportLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            val pw = state.exportPassword
            state.exportPassword = null
            if (uri == null) return@rememberLauncherForActivityResult
            try {
                val familyNow = state.familyStore.load()
                val data =
                    ElderBackup.BackupData(
                        tiles = state.tiles,
                        labels = state.tileLabels,
                        infoCard = state.infoCard,
                        family = familyNow,
                        meds = state.medsStore.load(),
                        reminders = state.remindersStore.load(),
                        tileColors = state.tileColors,
                        // v0.8.0：家人头像随备份一起导出（只带小图 base64，坏文件自动跳过）
                        avatars =
                            try {
                                familyNow
                                    .mapNotNull { c ->
                                        FamilyAvatars.readBase64(context, c.avatarFile)?.let {
                                            c.id to it
                                        }
                                    }
                                    .toMap()
                            } catch (_: Throwable) {
                                emptyMap()
                            },
                        prefs =
                            ElderBackup.PrefsSnapshot(
                                fontTier = ElderFontTier.clamp(state.fontTier),
                                darkModeMode = prefs.darkThemeMode,
                                directDial = prefs.directDial,
                                wxAutoAnswer = prefs.wxAutoAnswer,
                                homeStyle = state.homeStyle,
                                sosAutoSms = prefs.sosAutoSms,
                                sosRecipientIds = prefs.sosRecipientIds,
                                speakReminders = prefs.speakReminders,
                                quietHours = prefs.quietHours,
                                returnHomeAfterCall = prefs.returnHomeAfterCall,
                                lockHomeLayout = prefs.lockHomeLayout,
                                tileSizeMode = prefs.tileSizeMode,
                                liveTileRotate = prefs.liveTileRotate,
                                tileSpanOverrides = prefs.tileSpanOverrides(),
                                weatherEnabled = prefs.weatherEnabled,
                                weatherCityCode = prefs.weatherCityCode,
                                weatherCityName = prefs.weatherCityName,
                                weatherCityLat = prefs.weatherCityLat,
                                weatherCityLon = prefs.weatherCityLon,
                                // v0.15.35：补齐此前漏备份的偏好
                                preferredSimSlot = prefs.preferredSimSlot,
                                announceCaller = prefs.announceCaller,
                                warnStranger = prefs.warnStranger,
                                repeatUnconfirmed = prefs.repeatUnconfirmed,
                                remoteSms = prefs.remoteSms,
                                // v0.15.50：补齐双开应用记忆，换机恢复后不用再逐次点选
                                dualAppChoicesRaw = prefs.dualAppChoicesRaw,
                                // v1.1.6：补齐 SOS 自动免提与适老化清单进度
                                sosAutoCall = prefs.sosAutoCall,
                                elderCareChecklistDone = prefs.elderCareChecklistDone,
                                // v1.2.0：服药日报开关；checkInEnabled 已停用但随备份格式保留以兼容旧备份
                                checkInEnabled = prefs.checkInEnabled,
                                medReportEnabled = prefs.medReportEnabled,
                                ringSilentGuardEnabled = prefs.ringSilentGuardEnabled,
                                familySmsAlertEnabled = prefs.familySmsAlertEnabled,
                                autoTimeSpeechEnabled = prefs.autoTimeSpeechEnabled,
                                // v1.5.1：消息推送（含令牌）与每日自动报平安，换机后不用重填 token / Webhook
                                pushEnabled = prefs.wxNotifyEnabled,
                                autoCheckInEnabled = prefs.autoCheckInEnabled,
                                autoCheckInTime = prefs.autoCheckInTime,
                                pushChannels = prefs.exportPushChannels(),
                            ),
                    )
                val now = System.currentTimeMillis()
                val plain =
                    ElderBackup.build(
                            data,
                            exportedAt =
                                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                                    .format(Date(now)),
                        )
                        .toString()
                val json =
                    if (pw != null) {
                        val encrypted = ElderBackup.encrypt(plain, pw)
                        if (encrypted == null) {
                            elderToast(context, "加密失败，请重试")
                            return@rememberLauncherForActivityResult
                        }
                        encrypted
                    } else {
                        plain
                    }
                context.contentResolver.openOutputStream(uri, "wt")?.use {
                    it.write(json.toByteArray(Charsets.UTF_8))
                }
                // v0.9.0：记录导出时间，用于备份超期提醒
                prefs.lastBackupAtMs = System.currentTimeMillis()
                state.lastBackupAt = prefs.lastBackupAtMs
                elderToast(
                    context,
                    if (pw != null) "备份已加密导出（含家人头像与推送令牌；PIN 不在备份内；请记牢口令）"
                    else "备份已导出（含家人头像与推送令牌；PIN 不在备份内，建议下次加口令加密）",
                )
            } catch (_: Throwable) {
                elderToast(context, "导出失败，请重试或换一个位置保存")
            }
        }

    // 备份导入：先读取解析，确认覆盖后再应用（PIN 永远不被导入覆盖）
    state.importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val text =
                try {
                    context.contentResolver.openInputStream(uri)?.use {
                        it.readBytes().toString(Charsets.UTF_8)
                    }
                } catch (_: Throwable) {
                    null
                }
            when {
                text == null -> elderToast(context, "不是有效的安心桌面备份文件")
                // v0.13.0：口令加密的备份先弹口令输入，解开后再走确认导入
                ElderBackup.isEncrypted(text) -> state.pendingEncryptedText = text
                else -> {
                    val data = ElderBackup.parse(text)
                    if (data == null) elderToast(context, "不是有效的安心桌面备份文件")
                    else state.pendingImport = data
                }
            }
        }
    return state
}
