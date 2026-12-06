package com.iptv.player.core.storage

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import java.io.File
import java.io.OutputStream

/**
 * 统一的 SIPTV 外置目录。
 *
 * 有“所有文件访问”权限时落在手机存储根目录：/storage/emulated/0/SIPTV；
 * 未授权时退回应用专属外置目录，保证功能仍可用。
 */
object SIPTVStorage {

    const val ROOT_NAME = "SIPTV"
    const val LOGO = "logo"
    const val EPG = "epg"
    const val PICTURE = "picture"
    const val VIDEO = "video"
    const val WEATHER_API = "weatherapi"
    const val LOCAL_SUBTITLE = "Local subtitle recognition"
    const val LIST = "list"

    val DIRECTORIES = listOf(LOGO, EPG, PICTURE, VIDEO, WEATHER_API, LOCAL_SUBTITLE, LIST)

    /** Android 11+ 需要 MANAGE_EXTERNAL_STORAGE；旧版本需要写外置存储权限。 */
    fun hasPublicAccess(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            @Suppress("DEPRECATION")
            Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
        }

    @Suppress("DEPRECATION")
    fun publicRoot(): File = File(Environment.getExternalStorageDirectory(), ROOT_NAME)

    private fun fallbackRoot(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, ROOT_NAME)

    fun root(context: Context): File =
        if (hasPublicAccess(context)) publicRoot() else fallbackRoot(context)

    fun dir(context: Context, name: String): File =
        File(root(context), name).apply { mkdirs() }

    fun ensureAll(context: Context): Boolean = runCatching {
        DIRECTORIES.forEach { dir(context, it) }
        true
    }.getOrDefault(false)

    fun writeText(
        context: Context,
        folder: String,
        fileName: String,
        content: String
    ): Boolean = runCatching {
        val target = File(dir(context, folder), safeFileName(fileName))
        target.writeText(content, Charsets.UTF_8)
        true
    }.getOrDefault(false)

    fun openOutput(context: Context, folder: String, fileName: String): OutputStream? =
        runCatching {
            val target = File(dir(context, folder), safeFileName(fileName))
            target.outputStream()
        }.getOrNull()

    fun deleteFile(context: Context, folder: String, fileName: String): Boolean = runCatching {
        File(dir(context, folder), safeFileName(fileName)).delete()
    }.getOrDefault(false)

    fun safeFileName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n]"), "_")
            .trim('.', ' ')
            .take(80)
        return cleaned.ifBlank { "untitled" }
    }

    fun channelListFile(name: String, content: String): String {
        val ext = if (content.contains("#EXTM3U", ignoreCase = true)) "m3u" else "txt"
        return "${safeFileName(name)}.$ext"
    }

    fun epgFile(name: String): String = "${safeFileName(name)}.xml"

    fun displayPath(context: Context): String =
        if (hasPublicAccess(context)) ROOT_NAME else root(context).absolutePath
}
