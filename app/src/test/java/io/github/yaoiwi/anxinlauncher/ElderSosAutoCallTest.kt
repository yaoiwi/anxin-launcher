package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderSosAutoCallTest {
    private val mom = FamilyContact(id = "1", name = "妈妈", phone = "13800005678")

    @Test
    fun countdown_isFiveSecondsAndClampsToZero() {
        assertEquals(5, ElderSosAutoCall.countdownSeconds(5_000L))
        assertEquals(5, ElderSosAutoCall.countdownSeconds(4_200L))
        assertEquals(1, ElderSosAutoCall.countdownSeconds(1L))
        assertEquals(0, ElderSosAutoCall.countdownSeconds(0L))
        assertEquals(0L, ElderSosAutoCall.remainingMs(1_000L, 9_999L))
        assertEquals(1_000L, ElderSosAutoCall.remainingMs(1_000L, 5_000L))
    }

    @Test
    fun autoDial_requiresTimeoutNotCancelledAndRecipient() {
        assertTrue(ElderSosAutoCall.shouldAutoDial(0L, cancelled = false, hasRecipient = true))
        assertFalse(ElderSosAutoCall.shouldAutoDial(1L, cancelled = false, hasRecipient = true))
        assertFalse(ElderSosAutoCall.shouldAutoDial(0L, cancelled = true, hasRecipient = true))
        assertFalse(ElderSosAutoCall.shouldAutoDial(0L, cancelled = false, hasRecipient = false))
    }

    @Test
    fun statusText_matchesEachPhase() {
        assertTrue(ElderSosAutoCall.statusText(mom, 3_200L, false).contains("4 秒后自动免提拨打给妈妈"))
        assertTrue(ElderSosAutoCall.statusText(mom, 0L, true).startsWith("已取消"))
        assertTrue(ElderSosAutoCall.statusText(null, 0L, false).startsWith("没有可自动拨打"))
        assertTrue(ElderSosAutoCall.statusText(mom, 0L, false).contains("正在免提拨打给妈妈"))
    }
}
