package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.media.AudioManager

/** v1.1.7：一键调大来电铃声与媒体音量，避免长辈进系统设置拉滑条 */
object ElderVolume {
    /**
     * 同时提升铃声音量（来电听得见）与媒体音量（微信语音/视频听得见）。
     * 返回调整后的铃声音量百分比；系统拒绝写入时返回 null。
     */
    fun raise(context: Context): Int? {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
        return try {
            var ringPct = 0
            for (stream in intArrayOf(AudioManager.STREAM_RING, AudioManager.STREAM_MUSIC)) {
                val max = am.getStreamMaxVolume(stream)
                val cur = am.getStreamVolume(stream)
                val next = ElderVolumeLogic.stepUp(cur, max)
                if (next != cur) am.setStreamVolume(stream, next, AudioManager.FLAG_SHOW_UI)
                if (stream == AudioManager.STREAM_RING) ringPct = ElderVolumeLogic.percent(next, max)
            }
            ringPct
        } catch (_: Throwable) {
            null
        }
    }
}
