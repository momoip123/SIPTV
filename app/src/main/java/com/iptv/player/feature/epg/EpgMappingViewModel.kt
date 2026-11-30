package com.iptv.player.feature.epg

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.EpgChannel
import com.iptv.player.domain.model.EpgSource
import com.iptv.player.domain.repository.ChannelRepository
import com.iptv.player.domain.repository.EpgRepository
import com.iptv.player.domain.repository.SourceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EpgMappingUiState(
    val channels: List<Channel> = emptyList(),
    val visibleChannels: List<Channel> = emptyList(),
    val epgSources: List<EpgSource> = emptyList(),
    val epgChannels: List<EpgChannel> = emptyList(),
    val query: String = "",
    val selectedEpgSourceId: Long? = null,
    val mappings: Map<Long, String?> = emptyMap()
)

@OptIn(ExperimentalCoroutinesApi::class)
class EpgMappingViewModel(
    private val channelRepository: ChannelRepository,
    private val epgRepository: EpgRepository,
    private val sourceRepository: SourceRepository
) : ViewModel() {

    private val sourceId = MutableStateFlow<Long?>(null)
    private val selectedEpgSourceId = MutableStateFlow<Long?>(null)
    private val query = MutableStateFlow("")
    private val overrides = MutableStateFlow<Map<Long, String?>>(emptyMap())

    private val channelsFlow = sourceId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else channelRepository.observeChannelsBySource(id)
    }

    private val epgChannelsFlow = selectedEpgSourceId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else epgRepository.observeEpgChannels(id)
    }

    val selectedEpgSource: StateFlow<Long?> = selectedEpgSourceId

    val uiState: StateFlow<EpgMappingUiState> = combine(
        channelsFlow,
        epgRepository.observeSources(),
        epgChannelsFlow,
        combine(query, overrides) { q, ov -> q to ov }
    ) { channels, epgSources, epgChannels, (q, ov) ->
        val filtered = channels.filter { channel ->
            q.isBlank() || channel.name.contains(q, ignoreCase = true)
        }
        EpgMappingUiState(
            channels = channels,
            visibleChannels = filtered,
            epgSources = epgSources,
            epgChannels = epgChannels,
            query = q,
            selectedEpgSourceId = selectedEpgSourceId.value,
            mappings = channels.associate { channel ->
                channel.id to (ov[channel.id] ?: channel.epgChannelId ?: channel.tvgId)
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EpgMappingUiState()
    )

    fun setSource(id: Long) {
        if (sourceId.value == id) return
        sourceId.value = id
        viewModelScope.launch {
            val source = sourceRepository.getSource(id)
            val epg = epgRepository.resolveEpgSourceId(id)
            selectedEpgSourceId.value = source?.epgSourceId?.takeIf { it > 0 } ?: epg
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun selectEpgSource(id: Long?) {
        selectedEpgSourceId.value = id
    }

    fun mapChannel(channelId: Long, epgChannelId: String?) {
        viewModelScope.launch {
            channelRepository.setEpgChannelId(channelId, epgChannelId)
            overrides.value = overrides.value + (channelId to epgChannelId)
        }
    }

    /**
     * 自动映射：优先使用 M3U 的 tvg-id 与 XMLTV channel id 精确匹配，
     * 其次用 EPG 频道显示名称与频道名称匹配。
     */
    fun autoMap() {
        val state = uiState.value
        if (state.epgChannels.isEmpty()) return
        val byId = state.epgChannels.associateBy { it.channelId }
        val byName = state.epgChannels.associateBy { it.displayName.trim().lowercase() }
        viewModelScope.launch {
            val newOverrides = mutableMapOf<Long, String?>()
            state.channels.forEach { channel ->
                val tvgId = channel.tvgId
                val match = (tvgId?.let { byId[it] })
                    ?: byId[channel.name]
                    ?: byName[channel.name.trim().lowercase()]
                if (match != null) {
                    channelRepository.setEpgChannelId(channel.id, match.channelId)
                    newOverrides[channel.id] = match.channelId
                }
            }
            overrides.value = overrides.value + newOverrides
        }
    }
}
