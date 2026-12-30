package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderSettingsTabs
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Alarm
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.MoreCircle
import top.yukonga.miuix.kmp.icon.extended.Phone

/**
 * 「安心桌面」子女设置页：只做长辈桌面相关配置（默认桌面 / 磁贴 / PIN）。 与防护版「安心守护」完全解耦：本页不涉及 root、LSPosed、hosts、拦截开关。
 *
 * v1.1.3：原来 2200 行、所有状态与 13 个分组都挤在本文件的一个 @Composable 里； 现按职责拆分为：
 * - [ElderSettingsState] 全部状态、派生可见性与两三个纯计算辅助
 * - `ElderSettingsLaunchers.kt` 全部 ActivityResult 启动器与 ON_RESUME 刷新
 * - `ElderSettingsSectionsHome.kt` 常用 / 桌面 / 磁贴 / 家人 / 信息卡 / 吃药 / 长辈辅助
 * - `ElderSettingsSectionsCall.kt` 通话与微信 / 远程看护
 * - `ElderSettingsSectionsMore.kt` 长辈界面 / PIN / 备份与恢复 / 关于
 * - `ElderSettingsDialogs.kt` 全部设置弹窗 本文件只保留页面骨架（固定头部 + 滚动区 + 底部导航 + 弹窗入口），界面与行为不变。
 */
@Composable
fun ElderSettingsScreen(
    darkThemeMode: String,
    systemDark: Boolean,
    onDarkModeChange: (String) -> Unit,
    initialPanel: String? = null,
) {
    val context = LocalContext.current
    val state = rememberElderSettingsState(context, initialPanel)
    val search = state.search
    val settingsScroll = rememberScrollState()
    LaunchedEffect(state.selectedSettingsTab) { settingsScroll.scrollTo(0) }

    // v0.15.45：平板横屏表单限宽居中，避免一行文字与开关相隔过远；手机保持全宽
    val settingsWindowWidthDp =
        with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    Box(modifier = Modifier.fillMaxSize().background(SettingsBg)) {
        Column(
            modifier =
                Modifier.fillMaxHeight()
                    .width(ElderTabletLayout.settingsContentWidthDp(settingsWindowWidthDp.value).dp)
                    .align(Alignment.TopCenter)
        ) {
            // 固定头部：标题与搜索框在所有 Tab 下常驻（v0.15.40 去掉简介文字）
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp)
                        .padding(top = 14.dp)
            ) {
                Text(
                    "安心桌面 · 子女设置",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = SettingsInk,
                )

                // v0.13.0：设置页搜索框（输入即过滤下方设置分组，清空恢复全部）
                Spacer(Modifier.height(10.dp))
                TextField(
                    value = state.settingsQuery,
                    onValueChange = { state.settingsQuery = it },
                    label = "搜索设置（如：夜间勿扰、备份、权限、字号）",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (search.active) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (state.anyResult)
                                "已按「${state.settingsQuery.trim()}」筛选全部，清空后回到「${ElderSettingsTabs.label(state.selectedSettingsTab)}」"
                            else "没有找到相关设置，换个词试试",
                            fontSize = 13.sp,
                            color = SettingsSubInk,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "清空搜索",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsAccent,
                            modifier =
                                Modifier.clickable { state.settingsQuery = "" }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // 中间内容区独立滚动；底部留给 Miuix NavigationBar
            Column(
                modifier =
                    Modifier.weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(settingsScroll)
                        .padding(horizontal = 16.dp)
            ) {
                // 未开启 PIN 时给出提醒（默认不强制，避免第一次打开就被挡）；只放在「常用」Tab，搜索时隐藏
                if (
                    !state.pinEnabled &&
                        !search.active &&
                        state.selectedSettingsTab == ElderSettingsTabs.COMMON
                ) {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(SettingsHintBg)
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column {
                            Text(
                                "还没开启 PIN 保护",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SettingsInk,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "设置一个 6~8 位数字密码，进入设置页时需先验证（旧 4~5 位密码仍可使用）。",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = SettingsSubInk,
                            )
                            Spacer(Modifier.height(10.dp))
                            AppButton(text = "设置 PIN 并开启保护", onClick = { state.showPinEdit = true })
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }

                // 13 个分组按原顺序排列，各自内部判断当前 Tab 与搜索可见性
                ElderSettingsCommonSection(state)
                ElderSettingsDesktopSection(state)
                ElderSettingsTilesSection(state)
                ElderSettingsFamilySection(state)
                ElderSettingsInfoSection(state)
                ElderSettingsMedsSection(state)
                ElderSettingsAuxSection(state)
                ElderSettingsCallSection(state)
                ElderSettingsRemoteSection(state)
                ElderSettingsLookSection(state, darkThemeMode, systemDark, onDarkModeChange)
                ElderSettingsPinSection(state)
                ElderSettingsBackupSection(state)
                ElderSettingsAboutSection(state)

                Spacer(Modifier.height(ElderSettingsTabs.bottomSpacerDp(search.active).dp))
            }
        }

        // v0.15.42：纯色圆角胶囊底部导航栏（Miuix 官方图标 + 大间距 + 点击震动反馈）；搜索时隐藏
        if (ElderSettingsTabs.showBottomBar(search.active)) {
            val permissionsMissing =
                state.permissionStatus.values.count { it } < state.permissionItems.size
            ElderSettingsSolidBottomBar(
                selectedTabIndex = { state.selectedSettingsTab },
                onTabSelected = { state.selectedSettingsTab = it },
                items =
                    listOf(
                        SettingsBottomNavItem(
                            MiuixIcons.Home,
                            ElderSettingsTabs.label(ElderSettingsTabs.COMMON),
                            badge = permissionsMissing,
                        ),
                        SettingsBottomNavItem(
                            MiuixIcons.GridView,
                            ElderSettingsTabs.label(ElderSettingsTabs.LOOK),
                        ),
                        SettingsBottomNavItem(
                            MiuixIcons.Alarm,
                            ElderSettingsTabs.label(ElderSettingsTabs.REMIND),
                        ),
                        SettingsBottomNavItem(
                            MiuixIcons.Phone,
                            ElderSettingsTabs.label(ElderSettingsTabs.CALL),
                        ),
                        SettingsBottomNavItem(
                            MiuixIcons.MoreCircle,
                            ElderSettingsTabs.label(ElderSettingsTabs.MORE),
                        ),
                    ),
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // 全部设置弹窗（导出/导入口令、PIN、磁贴、家人、吃药、提醒、SOS 接收人、体检、天气、保活、权限、自检等）
    ElderSettingsDialogs(state, onDarkModeChange)
}
