package com.iptv.player.data.proxy

import java.net.URLDecoder

/**
 * 兼容 IPTV 代理常见的“代理 + 目标地址”内联写法：
 *
 * `socks5=113.219.237.113:20650&u=rtsp://115.85.232.19/...`
 *
 * 这不是标准频道 URL；识别后拆成临时 SOCKS5 配置和目标播放地址，
 * 不改动用户的节目源，也不会把它误当成 RTSP 主机。
 */
data class InlineProxyLink(
    val targetUrl: String,
    val proxy: ProxyProfile
)

object InlineProxyLinkParser {

    fun parse(raw: String): InlineProxyLink? {
        val text = raw.trim()
        if (!text.startsWith("socks5=", ignoreCase = true)) return null
        val separator = text.indexOf("&u=", ignoreCase = true)
        if (separator <= 7) return null
        val authority = text.substring(7, separator).trim()
        var target = text.substring(separator + 3).trim()
        if (target.isEmpty()) return null
        if (target.contains("%")) {
            target = runCatching { URLDecoder.decode(target, "UTF-8") }.getOrDefault(target)
        }
        if (!target.startsWith("rtsp://", ignoreCase = true)) return null

        val at = authority.lastIndexOf('@')
        val hostPort = if (at >= 0) authority.substring(at + 1) else authority
        val credentials = if (at >= 0) authority.substring(0, at) else null
        val colon = hostPort.lastIndexOf(':')
        if (colon <= 0) return null
        val host = hostPort.substring(0, colon).trim().trim('[', ']')
        val port = hostPort.substring(colon + 1).toIntOrNull() ?: return null
        if (host.isEmpty() || port !in 1..65535) return null

        val username = credentials?.substringBefore(':')?.takeIf { it.isNotBlank() }
        val password = credentials?.substringAfter(':', "")?.takeIf { it.isNotBlank() }
        return InlineProxyLink(
            targetUrl = target,
            proxy = ProxyProfile(
                id = INLINE_ID,
                name = "内联 SOCKS5",
                type = ProxyType.SOCKS5,
                host = host,
                port = port,
                username = username,
                password = password,
                enabled = true
            )
        )
    }

    private const val INLINE_ID = Long.MIN_VALUE
}
