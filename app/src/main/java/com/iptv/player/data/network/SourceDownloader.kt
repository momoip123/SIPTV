package com.iptv.player.data.network

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 直播源 / EPG 网络下载器。
 *
 * - 所有请求都在 IO 线程执行，避免主线程网络操作。
 * - 显式设置连接与读取超时，超时抛出明确异常，由上层转换为可读提示。
 * - 支持 gzip（.gz 后缀或 gzip 文件头），限制最大体积防止恶意超大文件。
 * - 不打印 URL 之外的任何内容，不写日志泄漏用户源地址。
 */
class SourceDownloader {

    companion object {
        private const val MAX_BYTES = 40 * 1024 * 1024 // 40MB 上限
        private const val USER_AGENT =
            "IPTVPlayer/1.0 (Android; +https://github.com/momoip123/SIPTV)"
    }

    data class Download(
        val bytes: ByteArray,
        val contentType: String?,
        val contentEncoding: String?
    )

    class DownloadException(message: String, cause: Throwable? = null) : Exception(message, cause)

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    /** 使用自定义超时（来自播放器设置） */
    private fun clientWith(connectTimeoutMs: Int, readTimeoutMs: Int): OkHttpClient =
        client.newBuilder()
            .connectTimeout(connectTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(readTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .build()

    suspend fun downloadText(
        url: String,
        connectTimeoutMs: Int = 8000,
        readTimeoutMs: Int = 8000
    ): String = withContext(Dispatchers.IO) {
        val downloaded = download(url, connectTimeoutMs, readTimeoutMs)
        decodeText(decompress(downloaded))
    }

    suspend fun downloadBytes(
        url: String,
        connectTimeoutMs: Int = 8000,
        readTimeoutMs: Int = 8000
    ): ByteArray = withContext(Dispatchers.IO) {
        decompress(download(url, connectTimeoutMs, readTimeoutMs))
    }

    suspend fun openStream(
        url: String,
        connectTimeoutMs: Int = 8000,
        readTimeoutMs: Int = 8000
    ): InputStream = withContext(Dispatchers.IO) {
        ByteArrayInputStream(decompress(download(url, connectTimeoutMs, readTimeoutMs)))
    }

    private fun download(url: String, connectTimeoutMs: Int, readTimeoutMs: Int): Download {
        if (url.isBlank()) throw DownloadException("链接为空")
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            throw DownloadException("链接必须以 http:// 或 https:// 开头")
        }
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "*/*")
            .header("Accept-Encoding", "gzip")
            .get()
            .build()

        return try {
            clientWith(connectTimeoutMs, readTimeoutMs).newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw DownloadException("服务器返回 HTTP ${response.code}")
                }
                val body = response.body ?: throw DownloadException("响应为空")
                val buffer = ByteArrayOutputStream()
                body.byteStream().use { input ->
                    val chunk = ByteArray(8 * 1024)
                    var total = 0
                    while (true) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_BYTES) throw DownloadException("文件过大（超过 40MB）")
                        buffer.write(chunk, 0, read)
                    }
                }
                Download(
                    bytes = buffer.toByteArray(),
                    contentType = response.header("Content-Type"),
                    contentEncoding = response.header("Content-Encoding")
                )
            }
        } catch (e: DownloadException) {
            throw e
        } catch (e: java.net.SocketTimeoutException) {
            throw DownloadException("timeout", e)
        } catch (e: IOException) {
            throw DownloadException(e.message ?: "网络请求失败", e)
        }
    }

    private fun decompress(download: Download): ByteArray {
        val raw = download.bytes
        val gzipByHeader = download.contentEncoding?.contains("gzip", true) == true
        val gzipByMagic = raw.size > 2 && raw[0] == 0x1f.toByte() && raw[1] == 0x8b.toByte()
        if (!gzipByHeader && !gzipByMagic) return raw
        return GZIPInputStream(ByteArrayInputStream(raw)).use { input ->
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                out.write(chunk, 0, read)
                if (out.size() > MAX_BYTES) throw DownloadException("解压后文件过大")
            }
            out.toByteArray()
        }
    }

    private fun decodeText(bytes: ByteArray): String {
        // 优先按 UTF-8 解析；若含 BOM 则去掉
        val text = bytes.toString(Charsets.UTF_8)
        return text.removePrefix("\uFEFF")
    }
}
