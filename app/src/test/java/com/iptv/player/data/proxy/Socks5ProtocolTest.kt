package com.iptv.player.data.proxy

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class Socks5ProtocolTest {

    @Test
    fun `无认证问候只提供 no-auth`() {
        assertArrayEquals(
            byteArrayOf(5, 1, 0),
            Socks5Protocol.greeting(hasCredentials = false)
        )
    }

    @Test
    fun `有认证问候同时提供 no-auth 与 user-pass`() {
        assertArrayEquals(
            byteArrayOf(5, 2, 0, 2),
            Socks5Protocol.greeting(hasCredentials = true)
        )
    }

    @Test
    fun `用户名密码报文符合 RFC1929`() {
        assertArrayEquals(
            byteArrayOf(1, 1, 'u'.code.toByte(), 2, 'p'.code.toByte(), 'w'.code.toByte()),
            Socks5Protocol.authRequest("u", "pw")
        )
    }

    @Test
    fun `域名使用 ATYP=3 交给代理远程解析`() {
        val request = Socks5Protocol.connectRequest("example.com", 8007)
        assertEquals(5, request[0].toInt())
        assertEquals(1, request[1].toInt())
        assertEquals(3, request[3].toInt())
        assertEquals(11, request[4].toInt())
        assertEquals("example.com", String(request, 5, 11, Charsets.UTF_8))
        assertEquals(8007, ((request[request.size - 2].toInt() and 0xFF) shl 8) or (request.last().toInt() and 0xFF))
    }

    @Test
    fun `IPv4 使用 ATYP=1`() {
        val request = Socks5Protocol.connectRequest("239.1.1.7", 8007)
        assertEquals(1, request[3].toInt())
        assertEquals(239.toByte(), request[4])
        assertEquals(7.toByte(), request[7])
    }

    @Test
    fun `IPv6 使用 ATYP=4`() {
        val request = Socks5Protocol.connectRequest("[2408:8000::1]", 554)
        assertEquals(4, request[3].toInt())
        assertEquals(22, request.size) // 4 head + 16 addr + 2 port
    }

    @Test
    fun `应答码映射成稳定原因`() {
        assertEquals(ProxyFailureReason.CONNECTION_REFUSED, Socks5Protocol.failureForReply(5).first)
        assertEquals(ProxyFailureReason.HOST_UNREACHABLE, Socks5Protocol.failureForReply(4).first)
        assertEquals(ProxyFailureReason.ADDRESS_NOT_SUPPORTED, Socks5Protocol.failureForReply(8).first)
    }

    @Test
    fun `地址字面量判断`() {
        assertEquals(true, Socks5Protocol.isIpv4Literal("192.168.1.1"))
        assertEquals(false, Socks5Protocol.isIpv4Literal("999.1.1.1"))
        assertEquals(false, Socks5Protocol.isIpv4Literal("example.com"))
    }
}
