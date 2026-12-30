package io.github.yaoiwi.anxinlauncher

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import java.util.concurrent.Executor

/** 紧急求助的免提自动拨号：优先直接拨出，缺 CALL_PHONE 权限时退回系统拨号盘 */
object ElderSosDial {
    /**
     * v1.1.6：确认通话已建立后才开免提；未接通/取消时不改动系统音频状态，
     * 通话结束后复原长辈原本的免提偏好。返回是否成功发起拨号。
     */
    @Suppress("DEPRECATION")
    fun callSpeaker(context: Context, rawPhone: String): Boolean {
        val phone = rawPhone.filter { it.isDigit() || it == '+' }
        if (phone.length < 3) return false
        val app = context.applicationContext
        val am = try { app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager } catch (_: Throwable) { null }
        val originalSpeaker =
            try {
                am?.isSpeakerphoneOn ?: false
            } catch (_: Throwable) {
                false
            }
        val tm = try { app.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager } catch (_: Throwable) { null }
        val hasPhoneState =
            ContextCompat.checkSelfPermission(app, Manifest.permission.READ_PHONE_STATE) ==
                PackageManager.PERMISSION_GRANTED
        return try {
            val intent =
                Intent(Intent.ACTION_CALL, "tel:$phone".toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true)
                }
            if (
                ContextCompat.checkSelfPermission(app, Manifest.permission.CALL_PHONE) !=
                    PackageManager.PERMISSION_GRANTED
            ) {
                intent.action = Intent.ACTION_DIAL
            }
            app.startActivity(intent)
            startSpeakerWatch(am, tm, originalSpeaker, hasPhoneState)
            true
        } catch (_: Throwable) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun isCallActive(am: AudioManager?, tm: TelephonyManager?, hasPhoneState: Boolean): Boolean {
        val inCallAudio =
            try {
                am?.mode == AudioManager.MODE_IN_CALL
            } catch (_: Throwable) {
                false
            }
        if (inCallAudio) return true
        if (!hasPhoneState || tm == null) return false
        return try {
            tm.callState == TelephonyManager.CALL_STATE_OFFHOOK
        } catch (_: Throwable) {
            false
        }
    }

    /** 不主动改写 AudioManager.mode：部分 ROM 会忽略或因此造成音频状态异常，只读取并控制免提开关 */
    @Suppress("DEPRECATION")
    private fun setSpeaker(am: AudioManager?, on: Boolean) {
        try {
            am?.isSpeakerphoneOn = on
        } catch (_: Throwable) {}
    }

    @SuppressLint("MissingPermission")
    private fun startSpeakerWatch(
        am: AudioManager?,
        tm: TelephonyManager?,
        originalSpeaker: Boolean,
        hasPhoneState: Boolean,
    ) {
        val handler = Handler(Looper.getMainLooper())
        val enabled = booleanArrayOf(false)
        val connectAttempts = intArrayOf(ElderSosSpeaker.MAX_CONNECT_POLL_ATTEMPTS)
        val hangupAttempts = intArrayOf(ElderSosSpeaker.MAX_HANGUP_POLL_ATTEMPTS)
        var callCallback: TelephonyCallback? = null

        fun unregisterListener() {
            val cb = callCallback ?: return
            callCallback = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && tm != null) {
                try {
                    unregisterCallStateCallback(tm, cb)
                } catch (_: Throwable) {}
            }
        }

        // API 31+ 由 TelephonyCallback 在挂断瞬间收尾；低版本与无权限时用超时轮询
        lateinit var hangupPoll: Runnable
        fun finishWatch() {
            handler.removeCallbacks(hangupPoll)
            unregisterListener()
            if (
                ElderSosSpeaker.shouldRestoreSpeaker(
                    originalSpeakerOn = originalSpeaker,
                    enabledByUs = enabled[0],
                    callActive = false,
                )
            ) {
                setSpeaker(am, false)
            }
            enabled[0] = false
        }

        hangupPoll =
            object : Runnable {
                override fun run() {
                    if (!isCallActive(am, tm, hasPhoneState)) {
                        finishWatch()
                        return
                    }
                    hangupAttempts[0]--
                    if (hangupAttempts[0] > 0) {
                        handler.postDelayed(this, ElderSosSpeaker.HANGUP_POLL_INTERVAL_MS)
                    } else {
                        finishWatch()
                    }
                }
            }

        fun onConnected() {
            enabled[0] = true
            setSpeaker(am, true)
            // 部分 ROM 在通话真正建立时会重置免提，监听 OFFHOOK 再补一次
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && tm != null && hasPhoneState) {
                try {
                    callCallback =
                        registerCallStateCallback(
                            tm,
                            handler,
                            onOffhook = {
                                if (!enabled[0]) {
                                    enabled[0] = true
                                    setSpeaker(am, true)
                                }
                            },
                            onIdle = { finishWatch() },
                        )
                } catch (_: Throwable) {
                    callCallback = null
                }
            }
            handler.postDelayed(hangupPoll, ElderSosSpeaker.HANGUP_POLL_INTERVAL_MS)
        }

        val connectPoll =
            object : Runnable {
                override fun run() {
                    val callActive = isCallActive(am, tm, hasPhoneState)
                    if (ElderSosSpeaker.shouldEnableSpeaker(callActive, connectAttempts[0])) {
                        onConnected()
                        return
                    }
                    connectAttempts[0]--
                    if (ElderSosSpeaker.shouldContinueConnectPoll(callActive, connectAttempts[0])) {
                        handler.postDelayed(this, ElderSosSpeaker.CONNECT_POLL_INTERVAL_MS)
                    }
                    // 次数耗尽仍未接通：不开启免提，也不改动系统音频状态
                }
            }
        handler.postDelayed(connectPoll, ElderSosSpeaker.DIAL_SETTLE_DELAY_MS)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    @SuppressLint("MissingPermission")
    private fun registerCallStateCallback(
        tm: TelephonyManager,
        handler: Handler,
        onOffhook: () -> Unit,
        onIdle: () -> Unit,
    ): TelephonyCallback {
        val cb =
            object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    when (state) {
                        TelephonyManager.CALL_STATE_OFFHOOK -> onOffhook()
                        TelephonyManager.CALL_STATE_IDLE -> onIdle()
                    }
                }
            }
        tm.registerTelephonyCallback(Executor { runnable -> handler.post(runnable) }, cb)
        return cb
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun unregisterCallStateCallback(tm: TelephonyManager, cb: TelephonyCallback) {
        tm.unregisterTelephonyCallback(cb)
    }
}
