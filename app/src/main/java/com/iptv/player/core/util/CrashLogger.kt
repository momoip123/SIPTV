package com.iptv.player.core.util

import android.content.Context
import android.util.Log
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
    private const val DIR_NAME = "crash"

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
