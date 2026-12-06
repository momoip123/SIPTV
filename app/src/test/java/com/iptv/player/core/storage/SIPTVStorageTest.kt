package com.iptv.player.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SIPTVStorageTest {

    @Test
    fun `文件名清理非法字符`() {
        assertEquals("CCTV_1", SIPTVStorage.safeFileName("CCTV/1"))
        assertEquals("a_b_c", SIPTVStorage.safeFileName(" a:b*c "))
        assertEquals("untitled", SIPTVStorage.safeFileName("   "))
    }

    @Test
    fun `频道列表按内容选择扩展名`() {
        assertEquals("m3u", SIPTVStorage.sourceExtension(null, null, "#EXTM3U\n#EXTINF:-1,CCTV1"))
        assertEquals("m3u8", SIPTVStorage.sourceExtension(null, null, "#EXTM3U\n#EXT-X-VERSION:3"))
        assertEquals("txt", SIPTVStorage.sourceExtension(null, null, "CCTV1,http://example.com/1"))
        assertEquals("央视.m3u", SIPTVStorage.channelListFile("央视", "m3u"))
    }

    @Test
    fun `网络链接沿用链接本身的后缀 不同格式不互相改写`() {
        // 链接是 m3u8 就存 m3u8，哪怕内容里只有 #EXTM3U、没有 #EXT-X-
        assertEquals(
            "m3u8",
            SIPTVStorage.sourceExtension("http://a.com/list/iptv.m3u8", null, "#EXTM3U\n#EXTINF:-1,A")
        )
        assertEquals(
            "json",
            SIPTVStorage.sourceExtension("http://a.com/api/list.json?token=1", null, "{\"channels\":[]}")
        )
        assertEquals(
            "txt",
            SIPTVStorage.sourceExtension("https://a.com/iptv.txt#top", null, "#EXTM3U\n#EXTINF:-1,A")
        )
        assertEquals(
            "pls",
            SIPTVStorage.sourceExtension("http://a.com/mylist.pls", null, "[playlist]\nFile1=http://x/1")
        )
    }

    @Test
    fun `链接带查询参数或没有后缀时退回内容嗅探`() {
        assertEquals(
            "m3u",
            SIPTVStorage.sourceExtension("http://a.com/play.php?id=1", null, "#EXTM3U\n#EXTINF:-1,A")
        )
        assertEquals(
            "txt",
            SIPTVStorage.sourceExtension("http://a.com/playlist", null, "CCTV1,http://x/1")
        )
        assertEquals(
            "xml",
            SIPTVStorage.sourceExtension("http://a.com/feed", null, "<?xml version=\"1.0\"?><tv/>")
        )
    }

    @Test
    fun `本地文件名后缀优先于内容嗅探`() {
        assertEquals("m3u8", SIPTVStorage.sourceExtension(null, "我的源.m3u8", "#EXTM3U\n#EXTINF:-1,A"))
        assertEquals("json", SIPTVStorage.sourceExtension(null, "list.JSON", "#EXTM3U\n#EXTINF:-1,A"))
    }

    @Test
    fun `EPG 文件固定 xml 后缀`() {
        assertEquals("节目单.xml", SIPTVStorage.epgFile("节目单"))
        assertTrue(SIPTVStorage.DIRECTORIES.contains(SIPTVStorage.LOCAL_SUBTITLE))
    }
}
