package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderWxMessagePhrases
import top.yukonga.miuix.kmp.basic.Text

/**
 * v1.2.0：微信快捷亲情留言的话术选择弹窗（大字、可多选点错再改）。
 * 选定后由调用方打开该家人的微信聊天框并预填，长辈自己点「发送」。
 */
@Composable
internal fun WxMessagePhraseDialog(
    contactName: String,
    fontTier: Int,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(ElderBg)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                "给${contactName}留言",
                fontSize = tierSp(26, fontTier),
                fontWeight = FontWeight.Bold,
                color = ElderInk,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "点一句想说的话，微信会帮您写好，再点「发送」就行",
                fontSize = tierSp(15, fontTier),
                color = ElderSubInk,
            )
            Spacer(Modifier.height(12.dp))
            ElderWxMessagePhrases.phrases.forEach { phrase ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ElderCard)
                        .clickable(onClickLabel = "留言：$phrase") { onPick(phrase) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        phrase,
                        fontSize = tierSp(21, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderInk,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ElderAccentFill)
                        .clickable(onClickLabel = "取消留言") { onDismiss() }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "不发了",
                        fontSize = tierSp(19, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderOnAccent,
                    )
                }
                Spacer(Modifier.width(10.dp))
                // 右侧占位保持按钮整行平衡；此处不需要第二个动作
                Box(modifier = Modifier.weight(1f)) { Spacer(Modifier.height(0.dp)) }
            }
        }
    }
}
