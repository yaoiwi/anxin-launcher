package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back

/**
 * v1.4.13：设置二级页共享骨架——Miuix 标准返回栏 + 限宽内容区。
 * 内容区高度有界：页面内容可用 weight(1f) 让列表 / 滚动区占满剩余空间；
 * 横向 16dp 内边距统一在这里加，页面内容不用重复写。
 * 系统返回键由 ElderSettingsScreen 的集中 BackHandler 统一弹出顶层页。
 */
@Composable
internal fun SettingsSubPageScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    val windowWidthDp =
        with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val contentWidthDp = ElderTabletLayout.settingsContentWidthDp(windowWidthDp.value).dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg),
    ) {
        SmallTopAppBar(
            title = title,
            color = SettingsBg,
            titleColor = SettingsInk,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(imageVector = MiuixIcons.Back, contentDescription = "返回")
                }
            },
        )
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
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp),
            ) {
                content()
            }
        }
    }
}
