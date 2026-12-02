package com.iptv.player.feature.player

import com.iptv.player.data.proxy.ProxyStore

/**
 * UDP/RTP 组播地址 → udpxy HTTP 网关地址改写。
 *
 * 当频道所属节目源绑定了「启用中的 HTTP 代理」，而该代理实际上是一个 udpxy 网关时，
 * 不能把 udpxy 当作普通 HTTP 正向代理去 CONNECT UDP，必须把组播地址放进路径里，
 * 由网关自己加入组播、转成 HTTP 字节流：
 *
 *   udp://239.1.1.7:8007      → http://gw:port/udp/239.1.1.7:8007
 *   udp://@239.1.1.7:8007     → http://gw:port/udp/239.1.1.7:8007
 *   rtp://239.1.1.7:8007      → http://gw:port/rtp/239.1.1.7:8007
 *
 * 已经是 http/https/rtsp 等其他协议时原样返回，绝不重复拼接 /udp/ 路径。
 */
data class PlaybackRoute(
    val url: String,
    /** true 表示这是 udpxy 网关地址，播放时应该走普通 OkHttp，而不是再套一层正向代理 */
    val viaUdpxy: Boolean,
    val originalUrl: String
)

object UdpxyRewriter {

    fun rewrite(
        originalUrl: String,
        gatewayHost: String?,
        gatewayPort: Int?
    ): PlaybackRoute {
        val original = originalUrl.trim()
        if (gatewayHost.isNullOrBlank() || gatewayPort == null || gatewayPort !in 1..65535) {
            return PlaybackRoute(original, false, original)
        }

        val separator = original.indexOf("://")
        if (separator <= 0) return PlaybackRoute(original, false, original)

        val scheme = original.substring(0, separator).lowercase()
        if (scheme != "udp" && scheme != "rtp") {
            // HTTP/HTTPS/HLS/DASH/RTSP 等保持原样，正向代理逻辑另外处理
            return PlaybackRoute(original, false, original)
        }

        // 去掉 udp://@ 里常见的 @ 前缀，截掉查询串和多余路径
        var address = original.substring(separator + 3).trim().removePrefix("@")
        address = address.substringBefore('?').substringBefore('#').substringBefore('/')
        if (address.isBlank() || !address.contains(':')) {
            return PlaybackRoute(original, false, original)
        }

        val gateway = ProxyStore.normalizeHost(gatewayHost)
        if (gateway.isBlank()) return PlaybackRoute(original, false, original)

        val converted = "http://$gateway:$gatewayPort/$scheme/$address"
        return PlaybackRoute(converted, true, original)
    }
}
