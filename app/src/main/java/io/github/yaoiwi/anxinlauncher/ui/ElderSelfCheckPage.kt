package io.github.yaoiwi.anxinlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderAutoCheckIn
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderInfoCardStore
import io.github.yaoiwi.anxinlauncher.ElderMeds
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.ElderSosSms
import io.github.yaoiwi.anxinlauncher.ElderSelfCheck
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v1.4.10：一键自检整页（替代 v1.4.8 的弹窗——弹窗窗口太小，三条链路的检查项挤在一起）。
 *
 * 紧急求助 / 报平安与找手机 / 每日自动报平安三条链路的开关、权限、接收人状态与
 * 短信内容预览整页滚动排版；只读展示，不真发短信。返回键 / 顶栏「返回」回设置页；
 * 有缺权限时底部给「去权限管理」，权限弹窗覆盖在整页之上，关闭后回到本页继续看。
 */
@Composable
internal fun ElderSelfCheckPage(
    onOpenPermissions: () -> Unit,
    onBack: () -> Unit,
    refreshKey: Int = 0,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ElderPrefs(context) }
    // v1.4.12：权限检查以 refreshKey（permissionVersion，授权回来自动递增）为 key，勾选状态即时刷新
    val smsGranted = remember(refreshKey) { ElderSosSms.hasSmsPermission(context) }
    val locationGranted = remember(refreshKey) {
        context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    val fineGranted = remember(refreshKey) {
        context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    val notificationAccess = remember(refreshKey) { ElderRemoteSms.hasNotificationAccess(context) }
    val family = remember { try { ElderFamilyStore(context).load() } catch (_: Throwable) { emptyList() } }
    val selectedIds = remember { try { prefs.sosRecipientIds } catch (_: Throwable) { "" } }
    val targets = remember { ElderSosSms.recipientContacts(family, selectedIds) }
    val targetNames = targets.map { it.name }
    val medicalSummary = remember {
        try { ElderSosSms.medicalSummaryText(ElderInfoCardStore(context).load()) } catch (_: Throwable) { null }
    }

    val sosSection = ElderSelfCheck.sosSection(
        sosEnabled = prefs.sosAutoSms,
        smsGranted = smsGranted,
        locationGranted = locationGranted,
        fineGranted = fineGranted,
        targetNames = targetNames,
    )
    val remoteSection = ElderSelfCheck.remoteSection(
        remoteSmsEnabled = prefs.remoteSms,
        smsGranted = smsGranted,
        notificationAccess = notificationAccess,
        locationGranted = locationGranted,
    )
    val autoEnabled = prefs.autoCheckInEnabled
    val nextFireText = if (autoEnabled) {
        val fireAt = ElderAutoCheckIn.nextFireAtMs(prefs.autoCheckInTime, System.currentTimeMillis())
        // 文案为硬编码中文，用固定 Locale 避免组合期读取系统 Locale
        java.text.SimpleDateFormat("M月d日 HH:mm", java.util.Locale.US).format(java.util.Date(fireAt))
    } else null
    val autoSection = ElderSelfCheck.autoSection(
        autoEnabled = autoEnabled,
        timeRaw = prefs.autoCheckInTime,
        smsGranted = smsGranted,
        targetNames = targetNames,
        nextFireText = nextFireText,
    )
    val sections = listOf(sosSection, remoteSection, autoSection)
    val needPermissions = ElderSelfCheck.anyPermissionMissing(sections)
    val checkInPreview = remember {
        // 示例正文：位置用占位文本，其余字段（电量 / 吃药 / 天气）取真机实时值
        ElderRemoteSms.composeStatusNow(context, "当前位置：高德地图链接（发送时实时获取）")
    }

    // 系统返回键 / 返回手势与顶栏返回一致：回到设置页（v1.4.12 修复此前返回键直接关掉整个设置）
    BackHandler { onBack() }
    // v1.4.12：平板限宽居中，与设置主页一致
    val windowWidthDp =
        with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val contentWidthDp = ElderTabletLayout.settingsContentWidthDp(windowWidthDp.value).dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg),
    ) {
        // —— 顶栏：Miuix 标准返回栏 ——
        SmallTopAppBar(
            title = "一键自检",
            color = SettingsBg,
            titleColor = SettingsInk,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(imageVector = MiuixIcons.Back, contentDescription = "返回")
                }
            },
        )

        // —— 内容区独立滚动 + 限宽居中 ——
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .width(contentWidthDp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp),
            ) {
            Text(
                "紧急求助、报平安、自动报平安三条短信链路的状态都在这里；只做检查与预览，不会真的发短信。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = SettingsSubInk,
            )
            Spacer(Modifier.height(12.dp))

            sections.forEachIndexed { index, section ->
                Text(
                    "${if (section.allOk) "✓" else "!"} ${section.title}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (section.allOk) MiuixTheme.colorScheme.primary else SettingsInk,
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    section.items.forEach { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (item.ok) MiuixTheme.colorScheme.surfaceVariant
                                    else MiuixTheme.colorScheme.onErrorContainer.copy(alpha = 0.08f)
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (item.ok) "✓" else "✗",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.ok) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.error,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    item.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SettingsInk,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                item.detail,
                                fontSize = 13.sp, lineHeight = 18.sp,
                                color = SettingsSubInk,
                            )
                        }
                    }
                }
                if (index < sections.lastIndex) Spacer(Modifier.height(14.dp))
            }

            Spacer(Modifier.height(16.dp))
            Text("求助短信内容预览", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            PreviewBlock(ElderSelfCheck.sosPreviewBody(medicalSummary))
            if (checkInPreview != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "报平安短信内容预览（自动报平安与家人指令回复相同）",
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk,
                )
                Spacer(Modifier.height(6.dp))
                PreviewBlock(checkInPreview)
            }

            if (needPermissions) {
                Spacer(Modifier.height(16.dp))
                AppButton(
                    text = "去权限管理",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenPermissions,
                )
            }
            Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PreviewBlock(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            fontSize = 13.sp, lineHeight = 18.sp,
            fontFamily = FontFamily.Default,
            color = SettingsInk,
        )
    }
}

/**
 * v1.4.8：每日自动报平安的发送时间设置弹窗（HH:mm，复用吃药时间的校验规则）。
 * 内容很短，保持弹窗形式；由设置页远程看护组的「自动报平安发送时间」行触发。
 */
@Composable
internal fun ElderAutoCheckInTimeDialog(
    currentTime: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var raw by remember { mutableStateOf(currentTime) }
    val normalized = ElderMeds.normalizeTime(raw)
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f).widthIn(max = ElderTabletLayout.DIALOG_MAX_WIDTH_DP.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(20.dp),
        ) {
            Text("自动报平安发送时间", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = SettingsInk)
            Spacer(Modifier.height(4.dp))
            Text(
                "每天到这个时间自动给家人发一条报平安（24 小时制，如 20:00）。",
                fontSize = 13.sp, lineHeight = 19.sp,
                color = SettingsSubInk,
            )
            Spacer(Modifier.height(10.dp))
            TextField(
                value = raw,
                onValueChange = { raw = it },
                label = "发送时间（HH:mm）",
                modifier = Modifier.fillMaxWidth(),
            )
            if (raw.trim() != currentTime && normalized == null) {
                Spacer(Modifier.height(6.dp))
                Text("时间格式不对，请输入 0:00–23:59（如 20:00）", fontSize = 12.sp, color = MiuixTheme.colorScheme.error)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    text = "取消",
                    enabled = true,
                    modifier = Modifier.weight(1f),
                    onClick = onDismiss,
                )
                AppButton(
                    text = "保存",
                    enabled = normalized != null,
                    modifier = Modifier.weight(1f),
                    onClick = { onSave(normalized!!) },
                )
            }
        }
    }
}
