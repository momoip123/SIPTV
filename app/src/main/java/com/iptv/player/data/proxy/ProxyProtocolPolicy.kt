package com.iptv.player.data.proxy

/**
 * 代理与协议分流规则（纯函数）。
 * 关键原则：
 * - HTTP 正向代理只能承载 TCP/HTTP；UDP/RTP 要么直连，要么改写成 udpxy HTTP；
 * - SOCKS5 只在 TCP 上可靠，不承诺 UDP 组播；
 * - RTSP 绑定代理时必须强制 RTP-over-RTSP（TCP），否则媒体面会绕过代理。
 */
object ProxyProtocolPolicy {

    fun schemeOf(url: String): String = url.substringBefore("://").lowercase()

    fun isUdpFamily(scheme: String): Boolean = scheme == "udp" || scheme == "rtp"

    fun rtspForceTcp(settingEnabled: Boolean, proxy: ProxyProfile?): Boolean =
        settingEnabled || proxy != null

    /** HTTP(S)/HLS/DASH 的主请求与子请求都可以经正向代理 */
    fun usesForwardProxy(schemeOrUrl: String, proxy: ProxyProfile?): Boolean {
        val scheme = schemeOf(schemeOrUrl)
        return proxy != null && (scheme == "http" || scheme == "https")
    }

    /** SOCKS5 且走 TCP 时域名原样交给代理解析；UDP 直连没有远程 DNS 概念 */
    fun usesRemoteDns(scheme: String, proxy: ProxyProfile?): Boolean =
        proxy?.type == ProxyType.SOCKS5 && !isUdpFamily(scheme)

    /** SOCKS5 不覆盖 UDP 组播：保持原有直连，避免让用户误以为已代理 */
    fun udpStaysDirect(scheme: String, proxy: ProxyProfile?): Boolean =
        isUdpFamily(scheme) && (proxy == null || proxy.type == ProxyType.SOCKS5)

    /** 只有 HTTP 代理同时可能是 udpxy 网关；改写本身由 UdpxyRewriter 负责 */
    fun canRewriteUdpToGateway(scheme: String, proxy: ProxyProfile?): Boolean =
        isUdpFamily(scheme) && proxy?.type == ProxyType.HTTP
}
