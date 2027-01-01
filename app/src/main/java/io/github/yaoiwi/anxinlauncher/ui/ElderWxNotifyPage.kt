package io.github.yaoiwi.anxinlauncher.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderPushPlus
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v1.4.10：微信通知整页设置（替代 v1.4.9 的弹窗——弹窗窗口太小，说明文字挤在一起）。
 *
 * 从「子女设置 → 远程看护 → 微信通知」点进来，整页滚动排版：
 *  - 开关：微信通知总开关；发送顺序：报平安与紧急求助各自选择优先通道，成功即停、失败才切另一条
 *  - 令牌：粘贴家人在 pushplus.plus 官网复制的推送令牌（token），保存前实时校验格式
 *  - 发送测试：一条测试消息验证令牌与接收渠道
 *  - 说明：设置步骤、双通道规则与隐私提示（正文经 PushPlus 中转、需实名认证）
 * 顶栏「返回」或系统返回键回到设置页（v1.4.13 起骨架 + 设置页集中 BackHandler 统一处理），
 * 改动即时生效（开关直接写偏好）。
 */
@Composable
internal fun ElderWxNotifyPage(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ElderPrefs(context) }
    var enabled by remember { mutableStateOf(prefs.wxNotifyEnabled) }
    var token by remember { mutableStateOf(prefs.pushPlusToken) }
    var checkInWxFirst by remember { mutableStateOf(prefs.checkInWeChatFirst) }
    var sosWxFirst by remember { mutableStateOf(prefs.sosWeChatFirst) }
    val tokenValid = ElderPushPlus.isValidToken(token)
    val tokenChanged = token.trim() != prefs.pushPlusToken

    SettingsSubPageScaffold(title = "微信通知", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                "报平安和紧急求助除了短信，还可以推送到家人微信：免费、不容易漏看；按下方顺序二选一，成功即停、失败才切另一条。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = SettingsSubInk,
            )
            Spacer(Modifier.height(12.dp))

            // —— 开关 ——
            AppCard {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (enabled) "微信通知：已开启" else "微信通知：未开启",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SettingsInk,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                if (enabled)
                                    "报平安 / 每日自动报平安与紧急求助各自按下方「发送顺序」选一条先发，成功即停，失败才切另一条"
                                else
                                    "开启后报平安和求助除了短信，还会推送到家人微信；需先在下方填入家人的 PushPlus 推送令牌",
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
                                if (next && !ElderPushPlus.isValidToken(prefs.pushPlusToken)) {
                                    elderToast(context, "先在下方填入微信推送令牌再开启")
                                } else {
                                    prefs.wxNotifyEnabled = next
                                    enabled = next
                                    elderToast(
                                        context,
                                        if (next) "已开启微信通知：按下方发送顺序二选一发送"
                                        else "已关闭微信通知，全部走短信",
                                    )
                                }
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // —— 发送顺序（v1.4.14：两条链路各自可配，任一成功即停）——
            AppCard {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text(
                        "发送顺序（成功即停）",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsInk,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "每条链路选一个优先通道：先发优先通道，成功就不再发另一条；只有失败才切另一条补发。",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = SettingsSubInk,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("报平安 / 每日自动报平安", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        AppButton(
                            text = if (checkInWxFirst) "微信优先 ✓" else "微信优先",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                prefs.checkInWeChatFirst = true
                                checkInWxFirst = true
                                elderToast(context, "报平安改为微信优先：微信成功就不发短信")
                            },
                        )
                        AppButton(
                            text = if (!checkInWxFirst) "短信优先 ✓" else "短信优先",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                prefs.checkInWeChatFirst = false
                                checkInWxFirst = false
                                elderToast(context, "报平安改为短信优先：短信成功就不推微信")
                            },
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("紧急求助", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        AppButton(
                            text = if (!sosWxFirst) "短信优先 ✓" else "短信优先",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                prefs.sosWeChatFirst = false
                                sosWxFirst = false
                                elderToast(context, "紧急求助改为短信优先：短信成功就不推微信")
                            },
                        )
                        AppButton(
                            text = if (sosWxFirst) "微信优先 ✓" else "微信优先",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                prefs.sosWeChatFirst = true
                                sosWxFirst = true
                                elderToast(context, "紧急求助改为微信优先：微信成功就不发短信，失败才回落短信")
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // —— 令牌（token）——
            AppCard {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text(
                        "微信推送令牌（PushPlus token）",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsInk,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "设置步骤：\n1. 家人用微信扫码关注公众号「pushplus 推送加」；\n2. 在官网 www.pushplus.plus 用微信登录，首页复制自己的推送令牌（token）；\n3. 粘贴到下面保存。注意：PushPlus 要求完成实名认证后才能发消息。公众号只用来收消息，平时免打扰。",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = SettingsSubInk,
                    )
                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = token,
                        onValueChange = { token = it },
                        label = "PushPlus 推送令牌（token）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (token.trim().isNotEmpty() && !tokenValid) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "令牌格式不对：应为官网复制的 token（8–64 位字母数字）",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row {
                        AppButton(
                            text = "保存令牌",
                            enabled = tokenValid && tokenChanged,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                prefs.pushPlusToken = token.trim()
                                elderToast(context, "令牌已保存；可按下方顺序选择优先通道")
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // —— 发送测试 ——
            AppCard {
                Column {
                    ActionRow(
                        title = "发送测试微信",
                        summary = "给家人微信推一条测试消息，验证令牌与接收渠道；失败时短信兜底不受影响",
                        onClick = {
                            elderToast(context, "正在发送测试消息…")
                            ElderPushPlus.sendAsync(
                                context,
                                "【安心桌面】微信通知测试成功：报平安和紧急求助会先推送到这里；推送不成功时会自动回落短信。",
                                "微信通知测试",
                            ) { ok ->
                                elderToast(
                                    context,
                                    if (ok) "测试消息已受理，请在家人的微信「pushplus 推送加」公众号里确认收到"
                                    else "测试消息未受理：请检查令牌、实名认证和网络；短信兜底不受影响",
                                )
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            // —— 说明 ——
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
                        "· 报平安 / 每日自动报平安：" +
                            (if (checkInWxFirst) "微信优先，成功不发短信，失败回落短信" else "短信优先，成功不推微信，失败改推微信") + "\n" +
                            "· 紧急求助：" +
                            (if (sosWxFirst) "微信优先，成功不发短信，失败回落短信" else "短信优先（保命消息不赌微信），成功不推微信，短信全部失败才改推微信") + "\n" +
                            "· 每条链路只发成功的那一条，不会微信和短信重复发\n" +
                            "· 微信公众号渠道每人每天约 10 条额度，超限自动切另一条\n" +
                            "· 未配置令牌或关闭开关时，行为与之前完全一致（只发短信）",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = SettingsSubInk,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "隐私说明",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsInk,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "开启并配置令牌后，报平安正文（电量、吃药、位置链接）与求助正文会经 PushPlus 服务器中转到家人微信；除 PushPlus 外不经任何第三方，令牌只保存在本机。未配置时完全不联网。",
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
