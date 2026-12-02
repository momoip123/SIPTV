package com.iptv.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoTrackMatchTest {

    private fun candidate(id: String, width: Int, height: Int) =
        VideoTrackMatch.Candidate(id, width, height)

    @Test
    fun `actual 720p overrides stale 1080p selection`() {
        val result = VideoTrackMatch.bestId(
            currentId = "1080",
            candidates = listOf(
                candidate("1080", 1920, 1080),
                candidate("720", 1280, 720)
            ),
            videoWidth = 1280,
            videoHeight = 720
        )
        assertEquals("720", result)
    }

    @Test
    fun `keeps selected id when it matches actual size`() {
        val result = VideoTrackMatch.bestId(
            currentId = "720",
            candidates = listOf(
                candidate("1080", 1920, 1080),
                candidate("720", 1280, 720)
            ),
            videoWidth = 1280,
            videoHeight = 720
        )
        assertEquals("720", result)
    }

    @Test
    fun `allows small crop difference`() {
        val result = VideoTrackMatch.bestId(
            currentId = "1080",
            candidates = listOf(candidate("1080", 1920, 1088)),
            videoWidth = 1920,
            videoHeight = 1080
        )
        assertEquals("1080", result)
    }

    @Test
    fun `keeps current id when video size unknown`() {
        val result = VideoTrackMatch.bestId(
            currentId = "1080",
            candidates = listOf(candidate("720", 1280, 720)),
            videoWidth = 0,
            videoHeight = 0
        )
        assertEquals("1080", result)
    }

    @Test
    fun `keeps current id when no candidate matches`() {
        val result = VideoTrackMatch.bestId(
            currentId = "1080",
            candidates = listOf(candidate("1080", 1920, 1080)),
            videoWidth = 640,
            videoHeight = 360
        )
        assertEquals("1080", result)
    }
}
