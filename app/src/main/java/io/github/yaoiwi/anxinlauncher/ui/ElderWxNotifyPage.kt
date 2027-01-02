package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderPush
import io.github.yaoiwi.anxinlauncher.PushProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v1.4.10：推送通知整页设置（替代 v1.4.9 的弹窗——弹窗窗口太小，说明文字挤在一起）。
 * v1.4.17 起从只支持 PushPlus 扩展为多渠道推送；v1.5.0 报平安改为全通道同时发送——PushPlus、Bark、企业微信机器人、钉钉、飞书、Server酱、
 * Telegram、自定义 Webhook，每个通道可展开配置、启用 / 停用与单独发送测试。
 *
 * 从「子女设置 → 远程看护 → 消息推送」点进来，整页滚动排版：
 *  - 开关：远程推送总开关；
 *  - 发送规则：报平安所有已启用推送通道同时发、任一成功就不发短信、全失败才回落短信；紧急求助短信与所有已启用推送同时发；
 *  - 推送通道：8 个通道折叠列表（顶部显示已启用数量与名称），点开填配置、保存并启用、发送测试；
 *    v1.5.1 起发送测试受理成功会自动保存并启用该通道，避免填完误以为已生效；
 *  - 说明：发送规则与隐私提示。
 * 顶栏「返回」或系统返回键回到设置页（v1.4.13 起骨架 + 设置页集中 BackHandler 统一处理），
 * 改动即时生效（保存通道配置时直接写偏好）。
 */
@Composable
internal fun ElderWxNotifyPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { ElderPrefs(context) }
    var enabled by remember { mutableStateOf(prefs.wxNotifyEnabled) }
    var expanded by remember { mutableStateOf<PushProvider?>(null) }
    var editValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var refresh by remember { mutableStateOf(0) }

    SettingsSubPageScaffold(title = "消息推送", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                "报平安和紧急求助除了短信，还可以推送到家人手机：支持 PushPlus、Bark、企业微信机器人、钉钉、飞书、Server酱、Telegram 和自定义 Webhook，免费、不容易漏看。报平安和自动报平安会把所有已添加的通道都发一遍，任一成功就不发短信，全部失败才回落短信；紧急求助一旦触发，短信和所有已启用的推送通道同时发送，最大程度确保家人收到。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = SettingsSubInk,
            )
            Spacer(Modifier.height(12.dp))

            // —— 总开关 ——
            AppCard {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (enabled) "远程推送：已开启" else "远程推送：未开启",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SettingsInk,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                if (enabled)
                                    "报平安所有已启用通道同时发、任一成功就不发短信；紧急求助短信与所有通道同时发"
                                else
                                    "开启后报平安所有已启用通道同时发、任一成功就不发短信；需先在下方配置并启用至少一个通道",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = SettingsSubInk,
                            )
                        }
                        Spacer(Modifier.padding(start = 8.dp))
                        AppButton(
                            text = if (enabled) "关闭" else "开启",
                            onClick = {
                                val next = !enabled
                                if (next && ElderPush.enabledProviders(prefs).isEmpty()) {
                                    elderToast(context, "先在下方配置并启用至少一个推送通道")
                                } else {
                                    prefs.wxNotifyEnabled = next
                                    enabled = next
                                    refresh++
                                    elderToast(
                                        context,
                                        if (next) "已开启远程推送：紧急求助将同时发短信与推送"
                                        else "已关闭远程推送，全部走短信",
                                    )
                                }
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // —— 发送规则（v1.5.0：报平安与紧急求助规则固定，无需选择顺序） ——
            AppCard {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text(
                        "发送规则",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsInk,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "· 报平安 / 每日自动报平安：所有已启用推送通道同时发送，任一通道成功就不再发短信；全部失败才回落短信\n" +
                            "· 紧急求助：短信与所有已启用推送通道同时发送，保命消息不赌单条链路，任一通道失败都不影响其它通道\n" +
                            "· 可同时启用多个通道；各平台有免费额度或频率限制，某个通道超限只影响该通道，短信照常兜底\n" +
                            "· 未配置推送通道或关闭总开关时，报平安与紧急求助照常只发短信",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = SettingsSubInk,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            // —— 推送通道列表 ——
            val enabledList = remember(refresh) { ElderPush.enabledProviders(prefs) }
            AppCard {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text(
                        "推送通道（可同时启用多个）",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsInk,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "点通道展开填写配置：保存后自动启用；可单独发送测试验证。添加并启用多个通道后，报平安与紧急求助都会发给所有已启用的通道。",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = SettingsSubInk,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (enabledList.isEmpty()) "当前没有已启用的通道"
                        else "已启用 ${enabledList.size} 个：${enabledList.joinToString("、") { it.label }}",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        fontWeight = if (enabledList.isEmpty()) FontWeight.Normal else FontWeight.SemiBold,
                        color = if (enabledList.isEmpty()) SettingsSubInk else MiuixTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            for (provider in PushProvider.values()) {
                val open = expanded == provider
                val configured = remember(refresh, provider) {
                    ElderPush.isConfigured(provider, prefs.pushConfig(provider))
                }
                val channelEnabled = remember(refresh, provider) {
                    prefs.isPushChannelEnabled(provider)
                }
                AppCard {
                    Column(Modifier.fillMaxWidth()) {
                        // 通道标题行：点击展开 / 收起
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (open) {
                                        expanded = null
                                    } else {
                                        expanded = provider
                                        editValues = provider.fields.associate {
                                            it.key to prefs.pushField(provider, it.key)
                                        }
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    provider.label,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SettingsInk,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    when {
                                        channelEnabled && configured -> "已启用 ▾"
                                        channelEnabled && !configured -> "配置不完整 ▾"
                                        configured -> "已配置未启用 ▾"
                                        else -> "未配置 ▾"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = if (channelEnabled && configured) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (channelEnabled && configured) MiuixTheme.colorScheme.primary else SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                provider.summary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = SettingsSubInk,
                            )
                        }

                        if (open) {
                            val error = ElderPush.validateConfig(provider, editValues)
                            val anyInput = editValues.values.any { it.trim().isNotEmpty() }
                            Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 14.dp)) {
                                Text(
                                    provider.guide,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = SettingsSubInk,
                                )
                                Spacer(Modifier.height(10.dp))
                                for (field in provider.fields) {
                                    TextField(
                                        value = editValues[field.key].orEmpty(),
                                        onValueChange = { v ->
                                            editValues = editValues + (field.key to v)
                                        },
                                        label = field.label,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "示例：${field.placeholder}",
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = SettingsSubInk,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                                if (anyInput && error != null) {
                                    Text(
                                        error,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        color = MiuixTheme.colorScheme.error,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AppButton(
                                        text = "保存并启用",
                                        enabled = error == null,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            prefs.setPushFields(provider, editValues)
                                            prefs.setPushChannelEnabled(provider, true)
                                            refresh++
                                            elderToast(context, "已保存并启用：${provider.label}")
                                        },
                                    )
                                    AppButton(
                                        text = "发送测试",
                                        enabled = error == null,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            // v1.5.1：先保存配置；测试受理成功后自动启用，避免填完测试通过却忘了点「保存并启用」
                                            prefs.setPushFields(provider, editValues)
                                            refresh++
                                            elderToast(context, "正在通过${provider.label}发送测试…")
                                            ElderPush.sendToProvider(
                                                context,
                                                provider,
                                                editValues,
                                                "【安心桌面】推送测试：${provider.label} 配置可用。报平安与紧急求助将按设置通过该通道推送。",
                                                "推送测试",
                                            ) { ok ->
                                                if (ok) {
                                                    prefs.setPushChannelEnabled(provider, true)
                                                    refresh++
                                                    elderToast(context, "${provider.label}测试已受理并已自动启用，请在接收端确认收到")
                                                } else {
                                                    elderToast(
                                                        context,
                                                        "${provider.label}测试未受理：配置已保存但未启用，请检查配置和网络；短信兜底不受影响",
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                                if (channelEnabled) {
                                    Spacer(Modifier.height(8.dp))
                                    AppButton(
                                        text = "停用此通道",
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            prefs.setPushChannelEnabled(provider, false)
                                            refresh++
                                            elderToast(context, "已停用：${provider.label}")
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(4.dp))

            // —— 隐私说明 ——
            AppCard {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text(
                        "隐私说明",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsInk,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "开启并配置通道后，报平安正文（电量、吃药、位置链接）与求助正文会经所选推送服务（PushPlus、Bark、企业微信、钉钉、飞书、Server酱、Telegram 或你填写的 Webhook 地址）中转给家人；各通道配置只保存在本机，不会上传到别处。未配置时完全不联网。",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = SettingsSubInk,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
