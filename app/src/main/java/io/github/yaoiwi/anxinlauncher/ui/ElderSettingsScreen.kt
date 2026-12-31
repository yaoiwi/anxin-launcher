package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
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

    // v1.4.12：二级页导航——点进出整页、返回回列表（页面内 BackHandler 接管系统返回键）；
    // 切换带滑动转场；整页之上仍可叠加权限引导等弹窗（ElderSettingsDialogs 保持渲染）
    val subPage =
        when {
            state.showWxSpt -> SettingsSubPage.WX_NOTIFY
            state.showSelfCheck -> SettingsSubPage.SELF_CHECK
            state.showKeepAlive -> SettingsSubPage.KEEP_ALIVE
            else -> null
        }

    // v0.15.45：平板横屏表单限宽居中，避免一行文字与开关相隔过远；手机保持全宽
    val mainContent: @Composable () -> Unit = {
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
                // 13 个分组按原顺序排列，各自内部判断当前 Tab 与搜索可见性
                // v1.4.0：PIN 引导收进体检清单「PIN 保护」项与「更多」里的 PIN 分组，不再重复横幅提示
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
    }

    // v1.4.12：设置列表 ↔ 二级页切换带滑动转场（进：新页从右滑入；退：旧页向右滑出），
    // 与主流 NavHost / Miuix NavDisplay 的页面转场观感一致
    AnimatedContent(
        targetState = subPage,
        transitionSpec = {
            val forward = targetState != null
            val enter = slideInHorizontally(tween(220)) { full -> if (forward) full else -full / 2 } +
                fadeIn(tween(220))
            val exit = slideOutHorizontally(tween(220)) { full -> if (forward) -full / 3 else full } +
                fadeOut(tween(220))
            enter togetherWith exit
        },
        label = "settingsSubPage",
    ) { page ->
        when (page) {
            SettingsSubPage.WX_NOTIFY -> ElderWxNotifyPage(onBack = { state.showWxSpt = false })
            SettingsSubPage.SELF_CHECK ->
                ElderSelfCheckPage(
                    onOpenPermissions = { state.showPermissionGuide = true },
                    onBack = { state.showSelfCheck = false },
                    refreshKey = state.permissionVersion,
                )
            SettingsSubPage.KEEP_ALIVE ->
                ElderKeepAlivePage(
                    status = state.keepAliveStatus,
                    onOpenDefaultHome = { openDefaultHomeSettings(state.context, state.roleLauncher) },
                    onIgnoreBattery = {
                        if (!ElderKeepAlive.requestIgnoreBatteryOptimization(state.context)) {
                            elderToast(state.context, "打不开电池优化页面，请到系统设置 → 电池 → 电池优化里把「安心桌面」设为「不限制」")
                        }
                    },
                    onOpenAutoStart = {
                        if (!ElderKeepAlive.openAutoStartSettings(state.context)) {
                            elderToast(state.context, "已打开应用信息页，请在里面找「自启动 / 后台管理」允许安心桌面")
                        }
                    },
                    onOpenAppDetails = { ElderKeepAlive.openAppDetails(state.context) },
                    onOpenFullScreenSettings = {
                        if (!ElderKeepAlive.openFullScreenIntentSettings(state.context)) {
                            elderToast(state.context, "打不开全屏提醒设置页，请到系统设置 → 应用 → 特殊应用权限 → 全屏通知里允许安心桌面")
                        }
                    },
                    onBack = { state.showKeepAlive = false },
                )
            null -> mainContent()
        }
    }

    // 全部设置弹窗（导出/导入口令、PIN、磁贴、家人、吃药、提醒、SOS 接收人、体检、天气、保活、权限、自检等；二级页之上也可叠加）
    ElderSettingsDialogs(state, onDarkModeChange)
}

/** v1.4.12：设置二级页（整页接管设置界面）；null 表示设置列表主页 */
private enum class SettingsSubPage { WX_NOTIFY, SELF_CHECK, KEEP_ALIVE }
