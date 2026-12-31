package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.media.AudioManager

/** v1.1.7：一键调大来电铃声与媒体音量，避免长辈进系统设置拉滑条 */
object ElderVolume {
    /**
     * 同时提升铃声音量（来电听得见）与媒体音量（微信语音/视频听得见）。
     * v1.4.1：显式记录两条流是否真的写入了系统（next != cur），不再只靠铃声百分比判断；
     * 否则铃声已满、媒体没满时会误报「已经是最大声了」。系统拒绝写入时返回 null。
     */
    fun raise(context: Context): ElderVolumeLogic.VolumeChange? {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
        return try {
            var ringAfterPct = 0
            var musicAfterPct = 0
            var ringChanged = false
            var musicChanged = false
            for (stream in intArrayOf(AudioManager.STREAM_RING, AudioManager.STREAM_MUSIC)) {
                val max = am.getStreamMaxVolume(stream)
                val cur = am.getStreamVolume(stream)
                val next = ElderVolumeLogic.stepUp(cur, max)
                val changed = next != cur
                if (changed) am.setStreamVolume(stream, next, AudioManager.FLAG_SHOW_UI)
                if (stream == AudioManager.STREAM_RING) {
                    ringAfterPct = ElderVolumeLogic.percent(next, max)
                    ringChanged = changed
                } else {
                    musicAfterPct = ElderVolumeLogic.percent(next, max)
                    musicChanged = changed
                }
            }
            ElderVolumeLogic.VolumeChange(ringAfterPct, musicAfterPct, ringChanged, musicChanged)
        } catch (_: Throwable) {
            null
        }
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
