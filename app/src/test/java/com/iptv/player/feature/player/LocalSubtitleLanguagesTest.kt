package com.iptv.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalSubtitleLanguagesTest {

    @Test
    fun senseVoiceLanguageTagsAreNormalized() {
        assertEquals("zh", LocalSubtitleLanguages.normalize("<|zh|>"))
        assertEquals("en", LocalSubtitleLanguages.normalize("<|en|>"))
        assertEquals("ja", LocalSubtitleLanguages.normalize("<|ja|>"))
        assertEquals("yue", LocalSubtitleLanguages.normalize("yue"))
        assertEquals("zh", LocalSubtitleLanguages.normalize(null))
    }

    @Test
    fun chineseSourceSkipsChineseTranslation() {
        assertEquals(
            listOf("en", "ja"),
            LocalSubtitleLanguages.targetsFor("zh", listOf("zh", "en", "ja"))
        )
    }

    @Test
    fun englishSourceSkipsEnglishTranslation() {
        assertEquals(
            listOf("zh", "ja"),
            LocalSubtitleLanguages.targetsFor("en", listOf("zh", "en", "ja"))
        )
    }

    @Test
    fun japaneseSourceSkipsJapaneseTranslation() {
        assertEquals(
            listOf("zh", "en"),
            LocalSubtitleLanguages.targetsFor("ja", listOf("zh", "en", "ja"))
        )
    }

    @Test
    fun duplicateAndUnsupportedTargetsAreIgnored() {
        assertEquals(
            listOf("en", "ja"),
            LocalSubtitleLanguages.targetsFor("zh", listOf("zh", "en", "en", "ja", "xx"))
        )
    }
}
