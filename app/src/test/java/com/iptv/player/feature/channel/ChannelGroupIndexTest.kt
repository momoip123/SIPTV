package com.iptv.player.feature.channel

import com.iptv.player.domain.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 分组索引构建与「全部 / 具体分组」取桶逻辑测试 */
class ChannelGroupIndexTest {

    private fun channel(id: Long, name: String, group: String?) = Channel(
        id = id,
        sourceId = 1L,
        groupId = null,
        groupName = group,
        name = name,
        logoUrl = null,
        streamUrl = "http://example.com/$id.m3u8",
        tvgId = null,
        tvgName = null,
        epgChannelId = null,
        isFavorite = false,
        orderIndex = id.toInt()
    )

    @Test
    fun `索引按分组建桶且保持出现顺序`() {
        val list = listOf(
            channel(1, "CCTV-1", "央视"),
            channel(2, "CCTV-2", "央视"),
            channel(3, "湖南卫视", "卫视"),
            channel(4, "无分组频道", null)
        )

        val index = ChannelGroupIndex.build(list)

        assertEquals(4, index.all.size)
        assertEquals(listOf("央视", "卫视"), index.groups)
        assertEquals(2, index.byGroup.getValue("央视").size)
        assertEquals(listOf(3L), index.byGroup.getValue("卫视").map { it.id })
        assertTrue(index.byGroup.containsKey("央视"))
    }

    @Test
    fun `全部取完整列表 具体分组只取该桶`() {
        val list = listOf(
            channel(1, "CCTV-1", "央视"),
            channel(2, "湖南卫视", "卫视"),
            channel(3, "CCTV-3", "央视")
        )
        val index = ChannelGroupIndex.build(list)

        // 「全部」= 不选分组 → 直接使用完整列表
        val all = index.all
        assertEquals(3, all.size)

        // 具体分组 → 只包含该分组
        assertEquals(listOf(1L, 3L), index.byGroup.getValue("央视").map { it.id })
    }

    @Test
    fun `分组名首尾空白会被收敛 空分组不计入 Tab`() {
        val list = listOf(
            channel(1, "A", "  央视  "),
            channel(2, "B", "   "),
            channel(3, "C", "")
        )

        val index = ChannelGroupIndex.build(list)

        assertEquals(listOf("央视"), index.groups)
        assertEquals(1, index.byGroup.getValue("央视").size)
    }

    @Test
    fun `空列表返回空索引`() {
        val index = ChannelGroupIndex.build(emptyList())

        assertTrue(index.all.isEmpty())
        assertTrue(index.groups.isEmpty())
        assertTrue(index.byGroup.isEmpty())
    }
}
