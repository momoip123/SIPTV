package com.iptv.player.data.proxy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InlineProxyLinkParserTest {

    @Test
    fun parsesGivenSocks5Link() {
        val link = InlineProxyLinkParser.parse(
            "socks5=113.219.237.113:20650&u=rtsp://115.85.232.19/PLTV/88888910/224/3221225567/10000100000000060000000000107347_0.smil"
        )
        assertEquals("113.219.237.113", link?.proxy?.host)
        assertEquals(20650, link?.proxy?.port)
        assertEquals(ProxyType.SOCKS5, link?.proxy?.type)
        assertEquals(
            "rtsp://115.85.232.19/PLTV/88888910/224/3221225567/10000100000000060000000000107347_0.smil",
            link?.targetUrl
        )
    }

    @Test
    fun parsesCredentialsWithoutMixingUserIntoHost() {
        val link = InlineProxyLinkParser.parse("socks5=demo:secret@10.0.0.1:1080&u=rtsp://example.com/live")
        assertEquals("demo", link?.proxy?.username)
        assertEquals("secret", link?.proxy?.password)
        assertEquals("10.0.0.1", link?.proxy?.host)
        assertEquals(1080, link?.proxy?.port)
    }

    @Test
    fun rejectsNonSocks5Text() {
        assertNull(InlineProxyLinkParser.parse("rtsp://example.com/live"))
        assertNull(InlineProxyLinkParser.parse("socks5=10.0.0.1:1080"))
        assertNull(InlineProxyLinkParser.parse("socks5=10.0.0.1:1080&u=http://example.com/live"))
    }
}
