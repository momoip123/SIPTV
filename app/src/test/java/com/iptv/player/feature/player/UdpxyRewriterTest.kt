package com.iptv.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UdpxyRewriterTest {

    private fun route(url: String) = UdpxyRewriter.rewrite(url, "jyb7928.host", 8066)

    @Test
    fun `udp 组播改写成 udpxy 地址`() {
        val r = route("udp://239.1.1.7:8007")
        assertEquals("http://jyb7928.host:8066/udp/239.1.1.7:8007", r.url)
        assertTrue(r.viaUdpxy)
        assertEquals("udp://239.1.1.7:8007", r.originalUrl)
    }

    @Test
    fun `udp at 前缀也能改写`() {
        val r = route("udp://@239.1.1.7:8007")
        assertEquals("http://jyb7928.host:8066/udp/239.1.1.7:8007", r.url)
        assertTrue(r.viaUdpxy)
    }

    @Test
    fun `rtp 改写为 rtp 路径`() {
        val r = route("rtp://239.1.1.7:8007")
        assertEquals("http://jyb7928.host:8066/rtp/239.1.1.7:8007", r.url)
        assertTrue(r.viaUdpxy)
    }

    @Test
    fun `大写协议与不同端口同样支持`() {
        val r = route("UDP://239.2.3.4:9000")
        assertEquals("http://jyb7928.host:8066/udp/239.2.3.4:9000", r.url)
    }

    @Test
    fun `已经转换过的 http 地址不会重复拼接`() {
        val r = route("http://jyb7928.host:8066/udp/239.1.1.7:8007")
        assertEquals("http://jyb7928.host:8066/udp/239.1.1.7:8007", r.url)
        assertFalse(r.viaUdpxy)
    }

    @Test
    fun `http https rtsp 保持原样`() {
        for (url in listOf("https://a.com/live.m3u8", "http://a.com/x.mp4", "rtsp://1.2.3.4/live")) {
            val r = route(url)
            assertEquals(url, r.url)
            assertFalse(r.viaUdpxy)
        }
    }

    @Test
    fun `没有网关时保留 udp 直连`() {
        val r = UdpxyRewriter.rewrite("udp://239.1.1.7:8007", null, null)
        assertEquals("udp://239.1.1.7:8007", r.url)
        assertFalse(r.viaUdpxy)

        val blank = UdpxyRewriter.rewrite("rtp://239.1.1.7:8007", " ", 8066)
        assertEquals("rtp://239.1.1.7:8007", blank.url)
        assertFalse(blank.viaUdpxy)
    }

    @Test
    fun `查询串和多余路径会被去掉`() {
        val r = route("udp://239.1.1.7:8007/live?token=abc#frag")
        assertEquals("http://jyb7928.host:8066/udp/239.1.1.7:8007", r.url)
    }

    @Test
    fun `网关 host 自带 scheme 和端口时会被归一化`() {
        val r = UdpxyRewriter.rewrite("udp://239.1.1.7:8007", "http://jyb7928.host:8066/", 8066)
        assertEquals("http://jyb7928.host:8066/udp/239.1.1.7:8007", r.url)
    }

    @Test
    fun `缺少端口时不改写避免坏地址`() {
        val r = route("udp://239.1.1.7")
        assertEquals("udp://239.1.1.7", r.url)
        assertFalse(r.viaUdpxy)
    }
}
