package com.iptv.player.data.repository

import com.iptv.player.domain.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelMergeTest {

    private fun channel(
        id: Long,
        name: String,
        url: String,
        sourceId: Long = 1,
        favorite: Boolean = false,
        tvgId: String? = null
    ) = Channel(
        id = id,
        sourceId = sourceId,
        sourceName = "RTHK",
        groupId = null,
        groupName = null,
        name = name,
        logoUrl = null,
        streamUrl = url,
        tvgId = tvgId,
        tvgName = null,
        epgChannelId = null,
        isFavorite = favorite,
        orderIndex = id.toInt()
    )

    @Test
    fun duplicateNamesBecomeOneChannelWithTwoLines() {
        val merged = mergeChannels(
            listOf(
                channel(1, "RTHK31", "https://example.com/31/master.m3u8"),
                channel(2, "RTHK31", "https://example.com/31/stream5/streamPlaylist.m3u8"),
                channel(3, "RTHK32", "https://example.com/32/master.m3u8")
            )
        )
        assertEquals(2, merged.size)
        val rthk31 = merged.first { it.name == "RTHK31" }
        assertEquals(2, rthk31.lineCount)
        assertEquals(listOf(1L, 2L), rthk31.lines.map { it.channelId })
    }

    @Test
    fun sameNameAcrossSourcesMergesIntoOneChannelWithTwoLines() {
        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV1", "https://a/1.m3u8", sourceId = 1),
                channel(2, "CCTV1", "https://b/1.m3u8", sourceId = 2)
            )
        )
        assertEquals(1, merged.size)
        assertEquals(2, merged.first().lineCount)
        assertEquals(listOf(1L, 2L), merged.first().lines.map { it.channelId })
        assertEquals(listOf(1L, 2L), merged.first().lines.map { it.sourceId })
    }

    @Test
    fun duplicateUrlAcrossSourcesKeepsSingleLine() {
        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV1", "https://a/1.m3u8", sourceId = 1),
                channel(2, "CCTV1", "https://a/1.m3u8", sourceId = 2)
            )
        )
        assertEquals(1, merged.size)
        assertEquals(1, merged.first().lineCount)
    }

    @Test
    fun conflictingTvgIdsStaySeparateEvenWithSameName() {
        val merged = mergeChannels(
            listOf(
                channel(1, "综合", "https://a/1.m3u8", sourceId = 1, tvgId = "cctv1"),
                channel(2, "综合", "https://b/1.m3u8", sourceId = 2, tvgId = "cctv2")
            )
        )
        assertEquals(2, merged.size)
        assertTrue(merged.all { it.lineCount == 1 })
    }

    @Test
    fun sameTvgIdMergesEvenWhenNamesDiffer() {
        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV-1 综合", "https://a/1.m3u8", sourceId = 1, tvgId = "CCTV1"),
                channel(2, "cctv1", "https://b/1.m3u8", sourceId = 2, tvgId = "cctv1")
            )
        )
        assertEquals(1, merged.size)
        assertEquals(2, merged.first().lineCount)
    }

    @Test
    fun oneSideWithoutTvgIdFallsBackToNameMatching() {
        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV1", "https://a/1.m3u8", sourceId = 1, tvgId = "cctv1"),
                channel(2, "CCTV1", "https://b/1.m3u8", sourceId = 2, tvgId = null)
            )
        )
        assertEquals(1, merged.size)
        assertEquals(2, merged.first().lineCount)
    }

    @Test
    fun nameMatchingIgnoresCaseAndExtraSpaces() {
        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV 1", "https://a/1.m3u8"),
                channel(2, " cctv   1 ", "https://b/1.m3u8")
            )
        )
        assertEquals(1, merged.size)
        assertEquals(2, merged.first().lineCount)
    }

    @Test
    fun favoriteStateIsInheritedFromAnyLine() {
        val merged = mergeChannels(
            listOf(
                channel(1, "RTHK33", "https://a/33.m3u8"),
                channel(2, "RTHK33", "https://b/33.m3u8", favorite = true)
            )
        )
        assertTrue(merged.first().isFavorite)
    }
}
