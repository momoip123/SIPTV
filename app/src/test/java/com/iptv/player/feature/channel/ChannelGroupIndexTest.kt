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
    fun `按源内顺序时同名分类不合并且各占一个 Tab`() {
        val list = listOf(
            channel(1, "CCTV-1", "央视", sourceId = 1L),
            channel(2, "湖南卫视", "卫视", sourceId = 1L),
            channel(3, "CCTV-5", "央视", sourceId = 2L),
            channel(4, "CCTV-6", "央视", sourceId = 1L)
        )

        val index = ChannelGroupIndex.build(
            list,
            mode = ChannelGroupMode.SOURCE_ORDER,
            sourceOrder = mapOf(1L to 0, 2L to 1),
            sourceNames = mapOf(1L to "源A", 2L to "源B")
        )

        // 源 A 的分类（央视、卫视）在前，源 B 的同名央视单独一个 Tab；同名时两边都补源名
        assertEquals(listOf("央视 · 源A", "卫视", "央视 · 源B"), index.groups)
        assertEquals(3, index.tabs.size)
        assertEquals(2, index.byGroup.getValue(index.tabs[0].key).size)
        assertEquals(1, index.byGroup.getValue(index.tabs[2].key).size)
        // key 带源 id，同名分类不会串桶
        assertTrue(index.tabs[0].key != index.tabs[2].key)
    }

    @Test
    fun `按源内顺序时全部按 源序全部分类 自然序排列`() {
        val list = listOf(
            channel(1, "CCTV-10", "央视", sourceId = 1L),
            channel(2, "湖南卫视", "卫视", sourceId = 1L),
            channel(3, "CCTV-1", "央视", sourceId = 2L)
        )
        val index = ChannelGroupIndex.build(
            list,
            mode = ChannelGroupMode.SOURCE_ORDER,
            sourceOrder = mapOf(1L to 0, 2L to 1),
            sourceNames = mapOf(1L to "源A", 2L to "源B")
        )

        // 源 A 的央视、卫视 先整段排完，再排源 B 的央视；组内自然序 CCTV-1 < CCTV-10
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
