package com.iptv.player.data.proxy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyProtocolPolicyTest {

    private val http = ProxyProfile(name = "h", type = ProxyType.HTTP, host = "h", port = 1)
    private val socks = ProxyProfile(name = "s", type = ProxyType.SOCKS5, host = "h", port = 1)

    @Test
    fun `HTTP HTTPS 使用正向代理`() {
        assertTrue(ProxyProtocolPolicy.usesForwardProxy("http://a/live.m3u8", http))
        assertTrue(ProxyProtocolPolicy.usesForwardProxy("https://a/live.mpd", socks))
        assertFalse(ProxyProtocolPolicy.usesForwardProxy("rtsp://a/live", http))
    }

    @Test
    fun `UDP 在 SOCKS5 下保持直连 不被误认为已代理`() {
        assertTrue(ProxyProtocolPolicy.udpStaysDirect("udp", socks))
        assertTrue(ProxyProtocolPolicy.udpStaysDirect("rtp", null))
        assertFalse(ProxyProtocolPolicy.udpStaysDirect("udp", http))
        assertTrue(ProxyProtocolPolicy.canRewriteUdpToGateway("udp", http))
    }

    @Test
    fun `RTSP 绑定任何代理都强制 TCP`() {
        assertTrue(ProxyProtocolPolicy.rtspForceTcp(false, http))
        assertTrue(ProxyProtocolPolicy.rtspForceTcp(false, socks))
        assertFalse(ProxyProtocolPolicy.rtspForceTcp(false, null))
        assertTrue(ProxyProtocolPolicy.rtspForceTcp(true, null))
    }

    @Test
    fun `SOCKS5 TCP 使用远程 DNS`() {
        assertTrue(ProxyProtocolPolicy.usesRemoteDns("https", socks))
        assertTrue(ProxyProtocolPolicy.usesRemoteDns("rtsp", socks))
        assertFalse(ProxyProtocolPolicy.usesRemoteDns("udp", socks))
        assertFalse(ProxyProtocolPolicy.usesRemoteDns("https", http))
    }
}
