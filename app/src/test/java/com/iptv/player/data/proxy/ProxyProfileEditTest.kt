package com.iptv.player.data.proxy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 编辑既有代理时的两个易踩坑：名称不跟随新地址、地址栏粘了端口却被忽略 */
class ProxyProfileEditTest {

    private fun profile(name: String, host: String, port: Int) = ProxyProfile(
        id = 7,
        name = name,
        type = ProxyType.SOCKS5,
        host = host,
        port = port,
        enabled = true
    )

    @Test
    fun `auto name follows new address after editing ip`() {
        val initial = profile("113.219.237.113:20650", "113.219.237.113", 20650)
        val name = ProxyStore.resolvedName(
            rawName = initial.name,
            initial = initial,
            host = "45.125.1.1",
            port = 20650
        )
        assertEquals("45.125.1.1:20650", name)
    }

    @Test
    fun `custom name is preserved`() {
        val initial = profile("甘肃联通备用", "113.219.237.113", 20650)
        val name = ProxyStore.resolvedName(
            rawName = initial.name,
            initial = initial,
            host = "45.125.1.1",
            port = 20650
        )
        assertEquals("甘肃联通备用", name)
    }

    @Test
    fun `blank name falls back to address`() {
        val name = ProxyStore.resolvedName(
            rawName = "  ",
            initial = null,
            host = "10.0.0.1",
            port = 1080
        )
        assertEquals("10.0.0.1:1080", name)
    }

    @Test
    fun `port inside host field wins when pasted with address`() {
        assertEquals(2065, ProxyStore.explicitPortInHost("45.125.1.1:2065"))
        assertEquals(2065, ProxyStore.explicitPortInHost("socks5://45.125.1.1:2065/"))
        assertEquals(1080, ProxyStore.explicitPortInHost("[2001:db8::1]:1080"))
    }

    @Test
    fun `bare host or bare ipv6 has no explicit port`() {
        assertNull(ProxyStore.explicitPortInHost("45.125.1.1"))
        assertNull(ProxyStore.explicitPortInHost("[2001:db8::1]"))
        assertNull(ProxyStore.explicitPortInHost("2001:db8::1"))
    }
}
