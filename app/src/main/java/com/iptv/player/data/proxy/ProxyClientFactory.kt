package com.iptv.player.data.proxy

import android.util.Log
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.Credentials
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * 按代理实例构建 OkHttpClient。与 ProxyStore 分开是为了能在 JVM 单测里直接验证
 * HTTP / SOCKS5 两种接线，不依赖 DataStore 和 Android Context。
 */
object ProxyClientFactory {

    private const val LOG_TAG = "SIPTV-Proxy"

    /**
     * 按代理实例构建独立的 OkHttpClient。
     *
     * - HTTP：使用 OkHttp 原生 HTTP 代理，用户名密码走 Proxy-Authenticator（Basic），每条代理独立；
     * - SOCKS5：OkHttp 原生 SOCKS 会绕过自定义 SocketFactory 且只能用全局 Authenticator，
     *   因此这里改用 NO_PROXY + 自建 Socks5SocketFactory，握手与认证按实例隔离，
     *   配合 Socks5Dns 把域名原样交给代理解析（远程 DNS），不做本地解析。
     */
    fun build(
        
        base: OkHttpClient,
        profile: ProxyProfile,
        connectMs: Int,
        readMs: Int,
        logTag: String = LOG_TAG
    ): OkHttpClient {
        val builder = base.newBuilder()
            .connectTimeout(connectMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(readMs.toLong(), TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .eventListener(object : EventListener() {
                override fun responseHeadersEnd(call: Call, response: Response) {
                    Log.d(
                        logTag,
                        "proxy response ${response.code} via ${profile.type} " +
                            "${profile.host}:${profile.port} url=${redactUrl(call.request().url.toString())}"
                    )
                }

                override fun callFailed(call: Call, e: IOException) {
                    val reason = (e as? ProxyConnectException)?.reason ?: ProxyFailureReason.UNKNOWN
                    Log.e(
                        logTag,
                        "proxy call failed via ${profile.type} ${profile.host}:${profile.port} " +
                            "url=${redactUrl(call.request().url.toString())} reason=$reason " +
                            "detail=${e.message?.take(160)}",
                        e
                    )
                }
            })
        when (profile.type) {
            ProxyType.HTTP -> {
                builder.proxy(
                    Proxy(Proxy.Type.HTTP, InetSocketAddress(ProxyStore.normalizeHost(profile.host), profile.port))
                )
                if (!profile.username.isNullOrBlank()) {
                    builder.proxyAuthenticator { _, response ->
                        val credential = Credentials.basic(
                            profile.username,
                            profile.password.orEmpty()
                        )
                        response.request.newBuilder()
                            .header("Proxy-Authorization", credential)
                            .build()
                    }
                }
            }
            ProxyType.SOCKS5 -> {
                builder
                    .proxy(Proxy.NO_PROXY)
                    .dns(Socks5Dns)
                    .socketFactory(
                        Socks5SocketFactory(
                            proxyHost = ProxyStore.normalizeHost(profile.host),
                            proxyPort = profile.port,
                            username = profile.username,
                            password = profile.password,
                            timeoutMs = connectMs
                        )
                    )
            }
        }
        return builder.build()
    }

    internal fun redactUrl(url: String): String {
        var value = url.substringBefore('?')
        val schemeEnd = value.indexOf("://")
        if (schemeEnd > 0) {
            val rest = value.substring(schemeEnd + 3)
            val at = rest.indexOf('@')
            if (at >= 0) value = value.substring(0, schemeEnd + 3) + rest.substring(at + 1)
        }
        return value.take(200)
    }
}

/** SOCKS5 远程 DNS：保留域名、地址用占位 0.0.0.0，握手时按 ATYP=DOMAIN 交给代理 */
internal object Socks5Dns : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val clean = hostname.trim('[', ']')
        if (Socks5Protocol.isIpv4Literal(clean) || clean.contains(':')) {
            return listOf(InetAddress.getByName(clean))
        }
        return listOf(
            runCatching { InetAddress.getByAddress(hostname, ByteArray(4)) }
                .getOrElse { InetAddress.getByName(hostname) }
        )
    }
}
