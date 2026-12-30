package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** v1.1.6：通知去重线程安全的纯逻辑测试 */
class ElderRemoteSmsDedupeTest {
    @Before
    fun setUp() = ElderRemoteSmsDedupe.clear()

    @Test
    fun acceptsDifferentKeysWithinWindowAndDedupesSameKey() {
        assertTrue(ElderRemoteSmsDedupe.shouldAccept("k1|报平安", 10_000L))
        assertTrue(ElderRemoteSmsDedupe.shouldAccept("k2|找手机", 11_000L))
        assertFalse(ElderRemoteSmsDedupe.shouldAccept("k1|报平安", 20_000L))
        assertTrue(ElderRemoteSmsDedupe.shouldAccept("k1|报平安", 30_001L))
    }

    @Test
    fun keepsAtLeastEightRecentKeys() {
        repeat(10) { i -> assertTrue(ElderRemoteSmsDedupe.shouldAccept("k$i", 1_000L)) }
        // 第 0、1 条被挤出 8 条窗口，可再次接受；第 9 条仍在窗口内
        assertTrue(ElderRemoteSmsDedupe.shouldAccept("k0", 1_000L))
        assertFalse(ElderRemoteSmsDedupe.shouldAccept("k9", 1_000L))
    }

    @Test
    fun concurrentDeliveryOfSameKeyIsAcceptedExactlyOnce() {
        val threads = 12
        val pool = Executors.newFixedThreadPool(threads)
        val latch = CountDownLatch(threads)
        val accepted = AtomicInteger(0)
        repeat(threads) {
            pool.submit {
                try {
                    if (ElderRemoteSmsDedupe.shouldAccept("same|报平安", 50_000L)) {
                        accepted.incrementAndGet()
                    }
                } finally {
                    latch.countDown()
                }
            }
        }
        latch.await()
        pool.shutdownNow()
        assertEquals(1, accepted.get())
    }
}
