package io.github.yaoiwi.anxinlauncher.ui

import androidx.core.net.toUri
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.net.Uri
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderBackupHint
import io.github.yaoiwi.anxinlauncher.ElderBattery
import io.github.yaoiwi.anxinlauncher.ElderBigTileLogic
import io.github.yaoiwi.anxinlauncher.ElderBatteryWatch
import io.github.yaoiwi.anxinlauncher.ElderBrightness
import io.github.yaoiwi.anxinlauncher.ElderCallTab
import io.github.yaoiwi.anxinlauncher.ElderDualAppLogic
import io.github.yaoiwi.anxinlauncher.ElderCallSim
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderHomeWarnings
import io.github.yaoiwi.anxinlauncher.ElderInfoCardStore
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import io.github.yaoiwi.anxinlauncher.ElderLog
import io.github.yaoiwi.anxinlauncher.ElderLunar
import io.github.yaoiwi.anxinlauncher.ElderMeds
import io.github.yaoiwi.anxinlauncher.ElderMedsStore
import io.github.yaoiwi.anxinlauncher.ElderMissedCalls
import io.github.yaoiwi.anxinlauncher.ElderMissedReminders
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderQrLauncher
import io.github.yaoiwi.anxinlauncher.ElderReminderAlarm
import io.github.yaoiwi.anxinlauncher.ElderReminder
import io.github.yaoiwi.anxinlauncher.ElderReminders
import io.github.yaoiwi.anxinlauncher.ElderRemindersStore
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.ElderSettingsActivity
import io.github.yaoiwi.anxinlauncher.ElderSosSms
import io.github.yaoiwi.anxinlauncher.ElderSpeech
import io.github.yaoiwi.anxinlauncher.ElderStartScreenLogic
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout
import io.github.yaoiwi.anxinlauncher.ElderTileStore
import io.github.yaoiwi.anxinlauncher.ElderTorch
import io.github.yaoiwi.anxinlauncher.FamilyContact
import io.github.yaoiwi.anxinlauncher.MissedCall
import io.github.yaoiwi.anxinlauncher.PackageLaunchTarget
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import io.github.yaoiwi.anxinlauncher.WeChatCallMode
import io.github.yaoiwi.anxinlauncher.WxDialFailureLogic
import io.github.yaoiwi.anxinlauncher.launchPackageTarget
import io.github.yaoiwi.anxinlauncher.queryLaunchableApps
import io.github.yaoiwi.anxinlauncher.queryPackageLaunchTargets
import io.github.yaoiwi.anxinlauncher.readPickedPhoneNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.layout.widthIn

/**
 * v1.1.7：从 ElderHomeContent 拆出的三套主题磁贴网格（Windows 拼图 / 客厅大屏 / 简约卡片）。
 * 只负责布局与渲染，点击、编辑与数据均由 HomeContent 通过回调/参数传入。
 */
@Composable
internal fun ColumnScope.ElderHomeTileGrid(
    context: Context,
    wpStyle: Boolean,
    bigIconStyle: Boolean,
    tiles: List<String>,
    tileLabels: Map<String, String>,
    tileColors: Map<String, Int>,
    prefs: ElderPrefs,
    familyList: List<FamilyContact>,
    infoCardName: String,
    fontTier: Int,
    now: Long,
    missedCount: Int,
    missedItemCount: Int,
    nextMedPair: Pair<String, String>?,
    nextReminderObj: ElderReminder?,
    medsAllDone: Boolean,
    onOpenFamily: () -> Unit,
    onEditTile: (String) -> Unit,
    onTileClick: (String) -> Unit,
) {
    if (wpStyle) {
        // v0.14.1 Windows 开始屏幕：4 列基准 2D 紧凑拼图（小方 1×1、宽条 2×1、大方块 2×2），底部名称固定
        val labelMap = remember(tiles, tileLabels) {
            tiles.associateWith { elderCardLabel(context, it, tileLabels) }
        }
        val gridKeys = remember(tiles) { ElderStartScreenLogic.ensureFamilyTile(tiles) }
        val modeNow = prefs.tileSizeMode
        val spanOverridesNow = prefs.tileSpanOverrides()
        val rotateOn = prefs.liveTileRotate
        val familyNames = remember(familyList) { familyList.map { it.name } }
        val hasTodayInfo = nextMedPair != null || nextReminderObj != null || medsAllDone

        BoxWithConstraints(modifier = Modifier.weight(1f, fill = true).fillMaxWidth()) {
            val containerW = maxWidth.value
            val startCols = ElderTabletLayout.startColumns(containerW)
            val laidOut = remember(
                gridKeys, modeNow, spanOverridesNow, labelMap, fontTier, containerW, startCols,
            ) {
                ElderStartScreenLogic.layoutBoxes(
                    keys = gridKeys,
                    sizeMode = modeNow,
                    overrides = spanOverridesNow,
                    labelLengths = labelMap.mapValues { it.value.length },
                    fontTier = fontTier,
                    containerWidthDp = containerW,
                    columns = startCols,
                )
            }
            val mosaicScroll = rememberScrollState()
            // v0.15.4：按真实纵向重叠关系合并成互不嵌套的行带，避免大小混排时高度被算小
            val mosaicRows = remember(laidOut.first) {
                ElderStartScreenLogic.verticalBands(laidOut.first)
            }
            val mosaicTargetH = ElderStartScreenLogic.peekViewportHeightDp(maxHeight.value, mosaicRows)
            StartMosaicGrid(
                boxes = laidOut.first,
                totalHeight = laidOut.second.dp,
                modifier = Modifier.height(mosaicTargetH.dp),
                scrollState = mosaicScroll,
            ) { b ->
                val isFallback = b.key == ElderStartScreenLogic.FALLBACK_FAMILY_KEY
                val key = if (isFallback) ElderGuard.ACTION_FAMILY else b.key
                val todayLive = if (isFallback) null else ElderStartScreenLogic.liveText(
                    key = ElderGuard.ACTION_TODAY,
                    missedCallCount = missedCount,
                    familyNames = familyNames,
                    nextMedTime = nextMedPair?.first,
                    nextMedName = nextMedPair?.second,
                    nextReminderTime = nextReminderObj?.time,
                    nextReminderTitle = nextReminderObj?.title,
                    medsAllDone = medsAllDone,
                )
                val live = if (isFallback) {
                    null
                } else if (key == ElderGuard.ACTION_TODAY) {
                    todayLive
                } else {
                    ElderStartScreenLogic.liveText(
                        key = key,
                        missedCallCount = missedCount,
                        familyNames = familyNames,
                        nextMedTime = null, nextMedName = null,
                        nextReminderTime = null, nextReminderTitle = null,
                        medsAllDone = medsAllDone,
                    )
                }
                val hasLive = !isFallback && if (key == ElderGuard.ACTION_TODAY) {
                    todayLive != null && hasTodayInfo
                } else {
                    ElderStartScreenLogic.hasLiveContent(key, missedCount, familyNames, false)
                }
                StartTileCard(
                    tileKey = key,
                    label = if (isFallback) "家人" else (labelMap[key] ?: key),
                    height = b.heightDp.dp,
                    skin = startTileSkin(key, tileColors[key]),
                    fontTier = fontTier,
                    avatar = if (isFallback) null else tileAvatarContact(key, familyList),
                    sizeKind = b.resolvedSpan,
                    showLiveFace = isFallback || ElderStartScreenLogic.isLiveFaceVisible(
                        key, now, rotateOn, hasLive,
                    ),
                    live = live,
                    badgeCount = if (isFallback) 0 else ElderStartScreenLogic.badgeCount(
                        key, missedCount, missedItemCount,
                    ),
                    onClick = { if (isFallback) onOpenFamily() else onTileClick(key) },
                    onLongClick = { if (isFallback) onOpenFamily() else onEditTile(key) },
                )
            }
        }
    } else if (bigIconStyle) {
        // v0.15.36 客厅大屏主题：正方形圆角大块，标签常驻块下方；v0.15.45 平板按宽度加列
        val gridItems = remember(tiles) { ElderStartScreenLogic.ensureFamilyTile(tiles) }
        BoxWithConstraints(modifier = Modifier.weight(1f, fill = true).fillMaxWidth()) {
            val containerW = maxWidth.value
            val bigCols = ElderTabletLayout.bigIconColumns(containerW)
            val tileWDp = ElderBigTileLogic.tileWidthDp(containerW, columns = bigCols)
            val rowCount = ElderBigTileLogic.rows(gridItems.size, columns = bigCols)
            val rowBounds = remember(tileWDp, fontTier, rowCount) {
                ElderBigTileLogic.rowBounds(tileWDp, fontTier, rowCount)
            }
            val gridTargetH = ElderStartScreenLogic.peekViewportHeightDp(maxHeight.value, rowBounds)
            val gridState = rememberLazyGridState()
            LazyVerticalGrid(
                columns = GridCells.Fixed(bigCols),
                state = gridState,
                modifier = Modifier.fillMaxWidth().height(gridTargetH.dp),
                verticalArrangement = Arrangement.spacedBy(ElderBigTileLogic.ROW_GAP_DP.dp),
                horizontalArrangement = Arrangement.spacedBy(ElderBigTileLogic.GRID_GAP_DP.dp),
            ) {
                itemsIndexed(gridItems, key = { _, key -> key }) { _, rawKey ->
                    val isFallback = rawKey == ElderStartScreenLogic.FALLBACK_FAMILY_KEY
                    val key = if (isFallback) ElderGuard.ACTION_FAMILY else rawKey
                    BigIconTile(
                        tileKey = key,
                        label = elderCardLabel(context, key, tileLabels),
                        avatar = if (isFallback) null else tileAvatarContact(key, familyList),
                        gradient = ElderBigTileLogic.gradientFor(key, tileColors[key]),
                        glyphPath = ElderBigTileLogic.glyphPath(key),
                        tileSize = tileWDp.dp,
                        fontTier = fontTier,
                        badgeCount = if (isFallback) 0 else ElderStartScreenLogic.badgeCount(
                            key, missedCount, missedItemCount,
                        ),
                        onClick = { if (isFallback) onOpenFamily() else onTileClick(key) },
                        onLongClick = { if (isFallback) onOpenFamily() else onEditTile(key) },
                    )
                }
            }
        }
    } else {
        BoxWithConstraints(modifier = Modifier.weight(1f, fill = true).fillMaxWidth()) {
            val gridCols = ElderTabletLayout.classicColumns(maxWidth.value)
            val cardRowHDp = tileClassicHeightDp(fontTier).value
            // v0.15.6：所有主题底部都不再放「家人」大按钮；若家人磁贴被删则网格末尾兜底补一张
            val gridItems = remember(tiles) { ElderStartScreenLogic.ensureFamilyTile(tiles) }
            val rowCount = (gridItems.size + gridCols - 1) / gridCols
            val gridRows = remember(rowCount, cardRowHDp) {
                (0 until rowCount).map { i ->
                    val top = i * (cardRowHDp + 14f)
                    top to (top + cardRowHDp)
                }
            }
            val gridTargetH = ElderStartScreenLogic.peekViewportHeightDp(maxHeight.value, gridRows)
            val gridState = rememberLazyGridState()
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridCols),
                state = gridState,
                modifier = Modifier.fillMaxWidth().height(gridTargetH.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(gridItems, key = { _, key -> key }) { _, rawKey ->
                    val isFallback = rawKey == ElderStartScreenLogic.FALLBACK_FAMILY_KEY
                    val key = if (isFallback) ElderGuard.ACTION_FAMILY else rawKey
                    val sub = tileSubInfo(key, familyList, infoCardName, missedCount)
                    ElderTileCardClassic(
                        tileKey = key,
                        label = elderCardLabel(context, key, tileLabels),
                        sub = sub,
                        avatar = tileAvatarContact(key, familyList),
                        fontTier = fontTier,
                        onClick = { if (isFallback) onOpenFamily() else onTileClick(key) },
                        onLongClick = { if (isFallback) onOpenFamily() else onEditTile(key) },
                    )
                }
            }
        }
    }
}
