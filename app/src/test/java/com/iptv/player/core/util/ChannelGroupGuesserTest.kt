package com.iptv.player.core.util

import com.iptv.player.data.repository.mergeChannels
import com.iptv.player.domain.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelGroupGuesserTest {

    private fun channel(
        id: Long,
        name: String,
        groupName: String? = null,
        sourceId: Long = 1,
        sourceName: String = "src$sourceId"
    ) = Channel(
        id = id,
        sourceId = sourceId,
        sourceName = sourceName,
        groupId = null,
        groupName = groupName,
        name = name,
        logoUrl = null,
        streamUrl = "https://example.com/$id.m3u8",
        tvgId = null,
        tvgName = null,
        epgChannelId = null,
        isFavorite = false,
        orderIndex = id.toInt()
    )

    @Test
    fun cctvChannelsGoToCctvGroup() {
        assertEquals(ChannelGroupGuesser.GROUP_CCTV, ChannelGroupGuesser.guess("CCTV-1"))
        assertEquals(ChannelGroupGuesser.GROUP_CCTV, ChannelGroupGuesser.guess("CCTV-13"))
        // 名字里带「新闻」的央视台按内容归新闻，和 CCTV-5 归体育一致
        assertEquals(ChannelGroupGuesser.GROUP_NEWS, ChannelGroupGuesser.guess("CCTV13 新闻"))
    }

    @Test
    fun satelliteAndLocalChannelsAreSeparated() {
        assertEquals(ChannelGroupGuesser.GROUP_SATELLITE, ChannelGroupGuesser.guess("湖南卫视"))
        assertEquals(ChannelGroupGuesser.GROUP_LOCAL, ChannelGroupGuesser.guess("金坛综合"))
    }

    @Test
    fun specificTypeWinsOverCctvPrefix() {
        // CCTV-5 体育应该进体育而不是央视，否则体育频道会被埋进央视几十个台里
        assertEquals(ChannelGroupGuesser.GROUP_SPORTS, ChannelGroupGuesser.guess("CCTV-5 体育"))
        assertEquals(ChannelGroupGuesser.GROUP_MOVIE, ChannelGroupGuesser.guess("CCTV-6 电影"))
        assertEquals(ChannelGroupGuesser.GROUP_KIDS, ChannelGroupGuesser.guess("CCTV-14 少儿"))
    }

    @Test
    fun unknownNameFallsBackToOther() {
        assertEquals(ChannelGroupGuesser.GROUP_OTHER, ChannelGroupGuesser.guess("某某台"))
        assertEquals(ChannelGroupGuesser.GROUP_OTHER, ChannelGroupGuesser.guess(""))
    }

    @Test
    fun mergeKeepsGroupFromAnySourceAndFallsBackToSourceName() {
        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV-1", groupName = "央视", sourceId = 1),
                channel(2, "CCTV-1", groupName = null, sourceId = 2),
                channel(3, "某某台", groupName = null, sourceId = 2)
            )
        )
        assertEquals(2, merged.size)
        val cctv = merged.first { it.name == "CCTV-1" }
        // 有分组的那条优先，而不是取到无分组的第一条
        assertEquals("央视", cctv.groupName)
        assertEquals(2, cctv.lineCount)
        // 找不到同名带分组的频道时，退化为「频道列表名」（源名）当分类
        assertEquals("src2", merged.first { it.name == "某某台" }.groupName)
    }

    @Test
    fun ungroupedSourceUsesListNameAsGroup() {
        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV-1", sourceName = "广电"),
                channel(2, "湖南卫视", sourceName = "广电"),
                channel(3, "金坛综合", sourceName = "广电")
            )
        )
        assertTrue(merged.none { it.groupName.isNullOrBlank() })
        merged.forEach {
            assertEquals("广电", it.groupName)
            assertTrue(it.groupImplicit)
        }
    }

    @Test
    fun ungroupedSourceWithoutNameStillGuesses() {
        // 源名也为空时才退回按频道名猜分类
        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV-1", sourceName = ""),
                channel(2, "湖南卫视", sourceName = "")
            )
        )
        assertEquals(ChannelGroupGuesser.GROUP_CCTV, merged.first { it.name == "CCTV-1" }.groupName)
        assertEquals(ChannelGroupGuesser.GROUP_SATELLITE, merged.first { it.name == "湖南卫视" }.groupName)
    }
}
