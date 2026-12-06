package com.iptv.player.core.util

/**
 * 区分「网页频道」和「媒体流地址」。
 *
 * 不少地方台的直播页（例如山西广电的 `live_wap_650.html`）本身就是一个 H5 页面：
 * 页面里只有播放器容器，真正的流由页面脚本再去接口取，所以直接当媒体地址交给
 * ExoPlayer 是播不了的。这类地址改走 WebView 播放，把页面里的播放器铺满全屏。
 *
 * 判定只看 http(s) 页面后缀，不做启发式猜测，避免把无扩展名的流地址误判成网页。
 */
object WebChannel {

    /** 明确的网页播放页后缀 */
    private val PAGE_SUFFIXES = listOf(
        ".html", ".htm", ".shtml", ".xhtml",
        ".php", ".asp", ".aspx", ".jsp", ".do", ".action"
    )

    /** 媒体后缀，优先级最高：带这些后缀的一律按媒体流处理 */
    private val MEDIA_SUFFIXES = listOf(
        ".m3u8", ".m3u", ".mpd", ".mp4", ".mkv", ".flv", ".ts",
        ".mov", ".webm", ".avi", ".rmvb", ".mp3", ".aac", ".m4a", ".smil"
    )

    fun isWebPage(url: String): Boolean {
        val raw = url.trim()
        if (!raw.startsWith("http://", ignoreCase = true) &&
            !raw.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        val path = raw.substringBefore('#').substringBefore('?').lowercase()
        if (MEDIA_SUFFIXES.any { path.endsWith(it) }) return false
        return PAGE_SUFFIXES.any { path.endsWith(it) }
    }
}
