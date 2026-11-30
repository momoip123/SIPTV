package com.iptv.player.data.network

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.zip.GZIPOutputStream

/**
 * 流式下载器的回归测试：验证 gzip 多层展开（传输层 gzip + .gz 文件本身）与流式读取。
 * 用本地最小 HTTP 服务模拟线上 EPG 的几种压缩形态，不依赖外网。
 */
class SourceDownloaderStreamTest {

    private val payload = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<tv>\n")
        repeat(2_000) { i ->
            append("<programme channel=\"c$i\" start=\"20261130120000 +0800\" stop=\"20261130130000 +0800\">")
            append("<title>节目 $i</title></programme>\n")
        }
        append("</tv>")
    }

    private fun gzip(source: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(source) }
        return out.toByteArray()
    }

    private fun gzip(text: String): ByteArray = gzip(text.toByteArray(Charsets.UTF_8))

    /** 极简 HTTP/1.1 服务：一次连接、一个响应，够测试用 */
    private class MiniHttpServer(
        private val status: String,
        private val headers: List<String>,
        private val body: ByteArray
    ) {
        private val socket = ServerSocket(0)
        private val latch = CountDownLatch(1)
        val port: Int get() = socket.localPort

        fun start(): MiniHttpServer {
            Thread {
                try {
                    socket.accept().use { serve(it) }
                } catch (_: Exception) {
                } finally {
                    latch.countDown()
                    runCatching { socket.close() }
                }
            }.also { it.isDaemon = true }.start()
            return this
        }

        private fun serve(client: Socket) {
            val input = client.getInputStream()
            readRequestHead(input)
            val out: OutputStream = client.getOutputStream()
            val head = buildString {
                append("HTTP/1.1 ").append(status).append("\r\n")
                headers.forEach { append(it).append("\r\n") }
                append("Content-Length: ").append(body.size).append("\r\n")
                append("Connection: close\r\n\r\n")
            }
            out.write(head.toByteArray())
            out.flush()
            out.write(body)
            out.flush()
        }

        private fun readRequestHead(input: InputStream) {
            var lastFour = 0
            while (true) {
                val b = input.read()
                if (b < 0) return
                lastFour = ((lastFour shl 8) or b) and 0xFFFFFFFF.toInt()
                if (lastFour == 0x0D0A0D0A) return // \r\n\r\n
            }
        }

        fun await() = latch.await()
    }

    private fun readAll(url: String): String = runBlocking {
        SourceDownloader().openStream(url, 5_000, 10_000).use { input ->
            ByteArrayOutputStream().apply { input.copyTo(this) }.toString(Charsets.UTF_8.name())
        }
    }

    @Test
    fun plainXml() {
        val server = MiniHttpServer("200 OK", emptyList(), payload.toByteArray()).start()
        assertEquals(payload, readAll("http://127.0.0.1:${server.port}/plain.xml"))
        server.await()
    }

    @Test
    fun transportGzipOnly() {
        val server = MiniHttpServer(
            "200 OK",
            listOf("Content-Encoding: gzip"),
            gzip(payload)
        ).start()
        assertEquals(payload, readAll("http://127.0.0.1:${server.port}/transfer.xml"))
        server.await()
    }

    @Test
    fun gzFileOnly() {
        val server = MiniHttpServer("200 OK", emptyList(), gzip(payload)).start()
        assertEquals(payload, readAll("http://127.0.0.1:${server.port}/e.xml.gz"))
        server.await()
    }

    @Test
    fun doubleGzip() {
        // 线上真实形态：传输层 gzip 再包一层 .gz 文件
        val server = MiniHttpServer(
            "200 OK",
            listOf("Content-Encoding: gzip"),
            gzip(gzip(payload))
        ).start()
        val text = readAll("http://127.0.0.1:${server.port}/double.xml.gz")
        assertTrue(text.startsWith("<?xml"))
        assertEquals(payload, text)
        server.await()
    }

    @Test
    fun httpErrorSurfacesCode() {
        val server = MiniHttpServer("504 Gateway Timeout", emptyList(), ByteArray(0)).start()
        val error = runCatching { readAll("http://127.0.0.1:${server.port}/bad") }.exceptionOrNull()
        assertTrue(error is SourceDownloader.DownloadException)
        assertTrue(error!!.message!!.contains("504"))
        server.await()
    }
}
