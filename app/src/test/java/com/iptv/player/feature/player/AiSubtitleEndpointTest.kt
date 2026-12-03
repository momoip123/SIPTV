package com.iptv.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSubtitleEndpointTest {

    @Test
    fun endpointResolvesRelativePath() {
        assertEquals(
            "https://api.openai.com/v1/audio/transcriptions",
            resolveAiEndpoint("https://api.openai.com/v1/", "/audio/transcriptions")
        )
    }

    @Test
    fun endpointKeepsAbsolutePath() {
        val full = "https://example.com/custom/asr"
        assertEquals(full, resolveAiEndpoint("https://example.com", full))
    }

    @Test
    fun languageNameHandlesTraditionalChinese() {
        assertEquals("Traditional Chinese", aiLanguageName("zh-TW"))
        assertEquals("Simplified Chinese", aiLanguageName("zh-CN"))
        assertEquals("English", aiLanguageName("en"))
    }

    @Test
    fun wavHeaderMatchesPcmLength() {
        val pcm = ByteArray(320) { it.toByte() }
        val wav = pcm16ToWav(pcm, 16_000, 1)
        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
        assertTrue(wav[44] == pcm[0])
    }
}
