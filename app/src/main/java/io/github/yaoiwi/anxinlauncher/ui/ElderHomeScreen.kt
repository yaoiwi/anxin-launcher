package io.github.yaoiwi.anxinlauncher.ui

import androidx.core.net.toUri

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.net.Uri
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderBackupHint
import io.github.yaoiwi.anxinlauncher.ElderBattery
import io.github.yaoiwi.anxinlauncher.ElderBigTileLogic
import io.github.yaoiwi.anxinlauncher.ElderBatteryWatch
import io.github.yaoiwi.anxinlauncher.ElderBrightness
import io.github.yaoiwi.anxinlauncher.ElderCallTab
import io.github.yaoiwi.anxinlauncher.ElderDualAppLogic
import io.github.yaoiwi.anxinlauncher.ElderCallSim
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderHomeWarnings
import io.github.yaoiwi.anxinlauncher.ElderInfoCardStore
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import io.github.yaoiwi.anxinlauncher.ElderLog
import io.github.yaoiwi.anxinlauncher.ElderLunar
import io.github.yaoiwi.anxinlauncher.ElderMeds
import io.github.yaoiwi.anxinlauncher.ElderMedsStore
import io.github.yaoiwi.anxinlauncher.ElderMissedCalls
import io.github.yaoiwi.anxinlauncher.ElderMissedReminders
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderQrLauncher
import io.github.yaoiwi.anxinlauncher.ElderReminderAlarm
import io.github.yaoiwi.anxinlauncher.ElderReminders
import io.github.yaoiwi.anxinlauncher.ElderRemindersStore
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.ElderSettingsActivity
import io.github.yaoiwi.anxinlauncher.ElderSosDial
import io.github.yaoiwi.anxinlauncher.ElderSosSms
import io.github.yaoiwi.anxinlauncher.ElderSpeech
import io.github.yaoiwi.anxinlauncher.ElderStartScreenLogic
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import io.github.yaoiwi.anxinlauncher.ElderTileStore
import io.github.yaoiwi.anxinlauncher.ElderTorch
import io.github.yaoiwi.anxinlauncher.FamilyContact
import io.github.yaoiwi.anxinlauncher.MissedCall
import io.github.yaoiwi.anxinlauncher.PackageLaunchTarget
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import io.github.yaoiwi.anxinlauncher.WeChatCallMode
import io.github.yaoiwi.anxinlauncher.WxDialFailureLogic
import io.github.yaoiwi.anxinlauncher.launchPackageTarget
import io.github.yaoiwi.anxinlauncher.queryLaunchableApps
import io.github.yaoiwi.anxinlauncher.queryPackageLaunchTargets
import io.github.yaoiwi.anxinlauncher.readPickedPhoneNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.layout.widthIn

/** v1.1.1：等待「读取电话状态」授权后要执行的拨号（video = 老人在联系人/家人页明确选了「打视频」） */
private data class PendingDial(
    val number: String,
    val direct: Boolean,
    val video: Boolean,
    val closeAfter: Boolean,
)

@Composable
fun ElderHomeScreen(
    configuredTiles: List<String>,
    tileLabels: Map<String, String>,
    tileColors: Map<String, Int>,
    fontTier: Int,
    darkMode: Boolean,
    homeStyle: Int,
    refreshTick: Int,
    onRefreshTiles: () -> Unit,
    crashNotice: String? = null,
    onCrashNoticeDismiss: () -> Unit = {},
) {
    val context = LocalContext.current
    val familyStore = remember { ElderFamilyStore(context) }
    val tileStore = remember { ElderTileStore(context) }
    val prefs = remember { ElderPrefs(context) }
    var overlay by remember { mutableStateOf(HomeOverlay.NONE) }
    var callInitialTab by remember { mutableStateOf(ElderCallTab.CONTACTS) }
    var contacts by remember { mutableStateOf<List<FamilyContact>>(emptyList()) }
    var missedCalls by remember { mutableStateOf<List<MissedCall>>(emptyList()) }
    var cardEditKey by remember { mutableStateOf<String?>(null) }
    var wxGuide by remember { mutableStateOf<Pair<String, WeChatCallMode>?>(null) }
    // v0.15.3：求助页自动短信状态（初始 + 基带回执异步更新）与微信自动拨号失败常驻提示
    var sosSmsStatus by remember { mutableStateOf<ElderSosSms.SosSmsStatus?>(null) }
    var wxFailNoticeAt by remember { mutableLongStateOf(0L) }

    // v0.15.31：由每秒轮询偏好改为「首帧检查 + 偏好变更事件」，无障碍服务写入失败状态时立即弹出
    val refreshWxFailNotice: () -> Unit = {
        try {
            val at = prefs.wxDialFailureAtMs
            wxFailNoticeAt = if (WxDialFailureLogic.shouldShowNotice(
                    at, prefs.wxDialFailureDismissedAtMs, System.currentTimeMillis(),
                )
            ) at else 0L
        } catch (_: Throwable) {}
    }
    LaunchedEffect(Unit) { refreshWxFailNotice() }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == ElderPrefs.KEY_WX_DIAL_FAILURE_AT || key == ElderPrefs.KEY_WX_DIAL_FAILURE_DISMISSED) {
                refreshWxFailNotice()
            }
        }
        prefs.registerPrefsListener(listener)
        onDispose { prefs.unregisterPrefsListener(listener) }
    }

    DisposableEffect(Unit) {
        ElderSosSms.onStatusUpdate = { st -> sosSmsStatus = st }
        onDispose { ElderSosSms.onStatusUpdate = null }
    }
    var qrGuideKey by remember { mutableStateOf<String?>(null) }
    // v0.7.9：二级页「添加联系人」直接复用家人管理弹窗；设置过 PIN 时先验证
    var showFamilyEdit by remember { mutableStateOf(false) }
    var showFamilyPin by remember { mutableStateOf(false) }
    // v0.8.0：首页长按卡片编辑前先验证 PIN（设置过 PIN 且不在 5 分钟免密期时）
    var pendingEditKey by remember { mutableStateOf<String?>(null) }
    var showEditPin by remember { mutableStateOf(false) }
    // v0.13.0：上次崩溃提示条点开后，用运行日志弹窗展示记录（不用再进子女设置）
    var showCrashLog by remember { mutableStateOf(false) }
    // v0.10.0 / v0.15.49：安装后第一次进入桌面，集中罗列全部需要的权限让子女允许（只弹一次）
    var showFirstRun by remember {
        mutableStateOf(ElderKeepAlive.shouldPromptFirstRun(prefs.setupWizardDone, prefs.firstRunPromptShown))
    }
    val firstRunItems = remember { ElderPermissions.itemsFor(Build.VERSION.SDK_INT) }
    val firstRunSpecialItems = remember { ElderPermissions.specialItemsFor(Build.VERSION.SDK_INT) }
    var firstRunPermissionStatus by remember {
        mutableStateOf(firstRunItems.associate { item ->
            item.permission to (context.checkSelfPermission(item.permission) == PackageManager.PERMISSION_GRANTED)
        })
    }
    var firstRunStatusTick by remember { mutableIntStateOf(0) }
    // v0.15.53：权限被设为「不再询问」时，系统不会再弹授权框，需要在首次清单里明确提示并引导去系统设置
    var firstRunHardDeniedKeys by remember { mutableStateOf(setOf<String>()) }
    val firstRunSpecialStatus: Map<String, Boolean> = remember(firstRunStatusTick) {
        specialPermissionStatus(context)
    }
    val firstRunRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        elderToast(context, "若未切换成功，可到系统「默认应用 → 桌面」里选择「安心桌面」")
    }
    val firstRunPermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        firstRunPermissionStatus = firstRunPermissionStatus.mapValues { (permission, _) ->
            result[permission] == true ||
                context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        }
        val activity = context as? androidx.activity.ComponentActivity
        firstRunHardDeniedKeys = result.filter { (perm, granted) ->
            !granted && activity?.shouldShowRequestPermissionRationale(perm) == false
        }.keys
        firstRunStatusTick++
    }
    DisposableEffect(showFirstRun) {
        val owner = context as? androidx.lifecycle.LifecycleOwner
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && showFirstRun) {
                firstRunPermissionStatus = firstRunItems.associate { item ->
                    item.permission to (context.checkSelfPermission(item.permission) == PackageManager.PERMISSION_GRANTED)
                }
                firstRunHardDeniedKeys = firstRunHardDeniedKeys.filter { perm ->
                    context.checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED
                }.toSet()
                firstRunStatusTick++
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }

    // v0.7.0：Windows 磁贴主题下，二级页面（家人 / 微信 / 求助 / 信息卡 / 未接来电 / 打电话通讯录与拨号盘）同步使用磁贴色块
    val wpTiles = ElderHomeStyle.clamp(homeStyle) == ElderHomeStyle.WINDOWS

    val openOverlay: (HomeOverlay) -> Unit = { target ->
        contacts = if (target == HomeOverlay.NONE) emptyList() else familyStore.load()
        if (target == HomeOverlay.MISSED) {
            val seen = prefs.missedSeenAtMs
            // v0.15.53：先记下查询前的时间点再查，避免查询瞬间进来的新未接被一起标成「已看」；
            // 未授予通话记录权限时不要推进已读时间，否则以后授权了会把历史未接藏掉
            val queryAt = System.currentTimeMillis()
            missedCalls = ElderMissedCalls.query(context, seen, queryAt)
            val canRead = context.checkSelfPermission(android.Manifest.permission.READ_CALL_LOG) ==
                PackageManager.PERMISSION_GRANTED
            if (canRead) prefs.missedSeenAtMs = queryAt
        }
        overlay = target
    }
    val closeOverlay = {
        overlay = HomeOverlay.NONE
        sosSmsStatus = null
        onRefreshTiles()
    }
    // v0.7.3：双卡拨号沿用系统默认电话卡。首次在双卡机上拨号时说明并申请一次「读取电话状态」；
    // 无论允许与否都继续拨号（拒绝时回落到系统原有选卡流程），之后不再重复打扰。
    var pendingDial by remember { mutableStateOf<PendingDial?>(null) }
    val simPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingDial
        pendingDial = null
        ElderLog.log(context, "CALLSIM", "电话状态授权结果 granted=$granted；${ElderCallSim.describeForLog(context)}")
        if (pending != null) {
            if (!granted) {
                Toast.makeText(context, "未允许读取电话状态，双卡可能仍会询问用哪张卡", Toast.LENGTH_SHORT).show()
            }
            if (pending.number.isEmpty()) {
                launchElderTile(context, ElderGuard.ACTION_DIAL)
            } else {
                val ok = dialPhone(context, pending.number, pending.direct, pending.video)
                if (ok && pending.closeAfter) closeOverlay()
            }
        }
    }
    val startDial: (String, Boolean, Boolean, Boolean) -> Unit = { number, direct, closeAfter, video ->
        if (ElderCallSim.mayNeedPermission(context) && !prefs.simPermissionPrompted) {
            prefs.simPermissionPrompted = true
            pendingDial = PendingDial(number, direct, video, closeAfter)
            simPermissionLauncher.launch(android.Manifest.permission.READ_PHONE_STATE)
        } else {
            val ok = dialPhone(context, number, direct, video)
            if (ok && closeAfter) closeOverlay()
        }
    }
    /** 仅作兜底保留：用户在「打电话」页明确点「打开系统拨号盘」时才跳系统空拨号盘 */
    val openSystemDialer: () -> Unit = {
        if (ElderCallSim.mayNeedPermission(context) && !prefs.simPermissionPrompted) {
            prefs.simPermissionPrompted = true
            pendingDial = PendingDial("", prefs.directDial, video = false, closeAfter = false)
            simPermissionLauncher.launch(android.Manifest.permission.READ_PHONE_STATE)
        } else {
            launchElderTile(context, ElderGuard.ACTION_DIAL)
        }
    }

    /** v0.6.0 紧急求助入口移到家人页底部：先按需发自动求助短信（含冷却保护），再打开求助页 */
    val openSos: () -> Unit = {
        val family = familyStore.load()
        contacts = family
        val address = try { ElderInfoCardStore(context).load().address } catch (_: Throwable) { "" }
        sosSmsStatus = try {
            ElderSosSms.sendWithCurrentLocation(
                context, family, address,
                selectedIdsRaw = prefs.sosRecipientIds,
                autoSmsEnabled = prefs.sosAutoSms,
            )
        } catch (_: Throwable) {
            ElderSosSms.SosSmsStatus("求助短信发送出现异常，请直接点下方家人电话拨打", isError = true)
        }
        openOverlay(HomeOverlay.SOS)
    }
    val autoCallRecipient: io.github.yaoiwi.anxinlauncher.FamilyContact? =
        if (prefs.sosAutoCall) {
            ElderSosSms.recipientContacts(contacts, prefs.sosRecipientIds)
                .firstOrNull { it.phone.filter { c -> c.isDigit() }.length >= 3 }
        } else null

    // v0.7.1：优先用微信备注名搜；没填或与姓名不一致时，搜不到会自动改用家人姓名再搜一次
    val startWx: (FamilyContact, WeChatCallMode) -> Unit = { c, mode ->
        val primary = ElderFamily.wechatSearchName(c)
        val alt = c.name.trim().takeIf { it.isNotEmpty() && it != primary }
        if (WeChatCallLauncher.startCall(context, primary, mode, alt, fallbackPhone = c.phone)) {
            closeOverlay()
        } else {
            wxGuide = primary to mode
        }
    }

    // 长辈页打开时，系统返回键先回到桌面，不直接把桌面退到后台
    BackHandler(enabled = overlay != HomeOverlay.NONE) { closeOverlay() }
    // v0.12.0：已经在桌面时按返回键只提示，不退出（参考银杏 OldLauncher）
    BackHandler(enabled = overlay == HomeOverlay.NONE) {
        Toast.makeText(context, "已经是桌面了", Toast.LENGTH_SHORT).show()
    }

    // v0.15.36：客厅大屏主题固定深色底，临时按深色语义色板渲染（状态栏 / 弹窗 / 二级页同步深色）
    val bigIconTheme = ElderHomeStyle.clamp(homeStyle) == ElderHomeStyle.BIG_ICON
    ElderTheme(dark = darkMode || bigIconTheme) {
        val rootModifier = if (bigIconTheme) {
            Modifier.fillMaxSize().background(Brush.verticalGradient(ElderBigIconColors.screenGradient))
        } else {
            Modifier.fillMaxSize().background(ElderBg)
        }
        Box(modifier = rootModifier) {
            Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                when (overlay) {
                    HomeOverlay.FAMILY -> FamilyOverlay(
                        contacts = contacts,
                        fontTier = fontTier,
                        wpTiles = wpTiles,
                        onDial = { number, video -> startDial(number, prefs.directDial, false, video) },
                        onOpenSos = openSos,
                        onBack = closeOverlay,
                    )
                    HomeOverlay.SOS -> SosOverlay(
                        contacts = contacts,
                        fontTier = fontTier,
                        wpTiles = wpTiles,
                        // 紧急求助页强制走拨号盘确认，不受「一键直拨」开关影响，避免误触直接呼出 120/110/119
                        onDial = { startDial(it, false, false, false) },
                        infoCard = remember { ElderInfoCardStore(context).load() },
                        onOpenInfoCard = { openOverlay(HomeOverlay.INFO_CARD) },
                        smsStatus = sosSmsStatus,
                        autoCallRecipient = autoCallRecipient,
                        onAutoDial = { number ->
                            ElderSosDial.callSpeaker(context, number)
                        },
                        onBack = closeOverlay,
                    )
                    HomeOverlay.INFO_CARD -> InfoCardOverlay(
                        card = remember { ElderInfoCardStore(context).load() },
                        contacts = contacts,
                        fontTier = fontTier,
                        wpTiles = wpTiles,
                        onDial = { startDial(it, prefs.directDial, false, false) },
                        onBack = closeOverlay,
                    )
                    HomeOverlay.WX_CALL -> {
                        WxChooserOverlay(
                            contacts = contacts,
                            fontTier = fontTier,
                            wpTiles = wpTiles,
                            onPick = { c, mode -> startWx(c, mode) },
                            onBack = closeOverlay,
                        )
                    }
                    HomeOverlay.NIGHT -> NightLightOverlay(onBack = closeOverlay)
                    HomeOverlay.MISSED -> MissedCallsOverlay(
                        calls = missedCalls,
                        fontTier = fontTier,
                        wpTiles = wpTiles,
                        onDial = { startDial(it, prefs.directDial, false, false) },
                        onMarkRead = {
                            missedCalls = emptyList()
                            prefs.missedSeenAtMs = System.currentTimeMillis()
                            onRefreshTiles()
                            elderToast(context, "未接来电已全部标记已读")
                        },
                        onBack = closeOverlay,
                    )
                    HomeOverlay.CALL -> CallHubOverlay(
                        initialTab = callInitialTab,
                        fontTier = fontTier,
                        wpTiles = wpTiles,
                        onDial = { number, video ->
                            startDial(number, prefs.directDial, true, video)
                        },
                        onOpenSystemDialer = openSystemDialer,
                        onBack = closeOverlay,
                    )
                    HomeOverlay.NONE -> HomeContent(
                        configuredTiles = configuredTiles,
                        tileLabels = tileLabels,
                        tileColors = tileColors,
                        fontTier = fontTier,
                        homeStyle = homeStyle,
                        refreshTick = refreshTick,
                        onOpenFamily = { openOverlay(HomeOverlay.FAMILY) },
                        onOpenInfoCard = { openOverlay(HomeOverlay.INFO_CARD) },
                        onOpenWx = { openOverlay(HomeOverlay.WX_CALL) },
                        onOpenNight = { openOverlay(HomeOverlay.NIGHT) },
                        onOpenMissed = { openOverlay(HomeOverlay.MISSED) },
                        onOpenCallTab = { targetTab ->
                            callInitialTab = targetTab
                            openOverlay(HomeOverlay.CALL)
                        },
                        onDial = { startDial(it, prefs.directDial, false, false) },
                        onOpenQrGuide = { key -> qrGuideKey = key },
                        onStartWxPerson = { c, voice ->
                            startWx(c, if (voice) WeChatCallMode.VOICE else WeChatCallMode.VIDEO)
                        },
                        onEditCard = { key ->
                            // v0.13.0：锁定桌面布局后，长按卡片不再进入编辑（防老人误改卡片）
                            if (prefs.lockHomeLayout) {
                                Toast.makeText(
                                    context,
                                    "桌面已锁定。要改卡片，请让子女到「子女设置 → 桌面 → 锁定桌面布局」关闭",
                                    Toast.LENGTH_LONG,
                                ).show()
                            } else if (prefs.needsGate()) {
                                pendingEditKey = key
                                showEditPin = true
                            } else {
                                cardEditKey = key
                            }
                        },
                        onRefreshTiles = onRefreshTiles,
                        crashNotice = crashNotice,
                        onOpenCrashLog = {
                            onCrashNoticeDismiss()
                            showCrashLog = true
                        },
                    )
                }
            }
        }

        // v0.15.49：首次进入桌面，集中罗列全部需要的权限，让子女一次允许或逐项允许
        if (showFirstRun) {
            val dismissFirstRun: () -> Unit = {
                prefs.firstRunPromptShown = true
                showFirstRun = false
            }
            ElderFirstRunPermissionsDialog(
                items = firstRunItems,
                specialItems = firstRunSpecialItems,
                permissionStatus = firstRunPermissionStatus,
                specialStatus = firstRunSpecialStatus,
                onGrantAll = {
                    firstRunPermissionsLauncher.launch(ElderPermissions.allPermissions(Build.VERSION.SDK_INT))
                },
                onGrantItem = { item -> firstRunPermissionsLauncher.launch(arrayOf(item.permission)) },
                onOpenSpecial = { item -> openSpecialPermissionSettings(context, item) },
                onOpenDefaultHome = { openDefaultHomeSettings(context, firstRunRoleLauncher) },
                onOpenKeepAlive = {
                    dismissFirstRun()
                    openSettingsPanel(context, ElderGuard.PANEL_KEEPALIVE)
                },
                onDismiss = dismissFirstRun,
                hardDenied = firstRunHardDeniedKeys.isNotEmpty(),
                onOpenAppSettings = { ElderPermissions.openAppSettings(context) },
            )
        }

        // v0.15.3：微信自动拨号最终失败后回到桌面展示的大字常驻说明（不自动消失，可一键改打普通电话）
        if (wxFailNoticeAt > 0L) {
            val msg = prefs.wxDialFailureMsg
            val phone = prefs.wxDialFailurePhone
            val contactName = prefs.wxDialFailureContact.ifBlank { "家人" }
            val dismissFail: () -> Unit = {
                prefs.dismissWxDialFailure()
                wxFailNoticeAt = 0L
            }
            Dialog(onDismissRequest = dismissFail, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = ElderTabletLayout.DIALOG_MAX_WIDTH_DP.dp).clip(RoundedCornerShape(24.dp))
                        .background(MiuixTheme.colorScheme.surface).padding(22.dp),
                ) {
                    Text("微信电话没打通", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = ElderDanger)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "$msg\n\n可以点下面按钮直接打普通电话给「$contactName」，或点「知道了」。",
                        fontSize = 19.sp, lineHeight = 28.sp, color = MiuixTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (ElderFamily.isValidPhone(phone)) {
                            AppButton(
                                text = "打普通电话给$contactName",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    dismissFail()
                                    startDial(phone, prefs.directDial, false, false)
                                },
                            )
                        }
                        AppButton(text = "知道了", modifier = Modifier.fillMaxWidth(), onClick = dismissFail)
                    }
                }
            }
        }

        // 微信无障碍引导弹窗：只有未开启无障碍时出现；也允许「先只打开微信」的降级路径
        val guide = wxGuide
        if (guide != null) {
            val target = guide.first
            val mode = guide.second
            Dialog(onDismissRequest = { wxGuide = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = ElderTabletLayout.DIALOG_MAX_WIDTH_DP.dp).clip(RoundedCornerShape(24.dp))
                        .background(MiuixTheme.colorScheme.surface).padding(20.dp),
                ) {
                    Text("给「$target」打微信${mode.label}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "微信没有对外开放直接拨打电话的接口。开启一次「安心桌面通话助手」（系统无障碍服务）后，点卡片就能自动打开微信、找到对方并拨出。",
                        fontSize = 14.sp, lineHeight = 22.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "开启步骤：\n1. 点下面「去开启安心桌面通话助手」\n2. 在列表找到「安心桌面通话助手」，打开开关（从旧版升级后要关一下再重新打开）\n3. 返回安心桌面，再点一次这张卡片即可",
                        fontSize = 14.sp, lineHeight = 22.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppButton(
                            text = "去开启安心桌面通话助手",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                wxGuide = null
                                WeChatCallLauncher.openAccessibilitySettings(context)
                            },
                        )
                        AppButton(
                            text = "先只打开微信（手动找人）",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                wxGuide = null
                                closeOverlay()
                                WeChatCallLauncher.openWeChatHome(context)
                            },
                        )
                        AppButton(text = "取消", modifier = Modifier.fillMaxWidth(), onClick = { wxGuide = null })
                    }
                }
            }
        }

        // v0.5.0 收款码/扫一扫无障碍引导弹窗
        val guideKey = qrGuideKey
        if (guideKey != null) {
            val appName = ElderQrLauncher.appName(guideKey)
            val needTapReceive = guideKey == ElderGuard.ACTION_WX_RECEIVE_QR
            ElderHelperGuideDialog(
                title = "开启「${appName}快捷助手」",
                body = if (needTapReceive) {
                    "微信收款码会先用启动参数直达「收付款」页，再需要自动点一下「二维码收款」。\n\n打开「安心桌面通话助手」（系统无障碍服务）后，点「微信收款码」磁贴就能自己点这一下；只点「二维码收款」这一个正向入口，绝不碰付款码、支付确认或转账按钮。未看到收款码页会提示并停手，不会把付款码页当作收款码。"
                } else {
                    "打开「安心桌面通话助手」（系统无障碍服务）后，点「${ElderGuard.tileLabel(guideKey) { it }}」磁贴就能自动找到对应入口，不用在菜单里翻。\n\n只点「我 / 服务 / 收付款 / 二维码收款 / 扫一扫」这类正向入口，绝不碰支付确认、转账或挂断按钮；30 秒内没找到会自动停手。"
                },
                onOpenSettings = {
                    qrGuideKey = null
                    WeChatCallLauncher.openAccessibilitySettings(context)
                },
                onOpenApp = {
                    qrGuideKey = null
                    closeOverlay()
                    ElderQrLauncher.openApp(context, guideKey)
                },
                onDismiss = { qrGuideKey = null },
            )
        }

        // 首页长按卡片 → 编辑 / 排序 / 删除弹窗（直接读写 config.json 并立即刷新桌面）
        val editKey = cardEditKey
        if (editKey != null && editKey in configuredTiles) {
            val idx = configuredTiles.indexOf(editKey)
            val saveNow: (List<String>, Map<String, String>) -> Unit = { t, l ->
                tileStore.save(t, l)
                onRefreshTiles()
            }
            ElderCardEditDialog(
                tileKey = editKey,
                label = elderCardLabel(context, editKey, tileLabels),
                positionIndex = idx,
                totalCount = configuredTiles.size,
                labels = tileLabels,
                onRenameLabel = { newLabel ->
                    saveNow(configuredTiles, ElderGuard.updateTileLabel(tileLabels, editKey, newLabel))
                },
                onEditPersonPhone = { newPhone ->
                    val newKey = ElderGuard.callPersonKey(newPhone)
                    if (newKey == null) "号码需要 3~20 位数字" else {
                        val nextTiles = ElderGuard.replaceTile(configuredTiles, editKey, newKey)
                        val oldName = tileLabels[editKey].orEmpty()
                        val nextLabels = (tileLabels - editKey).let { m ->
                            if (oldName.isNotBlank()) m + (newKey to oldName) else m
                        }
                        saveNow(nextTiles, nextLabels)
                        cardEditKey = newKey
                        null
                    }
                },
                onBindWxPerson = { cid ->
                    // 通用「微信通话」绑定某位家人时默认生成视频专属卡（v0.10.1）；个人语音卡保持语音
                    val voice = ElderGuard.wxPersonTarget(editKey)?.first ?: false
                    val newKey = if (cid == null) {
                        ElderGuard.ACTION_WX_CALL
                    } else ElderGuard.wxPersonKey(voice, cid) ?: editKey
                    saveNow(ElderGuard.replaceTile(configuredTiles, editKey, newKey), tileLabels - editKey)
                    cardEditKey = newKey
                },
                onReplaceKey = { newKey ->
                    saveNow(ElderGuard.replaceTile(configuredTiles, editKey, newKey), tileLabels - editKey)
                    cardEditKey = newKey
                },
                onColorChange = { idx ->
                    tileStore.saveColor(editKey, idx)
                    onRefreshTiles()
                },
                spanSize = prefs.tileSpanOverride(editKey),
                onSpanSizeChange = { spVal ->
                    prefs.setTileSpanOverride(editKey, spVal)
                    onRefreshTiles()
                },
                onMove = { delta -> saveNow(ElderGuard.moveTile(configuredTiles, editKey, delta), tileLabels) },
                onDelete = if (configuredTiles.size > 1) {
                    {
                        saveNow(ElderGuard.removeTile(configuredTiles, editKey), tileLabels - editKey)
                        cardEditKey = null
                    }
                } else null,
                onDismiss = { cardEditKey = null },
            )
        }

        // v0.7.9：二级页「添加联系人」→ 复用「管理家人」弹窗；设置 PIN 时先验证
        if (showFamilyEdit) {
            ElderFamilyDialog(
                onDismiss = {
                    showFamilyEdit = false
                    contacts = familyStore.load()
                    onRefreshTiles()
                },
                onCountChanged = { contacts = familyStore.load() },
            )
        }
        if (showFamilyPin) {
            ElderPinVerifyDialog(
                onVerified = {
                    showFamilyPin = false
                    showFamilyEdit = true
                },
                onDismiss = { showFamilyPin = false },
            )
        }
        // v0.8.0：首页长按卡片编辑前的 PIN 验证（同一套失败计数与 5 分钟免密期）
        if (showEditPin) {
            ElderPinVerifyDialog(
                title = "修改卡片前验证子女密码",
                hintText = "输入 PIN 后可改名、调顺序或删除卡片",
                onVerified = {
                    showEditPin = false
                    val key = pendingEditKey
                    pendingEditKey = null
                    if (key != null) cardEditKey = key
                },
                onDismiss = {
                    showEditPin = false
                    pendingEditKey = null
                },
            )
        }
        // v0.13.0：上次意外退出的记录，点提示条后在这里查看（只读本机日志）
        if (showCrashLog) {
            ElderLogDialog(onDismiss = { showCrashLog = false })
        }
    }
}
