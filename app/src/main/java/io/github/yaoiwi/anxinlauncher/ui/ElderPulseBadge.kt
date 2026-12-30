package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderStartScreenLogic
import top.yukonga.miuix.kmp.basic.Text

/** 未接来电 / 未读短信的呼吸闪红角标（参考 BIG Launcher 的未接按钮闪红）： 比静态数字更容易被视力衰退的长辈在余光里发现；count<=0 时不渲染、不启动动画。 */
@Composable
internal fun ElderPulseBadge(
    count: Int,
    modifier: Modifier = Modifier,
    background: Color = Color(0xFFD83B01),
    contentColor: Color = Color.White,
    shape: Shape = RectangleShape,
    padHorizontal: Dp = 7.dp,
    padVertical: Dp = 3.dp,
    fontSize: TextUnit = 13.sp,
) {
    if (count <= 0) return
    val transition = rememberInfiniteTransition(label = "elderPulseBadge")
    val alpha by
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.38f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(650, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "elderPulseBadgeAlpha",
        )
    Box(
        modifier =
            modifier
                .graphicsLayer { this.alpha = alpha }
                .clip(shape)
                .background(background)
                .padding(horizontal = padHorizontal, vertical = padVertical),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = ElderStartScreenLogic.badgeText(count),
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
        )
    }
}
