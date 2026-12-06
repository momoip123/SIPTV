package com.iptv.player.core.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebChannelTest {

    @Test
    fun h5LivePageWithQueryIsWebPage() {
        assertTrue(
            WebChannel.isWebPage(
                "https://apphhplushttps.sxrtv.com/television/live_wap_650.html?site=53&color=0697F4"
            )
        )
    }

    @Test
    fun shtmlPhpAspAreWebPages() {
        assertTrue(WebChannel.isWebPage("http://www.example.com/live/page.shtml"))
        assertTrue(WebChannel.isWebPage("https://example.com/play/index.php?id=1"))
        assertTrue(WebChannel.isWebPage("https://example.com/live.asp"))
    }

    @Test
    fun surroundingSpacesAreIgnored() {
        assertTrue(WebChannel.isWebPage("  https://example.com/live.html  "))
    }

    @Test
    fun hlsStreamIsNotWebPage() {
        assertFalse(WebChannel.isWebPage("https://livehhhttps.sxrtv.com/lsdream/q8RVWgs/1000/f3sq9R0.m3u8"))
        assertFalse(WebChannel.isWebPage("http://example.com/live/1.m3u8?token=abc"))
    }

    @Test
    fun otherMediaAddressesAreNotWebPages() {
        assertFalse(WebChannel.isWebPage("rtsp://125.88.53.199/PLTV/88888905/224/3221230333/634028316.smil"))
        assertFalse(WebChannel.isWebPage("http://example.com/vod/movie.mp4"))
        assertFalse(WebChannel.isWebPage("udp://239.0.0.1:1234"))
        assertFalse(WebChannel.isWebPage("rtmp://example.com/live/stream"))
    }

    @Test
    fun extensionlessStreamIsNotWebPage() {
        // 没有页面后缀的一律按媒体流处理，避免把无扩展名的流地址误判成网页
        assertFalse(WebChannel.isWebPage("http://example.com:8080/stream/1"))
        assertFalse(WebChannel.isWebPage("https://example.com/"))
    }
}
