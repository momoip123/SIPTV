package com.iptv.player.core.util

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.iptv.player.core.storage.SIPTVStorage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 崩溃日志落盘。
 *
 * 主线程未捕获异常会直接把进程干掉，用户只看到“闪退”，拿不到任何信息。
 * 这里挂一个全局 handler：先把堆栈写到 SIPTV/crash/ 下（没有存储权限时退回
 * 应用私有目录），再交回系统默认处理，保证不改变原有崩溃行为。
 */
object CrashLogger {

    private const val TAG = "CrashLogger"
    private const val MAX_FILES = 5
    private const val MAX_EXIT_FILES = 8
    private const val PREF_NAME = "crash-logger"
    private const val KEY_LAST_EXIT_TS = "last_exit_ts"
    private const val DIR_NAME = "crash"

    /**
     * 把系统记录的上一次退出原因落盘（Android 11+）。
     *
     * 原生库崩溃（SIGSEGV/SIGABRT）、被系统低内存杀掉、ANR 都会直接结束进程，
     * JVM 层的 UncaughtExceptionHandler 完全收不到；而 ApplicationExitInfo 能拿到
     * 系统记的 reason 和描述，用户下次打开 App 时就把上一轮的死因写进 crash 目录。
     */
    fun recordPreviousExits(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        readExitReasons(context)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun readExitReasons(context: Context) {
        val appContext = context.applicationContext
        runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return@runCatching
            val mine = appContext.packageName
            val prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val since = prefs.getLong(KEY_LAST_EXIT_TS, 0L)
            var newest = since
            am.getHistoricalProcessExitReasons(mine, 0, 6).forEach { info ->
                if (info.processName != null && !info.processName.startsWith(mine)) return@forEach
                val ts = info.timestamp
                if (ts <= since) return@forEach
                if (ts > newest) newest = ts
                // 正常退出/主动杀掉不算崩溃，不写噪音日志
                if (info.reason == ApplicationExitInfo.REASON_USER_REQUESTED) return@forEach
                writeExit(appContext, info)
            }
            if (newest > since) prefs.edit().putLong(KEY_LAST_EXIT_TS, newest).apply()
        }.onFailure { Log.e(TAG, "read exit reasons failed", it) }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun writeExit(context: Context, info: ApplicationExitInfo) {
        val dir = crashDir(context) ?: return
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(info.timestamp))
        val reason = when (info.reason) {
            ApplicationExitInfo.REASON_CRASH -> "crash-java"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "crash-native"
            ApplicationExitInfo.REASON_ANR -> "anr"
            ApplicationExitInfo.REASON_LOW_MEMORY -> "low-memory-killed"
            ApplicationExitInfo.REASON_SIGNALED -> "signaled"
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "init-failure"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "resource-abuse"
            ApplicationExitInfo.REASON_OTHER -> "other"
            else -> "reason-${info.reason}"
        }
        val file = File(dir, "exit-$reason-$stamp.txt")
        runCatching {
            file.writeText(
                buildString {
                    appendLine("time: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(info.timestamp)))
                    appendLine("kind: exit")
                    appendLine("reason: $reason (${info.reason})")
                    appendLine("importance: ${info.importance}")
                    appendLine("pss(KB): ${info.pss}  rss(KB): ${info.rss}")
                    appendLine("device: " + Build.MANUFACTURER + " " + Build.MODEL +
                        " / Android " + Build.VERSION.RELEASE + " / " + Build.SUPPORTED_ABIS.joinToString())
                    appendLine("ramClass(MB): " + ramClass(context))
                    appendLine()
                    appendLine(info.description ?: "(no description)")
                    val trace = runCatching { info.traceInputStream }.getOrNull()
                    if (trace != null) {
                        appendLine()
                        appendLine(trace.bufferedReader().use { it.readText().take(20_000) })
                        runCatching { trace.close() }
                    }
                }
            )
            Log.e(TAG, "previous exit recorded: ${file.absolutePath} reason=$reason")
        }
        dir.listFiles()
            ?.filter { it.name.startsWith("exit-") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(MAX_EXIT_FILES)
            ?.forEach { runCatching { it.delete() } }
    }

    private fun ramClass(context: Context): Int =
        runCatching {
            (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).memoryClass
        }.getOrDefault(-1)

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(appContext, thread, error) }
                .onFailure { Log.e(TAG, "write crash log failed", it) }
            previous?.uncaughtException(thread, error)
        }
    }

    /**
     * 不致命的功能异常也落一份，文件名带 kind 前缀（如 epg-error-20261206-180000.txt）。
     * 用户反馈“某功能坏掉/偶发闪退”时，这些文件就是直接证据。
     */
    fun record(context: Context, kind: String, error: Throwable) {
        runCatching {
            val dir = crashDir(context.applicationContext) ?: return@runCatching
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            File(dir, "$kind-$stamp.txt").writeText(
                buildString {
                    appendLine("time: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
                    appendLine("kind: $kind")
                    appendLine("device: " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL +
                        " / Android " + android.os.Build.VERSION.RELEASE)
                    appendLine()
                    appendLine(Log.getStackTraceString(error))
                }
            )
        }
    }

    private fun write(context: Context, thread: Thread, error: Throwable) {
        val dir = crashDir(context)
        if (dir == null) {
            Log.e(TAG, "no writable crash dir", error)
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "crash-$stamp.txt")
        file.writeText(
            buildString {
                appendLine("time: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
                appendLine("thread: " + thread.name)
                appendLine("device: " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL +
                    " / Android " + android.os.Build.VERSION.RELEASE)
                appendLine()
                appendLine(Log.getStackTraceString(error))
            }
        )
        Log.e(TAG, "crash log written: ${file.absolutePath}", error)
        // 只保留最近几份，避免长期占用空间
        dir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(MAX_FILES)
            ?.forEach { runCatching { it.delete() } }
    }

    private fun crashDir(context: Context): File? {
        val candidates = listOfNotNull(
            runCatching { File(SIPTVStorage.publicRoot(), DIR_NAME) }.getOrNull(),
            context.getExternalFilesDir(null)?.let { File(it, DIR_NAME) }
        )
        for (dir in candidates) {
            val ok = runCatching { dir.mkdirs() || dir.isDirectory }.getOrDefault(false)
            if (ok && dir.canWrite()) return dir
        }
        return null
    }
}
