package com.iptv.player.feature.radio

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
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
    val phase: RadioPlaybackPhase = RadioPlaybackPhase.IDLE,
    val error: String? = null
) {
    val isPlaying: Boolean get() = phase == RadioPlaybackPhase.PLAYING
    val isBuffering: Boolean get() = phase == RadioPlaybackPhase.BUFFERING
}

/**
 * 收音机播放页的「遥控器」：真正的播放器在 [RadioPlaybackService] 里，
 * 这里通过 MediaController 连上去下发播放指令、同步状态，页面退出后声音继续。
 */
class RadioPlayerViewModel(
    container: AppContainer,
    private val channelId: Long
) : ViewModel() {

    private val appContext = container.context
    private val channelRepository = container.channelRepository

    private val _state = MutableStateFlow(RadioPlayerState())
    val state: StateFlow<RadioPlayerState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private var streamUrl: String? = null
    private var channelLoaded = false

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromController()
        }
    }

    init {
        connectController()
        viewModelScope.launch { loadChannel() }
    }

    private fun connectController() {
        val token = SessionToken(
            appContext,
            ComponentName(appContext, RadioPlaybackService::class.java)
        )
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener({
            val connected = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = connected
            connected.addListener(listener)
            syncFromController()
            if (channelLoaded) startPlaybackIfNeeded()
        }, ContextCompat.getMainExecutor(appContext))
    }

    private suspend fun loadChannel() {
        val channel = withContext(Dispatchers.IO) {
            runCatching { channelRepository.getChannel(channelId) }.getOrNull()
        }
        if (channel == null) {
            _state.update {
                it.copy(phase = RadioPlaybackPhase.ERROR, error = "频道已不存在，请重新选择")
            }
            return
        }
        val url = channel.lines.firstOrNull()?.url?.takeIf { it.isNotBlank() }
            ?: channel.streamUrl.takeIf { it.isNotBlank() }
        _state.update { it.copy(name = channel.name, logoUrl = channel.logoUrl) }
        if (url == null) {
            _state.update {
                it.copy(phase = RadioPlaybackPhase.ERROR, error = "该电台没有可播放的地址")
            }
            return
        }
        streamUrl = url
        channelLoaded = true
        startPlaybackIfNeeded()
    }

    /** 同一个台已经在服务里播着，就只把界面接上去，不打断重新缓冲 */
    private fun startPlaybackIfNeeded() {
        val c = controller ?: return
        val url = streamUrl ?: return
        val playingSame = c.currentMediaItem?.mediaId == channelId.toString() &&
            c.playbackState != Player.STATE_IDLE
        if (playingSame) {
            c.play()
            syncFromController()
            return
        }
        c.setMediaItem(buildMediaItem(url))
        c.prepare()
        c.play()
    }

    private fun buildMediaItem(url: String): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(_state.value.name.ifBlank { "收音机" })
            .setArtist("SIPTV 收音机")
            .apply {
                _state.value.logoUrl?.takeIf { it.isNotBlank() }?.let {
                    setArtworkUri(Uri.parse(it))
                }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(channelId.toString())
            .setUri(url)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun syncFromController() {
        val c = controller ?: return
        val hasError = c.playerError != null
        _state.update {
            it.copy(
                phase = RadioPlaybackStatus.phase(c.isPlaying, c.playbackState, hasError),
                error = if (hasError) c.playerError?.errorCodeName else null
            )
        }
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.playerError != null) {
            retry()
            return
        }
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_IDLE) {
                c.prepare()
            }
            c.play()
        }
    }

    fun retry() {
        val c = controller ?: return
        val url = streamUrl ?: return
        c.setMediaItem(buildMediaItem(url))
        c.prepare()
        c.play()
    }

    /** 停止播音并收掉通知（页面右上角「停止」） */
    fun stopPlayback() {
        controller?.let {
            it.stop()
            it.clearMediaItems()
        }
        _state.update { it.copy(phase = RadioPlaybackPhase.IDLE) }
        appContext.stopService(Intent(appContext, RadioPlaybackService::class.java))
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onCleared()
    }
}
