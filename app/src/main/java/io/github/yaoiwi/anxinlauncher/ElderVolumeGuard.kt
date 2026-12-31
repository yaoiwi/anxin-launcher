package io.github.yaoiwi.anxinlauncher

/**
 * v1.3.0：铃声静音保护纯逻辑（JVM 可测）。
 *
 * 长辈或系统把来电铃声调到 0 后，电话、吃药提醒、SOS 提示音会全部静音，
 * 而桌面此前没有任何提示。这里只判断是否静音与应恢复到的音量，不越权改系统设置。
 */
object ElderVolumeGuard {
    /** 来电音量为 0 视为静音（多数机型通知音量跟随来电，单独通知音量非 0 仍可能漏接电话） */
    fun isRingSilent(ringVolume: Int): Boolean = ringVolume <= 0

    /** 静音时直接拉到半格以上（至少 1），否则沿用「调大音量」磁贴的步进 */
    fun targetVolume(current: Int, max: Int): Int {
        if (max <= 0) return 0
        return if (current <= 0) ((max + 1) / 2).coerceAtLeast(1)
        else ElderVolumeLogic.stepUp(current, max)
    }

    fun bannerText(): String = "铃声静音了，点一下调大，免得漏接电话和提醒"

    fun spokenText(): String = "铃声已调大"
}
