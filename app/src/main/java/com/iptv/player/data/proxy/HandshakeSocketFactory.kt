package com.iptv.player.data.proxy

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Base64
import javax.net.SocketFactory

/** 每个连接第一次连代理时可能遇到多个地址（IPv4/IPv6），统一处理超时与错误分类 */
internal object ProxyDialer {

    fun connect(host: String, port: Int, timeoutMs: Int): Socket {
        val deadline = System.currentTimeMillis() + timeoutMs.coerceAtLeast(1)
        val addresses = try {
            InetAddress.getAllByName(host)
        } catch (e: UnknownHostException) {
            throw ProxyConnectException(ProxyFailureReason.DNS_FAILED, "无法解析代理服务器域名 $host", e)
        }
        var last: Exception? = null
        for (address in addresses) {
            val remaining = (deadline - System.currentTimeMillis()).toInt()
            if (remaining <= 0) break
            val socket = Socket()
            try {
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(address, port), remaining)
                socket.soTimeout = timeoutMs.coerceAtLeast(1)
                return socket
            } catch (e: Exception) {
                last = e
                runCatching { socket.close() }
            }
        }
        throw mapFailure(last)
    }

    fun mapFailure(error: Throwable?): ProxyConnectException {
        if (error is ProxyConnectException) return error
        val message = error?.message.orEmpty()
        return when {
            error is SocketTimeoutException -> ProxyConnectException(
                ProxyFailureReason.TIMEOUT,
                "连接代理超时",
                error
            )
            message.contains("refused", true) || message.contains("拒绝", true) -> ProxyConnectException(
                ProxyFailureReason.CONNECTION_REFUSED,
                "代理服务器拒绝连接",
                error
            )
            error is UnknownHostException -> ProxyConnectException(
                ProxyFailureReason.DNS_FAILED,
                "无法解析代理服务器域名",
                error
            )
            message.contains("unreachable", true) || message.contains("不可达", true) -> ProxyConnectException(
                ProxyFailureReason.NETWORK_UNREACHABLE,
                "代理服务器网络不可达",
                error
            )
            else -> ProxyConnectException(
                ProxyFailureReason.UNKNOWN,
                "连接代理失败：${error?.javaClass?.simpleName ?: "unknown"} ${message.take(120)}",
                error
            )
        }
    }

    fun readFully(input: InputStream, size: Int): ByteArray {
        val buffer = ByteArray(size)
        var read = 0
        while (read < size) {
            val count = input.read(buffer, read, size - read)
            if (count < 0) throw IOException("代理连接被提前关闭")
            read += count
        }
        return buffer
    }
}

/**
 * 用自定义 Socket 包住「先连代理、再做握手」的过程。
 *
 * OkHttp 对 SOCKS 代理会直接用 `Socket(proxy)`，无法按 client 注入认证；
 * 因此 SOCKS5 场景使用 `Proxy.NO_PROXY` + 本 SocketFactory，由它完成 SOCKS5 握手。
 * 所有状态都挂在实例上，不使用进程级 java.net.Authenticator，不会在多条代理之间串用凭据。
 */
abstract class HandshakeSocketFactory(
    protected val defaultTimeoutMs: Int
) : SocketFactory() {

    abstract fun openTunnel(target: InetSocketAddress, timeoutMs: Int): Socket

    override fun createSocket(): Socket = TunnelSocket(this, defaultTimeoutMs)

    override fun createSocket(host: String, port: Int): Socket {
        val socket = createSocket()
        socket.connect(InetSocketAddress(host, port), defaultTimeoutMs)
        return socket
    }

    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
        createSocket(host, port)

    override fun createSocket(address: InetAddress, port: Int): Socket =
        createSocket(address.hostAddress ?: address.hostName, port)

    override fun createSocket(
        address: InetAddress,
        port: Int,
        localAddress: InetAddress,
        localPort: Int
    ): Socket = createSocket(address, port)
}

internal class TunnelSocket(
    private val factory: HandshakeSocketFactory,
    private val timeoutMs: Int
) : Socket() {

    private var delegate: Socket? = null
    private var connectedFlag = false
    private var inputShutdown = false
    private var outputShutdown = false
    /** OkHttp 会在 connect 之前先 setSoTimeout，这里先暂存，握手完成后补到真实 socket */
    private var pendingSoTimeout: Int? = null
    private var pendingTcpNoDelay: Boolean? = null
    private var pendingKeepAlive: Boolean? = null

    override fun connect(endpoint: SocketAddress, timeout: Int) {
        if (endpoint !is InetSocketAddress) throw SocketException("仅支持 InetSocketAddress")
        synchronized(this) {
            if (connectedFlag) throw SocketException("Socket 已连接")
            val socket = factory.openTunnel(endpoint, if (timeout > 0) timeout else timeoutMs)
            pendingSoTimeout?.let { socket.soTimeout = it }
            pendingTcpNoDelay?.let { socket.tcpNoDelay = it }
            pendingKeepAlive?.let { socket.keepAlive = it }
            delegate = socket
            connectedFlag = true
        }
    }

    private fun requireSocket(): Socket =
        delegate ?: throw SocketException("Socket 尚未连接")

    override fun getInputStream(): InputStream = requireSocket().getInputStream()
    override fun getOutputStream(): OutputStream = requireSocket().getOutputStream()
    override fun setSoTimeout(timeout: Int) {
        pendingSoTimeout = timeout
        delegate?.soTimeout = timeout
    }
    override fun getSoTimeout(): Int = delegate?.soTimeout ?: pendingSoTimeout ?: 0
    override fun close() {
        synchronized(this) {
            runCatching { delegate?.close() }
            connectedFlag = false
        }
    }

    override fun isConnected(): Boolean = connectedFlag && delegate?.isConnected == true
    override fun isClosed(): Boolean = delegate?.isClosed ?: false
    override fun isInputShutdown(): Boolean = inputShutdown || delegate?.isInputShutdown == true
    override fun isOutputShutdown(): Boolean = outputShutdown || delegate?.isOutputShutdown == true
    override fun shutdownInput() {
        inputShutdown = true
        delegate?.shutdownInput()
    }

    override fun shutdownOutput() {
        outputShutdown = true
        delegate?.shutdownOutput()
    }

    override fun getInetAddress(): InetAddress? = delegate?.inetAddress
    override fun getPort(): Int = delegate?.port ?: 0
    override fun getLocalAddress(): InetAddress = delegate?.localAddress ?: InetAddress.getLoopbackAddress()
    override fun getLocalPort(): Int = delegate?.localPort ?: 0
    override fun getRemoteSocketAddress(): SocketAddress? = delegate?.remoteSocketAddress
    override fun getLocalSocketAddress(): SocketAddress? = delegate?.localSocketAddress
    override fun setTcpNoDelay(on: Boolean) {
        pendingTcpNoDelay = on
        delegate?.tcpNoDelay = on
    }
    override fun getTcpNoDelay(): Boolean = delegate?.tcpNoDelay ?: pendingTcpNoDelay ?: false
    override fun setKeepAlive(on: Boolean) {
        pendingKeepAlive = on
        delegate?.keepAlive = on
    }
    override fun getKeepAlive(): Boolean = delegate?.keepAlive ?: pendingKeepAlive ?: false
    override fun setReceiveBufferSize(size: Int) { delegate?.receiveBufferSize = size }
    override fun getReceiveBufferSize(): Int = delegate?.receiveBufferSize ?: 0
    override fun setSendBufferSize(size: Int) { delegate?.sendBufferSize = size }
    override fun getSendBufferSize(): Int = delegate?.sendBufferSize ?: 0
    override fun setSoLinger(on: Boolean, linger: Int) { delegate?.setSoLinger(on, linger) }
    override fun getSoLinger(): Int = delegate?.soLinger ?: -1
}

/** SOCKS5 代理：支持无认证、用户名密码认证、域名远程解析，IPv4/IPv6/域名代理由 ProxyDialer 处理 */
class Socks5SocketFactory(
    private val proxyHost: String,
    private val proxyPort: Int,
    private val username: String?,
    private val password: String?,
    timeoutMs: Int = 8000
) : HandshakeSocketFactory(timeoutMs) {

    private val hasCredentials = !username.isNullOrBlank()

    override fun openTunnel(target: InetSocketAddress, timeoutMs: Int): Socket {
        val proxy = ProxyDialer.connect(proxyHost, proxyPort, timeoutMs)
        try {
            negotiate(proxy, target)
            return proxy
        } catch (e: Exception) {
            runCatching { proxy.close() }
            throw if (e is ProxyConnectException) e else ProxyDialer.mapFailure(e)
        }
    }

    private fun negotiate(socket: Socket, target: InetSocketAddress) {
        val input = socket.getInputStream()
        val output = socket.getOutputStream()

        output.write(Socks5Protocol.greeting(hasCredentials))
        output.flush()
        val greetingReply = ProxyDialer.readFully(input, 2)
        if (greetingReply[0].toInt() and 0xFF != Socks5Protocol.VERSION) {
            throw ProxyConnectException(ProxyFailureReason.PROXY_PROTOCOL_ERROR, "SOCKS5 代理版本不匹配")
        }
        when (greetingReply[1].toInt() and 0xFF) {
            Socks5Protocol.METHOD_NO_AUTH -> Unit
            Socks5Protocol.METHOD_USER_PASS -> {
                if (!hasCredentials) {
                    throw ProxyConnectException(
                        ProxyFailureReason.AUTH_FAILED,
                        "该 SOCKS5 代理要求用户名密码，但配置为空"
                    )
                }
                output.write(Socks5Protocol.authRequest(username.orEmpty(), password.orEmpty()))
                output.flush()
                val authReply = ProxyDialer.readFully(input, 2)
                if ((authReply[1].toInt() and 0xFF) != 0) {
                    throw ProxyConnectException(
                        ProxyFailureReason.AUTH_FAILED,
                        "SOCKS5 用户名或密码认证失败"
                    )
                }
            }
            Socks5Protocol.METHOD_NONE -> throw ProxyConnectException(
                ProxyFailureReason.AUTH_FAILED,
                "SOCKS5 代理不接受配置的认证方式"
            )
            else -> throw ProxyConnectException(
                ProxyFailureReason.PROXY_PROTOCOL_ERROR,
                "SOCKS5 代理返回未知认证方式"
            )
        }

        val host = target.hostString
        val port = target.port
        output.write(Socks5Protocol.connectRequest(host, port))
        output.flush()

        val replyHead = ProxyDialer.readFully(input, 4)
        if ((replyHead[1].toInt() and 0xFF) != 0) {
            val (reason, message) = Socks5Protocol.failureForReply(replyHead[1].toInt() and 0xFF)
            throw ProxyConnectException(reason, "$message（目标 $host:$port）")
        }
        when (replyHead[3].toInt() and 0xFF) {
            Socks5Protocol.ATYP_IPV4 -> ProxyDialer.readFully(input, 4)
            Socks5Protocol.ATYP_IPV6 -> ProxyDialer.readFully(input, 16)
            Socks5Protocol.ATYP_DOMAIN -> {
                val length = ProxyDialer.readFully(input, 1)[0].toInt() and 0xFF
                ProxyDialer.readFully(input, length)
            }
            else -> throw ProxyConnectException(
                ProxyFailureReason.PROXY_PROTOCOL_ERROR,
                "SOCKS5 应答地址类型未知"
            )
        }
        ProxyDialer.readFully(input, 2) // 绑定端口
    }
}

/** HTTP 代理的 CONNECT 隧道，用于 RTSP 这类非 HTTP 的 TCP 协议；HTTP(S) 播放仍走 OkHttp 原生代理 */
class HttpConnectSocketFactory(
    private val proxyHost: String,
    private val proxyPort: Int,
    private val username: String?,
    private val password: String?,
    timeoutMs: Int = 8000
) : HandshakeSocketFactory(timeoutMs) {

    override fun openTunnel(target: InetSocketAddress, timeoutMs: Int): Socket {
        val proxy = ProxyDialer.connect(proxyHost, proxyPort, timeoutMs)
        try {
            val host = target.hostString.trim('[', ']')
            val authority = if (host.contains(':')) "[$host]:${target.port}" else "$host:${target.port}"
            val request = buildString {
                append("CONNECT $authority HTTP/1.1\r\n")
                append("Host: $authority\r\n")
                if (!username.isNullOrBlank()) {
                    val token = Base64.getEncoder().encodeToString(
                        "${username.orEmpty()}:${password.orEmpty()}".toByteArray(Charsets.UTF_8)
                    )
                    append("Proxy-Authorization: Basic $token\r\n")
                }
                append("Proxy-Connection: Keep-Alive\r\n")
                append("\r\n")
            }
            proxy.getOutputStream().apply {
                write(request.toByteArray(Charsets.UTF_8))
                flush()
            }
            val statusLine = readLine(proxy.getInputStream())
            val parts = statusLine.split(' ')
            val code = parts.getOrNull(1)?.toIntOrNull()
                ?: throw ProxyConnectException(ProxyFailureReason.PROXY_PROTOCOL_ERROR, "HTTP 代理应答格式异常")
            // 读完响应头，连接随后作为裸隧道使用
            while (true) {
                val line = readLine(proxy.getInputStream())
                if (line.isEmpty()) break
            }
            when {
                code in 200..299 -> Unit
                code == 407 -> throw ProxyConnectException(
                    ProxyFailureReason.AUTH_FAILED,
                    "HTTP 代理认证失败（407）"
                )
                else -> throw ProxyConnectException(
                    ProxyFailureReason.PROXY_PROTOCOL_ERROR,
                    "HTTP 代理拒绝 CONNECT，状态码 $code"
                )
            }
            return proxy
        } catch (e: Exception) {
            runCatching { proxy.close() }
            throw if (e is ProxyConnectException) e else ProxyDialer.mapFailure(e)
        }
    }

    private fun readLine(input: InputStream): String {
        val buffer = StringBuilder()
        while (true) {
            val value = input.read()
            if (value < 0) throw IOException("HTTP 代理连接被提前关闭")
            if (value == '\n'.code) break
            if (value != '\r'.code) buffer.append(value.toChar())
            if (buffer.length > 8192) throw IOException("HTTP 代理响应头过长")
        }
        return buffer.toString()
    }
}
