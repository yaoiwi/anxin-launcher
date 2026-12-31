package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import io.github.yaoiwi.anxinlauncher.ElderWxPusher
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v1.4.10：微信通知整页设置（替代 v1.4.9 的弹窗——弹窗窗口太小，说明文字挤在一起）。
 *
 * 从「子女设置 → 远程看护 → 微信通知」点进来，整页滚动排版：
 *  - 开关：报平安 / 每日自动报平安优先发微信，失败自动回落短信；紧急求助短信照发外加微信推送
 *  - 令牌（SPT）：粘贴家人在 WxPusher App 里复制的推送令牌，保存前实时校验格式
 *  - 发送测试：一条测试消息验证令牌与接收渠道
 *  - 说明：设置步骤、双通道规则与隐私提示（正文经 WxPusher 中转、每日公众号额度）
 * 返回键 / 顶栏「返回」回到设置页，改动即时生效（开关直接写偏好）。
 */
@Composable
internal fun ElderWxNotifyPage(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ElderPrefs(context) }
    var enabled by remember { mutableStateOf(prefs.wxNotifyEnabled) }
    var spt by remember { mutableStateOf(prefs.wxPusherSpt) }
    val sptValid = ElderWxPusher.isValidSpt(spt)
    val sptChanged = spt.trim() != prefs.wxPusherSpt

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // —— 顶栏：返回 + 标题 ——
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "‹ 返回",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = SettingsAccent,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "微信通知",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = SettingsInk,
            )
        }

        // —— 内容区独立滚动 ——
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Text(
                "报平安和紧急求助除了短信，还可以推送到家人微信：免费、不容易漏看，短信永远兜底。",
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
                                    "报平安 / 每日自动报平安优先发微信（发不出去自动回落短信）；紧急求助短信照发，同时尽力推一条微信"
                                else
                                    "开启后报平安和求助除了短信，还会推送到家人微信；需先在下方填入家人的 WxPusher 推送令牌（SPT）",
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
                                if (next && !ElderWxPusher.isValidSpt(prefs.wxPusherSpt)) {
                                    elderToast(context, "先在下方填入微信推送令牌（SPT）再开启")
                                } else {
                                    prefs.wxNotifyEnabled = next
                                    enabled = next
                                    elderToast(
                                        context,
                                        if (next) "已开启：报平安优先发微信，失败自动回落短信"
                                        else "已关闭微信通知，全部走短信",
                                    )
                                }
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // —— 令牌（SPT）——
            AppCard {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text(
                        "微信推送令牌（SPT）",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsInk,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "设置步骤：\n1. 家人在手机上安装「WxPusher」App 并登录；\n2. 在 WxPusher App「我的 → SPT」复制推送令牌（SPT_ 开头）；\n3. 粘贴到下面保存，并在 WxPusher App 里绑定微信接收渠道。",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = SettingsSubInk,
                    )
                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = spt,
                        onValueChange = { spt = it },
                        label = "SPT_ 开头的推送令牌",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (spt.trim().isNotEmpty() && !sptValid) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "令牌格式不对：应以 SPT_ 开头，只含字母、数字、下划线",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row {
                        AppButton(
                            text = "保存令牌",
                            enabled = sptValid && sptChanged,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                prefs.wxPusherSpt = spt.trim()
                                elderToast(context, "令牌已保存；报平安将优先发微信，失败自动回落短信")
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
                            ElderWxPusher.sendAsync(
                                context,
                                "【安心桌面】微信通知测试成功：报平安和紧急求助会先推送到这里；推送不成功时会自动回落短信。",
                                "微信通知测试",
                            ) { ok ->
                                elderToast(
                                    context,
                                    if (ok) "测试消息已受理，请在家人的微信 / WxPusher 里确认收到"
                                    else "测试消息未受理：请检查令牌（SPT）和网络；短信兜底不受影响",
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
                        "· 报平安 / 每日自动报平安：优先发微信，推送失败自动回落短信\n· 紧急求助：短信永远先发（保命消息不赌微信），同时尽力推一条微信\n· 微信公众号渠道每人每天约 10 条额度，超限由短信兜底\n· 未配置令牌或关闭开关时，行为与之前完全一致（只发短信）",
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
                        "开启并配置令牌后，报平安正文（电量、吃药、位置链接）与求助正文会经 WxPusher 服务器中转到家人微信；除 WxPusher 外不经任何第三方，令牌只保存在本机。未配置时完全不联网。",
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
