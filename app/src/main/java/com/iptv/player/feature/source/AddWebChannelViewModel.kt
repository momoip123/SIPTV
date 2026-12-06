package com.iptv.player.feature.source

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.domain.repository.SourceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 添加网页频道：只填名称和网页地址，落库成一条「只有一个频道」的直播源。
 * 播放时由 [com.iptv.player.feature.web.WebPlayerActivity] 打开页面并接管画面。
 */
class AddWebChannelViewModel(
    private val repository: SourceRepository
) : ViewModel() {

    data class UiState(
        val name: String = "",
        val url: String = "",
        val saving: Boolean = false,
        val urlError: Boolean = false,
        val saved: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) {
        _uiState.value = _uiState.value.copy(name = value)
    }

    fun onUrlChange(value: String) {
        _uiState.value = _uiState.value.copy(url = value, urlError = false)
    }

    fun save() {
        val state = _uiState.value
        if (state.saving) return
        val url = state.url.trim()
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            _uiState.value = state.copy(urlError = true)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(saving = true, urlError = false)
            val result = runCatching { repository.addWebChannel(state.name, url) }
            _uiState.value = if (result.isSuccess) {
                _uiState.value.copy(saving = false, saved = true)
            } else {
                _uiState.value.copy(saving = false, urlError = true)
            }
        }
    }
}
