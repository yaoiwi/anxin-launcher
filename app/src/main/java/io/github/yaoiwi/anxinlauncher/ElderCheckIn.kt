package io.github.yaoiwi.anxinlauncher

/**
 * v1.2.0：每日安心签到纯逻辑（JVM 单测可覆盖）。
 *
 * 长辈在桌面点「我很好」记录时间；开关开启且超过 24 小时没签到时，
 * 回到桌面后自动给家人发一条提醒短信（每次最多 24 小时提醒一次，不轰炸）。
 */
object ElderCheckIn {
    /** 超过多久没签到才算「失联」 */
    const val STALE_MS = 24 * 60 * 60 * 1000L
    /** 两次提醒短信之间的最小间隔 */
    const val ALERT_COOLDOWN_MS = 24 * 60 * 60 * 1000L

    /** 是否满足发提醒短信的条件（纯函数）。从未签到过（lastCheckInAtMs<=0）不打扰，等长辈点过一次再启用 */
    fun shouldAlert(
        enabled: Boolean,
        lastCheckInAtMs: Long,
        lastAlertAtMs: Long,
        nowMs: Long,
    ): Boolean {
        if (!enabled) return false
        if (lastCheckInAtMs <= 0L) return false
        if (nowMs - lastCheckInAtMs < STALE_MS) return false
        return nowMs - lastAlertAtMs >= ALERT_COOLDOWN_MS
    }

    /** 提醒短信正文（发给家人，不包含位置等隐私） */
    fun alertBody(): String =
        "【安心桌面】老人已超过一天没有点桌面「我很好」签到，请打个电话问候一下。"

    /** 签到成功给长辈的确认语 */
    fun confirmText(): String = "已签到，今天也要好心情"
}
