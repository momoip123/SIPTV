package com.iptv.player.data.network

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.PushbackInputStream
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
        /** 播放列表（M3U/TXT）文本上限 */
        private const val MAX_TEXT_BYTES = 40L * 1024 * 1024 // 40MB
        /** EPG 流式读取上限：解压后常见的全量节目单可达数百 MB，留足空间同时防炸弹 */
        private const val MAX_STREAM_BYTES = 600L * 1024 * 1024 // 600MB
        const val DEFAULT_USER_AGENT =
            "IPTVPlayer/1.0 (Android; +https://github.com/momoip123/SIPTV)"

        /** 用户未填写 UA 时使用的默认值 */
        fun normalizeUserAgent(value: String?): String =
            value?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_USER_AGENT
    }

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

    /**
     * 以流式方式打开远程内容（EPG 用）。真正的边下边解析，不再把整个文件读进内存。
     *
     * 关键点：
     * - 自动剥离 gzip：既处理传输层 `Content-Encoding: gzip`，也处理 `.xml.gz` 文件本身的 gzip 头，
     *   甚至两者叠加（先 gzip 传输再 gzip 文件）也能正确展开，最多展开两层。
     * - 解压后的字节数有上限（防压缩炸弹），但上限远高于内存缓冲方案，大体积 EPG 也能读完。
     * - 调用方必须 `use` 关闭，关闭流即关闭底层 HTTP 响应。
     */
    suspend fun openStream(
        url: String,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 30_000,
        userAgent: String? = null
    ): InputStream = openStreamWithLength(url, connectTimeoutMs, readTimeoutMs, userAgent).first

    /**
     * 同 [openStream]，额外返回服务器声明的 Content-Length（未知时为 -1），
     * 供 EPG 导入显示下载百分比。
     *
     * 注意：长度是压缩后的字节数，解压后读到的字节可能更多，调用方需要自行 clamp。
     */
    suspend fun openStreamWithLength(
        url: String,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 30_000,
        userAgent: String? = null
    ): Pair<InputStream, Long> = withContext(Dispatchers.IO) {
        var attempt = 0
        var firstError: DownloadException? = null
        while (true) {
            try {
                return@withContext executeStream(url, connectTimeoutMs, readTimeoutMs, userAgent)
            } catch (e: DownloadException) {
                if (firstError == null) firstError = e
                // 5xx / 超时 / 连接失败 允许重试一次，其余错误直接抛出
                val retryable = e.message == "timeout" ||
                    (e.message?.contains("HTTP 5") == true) ||
                    (e.message?.startsWith("网络连接失败") == true)
                if (!retryable || attempt >= 1) {
                    // 重试仍失败时优先抛出首次的真实原因（例如更具体的 HTTP 504）
                    throw firstError ?: e
                }
                attempt++
                try {
                    Thread.sleep(800)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }
        @Suppress("UNREACHABLE_CODE")
        throw DownloadException("下载失败")
    }

    private fun executeStream(
        url: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        userAgent: String?
    ): Pair<InputStream, Long> {
        val request = buildGetRequest(url, userAgent)
        val response = try {
            clientWith(connectTimeoutMs, readTimeoutMs).newCall(request).execute()
        } catch (e: java.net.SocketTimeoutException) {
            throw DownloadException("timeout", e)
        } catch (e: IOException) {
            throw DownloadException("网络连接失败：${e.message ?: "无法连接服务器"}", e)
        }

        if (!response.isSuccessful) {
            val code = response.code
            response.close()
            throw DownloadException("服务器返回 HTTP $code")
        }
        val body = response.body
        if (body == null) {
            response.close()
            throw DownloadException("响应为空")
        }

        // 传输层可能已经 gzip 压缩过一次，文件本身又可能是 .gz，这里按魔数逐层展开
        var stream: InputStream = body.byteStream()
        stream = unwrapGzipLayers(stream, maxLayers = 2)
        return LimitedInputStream(stream, MAX_STREAM_BYTES) to body.contentLength()
    }

    suspend fun downloadText(
        url: String,
        connectTimeoutMs: Int = 8000,
        readTimeoutMs: Int = 8000,
        userAgent: String? = null
    ): String = withContext(Dispatchers.IO) {
        val text = readAllBytes(url, connectTimeoutMs, readTimeoutMs, MAX_TEXT_BYTES, userAgent)
        decodeText(text)
    }

    suspend fun downloadBytes(
        url: String,
        connectTimeoutMs: Int = 8000,
        readTimeoutMs: Int = 8000,
        userAgent: String? = null
    ): ByteArray = readAllBytes(url, connectTimeoutMs, readTimeoutMs, MAX_TEXT_BYTES, userAgent)

    private suspend fun readAllBytes(
        url: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        maxBytes: Long,
        userAgent: String? = null
    ): ByteArray = withContext(Dispatchers.IO) {
        openStream(url, connectTimeoutMs, readTimeoutMs, userAgent).use { input ->
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(8 * 1024)
            var total = 0L
            while (true) {
                val read = try {
                    input.read(chunk)
                } catch (e: java.net.SocketTimeoutException) {
                    throw DownloadException("timeout", e)
                } catch (e: IOException) {
                    throw DownloadException("下载中断：${e.message ?: "网络不稳定"}", e)
                }
                if (read <= 0) break
                total += read
                if (total > maxBytes) throw DownloadException("文件过大（超过 ${maxBytes / (1024 * 1024)}MB）")
                out.write(chunk, 0, read)
            }
            out.toByteArray()
        }
    }

    private fun buildGetRequest(url: String, userAgent: String?): Request {
        if (url.isBlank()) throw DownloadException("链接为空")
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            throw DownloadException("链接必须以 http:// 或 https:// 开头")
        }
        return Request.Builder()
            .url(url)
            .header("User-Agent", normalizeUserAgent(userAgent))
            .header("Accept", "*/*")
            .header("Accept-Encoding", "gzip")
            .get()
            .build()
    }

    /**
     * 按 gzip 魔数逐层展开。读取前两个字节探测，不是 gzip 就把字节退回，
     * 这样对普通文本 / XML 不会产生任何副作用。
     */
    private fun unwrapGzipLayers(input: InputStream, maxLayers: Int): InputStream {
        var current: InputStream = input
        var layers = 0
        while (layers < maxLayers) {
            val pushback = PushbackInputStream(current, 2)
            val b0 = pushback.read()
            val b1 = pushback.read()
            val isGzip = b0 == 0x1f && b1 == 0x8b
            if (b1 >= 0) pushback.unread(b1)
            if (b0 >= 0) pushback.unread(b0)
            if (!isGzip) return pushback
            current = GZIPInputStream(pushback)
            layers++
        }
        return current
    }

    /** 统计解压后实际读出的字节数，防止压缩炸弹把内存/磁盘撑爆 */
    private class LimitedInputStream(
        private val delegate: InputStream,
        private val maxBytes: Long
    ) : InputStream() {
        private var count = 0L

        private fun account(n: Int) {
            if (n > 0) {
                count += n
                if (count > maxBytes) {
                    throw DownloadException("文件过大（超过 ${maxBytes / (1024 * 1024)}MB）")
                }
            }
        }

        override fun read(): Int {
            val b = delegate.read()
            account(if (b >= 0) 1 else 0)
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = delegate.read(b, off, len)
            account(n)
            return n
        }

        override fun skip(n: Long): Long {
            val skipped = delegate.skip(n)
            account(skipped.toInt())
            return skipped
        }

        override fun available(): Int = delegate.available()

        override fun close() = delegate.close()
    }

    private fun decodeText(bytes: ByteArray): String {
        // 优先按 UTF-8 解析；若含 BOM 则去掉
        val text = bytes.toString(Charsets.UTF_8)
        return text.removePrefix("\uFEFF")
    }
}
