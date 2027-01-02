package io.github.yaoiwi.anxinlauncher.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.yaoiwi.anxinlauncher.ElderBackup
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderHealthCheck
import io.github.yaoiwi.anxinlauncher.ElderInfoCardStore
import io.github.yaoiwi.anxinlauncher.ElderInfoCards
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import io.github.yaoiwi.anxinlauncher.ElderMedsStore
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderRemindersStore
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.ElderSettingsKeywords as K
import io.github.yaoiwi.anxinlauncher.ElderSettingsSearch
import io.github.yaoiwi.anxinlauncher.ElderSettingsTabs
import io.github.yaoiwi.anxinlauncher.ElderWeather
import io.github.yaoiwi.anxinlauncher.ElderWeatherLogic
import io.github.yaoiwi.anxinlauncher.FamilyChecklist
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import io.github.yaoiwi.anxinlauncher.WxProbeOutcome
import io.github.yaoiwi.anxinlauncher.buildFamilyChecklist

/**
 * v1.1.3：子女设置页的状态持有者（从 2200 行的单个 Composable 拆出）。
 *
 * 只承接「状态 + 派生只读值 + 两三个纯计算辅助」，不改任何业务行为：
 * - 所有可变状态仍是 Compose State（`mutableStateOf`），读写方式与拆分前完全一致；
 * - 派生可见性（`sCommon` / `sCall` 等）由 [search] 实时计算，语义等同于原来的 `remember(settingsQuery)`；
 * - ActivityResult 启动器在 `ElderSettingsLaunchers.kt` 里创建后回填到本类字段，供各分组直接调用。
 */
@Stable
internal class ElderSettingsState(val context: Context, requestedPanel: String?) {
    val prefs = ElderPrefs(context)
    val familyStore = ElderFamilyStore(context)
    val medsStore = ElderMedsStore(context)
    val remindersStore = ElderRemindersStore(context)
    val infoCardStore = ElderInfoCardStore(context)
    val permissionItems = ElderPermissions.itemsFor(Build.VERSION.SDK_INT)
    val specialItems = ElderPermissions.specialItemsFor(Build.VERSION.SDK_INT)
    val initialSnap = loadTileSnapshot(context)

    // —— 由 `ElderSettingsLaunchers.rememberElderSettingsLaunchers` 回填 ——
    lateinit var callPermissionLauncher: ActivityResultLauncher<Array<String>>
    lateinit var callLogPermissionLauncher: ActivityResultLauncher<String>
    lateinit var announcePermissionLauncher: ActivityResultLauncher<Array<String>>
    lateinit var strangerPermissionLauncher: ActivityResultLauncher<Array<String>>
    lateinit var simPickPermissionLauncher: ActivityResultLauncher<String>
    lateinit var sosPermissionLauncher: ActivityResultLauncher<Array<String>>
    lateinit var sosPermRepairLauncher: ActivityResultLauncher<String>
    lateinit var permissionLauncher: ActivityResultLauncher<Array<String>>
    lateinit var remoteSmsPermissionLauncher: ActivityResultLauncher<String>
    lateinit var remoteSmsLocationLauncher: ActivityResultLauncher<Array<String>>
    lateinit var roleLauncher: ActivityResultLauncher<Intent>
    lateinit var exportLauncher: ActivityResultLauncher<String>
    lateinit var importLauncher: ActivityResultLauncher<Array<String>>

    // —— PIN / 磁贴 / 拨号 ——
    var pinEnabled by mutableStateOf(prefs.pinEnabled && prefs.hasPin)
    var showPinEdit by mutableStateOf(false)
    var showTiles by mutableStateOf(false)
    var tiles by mutableStateOf(initialSnap.tiles)
    var tileLabels by mutableStateOf(initialSnap.labels)
    var tileColors by mutableStateOf(initialSnap.colors)
    var directDial by mutableStateOf(prefs.directDial)

    // v0.15.1：wxHelperOn 表示「系统无障碍开关是否开着」；wxHelperConnected 表示「服务当前是否已连上」
    var wxHelperOn by mutableStateOf(WeChatCallLauncher.isAccessibilityEnabledInSettings(context))
    var wxHelperConnected by mutableStateOf(WeChatCallLauncher.isAccessibilityConnected(context))

    // v0.4.1：吃药提醒 + 微信来电自动接听
    var medsCount by mutableIntStateOf(medsStore.load().size)
    var wxAutoAnswer by mutableStateOf(prefs.wxAutoAnswer)

    // v0.8.0：安心桌面通话助手状态（最近成功拨出时间）与自检弹窗
    var wxLastSuccessAt by mutableLongStateOf(prefs.wxLastSuccessAtMs)
    var showWxProbeConfirm by mutableStateOf(false)
    var showWxProbeNotReady by mutableStateOf(false)

    // 初始也检查一次未展示的自检结果（覆盖设置页被重建后首次进入的情况）
    var wxProbeOutcome: WxProbeOutcome? by
        mutableStateOf(
            try {
                val at = prefs.wxProbeResultAtMs
                if (at > prefs.wxProbeShownAtMs) {
                    prefs.wxProbeShownAtMs = at
                    WxProbeOutcome.parse(prefs.wxProbeResult)
                } else null
            } catch (_: Throwable) {
                null
            }
        )

    // v0.9.0：家人来电播报 / 提醒重复响铃 / 上次备份时间 / 返回系统桌面 PIN 防误退 / PIN 提示
    var announceCaller by mutableStateOf(prefs.announceCaller)

    // v0.11.1：陌生来电语音提醒 + 一键体检（报告在点击时重新计算）
    var warnStranger by mutableStateOf(prefs.warnStranger)
    var showHealthCheck by mutableStateOf(false)
    var familyChecklist by mutableStateOf<FamilyChecklist?>(null)
    var showWeatherSettings by mutableStateOf(false)
    var weatherTick by mutableIntStateOf(0)
    var repeatUnconfirmed by mutableStateOf(prefs.repeatUnconfirmed)

    // v0.12.0：提醒语音 / 夜间勿扰 / 挂断回桌面 / 短信报平安
    var speakReminders by mutableStateOf(prefs.speakReminders)
    var quietHours by mutableStateOf(prefs.quietHours)
    var returnHomeAfterCall by mutableStateOf(prefs.returnHomeAfterCall)
    var remoteSms by mutableStateOf(prefs.remoteSms)
    var notificationAccess by mutableStateOf(ElderRemoteSms.hasNotificationAccess(context))
    var locationGranted by
        mutableStateOf(
            context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    var showRemoteSms by mutableStateOf(false)
    var lastBackupAt by mutableLongStateOf(prefs.lastBackupAtMs)

    // v0.13.0：锁定桌面布局 / 设置页搜索 / 备份口令加密
    var lockLayout by mutableStateOf(prefs.lockHomeLayout)
    var tileSizeMode by mutableIntStateOf(prefs.tileSizeMode)
    var liveTileRotate by mutableStateOf(prefs.liveTileRotate)
    var settingsQuery by mutableStateOf("")
    var showExportDialog by mutableStateOf(false)
    var exportPassword by mutableStateOf<String?>(null)
    var pendingEncryptedText by mutableStateOf<String?>(null)
    var showExitPin by mutableStateOf(false)
    var pinHintSaved by mutableStateOf(prefs.pinHint)

    // v0.5.0：未接来电 / SOS 自动短信 / 通用提醒 / 首次向导
    var remindersCount by mutableIntStateOf(remindersStore.load().size)
    var sosAutoSms by mutableStateOf(prefs.sosAutoSms)
    var sosAutoCall by mutableStateOf(prefs.sosAutoCall)

    /** v1.2.0：服药日报开关（只存本机，随备份恢复） */
    var medReportEnabled by mutableStateOf(prefs.medReportEnabled)

    /** v1.3.0：铃声静音提醒 / 家人新短信提醒 / 白天整点自动报时开关 */
    var ringSilentGuardEnabled by mutableStateOf(prefs.ringSilentGuardEnabled)
    var familySmsAlertEnabled by mutableStateOf(prefs.familySmsAlertEnabled)
    var autoTimeSpeechEnabled by mutableStateOf(prefs.autoTimeSpeechEnabled)
    var sosRecipientIds by mutableStateOf(prefs.sosRecipientIds)
    var showCareChecklist by mutableStateOf(false)
    var elderCareChecklistDone by mutableStateOf(prefs.elderCareChecklistDone)
    var showSosRecipients by mutableStateOf(false)
    var sosRecipientsTick by mutableIntStateOf(0)
    var showReminders by mutableStateOf(false)

    // v0.10.0：从长辈桌面「首次提醒」直达权限 / 保活（未完成向导时直接跳到对应步骤）
    val wizardInitialStep =
        when {
            !prefs.setupWizardDone && requestedPanel == ElderGuard.PANEL_PERMISSIONS -> 1
            !prefs.setupWizardDone && requestedPanel == ElderGuard.PANEL_KEEPALIVE -> 2
            else -> 0
        }
    var showWizard by mutableStateOf(!prefs.setupWizardDone)
    var keepAliveStatus by mutableStateOf(ElderKeepAlive.status(context))
    var showKeepAlive by
        mutableStateOf(prefs.setupWizardDone && requestedPanel == ElderGuard.PANEL_KEEPALIVE)

    // v0.5.4：首次使用权限引导（集中申请 + 设置页随时补开）
    var permissionVersion by mutableIntStateOf(0)
    var specialStatus by mutableStateOf(specialPermissionStatus(context))
    var showPermissionGuide by
        mutableStateOf(prefs.setupWizardDone && requestedPanel == ElderGuard.PANEL_PERMISSIONS)
    var showVoiceEngine by mutableStateOf(false)

    // v1.4.8：一键自检（紧急求助 / 报平安 / 自动报平安三条短信链路统一检查）与自动报平安时间设置
    var showSelfCheck by mutableStateOf(false)
    var showAutoCheckInTime by mutableStateOf(false)
    // v1.5.1：导入备份恢复自动报平安后自增，让设置页那一行重新读偏好
    var autoCheckInTick by mutableIntStateOf(0)

    // v1.4.10/v1.4.17：消息推送（多渠道）整页设置开关（v1.4.9 弹窗窗口太小，改为点进整页）
    var showWxSpt by mutableStateOf(false)

    // v0.8.1：默认电话卡选择（-1 跟随系统 / 0 卡1 / 1 卡2）
    var showSimPick by mutableStateOf(false)
    var showLog by mutableStateOf(false)

    // v0.7.8：开源致谢收进单独弹窗，设置页只留一个入口
    var showCredits by mutableStateOf(false)

    // v1.3.2：关于页长文本弹窗（使用说明 / 更新日志 / 隐私政策），Pair = 标题 to 正文
    var aboutText by mutableStateOf<Pair<String, String>?>(null)
    var callLogGranted by
        mutableStateOf(
            context.checkSelfPermission(android.Manifest.permission.READ_CALL_LOG) ==
                PackageManager.PERMISSION_GRANTED
        )
    var smsGranted by
        mutableStateOf(
            context.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
                PackageManager.PERMISSION_GRANTED
        )

    // —— 家人 / 信息卡 / 导入导出 ——
    var familyCount by mutableIntStateOf(familyStore.load().size)
    var fontTier by mutableIntStateOf(prefs.fontTier)
    var homeStyle by mutableIntStateOf(prefs.homeStyle)
    var showFamily by mutableStateOf(false)
    var infoCard by mutableStateOf(infoCardStore.load())
    var showInfoCardEdit by mutableStateOf(false)
    var pendingImport by mutableStateOf<ElderBackup.BackupData?>(null)
    var showMeds by mutableStateOf(false)

    // v0.15.39：底部导航栏当前 Tab（不持久化，每次进设置默认「常用」）
    var selectedSettingsTab by mutableIntStateOf(ElderSettingsTabs.COMMON)

    // —— 派生只读值（与拆分前的 remember(settingsQuery) / remember(permissionVersion) 等价） ——

    private var searchQueryCache: String? = null
    private var searchCache: ElderSettingsSearch? = null
    val search: ElderSettingsSearch
        get() {
            val q = settingsQuery
            val cached = searchCache
            if (cached != null && searchQueryCache == q) return cached
            return ElderSettingsSearch(q).also {
                searchQueryCache = q
                searchCache = it
            }
        }

    val permissionStatus: Map<String, Boolean>
        get() {
            // 读取 permissionVersion 以在授权返回后触发重组（等价于原来的 remember(permissionVersion)）
            permissionVersion
            return permissionItems.associate {
                it.permission to
                    (context.checkSelfPermission(it.permission) ==
                        PackageManager.PERMISSION_GRANTED)
            }
        }

    val allCommon: Boolean
        get() = search.sectionAll(K.TITLE_COMMON)

    val sCommon: Boolean
        get() = search.sectionVisible(K.TITLE_COMMON, K.COMMON_ROWS)

    val allDesktop: Boolean
        get() = search.sectionAll(K.TITLE_DESKTOP)

    val sDesktop: Boolean
        get() = search.sectionVisible(K.TITLE_DESKTOP, K.DESKTOP_ROWS)

    val allTiles: Boolean
        get() = search.sectionAll(K.TITLE_TILES)

    val sTiles: Boolean
        get() = search.sectionVisible(K.TITLE_TILES, K.TILE_ROWS)

    val allFamily: Boolean
        get() = search.sectionAll(K.TITLE_FAMILY)

    val sFamily: Boolean
        get() = search.sectionVisible(K.TITLE_FAMILY, K.FAMILY_ROWS)

    val allInfo: Boolean
        get() = search.sectionAll(K.TITLE_INFO)

    val sInfo: Boolean
        get() = search.sectionVisible(K.TITLE_INFO, K.INFO_ROWS)

    val allMeds: Boolean
        get() = search.sectionAll(K.TITLE_MEDS)

    val sMeds: Boolean
        get() = search.sectionVisible(K.TITLE_MEDS, K.MEDS_ROWS)

    val allAux: Boolean
        get() = search.sectionAll(K.TITLE_AUX)

    val sAux: Boolean
        get() = search.sectionVisible(K.TITLE_AUX, K.AUX_ROWS)

    val allCall: Boolean
        get() = search.sectionAll(K.TITLE_CALL)

    // 安心桌面通话助手未开启时不显示「自动接听 / 关闭助手」两行，搜索也不应把它们算进可见分组
    private val visibleCallRows: List<String>
        get() =
            if (wxHelperOn) K.CALL_ROWS
            else K.CALL_ROWS.filter { it != K.WX_AUTO_ANSWER && it != K.WX_DISABLE }

    val sCall: Boolean
        get() = search.sectionVisible(K.TITLE_CALL, visibleCallRows)

    val allRemote: Boolean
        get() = search.sectionAll(K.TITLE_REMOTE)

    val sRemote: Boolean
        get() = search.sectionVisible(K.TITLE_REMOTE, K.REMOTE_ROWS)

    val allLook: Boolean
        get() = search.sectionAll(K.TITLE_LOOK)

    val sLook: Boolean
        get() = search.sectionVisible(K.TITLE_LOOK, K.LOOK_ROWS)

    val allPin: Boolean
        get() = search.sectionAll(K.TITLE_PIN)

    val sPin: Boolean
        get() = search.sectionVisible(K.TITLE_PIN, K.PIN_ROWS)

    val allBackup: Boolean
        get() = search.sectionAll(K.TITLE_BACKUP)

    val sBackup: Boolean
        get() = search.sectionVisible(K.TITLE_BACKUP, K.BACKUP_ROWS)

    val allAbout: Boolean
        get() = search.sectionAll(K.TITLE_ABOUT)

    val sAbout: Boolean
        get() = search.sectionVisible(K.TITLE_ABOUT, K.ABOUT_ROWS)

    val anyResult: Boolean
        get() =
            sCommon ||
                sDesktop ||
                sTiles ||
                sFamily ||
                sInfo ||
                sMeds ||
                sAux ||
                sCall ||
                sRemote ||
                sLook ||
                sPin ||
                sBackup ||
                sAbout

    // —— 辅助计算（原主函数里的局部函数） ——

    @android.annotation.SuppressLint("UseKtx") // 显式 Uri.parse 清晰直观，此处无需引入额外扩展解析差异
    fun buildCurrentChecklist(): FamilyChecklist {
        val canDial =
            try {
                Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:10086"))
                    .resolveActivity(context.packageManager) != null
            } catch (_: Throwable) {
                true
            }
        val baseInput =
            ElderHealthCheck.Input(
                permissionGranted =
                    permissionItems.count {
                        context.checkSelfPermission(it.permission) ==
                            PackageManager.PERMISSION_GRANTED
                    },
                permissionTotal = permissionItems.size,
                keepAlive = ElderKeepAlive.status(context),
                accessibilityOn =
                    try {
                        WeChatCallLauncher.isAccessibilityEnabledInSettings(context)
                    } catch (_: Throwable) {
                        false
                    },
                accessibilityConnecting =
                    try {
                        WeChatCallLauncher.isAccessibilityEnabledInSettings(context) &&
                            !WeChatCallLauncher.isAccessibilityConnected(context)
                    } catch (_: Throwable) {
                        false
                    },
                wechatInstalled = WeChatCallLauncher.isWeChatInstalled(context),
                wechatVersion = WeChatCallLauncher.weChatVersion(context),
                lastBackupAtMs = prefs.lastBackupAtMs,
                hasBackupData =
                    familyCount > 0 ||
                        medsCount > 0 ||
                        remindersCount > 0 ||
                        !ElderInfoCards.isEmpty(infoCard),
                pinEnabled = prefs.pinEnabled && prefs.hasPin,
                sosSmsOn = prefs.sosAutoSms,
                sosSmsPermissionGranted =
                    try {
                        context.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
                            PackageManager.PERMISSION_GRANTED
                    } catch (_: Throwable) {
                        smsGranted
                    },
                wizardDone = prefs.setupWizardDone,
                nowMs = System.currentTimeMillis(),
            )
        return buildFamilyChecklist(
            baseInput,
            contactCount =
                try {
                    ElderFamilyStore(context).load().size
                } catch (_: Throwable) {
                    familyCount
                },
            canOpenDialer = canDial,
        )
    }

    fun weatherSummaryLine(): String {
        // 订阅 weatherTick 使设置/弹窗改完立即刷新本行文案
        val tick = weatherTick
        val _unused = tick
        if (!prefs.weatherEnabled) return "未开启（默认关闭）。点这里选城市并测试联网；免 Key，不读定位，不可点不播报"
        val city = prefs.weatherCityName.ifBlank { "未选城市" }
        val cached =
            try {
                ElderWeather.cachedReading(context)
            } catch (_: Throwable) {
                null
            }
        val w =
            if (cached != null)
                "当前 ${ElderWeatherLogic.primaryLine(cached)}（${ElderWeatherLogic.rangeLine(cached)}）"
            else "等待首次刷新"
        return "已开启：$city · $w（点这里换城市 / 立即刷新测试）"
    }

    // v0.15.0：家属配置清单——必要 2 项 + 建议项，只列缺项，已完成折叠
    fun openHealthCheck() {
        familyChecklist = buildCurrentChecklist()
        showHealthCheck = true
    }
}
