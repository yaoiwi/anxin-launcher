package io.github.yaoiwi.anxinlauncher.ui

import android.Manifest
import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import io.github.yaoiwi.anxinlauncher.ElderCallContactsLogic
import io.github.yaoiwi.anxinlauncher.ElderCallPerson
import io.github.yaoiwi.anxinlauncher.ElderCallTab
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import io.github.yaoiwi.anxinlauncher.ElderPhotoDecode
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderReadAloud
import io.github.yaoiwi.anxinlauncher.ElderSpeech
import io.github.yaoiwi.anxinlauncher.FamilyAvatars
import io.github.yaoiwi.anxinlauncher.FamilyContact
import io.github.yaoiwi.anxinlauncher.readPickedPhoneNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.foundation.layout.widthIn
import io.github.yaoiwi.anxinlauncher.ElderTabletLayout

/** 通讯录「置顶常用」只存规范化号码列表（顺序有意义），单独 prefs 文件，不进备份。 */
internal class ElderCallPinStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("elder_call_pins", Context.MODE_PRIVATE)

    fun load(): List<String> =
        ElderCallContactsLogic.decodePins(sp.getString("pinnedPhonesV1", ""))

    fun save(pins: List<String>): List<String> {
        val clean = ElderCallContactsLogic.sanitizePins(pins)
        sp.edit { putString("pinnedPhonesV1", ElderCallContactsLogic.encodePins(clean)) }
        return clean
    }
}

internal object ElderDeviceContacts {
    private val WITH_PHOTO = arrayOf(
        ContactsContract.CommonDataKinds.Phone._ID,
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
        ContactsContract.Contacts.PHOTO_URI,
    )
    private val BASIC = WITH_PHOTO.dropLast(1).toTypedArray()

    private fun queryPhones(cr: ContentResolver, projection: Array<String>) = cr.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        projection,
        null,
        null,
        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
    )

    /** 实时读系统通讯录电话行（需调用方确认已有 READ_CONTACTS），不写入任何本地文件 */
    fun loadAll(context: Context): List<ElderCallPerson> {
        val cr = context.contentResolver
        val cursor = try {
            queryPhones(cr, WITH_PHOTO)
        } catch (_: Throwable) {
            queryPhones(cr, BASIC)
        } ?: return emptyList()
        val out = ArrayList<ElderCallPerson>()
        cursor.use { c ->
            val idIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
            val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val photoIdx = c.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)
            if (numIdx < 0) return emptyList()
            while (c.moveToNext()) {
                val phone = c.getString(numIdx).orEmpty()
                val id = if (idIdx >= 0) c.getLong(idIdx).toString() else phone
                val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else ""
                val photo = if (photoIdx >= 0) c.getString(photoIdx).orEmpty() else ""
                out.add(ElderCallPerson(id = id, name = name, phone = phone, photoUri = photo))
            }
        }
        return ElderCallContactsLogic.cleanPeople(out)
    }

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /** 解码通讯录头像 URI，先算边界再采样，避免超大原图撑爆内存 */
    fun loadPhoto(context: Context, photoUri: String, maxPx: Int = 192): ImageBitmap? {
        if (photoUri.isBlank()) return null
        return ElderPhotoDecode.decodeUri(context, photoUri.toUri(), maxPx)
    }
}

@Composable
internal fun HubActionButton(
    text: String,
    fontTier: Int,
    background: Color,
    contentColor: Color,
    corner: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = bigButtonHeightDp(fontTier))
            .clip(RoundedCornerShape(corner))
            .background(if (enabled) background else background.copy(alpha = 0.45f))
            .clickable(enabled = enabled, onClickLabel = text, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = tierSp(21, fontTier),
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun CallContactAvatar(name: String, photoUri: String, size: Dp) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoUri) {
        value = if (photoUri.isBlank()) null else withContext(Dispatchers.IO) {
            ElderDeviceContacts.loadPhoto(context, photoUri)
        }
    }
    val bmp = bitmap
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (bmp != null) ElderSegmentOff else elderAvatarColor(name)),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            androidx.compose.foundation.Image(
                bitmap = bmp,
                contentDescription = ElderReadAloud.avatarDescription(name),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = ElderFamily.avatarText(name),
                fontSize = tierSp(22, 0),
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

