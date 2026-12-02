package com.iptv.player.data.proxy

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.util.Base64
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ProxyClientFactoryTest {

    private val base = OkHttpClient()

    @Test
    fun `HTTP 代理使用 OkHttp 原生代理且凭据按实例隔离`() {
        val first = ProxyClientFactory.build(
            base,
            ProxyProfile(name = "a", type = ProxyType.HTTP, host = "127.0.0.1", port = 8080, username = "u1"),
            3000,
            3000
        )
        val second = ProxyClientFactory.build(
            base,
            ProxyProfile(name = "b", type = ProxyType.HTTP, host = "127.0.0.1", port = 8081, username = "u2"),
            3000,
            3000
        )
        assertEquals(Proxy.Type.HTTP, first.proxy?.type())
        assertEquals(8080, (first.proxy?.address() as InetSocketAddress).port)
        assertEquals(8081, (second.proxy?.address() as InetSocketAddress).port)
        assertNotNull(first.proxyAuthenticator)
        assertNotNull(second.proxyAuthenticator)
    }

    @Test
    fun `SOCKS5 使用自定义 SocketFactory 与远程 DNS 占位地址`() {
        val client = ProxyClientFactory.build(
            base,
            ProxyProfile(name = "s", type = ProxyType.SOCKS5, host = "127.0.0.1", port = 1080),
            3000,
            3000
        )
        assertEquals(Proxy.NO_PROXY, client.proxy)
        assertTrue(client.socketFactory is Socks5SocketFactory)
        val resolved = client.dns.lookup("example.com").first()
        assertEquals("example.com", resolved.hostName)
        assertEquals("0.0.0.0", resolved.hostAddress)
    }

    @Test
    fun `SOCKS5 无认证端到端经 OkHttp 播放请求`() {
        withSocksServer(requireAuth = false, expectedUser = null, expectedPassword = null) { port ->
            val client = ProxyClientFactory.build(
                base,
                ProxyProfile(name = "s", type = ProxyType.SOCKS5, host = "127.0.0.1", port = port),
                5000,
                5000
            )
            client.newCall(Request.Builder().url("http://example.com/").build()).execute().use { response ->
                assertEquals(200, response.code)
                assertEquals("OK", response.body?.string())
            }
        }
    }

    @Test
    fun `SOCKS5 用户名密码认证端到端`() {
        withSocksServer(requireAuth = true, expectedUser = "user", expectedPassword = "pass") { port ->
            val client = ProxyClientFactory.build(
                base,
                ProxyProfile(
                    name = "s",
                    type = ProxyType.SOCKS5,
                    host = "127.0.0.1",
                    port = port,
                    username = "user",
                    password = "pass"
                ),
                5000,
                5000
            )
            client.newCall(Request.Builder().url("http://example.com/").build()).execute().use { response ->
                assertEquals(200, response.code)
            }
        }
    }

    @Test
    fun `SOCKS5 认证失败会抛出认证原因而不是回退直连`() {
        withSocksServer(requireAuth = true, expectedUser = "user", expectedPassword = "pass") { port ->
            val client = ProxyClientFactory.build(
                base,
                ProxyProfile(
                    name = "s",
                    type = ProxyType.SOCKS5,
                    host = "127.0.0.1",
                    port = port,
                    username = "user",
                    password = "wrong"
                ),
                5000,
                5000
            )
            try {
                client.newCall(Request.Builder().url("http://example.com/").build()).execute()
                fail("认证失败不应成功")
            } catch (e: IOException) {
                val cause = generateSequence(e as Throwable?) { it.cause }
                    .filterIsInstance<ProxyConnectException>()
                    .firstOrNull()
                assertNotNull("缺少 ProxyConnectException，实际：$e", cause)
                assertEquals(ProxyFailureReason.AUTH_FAILED, cause?.reason)
            }
        }
    }

    @Test
    fun `HTTP 代理 407 后用 Basic 认证重试`() {
        val server = ServerSocket(0)
        val failure = AtomicReference<Throwable>()
        val proxyThread = thread {
            try {
                repeat(2) { index ->
                    server.accept().use { socket ->
                        val headers = readHeaders(socket.getInputStream())
                        val authorized = headers.any { it.startsWith("Proxy-Authorization: Basic ") }
                        if (index == 0 && !authorized) {
                            socket.getOutputStream().write(
                                ("HTTP/1.1 407 Proxy Authentication Required\r\n" +
                                    "Proxy-Authenticate: Basic realm=\"test\"\r\n" +
                                    "Content-Length: 0\r\nConnection: close\r\n\r\n").toByteArray()
                            )
                        } else {
                            assertTrue(authorized)
                            val expected = "Basic " + Base64.getEncoder().encodeToString("u:p".toByteArray())
                            assertTrue(headers.any { it == "Proxy-Authorization: $expected" })
                            socket.getOutputStream().write(
                                "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nOK".toByteArray()
                            )
                        }
                        socket.getOutputStream().flush()
                    }
                }
            } catch (t: Throwable) {
                failure.set(t)
            }
        }
        try {
            val client = ProxyClientFactory.build(
                base,
                ProxyProfile(
                    name = "h",
                    type = ProxyType.HTTP,
                    host = "127.0.0.1",
                    port = server.localPort,
                    username = "u",
                    password = "p"
                ),
                5000,
                5000
            )
            client.newCall(Request.Builder().url("http://example.com/").build()).execute().use { response ->
                assertEquals(200, response.code)
            }
        } finally {
            proxyThread.join(5000)
            server.close()
        }
        failure.get()?.let { throw AssertionError(it) }
    }

    @Test
    fun `HTTP CONNECT 隧道支持 RTSP 目标`() {
        val server = ServerSocket(0)
        val failure = AtomicReference<Throwable>()
        val received = AtomicReference<String>()
        val proxyThread = thread {
            try {
                server.accept().use { socket ->
                    val headers = readHeaders(socket.getInputStream())
                    received.set(headers.joinToString("\n"))
                    socket.getOutputStream().write(
                        "HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray()
                    )
                    socket.getOutputStream().flush()
                    socket.getInputStream().read(ByteArray(4))
                    socket.getOutputStream().write("pong".toByteArray())
                    socket.getOutputStream().flush()
                }
            } catch (t: Throwable) {
                failure.set(t)
            }
        }
        try {
            val factory = HttpConnectSocketFactory(
                proxyHost = "127.0.0.1",
                proxyPort = server.localPort,
                username = "u",
                password = "p",
                timeoutMs = 3000
            )
            val socket = factory.createSocket("example.com", 554)
            socket.soTimeout = 3000
            socket.getOutputStream().write("ping".toByteArray())
            socket.getOutputStream().flush()
            val pong = ByteArray(4)
            socket.getInputStream().read(pong)
            assertEquals("pong", String(pong))
            socket.close()
        } finally {
            proxyThread.join(5000)
            server.close()
        }
        failure.get()?.let { throw AssertionError(it) }
        val head = received.get().orEmpty()
        assertTrue(head.startsWith("CONNECT example.com:554 HTTP/1.1"))
        assertTrue(head.contains("Proxy-Authorization: Basic "))
    }

    /** 极简 SOCKS5 服务端：握手/认证/CONNECT 后直接返回一个 HTTP 200，用来验证整条 OkHttp 链路 */
    private fun withSocksServer(
        requireAuth: Boolean,
        expectedUser: String?,
        expectedPassword: String?,
        block: (port: Int) -> Unit
    ) {
        val server = ServerSocket(0)
        val failure = AtomicReference<Throwable>()
        val target = AtomicReference<String>()
        val thread = thread {
            try {
                server.accept().use { socket ->
                    val input = socket.getInputStream()
                    val output = socket.getOutputStream()
                    val greeting = readN(input, 2)
                    assertEquals(5, greeting[0].toInt())
                    val methods = readN(input, greeting[1].toInt() and 0xFF).map { it.toInt() and 0xFF }
                    if (requireAuth) {
                        assertTrue("客户端没有提供用户名密码认证方式", methods.contains(2))
                        output.write(byteArrayOf(5, 2))
                        output.flush()
                        val authHead = readN(input, 2)
                        val user = String(readN(input, authHead[1].toInt() and 0xFF))
                        val passLength = readN(input, 1)[0].toInt() and 0xFF
                        val pass = String(readN(input, passLength))
                        val ok = user == expectedUser && pass == expectedPassword
                        output.write(byteArrayOf(1, if (ok) 0 else 1))
                        output.flush()
                        if (!ok) return@use
                    } else {
                        output.write(byteArrayOf(5, 0))
                        output.flush()
                    }
                    val request = readN(input, 4)
                    val address = when (request[3].toInt() and 0xFF) {
                        1 -> readN(input, 4).joinToString(".") { (it.toInt() and 0xFF).toString() }
                        3 -> {
                            val length = readN(input, 1)[0].toInt() and 0xFF
                            String(readN(input, length))
                        }
                        else -> error("unsupported atyp")
                    }
                    val port = readN(input, 2).let { ((it[0].toInt() and 0xFF) shl 8) or (it[1].toInt() and 0xFF) }
                    target.set("$address:$port")
                    output.write(byteArrayOf(5, 0, 0, 1, 0, 0, 0, 0, 0, 0))
                    output.flush()

                    val httpHeaders = readHeaders(input)
                    assertTrue(httpHeaders.first().startsWith("GET / HTTP/1.1"))
                    output.write(
                        "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nOK".toByteArray()
                    )
                    output.flush()
                }
            } catch (t: Throwable) {
                failure.set(t)
            }
        }
        try {
            block(server.localPort)
        } finally {
            thread.join(5000)
            server.close()
        }
        failure.get()?.let { throw AssertionError(it) }
        target.get()?.let { assertEquals("example.com:80", it) }
    }

    private fun readN(input: InputStream, count: Int): ByteArray {
        val data = ByteArray(count)
        var read = 0
        while (read < count) {
            val n = input.read(data, read, count - read)
            if (n < 0) throw EOFException()
            read += n
        }
        return data
    }

    private fun readHeaders(input: InputStream): List<String> {
        val lines = mutableListOf<String>()
        while (true) {
            val line = readLine(input)
            if (line.isEmpty()) return lines
            lines += line
        }
    }

    private fun readLine(input: InputStream): String {
        val builder = StringBuilder()
        while (true) {
            val value = input.read()
            if (value < 0) throw EOFException()
            if (value == '\n'.code) return builder.toString()
            if (value != '\r'.code) builder.append(value.toChar())
        }
    }
}
