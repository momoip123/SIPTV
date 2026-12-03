package com.iptv.player.feature.shua

import com.iptv.player.domain.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ShuaShuaFeedTest {

    private fun channel(id: Long): Channel = Channel(
        id = id,
        sourceId = 1L,
        groupId = null,
        groupName = "测试分组",
        name = "频道$id",
        logoUrl = null,
        streamUrl = "http://example.com/$id.m3u8",
        tvgId = null,
        tvgName = null,
        epgChannelId = null,
        isFavorite = false,
        orderIndex = id.toInt()
    )

    @Test
    fun `each cycle contains every channel exactly once`() {
        val channels = (1L..5L).map(::channel)
        val feed = ShuaShuaFeed.build(channels, cycles = 4)
        assertEquals(20, feed.size)
        feed.chunked(5).forEach { cycle ->
            assertEquals(channels.map { it.id }.toSet(), cycle.map { it.id }.toSet())
        }
    }

    @Test
    fun `adjacent pages never repeat`() {
        val channels = (1L..3L).map(::channel)
        val feed = ShuaShuaFeed.build(channels, cycles = 20)
        feed.zipWithNext().forEach { (a, b) ->
            assertNotEquals(a.id, b.id)
        }
    }

    @Test
    fun `singleton source is not duplicated`() {
        val feed = ShuaShuaFeed.build(listOf(channel(1L)), cycles = 12)
        assertEquals(1, feed.size)
    }
}
