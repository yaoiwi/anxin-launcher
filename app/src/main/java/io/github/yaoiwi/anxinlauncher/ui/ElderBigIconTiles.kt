package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderBigTileLogic
import io.github.yaoiwi.anxinlauncher.ElderLunar
import io.github.yaoiwi.anxinlauncher.ElderStartScreenLogic
import io.github.yaoiwi.anxinlauncher.ElderWeatherLogic
import io.github.yaoiwi.anxinlauncher.FamilyContact
import java.text.SimpleDateFormat
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import top.yukonga.miuix.kmp.basic.Text

/**
 * v0.15.36：「客厅大屏」主题固定配色（不随深浅色模式变化，深色底是这套主题的设计本身）。
 * 桌面整体会临时按深色语义色板渲染，弹窗与二级页同步深色。
 */
internal object ElderBigIconColors {
    val screenGradient = listOf(Color(0xFF1B2534), Color(0xFF0B0E15), Color(0xFF05070B))
    val ink = Color(0xFFFFFFFF)
    val date = Color(0xB3FFFFFF)
    val hint = Color(0x80FFFFFF)
    val label = Color(0xFFF6F7FA)
    val pillBg = Color(0x1FFFFFFF)
    val pillBorder = Color(0x33FFFFFF)
    val med = Color(0xFFFFD166)
    val reminder = Color(0xFFCFD6E2)
    val missed = Color(0xFFFF8F8F)
    val badgeBg = Color(0xFFFFFFFF)
    val badgeInk = Color(0xFF111315)
    val tileBorder = Color(0x1FFFFFFF)
    val tileGloss = Color(0x22FFFFFF)
}

private val bigGlyphPathCache = ConcurrentHashMap<String, Path>()

/**
 * Phosphor Fill 图形（256×256 视口）按白色实心绘制。
 * 路径只解析一次并缓存；解析失败返回空 Path，绝不抛异常影响桌面。
 */
@Composable
internal fun BigGlyph(
    pathData: String,
    size: Dp,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    val path = remember(pathData) {
        bigGlyphPathCache.getOrPut(pathData) {
            runCatching { PathParser().parsePathString(pathData).toPath() }.getOrDefault(Path())
        }
    }
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / ElderBigTileLogic.GLYPH_VIEWBOX
        withTransform({ scale(unit, unit, pivot = Offset.Zero) }) {
            drawPath(path, tint)
        }
    }
}

/**
 * 「客厅大屏」主题顶部：左侧大时间（点一下报时）、可选天气、右上角「设置」胶囊；
 * 下方日期 + 农历，以及吃药 / 日程 / 未接来电提醒和报时提示。
 */
@Composable
internal fun BigIconClockHeader(
    nowMillis: Long,
    fontTier: Int,
    weather: ElderWeatherLogic.WeatherReading?,
    nextMedLine: String?,
    nextReminderLine: String?,
    missedCount: Int,
    onSpeakTime: () -> Unit,
    onOpenMissed: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val fontScale = LocalDensity.current.fontScale
    val dateStr = SimpleDateFormat("M月d日 EEE", locale).format(Date(nowMillis))
    val lunarShort = remember(nowMillis / 60_000L) {
        val date = java.time.Instant.ofEpochMilli(nowMillis)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        ElderLunar.desktopText(date).substringBefore(" · ")
    }
    val dateLine = if (lunarShort.isBlank()) dateStr else "$dateStr · $lunarShort"
    val dateSize = (16.5f * ElderFontTier.scale(fontTier)).coerceAtMost(21f).sp

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        val availableWidthDp = maxWidth.value.toInt()
        val spec = remember(availableWidthDp, fontScale, weather != null) {
            ElderStartScreenLogic.startHeaderSpec(availableWidthDp, fontScale, weather != null)
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = SimpleDateFormat("HH:mm", locale).format(Date(nowMillis)),
                    fontSize = spec.timeSp.sp,
                    lineHeight = (spec.timeSp * 1.22f).sp,
                    fontWeight = FontWeight.Bold,
                    color = ElderBigIconColors.ink,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClickLabel = "语音报时", onClick = onSpeakTime),
                )
                WeatherInlineBlock(
                    weather = weather,
                    primarySp = spec.weatherPrimarySp,
                    rangeSp = spec.weatherRangeSp,
                    maxWidthDp = spec.weatherMaxWidthDp.toFloat(),
                    compactText = spec.compactWeatherText,
                    hideRange = spec.hideWeatherRange,
                    endPaddingDp = 10f,
                    darkBg = true,
                )
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(ElderBigIconColors.pillBg)
                        .clickable(onClickLabel = "打开子女设置", onClick = onOpenSettings)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "设置",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElderBigIconColors.ink,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = dateLine,
                fontSize = dateSize,
                fontWeight = FontWeight.Medium,
                color = ElderBigIconColors.date,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            if (nextMedLine != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = nextMedLine,
                    fontSize = dateSize,
                    fontWeight = FontWeight.Bold,
                    color = ElderBigIconColors.med,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (nextReminderLine != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = nextReminderLine,
                    fontSize = dateSize,
                    fontWeight = FontWeight.Medium,
                    color = ElderBigIconColors.reminder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (missedCount > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "有 $missedCount 个未接来电，点此回拨",
                    fontSize = dateSize,
                    fontWeight = FontWeight.Bold,
                    color = ElderBigIconColors.missed,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = "查看未接来电", onClick = onOpenMissed),
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = "🔊 点一下时间报时",
                fontSize = 12.sp,
                color = ElderBigIconColors.hint,
                maxLines = 1,
            )
        }
    }
}

/**
 * 「客厅大屏」主题磁贴：正方形圆角渐变块 + 居中白色实心图形（或已安装应用的真实图标 / 家人头像），
 * 标签常驻块下方。按下轻微缩小 + 变亮，不做位移。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BigIconTile(
    tileKey: String,
    label: String,
    avatar: FamilyContact?,
    gradient: ElderBigTileLogic.Gradient,
    glyphPath: String?,
    tileSize: Dp,
    fontTier: Int,
    badgeCount: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(110),
        label = "bigIconTilePress",
    )
    val shape = RoundedCornerShape(ElderBigTileLogic.TILE_CORNER_DP.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .combinedClickable(
                onClickLabel = "打开$label",
                onLongClickLabel = "编辑这张卡片",
                interactionSource = interaction,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(tileSize)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(gradient.startArgb), Color(gradient.endArgb)),
                    )
                )
                .then(if (pressed) Modifier.background(Color(0x18FFFFFF)) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            // 顶部柔光：让纯色渐变更接近 tvOS 图标的立体感
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(tileSize * 0.5f)
                    .background(
                        Brush.verticalGradient(
                            listOf(ElderBigIconColors.tileGloss, Color.Transparent)
                        )
                    ),
            )
            when {
                avatar != null -> FamilyAvatar(
                    contact = avatar,
                    size = tileSize * 0.54f,
                    textSize = (tileSize.value * 0.24f).sp,
                    circleBg = Color(0x33FFFFFF),
                )
                glyphPath != null -> BigGlyph(
                    pathData = glyphPath,
                    size = tileSize * 0.55f,
                    tint = Color.White,
                )
                else -> AppIcon(
                    packageName = tileKey,
                    size = tileSize * 0.60f,
                )
            }
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .height(24.dp)
                        .widthIn(min = 24.dp)
                        .clip(CircleShape)
                        .background(ElderBigIconColors.badgeBg)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ElderStartScreenLogic.badgeText(badgeCount),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElderBigIconColors.badgeInk,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(ElderBigTileLogic.LABEL_TOP_GAP_DP.dp))
        Text(
            text = label,
            fontSize = ElderBigTileLogic.labelSp(fontTier).sp,
            lineHeight = (ElderBigTileLogic.labelSp(fontTier) * 1.25f).sp,
            fontWeight = FontWeight.Bold,
            color = ElderBigIconColors.label,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        )
    }
}
