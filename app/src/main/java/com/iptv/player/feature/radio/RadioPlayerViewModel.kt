package com.iptv.player.feature.radio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.iptv.player.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 收音机播放页状态 */
data class RadioPlayerState(
    val name: String = "",
    val logoUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val error: String? = null
)

/**
 * 纯音频电台播放：和普通播放页不同，没有视频轨、没有节目单，
 * 只负责拿到流地址、用 ExoPlayer 出声，并把播放/缓冲/错误状态抛给界面。
 */
class RadioPlayerViewModel(
    container: AppContainer,
    private val channelId: Long
) : ViewModel() {

    private val appContext = container.context
    private val channelRepository = container.channelRepository

    private val _state = MutableStateFlow(RadioPlayerState())
    val state: StateFlow<RadioPlayerState> = _state.asStateFlow()

    private var player: ExoPlayer? = null
    private var streamUrl: String? = null

    init {
        viewModelScope.launch {
            val channel = withContext(Dispatchers.IO) {
                runCatching { channelRepository.getChannel(channelId) }.getOrNull()
            }
            if (channel == null) {
                _state.update {
                    it.copy(isBuffering = false, error = "频道已不存在，请重新选择")
                }
                return@launch
            }
            val url = channel.lines.firstOrNull()?.url?.takeIf { it.isNotBlank() }
                ?: channel.streamUrl.takeIf { it.isNotBlank() }
            _state.update {
                it.copy(name = channel.name, logoUrl = channel.logoUrl)
            }
            if (url == null) {
                _state.update { it.copy(isBuffering = false, error = "该电台没有可播放的地址") }
                return@launch
            }
            streamUrl = url
            prepare(url)
        }
    }

    private fun prepare(url: String) {
        releasePlayer()
        val exo = ExoPlayer.Builder(appContext).build()
        exo.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            /* handleAudioFocus = */ true
        )
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _state.update {
                    it.copy(
                        isBuffering = playbackState == Player.STATE_BUFFERING,
                        error = if (playbackState == Player.STATE_READY) null else it.error
                    )
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        error = error.errorCodeName
                    )
                }
            }
        })
        exo.setMediaItem(MediaItem.fromUri(url))
        exo.prepare()
        exo.playWhenReady = true
        player = exo
        _state.update { it.copy(isBuffering = true, error = null) }
    }

    fun togglePlayPause() {
        val exo = player
        if (exo == null) {
            retry()
            return
        }
        if (exo.isPlaying) {
            exo.pause()
        } else {
            if (exo.playbackState == Player.STATE_IDLE) {
                retry()
            } else {
                exo.play()
            }
        }
    }

    fun pause() {
        player?.pause()
    }

    fun retry() {
        val url = streamUrl ?: return
        prepare(url)
    }

    private fun releasePlayer() {
        player?.let { exo ->
            runCatching {
                exo.stop()
                exo.release()
            }
        }
        player = null
    }

    override fun onCleared() {
        releasePlayer()
        super.onCleared()
    }
}
