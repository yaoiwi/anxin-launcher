package io.github.yaoiwi.anxinlauncher

/**
 * v1.1.6：紧急求助「免提自动拨号」的状态判断纯逻辑。
 *
 * 旧实现在拨号后固定延迟 1.5 秒无条件改写 AudioManager.mode / isSpeakerphoneOn，
 * 拨号失败、被拒绝或用户取消时会把系统音频留在通话免提状态。
 * 这里改为：先等通话真正建立再开免提，通话结束后仅在「原本未开免提且由本功能开启」时复原，
 * 不覆盖长辈自己原本的免提偏好。
 */
object ElderSosSpeaker {
    /** 拨号发起后先等通话建立，再补一次免提（兼容忽略 CALL extra 的 ROM） */
    const val DIAL_SETTLE_DELAY_MS = 1_500L
    const val CONNECT_POLL_INTERVAL_MS = 500L
    const val MAX_CONNECT_POLL_ATTEMPTS = 10
    const val HANGUP_POLL_INTERVAL_MS = 2_000L
    /** 监听注册失败时的挂断兜底轮询上限（3 分钟），正常由 PhoneStateListener 即时结束 */
    const val MAX_HANGUP_POLL_ATTEMPTS = 90

    fun shouldEnableSpeaker(callActive: Boolean, attemptsLeft: Int): Boolean =
        callActive && attemptsLeft > 0

    fun shouldContinueConnectPoll(callActive: Boolean, attemptsLeft: Int): Boolean =
        !callActive && attemptsLeft > 0

    fun shouldRestoreSpeaker(
        originalSpeakerOn: Boolean,
        enabledByUs: Boolean,
        callActive: Boolean,
    ): Boolean = enabledByUs && !callActive && !originalSpeakerOn
}
