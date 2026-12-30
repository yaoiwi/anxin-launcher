package io.github.yaoiwi.anxinlauncher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import androidx.core.net.toUri

/** 紧急求助的免提自动拨号：优先直接拨出，缺 CALL_PHONE 权限时退回系统拨号盘 */
object ElderSosDial {
    fun callSpeaker(context: Context, rawPhone: String): Boolean {
        val phone = rawPhone.filter { it.isDigit() || it == '+' }
        if (phone.length < 3) return false
        return try {
            val intent =
                Intent(Intent.ACTION_CALL, "tel:$phone".toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true)
                }
            if (
                ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) !=
                    PackageManager.PERMISSION_GRANTED
            ) {
                intent.action = Intent.ACTION_DIAL
            }
            context.startActivity(intent)
            // 部分 ROM 忽略 CALL Intent 的免提 extra，通话建立后再补一次
            Handler(Looper.getMainLooper())
                .postDelayed(
                    {
                        try {
                            val am =
                                context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                            am?.mode = AudioManager.MODE_IN_CALL
                            am?.isSpeakerphoneOn = true
                        } catch (_: Throwable) {}
                    },
                    ElderSosAutoCall.SPEAKER_ON_DELAY_MS,
                )
            true
        } catch (_: Throwable) {
            false
        }
    }
}
