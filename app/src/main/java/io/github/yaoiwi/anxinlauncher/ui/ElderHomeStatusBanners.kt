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
import io.github.yaoiwi.anxinlauncher.ElderNotice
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
import io.github.yaoiwi.anxinlauncher.ElderFamilySmsInbox
import io.github.yaoiwi.anxinlauncher.ElderVolumeGuard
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

/**
 * v1.1.6：从 ElderHomeContent 拆出的首页状态提示条（低电量、保活缺项、崩溃日志、助手掉线、未确认提醒、备份超期）。
 * 只负责展示与点击回调，状态仍由 HomeContent 持有。
 */
@Composable
internal fun HomeStatusBanners(
    wpStyle: Boolean,
    fontTier: Int,
    batteryTier: Int,
    batteryLevel: Int,
    batteryCharging: Boolean,
    ringSilent: Boolean,
    familySmsUnread: Int,
    noticeText: String,
    noticeSetAtMs: Long,
    coolingAlert: String?,
    heatAlert: String?,
    setupIssues: List<String>,
    dismissedSetupIssuesKey: String?,
    setupIssuesKey: String,
    crashNotice: String?,
    serviceWarnings: List<ElderHomeWarnings.ServiceWarning>,
    showMissedBanner: Boolean,
    missedCount: Int,
    backupOverdue: Boolean,
    lastBackupAtMs: Long,
    now: Long,
    onOpenKeepAlive: () -> Unit,
    onDismissSetupIssues: () -> Unit,
    onOpenCrashLog: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onRequestSms: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRestoreRingVolume: () -> Unit,
    onOpenFamilySms: () -> Unit,
    onSpeakNotice: () -> Unit,
    onDismissNotice: () -> Unit,
    onSpeakCooling: () -> Unit,
    onSpeakHeat: () -> Unit,
    onOpenMissed: () -> Unit,
    onOpenBackup: () -> Unit,
) {
            // v1.4.0：家人远程留言公告——大字显示，点正文语音读一遍，点「知道了」立即清掉
            if (noticeText.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderAccent.copy(alpha = 0.20f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).clickable(onClickLabel = "语音读一遍留言") { onSpeakNotice() }) {
                        Text(
                            "家人留言：$noticeText",
                            fontSize = tierSp(16, fontTier),
                            fontWeight = FontWeight.Bold,
                            color = ElderAccent,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "点一下读给你听 · " + ElderNotice.remainText(noticeSetAtMs, now),
                            fontSize = tierSp(12, fontTier),
                            color = ElderAccent,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "知道了",
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = ElderAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClickLabel = "看完留言点知道了") { onDismissNotice() }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            // v1.4.0：明天明显降温——点一下再读一遍，横幅当天一直显示
            if (coolingAlert != null) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderAccent.copy(alpha = 0.16f))
                        .clickable(onClickLabel = "语音读一遍降温提醒") { onSpeakCooling() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        coolingAlert,
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = ElderAccent,
                    )
                }
            }
            // v1.4.6：明天高温——点一下语音读一遍，横幅当天一直显示
            if (heatAlert != null) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderAccent.copy(alpha = 0.16f))
                        .clickable(onClickLabel = "语音读一遍高温提醒") { onSpeakHeat() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        heatAlert,
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = ElderAccent,
                    )
                }
            }
            // v0.12.0 低电量提醒：电量不足时在桌面顶部显示红条（平时不出现）
            if (batteryTier > 0) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderDanger.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        ElderBattery.bannerText(batteryLevel, batteryCharging),
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = ElderDanger,
                    )
                }
            }
            // v1.3.0：铃声静音保护——来电铃声为 0 时红条提示，点一下直接调大
            if (ringSilent) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderDanger.copy(alpha = 0.16f))
                        .clickable(onClickLabel = "调大来电铃声") { onRestoreRingVolume() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        ElderVolumeGuard.bannerText(),
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = ElderDanger,
                    )
                }
            }
            // v1.3.0：家人新短信大字提醒（只计数，正文留在系统短信应用里）
            if (familySmsUnread > 0) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderAccent.copy(alpha = 0.16f))
                        .clickable(onClickLabel = "查看家人新短信") { onOpenFamilySms() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        ElderFamilySmsInbox.bannerText(familySmsUnread),
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = ElderAccent,
                    )
                }
            }
            // v0.12.0 异常才出现的问题提示条：保活有项没做好时才显示，点一下直达保活检查
            if (setupIssues.isNotEmpty() && dismissedSetupIssuesKey != setupIssuesKey) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderDanger.copy(alpha = 0.10f))
                        .clickable(onClickLabel = "去处理没设置好的项") {
                            onOpenKeepAlive()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        ElderHomeWarnings.banner(setupIssues),
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderDanger,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "×",
                        fontSize = tierSp(20, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = ElderDanger,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClickLabel = "暂时关闭这条提示") {
                                onDismissSetupIssues()
                            }
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    )
                }
            }
            // v0.13.0：上次异常退出提示（只显示一次，点开查看本机运行日志）
            if (!crashNotice.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderDanger.copy(alpha = 0.10f))
                        .clickable(onClickLabel = "查看运行日志") { onOpenCrashLog() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        crashNotice,
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderDanger,
                    )
                }
            }
            // v0.13.0：助手掉线提示（无障碍 / 短信看护通知使用权被系统收回时），点一下去系统设置重新开启
            for (warning in serviceWarnings) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderDanger.copy(alpha = 0.12f))
                        .clickable(onClickLabel = "去重新开启") {
                            when (warning.target) {
                                ElderHomeWarnings.TARGET_ACCESSIBILITY -> onOpenAccessibility()
                                ElderHomeWarnings.TARGET_SMS_PERMISSION -> onRequestSms()
                                ElderHomeWarnings.TARGET_NOTIFICATION_ACCESS -> onOpenNotificationAccess()
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        warning.text,
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderDanger,
                    )
                }
            }
            // v0.8.0：今天有到点超过 1 小时还没确认的吃药 / 日程提醒，提示一次，点开可确认
            if (showMissedBanner) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderAccent.copy(alpha = 0.14f))
                        .clickable(onClickLabel = "查看今天还没确认的提醒") { onOpenMissed() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "今天有 $missedCount 项还没确认，点这里查看 ›",
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderAccent,
                    )
                }
            }
            // v0.9.0：备份超期提示（只提示、不挡操作），点一下进子女设置导出备份
            if (backupOverdue) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderSubInk.copy(alpha = 0.10f))
                        .clickable(onClickLabel = "去子女设置导出备份") {
                            onOpenBackup()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        ElderBackupHint.bannerText(lastBackupAtMs, now),
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderSubInk,
                    )
                }
            }
}
