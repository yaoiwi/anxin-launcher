package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderBackup
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v1.1.2：从 ElderSettingsScreen 拆出的「确认导入备份」弹窗（只负责确认界面和摘要文案）。
 * 真正的恢复逻辑仍留在设置页（需要写入二十多项本地状态），通过 [onConfirm] 回调执行。
 */
@Composable
internal fun ElderImportConfirmDialog(
    data: ElderBackup.BackupData,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = ElderTabletLayout.DIALOG_MAX_WIDTH_DP.dp).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text("确认导入备份？", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "将恢复 ${data.tiles.size} 张桌面卡片、${data.family.size} 位家人" +
                    (if (data.avatars.isNotEmpty()) "（含 ${data.avatars.size} 张头像）" else "") +
                    (if (!io.github.yaoiwi.anxinlauncher.ElderInfoCards.isEmpty(data.infoCard)) "、1 张信息卡" else "") +
                    (if (data.prefs.pushChannels.isNotEmpty()) "、消息推送与自动报平安设置" else "") +
                    "，并覆盖当前配置。PIN 密码不受影响。",
                fontSize = 14.sp, lineHeight = 21.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "确认导入", onClick = onConfirm)
            }
        }
    }
}
