package com.iptv.player.data.proxy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProxyStatusUrlTest {

    @Test
    fun `HTTP 代理测试地址为 host port 加 status`() {
        assertEquals(
            "http://jyb7928.host:8066/status",
            ProxyStore.statusTestUrl(
                ProxyProfile(name = "udpxy", type = ProxyType.HTTP, host = "jyb7928.host", port = 8066)
            )
        )
    }

    @Test
    fun `IPv6 测试地址加方括号`() {
        assertEquals(
            "http://[2001:db8::1]:8066/status",
            ProxyStore.statusTestUrl(
                ProxyProfile(name = "v6", type = ProxyType.HTTP, host = "2001:db8::1", port = 8066)
            )
        )
    }

    @Test
    fun `带 scheme 的地址会被归一化`() {
        assertEquals(
            "http://jyb7928.host:8066/status",
            ProxyStore.statusTestUrl(
                ProxyProfile(name = "x", type = ProxyType.HTTP, host = "http://jyb7928.host:8066/", port = 8066)
            )
        )
    }

    @Test
    fun `SOCKS5 不生成测试地址`() {
        assertNull(
            ProxyStore.statusTestUrl(
                ProxyProfile(name = "s", type = ProxyType.SOCKS5, host = "127.0.0.1", port = 1080)
            )
        )
    }
}
