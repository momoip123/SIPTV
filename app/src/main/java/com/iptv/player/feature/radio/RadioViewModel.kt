package com.iptv.player.feature.radio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.SourceType
import com.iptv.player.domain.repository.ChannelRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** 收音机页状态：只放 RADIO 类型源下的频道 */
data class RadioUiState(
    val channels: List<Channel> = emptyList(),
    val loading: Boolean = true
)

/**
 * 收音机页数据：按节目源类型过滤，普通 IPTV 源里的电视频道不会混进来。
 */
class RadioViewModel(
    channelRepository: ChannelRepository
) : ViewModel() {

    val uiState: StateFlow<RadioUiState> = channelRepository
        .observeChannelsByType(SourceType.RADIO)
        .map { RadioUiState(channels = it, loading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RadioUiState()
        )
}
