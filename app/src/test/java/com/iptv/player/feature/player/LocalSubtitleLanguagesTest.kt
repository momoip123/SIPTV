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
    fun chineseSourceShowsEnglishBelow() {
        assertEquals(listOf("en"), LocalSubtitleLanguages.targetsFor("zh", "en"))
    }

    @Test
    fun englishSourceShowsJapaneseBelow() {
        assertEquals(listOf("ja"), LocalSubtitleLanguages.targetsFor("en", "ja"))
    }

    @Test
    fun sameSourceAndTargetSkipsTranslation() {
        assertEquals(emptyList<String>(), LocalSubtitleLanguages.targetsFor("zh", "zh"))
        assertEquals(emptyList<String>(), LocalSubtitleLanguages.targetsFor("en", "en"))
    }

    @Test
    fun unsupportedTargetIsIgnored() {
        assertEquals(emptyList<String>(), LocalSubtitleLanguages.targetsFor("zh", "xx"))
    }

    @Test
    fun displayNamesCoverConfiguredLanguages() {
        assertEquals("中文", LocalSubtitleLanguages.displayName("zh"))
        assertEquals("英文", LocalSubtitleLanguages.displayName("en"))
        assertEquals("日文", LocalSubtitleLanguages.displayName("ja"))
    }

    @Test
    fun senseVoiceFixedSourceLanguage() {
        assertEquals("zh", LocalSubtitleLanguages.senseVoiceLanguage("zh"))
        assertEquals("en", LocalSubtitleLanguages.senseVoiceLanguage("en"))
        assertEquals("auto", LocalSubtitleLanguages.senseVoiceLanguage("auto"))
    }
}
