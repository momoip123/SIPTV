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
        assertEquals("央视.m3u", SIPTVStorage.channelListFile("央视", "#EXTM3U\n#EXTINF:-1,CCTV1"))
        assertEquals("央视.txt", SIPTVStorage.channelListFile("央视", "CCTV1,http://example.com/1"))
    }

    @Test
    fun `EPG 文件固定 xml 后缀`() {
        assertEquals("节目单.xml", SIPTVStorage.epgFile("节目单"))
        assertTrue(SIPTVStorage.DIRECTORIES.contains(SIPTVStorage.LOCAL_SUBTITLE))
    }
}
