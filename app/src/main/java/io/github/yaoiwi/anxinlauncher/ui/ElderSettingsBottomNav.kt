package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import io.github.yaoiwi.anxinlauncher.ElderSettingsTabs
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 五个导航图标路径（24×24 视口，Material 几何轮廓，无第三方图标包依赖）
private const val ICON_HOME = "M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z"
private const val ICON_GRID =
    "M4 8h4V4H4v4zm6 12h4v-4h-4v4zm-6 0h4v-4H4v4zm0-6h4v-4H4v4zm6 0h4v-4h-4v4z" +
        "m6-10v4h4V4h-4zm-6 4h4V4h-4v4zm6 6h4v-4h-4v4zm0 6h4v-4h-4v4z"
private const val ICON_BELL =
    "M12 22c1.1 0 2-.9 2-2h-4c0 1.1.89 2 2 2zm6-6v-5c0-3.07-1.63-5.64-4.5-6.32V4" +
        "c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.64 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2z"
private const val ICON_CALL =
    "M6.62 10.79c1.44 2.83 3.76 5.14 6.59 6.59l2.2-2.2c.27-.27.67-.36 1.02-.24" +
        "1.12.37 2.33.57 3.57.57.55 0 1 .45 1 1V20c0 .55-.45 1-1 1-9.39 0-17-7.61-17-17" +
        "0-.55.45-1 1-1h3.5c.55 0 1 .45 1 1 0 1.25.2 2.45.57 3.57.11.35.03.74-.25 1.02l-2.2 2.2z"
private const val ICON_MORE =
    "M6 10c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm12 0c-1.1 0-2 .9-2 2s.9 2 2 2" +
        "2-.9 2-2-.9-2-2-2zm-6 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z"

private fun buildTabIcon(pathData: String): ImageVector =
    ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        PathParser().parsePathString(pathData).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()

/**
 * v0.15.39：子女设置底部导航栏（Miuix NavigationBar）。
 * 固定显示在设置内容区下方；最外层已加 safeDrawingPadding()，因此关闭组件自带的窗口边距避免叠加。
 */
@Composable
internal fun ElderSettingsBottomBar(
    selectedTab: Int,
    permissionsMissing: Boolean,
    onSelect: (Int) -> Unit,
) {
    val icons = remember {
        listOf(ICON_HOME, ICON_GRID, ICON_BELL, ICON_CALL, ICON_MORE).map { buildTabIcon(it) }
    }
    NavigationBar(
        modifier = Modifier,
        color = MiuixTheme.colorScheme.surface,
        showDivider = true,
        defaultWindowInsetsPadding = false,
    ) {
        ElderSettingsTabs.ALL.forEach { spec ->
            NavigationBarItem(
                selected = selectedTab == spec.index,
                onClick = { onSelect(spec.index) },
                icon = icons[spec.index],
                label = spec.label,
                badge = if (ElderSettingsTabs.showBadge(spec.index, permissionsMissing)) {
                    {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE53935)),
                        )
                    }
                } else null,
            )
        }
    }
}
