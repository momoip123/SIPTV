package com.iptv.player.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.BuildConfig
import com.iptv.player.data.local.SettingsDataStore
import com.iptv.player.domain.model.AppPreferences
import com.iptv.player.domain.model.ChannelLayout
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.domain.model.AiSubtitleConfig
import com.iptv.player.domain.model.FavoriteItem
import com.iptv.player.domain.model.PlaybackRecord
import com.iptv.player.domain.repository.ChannelRepository
import com.iptv.player.domain.repository.SourceRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ProfileUiState(
    val preferences: AppPreferences = AppPreferences(),
    val sourceCount: Int = 0,
    val channelCount: Int = 0,
    val favoriteCount: Int = 0,
    val historyCount: Int = 0,
    val favorites: List<FavoriteItem> = emptyList(),
    val history: List<PlaybackRecord> = emptyList(),
    val versionName: String = BuildConfig.VERSION_NAME,
    val versionCode: Int = BuildConfig.VERSION_CODE
)

sealed interface ProfileEvent {
    data object HistoryCleared : ProfileEvent
    data object UpdateUnavailable : ProfileEvent
}

class ProfileViewModel(
    private val sourceRepository: SourceRepository,
    private val channelRepository: ChannelRepository,
    private val settings: SettingsDataStore
) : ViewModel() {

    private val _events = MutableSharedFlow<ProfileEvent>()
    val events: SharedFlow<ProfileEvent> = _events.asSharedFlow()

    val uiState: StateFlow<ProfileUiState> = combine(
        sourceRepository.observeSources(),
        channelRepository.observeChannelCount(),
        channelRepository.observeFavoriteCount(),
        channelRepository.observeHistoryCount(),
        settings.appPreferences
    ) { sources, channels, favorites, history, prefs ->
        ProfileUiState(
            preferences = prefs,
            sourceCount = sources.size,
            channelCount = channels,
            favoriteCount = favorites,
            historyCount = history
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState()
    )

    val decoderMode: StateFlow<DecoderMode> = settings.playerSettings
        .map { it.decoderMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DecoderMode.HARDWARE)

    val favorites: StateFlow<List<FavoriteItem>> = channelRepository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<PlaybackRecord>> = channelRepository.observeRecent(100)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setLanguage(tag: String) {
        viewModelScope.launch { settings.setAppLanguage(tag) }
    }

    fun setChannelLayout(layout: ChannelLayout) {
        viewModelScope.launch { settings.setChannelLayout(layout) }
    }

    /** 硬件/软件解码切换；下次打开播放页时生效。 */
    fun setDecoderMode(mode: DecoderMode) {
        viewModelScope.launch { settings.setDecoderMode(mode) }
    }

    private val weatherApiMutex = Mutex()

    fun saveWeatherApi(index: Int?, url: String) {
        val normalized = url.trim()
        if (normalized.isEmpty()) return
        viewModelScope.launch {
            weatherApiMutex.withLock {
                val current = settings.appPreferences.first().weatherApiUrls.toMutableList()
                when {
                    index == null -> if (normalized !in current) current.add(normalized)
                    index in current.indices -> current[index] = normalized
                    else -> return@withLock
                }
                settings.setWeatherApiUrls(current)
            }
        }
    }

    fun deleteWeatherApi(index: Int) {
        viewModelScope.launch {
            weatherApiMutex.withLock {
                val current = settings.appPreferences.first().weatherApiUrls.toMutableList()
                if (index !in current.indices) return@withLock
                current.removeAt(index)
                settings.setWeatherApiUrls(current)
            }
        }
    }

    fun saveAiSubtitleConfig(config: AiSubtitleConfig) {
        viewModelScope.launch { settings.setAiSubtitleConfig(config) }
    }

    /** 收藏页取消收藏；与频道页共用同一切换逻辑，避免两处行为不一致。 */
    fun toggleFavorite(channelId: Long) {
        viewModelScope.launch { channelRepository.toggleFavorite(channelId) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            channelRepository.clearHistory()
            _events.emit(ProfileEvent.HistoryCleared)
        }
    }

    fun checkUpdate() {
        viewModelScope.launch { _events.emit(ProfileEvent.UpdateUnavailable) }
    }
}
