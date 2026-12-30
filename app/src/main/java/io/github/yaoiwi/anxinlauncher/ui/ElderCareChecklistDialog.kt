package io.github.yaoiwi.anxinlauncher.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderCareChecklist
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** v1.1.5：适老化系统设置清单弹窗。系统开关由子女在本机或微信内逐项设置， 这里只提供跳转、文字指引与完成进度（只存本机，不联网、不代改系统设置）。 */
@Composable
internal fun ElderCareChecklistDialog(
    doneRaw: String,
    onDoneChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var done by remember { mutableStateOf(ElderCareChecklist.parseDone(doneRaw)) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth(0.92f)
                    .widthIn(max = ElderTabletLayout.DIALOG_MAX_WIDTH_DP.dp)
                    .heightIn(max = elderDialogMaxHeightDp(640f).dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MiuixTheme.colorScheme.surface)
                    .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Text("适老化系统设置清单", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "这些开关在系统设置或微信里，本应用不代改。点「去设置」跳转后按说明调好，回来勾选即可；进度只存本机。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                ElderCareChecklist.summary(ElderCareChecklist.formatDone(done)),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                items(ElderCareChecklist.ITEMS, key = { it.id }) { item ->
                    val doneItem = item.id in done
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(item.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            item.detail,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppButton(
                                text = item.actionLabel,
                                onClick = { openCareItem(context, item) },
                            )
                            AppButton(
                                text = if (doneItem) "已设置 ✓" else "标记完成",
                                onClick = {
                                    done = if (doneItem) done - item.id else done + item.id
                                    onDoneChange(ElderCareChecklist.formatDone(done))
                                },
                            )
                        }
                    }
                    SectionDivider()
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "完成", onClick = onDismiss)
            }
        }
    }
}

private fun openCareItem(context: Context, item: ElderCareChecklist.CareItem) {
    val intent =
        when {
            item.settingsAction != null ->
                Intent(item.settingsAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            item.packageName != null ->
                context.packageManager.getLaunchIntentForPackage(item.packageName)
            else -> null
        }
    val ok =
        try {
            if (intent != null) {
                context.startActivity(intent)
                true
            } else false
        } catch (_: Throwable) {
            false
        }
    if (!ok) {
        Toast.makeText(context, "这台手机没有对应入口，请按文字说明手动设置", Toast.LENGTH_SHORT).show()
    }
}
