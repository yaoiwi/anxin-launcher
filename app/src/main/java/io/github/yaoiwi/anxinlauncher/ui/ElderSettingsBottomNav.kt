package io.github.yaoiwi.anxinlauncher.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderSettingsTabs
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 子女设置底部纯色导航栏的单项数据 */
@Immutable
internal data class SettingsBottomNavItem(
    val icon: ImageVector,
    val label: String,
    val badge: Boolean = false,
)

/**
 * v0.15.42：子女设置底部纯色圆角胶囊导航栏（替代液态玻璃方案）。
 * - 保留用户认可的 5 个 Miuix 官方图标与全宽等分大间距（每格约 64.8dp）
 * - 不透明实底 + 浅灰圆角选中块 + 深色粗体选中字（方案 B 中性风），不叠模糊、不做折射
 * - 只做 150ms 颜色淡入淡出，不做漂移气泡、拖拽换 Tab 或按压放大，减少误触
 * - 每次点击保留 CLOCK_TICK 轻震动；Android 8+ 所有机型外观与手感一致
 */
@Composable
internal fun ElderSettingsSolidBottomBar(
    selectedTabIndex: () -> Int,
    onTabSelected: (Int) -> Unit,
    items: List<SettingsBottomNavItem>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val view = LocalView.current
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val selectedTextColor = MiuixTheme.colorScheme.onSurface
    val unselectedColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.68f)
    val surfaceColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 1f)
    val borderColor = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.12f else 0.08f)
    // 方案 B：浅灰选中底（白胶囊上约 6% 灰）+ 深色选中字，不用蓝色块
    val selectedPillColor = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.14f else 0.06f)
    val capsuleShape = RoundedCornerShape(28.dp)
    val itemShape = RoundedCornerShape(18.dp)

    val barWidthDp = ElderTabletLayout.settingsBarWidthDp(
        with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }.value,
    )
    Box(
        modifier = modifier
            .width(barWidthDp.dp)
            .padding(
                start = ElderSettingsTabs.BAR_OUTER_MARGIN_DP.dp,
                end = ElderSettingsTabs.BAR_OUTER_MARGIN_DP.dp,
                bottom = ElderSettingsTabs.BAR_BOTTOM_MARGIN_DP.dp +
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 6.dp, shape = capsuleShape, clip = false)
                .background(surfaceColor, capsuleShape)
                .border(width = 1.dp, color = borderColor, shape = capsuleShape)
                .height(ElderSettingsTabs.BAR_HEIGHT_DP.dp)
                .selectableGroup()
                .padding(
                    horizontal = ElderSettingsTabs.BAR_HORIZONTAL_PADDING_DP.dp,
                    vertical = ElderSettingsTabs.BAR_VERTICAL_PADDING_DP.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val selected = selectedTabIndex() == index
                val backgroundColor by animateColorAsState(
                    targetValue = if (selected) selectedPillColor else Color.Transparent,
                    animationSpec = tween(durationMillis = 150),
                    label = "settingsNavBg",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) selectedTextColor else unselectedColor,
                    animationSpec = tween(durationMillis = 150),
                    label = "settingsNavTint",
                )
                val interactionSource = remember { MutableInteractionSource() }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = selected,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onTabSelected(index)
                            },
                        )
                        .padding(horizontal = 3.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CompositionLocalProvider(LocalContentColor provides contentColor) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .clip(itemShape)
                                .background(backgroundColor),
                            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(25.dp),
                                )
                                if (item.badge) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 5.dp, y = (-3).dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE53935)),
                                    )
                                }
                            }
                            Text(
                                text = item.label,
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Visible,
                            )
                        }
                    }
                }
            }
        }
    }
}
