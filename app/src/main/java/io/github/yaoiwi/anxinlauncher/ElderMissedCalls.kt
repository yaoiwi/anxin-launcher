package io.github.yaoiwi.anxinlauncher

import android.annotation.SuppressLint
import android.content.Context
import android.provider.CallLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 未接来电提醒（v0.5.0，v0.15.52 起按系统通话记录过滤真正未处理项）：
 *  - 只读取系统通话记录（需 READ_CALL_LOG，子女在设置里显式授权）；
 *  - 只提示「真正未接」：同一号码在未接之后若已有已接（INCOMING）或回拨（OUTGOING）记录，
 *    说明这通电话已处理，不再显示；已接电话不会因为历史 MISSED 记录而误报；
 *  - 首次授权 / 首次运行（基准为 0）只回看最近 24 小时，避免把陈年历史未接一次性倒出来；
 *  - 按号码聚合并按最近时间倒序，老人点一下即可回拨；
 *  - 不上传、不联网、不读取通话内容，通话记录只在内存里即时查询。
 */
data class MissedCall(
    val number: String,
    val lastAtMs: Long,
    val count: Int,
)

object ElderMissedCalls {
    /** 纯逻辑通话记录类型：未接 */
    const val RECORD_MISSED = 0
    /** 纯逻辑通话记录类型：已处理（已接听或已回拨） */
    const val RECORD_HANDLED = 1

    /** 首次导入（无已读基准）时只回看最近 24 小时，避免倒出陈年历史未接 */
    const val FIRST_IMPORT_WINDOW_MS = 24 * 60 * 60_000L

    /** 单次查询最多取最近多少条通话记录，避免长期未看未接时一次扫描过多行 */
    const val MAX_QUERY_RECORDS = 300

    /** 首次导入的起始时间：已有已读基准则沿用，否则只回看最近 24 小时 */
    fun effectiveSince(sinceMs: Long, nowMs: Long): Long =
        if (sinceMs > 0L) sinceMs else nowMs - FIRST_IMPORT_WINDOW_MS

    /** 一条系统通话记录（纯数据，便于 JVM 单测） */
    data class Record(
        val number: String,
        val atMs: Long,
        val kind: Int,
    )

    /**
     * 过滤出真正还没处理的未接记录（纯函数）：
     * 同一号码在未接之后已有已接/回拨记录的，视为已处理，不再返回；
     * 已处理之后又来的新未接仍然保留。
     */
    fun genuineMissed(records: List<Record>): List<Pair<String, Long>> {
        val handledAt = HashMap<String, Long>()
        for (r in records) {
            if (r.kind != RECORD_HANDLED) continue
            val key = normalize(r.number)
            val prev = handledAt[key]
            if (prev == null || r.atMs > prev) handledAt[key] = r.atMs
        }
        val result = ArrayList<Pair<String, Long>>()
        for (r in records) {
            if (r.kind != RECORD_MISSED) continue
            val key = normalize(r.number)
            val handled = handledAt[key]
            if (handled != null && r.atMs <= handled) continue
            result.add(key to r.atMs)
        }
        return result
    }

    private fun normalize(raw: String): String = raw.trim().ifEmpty { "未知号码" }

    /** 按号码聚合未接来电，最近一次优先（纯函数，JVM 单测可直接覆盖） */
    fun group(records: List<Pair<String, Long>>): List<MissedCall> {
        val map = LinkedHashMap<String, MissedCall>()
        for ((rawNumber, atMs) in records) {
            val number = normalize(rawNumber)
            val prev = map[number]
            map[number] = if (prev == null) {
                MissedCall(number, atMs, 1)
            } else {
                MissedCall(number, maxOf(prev.lastAtMs, atMs), prev.count + 1)
            }
        }
        return map.values.sortedByDescending { it.lastAtMs }
    }

    fun formatTime(atMs: Long): String =
        SimpleDateFormat("M月d日 HH:mm", Locale.CHINESE).format(Date(atMs))

    /** 查询 [sinceMs] 之后真正未处理的未接来电，按号码聚合；异常时返回空列表（绝不崩桌面） */
    // cursor 已在下方 use{} 中关闭；Lint 对 ?: return 链式调用误报 Recycle
    @SuppressLint("Recycle")
    fun query(context: Context, sinceMs: Long, nowMs: Long = System.currentTimeMillis()): List<MissedCall> {
        val records = ArrayList<Record>(48)
        try {
            val since = effectiveSince(sinceMs, nowMs)
            val cursor = context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE),
                "${CallLog.Calls.DATE} > ? AND ${CallLog.Calls.TYPE} IN (?, ?, ?)",
                arrayOf(
                    since.toString(),
                    CallLog.Calls.MISSED_TYPE.toString(),
                    CallLog.Calls.INCOMING_TYPE.toString(),
                    CallLog.Calls.OUTGOING_TYPE.toString(),
                ),
                "${CallLog.Calls.DATE} DESC LIMIT $MAX_QUERY_RECORDS",
            ) ?: return emptyList()
            cursor.use { c ->
                val ni = c.getColumnIndex(CallLog.Calls.NUMBER)
                val di = c.getColumnIndex(CallLog.Calls.DATE)
                val ti = c.getColumnIndex(CallLog.Calls.TYPE)
                while (c.moveToNext()) {
                    val number = if (ni >= 0) c.getString(ni).orEmpty() else ""
                    val date = if (di >= 0) c.getLong(di) else 0L
                    val type = if (ti >= 0) c.getInt(ti) else CallLog.Calls.MISSED_TYPE
                    val kind = when (type) {
                        CallLog.Calls.MISSED_TYPE -> RECORD_MISSED
                        CallLog.Calls.INCOMING_TYPE, CallLog.Calls.OUTGOING_TYPE -> RECORD_HANDLED
                        else -> continue
                    }
                    records.add(Record(number, date, kind))
                }
            }
        } catch (_: Throwable) { return emptyList() }
        return group(genuineMissed(records))
    }
}
