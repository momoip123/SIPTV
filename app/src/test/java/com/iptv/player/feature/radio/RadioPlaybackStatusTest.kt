package com.iptv.player.feature.radio

import org.junit.Assert.assertEquals
import org.junit.Test

/** 收音机播放阶段折算：界面文案与按钮只依赖这一层 */
class RadioPlaybackStatusTest {

    private fun phase(isPlaying: Boolean, state: Int, hasError: Boolean = false) =
        RadioPlaybackStatus.phase(isPlaying, state, hasError)

    @Test
    fun `error wins over every state`() {
        assertEquals(
            RadioPlaybackPhase.ERROR,
            phase(isPlaying = true, state = RadioPlaybackStatus.STATE_READY, hasError = true)
        )
        assertEquals(
            RadioPlaybackPhase.ERROR,
            phase(isPlaying = false, state = RadioPlaybackStatus.STATE_IDLE, hasError = true)
        )
    }

    @Test
    fun `buffering shows even when isPlaying is still true`() {
        assertEquals(
            RadioPlaybackPhase.BUFFERING,
            phase(isPlaying = true, state = RadioPlaybackStatus.STATE_BUFFERING)
        )
    }

    @Test
    fun `ready plus playing is playing`() {
        assertEquals(
            RadioPlaybackPhase.PLAYING,
            phase(isPlaying = true, state = RadioPlaybackStatus.STATE_READY)
        )
    }

    @Test
    fun `ready without playback is paused`() {
        assertEquals(
            RadioPlaybackPhase.PAUSED,
            phase(isPlaying = false, state = RadioPlaybackStatus.STATE_READY)
        )
    }

    @Test
    fun `idle and ended are idle`() {
        assertEquals(
            RadioPlaybackPhase.IDLE,
            phase(isPlaying = false, state = RadioPlaybackStatus.STATE_IDLE)
        )
        assertEquals(
            RadioPlaybackPhase.IDLE,
            phase(isPlaying = false, state = RadioPlaybackStatus.STATE_ENDED)
        )
    }
}
