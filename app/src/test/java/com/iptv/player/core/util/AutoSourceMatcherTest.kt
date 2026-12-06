package com.iptv.player.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 「自动更新 M3U」源的频道配对逻辑 */
class AutoSourceMatcherTest {

    private fun c(id: Long, name: String, url: String) = AutoSourceMatcher.Candidate(id, name, url)

    @Test
    fun `same url matches even when name changed`() {
        val existing = listOf(c(1, "CCTV-1", "http://a/1.m3u8"))
        val incoming = listOf(c(-1, "CCTV1 综合", "http://a/1.m3u8"))
        val result = AutoSourceMatcher.match(existing, incoming, allowNameFallback = false)
        assertEquals(mapOf(0 to 1L), result)
    }

    @Test
    fun `changed url falls back to name only when allowed`() {
        val existing = listOf(c(7, "湖南卫视", "http://a/old.m3u8"))
        val incoming = listOf(c(-1, "湖南卫视", "http://a/new.m3u8"))

        assertTrue(AutoSourceMatcher.match(existing, incoming, allowNameFallback = false).isEmpty())
        assertEquals(mapOf(0 to 7L), AutoSourceMatcher.match(existing, incoming, allowNameFallback = true))
    }

    @Test
    fun `name comparison ignores case and spaces`() {
        val existing = listOf(c(3, "CCTV 5", "http://a/old.m3u8"))
        val incoming = listOf(c(-1, "cctv5", "http://a/new.m3u8"))
        assertEquals(mapOf(0 to 3L), AutoSourceMatcher.match(existing, incoming, allowNameFallback = true))
    }

    @Test
    fun `duplicate names pair in order`() {
        val existing = listOf(
            c(1, "CCTV-1", "http://a/east.m3u8"),
            c(2, "CCTV-1", "http://a/west.m3u8")
        )
        val incoming = listOf(
            c(-1, "CCTV-1", "http://b/x.m3u8"),
            c(-1, "CCTV-1", "http://b/y.m3u8")
        )
        assertEquals(
            mapOf(0 to 1L, 1 to 2L),
            AutoSourceMatcher.match(existing, incoming, allowNameFallback = true)
        )
    }

    @Test
    fun `one existing channel is never matched twice`() {
        val existing = listOf(c(9, "凤凰中文", "http://a/old.m3u8"))
        val incoming = listOf(
            c(-1, "凤凰中文", "http://a/new1.m3u8"),
            c(-1, "凤凰中文", "http://a/new2.m3u8")
        )
        val result = AutoSourceMatcher.match(existing, incoming, allowNameFallback = true)
        assertEquals(1, result.size)
        assertEquals(9L, result[0])
    }

    @Test
    fun `unrelated channels stay unmatched`() {
        val existing = listOf(c(1, "CCTV-1", "http://a/1.m3u8"))
        val incoming = listOf(c(-1, "东方卫视", "http://a/9.m3u8"))
        assertTrue(AutoSourceMatcher.match(existing, incoming, allowNameFallback = true).isEmpty())
    }

    @Test
    fun `normalize removes half and full width spaces`() {
        assertEquals("cctv1", AutoSourceMatcher.normalizeName(" CCTV 1 "))
        assertEquals("cctv1", AutoSourceMatcher.normalizeName("CCTV\u30001"))
    }

    @Test
    fun `empty input returns empty map`() {
        assertTrue(AutoSourceMatcher.match(emptyList(), listOf(c(1, "a", "u")), true).isEmpty())
        assertTrue(AutoSourceMatcher.match(listOf(c(1, "a", "u")), emptyList(), true).isEmpty())
    }
}
