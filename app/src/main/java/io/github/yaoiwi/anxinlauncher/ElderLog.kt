package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * v0.7.2：本地运行日志（只写到应用私有目录 `files/logs/anxin-log.txt`，不联网、不上传）。
 *
 * 记录内容：
 *  - 日志开头：手机厂商 / 机型 / 品牌 / Android 版本 / 构建号 / 屏幕 / 本应用版本 / **微信版本** / 电话卡与默认卡；
 *  - 无障碍「安心桌面通话助手」在点微信语音 / 视频磁贴后的每一步：根节点、窗口包名、节点数量、
 *    识别到的底部入口与按钮、搜索输入、点击结果、返回、失败原因与异常。
 *
 * 文件超过约 320 KB 时自动只保留末尾约 160 KB，避免长期运行占空间。
 * v1.1.4：本地日志保留完整信息便于排障；导出/复制时默认脱敏设备标识与号码尾号，
 * 且不再反射 android.os.SystemProperties（Android 11+ 隐藏 API 受限，构建号已含 ROM 线索）。
 */
object ElderLog {
    private const val DIR_NAME = "logs"
    private const val FILE_NAME = "anxin-log.txt"
    private const val MAX_BYTES = 320 * 1024L
    private const val KEEP_BYTES = 160 * 1024L
    private val lock = Any()

    /** v0.15.53：日志写盘放到单线程队列，避免在通话 / 提醒等主线程上同步做文件 IO */
    private val writer = Executors.newSingleThreadExecutor { r ->
        Thread(r, "elder-log").apply { isDaemon = true }
    }

    @Volatile private var appContext: Context? = null
    @Volatile private var headerLogged = false

    /** 应用 / 服务 / Activity 启动时调用：写入一次设备与微信版本抬头 */
    fun init(context: Context) {
        val app = context.applicationContext ?: return
        appContext = app
        synchronized(lock) {
            if (headerLogged) return
            headerLogged = true
            val header = "===== 安心桌面日志 ${stamp()} ====="
            enqueueLocked {
                val f = logFile(app)
                rotateIfNeeded(f)
                appendLocked(f, header)
                appendLocked(f, deviceSnapshot(app))
            }
        }
    }

    fun log(context: Context?, tag: String, message: String) {
        val app = context?.applicationContext ?: appContext ?: return
        if (!headerLogged) init(app)
        val line = "${stamp()} [$tag] $message"
        enqueueLocked {
            val f = logFile(app)
            rotateIfNeeded(f)
            appendLocked(f, line)
        }
    }

    /** 把姓名脱敏成「张**」，运行日志可能被导出分享，避免暴露家人姓名 */
    fun maskName(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return "家人"
        return s.take(1) + "**"
    }

    /** 把写盘任务排进单线程队列；调用方无需持有锁，任务内部串行执行并吞掉异常 */
    private fun enqueueLocked(block: () -> Unit) {
        try {
            writer.execute {
                synchronized(lock) {
                    try { block() } catch (_: Throwable) { /* 日志失败不影响主流程 */ }
                }
            }
        } catch (_: Throwable) {}
    }

    /** 读取/导出前等待已排队的日志写完，最多等 800ms，避免刚触发的事件看不到 */
    private fun flushBlocking() {
        try {
            val latch = CountDownLatch(1)
            writer.execute { latch.countDown() }
            latch.await(800L, TimeUnit.MILLISECONDS)
        } catch (_: Throwable) {}
    }

    /** 手机型号、系统、ROM、屏幕、应用版本与微信版本一行摘要 */
    fun deviceSnapshot(context: Context?): String {
        val sb = StringBuilder(256)
        sb.append("手机=")
            .append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            .append("(brand=").append(Build.BRAND)
            .append(",device=").append(Build.DEVICE)
            .append(",hardware=").append(Build.HARDWARE).append(')')
        sb.append(" | Android=").append(Build.VERSION.RELEASE).append("(SDK ").append(Build.VERSION.SDK_INT).append(')')
        sb.append(" | 构建=").append(Build.DISPLAY).append('/').append(Build.VERSION.INCREMENTAL)
        val app = context?.applicationContext
        if (app != null) {
            try {
                val dm = app.resources.displayMetrics
                sb.append(" | 屏幕=").append(dm.widthPixels).append('x').append(dm.heightPixels)
                    .append('@').append(String.format(Locale.US, "%.2f", dm.density))
            } catch (_: Throwable) {}
        }
        sb.append(" | 安心桌面=").append(BuildConfig.VERSION_NAME).append('(').append(BuildConfig.VERSION_CODE).append(')')
        sb.append(" | 微信=").append(weChatVersion(app))
        if (app != null) sb.append(" | 电话卡=").append(ElderCallSim.describeForLog(app))
        return sb.toString()
    }

    /** 已安装微信的版本名 + 版本号（longVersionCode）；未安装或读取失败时返回可读说明 */
    fun weChatVersion(context: Context?): String {
        val app = context?.applicationContext ?: return "未知"
        return try {
            val pi = app.packageManager.getPackageInfo(WeChatCallLauncher.PKG, 0)
            val name = pi.versionName ?: "?"
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pi.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pi.versionCode.toLong()
            }
            "$name($code)"
        } catch (_: PackageManager.NameNotFoundException) {
            "未安装"
        } catch (_: Throwable) {
            "读取失败"
        }
    }

    fun logFile(context: Context): File = File(File(context.applicationContext.filesDir, DIR_NAME), FILE_NAME)

    /** 导出兜底：遮住日志中可能残留的姓名、搜索词与微信节点原文，仍保留动作、次数与 rect 便于排障 */
    fun maskSensitiveFields(raw: String): String {
        if (raw.isEmpty()) return raw
        val quotedValueRe = Regex("((?:目标|当前|文本)=')[^']*(')")
        val nameContextRe = Regex("((?:联系人|名字|搜索|找|打开|点不开|目标).{0,2}「)[^」]{1,40}(」)")
        return raw.lineSequence().joinToString("\n") { line ->
            nameContextRe.replace(quotedValueRe.replace(line, "$1***$2"), "$1**$2")
        }
    }

    /**
     * v1.1.4 / v1.1.6：导出/复制前默认脱敏。保留厂商/机型/Android 版本/应用与微信版本便于排障，
     * 隐藏硬件标识、系统构建号、电话卡账户、号码尾号、完整手机号、姓名/节点原文与 scheme query 参数。
     * 纯 JVM 函数，便于单测覆盖。
     */
    fun sanitizeForExport(raw: String, hideDevice: Boolean = true): String {
        if (!hideDevice || raw.isEmpty()) return raw
        val deviceRe = Regex(",device=[^,)]*")
        val hardwareRe = Regex(",hardware=[^,)]*")
        val buildRe = Regex("构建=[^|]*")
        val simRe = Regex("电话卡=.*")
        val tailRe = Regex("号码尾号\\s*\\d+")
        val mobileRe = Regex("(?<!\\d)1[3-9]\\d{9}(?!\\d)")
        val schemeRe = Regex("([a-zA-Z][a-zA-Z0-9+.-]*://[^\\s)\"']+)\\?[^\\s)\"']+")
        return maskSensitiveFields(raw).lineSequence().joinToString("\n") { line ->
            var s = deviceRe.replace(line, ",device=***")
            s = hardwareRe.replace(s, ",hardware=***")
            s = buildRe.replace(s, "构建=***")
            s = simRe.replace(s, "电话卡=***")
            s = tailRe.replace(s, "号码尾号 ****")
            s = mobileRe.replace(s, "1**********")
            schemeRe.replace(s, "$1?<已隐藏>")
        }
    }

    /** 读取最近日志（默认最多 24000 字，够看完整一次拨号过程与版本抬头）；默认脱敏后再输出 */
    fun readAll(context: Context, maxChars: Int = 24_000, hideDevice: Boolean = true): String {
        flushBlocking()
        return try {
            val f = logFile(context)
            if (!f.exists()) {
                "暂无日志。\n可点一次家人的「微信语音 / 微信视频」磁贴，或在子女设置里点「发一条测试提醒」，再回来查看；会自动记录手机型号、微信版本、闹钟排程与每一步。"
            } else {
                val s = sanitizeForExport(f.readText(Charsets.UTF_8), hideDevice)
                if (s.isBlank()) {
                    "暂无日志。\n可点一次家人的「微信语音 / 微信视频」磁贴，或在子女设置里点「发一条测试提醒」，再回来查看。"
                } else if (s.length > maxChars) {
                    "…（仅显示最近 $maxChars 字）\n" + s.takeLast(maxChars)
                } else {
                    s
                }
            }
        } catch (e: Throwable) {
            "读取日志失败：${e.javaClass.simpleName}"
        }
    }

    /**
     * v0.9.0：把当前日志写成文本文件，放在应用缓存目录 `cache/exports/`，供「导出/分享日志」发给家属或开发者。
     * 只写本机临时目录，不联网；默认脱敏；失败返回 null。
     */
    fun writeExport(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        hideDevice: Boolean = true,
    ): File? {
        return try {
            val app = context.applicationContext
            val dir = File(app.cacheDir, "exports").apply { mkdirs() }
            val name = "anxin-log-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(nowMs))}.txt"
            val f = File(dir, name)
            f.writeText(readAll(app, 400_000, hideDevice), Charsets.UTF_8)
            f
        } catch (_: Throwable) { null }
    }

    fun clear(context: Context) {
        synchronized(lock) {
            headerLogged = false
            val app = context.applicationContext
            enqueueLocked {
                try {
                    val f = logFile(app)
                    f.parentFile?.mkdirs()
                    f.writeText("", Charsets.UTF_8)
                } catch (_: Throwable) {}
            }
        }
    }

    private fun stamp(): String =
        SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.CHINA).format(Date())

    private fun appendLocked(f: File, line: String) {
        try {
            f.parentFile?.mkdirs()
            FileOutputStream(f, true).use { out ->
                out.write((line + "\n").toByteArray(Charsets.UTF_8))
            }
        } catch (_: Throwable) {}
    }

    private fun rotateIfNeeded(f: File) {
        try {
            if (!f.exists() || f.length() <= MAX_BYTES) return
            val bytes = f.readBytes()
            val start = (bytes.size - KEEP_BYTES.toInt()).coerceAtLeast(0)
            var tail = bytes.copyOfRange(start, bytes.size)
            val nl = tail.indexOf('\n'.code.toByte())
            if (nl >= 0 && nl < tail.size - 1) tail = tail.copyOfRange(nl + 1, tail.size)
            f.writeBytes(tail)
        } catch (_: Throwable) {}
    }
}
