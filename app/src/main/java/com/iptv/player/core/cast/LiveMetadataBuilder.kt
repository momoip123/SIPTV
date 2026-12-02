package com.iptv.player.core.cast

import java.net.URI

/**
 * 构造 DLNA 投屏用的 DIDL-Lite 元数据。
 *
 * 直播流必须显式声明 MIME（protocolInfo），否则很多电视会把它当成普通文件而拒绝播放。
 */
object LiveMetadataBuilder {

    const val MIME_HLS = "application/vnd.apple.mpegurl"
    const val MIME_FLV = "video/x-flv"
    const val MIME_TS = "video/mp2t"
    const val MIME_MP4 = "video/mp4"

    /** 常见直播格式里，电视端大概率不支持的种类（仅用于投屏前提示） */
    private val riskyMimes = setOf(MIME_FLV, MIME_TS)

    /**
     * 选择 MIME：优先用播放器探测到的 MIME，其次按 URL 后缀判断。
     */
    fun detectMime(url: String, playerMime: String? = null): String {
        val normalizedUrl = url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            normalizedUrl.endsWith(".m3u8") -> MIME_HLS
            normalizedUrl.endsWith(".flv") -> MIME_FLV
            normalizedUrl.endsWith(".ts") -> MIME_TS
            normalizedUrl.endsWith(".mp4") || normalizedUrl.endsWith(".m4v") -> MIME_MP4
            !playerMime.isNullOrBlank() -> when (playerMime.lowercase()) {
                "application/x-mpegurl", "application/vnd.apple.mpegurl", "application/mpegurl" -> MIME_HLS
                "video/x-flv", "flv" -> MIME_FLV
                "video/mp2t", "video/mpegts", "application/octet-stream" -> MIME_TS
                "video/mp4" -> MIME_MP4
                else -> playerMime
            }
            else -> MIME_HLS
        }
    }

    /** FLV / TS 这类格式电视支持度差，投屏前给用户一个提示 */
    fun isRiskyFormat(mime: String): Boolean = mime in riskyMimes

    /** 地址必须是电视能直接访问的绝对 http(s) 地址 */
    fun isDirectlyReachable(url: String): Boolean {
        // 用 java.net.URI 而不是 android.net.Uri，纯 JVM 逻辑可单测，也能识别相对路径
        val parsed = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = parsed.host?.lowercase() ?: return false
        return host != "localhost" && host != "127.0.0.1" && host != "::1"
    }

    /** 源配置了自定义 UA（或将来带 Referer/Cookie）时，电视端无法复用这些请求头 */
    fun requiresRequestHeaders(userAgent: String?): Boolean = !userAgent.isNullOrBlank()

    /**
     * 生成 DIDL-Lite 元数据。
     * upnp:class 固定为 object.item.videoItem，res@protocolInfo 声明 MIME。
     * 直播不做 seek，不加 DLNA.ORG_OP（避免电视显示进度条/尝试拖动）。
     */
    fun build(title: String, url: String, mime: String): String {
        val safeTitle = escapeXml(title.ifBlank { "Live Stream" })
        val safeUrl = escapeXml(url)
        return buildString {
            append("""<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" """)
            append("""xmlns:dc="http://purl.org/dc/elements/1.1/" """)
            append("""xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">""")
            append("<item id=\"0\" parentID=\"0\" restricted=\"1\">")
            append("<dc:title>$safeTitle</dc:title>")
            append("<upnp:class>object.item.videoItem</upnp:class>")
            append("""<res protocolInfo="http-get:*:$mime:*">$safeUrl</res>""")
            append("</item>")
            append("</DIDL-Lite>")
        }
    }

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
