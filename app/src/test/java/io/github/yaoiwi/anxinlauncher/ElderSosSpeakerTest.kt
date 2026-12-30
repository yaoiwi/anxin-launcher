package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.1.6：SOS 免提只在通话建立后开启、结束后复原的纯逻辑测试 */
class ElderSosSpeakerTest {
    @Test
    fun speakerOnlyEnablesWhenCallIsActuallyActive() {
        assertTrue(ElderSosSpeaker.shouldEnableSpeaker(callActive = true, attemptsLeft = 1))
        assertFalse(ElderSosSpeaker.shouldEnableSpeaker(callActive = false, attemptsLeft = 10))
        assertFalse(ElderSosSpeaker.shouldEnableSpeaker(callActive = true, attemptsLeft = 0))
    }

    @Test
    fun connectPollStopsWhenCallNeverConnects() {
        assertTrue(ElderSosSpeaker.shouldContinueConnectPoll(callActive = false, attemptsLeft = 3))
        assertFalse(ElderSosSpeaker.shouldContinueConnectPoll(callActive = true, attemptsLeft = 3))
        assertFalse(ElderSosSpeaker.shouldContinueConnectPoll(callActive = false, attemptsLeft = 0))
        assertEquals(10, ElderSosSpeaker.MAX_CONNECT_POLL_ATTEMPTS)
        assertEquals(ElderSosSpeaker.DIAL_SETTLE_DELAY_MS, ElderSosAutoCall.SPEAKER_ON_DELAY_MS)
    }

    @Test
    fun restoresOnlySpeakerEnabledBySosAndNotUsersOriginalPreference() {
        assertTrue(
            ElderSosSpeaker.shouldRestoreSpeaker(
                originalSpeakerOn = false,
                enabledByUs = true,
                callActive = false,
            ),
        )
        assertFalse(
            ElderSosSpeaker.shouldRestoreSpeaker(
                originalSpeakerOn = true,
                enabledByUs = true,
                callActive = false,
            ),
        )
        assertFalse(
            ElderSosSpeaker.shouldRestoreSpeaker(
                originalSpeakerOn = false,
                enabledByUs = false,
                callActive = false,
            ),
        )
        assertFalse(
            ElderSosSpeaker.shouldRestoreSpeaker(
                originalSpeakerOn = false,
                enabledByUs = true,
                callActive = true,
            ),
        )
    }
}
