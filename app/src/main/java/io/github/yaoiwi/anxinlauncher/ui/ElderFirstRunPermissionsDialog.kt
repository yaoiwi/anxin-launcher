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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.15.49：首次使用时集中罗列本应用需要的全部权限，让子女一次允许或逐项允许。
 *  - 运行时权限（ElderPermissions.itemsFor）：可一次批量申请，也可逐项点「允许」；
 *  - 特殊授权（通知使用权、全屏提醒、无障碍、电池优化）：逐项跳系统设置开启，默认关闭、按需开启；
 *  - 通讯录权限不放进首次集中引导，只在「打电话 → 通讯录」按需单独申请。
 */
@Composable
internal fun ElderFirstRunPermissionsDialog(
    items: List<ElderPermissions.Item>,
    specialItems: List<ElderPermissions.SpecialItem>,
    permissionStatus: Map<String, Boolean>,
    specialStatus: Map<String, Boolean>,
    onGrantAll: () -> Unit,
    onGrantItem: (ElderPermissions.Item) -> Unit,
    onOpenSpecial: (ElderPermissions.SpecialItem) -> Unit,
    onOpenDefaultHome: () -> Unit,
    onOpenKeepAlive: () -> Unit,
    onDismiss: () -> Unit,
    hardDenied: Boolean = false,
    onOpenAppSettings: () -> Unit = {},
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = ElderTabletLayout.DIALOG_MAX_WIDTH_DP.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(20.dp),
        ) {
            Text("首次使用：需要的权限", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "请子女按用途一次允许，也可逐项点「允许」。不给权限不影响打电话、微信、家人等基础功能，" +
                    "以后可在「子女设置 → 权限管理」随时补开。通讯录只在打开「打电话 → 通讯录」时单独申请。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(modifier = Modifier.heightIn(max = elderDialogMaxHeightDp(285f).dp)) {
                if (hardDenied) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MiuixTheme.colorScheme.surfaceVariant)
                                .padding(12.dp),
                        ) {
                            Text(
                                "有权限被设为「不再询问」，再点「允许」系统不会再弹窗；请到系统设置里手动开启。",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(8.dp))
                            AppButton(
                                text = "去系统设置开启权限",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = onOpenAppSettings,
                            )
                        }
                    }
                }
                item {
                    Text(
                        "一、可一次允许（${items.size} 项）",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                items(items, key = { it.key }) { item ->
                    ElderPermissionRow(
                        item = item,
                        granted = ElderPermissions.isGranted(item, permissionStatus),
                        onGrant = { onGrantItem(item) },
                        upgradeAvailable = ElderPermissions.needsUpgrade(item, permissionStatus),
                    )
                }
                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "二、系统设置里单独开启（按功能需要）",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                items(specialItems, key = { it.key }) { item ->
                    ElderSpecialPermissionRow(
                        title = item.title,
                        reason = item.reason,
                        granted = specialStatus[item.key] == true,
                        onGrant = { onOpenSpecial(item) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            AppButton(
                text = "一次允许全部（${items.size} 项）",
                modifier = Modifier.fillMaxWidth(),
                enabled = items.any { !ElderPermissions.isGranted(it, permissionStatus) },
                onClick = onGrantAll,
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(text = "去设默认桌面", modifier = Modifier.weight(1f), onClick = onOpenDefaultHome)
                AppButton(text = "去设置保活", modifier = Modifier.weight(1f), onClick = onOpenKeepAlive)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "提示：部分手机切换默认桌面后会把导航方式恢复成三键导航（系统固定行为）；" +
                    "若想用手势导航，可在系统设置里改回。",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(8.dp))
            AppButton(text = "完成", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
