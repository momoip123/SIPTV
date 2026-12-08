package com.iptv.player.data.repository

import com.iptv.player.domain.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 无分组频道（源里没有 `xx,#genre#` 段）的归类和分类栏排序。
 */
class ChannelGroupFallbackTest {

    private fun channel(
        id: Long,
        name: String,
        groupName: String? = null,
        sourceId: Long = 1,
        sourceName: String = "广电"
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
    fun ungroupedChannelMergesIntoGroupedNamesake() {
        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV1", groupName = "央视", sourceId = 1, sourceName = "A"),
                channel(2, "CCTV1", groupName = null, sourceId = 2, sourceName = "广电")
            )
        )
        assertEquals(1, merged.size)
        val cctv1 = merged.single()
        assertEquals("央视", cctv1.groupName)
        assertFalse(cctv1.groupImplicit)
        assertEquals(2, cctv1.lineCount)
    }

    @Test
    fun ungroupedChannelFallsBackToSourceName() {
        val merged = mergeChannels(
            listOf(
                channel(1, "某地方台", groupName = null, sourceName = "广电"),
                channel(2, "另一个台", groupName = null, sourceName = "广电")
            )
        )
        assertEquals(2, merged.size)
        merged.forEach {
            assertEquals("广电", it.groupName)
            assertTrue(it.groupImplicit)
        }
    }

    @Test
    fun looseNameNormalizationMergesSuffixAndSeparators() {
        assertEquals(normalizeChannelName("CCTV1"), normalizeChannelName("CCTV-1"))
        assertEquals(normalizeChannelName("CCTV1"), normalizeChannelName("CCTV1 高清"))
        assertEquals(normalizeChannelName("湖南卫视"), normalizeChannelName("湖南卫视 HD"))

        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV-1 高清", groupName = "央视"),
                channel(2, "CCTV1", groupName = null, sourceName = "广电")
            )
        )
        assertEquals(1, merged.size)
        assertEquals("央视", merged.single().groupName)
    }

    @Test
    fun fourKVariantIsNotMergedIntoPlainChannel() {
        // 卫视 4K 版是单独一路信号，不能并进普通版
        assertFalse(normalizeChannelName("辽宁卫视") == normalizeChannelName("辽宁卫视4K"))
        assertFalse(normalizeChannelName("广东卫视") == normalizeChannelName("广东卫视4K"))
        assertFalse(normalizeChannelName("CCTV1") == normalizeChannelName("CCTV1 UHD"))
        assertFalse(normalizeChannelName("CCTV1") == normalizeChannelName("CCTV1 8K"))

        val merged = mergeChannels(
            listOf(
                channel(1, "辽宁卫视", groupName = "卫视"),
                channel(2, "辽宁卫视4K", groupName = null, sourceName = "广电")
            )
        )
        assertEquals(2, merged.size)
        assertEquals(setOf("辽宁卫视", "辽宁卫视4K"), merged.map { it.name }.toSet())
    }

    @Test
    fun qualityTagStillMerges() {
        assertEquals(normalizeChannelName("辽宁卫视"), normalizeChannelName("辽宁卫视 高清"))
        assertEquals(normalizeChannelName("CCTV1"), normalizeChannelName("CCTV1 HD"))
        assertEquals(normalizeChannelName("湖南卫视"), normalizeChannelName("湖南卫视1080P"))
    }

    @Test
    fun explicitGroupsComeBeforeSourceNameGroups() {
        val index = com.iptv.player.feature.channel.ChannelGroupIndex.build(
            mergeChannels(
                listOf(
                    channel(1, "某地方台", groupName = null, sourceName = "广电"),
                    channel(2, "CCTV1", groupName = "央视"),
                    channel(3, "湖南卫视", groupName = "卫视")
                )
            )
        )
        assertEquals(listOf("央视", "卫视", "广电"), index.groups)
    }

    @Test
    fun listOrderMatchesChannelPageForMergedSources() {
        // 多源合并后的列表：分类顺序 + 组内自然序，播放页上一台/下一台就用这个顺序
        val merged = mergeChannels(
            listOf(
                channel(1, "CCTV2", groupName = "央视", sourceId = 1, sourceName = "A"),
                channel(2, "某地方台", groupName = null, sourceId = 2, sourceName = "广电"),
                channel(3, "CCTV10", groupName = "央视", sourceId = 1, sourceName = "A"),
                channel(4, "CCTV1", groupName = "央视", sourceId = 2, sourceName = "B"),
                channel(5, "湖南卫视", groupName = "卫视", sourceId = 1, sourceName = "A")
            )
        )
        val ordered = com.iptv.player.core.util.ChannelListOrder.order(merged)
        assertEquals(
            listOf("CCTV1", "CCTV2", "CCTV10", "湖南卫视", "某地方台"),
            ordered.map { it.name }
        )
        // 相邻两台就是播放页按「上一台/下一台」前进的顺序
        assertEquals("CCTV2", ordered[1].name)
        assertEquals("湖南卫视", ordered[3].name)
    }

    @Test
    fun channelsInsideGroupAreNaturallyOrdered() {
        val index = com.iptv.player.feature.channel.ChannelGroupIndex.build(
            listOf(
                channel(1, "CCTV10", groupName = "央视"),
                channel(2, "CCTV1", groupName = "央视"),
                channel(3, "CCTV2", groupName = "央视"),
                channel(4, "CCTV13", groupName = "央视")
            )
        )
        assertEquals(
            listOf("CCTV1", "CCTV2", "CCTV10", "CCTV13"),
            index.byGroup.getValue("央视").map { it.name }
        )
        assertEquals(
            listOf("CCTV1", "CCTV2", "CCTV10", "CCTV13"),
            index.all.map { it.name }
        )
    }

    @Test
    fun allListGroupsByExplicitFirstThenImplicit() {
        val index = com.iptv.player.feature.channel.ChannelGroupIndex.build(
            mergeChannels(
                listOf(
                    channel(1, "某地方台", groupName = null, sourceName = "广电"),
                    channel(2, "CCTV2", groupName = "央视"),
                    channel(3, "CCTV1", groupName = "央视")
                )
            )
        )
        assertEquals(listOf("CCTV1", "CCTV2", "某地方台"), index.all.map { it.name })
    }

    @Test
    fun expandLinesKeepsOneEntryPerSourceButSharesAllLines() {
        val list = listOf(
            channel(1, "CCTV1", groupName = "央视", sourceId = 1, sourceName = "A"),
            channel(2, "CCTV1", groupName = "央视", sourceId = 2, sourceName = "B"),
            channel(3, "湖南卫视", groupName = "卫视", sourceId = 1, sourceName = "A")
        )
        val expanded = mergeChannels(list, expandLines = true)

        // 重复频道不再并成一条，每个源各一条
        assertEquals(3, expanded.size)
        assertEquals(listOf(1L, 2L, 3L), expanded.map { it.id }.sorted())
        // 但每条仍带着两条线路，播放页「线路」还能换源
        assertEquals(2, expanded.first { it.id == 1L }.lines.size)
        assertEquals(2, expanded.first { it.id == 2L }.lines.size)
        assertEquals(1, expanded.first { it.id == 3L }.lines.size)
        // 分类沿用各自的源
        assertTrue(expanded.first { it.id == 2L }.groupName == "央视")
    }
}
