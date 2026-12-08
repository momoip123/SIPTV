package com.iptv.player.feature.channel

import com.iptv.player.domain.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.iptv.player.domain.model.ChannelGroupMode

/** 分组索引构建与「全部 / 具体分组」取桶逻辑测试 */
class ChannelGroupIndexTest {

    private fun channel(id: Long, name: String, group: String?, sourceId: Long = 1L) = Channel(
        id = id,
        sourceId = sourceId,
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
    fun `合并模式的分类栏顺序照频道列表 先源顺序再源内出现先后`() {
        val list = listOf(
            channel(1, "卫视A", "卫视", sourceId = 1L).copy(orderIndex = 0),
            channel(2, "央视A", "央视", sourceId = 1L).copy(orderIndex = 1),
            channel(3, "少儿A", "少儿", sourceId = 2L).copy(orderIndex = 0),
            channel(4, "央视B", "央视", sourceId = 2L).copy(orderIndex = 1)
        )

        val index = ChannelGroupIndex.build(
            list,
            mode = ChannelGroupMode.MERGED,
            sourceOrder = mapOf(1L to 0, 2L to 1)
        )

        // 源 A 的「卫视、央视」在前，源 B 的「少儿」在后，同名央视仍合并成一个 Tab
        assertEquals(listOf("卫视", "央视", "少儿"), index.groups)
        assertEquals(2, index.byGroup.getValue("央视").size)
        // 全部按同一套分类顺序：先卫视，再两个央视，最后少儿
        assertEquals(listOf(1L, 2L, 4L, 3L), index.all.map { it.id })
    }

    @Test
    fun `频道列表序模式不建分类 Tab 且全部按 源序 + 列表先后 平铺`() {
        val list = listOf(
            channel(1, "CCTV-10", "央视", sourceId = 1L).copy(orderIndex = 0),
            channel(2, "湖南卫视", "卫视", sourceId = 1L).copy(orderIndex = 1),
            channel(3, "CCTV-1", "央视", sourceId = 2L).copy(orderIndex = 0),
            channel(4, "CCTV-6", "央视", sourceId = 1L).copy(orderIndex = 2)
        )

        val index = ChannelGroupIndex.build(
            list,
            mode = ChannelGroupMode.SOURCE_ORDER,
            sourceOrder = mapOf(1L to 0, 2L to 1)
        )

        // 不做分类归并：没有 Tab，也没有分类桶
        assertTrue(index.tabs.isEmpty())
        assertTrue(index.groups.isEmpty())
        assertTrue(index.byGroup.isEmpty())
        // 源 A 的三条按源文件里的先后排在前，源 B 的排在后；不按名称、不按分类
        assertEquals(listOf(1L, 2L, 4L, 3L), index.all.map { it.id })
    }

    @Test
    fun `频道列表序模式同名分类不再按分类聚集`() {
        val list = listOf(
            channel(1, "央视一套", "央视", sourceId = 1L).copy(orderIndex = 0),
            channel(2, "湖南卫视", "卫视", sourceId = 1L).copy(orderIndex = 1),
            channel(3, "央视二套", "央视", sourceId = 1L).copy(orderIndex = 2)
        )

        val index = ChannelGroupIndex.build(
            list,
            mode = ChannelGroupMode.SOURCE_ORDER,
            sourceOrder = mapOf(1L to 0)
        )

        assertEquals(listOf(1L, 2L, 3L), index.all.map { it.id })
    }

    @Test
    fun `空列表返回空索引`() {
        val index = ChannelGroupIndex.build(emptyList())

        assertTrue(index.all.isEmpty())
        assertTrue(index.groups.isEmpty())
        assertTrue(index.byGroup.isEmpty())
    }
}
