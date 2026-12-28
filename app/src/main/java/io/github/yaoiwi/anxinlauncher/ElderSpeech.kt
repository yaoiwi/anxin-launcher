package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * 语音播报（v0.4.1，v0.5.5 加固）：本地 TTS（系统自带语音引擎，不联网、不上传）。
 * 用于提醒到点播报、来电播报、陌生来电提醒、低电量提醒等；v0.15.51 起移除时钟报时。
 *
 * v0.5.5 修复真机静默无声：
 * - TTS 初始化回调在 Binder 线程，切回主线程后再设置引擎，避免部分 ROM 静默失效；
 * - 修复初始化回调可能早于 tts 字段赋值的竞态（回调 post 到主线程执行）；
 * - 使用 USAGE_ASSISTANCE_ACCESSIBILITY 音频通道，检查 setLanguage/speak 返回值，
 *   并挂 UtteranceProgressListener 捕获 onError；
 * - 首次初始化超时或失败时通过 onFailure 明确告知子女原因，不再静默吞掉异常。
 */
object ElderSpeech {
    private const val UTTERANCE_ID = "anxin_tts"
    private const val INIT_TIMEOUT_MS = 6_000L
    private val mainHandler = Handler(Looper.getMainLooper())
    private const val ENGINE_HINT = "请到「子女设置 → 语音引擎设置」检查中文语音包"

    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ready: Boolean = false
    /** 首次初始化尚未完成时暂存待播报内容，就绪后立刻补播，避免第一次点按没声音 */
    @Volatile private var pendingText: String? = null
    @Volatile private var pendingFailure: ((String) -> Unit)? = null

    @Suppress("DEPRECATION") // language 属性与 onError(String) 为兼容低版本仍需使用
    private fun ensure(context: Context, onFailure: (String) -> Unit): TextToSpeech? {
        tts?.let { return it }
        synchronized(this) {
            tts?.let { return it }
            val app = context.applicationContext
            return try {
                TextToSpeech(app) { status ->
                    // 初始化回调来自 Binder 线程，post 回主线程保证 tts 已赋值且引擎在主线程配置
                    mainHandler.post {
                        synchronized(this) {
                            if (status != TextToSpeech.SUCCESS) {
                                val cb = pendingFailure
                                val reason = "系统语音引擎初始化失败(status=$status)，$ENGINE_HINT"
                                logFailure(app, reason)
                                resetEngine()
                                cb?.invoke("系统语音引擎初始化失败，$ENGINE_HINT")
                                return@post
                            }
                            val engine = tts ?: return@post
                            try {
                                engine.setAudioAttributes(
                                    AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                        .build()
                                )
                            } catch (_: Throwable) {}
                            try {
                                if (engine.language?.language != "zh") engine.language = Locale.CHINA
                            } catch (_: Throwable) {}
                            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {}
                                override fun onDone(utteranceId: String?) {}
                                @Deprecated("Use onError(String?, Int)")
                                override fun onError(utteranceId: String?) = onError(utteranceId, 0)

                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    val cb = pendingFailure
                                    val reason = volumeHint(app) ?: "语音引擎播放失败(code=$errorCode)，$ENGINE_HINT"
                                    logFailure(app, reason)
                                    resetEngine()
                                    cb?.invoke(reason)
                                }
                            })
                            ready = true
                            pendingText?.let { text ->
                                pendingText = null
                                val cb = pendingFailure
                                pendingFailure = null
                                val result = try {
                                    engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
                                } catch (_: Throwable) { TextToSpeech.ERROR }
                                if (result != TextToSpeech.SUCCESS) {
                                    val reason = volumeHint(app) ?: "语音引擎无法朗读(result=$result)，$ENGINE_HINT"
                                    logFailure(app, reason)
                                    resetEngine()
                                    cb?.invoke(reason)
                                }
                            }
                        }
                    }
                }.also { tts = it }
            } catch (t: Throwable) {
                logFailure(app, "无法启动系统语音引擎：${t.javaClass.simpleName} ${t.message.orEmpty()}")
                mainHandler.post { onFailure("无法启动系统语音引擎，$ENGINE_HINT") }
                null
            }
        }
    }

    /** 朗读一段文字；失败时通过 [onFailure] 给出可执行的排查提示，不阻塞界面 */
    fun speak(context: Context, text: String, onFailure: (String) -> Unit = {}) {
        val t = text.trim()
        if (t.isEmpty()) return
        val engine = ensure(context, onFailure) ?: return
        mainHandler.post {
            if (ready) {
                pendingFailure = onFailure
                val result = try {
                    engine.speak(t, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
                } catch (_: Throwable) { TextToSpeech.ERROR }
                if (result != TextToSpeech.SUCCESS) {
                    pendingFailure = null
                    val reason = volumeHint(context) ?: "语音引擎无法朗读(result=$result)，$ENGINE_HINT"
                    logFailure(context, reason)
                    resetEngine()
                    onFailure(reason)
                }
            } else {
                pendingText = t
                pendingFailure = onFailure
                mainHandler.postDelayed({
                    if (!ready && pendingText == t) {
                        val cb = pendingFailure
                        val reason = "语音引擎启动超时(${INIT_TIMEOUT_MS}ms)，$ENGINE_HINT"
                        logFailure(context, reason)
                        resetEngine()
                        cb?.invoke("语音引擎启动超时，$ENGINE_HINT")
                    }
                }, INIT_TIMEOUT_MS)
            }
        }
    }

    private fun logFailure(context: Context, reason: String) {
        try { ElderLog.log(context, "TTS", reason) } catch (_: Throwable) {}
    }

    /** 媒体音量与系统音量都为 0 时，TTS 基本不可能出声，给子女一条明确提示 */
    fun volumeHint(context: Context): String? {
        val am = try { context.getSystemService(AudioManager::class.java) } catch (_: Throwable) { null }
            ?: return null
        val music = try { am.getStreamVolume(AudioManager.STREAM_MUSIC) } catch (_: Throwable) { -1 }
        val system = try { am.getStreamVolume(AudioManager.STREAM_SYSTEM) } catch (_: Throwable) { -1 }
        return if (music <= 0 && system <= 0) "媒体音量为 0，请把音量调大后再试" else null
    }

    /** 设置页「语音播报引擎」的诊断摘要（提醒 / 来电播报共用系统 TTS） */
    fun diagnose(context: Context): String {
        return listOfNotNull(
            if (tts != null && ready) "语音播报已就绪" else "语音播报未就绪（触发播报时会重新初始化）",
            volumeHint(context),
        ).joinToString("；")
    }

    private fun resetEngine() {
        val old = tts
        tts = null
        ready = false
        pendingText = null
        pendingFailure = null
        try { old?.stop(); old?.shutdown() } catch (_: Throwable) {}
    }

    /** 停止当前播报（提醒全屏页关闭时调用，避免关掉页面还在读） */
    fun stop() {
        mainHandler.post {
            pendingText = null
            pendingFailure = null
            try { tts?.stop() } catch (_: Throwable) {}
        }
    }

    /** 释放引擎（桌面 Activity 销毁时调用，避免引擎常驻） */
    fun shutdown() {
        mainHandler.removeCallbacksAndMessages(null)
        synchronized(this) { resetEngine() }
    }

}
