package com.iptv.player.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** TXT 直播源「分组名,#genre#」解析测试 */
class M3uParserGenreTest {

    private val parser = M3uParser()

    @Test
    fun `genre 行后的频道归入该分组`() {
        val raw = """
            央视,#genre#
            CCTV-1,http://a.example/cctv1.m3u8
            CCTV-2,http://a.example/cctv2.m3u8
            卫视,#genre#
            湖南卫视,http://a.example/hunan.m3u8
            浙江卫视,http://a.example/zhejiang.m3u8
            本地,#genre#
            深圳卫视,http://a.example/sz.m3u8
        """.trimIndent()

        val result = parser.parse(raw)

        assertEquals(5, result.channels.size)
        assertEquals(
            listOf("央视", "央视", "卫视", "卫视", "本地"),
            result.channels.map { it.groupName }
        )
        // 分组顺序与源文件一致，不按数量重排
        assertEquals(listOf("央视", "卫视", "本地"), result.groups.map { it.name })
        assertEquals(listOf(2, 2, 1), result.groups.map { it.channelCount })
    }

    @Test
    fun `下一条 genre 行会切换分组`() {
        val raw = """
            分组A,#genre#
            A1,http://a.example/a1.m3u8
            分组B,#genre#
            B1,http://a.example/b1.m3u8
        """.trimIndent()

        val result = parser.parse(raw)

        assertEquals("分组A", result.channels[0].groupName)
        assertEquals("分组B", result.channels[1].groupName)
    }

    @Test
    fun `genre 行两侧空白与无逗号写法都能识别`() {
        val raw = """
             体育 , #genre#
             ESPN,http://a.example/espn.m3u8
            新闻 #genre#
             CNN,http://a.example/cnn.m3u8
        """.trimIndent()

        val result = parser.parse(raw)

        assertEquals("体育", result.channels[0].groupName)
        assertEquals("新闻", result.channels[1].groupName)
    }

    @Test
    fun `M3U 写法与 genre 分组可混用且互不覆盖`() {
        val raw = """
            #EXTM3U
            #EXTINF:-1 group-title="电影",影院1
            http://a.example/m1.m3u8
            备用,#genre#
            备用1,http://a.example/b1.m3u8
        """.trimIndent()

        val result = parser.parse(raw)

        // EXTINF 显式声明的分组优先，不受后面 genre 行影响
        assertEquals("电影", result.channels[0].groupName)
        assertEquals("备用", result.channels[1].groupName)
    }

    @Test
    fun `没有 genre 行时保持无分组`() {
        val raw = """
            频道甲,http://a.example/x.m3u8
            频道乙,http://a.example/y.m3u8
        """.trimIndent()

        val result = parser.parse(raw)

        assertEquals(2, result.channels.size)
        assertTrue(result.channels.all { it.groupName == null })
        assertTrue(result.groups.isEmpty())
    }
}
