package com.iptv.player.data.proxy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProxyProfileSelectionTest {

    private val sourceA = 7L
    private val sourceB = 9L

    @Test
    fun `只选择启用且绑定了该源的代理`() {
        val profiles = listOf(
            ProxyProfile(id = 1, name = "off", type = ProxyType.HTTP, host = "h", port = 1, enabled = false, sourceIds = setOf(sourceA)),
            ProxyProfile(id = 2, name = "other", type = ProxyType.HTTP, host = "h", port = 2, enabled = true, sourceIds = setOf(sourceB)),
            ProxyProfile(id = 3, name = "hit", type = ProxyType.SOCKS5, host = "h", port = 3, enabled = true, sourceIds = setOf(sourceA))
        )
        assertEquals(3L, ProxyStore.activeForSource(profiles, sourceA)?.id)
        assertNull(ProxyStore.activeForSource(profiles, 99L))
    }

    @Test
    fun `多条命中时保持列表顺序取第一条`() {
        val profiles = listOf(
            ProxyProfile(id = 5, name = "first", type = ProxyType.HTTP, host = "h", port = 5, enabled = true, sourceIds = setOf(sourceA)),
            ProxyProfile(id = 6, name = "second", type = ProxyType.SOCKS5, host = "h", port = 6, enabled = true, sourceIds = setOf(sourceA))
        )
        assertEquals(5L, ProxyStore.activeForSource(profiles, sourceA)?.id)
    }

    @Test
    fun `代理地址归一化支持 scheme 端口 IPv6`() {
        assertEquals("proxy.example.com", ProxyStore.normalizeHost("http://proxy.example.com:8080/path"))
        assertEquals("2001:db8::1", ProxyStore.normalizeHost("[2001:db8::1]:1080"))
        assertEquals(8080, ProxyStore.portFromHost("http://proxy.example.com:8080/path"))
    }

    @Test
    fun `空绑定列表不会误命中`() {
        val profile = ProxyProfile(id = 1, name = "x", type = ProxyType.HTTP, host = "h", port = 1, enabled = true)
        assertNull(ProxyStore.activeForSource(listOf(profile), sourceA))
    }
}
