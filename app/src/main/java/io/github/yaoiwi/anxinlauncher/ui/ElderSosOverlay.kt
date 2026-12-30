package io.github.yaoiwi.anxinlauncher.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderPhotoDecode
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderReadAloud
import io.github.yaoiwi.anxinlauncher.ElderSosAutoCall
import io.github.yaoiwi.anxinlauncher.ElderSpeech
import io.github.yaoiwi.anxinlauncher.FamilyAvatars
import io.github.yaoiwi.anxinlauncher.FamilyContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text

/**
 * 紧急求助页：120 / 110 / 119 三个大按钮 + 家人快速拨号 + 明显退出按钮。
 * 防误触：入口（家人页底部）需要长按约 2 秒；开启自动免提拨号时还有 5 秒可取消倒计时，
 * 倒计时内点一下提示条即可取消，其余号码仍需手动点按才会打开拨号盘。
 */
@Composable
internal fun SosOverlay(
    contacts: List<FamilyContact>,
    fontTier: Int,
    wpTiles: Boolean,
    onDial: (String) -> Unit,
    infoCard: io.github.yaoiwi.anxinlauncher.ElderInfoCard = io.github.yaoiwi.anxinlauncher.ElderInfoCard(),
    onOpenInfoCard: (() -> Unit)? = null,
    smsStatus: io.github.yaoiwi.anxinlauncher.ElderSosSms.SosSmsStatus? = null,
    autoCallRecipient: FamilyContact? = null,
    onAutoDial: ((String) -> Unit)? = null,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var autoCallCancelled by remember(autoCallRecipient) { mutableStateOf(false) }
    var autoCallStartedAt by remember(autoCallRecipient) { mutableLongStateOf(System.currentTimeMillis()) }
    var autoCallNow by remember(autoCallRecipient) { mutableLongStateOf(autoCallStartedAt) }
    val remainingMs = ElderSosAutoCall.remainingMs(autoCallStartedAt, autoCallNow)

    // 求助页保持亮屏，方便长辈看清号码与取消按钮
    DisposableEffect(Unit) {
        var ctx: android.content.Context? = context
        var activity: android.app.Activity? = null
        while (ctx != null) {
            if (ctx is android.app.Activity) { activity = ctx; break }
            ctx = (ctx as? android.content.ContextWrapper)?.baseContext
        }
        val window = activity?.window
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LaunchedEffect(autoCallRecipient, autoCallStartedAt, autoCallCancelled) {
        if (autoCallCancelled || autoCallRecipient == null || onAutoDial == null) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            autoCallNow = now
            val left = ElderSosAutoCall.remainingMs(autoCallStartedAt, now)
            if (ElderSosAutoCall.shouldAutoDial(left, false, true)) {
                autoCallNow = autoCallStartedAt + ElderSosAutoCall.CANCEL_WINDOW_MS
                onAutoDial(autoCallRecipient.phone)
                break
            }
            kotlinx.coroutines.delay(200L)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ElderBg)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("紧急求助", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderDanger)
        Spacer(Modifier.height(4.dp))
        Text(
            "点一下号码，打开拨号界面后按绿色拨号键",
            fontSize = tierSp(15, fontTier),
            color = ElderSubInk,
        )
        if (smsStatus != null) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (wpTiles) 0.dp else 14.dp))
                    .background(
                        (if (smsStatus.isError) ElderDanger else ElderAccent).copy(alpha = 0.14f)
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    smsStatus.text,
                    fontSize = tierSp(15, fontTier),
                    lineHeight = tierSp(21, fontTier),
                    fontWeight = FontWeight.SemiBold,
                    color = if (smsStatus.isError) ElderDanger else ElderInk,
                )
            }
        }
        if (autoCallRecipient != null && onAutoDial != null) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (wpTiles) 0.dp else 14.dp))
                    .background(ElderDanger.copy(alpha = 0.14f))
                    .clickable(
                        onClickLabel = if (remainingMs > 0L && !autoCallCancelled) "取消自动拨号" else "重新倒计时",
                    ) {
                        if (remainingMs > 0L) {
                            autoCallCancelled = true
                        } else {
                            autoCallCancelled = false
                            autoCallStartedAt = System.currentTimeMillis()
                            autoCallNow = autoCallStartedAt
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    ElderSosAutoCall.statusText(autoCallRecipient, remainingMs, autoCallCancelled),
                    fontSize = tierSp(16, fontTier),
                    lineHeight = tierSp(22, fontTier),
                    fontWeight = FontWeight.SemiBold,
                    color = ElderDanger,
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EmergencyNumberCard("120", "急救", fontTier, wpTiles, Modifier.weight(1f)) { onDial("120") }
            EmergencyNumberCard("110", "报警", fontTier, wpTiles, Modifier.weight(1f)) { onDial("110") }
            EmergencyNumberCard("119", "火警", fontTier, wpTiles, Modifier.weight(1f)) { onDial("119") }
        }

        Spacer(Modifier.height(14.dp))
        // 信息卡入口：只有子女填写过内容才显示（血型/病史对急救人员最有用）
        if (onOpenInfoCard != null && !io.github.yaoiwi.anxinlauncher.ElderInfoCards.isEmpty(infoCard)) {
            BigActionButton(
                text = "查看信息卡（住址 / 病史）",
                fontTier = fontTier,
                background = if (wpTiles) ElderWpTiles.info else ElderCard,
                contentColor = if (wpTiles) ElderWpTiles.onTile else ElderInk,
                corner = if (wpTiles) 0.dp else 20.dp,
                onClick = onOpenInfoCard,
            )
            Spacer(Modifier.height(10.dp))
        }
        Text("联系家人", fontSize = tierSp(20, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(8.dp))

        if (contacts.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (wpTiles) 0.dp else 22.dp))
                    .background(if (wpTiles) elderColors.chromeFill else ElderCard)
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "还没有添加家人。\n请子女在「子女设置 → 家人」里添加，之后这里会显示家人的大按钮。",
                    fontSize = tierSp(17, fontTier),
                    lineHeight = tierSp(26, fontTier),
                    color = if (wpTiles) elderColors.chromeInkMuted else ElderSubInk,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (wpTiles) 8.dp else 10.dp),
            ) {
                items(contacts, key = { it.id }) { contact ->
                    SosContactRow(contact, fontTier, wpTiles) { onDial(contact.phone) }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        BigActionButton(
            text = "我没事，返回桌面",
            fontTier = fontTier,
            background = if (wpTiles) elderColors.chromeFill else ElderAccentFill,
            contentColor = if (wpTiles) elderColors.chromeInk else ElderOnAccent,
            corner = if (wpTiles) 0.dp else 20.dp,
            onClick = onBack,
        )
    }
}

@Composable
private fun EmergencyNumberCard(
    number: String,
    label: String,
    fontTier: Int,
    wpTiles: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val height = when (fontTier) {
        ElderFontTier.XLARGE -> 142.dp
        ElderFontTier.LARGE -> 132.dp
        else -> 122.dp
    }
    Column(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 22.dp))
            .background(if (wpTiles) ElderWpTiles.danger else ElderCard)
            .clickable(onClickLabel = "拨打${number}${label}", onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = number,
            fontSize = tierSp(34, fontTier),
            fontWeight = FontWeight.Bold,
            color = if (wpTiles) ElderWpTiles.onTile else ElderDanger,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontSize = tierSp(18, fontTier),
            fontWeight = FontWeight.SemiBold,
            color = if (wpTiles) ElderWpTiles.onTile else ElderInk,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "点击拨号",
            fontSize = tierSp(12, fontTier),
            color = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk,
        )
    }
}

@Composable
private fun SosContactRow(contact: FamilyContact, fontTier: Int, wpTiles: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val rowHeight = when (fontTier) {
        ElderFontTier.XLARGE -> 104.dp
        ElderFontTier.LARGE -> 98.dp
        else -> 92.dp
    }
    val avatar = when (fontTier) {
        ElderFontTier.XLARGE -> 66.dp
        ElderFontTier.LARGE -> 62.dp
        else -> 58.dp
    }
    val bg = if (wpTiles) ElderWpTiles.familyColor(contact.name) else ElderCard
    val ink = if (wpTiles) ElderWpTiles.onTile else ElderInk
    val subInk = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 22.dp))
            .background(bg)
            .combinedClickable(
                onClickLabel = "给${contact.name}拨号",
                onLongClickLabel = "朗读联系人姓名",
                onClick = onClick,
                onLongClick = {
                    ElderSpeech.speak(context, ElderReadAloud.spokenPerson(contact.name, contact.phone))
                },
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamilyAvatar(
            contact = contact, size = avatar, textSize = tierSp(26, fontTier),
            circleBg = if (wpTiles) Color.Black.copy(alpha = 0.20f) else null,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.name,
                fontSize = tierSp(24, fontTier),
                fontWeight = FontWeight.Bold,
                color = ink,
                maxLines = 1,
            )
            Text(
                text = contact.phone,
                fontSize = tierSp(15, fontTier),
                color = subInk,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "拨号",
            fontSize = tierSp(20, fontTier),
            fontWeight = FontWeight.Bold,
            color = if (wpTiles) ElderWpTiles.onTile else ElderAccent,
        )
    }
}
