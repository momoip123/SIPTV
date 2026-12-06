package com.iptv.player.core.storage

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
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

    /** 放在目录里可以让系统相册跳过整个目录 */
    const val NOMEDIA = ".nomedia"

    private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
    private const val PREFS_NAME = "siptv_storage"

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
        // 台标目录是纯素材目录，先放好 .nomedia，别让系统相册去索引用户拷进来的图片
        writeNoMedia(context, LOGO)
        true
    }.getOrDefault(false)

    /**
     * 在目录里写一个空的 .nomedia，让系统相册（MediaStore）跳过这个目录。
     * 返回 true 表示这次是新建的标记（之前没有）。
     */
    fun writeNoMedia(context: Context, folder: String): Boolean = runCatching {
        val marker = File(dir(context, folder), NOMEDIA)
        val created = !marker.exists()
        if (created || marker.length() > 0L) {
            marker.writeBytes(ByteArray(0))
        }
        created
    }.getOrDefault(false)

    /**
     * 让某个目录彻底从相册消失：
     * 1) 写 .nomedia（之后新增的图片不会再被索引）
     * 2) 对目录里已有的图片逐个触发一次重扫，让媒体库把旧记录删掉
     *
     * 第 2 步只需要做一次，用 SharedPreferences 记住，避免每次进页面都扫一遍。
     */
    fun hideFolderFromGallery(context: Context, folder: String): Boolean = runCatching {
        val created = writeNoMedia(context, folder)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "gallery_hidden_$folder"
        val alreadyCleaned = prefs.getBoolean(key, false)
        if (created || !alreadyCleaned) {
            val files = dir(context, folder).listFiles().orEmpty()
                .filter { it.isFile && it.extension.lowercase() in IMAGE_EXTENSIONS }
                .map { it.absolutePath }
            if (files.isNotEmpty()) {
                MediaScannerConnection.scanFile(context, files.toTypedArray(), null, null)
            }
            prefs.edit().putBoolean(key, true).apply()
        }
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
