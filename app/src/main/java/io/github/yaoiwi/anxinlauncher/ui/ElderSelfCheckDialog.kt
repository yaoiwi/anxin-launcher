package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderAutoCheckIn
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderInfoCardStore
import io.github.yaoiwi.anxinlauncher.ElderMeds
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.ElderSosSms
import io.github.yaoiwi.anxinlauncher.ElderSelfCheck
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import io.github.yaoiwi.anxinlauncher.ElderWxPusher
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v1.4.8：一键自检弹窗——紧急求助 / 报平安与找手机 / 每日自动报平安三大链路的
 * 开关、权限、接收人状态与短信内容预览收在一起；只读展示，不真发短信。
 */
@Composable
internal fun ElderSelfCheckDialog(
    onOpenPermissions: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ElderPrefs(context) }
    val smsGranted = remember { ElderSosSms.hasSmsPermission(context) }
    val locationGranted = remember {
        context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    val fineGranted = remember {
        context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    val notificationAccess = remember { ElderRemoteSms.hasNotificationAccess(context) }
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f).widthIn(max = ElderTabletLayout.DIALOG_MAX_WIDTH_DP.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(20.dp),
        ) {
            Text("一键自检", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "紧急求助、报平安、自动报平安三条短信链路的状态都在这里；只做检查与预览，不会真的发短信。",
                fontSize = 13.sp, lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sections.forEachIndexed { index, section ->
                    item(key = "${section.key}_header") {
                        if (index > 0) Spacer(Modifier.height(4.dp))
                        Text(
                            "${if (section.allOk) "✓" else "!"} ${section.title}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (section.allOk) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    items(section.items, key = { "${section.key}_${it.key}" }) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (item.ok) MiuixTheme.colorScheme.surfaceVariant
                                    else MiuixTheme.colorScheme.onErrorContainer.copy(alpha = 0.08f)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text(
                                    if (item.ok) "✓" else "✗",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.ok) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.error,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    item.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                item.detail,
                                fontSize = 12.sp, lineHeight = 17.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }

                item(key = "preview_sos") {
                    Spacer(Modifier.height(8.dp))
                    Text("求助短信内容预览", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
                    Spacer(Modifier.height(4.dp))
                    PreviewBlock(ElderSelfCheck.sosPreviewBody(medicalSummary))
                }
                if (checkInPreview != null) {
                    item(key = "preview_checkin") {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "报平安短信内容预览（自动报平安与家人指令回复相同）",
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk,
                        )
                        Spacer(Modifier.height(4.dp))
                        PreviewBlock(checkInPreview)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (needPermissions) {
                    AppButton(
                        text = "去权限管理",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onDismiss()
                            onOpenPermissions()
                        },
                    )
                }
                AppButton(text = "完成", modifier = Modifier.weight(1f), onClick = onDismiss)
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
            fontSize = 12.sp, lineHeight = 17.sp,
            fontFamily = FontFamily.Default,
            color = MiuixTheme.colorScheme.onSurface,
        )
    }
}

/**
 * v1.4.8：每日自动报平安的发送时间设置弹窗（HH:mm，复用吃药时间的校验规则）。
 */
@Composable
internal fun ElderAutoCheckInTimeDialog(
    currentTime: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var raw by remember { mutableStateOf(currentTime) }
    val normalized = ElderMeds.normalizeTime(raw)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f).widthIn(max = ElderTabletLayout.DIALOG_MAX_WIDTH_DP.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(20.dp),
        ) {
            Text("自动报平安发送时间", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "每天到这个时间自动给家人发一条报平安（24 小时制，如 20:00）。",
                fontSize = 13.sp, lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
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

/**
 * v1.4.9：微信推送令牌（SPT）设置——家人在 WxPusher App 里复制自己的令牌粘贴进来。
 * 令牌校验用 [ElderWxPusher.isValidSpt]（纯函数），格式不对时禁止保存。
 */
@Composable
internal fun ElderWxSptDialog(
    currentSpt: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var raw by remember { mutableStateOf(currentSpt) }
    val valid = ElderWxPusher.isValidSpt(raw)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f).widthIn(max = ElderTabletLayout.DIALOG_MAX_WIDTH_DP.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(20.dp),
        ) {
            Text("微信推送令牌（SPT）", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "设置步骤：\n1. 家人在手机上安装「WxPusher」App 并登录；\n2. 在 WxPusher App「我的 → SPT」复制推送令牌（SPT_ 开头）；\n3. 粘贴到下面保存，并在 WxPusher App 里绑定微信接收渠道。",
                fontSize = 13.sp, lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))
            TextField(
                value = raw,
                onValueChange = { raw = it },
                label = "SPT_ 开头的推送令牌",
                modifier = Modifier.fillMaxWidth(),
            )
            if (raw.trim().isNotEmpty() && !valid) {
                Spacer(Modifier.height(6.dp))
                Text("令牌格式不对：应以 SPT_ 开头，只含字母、数字、下划线", fontSize = 12.sp, color = MiuixTheme.colorScheme.error)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "说明：报平安 / 每日自动报平安优先发微信，发不出去自动回落短信；紧急求助短信照发，同时尽力推一条微信。开启后正文（含位置）会经 WxPusher 服务器中转。",
                fontSize = 12.sp, lineHeight = 17.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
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
                    enabled = valid,
                    modifier = Modifier.weight(1f),
                    onClick = { onSave(raw.trim()) },
                )
            }
        }
    }
}
