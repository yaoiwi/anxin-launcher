package io.github.yaoiwi.anxinlauncher.ui

import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.10.0：保活（保持运行）共用清单——设置页「保持运行」整页与首次向导第 2 步共用。
 * 系统能检测的项（默认桌面 / 电池优化 / 后台限制 / 通知）实时显示 ✓ 或按钮；
 * 检测不了的项（自启动 / 最近任务加锁）如实写明需要手动确认，不假装已完成。
 */
@Composable
internal fun KeepAliveChecklist(
    status: ElderKeepAlive.Status,
    onOpenDefaultHome: () -> Unit,
    onIgnoreBattery: () -> Unit,
    onOpenAutoStart: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenFullScreenSettings: () -> Unit,
) {
    val vendor = ElderKeepAlive.vendorOf(Build.MANUFACTURER)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ElderKeepAlive.checklist(status).forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MiuixTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        item.title + if (item.done) "  ✓" else "",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.reason,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (item.key == "autostart") {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            ElderKeepAlive.autoStartHint(vendor),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                when {
                    item.done -> AppButton(text = "已完成", enabled = false, onClick = {})
                    item.key == "home" -> AppButton(text = "去设置", onClick = onOpenDefaultHome)
                    item.key == "battery" -> AppButton(text = "去忽略", onClick = onIgnoreBattery)
                    item.key == "autostart" -> AppButton(text = "去设置", onClick = onOpenAutoStart)
                    item.key == "background" || item.key == "notifications" ->
                        AppButton(text = "去开启", onClick = onOpenAppDetails)
                    item.key == "fullscreen" ->
                        AppButton(text = "去开启", onClick = onOpenFullScreenSettings)
                    else -> {}
                }
            }
        }
    }
}

/**
 * v1.4.10：保活检查整页（替代原弹窗——弹窗窗口太小，逐项说明与厂商提示挤在一起）。
 *
 * 从「子女设置 → 保持运行（保活检查）」或配置清单「保活」项点进来：逐项检查并可跳转
 * 系统页面；返回键 / 顶栏「返回」回设置页。所有设置都走系统自带页面，不 root、不常驻后台服务。
 */
@Composable
internal fun ElderKeepAlivePage(
    status: ElderKeepAlive.Status,
    onOpenDefaultHome: () -> Unit,
    onIgnoreBattery: () -> Unit,
    onOpenAutoStart: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenFullScreenSettings: () -> Unit,
    onBack: () -> Unit,
) {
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
            title = "保持运行（保活检查）",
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
                "安心桌面设为默认桌面后，系统会优先保留；再花 1 分钟把下面几项做好，" +
                    "国产手机的一键清理、省电模式才不容易把提醒和微信助手杀掉。" +
                    "所有设置都走系统自带页面，不 root、不常驻后台服务。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = SettingsSubInk,
            )
            Spacer(Modifier.height(12.dp))

            KeepAliveChecklist(
                status = status,
                onOpenDefaultHome = onOpenDefaultHome,
                onIgnoreBattery = onIgnoreBattery,
                onOpenAutoStart = onOpenAutoStart,
                onOpenAppDetails = onOpenAppDetails,
                onOpenFullScreenSettings = onOpenFullScreenSettings,
            )
            Spacer(Modifier.height(24.dp))
            }
        }
    }
}
