package io.github.yaoiwi.anxinlauncher

/**
 * 紧急求助自动免提呼叫的纯逻辑（参考 BIG Launcher 的 SOS 自动拨号与免提）： 长按 2 秒进求助页后，再给 5 秒可取消窗口，避免误触直接呼出；
 * 倒计时结束自动免提拨打首选家人，慌乱中无需再翻列表找号码。
 */
object ElderSosAutoCall {
    const val CANCEL_WINDOW_MS = 5_000L
    /** 部分 ROM 忽略 CALL Intent 的免提 extra，通话建立后补一次免提的延迟 */
    const val SPEAKER_ON_DELAY_MS = ElderSosSpeaker.DIAL_SETTLE_DELAY_MS

    fun remainingMs(startedAtMs: Long, nowMs: Long): Long =
        (startedAtMs + CANCEL_WINDOW_MS - nowMs).coerceAtLeast(0L)

    fun countdownSeconds(remainingMs: Long): Int =
        ((remainingMs + 999L) / 1000L).coerceIn(0L, CANCEL_WINDOW_MS / 1000L).toInt()

    fun shouldAutoDial(remainingMs: Long, cancelled: Boolean, hasRecipient: Boolean): Boolean =
        !cancelled && hasRecipient && remainingMs <= 0L

    fun statusText(recipient: FamilyContact?, remainingMs: Long, cancelled: Boolean): String =
        when {
            recipient == null -> "没有可自动拨打的家人号码，请直接点下方号码拨打"
            cancelled -> "已取消自动拨号，可随时点下方家人拨打"
            remainingMs > 0L -> "${countdownSeconds(remainingMs)} 秒后自动免提拨打给${recipient.name}，点此取消"
            else -> "正在免提拨打给${recipient.name}…"
        }
}
