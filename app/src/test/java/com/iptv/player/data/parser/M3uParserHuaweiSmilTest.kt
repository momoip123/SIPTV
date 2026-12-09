package com.iptv.player.data.parser

import org.junit.Assert.assertEquals
import org.junit.Test

/** 华为 IPTV 的 rtsp smil 地址带大量 query，且 query 里有逗号，不能被当成分隔符截断 */
class M3uParserHuaweiSmilTest {

    private val smilUrl = "rtsp://122.191.50.135/PLTV/88888888/224/3221225513/" +
        "10000100000000060000000000007639_0.smil?rrsip=122.191.63.72,rrsip=122.191.50.135," +
        "rrsip=122.191.63.72&zoneoffset=480&icpid=116&limitflux=-1&limitdur=-1&tenantId=8601&" +
        "accountinfo=%7E%7EV2.0%7EOWp5_R_viKpTlOt06BXkJQ%7ENitcOCkyM2ttwK_KtqFl3X1FeT-h1IVSmFy4kgMzGlTVnN3e4BMgLfFdVsW-sX-Fe3zicRHlIti34Ts4eu2-iqdc6uB_peHxFOaSFJtfVm0%7EExtInfoWNHSPSTb-3AG0FnUkYLPMw%3A20261207194614%2C10500002230599%2C10.204.55.253%2C20261207194614%2C00000001000000050000000000000152%2C10001000787946%2C-1%2C0%2C1%2C%2C%2C2%2C%2C%2C%2C2%2C%2C10000100000000060000000000007639_0%2CEND&GuardEncType=2"

    @Test
    fun txtPairWithCommasInsideUrlKeepsWholeAddress() {
        val playlist = M3uParser().parse("深圳卫视,$smilUrl")

        assertEquals(1, playlist.channels.size)
        val channel = playlist.channels.first()
        assertEquals("深圳卫视", channel.name)
        assertEquals(smilUrl, channel.streamUrl)
    }

    @Test
    fun m3uEntryWithCommasInsideUrlKeepsWholeAddress() {
        val playlist = M3uParser().parse(
            """
            #EXTM3U
            #EXTINF:-1 group-title="卫视",深圳卫视
            $smilUrl
            """.trimIndent()
        )

        assertEquals(1, playlist.channels.size)
        assertEquals("深圳卫视", playlist.channels.first().name)
        assertEquals(smilUrl, playlist.channels.first().streamUrl)
    }

    @Test
    fun bareSmilUrlAloneIsOneChannel() {
        val playlist = M3uParser().parse(smilUrl)

        assertEquals(1, playlist.channels.size)
        assertEquals(smilUrl, playlist.channels.first().streamUrl)
    }
}
