package io.github.yaoiwi.anxinlauncher

/**
 * v1.1.6：短信「报平安 / 找手机」通知去重（线程安全）。
 *
 * 系统通知回调可能并发投递：旧实现用伴生对象的 @Volatile MutableList 做 removeAll/any/add，
 * 非原子操作会抛 ConcurrentModificationException 或吞掉另一位家人的指令。
 * 这里把「最近 20 秒内最多 8 条」的判定收进单一同步临界区。
 */
object ElderRemoteSmsDedupe {
    const val WINDOW_MS = 20_000L
    const val MAX_RECENT = 8

    private val recent = ArrayList<Pair<String, Long>>()

    /** 返回 true 表示首次收到并处理；20 秒内同 key 重复投递返回 false */
    @Synchronized
    fun shouldAccept(key: String, nowMs: Long): Boolean {
        recent.removeAll { nowMs - it.second >= WINDOW_MS }
        if (recent.any { it.first == key }) return false
        recent.add(key to nowMs)
        if (recent.size > MAX_RECENT) recent.removeAt(0)
        return true
    }

    @Synchronized
    fun clear() {
        recent.clear()
    }
}
