package com.iptv.player.data.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class M3uParserInlineProxyTest {

    @Test
    fun importsInlineSocks5AddressAsChannel() {
        val playlist = M3uParser().parse(
            """
            #EXTM3U
            #EXTINF:-1,测试频道
            socks5=113.219.237.113:20650&u=rtsp://115.85.232.19/PLTV/88888910/224/3221225567/10000100000000060000000000107347_0.smil
            """.trimIndent()
        )
        assertEquals(1, playlist.channels.size)
        assertEquals("测试频道", playlist.channels.first().name)
        assertEquals(
            "socks5=113.219.237.113:20650&u=rtsp://115.85.232.19/PLTV/88888910/224/3221225567/10000100000000060000000000107347_0.smil",
            playlist.channels.first().streamUrl
        )
    }
}
