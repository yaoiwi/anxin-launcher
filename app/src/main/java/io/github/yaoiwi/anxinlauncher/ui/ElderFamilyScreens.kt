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
 * 拨号：
 *  - 默认（[direct] = false，读取 ElderPrefs.directDial 默认值）跳系统拨号盘（ACTION_DIAL），老人按一下绿色拨号键即可拨出；
 *  - 只有子女在设置里开启「一键直拨」并已授予 CALL_PHONE 时才走 ACTION_CALL 直接呼出；
 *  - 直接呼出失败（权限被撤/厂商限制）自动回落系统拨号盘，保证电话一定能打；
 *  - v1.1.1：[video] = true 表示老人在家人/联系人页明确选了「打视频」，拨出后由无障碍在系统通话界面自动点一次「视频通话」；
 *    默认 false（打语音）绝不会自动点视频。无障碍未连接时仍照常拨打语音并提示。
 */
internal fun dialPhone(
    context: Context,
    rawPhone: String,
    direct: Boolean = ElderPrefs(context).directDial,
    video: Boolean = false,
): Boolean {
    val phone = ElderFamily.normalizePhone(rawPhone)
    if (!ElderFamily.isValidPhone(phone)) {
        Toast.makeText(context, "号码不对，请联系子女检查", Toast.LENGTH_SHORT).show()
        return false
    }
    val startVideoWatch: () -> Unit = {
        if (video) {
            val watching = io.github.yaoiwi.anxinlauncher.VideoCallAuto.onDialStarted(true)
            if (!watching) {
                Toast.makeText(
                    context,
                    "视频通话需先开启「安心桌面通话助手」无障碍，本次先按语音拨打",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }
    // v1.1.2：任何新拨号先取消上一次尚未触发的视频自动点，避免串到下一通语音电话上
    // （如果是本次选「打视频」且拨出成功，下面 startVideoWatch 会重新启动等待）
    io.github.yaoiwi.anxinlauncher.VideoCallAuto.cancel()
    // v0.12.0：记录从安心桌面发起拨号，挂断后 15 分钟内自动回桌面
    io.github.yaoiwi.anxinlauncher.ElderCallReturn.markLaunchedFromHome(context)
    if (direct && context.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
        try {
            val callIntent = Intent(Intent.ACTION_CALL, Uri.fromParts("tel", phone, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            // v0.7.3：沿用系统默认电话卡，避免双卡每次弹窗选卡
            io.github.yaoiwi.anxinlauncher.ElderCallSim.applyDefaultSim(context, callIntent)
            context.startActivity(callIntent)
            // v1.1.1：只有明确选「打视频」时才启动自动点视频通话
            startVideoWatch()
            return true
        } catch (_: Throwable) { /* 回落拨号盘 */ }
    }
    val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // v0.7.3：未开启一键直拨时也把系统默认卡带给拨号盘，减少二次选卡
    io.github.yaoiwi.anxinlauncher.ElderCallSim.applyDefaultSim(context, intent)
    return try {
        context.startActivity(intent)
        // 走系统拨号盘时同样启动等待：老人按下绿色拨号键、通话界面出现后自动点「视频通话」
        startVideoWatch()
        true
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "没有找到拨号应用，请手动拨打 $phone", Toast.LENGTH_LONG).show()
        false
    } catch (_: Throwable) {
        Toast.makeText(context, "打开拨号失败，请手动拨打 $phone", Toast.LENGTH_LONG).show()
        false
    }
}

/**
 * 家人头像：有本地照片显示照片，否则显示姓名首字（色块 + 白字）。
 * v0.14.3：支持 [circleBg] 指定首字圆底色——在纯色磁贴上用同色系深一档的圆底，
 * 避免绿色磁贴里冒出随机蓝/紫圆圈。
 */
@Composable
internal fun FamilyAvatar(
    contact: FamilyContact,
    size: Dp,
    textSize: TextUnit,
    modifier: Modifier = Modifier,
    circleBg: Color? = null,
) {
    val context = LocalContext.current
    val file = remember(contact.avatarFile) { FamilyAvatars.file(context, contact.avatarFile) }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = contact.avatarFile) {
        value = if (file == null) null else withContext(Dispatchers.IO) {
            ElderPhotoDecode.decodeFile(file.absolutePath)
        }
    }
    val bmp = bitmap
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                when {
                    bmp != null -> ElderSegmentOff
                    circleBg != null -> circleBg
                    else -> elderAvatarColor(contact.name)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = ElderReadAloud.avatarDescription(contact.name),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = ElderFamily.avatarText(contact.name),
                fontSize = textSize,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

/** 整行大按钮：返回桌面 / 我没事，返回桌面 */
@Composable
internal fun BigActionButton(
    text: String,
    fontTier: Int,
    modifier: Modifier = Modifier,
    background: Color = ElderAccentFill,
    contentColor: Color = ElderOnAccent,
    corner: Dp = 20.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(bigButtonHeightDp(fontTier))
            .clip(RoundedCornerShape(corner))
            .background(background)
            .clickable(onClickLabel = text, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = tierSp(22, fontTier),
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/**
 * 家人页（长辈桌面内全屏浮层）：大头像 + 姓名 + 号码，点整张卡片即拨号（默认进拨号盘，开启一键直拨后直接呼出）。
 * 参考乐龄桌面 / BaldPhone 的「亲情联系人」：只放最常打的几个人，不做搜索、不做列表层级。
 */
@Composable
internal fun FamilyOverlay(
    contacts: List<FamilyContact>,
    fontTier: Int,
    wpTiles: Boolean,
    onDial: (String, Boolean) -> Unit,
    onOpenSos: () -> Unit,
    onBack: () -> Unit,
) {
    // v1.1.1：和微信通话一样先选语音/视频，再点家人；默认语音，选「打视频」才在拨出后自动点高清视频通话
    var video by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ElderBg)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("家人", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(4.dp))
        Text(
            if (contacts.isEmpty()) "还没有添加家人" else "先选打语音还是打视频（这是电话视频通话，不是微信视频），再点家人",
            fontSize = tierSp(16, fontTier),
            color = ElderSubInk,
        )
        Spacer(Modifier.height(10.dp))
        if (contacts.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (wpTiles) 8.dp else 12.dp),
            ) {
                CallModeButton(
                    label = "打语音",
                    selected = !video,
                    fontTier = fontTier,
                    wpTiles = wpTiles,
                    modifier = Modifier.weight(1f),
                    selectedBg = ElderWpTiles.dial,
                    onClick = { video = false },
                )
                CallModeButton(
                    label = "打视频",
                    selected = video,
                    fontTier = fontTier,
                    wpTiles = wpTiles,
                    modifier = Modifier.weight(1f),
                    selectedBg = ElderWpTiles.dial,
                    onClick = { video = true },
                )
            }
            VideoCallAssistHint(video, fontTier)
            Spacer(Modifier.height(12.dp))
        } else {
            Spacer(Modifier.height(4.dp))
        }

        if (contacts.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (wpTiles) 0.dp else 24.dp))
                    .background(if (wpTiles) elderColors.chromeFill else ElderCard)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "还没有家人",
                        fontSize = tierSp(28, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = if (wpTiles) elderColors.chromeInk else ElderInk,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "请子女在「子女设置 → 管理家人」里添加。\n添加后会显示在这里，点一下就能拨号。",
                        fontSize = tierSp(17, fontTier),
                        lineHeight = tierSp(27, fontTier),
                        color = if (wpTiles) elderColors.chromeInkMuted else ElderSubInk,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            // v0.14.2：防误触，老人家人二级页只显示家人卡片，不再放「添加联系人」入口
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (wpTiles) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (wpTiles) 8.dp else 12.dp),
            ) {
                items(contacts, key = { it.id }) { contact ->
                    FamilyContactCard(contact, fontTier, wpTiles, video) { onDial(contact.phone, video) }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        // v0.6.0 紧急求助从首页移到家人页底部：老人找家人时就在同一页，仍要长按 2 秒，避免误触
        SosHoldButton(
            modifier = Modifier.fillMaxWidth().height(bigButtonHeightDp(fontTier)),
            fontTier = fontTier,
            corner = if (wpTiles) 0.dp else 20.dp,
            onTrigger = onOpenSos,
        )
        Spacer(Modifier.height(10.dp))
        BigActionButton(
            text = "返回桌面",
            fontTier = fontTier,
            background = if (wpTiles) elderColors.chromeFill else ElderAccentFill,
            contentColor = if (wpTiles) elderColors.chromeInk else ElderOnAccent,
            corner = if (wpTiles) 0.dp else 20.dp,
            onClick = onBack,
        )
    }
}

@Composable
private fun FamilyContactCard(
    contact: FamilyContact,
    fontTier: Int,
    wpTiles: Boolean,
    video: Boolean,
    onClick: () -> Unit,
) {
    val avatar = when (fontTier) {
        ElderFontTier.XLARGE -> 72.dp
        ElderFontTier.LARGE -> 68.dp
        else -> 64.dp
    }
    val cardHeight = when (fontTier) {
        ElderFontTier.XLARGE -> 206.dp
        ElderFontTier.LARGE -> 194.dp
        else -> 182.dp
    }
    // v0.7.0：Windows 磁贴主题下，家人卡片改为纯平色块（家人口板色 + 白字），与首页磁贴一致
    val context = LocalContext.current
    val bg = if (wpTiles) ElderWpTiles.familyColor(contact.name) else ElderCard
    val ink = if (wpTiles) ElderWpTiles.onTile else ElderInk
    val subInk = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk
    val hint = if (wpTiles) ElderWpTiles.onTile else ElderAccent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 24.dp))
            .background(bg)
            .combinedClickable(
                onClickLabel = if (video) "给${contact.name}打视频" else "给${contact.name}打语音",
                onLongClickLabel = "朗读家人姓名",
                onClick = onClick,
                onLongClick = {
                    ElderSpeech.speak(context, ElderReadAloud.spokenPerson(contact.name, contact.phone))
                },
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        FamilyAvatar(
            contact = contact, size = avatar, textSize = tierSp(28, fontTier),
            circleBg = if (wpTiles) Color.Black.copy(alpha = 0.20f) else null,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = contact.name,
            fontSize = tierSp(24, fontTier),
            fontWeight = FontWeight.Bold,
            color = ink,
            maxLines = 1,
        )
        Text(
            text = contact.phone,
            fontSize = tierSp(12, fontTier),
            color = subInk,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            if (video) "点一下打视频" else "点一下打语音",
            fontSize = tierSp(14, fontTier),
            fontWeight = FontWeight.SemiBold,
            color = hint,
        )
    }
}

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
