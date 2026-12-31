package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.media.AudioManager

/** v1.1.7：一键调大来电铃声与媒体音量，避免长辈进系统设置拉滑条 */
object ElderVolume {
    /**
     * v1.3.2：返回点按后的百分比与是否真的变化，供播报区分「没变化」与「调到了哪一档」。
     * v1.4.2：只处理一条流，铃声 / 媒体音量拆成两个独立磁贴分别调用。
     */
    private fun raiseStream(am: AudioManager, stream: Int): ElderVolumeLogic.VolumeChange {
        val max = am.getStreamMaxVolume(stream)
        val cur = am.getStreamVolume(stream)
        val next = ElderVolumeLogic.stepUp(cur, max)
        val changed = next != cur
        if (changed) am.setStreamVolume(stream, next, AudioManager.FLAG_SHOW_UI)
        return ElderVolumeLogic.VolumeChange(ElderVolumeLogic.percent(next, max), changed)
    }

    /** v1.4.8：与 [raiseStream] 对偶，按均匀边界往下调 */
    private fun lowerStream(am: AudioManager, stream: Int): ElderVolumeLogic.VolumeChange {
        val max = am.getStreamMaxVolume(stream)
        val cur = am.getStreamVolume(stream)
        val next = ElderVolumeLogic.stepDown(cur, max)
        val changed = next != cur
        if (changed) am.setStreamVolume(stream, next, AudioManager.FLAG_SHOW_UI)
        return ElderVolumeLogic.VolumeChange(ElderVolumeLogic.percent(next, max), changed)
    }

    private fun withAudio(
        context: Context,
        block: (AudioManager) -> ElderVolumeLogic.VolumeChange,
    ): ElderVolumeLogic.VolumeChange? {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
        return try {
            block(am)
        } catch (_: Throwable) {
            null
        }
    }

    /** v1.4.2：只调来电铃声（「调大铃声」磁贴） */
    fun raiseRing(context: Context): ElderVolumeLogic.VolumeChange? =
        withAudio(context) { raiseStream(it, AudioManager.STREAM_RING) }

    /** v1.4.2：只调媒体音量（「调大媒体音量」磁贴，微信语音/视频听得见） */
    fun raiseMedia(context: Context): ElderVolumeLogic.VolumeChange? =
        withAudio(context) { raiseStream(it, AudioManager.STREAM_MUSIC) }

    /** 旧「调大音量」磁贴兼容：两条流一起调，播报取较低的一条（短板） */
    fun raise(context: Context): ElderVolumeLogic.VolumeChange? = withAudio(context) { am ->
        val ring = raiseStream(am, AudioManager.STREAM_RING)
        val music = raiseStream(am, AudioManager.STREAM_MUSIC)
        ElderVolumeLogic.VolumeChange(
            minOf(ring.afterPct, music.afterPct),
            ring.changed || music.changed,
        )
    }

    /** v1.4.8：「调小音量」磁贴——两条流一起往下调（电视/视频太吵时一键减音），播报取较低的一条 */
    fun lower(context: Context): ElderVolumeLogic.VolumeChange? = withAudio(context) { am ->
        val ring = lowerStream(am, AudioManager.STREAM_RING)
        val music = lowerStream(am, AudioManager.STREAM_MUSIC)
        ElderVolumeLogic.VolumeChange(
            minOf(ring.afterPct, music.afterPct),
            ring.changed || music.changed,
        )
    }

    /** v1.3.0：铃声静音保护——把静音的来电铃声拉到半格以上，媒体音量同样为 0 时一并恢复 */
    fun restoreRing(context: Context): Int? {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
        return try {
            var ringPct = 0
            for (stream in intArrayOf(AudioManager.STREAM_RING, AudioManager.STREAM_MUSIC)) {
                val max = am.getStreamMaxVolume(stream)
                val cur = am.getStreamVolume(stream)
                if (stream == AudioManager.STREAM_RING || cur <= 0) {
                    val next = ElderVolumeGuard.targetVolume(cur, max)
                    if (next != cur) am.setStreamVolume(stream, next, AudioManager.FLAG_SHOW_UI)
                    if (stream == AudioManager.STREAM_RING) ringPct = ElderVolumeLogic.percent(next, max)
                }
            }
            ringPct
        } catch (_: Throwable) {
            null
        }
    }

    fun isRingSilent(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return try {
            ElderVolumeGuard.isRingSilent(am.getStreamVolume(AudioManager.STREAM_RING))
        } catch (_: Throwable) {
            false
        }
    }
}
