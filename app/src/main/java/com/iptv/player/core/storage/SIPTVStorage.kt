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

    /** 本次进程是否已经清过一次媒体库记录 */
    @Volatile
    private var galleryCleanedThisProcess = false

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
     * 在目录里写一个空的 .nomedia，让系统媒体库（相册）跳过这个目录。
     *
     * 台标要落在 `/storage/emulated/0/SIPTV/logo`，这是真正会被相册扫描的位置；
     * 所以不管当前有没有「所有文件访问」权限，都先尝试写公共目录，写不进去再补一份应用专属目录。
     */
    fun writeNoMedia(context: Context, folder: String): Boolean = runCatching {
        val targets = buildList {
            add(File(publicRoot(), folder))
            val fallback = File(fallbackRoot(context), folder)
            if (fallback.absolutePath != File(publicRoot(), folder).absolutePath) add(fallback)
        }
        var created = false
        targets.forEach { target ->
            runCatching {
                target.mkdirs()
                val marker = File(target, NOMEDIA)
                val wasMissing = !marker.exists()
                if (wasMissing || marker.length() > 0L) {
                    marker.writeBytes(ByteArray(0))
                }
                if (wasMissing) created = true
            }
        }
        created
    }.getOrDefault(false)

    /**
     * 让台标目录彻底从相册消失：
     * 1) 写 .nomedia —— 之后新增的图片不会再被系统索引；
     * 2) 进程内第一次调用时，对目录里已有的图片逐个触发一次媒体库重扫，
     *    让系统把之前已经建好的旧索引删掉（相册里那些残留记录就是这么来的）。
     */
    fun hideFolderFromGallery(context: Context, folder: String): Boolean = runCatching {
        writeNoMedia(context, folder)
        if (!galleryCleanedThisProcess) {
            galleryCleanedThisProcess = true
            val files = File(publicRoot(), folder).listFiles().orEmpty()
                .filter { it.isFile && it.extension.lowercase() in IMAGE_EXTENSIONS }
                .map { it.absolutePath }
            if (files.isNotEmpty()) {
                MediaScannerConnection.scanFile(context, files.toTypedArray(), null, null)
            }
        }
        true
    }.getOrDefault(false)

    /** 目录里是否已经放好了 .nomedia（台标页用来展示状态） */
    fun hasNoMediaMarker(folder: String): Boolean =
        runCatching { File(File(publicRoot(), folder), NOMEDIA).exists() }.getOrDefault(false)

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
