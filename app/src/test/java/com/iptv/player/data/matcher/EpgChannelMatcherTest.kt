package com.iptv.player.data.matcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpgChannelMatcherTest {

    private fun key(id: String, name: String = id) = EpgChannelMatcher.EpgChannelKey(id, name)

    @Test
    fun tvgIdExactWins() {
        val candidates = listOf(key("CCTV1"), key("CCTV2"))
        assertEquals("CCTV1", EpgChannelMatcher.bestMatch(candidates, "CCTV-1 综合", "CCTV1", "CCTV1"))
    }

    @Test
    fun nameWithRegionSuffixMatchesByContains() {
        // 截图里的场景：M3U 频道叫「RTHK33 香港」，XMLTV 里叫 RTHK33 / RTHK 33
        val candidates = listOf(key("RTHK31", "RTHK 31"), key("RTHK33", "RTHK 33"))
        assertEquals("RTHK33", EpgChannelMatcher.bestMatch(candidates, "RTHK33 香港", null, "RTHK33"))
        assertEquals("RTHK33", EpgChannelMatcher.bestMatch(candidates, "RTHK 33", null, null))
    }

    @Test
    fun chineseNameExactMatches() {
        val candidates = listOf(key("CCTV5", "CCTV-5 体育"), key("CCTV5PLUS", "CCTV-5+ 体育赛事"))
        assertEquals("CCTV5", EpgChannelMatcher.bestMatch(candidates, "CCTV5 体育", null, null))
    }

    @Test
    fun differentTrailingNumberIsNotMatched() {
        val candidates = listOf(key("CCTV10", "CCTV-10 科教"))
        assertNull(EpgChannelMatcher.bestMatch(candidates, "CCTV1", null, null))
    }

    @Test
    fun ambiguousContainsIsRejected() {
        val candidates = listOf(key("HK01", "香港開電視"), key("HK02", "香港開電視2"))
        // 名字对两者都只是部分包含且并列，宁可返回 null 让用户手动指定
        assertNull(EpgChannelMatcher.bestMatch(candidates, "香港", null, null))
    }

    @Test
    fun emptyCandidatesReturnsNull() {
        assertNull(EpgChannelMatcher.bestMatch(emptyList(), "CCTV1", "CCTV1", null))
    }
}
