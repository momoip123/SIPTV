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

    /** 能直接沿用的节目源后缀，不在表里的（如 .php）说明链接本身不是文件，改用内容嗅探 */
    private val SOURCE_EXTENSIONS = setOf(
        "m3u", "m3u8", "txt", "json", "xml", "pls", "xspf", "w3u", "conf", "csv",
        "ini", "yaml", "yml", "dat"
    )

    /**
     * 节目源落盘用的扩展名：来源是什么格式就用什么格式，不强行改成 m3u/txt。
     * - 网络链接：取链接路径的后缀（?query、#fragment 之前）
     * - 本地文件：取原文件名后缀
     * - 粘贴文本：没有文件名可依，按内容嗅探
     * 都判断不出来才退回 txt。
     */
    fun sourceExtension(url: String?, fileName: String?, content: String): String {
        val fromUrl = url?.let { link ->
            link.substringBefore('?').substringBefore('#')
                .substringAfterLast('/', "")
                .substringAfterLast('.', "")
                .lowercase()
        }
        if (fromUrl != null && fromUrl in SOURCE_EXTENSIONS) return fromUrl
        val fromFile = fileName?.substringAfterLast('.', "")?.lowercase()
        if (fromFile != null && fromFile in SOURCE_EXTENSIONS) return fromFile
        return sniffExtension(content)
    }

    /** 按内容判断格式：M3U 播放列表 / HLS 的 m3u8 / JSON / XML / PLS，其余按纯文本 */
    fun sniffExtension(content: String): String {
        val head = content.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        return when {
            head.startsWith("#EXTM3U", ignoreCase = true) ->
                if (head.contains("#EXT-X-", ignoreCase = true)) "m3u8" else "m3u"
            head.startsWith("[playlist]", ignoreCase = true) -> "pls"
            head.startsWith("{") || head.startsWith("[") -> "json"
            head.startsWith("<") -> "xml"
            else -> "txt"
        }
    }

    fun channelListFile(name: String, extension: String): String =
        "${safeFileName(name)}.${extension.removePrefix(".").ifBlank { "txt" }}"

    fun epgFile(name: String): String = "${safeFileName(name)}.xml"

    fun displayPath(context: Context): String =
        if (hasPublicAccess(context)) ROOT_NAME else root(context).absolutePath
}
