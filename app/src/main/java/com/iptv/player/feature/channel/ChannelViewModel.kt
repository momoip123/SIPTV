package com.iptv.player.feature.channel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.data.local.SettingsDataStore
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelSort
import com.iptv.player.domain.model.ChannelTab
import com.iptv.player.domain.model.FavoriteItem
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.domain.model.PlaybackRecord
import com.iptv.player.domain.repository.ChannelRepository
import com.iptv.player.domain.repository.EpgRepository
import com.iptv.player.domain.repository.SourceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChannelUiState(
    val sources: List<LiveSource> = emptyList(),
    val selectedSource: LiveSource? = null,
    val channels: List<Channel> = emptyList(),
    val visibleChannels: List<Channel> = emptyList(),
    val groups: List<String> = emptyList(),
    val favorites: List<FavoriteItem> = emptyList(),
    val recent: List<PlaybackRecord> = emptyList(),
    val query: String = "",
    val searchActive: Boolean = false,
    val tab: ChannelTab = ChannelTab.ALL,
    val selectedGroup: String? = null,
    val sort: ChannelSort = ChannelSort.DEFAULT,
    val isLoading: Boolean = true
) {
    val hasSources: Boolean get() = sources.isNotEmpty()
}

private data class Filters(
    val query: String = "",
    val searchActive: Boolean = false,
    val tab: ChannelTab = ChannelTab.ALL,
    val group: String? = null
)

class ChannelViewModel(
    private val channelRepository: ChannelRepository,
    private val sourceRepository: SourceRepository,
    private val settings: SettingsDataStore,
    private val epgRepository: EpgRepository
) : ViewModel() {

    private val filters = MutableStateFlow(Filters())

    private val rawData = combine(
        sourceRepository.observeSources(),
        channelRepository.observeChannels(),
        settings.selectedSourceId,
        settings.appPreferences
    ) { sources, channels, selectedId, prefs ->
        val selected = sources.firstOrNull { it.id == selectedId }
            ?: sources.firstOrNull { it.isDefault }
            ?: sources.firstOrNull()
        RawData(
            sources = sources,
            channels = channels,
            selectedSource = selected,
            sort = prefs.channelSort
        )
    }

    private val favorites = channelRepository.observeFavorites()
    private val recent = channelRepository.observeRecent(30)

    val uiState: StateFlow<ChannelUiState> = combine(
        rawData, filters, favorites, recent
    ) { raw, filter, favoriteList, recentList ->
        val sourceChannels = raw.channels
            .filter { channel -> raw.selectedSource == null || channel.sourceId == raw.selectedSource.id }

        val groups = sourceChannels.mapNotNull { it.groupName }.distinct()

        val filtered = sourceChannels
            .filter { channel ->
                val matchesTab = when (filter.tab) {
                    ChannelTab.FAVORITE -> channel.isFavorite
                    ChannelTab.RECENT -> recentList.any { it.channelId == channel.id }
                    ChannelTab.ALL -> true
                }
                val matchesGroup = filter.group == null || channel.groupName == filter.group
                val matchesQuery = filter.query.isBlank() ||
                    channel.name.contains(filter.query, ignoreCase = true) ||
                    (channel.groupName?.contains(filter.query, ignoreCase = true) == true)
                matchesTab && matchesGroup && matchesQuery
            }

        val sorted = when (raw.sort) {
            ChannelSort.NAME -> filtered.sortedBy { it.name }
            ChannelSort.GROUP -> filtered.sortedWith(
                compareBy({ it.groupName.orEmpty() }, { it.name })
            )
            ChannelSort.RECENT -> filtered.sortedByDescending { channel ->
                recentList.firstOrNull { it.channelId == channel.id }?.lastWatchedAt ?: 0L
            }
            ChannelSort.DEFAULT -> filtered
        }

        ChannelUiState(
            sources = raw.sources,
            selectedSource = raw.selectedSource,
            channels = sourceChannels,
            visibleChannels = sorted,
            groups = groups,
            favorites = favoriteList,
            recent = recentList,
            query = filter.query,
            searchActive = filter.searchActive,
            tab = filter.tab,
            selectedGroup = filter.group,
            sort = raw.sort,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChannelUiState()
    )

    fun onQueryChange(value: String) {
        filters.value = filters.value.copy(query = value)
    }

    fun toggleSearch() {
        val current = filters.value
        filters.value = current.copy(
            searchActive = !current.searchActive,
            query = if (current.searchActive) "" else current.query
        )
    }

    fun onTabChange(tab: ChannelTab) {
        filters.value = filters.value.copy(tab = tab, group = null)
    }

    fun onGroupSelect(group: String?) {
        filters.value = filters.value.copy(group = group)
    }

    fun onSortChange(sort: ChannelSort) {
        viewModelScope.launch { settings.setChannelSort(sort) }
    }

    fun onSourceSelect(sourceId: Long) {
        viewModelScope.launch { settings.setSelectedSourceId(sourceId) }
    }

    fun toggleFavorite(channelId: Long) {
        viewModelScope.launch { channelRepository.toggleFavorite(channelId) }
    }

    fun onChannelOpened(channel: Channel) {
        viewModelScope.launch {
            channelRepository.recordPlayback(channel, 0)
            // 记录频道使用的 EPG 源，播放器页可直接使用
            epgRepository.resolveEpgSourceId(channel.sourceId)
        }
    }

    private data class RawData(
        val sources: List<LiveSource>,
        val channels: List<Channel>,
        val selectedSource: LiveSource?,
        val sort: ChannelSort
    )
}
