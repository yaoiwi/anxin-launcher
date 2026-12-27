package io.github.yaoiwi.anxinlauncher.ui

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout

/**
 * 弹窗在平板横屏下的高度上限（手机保持原设置值不变），供 ui 包内的 Composable 调用。
 *
 * 这里必须读屏幕 Configuration，而不是 LocalWindowInfo.current.containerSize：
 * 弹窗使用 usePlatformDefaultWidth = false，窗口尺寸取决于内容本身，若拿内容高度再按比例
 * 反推上限会在重组中不断缩小；Configuration 还能在横竖屏切换时正确触发重组。
 */
@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
internal fun elderDialogMaxHeightDp(phoneMaxDp: Float): Float {
    val cfg = LocalConfiguration.current
    return ElderTabletLayout.dialogMaxHeightDp(phoneMaxDp, cfg.screenWidthDp, cfg.screenHeightDp)
}
