package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.1.3：无障碍统一 ticker 调度器的纯 JVM 单测。 */
class AccessibilityTickerSchedulerTest {

    private class FakeClock : AccessibilityTickerScheduler.Clock {
        val posted = LinkedHashMap<Runnable, Long>()
        val removed = ArrayList<Runnable>()

        override fun postDelayed(runnable: Runnable, delayMs: Long) {
            posted[runnable] = delayMs
        }

        override fun removeCallbacks(runnable: Runnable) {
            removed.add(runnable)
            posted.remove(runnable)
        }

        /** 模拟主线程取出并执行队首回调 */
        fun fireNext() {
            val first = posted.keys.first()
            posted.remove(first)
            first.run()
        }
    }

    @Test
    fun `重复调度同名循环不会产生多个排队回调`() {
        val clock = FakeClock()
        val scheduler = AccessibilityTickerScheduler(clock)
        val r = Runnable {}
        scheduler.register(AccessibilityTickerScheduler.CALL, r)
        scheduler.schedule(AccessibilityTickerScheduler.CALL, 500L)
        scheduler.schedule(AccessibilityTickerScheduler.CALL, 500L)
        assertEquals(1, clock.posted.size)
        assertEquals(500L, clock.posted[r])
        // 每次调度前都会先移除同名旧回调，保证队列里始终只有一个
        assertEquals(2, clock.removed.count { it === r })
    }

    @Test
    fun `取消任务循环时保留生命周期观察`() {
        val clock = FakeClock()
        val scheduler = AccessibilityTickerScheduler(clock)
        val lifecycle =
            listOf(
                AccessibilityTickerScheduler.AUTO_ANSWER,
                AccessibilityTickerScheduler.WX_RETURN,
                AccessibilityTickerScheduler.DUAL_PICK,
            )
        // 捕获不同值，避免编译器把无捕获的 Runnable {} 复用为同一单例
        scheduler.register(
            AccessibilityTickerScheduler.CALL,
            Runnable {
                val tag = "call"
            },
        )
        scheduler.register(
            AccessibilityTickerScheduler.QR,
            Runnable {
                val tag = "qr"
            },
        )
        lifecycle.forEach { name ->
            scheduler.register(
                name,
                Runnable {
                    val tag = name
                },
            )
        }
        scheduler.schedule(AccessibilityTickerScheduler.CALL, 100L)
        scheduler.schedule(AccessibilityTickerScheduler.QR, 100L)
        lifecycle.forEach { scheduler.schedule(it, 800L) }
        val removedBefore = clock.removed.size

        scheduler.cancelTaskTickers()
        assertEquals(lifecycle.toSet(), scheduler.activeNames())
        assertEquals(3, clock.posted.size)
        // 仅 CALL 与 QR 各被取消一次，生命周期观察回调没有被移除
        assertEquals(2, clock.removed.size - removedBefore)
    }

    @Test
    fun `全部取消清空注册并移除所有排队回调`() {
        val clock = FakeClock()
        val scheduler = AccessibilityTickerScheduler(clock)
        val names =
            listOf(
                AccessibilityTickerScheduler.CALL,
                AccessibilityTickerScheduler.VIDEO,
                AccessibilityTickerScheduler.PROBE,
            )
        val runnables =
            names.map { name ->
                Runnable {
                    val tag = name
                }
            }
        names.forEachIndexed { i, name -> scheduler.register(name, runnables[i]) }
        names.forEach { scheduler.schedule(it, 100L) }
        val removedBefore = clock.removed.size

        scheduler.cancelAll()
        assertTrue(scheduler.activeNames().isEmpty())
        assertTrue(clock.posted.isEmpty())
        assertEquals(runnables.size, clock.removed.size - removedBefore)
    }

    @Test
    fun `一次性任务执行后自动注销且可被取消`() {
        val clock = FakeClock()
        val scheduler = AccessibilityTickerScheduler(clock)
        var ran = 0
        scheduler.postOnce(AccessibilityTickerScheduler.CALL_FAILURE_FALLBACK, 2_500L) { ran++ }
        assertTrue(
            scheduler.activeNames().contains(AccessibilityTickerScheduler.CALL_FAILURE_FALLBACK)
        )
        clock.fireNext()
        assertEquals(1, ran)
        assertFalse(
            scheduler.activeNames().contains(AccessibilityTickerScheduler.CALL_FAILURE_FALLBACK)
        )

        scheduler.postOnce(AccessibilityTickerScheduler.PROBE_RETURN, 900L) { ran++ }
        scheduler.cancel(AccessibilityTickerScheduler.PROBE_RETURN)
        assertTrue(clock.posted.isEmpty())
        assertEquals(1, ran)
    }

    @Test
    fun `同名替换旧回调时先撤销旧回调`() {
        val clock = FakeClock()
        val scheduler = AccessibilityTickerScheduler(clock)
        val old = Runnable {
            val tag = "old"
        }
        val fresh = Runnable {
            val tag = "fresh"
        }
        scheduler.register(AccessibilityTickerScheduler.AUTO_ANSWER, old)
        scheduler.schedule(AccessibilityTickerScheduler.AUTO_ANSWER, 800L)
        scheduler.register(AccessibilityTickerScheduler.AUTO_ANSWER, fresh)
        assertTrue(clock.removed.contains(old))
        assertTrue(clock.posted.isEmpty())
        scheduler.schedule(AccessibilityTickerScheduler.AUTO_ANSWER, 800L)
        assertEquals(1, clock.posted.size)
        assertTrue(clock.posted.containsKey(fresh))
    }
}
