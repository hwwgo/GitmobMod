package com.gitmob.android.util

import android.content.Context
import android.util.Log
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** 日志等级 */
enum class LogLevel(val tag: String, val priority: Int) {
    VERBOSE("V", Log.VERBOSE),
    DEBUG  ("D", Log.DEBUG),
    INFO   ("I", Log.INFO),
    WARN   ("W", Log.WARN),
    ERROR  ("E", Log.ERROR),
    NONE   ("_", 99),           // 关闭写入
}

data class LogEntry(
    val time: String,
    val level: LogLevel,
    val tag: String,
    val msg: String,
)

/**
 * GitMob 日志管理器
 * - 内存缓存最近 500 条（供 UI 实时展示）
 * - 写入 files/logs/gitmob_YYYY-MM-DD.log（每天一个文件）
 * - 最多保留 7 天
 *
 * 性能注意：写文件交给一个独立 IO 线程（Channel 排队 + 常驻 BufferedWriter），
 * 调用线程只做入队。以前是 `file.appendText()` 同步打开-写入-关闭，
 * 一条日志三次系统调用；这些调用散落在网络回调和状态更新里，偶尔就卡掉一帧。
 */
object LogManager {

    private const val APP_TAG = "GitMob"
    private const val MAX_MEM = 500
    private const val MAX_DAYS = 7

    @Volatile var minLevel: LogLevel = LogLevel.DEBUG
        private set

    // 内存队列：ArrayDeque + 锁。ConcurrentLinkedQueue.size() 是 O(n)，
    // 每条日志都要把 500 个元素数一遍，纯属浪费
    private val memQueue = ArrayDeque<LogEntry>(MAX_MEM + 1)
    private val memLock = Any()

    // java.time 的 DateTimeFormatter 线程安全；SimpleDateFormat 不是，
    // 多线程写日志时会偶发错乱
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.getDefault())
    private val fileFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.getDefault())

    @Volatile private var logDir: File? = null

    // ── 后台写盘 ──────────────────────────────────────────────
    private sealed interface Msg {
        data class Line(val dir: File, val day: String, val entry: LogEntry) : Msg
        data class Clear(val file: File?) : Msg
    }

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val channel = Channel<Msg>(Channel.UNLIMITED)

    /** 常驻消费者：串行写文件，只有它碰 writer */
    private val pump = ioScope.launch {
        var writer: BufferedWriter? = null
        var writerDay = ""
        var pending = 0
        for (msg in channel) {
            try {
                when (msg) {
                    is Msg.Line -> {
                        var w = writer
                        if (w == null || msg.day != writerDay) {
                            w?.flush()
                            w?.close()
                            w = FileOutputStream(File(msg.dir, "gitmob_${msg.day}.log"), true).bufferedWriter()
                            writer = w
                            writerDay = msg.day
                        }
                        w.write("${msg.entry.time} [${msg.entry.level.tag}] ${msg.entry.tag}: ${msg.entry.msg}\n")
                        pending++
                        if (pending >= 20) {
                            w.flush()
                            pending = 0
                        }
                    }
                    is Msg.Clear -> {
                        // 先关掉句柄，否则删掉的只是目录项，写继续落在已删除的 inode 上
                        writer?.flush()
                        writer?.close()
                        writer = null
                        writerDay = ""
                        pending = 0
                        msg.file?.delete()
                        pruneOldLogs()
                    }
                }
            } catch (_: Exception) {
                // 写失败就放弃这一条，日志不能影响主流程
            }
        }
        try { writer?.flush(); writer?.close() } catch (_: Exception) {}
    }

    fun init(context: Context, level: LogLevel = LogLevel.DEBUG) {
        minLevel = level
        logDir = context.getExternalFilesDir("logs")?.also { it.mkdirs() }
        // 清理旧日志放到后台，别占启动那段主线程
        ioScope.launch { pruneOldLogs() }
        i("LogManager", "日志系统初始化，等级：${level.name}，目录：${logDir?.absolutePath}")
    }

    fun setLevel(level: LogLevel) {
        minLevel = level
        i("LogManager", "日志等级变更为 ${level.name}")
    }

    // ─── 快捷方法 ────────────────────────────────────────────
    fun v(tag: String, msg: String) = write(LogLevel.VERBOSE, tag, msg)
    fun d(tag: String, msg: String) = write(LogLevel.DEBUG,   tag, msg)
    fun i(tag: String, msg: String) = write(LogLevel.INFO,    tag, msg)
    fun w(tag: String, msg: String, e: Throwable? = null) =
        write(LogLevel.WARN, tag, if (e != null) "$msg\n${e.stackTraceToString().take(400)}" else msg)
    fun e(tag: String, msg: String, e: Throwable? = null) =
        write(LogLevel.ERROR, tag, if (e != null) "$msg\n${e.stackTraceToString().take(400)}" else msg)

    fun write(level: LogLevel, tag: String, msg: String) {
        if (level.priority < minLevel.priority) return

        // logcat 保留，方便 adb logcat 现场排查（开销远小于磁盘）
        Log.println(level.priority, "$APP_TAG/$tag", msg)

        val now = LocalDateTime.now()
        val entry = LogEntry(time = now.format(timeFmt), level = level, tag = tag, msg = msg)

        synchronized(memLock) {
            memQueue.addLast(entry)
            while (memQueue.size > MAX_MEM) memQueue.pollFirst()
        }

        val dir = logDir ?: return
        // trySend：只在队列满/关闭时失败，绝不阻塞调用线程
        channel.trySend(Msg.Line(dir, now.format(fileFmt), entry))
    }

    /** 内存中最近的日志（最新在前）*/
    fun recent(maxCount: Int = 200): List<LogEntry> = synchronized(memLock) {
        memQueue.toList().takeLast(maxCount).reversed()
    }

    /** 当前日志文件 File 对象（可能不存在） */
    fun currentLogFile(): File? {
        val dir = logDir ?: return null
        return File(dir, "gitmob_${LocalDateTime.now().format(fileFmt)}.log")
    }

    /** 所有日志文件列表 */
    fun logFiles(): List<File> = logDir?.listFiles()
        ?.filter { it.name.endsWith(".log") }
        ?.sortedByDescending { it.name } ?: emptyList()

    /** 清空当天日志文件和内存队列 */
    fun clearToday() {
        synchronized(memLock) { memQueue.clear() }
        channel.trySend(Msg.Clear(currentLogFile()))
        i("LogManager", "日志已清空")
    }

    /** 删除 7 天以上的旧日志 */
    private fun pruneOldLogs() {
        logDir?.listFiles()
            ?.filter { it.name.endsWith(".log") }
            ?.sortedByDescending { it.name }
            ?.drop(MAX_DAYS)
            ?.forEach { it.delete() }
    }
}
