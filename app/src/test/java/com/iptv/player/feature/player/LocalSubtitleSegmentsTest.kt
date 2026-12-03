package com.iptv.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalSubtitleSegmentsTest {

    @Test
    fun splitsChineseSentencesByPunctuation() {
        assertEquals(
            listOf("你好，", "欢迎。", "今天天气不错！"),
            LocalSubtitleSegments.split("你好，欢迎。今天天气不错！")
        )
    }

    @Test
    fun keepsOneSentenceWhenNoPunctuation() {
        assertEquals(listOf("你好欢迎"), LocalSubtitleSegments.split("你好欢迎"))
    }

    @Test
    fun latestReturnsOnlyCurrentSentence() {
        assertEquals("欢迎。", LocalSubtitleSegments.latest("你好，欢迎。"))
        assertEquals("正在说", LocalSubtitleSegments.latest("你好，正在说"))
    }

    @Test
    fun displayRemovesTrailingComma() {
        assertEquals("你好", LocalSubtitleSegments.display("你好，"))
        assertEquals("你好！", LocalSubtitleSegments.display("你好！"))
    }

    @Test
    fun blankTextProducesNothing() {
        assertEquals(emptyList<String>(), LocalSubtitleSegments.split("  "))
        assertEquals("", LocalSubtitleSegments.latest(""))
    }
}
