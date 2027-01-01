package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderAboutContent
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v1.3.2：关于页长文本弹窗（使用说明与工作原理 / 更新日志 / 隐私政策）。
 * 与开源致谢弹窗同一套视觉：限宽卡片 + 可滚动正文 + 右下关闭。
 */
@Composable
internal fun ElderAboutTextDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
) {
    // 更新日志按版本分段排版（版本标题 + 条目），不再把 Markdown 原文堆给长辈看
    val changelogEntries = remember(title, body) {
        if (title == "更新日志") ElderAboutContent.parseChangelog(body) else emptyList()
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f).widthIn(max = ElderTabletLayout.DIALOG_MAX_WIDTH_DP.dp)
                .heightIn(max = elderDialogMaxHeightDp(700f).dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (changelogEntries.isNotEmpty()) {
                    changelogEntries.forEachIndexed { index, entry ->
                        if (index > 0) {
                            Spacer(Modifier.height(14.dp))
                            Spacer(
                                Modifier.fillMaxWidth().height(1.dp)
                                    .background(SettingsSubInk.copy(alpha = 0.16f)),
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                        Text(
                            entry.heading,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                        )
                        Spacer(Modifier.height(8.dp))
                        entry.items.forEach { item ->
                            Text(
                                "• $item",
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                color = SettingsSubInk,
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                } else {
                    Text(
                        body,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = SettingsSubInk,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "关闭", onClick = onDismiss)
            }
        }
    }
}
