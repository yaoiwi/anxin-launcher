package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderAboutContent
import io.github.yaoiwi.anxinlauncher.ElderBackupHint
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderSettingsKeywords as K
import io.github.yaoiwi.anxinlauncher.ElderSettingsTabs
import top.yukonga.miuix.kmp.basic.Text

/**
 * v1.1.3：子女设置页后半部分分组（长辈界面 / PIN / 备份与恢复 / 关于）。
 *
 * 机械拆分，界面文案与交互与拆分前一致；状态从 [ElderSettingsState] 读写。
 */
/** v1.1.3：拆出的「长辈界面」分组（桌面字号 / 界面颜色 / 磁贴主题与大小 / 动态轮播 / 天气）。 */
@Composable
internal fun ElderSettingsLookSection(
    state: ElderSettingsState,
    darkThemeMode: String,
    systemDark: Boolean,
    onDarkModeChange: (String) -> Unit,
) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_LOOK, search.active)) return
    if (!state.sLook) return
    // —— 长辈界面（v0.2.0） ——
    Text("长辈界面", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
            var shownLook = false
            if (search.rowVisible(K.FONT, state.allLook)) {
                Text(
                    "桌面字号",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SettingsInk,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "当前：${ElderFontTier.label(state.fontTier)}。只放大长辈桌面（时钟、磁贴、家人页、求助页），不影响本页和系统字体。",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = SettingsSubInk,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(ElderFontTier.STANDARD, ElderFontTier.LARGE, ElderFontTier.XLARGE)
                        .forEach { tier ->
                            val selected = tier == ElderFontTier.clamp(state.fontTier)
                            Box(
                                modifier =
                                    Modifier.weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) SettingsHintBg else SettingsSegmentOff
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 0.dp,
                                            color =
                                                if (selected) SettingsAccent else Color.Transparent,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable {
                                            state.prefs.fontTier = tier
                                            state.fontTier = tier
                                            elderToast(
                                                state.context,
                                                "桌面字号已设为「${ElderFontTier.label(tier)}」，回桌面即生效",
                                            )
                                        },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text =
                                        if (selected) "${ElderFontTier.label(tier)} ✓"
                                        else ElderFontTier.label(tier),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) SettingsAccent else SettingsInk,
                                )
                            }
                        }
                }
                shownLook = true
            }
            if (search.rowVisible(K.DARK_MODE, state.allLook)) {
                if (shownLook) {
                    Spacer(Modifier.height(14.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
                    Spacer(Modifier.height(14.dp))
                }
                Text(
                    "界面颜色",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SettingsInk,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "当前：${ElderGuard.darkModeSummary(darkThemeMode, systemDark)}。跟随系统时会随手机深色模式自动切换，也可手动固定浅色或深色；只影响安心桌面、家人页、求助页、子女设置和 PIN 验证页，不改系统主题。",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = SettingsSubInk,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                            ElderGuard.DARK_MODE_SYSTEM to "跟随系统",
                            ElderGuard.DARK_MODE_LIGHT to "浅色",
                            ElderGuard.DARK_MODE_DARK to "深色",
                        )
                        .forEach { (mode, label) ->
                            val selected = ElderGuard.normalizeDarkMode(darkThemeMode) == mode
                            Box(
                                modifier =
                                    Modifier.weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) SettingsHintBg else SettingsSegmentOff
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 0.dp,
                                            color =
                                                if (selected) SettingsAccent else Color.Transparent,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable(enabled = !selected) { onDarkModeChange(mode) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (selected) "$label ✓" else label,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) SettingsAccent else SettingsInk,
                                    maxLines = 1,
                                )
                            }
                        }
                }
                shownLook = true
            }
            if (search.rowVisible(K.HOME_STYLE, state.allLook)) {
                if (shownLook) {
                    Spacer(Modifier.height(14.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
                    Spacer(Modifier.height(14.dp))
                }
                // v0.4.3：磁贴主题——两种桌面风格可随时切换
                Text(
                    "磁贴主题",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SettingsInk,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "当前：${ElderHomeStyle.label(state.homeStyle)}。Windows 磁贴：顶部固定大时钟 + 纯平色块动态磁贴，底部名称常驻；客厅大屏：客厅大屏风格，深色底 + 2 列圆角大块图标，标签常驻块下方；简约卡片：白底圆角一行一张。长按卡片可换颜色、改名字。",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = SettingsSubInk,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                            ElderHomeStyle.WINDOWS to "Windows 磁贴",
                            ElderHomeStyle.BIG_ICON to "客厅大屏",
                            ElderHomeStyle.CLASSIC to "简约卡片",
                        )
                        .forEach { (style, label) ->
                            val selected = style == ElderHomeStyle.clamp(state.homeStyle)
                            Box(
                                modifier =
                                    Modifier.weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) SettingsHintBg else SettingsSegmentOff
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 0.dp,
                                            color =
                                                if (selected) SettingsAccent else Color.Transparent,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable {
                                            state.prefs.homeStyle = style
                                            state.homeStyle = style
                                            elderToast(
                                                state.context,
                                                "磁贴主题已设为「${ElderHomeStyle.label(style)}」，回桌面即生效",
                                            )
                                        },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (selected) "$label ✓" else label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) SettingsAccent else SettingsInk,
                                    maxLines = 1,
                                )
                            }
                        }
                }

                Spacer(Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
                Spacer(Modifier.height(14.dp))

                Text(
                    "磁贴大小",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SettingsInk,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "仅「Windows 开始屏幕」主题生效。默认「统一大磁贴」：每行两块等大正方形，整齐好认；也可选「大小混排」（小方、宽条、大方块交错拼图），或长按桌面磁贴单独定大小。",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = SettingsSubInk,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0 to "统一大磁贴", 1 to "大小混排").forEach { (modeVal, modeName) ->
                        val selected = state.tileSizeMode == modeVal
                        Box(
                            modifier =
                                Modifier.weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) SettingsHintBg else SettingsSegmentOff
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 0.dp,
                                        color = if (selected) SettingsAccent else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        state.prefs.tileSizeMode = modeVal
                                        state.tileSizeMode = state.prefs.tileSizeMode
                                        elderToast(state.context, "磁贴大小已设为「${modeName}」，回桌面即生效")
                                    },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (selected) "$modeName ✓" else modeName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) SettingsAccent else SettingsInk,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "动态磁贴轮播",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (state.liveTileRotate) "已开启：吃药时间、未接来电、家人名字等会在磁贴上半区慢速切换；底部名称永远不动"
                            else "已关闭（默认）：磁贴上半区固定显示图标，不自动翻面；需要看动态信息可点右边开启",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    AppButton(
                        text = if (state.liveTileRotate) "关闭" else "开启",
                        onClick = {
                            val next = !state.liveTileRotate
                            state.prefs.liveTileRotate = next
                            state.liveTileRotate = next
                        },
                    )
                }

                shownLook = true
            }
            if (search.rowVisible(K.WEATHER, state.allLook)) {
                if (shownLook) {
                    Spacer(Modifier.height(14.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
                    Spacer(Modifier.height(14.dp))
                }
                ActionRow(
                    title = "天气（显示在大时间旁）",
                    summary = state.weatherSummaryLine(),
                    onClick = { state.showWeatherSettings = true },
                )
                shownLook = true
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** v1.1.3：拆出的「子女设置 PIN 保护」分组。 */
@Composable
internal fun ElderSettingsPinSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_PIN, search.active)) return
    if (!state.sPin) return
    // —— PIN ——
    Text("子女设置 PIN 保护", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            var shown = false
            if (search.rowVisible(K.PIN, state.allPin)) {
                if (shown) SectionDivider()
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (state.pinEnabled) "PIN 保护：已开启" else "PIN 保护：未开启",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (state.pinEnabled) "进入本设置页需先输入密码；5 分钟内免重复输"
                            else "设置 6~8 位数字密码，开启后进入本设置页需先验证",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SettingsSubInk,
                        )
                    }
                    Spacer(Modifier.padding(start = 8.dp))
                    if (state.pinEnabled) {
                        AppButton(
                            text = "关闭",
                            onClick = {
                                state.prefs.pinEnabled = false
                                state.pinEnabled = false
                                elderToast(state.context, "已关闭 PIN 保护（密码保留，随时可再开）")
                            },
                        )
                    } else {
                        AppButton(
                            text = "开启",
                            onClick = {
                                if (state.prefs.hasPin) {
                                    state.prefs.pinEnabled = true
                                    state.pinEnabled = true
                                    elderToast(state.context, "已开启 PIN 保护")
                                } else {
                                    state.showPinEdit = true
                                }
                            },
                        )
                    }
                }
                shown = true
            }
            if (search.rowVisible(K.PIN, state.allPin)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "设置 / 修改 PIN 密码",
                    summary =
                        (if (state.prefs.hasPin) "已设置（6~8 位数字，旧 4~5 位仍可用）" else "未设置密码（6~8 位数字）") +
                            " · 密码提示：" +
                            (if (state.pinHintSaved.isNotBlank()) state.pinHintSaved
                            else "未设置（可顺手填一条帮自己回忆）"),
                    onClick = { state.showPinEdit = true },
                )

                shown = true
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** v1.1.3：拆出的「备份与恢复」分组。 */
@Composable
internal fun ElderSettingsBackupSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_BACKUP, search.active))
        return
    if (!state.sBackup) return
    // —— 备份与恢复（v0.4.0） ——
    Text("备份与恢复", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            var shown = false
            if (search.rowVisible(K.EXPORT_BACKUP, state.allBackup)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "导出备份",
                    summary =
                        ElderBackupHint.exportSummary(
                            state.lastBackupAt,
                            System.currentTimeMillis(),
                        ),
                    onClick = { state.showExportDialog = true },
                )
                shown = true
            }
            if (search.rowVisible(K.IMPORT_BACKUP, state.allBackup)) {
                if (shown) SectionDivider()
                ActionRow(
                    title = "导入恢复",
                    summary = "从备份文件恢复卡片、信息卡、家人和界面偏好（加密备份会先问口令）；会覆盖当前配置（PIN 不受影响）",
                    onClick = {
                        state.importLauncher.launch(
                            arrayOf("application/json", "text/plain", "application/octet-stream")
                        )
                    },
                )

                shown = true
            }
        }
    }
    Spacer(Modifier.height(20.dp))
}

/** v1.3.2：拆出的「关于」分组——作者 / 项目主页 / 检查更新 / 问题反馈 / 开源许可 / 使用说明 / 更新日志 / 隐私政策。 */
@Composable
internal fun ElderSettingsAboutSection(state: ElderSettingsState) {
    val search = state.search
    if (!ElderSettingsTabs.showGroup(state.selectedSettingsTab, K.TITLE_ABOUT, search.active))
        return
    if (!state.sAbout) return
    // v0.7.8 收进一个入口；v1.3.2 参照 VpnAutoSwitch 的关于页铺开成条目组，
    // 不做「第三方许可全文」——许可与致谢统一走「开源项目与许可」弹窗
    val context = state.context
    Text("关于", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    AppCard {
        Column {
            ActionRow(
                title = "yaoiwi",
                summary = "github.com/yaoiwi",
                onClick = { openCreditLink(context, ElderAboutContent.DEV_URL) },
            )
            ActionRow(
                title = "项目主页",
                summary = "github.com/yaoiwi/anxin-launcher",
                onClick = { openCreditLink(context, ElderAboutContent.REPO_URL) },
            )
            ActionRow(
                title = "检查更新",
                summary = ElderAboutContent.checkUpdateSummary(
                    io.github.yaoiwi.anxinlauncher.BuildConfig.VERSION_NAME,
                ),
                onClick = { openCreditLink(context, ElderAboutContent.RELEASES_URL) },
            )
            ActionRow(
                title = "问题反馈",
                summary = "提交 Issue，或查看已知问题",
                onClick = { openCreditLink(context, ElderAboutContent.ISSUES_URL) },
            )
            ActionRow(
                title = "开源项目与许可",
                summary = ElderAboutContent.OPEN_SOURCE_SUMMARY,
                onClick = { state.showCredits = true },
            )
            ActionRow(
                title = "使用说明与工作原理",
                summary = "主要功能、触发条件与实现方式",
                onClick = {
                    state.aboutText = "使用说明与工作原理" to ElderAboutContent.usageText()
                },
            )
            ActionRow(
                title = "更新日志",
                summary = "各版本主要变化",
                onClick = {
                    state.aboutText = "更新日志" to ElderAboutContent.changelog(context)
                },
            )
            ActionRow(
                title = "隐私政策",
                summary = "纯本地、不上传；数据存放与删除方式",
                onClick = {
                    state.aboutText = "隐私政策" to ElderAboutContent.privacyText()
                },
            )
        }
    }
}
