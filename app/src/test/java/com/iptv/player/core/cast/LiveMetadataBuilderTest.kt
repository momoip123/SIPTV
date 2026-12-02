package com.iptv.player.core.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveMetadataBuilderTest {

    @Test
    fun `m3u8 url maps to hls mime`() {
        assertEquals(LiveMetadataBuilder.MIME_HLS, LiveMetadataBuilder.detectMime("http://a/b/live.m3u8?k=1"))
    }

    @Test
    fun `flv and ts suffix detected`() {
        assertEquals(LiveMetadataBuilder.MIME_FLV, LiveMetadataBuilder.detectMime("http://a/b.flv"))
        assertEquals(LiveMetadataBuilder.MIME_TS, LiveMetadataBuilder.detectMime("http://a/b.ts"))
        assertTrue(LiveMetadataBuilder.isRiskyFormat(LiveMetadataBuilder.MIME_FLV))
        assertTrue(LiveMetadataBuilder.isRiskyFormat(LiveMetadataBuilder.MIME_TS))
        assertFalse(LiveMetadataBuilder.isRiskyFormat(LiveMetadataBuilder.MIME_HLS))
    }

    @Test
    fun `player mime used when url has no suffix`() {
        assertEquals(
            LiveMetadataBuilder.MIME_HLS,
            LiveMetadataBuilder.detectMime("http://a/live", "application/x-mpegURL")
        )
    }

    @Test
    fun `metadata declares class and protocol info`() {
        val xml = LiveMetadataBuilder.build("CCTV 1 & HD", "http://a/live.m3u8", LiveMetadataBuilder.MIME_HLS)
        assertTrue(xml.contains("<upnp:class>object.item.videoItem</upnp:class>"))
        assertTrue(xml.contains("protocolInfo=\"http-get:*:application/vnd.apple.mpegurl:*\""))
        assertTrue(xml.contains("CCTV 1 &amp; HD"))
    }

    @Test
    fun `localhost and relative urls are rejected`() {
        assertFalse(LiveMetadataBuilder.isDirectlyReachable("http://localhost:8080/a.m3u8"))
        assertFalse(LiveMetadataBuilder.isDirectlyReachable("/a.m3u8"))
        assertFalse(LiveMetadataBuilder.isDirectlyReachable("rtsp://1.2.3.4/a"))
        assertTrue(LiveMetadataBuilder.isDirectlyReachable("http://192.168.1.2:8080/a.m3u8"))
    }

    @Test
    fun `custom user agent counts as header auth`() {
        assertTrue(LiveMetadataBuilder.requiresRequestHeaders("MyUA/1.0"))
        assertFalse(LiveMetadataBuilder.requiresRequestHeaders(null))
        assertFalse(LiveMetadataBuilder.requiresRequestHeaders("  "))
    }
}
