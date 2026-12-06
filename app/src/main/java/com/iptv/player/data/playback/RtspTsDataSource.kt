package com.iptv.player.data.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.iptv.player.data.proxy.HttpConnectSocketFactory
import com.iptv.player.data.proxy.ProxyProfile
import com.iptv.player.data.proxy.ProxyStore
import com.iptv.player.data.proxy.ProxyType
import com.iptv.player.data.proxy.Socks5SocketFactory
import com.iptv.player.domain.model.PlayerSettings
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.SocketFactory

/** RTSP DESCRIBE 的最小结果，供播放前判断是不是 MPEG-TS over RTP。 */
internal data class RtspDescription(
    val baseUrl: String,
    val controlUrl: String?,
    val session: String?,
    val isMpegTs: Boolean
)

/** 判断 RTSP SDP 是否声明了 MP2T/MPEG-TS over RTP。Media3 原生 RTSP 不支持这个载荷。 */
internal object RtspTsProbe {

    fun describe(url: String, proxy: ProxyProfile?, settings: PlayerSettings): RtspDescription? =
        runCatching {
            val target = parseTarget(url)
            val socket = openSocket(target, proxy, settings)
            try {
                val input = BufferedInputStream(socket.getInputStream())
                val output = socket.getOutputStream()
                val cseq = AtomicInteger(1)
                val response = request(
                    input, output, cseq,
                    method = "DESCRIBE",
                    url = url,
                    headers = mapOf(
                        "Accept" to "application/sdp",
                        "User-Agent" to RTSP_USER_AGENT
                    )
                )
                if (response.status !in 200..299) return null
                val body = response.body.toString(Charsets.UTF_8)
                val base = response.headers["content-base"]
                    ?.takeIf { it.isNotBlank() }
                    ?: url.substringBefore('?')
                val control = Regex("(?im)^a=control:(.+)$")
                    .find(body)?.groupValues?.getOrNull(1)?.trim()
                val isMpegTs = body.contains("MP2T", ignoreCase = true) ||
                    body.contains("MPEG-TS", ignoreCase = true) ||
                    Regex("(?im)^m=.*\\s33\\s*$").containsMatchIn(body)
                RtspDescription(base, control, response.headers["session"], isMpegTs)
            } finally {
                runCatching { socket.close() }
            }
        }.getOrNull()

    private fun request(
        input: InputStream,
        output: OutputStream,
        cseq: AtomicInteger,
        method: String,
        url: String,
        headers: Map<String, String>
    ): RtspResponse {
        val seq = cseq.getAndIncrement()
        val builder = StringBuilder()
            .append(method).append(' ').append(url).append(" RTSP/1.0\r\n")
            .append("CSeq: ").append(seq).append("\r\n")
        headers.forEach { (name, value) -> builder.append(name).append(": ").append(value).append("\r\n") }
        builder.append("\r\n")
        synchronized(output) {
            output.write(builder.toString().toByteArray(Charsets.UTF_8))
            output.flush()
        }
        return readResponse(input)
    }
}

/**
 * 把 RTSP 的 RTP/AVP/TCP 交错帧转换成连续 MPEG-TS 字节流。
 *
 * 这是给国内 IPTV 常见的 `m=video 0 MP2T/AVP 33` 源准备的：
 * Media3 自带 RtspMediaSource 没有 MP2T 载荷分支，但 TS 本身可以交给
 * ProgressiveMediaSource + TsExtractor 解码，因此这里只负责把 RTSP
 * 控制面、SOCKS5/HTTP 代理、RTP 解包和 TS 字节流接起来。
 */
class RtspTsDataSource(
    private val proxy: ProxyProfile?,
    private val settings: PlayerSettings
) : DataSource {

    private var uri: Uri? = null
    private var socket: Socket? = null
    private var input: BufferedInputStream? = null
    private var output: OutputStream? = null
    private var cseq = AtomicInteger(1)
    private var session: String? = null
    private var baseUrl: String = ""
    private var videoChannel = 0
    private var payload: ByteArray = ByteArray(0)
    private var payloadOffset = 0
    private var bytesRead = 0L
    private var keepAlive: ScheduledExecutorService? = null
    private var closed = false

    override fun addTransferListener(transferListener: TransferListener) {
        // 该源按字节流连续读取，不需要额外的传输统计监听。
    }

    override fun open(dataSpec: DataSpec): Long {
        if (socket != null) close()
        closed = false
        session = null
        cseq = AtomicInteger(1)
        videoChannel = 0
        bytesRead = 0L
        payload = ByteArray(0)
        payloadOffset = 0
        uri = dataSpec.uri
        val url = dataSpec.uri.toString()
        val target = parseTarget(url)
        baseUrl = url.substringBefore('?')
        socket = openSocket(target, proxy, settings)
        // 服务器长时间不发包时不要永久阻塞在 read 上，超时交给播放器出错误页
        runCatching { socket?.soTimeout = settings.readTimeoutMs }
        input = BufferedInputStream(socket!!.getInputStream())
        output = socket!!.getOutputStream()

        val described = request(
            method = "DESCRIBE",
            url = url,
            headers = mapOf(
                "Accept" to "application/sdp",
                "User-Agent" to RTSP_USER_AGENT
            )
        )
        if (described.status !in 200..299) {
            throw IOException("RTSP DESCRIBE 失败：HTTP ${described.status}")
        }
        val sdp = described.body.toString(Charsets.UTF_8)
        if (!isMpegTsSdp(sdp)) {
            throw IOException("RTSP 源不是 MP2T/MPEG-TS，不能走这条链路")
        }
        session = described.headers["session"]?.substringBefore(';')?.trim()
        baseUrl = described.headers["content-base"]?.takeIf { it.isNotBlank() }
            ?: url.substringBefore('?')

        val control = Regex("(?im)^a=control:(.+)$")
            .find(sdp)?.groupValues?.getOrNull(1)?.trim()
        val setupUrl = resolveControlUrl(baseUrl, control)
        val setup = request(
            method = "SETUP",
            url = setupUrl,
            headers = mapOf(
                "Transport" to "RTP/AVP/TCP;unicast;interleaved=0-1",
                "User-Agent" to RTSP_USER_AGENT,
                "Session" to session.orEmpty()
            )
        )
        if (setup.status !in 200..299) {
            throw IOException("RTSP SETUP 失败：HTTP ${setup.status}")
        }
        session = setup.headers["session"]?.substringBefore(';')?.trim() ?: session
        parseInterleaved(setup.headers["transport"])

        // 回看地址形如 rtsp://.../xxx.smil?playseek=20261205120000-20261205123000，
        // 时移定位写在 query 里：PLAY 请求必须带上，否则服务器只会从直播当前时刻开始发流。
        val playseekQuery = url.substringAfter('?', "").takeIf { it.isNotBlank() }
        val playUrl = if (playseekQuery != null) "$baseUrl?$playseekQuery" else baseUrl
        val play = request(
            method = "PLAY",
            url = playUrl,
            headers = mapOf(
                "Range" to "npt=0.000-",
                "User-Agent" to RTSP_USER_AGENT,
                "Session" to session.orEmpty()
            )
        )
        if (play.status !in 200..299) {
            throw IOException("RTSP PLAY 失败：HTTP ${play.status}")
        }
        startKeepAlive()
        return C.LENGTH_UNSET.toLong()
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        while (payloadOffset >= payload.size) {
            payload = readVideoPayload() ?: return C.RESULT_END_OF_INPUT
            payloadOffset = 0
        }
        val count = minOf(length, payload.size - payloadOffset)
        System.arraycopy(payload, payloadOffset, buffer, offset, count)
        payloadOffset += count
        bytesRead += count
        return count
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        if (closed) return
        closed = true
        keepAlive?.shutdownNow()
        keepAlive = null
        runCatching { sendTeardown() }
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
        payload = ByteArray(0)
        payloadOffset = 0
    }

    private fun readVideoPayload(): ByteArray? {
        val stream = input ?: return null
        while (true) {
            val first = stream.read()
            if (first < 0) return null
            if (first != '$'.code) {
                // PLAY 之后偶尔会混进 RTSP keep-alive 响应；跳过非交错帧。
                continue
            }
            val channel = stream.read()
            if (channel < 0) return null
            val lengthHigh = stream.read()
            val lengthLow = stream.read()
            if (lengthLow < 0) return null
            val frameLength = (lengthHigh shl 8) or lengthLow
            if (frameLength <= 0) continue
            if (frameLength > MAX_INTERLEAVED_FRAME) {
                // 流错位时长度字段可能是垃圾值：跳过去继续找下一个交错帧，别为它分配内存
                skipFully(stream, frameLength)
                continue
            }
            val frame = ByteArray(frameLength)
            readFully(stream, frame)
            if (channel != videoChannel) continue
            val ts = stripRtp(frame)
            if (ts.isNotEmpty()) return ts
        }
    }

    private fun request(
        method: String,
        url: String,
        headers: Map<String, String>
    ): RtspResponse {
        val out = output ?: throw IOException("RTSP socket 未打开")
        val seq = cseq.getAndIncrement()
        val builder = StringBuilder()
            .append(method).append(' ').append(url).append(" RTSP/1.0\r\n")
            .append("CSeq: ").append(seq).append("\r\n")
        headers.forEach { (name, value) ->
            if (value.isNotBlank()) builder.append(name).append(": ").append(value).append("\r\n")
        }
        builder.append("\r\n")
        synchronized(out) {
            out.write(builder.toString().toByteArray(Charsets.UTF_8))
            out.flush()
        }
        return readResponse(input ?: throw IOException("RTSP socket 未打开"))
    }

    /** 只发送请求，不读取响应；响应由主读取线程当成非交错字节跳过，避免两个线程争抢同一个输入流。 */
    private fun sendOnly(method: String, url: String, headers: Map<String, String>) {
        val out = output ?: return
        val seq = cseq.getAndIncrement()
        val builder = StringBuilder()
            .append(method).append(' ').append(url).append(" RTSP/1.0\r\n")
            .append("CSeq: ").append(seq).append("\r\n")
        headers.forEach { (name, value) ->
            if (value.isNotBlank()) builder.append(name).append(": ").append(value).append("\r\n")
        }
        builder.append("\r\n")
        synchronized(out) {
            out.write(builder.toString().toByteArray(Charsets.UTF_8))
            out.flush()
        }
    }

    private fun startKeepAlive() {
        if (session.isNullOrBlank()) return
        val executor = Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "rtsp-ts-keepalive").apply { isDaemon = true }
        }
        keepAlive = executor
        executor.scheduleAtFixedRate({
            runCatching {
                sendOnly(
                    method = "OPTIONS",
                    url = baseUrl,
                    headers = mapOf(
                        "User-Agent" to RTSP_USER_AGENT,
                        "Session" to session.orEmpty()
                    )
                )
            }
        }, 20, 20, TimeUnit.SECONDS)
    }

    private fun sendTeardown() {
        if (session.isNullOrBlank()) return
        sendOnly(
            method = "TEARDOWN",
            url = baseUrl,
            headers = mapOf(
                "User-Agent" to RTSP_USER_AGENT,
                "Session" to session.orEmpty()
            )
        )
    }

    private fun parseInterleaved(transport: String?) {
        val match = Regex("interleaved=(\\d+)-(\\d+)").find(transport.orEmpty())
        if (match != null) {
            videoChannel = match.groupValues[1].toIntOrNull() ?: 0
        }
    }

    private fun stripRtp(packet: ByteArray): ByteArray {
        if (packet.size < RTP_HEADER_MIN) return ByteArray(0)
        val first = packet[0].toInt() and 0xFF
        val csrcCount = first and 0x0F
        var headerSize = RTP_HEADER_MIN + csrcCount * 4
        if (first and 0x10 != 0) {
            if (packet.size < headerSize + 4) return ByteArray(0)
            val extensionWords =
                ((packet[headerSize + 2].toInt() and 0xFF) shl 8) or
                    (packet[headerSize + 3].toInt() and 0xFF)
            headerSize += 4 + extensionWords * 4
        }
        if (headerSize >= packet.size) return ByteArray(0)
        var end = packet.size
        val padding = first and 0x20
        if (padding != 0) {
            val paddingBytes = packet[packet.size - 1].toInt() and 0xFF
            if (paddingBytes in 1..(end - headerSize)) end -= paddingBytes
        }
        if (headerSize >= end) return ByteArray(0)
        return packet.copyOfRange(headerSize, end)
    }

    class Factory(
        private val proxy: ProxyProfile?,
        private val settings: PlayerSettings
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = RtspTsDataSource(proxy, settings)
    }

    companion object {
        private const val RTP_HEADER_MIN = 12
    }
}

private const val RTSP_USER_AGENT = "IPTVPlayer/1.0"
/** 单个 RTSP 交错帧的合理上限（TS 包通常是 1316/188/1500 字节级） */
private const val MAX_INTERLEAVED_FRAME = 2 * 1024 * 1024

private data class RtspTarget(val host: String, val port: Int)

private data class RtspResponse(
    val status: Int,
    val headers: Map<String, String>,
    val body: ByteArray
)

private fun parseTarget(url: String): RtspTarget {
    val uri = Uri.parse(url)
    val host = uri.host ?: throw IOException("RTSP 地址缺少主机")
    val port = if (uri.port > 0) uri.port else 554
    return RtspTarget(host, port)
}

private fun openSocket(
    target: RtspTarget,
    proxy: ProxyProfile?,
    settings: PlayerSettings
): Socket {
    val socketFactory: SocketFactory = when (proxy?.type) {
        ProxyType.SOCKS5 -> Socks5SocketFactory(
            proxyHost = ProxyStore.normalizeHost(proxy.host),
            proxyPort = proxy.port,
            username = proxy.username,
            password = proxy.password,
            timeoutMs = settings.connectTimeoutMs
        )
        ProxyType.HTTP -> HttpConnectSocketFactory(
            proxyHost = ProxyStore.normalizeHost(proxy.host),
            proxyPort = proxy.port,
            username = proxy.username,
            password = proxy.password,
            timeoutMs = settings.connectTimeoutMs
        )
        else -> SocketFactory.getDefault()
    }
    val socket = socketFactory.createSocket()
    socket.tcpNoDelay = true
    socket.connect(InetSocketAddress(target.host, target.port), settings.connectTimeoutMs)
    socket.soTimeout = settings.readTimeoutMs
    return socket
}

private fun readResponse(input: InputStream): RtspResponse {
    var statusLine = readLine(input)
    while (statusLine.isBlank()) statusLine = readLine(input)
    val status = statusLine.split(' ').getOrNull(1)?.toIntOrNull()
        ?: throw IOException("RTSP 响应格式错误：$statusLine")
    val headers = linkedMapOf<String, String>()
    while (true) {
        val line = readLine(input)
        if (line.isEmpty()) break
        val separator = line.indexOf(':')
        if (separator > 0) {
            headers[line.substring(0, separator).trim().lowercase()] =
                line.substring(separator + 1).trim()
        }
    }
    val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
    val body = if (contentLength > 0) {
        val bytes = ByteArray(contentLength)
        readFully(input, bytes)
        bytes
    } else {
        ByteArray(0)
    }
    return RtspResponse(status, headers, body)
}

private fun readLine(input: InputStream): String {
    val bytes = ByteArrayOutputStream()
    while (true) {
        val b = input.read()
        if (b < 0) break
        if (b == '\n'.code) break
        if (b != '\r'.code) bytes.write(b)
    }
    return bytes.toString(Charsets.UTF_8.name())
}

private fun skipFully(input: InputStream, count: Int) {
    var remaining = count.toLong()
    while (remaining > 0) {
        val skipped = input.skip(remaining)
        if (skipped > 0) {
            remaining -= skipped
        } else {
            if (input.read() < 0) return
            remaining--
        }
    }
}

private fun readFully(input: InputStream, target: ByteArray) {
    var offset = 0
    while (offset < target.size) {
        val read = input.read(target, offset, target.size - offset)
        if (read < 0) throw IOException("RTSP 流提前结束")
        offset += read
    }
}

private fun isMpegTsSdp(sdp: String): Boolean =
    sdp.contains("MP2T", ignoreCase = true) ||
        sdp.contains("MPEG-TS", ignoreCase = true) ||
        Regex("(?im)^m=.*\\s33\\s*$").containsMatchIn(sdp)

private fun resolveControlUrl(baseUrl: String, control: String?): String {
    if (control.isNullOrBlank() || control == "*") return baseUrl.trimEnd('/') + "/trackID=0"
    if (control.startsWith("rtsp://", ignoreCase = true)) return control
    return baseUrl.trimEnd('/') + "/" + control.trimStart('/')
}
