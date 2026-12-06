package com.iptv.player.feature.config

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.data.local.SettingsDataStore
import com.iptv.player.domain.model.AspectRatioMode
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.domain.model.EpgSource
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.domain.model.PlayerSettings
import com.iptv.player.domain.model.SourceType
import com.iptv.player.domain.model.SubtitleStyle
import com.iptv.player.domain.repository.ChannelRepository
import com.iptv.player.domain.repository.EpgRepository
import com.iptv.player.domain.repository.ImportResult
import com.iptv.player.domain.repository.SourceRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

sealed interface LatencyState {
    data class Success(val millis: Long) : LatencyState
    data object Timeout : LatencyState
    data object Testing : LatencyState
}

data class ConfigUiState(
    val sources: List<LiveSource> = emptyList(),
    val epgSources: List<EpgSource> = emptyList(),
    val playerSettings: PlayerSettings = PlayerSettings(),
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    val busySourceId: Long? = null,
    val busyEpgId: Long? = null,
    /** 频道源测速结果，key 为源 id */
    val channelLatency: Map<Long, LatencyState> = emptyMap(),
    /** 节目单源测速结果，key 为源 id */
    val epgLatency: Map<Long, LatencyState> = emptyMap(),
    /** 节目单导入进度，key 为源 id，value 为 0..100 的百分比 */
    val epgProgress: Map<Long, Int> = emptyMap()
)

sealed interface ConfigEvent {
    data object SourceRefreshNeedUrl : ConfigEvent
    data class SourceRefreshed(val channels: Int) : ConfigEvent
    data class SourceRefreshFailed(val reason: String) : ConfigEvent
    data class EpgUpdated(val channels: Int, val programs: Int) : ConfigEvent
    data class EpgFailed(val reason: String) : ConfigEvent
    data object Duplicate : ConfigEvent
    data class Failure(val reason: String) : ConfigEvent
    data class SourceDeleted(val name: String) : ConfigEvent
    data class SourceUpdated(val name: String, val channels: Int) : ConfigEvent
}

private fun <T> reorderById(list: List<T>, order: List<Long>?, id: (T) -> Long): List<T> {
    if (order == null || order.size != list.size) return list
    val byId = list.associateBy(id)
    val reordered = order.mapNotNull(byId::get)
    return if (reordered.size == list.size) reordered else list
}

class ConfigViewModel(
    private val sourceRepository: SourceRepository,
    private val epgRepository: EpgRepository,
    private val channelRepository: ChannelRepository,
    private val settings: SettingsDataStore
) : ViewModel() {

    private val _events = MutableSharedFlow<ConfigEvent>()
    val events: SharedFlow<ConfigEvent> = _events.asSharedFlow()

    private val busy = kotlinx.coroutines.flow.MutableStateFlow(BusyState())

    private data class BusyState(
        val sourceId: Long? = null,
        val epgId: Long? = null,
        val latency: Map<String, LatencyState> = emptyMap(),
        val epgProgress: Map<Long, Int> = emptyMap()
    )

    /** 排序后的乐观顺序：松手立刻按新顺序重组，等 Room 推送同序数据后再释放，避免先弹回原位再跳过去 */
    private val pendingSourceOrder = kotlinx.coroutines.flow.MutableStateFlow<List<Long>?>(null)
    private val pendingEpgOrder = kotlinx.coroutines.flow.MutableStateFlow<List<Long>?>(null)

    private val orderedSources = sourceRepository.observeSources()
        .onEach { list ->
            val order = pendingSourceOrder.value
            if (order != null && list.map { it.id } == order) {
                pendingSourceOrder.value = null
            }
        }
        .combine(pendingSourceOrder) { list, order -> reorderById(list, order) { it.id } }

    private val orderedEpgSources = epgRepository.observeSources()
        .onEach { list ->
            val order = pendingEpgOrder.value
            if (order != null && list.map { it.id } == order) {
                pendingEpgOrder.value = null
            }
        }
        .combine(pendingEpgOrder) { list, order -> reorderById(list, order) { it.id } }

    val uiState: StateFlow<ConfigUiState> = combine(
        orderedSources,
        orderedEpgSources,
        settings.playerSettings,
        settings.subtitleStyle,
        busy
    ) { sources, epgSources, playerSettings, subtitleStyle, busyState ->
        ConfigUiState(
            sources = sources,
            epgSources = epgSources,
            playerSettings = playerSettings,
            subtitleStyle = subtitleStyle,
            busySourceId = busyState.sourceId,
            busyEpgId = busyState.epgId,
            channelLatency = busyState.latency
                .filterKeys { it.startsWith("channel:") }
                .mapKeys { it.key.removePrefix("channel:").toLong() },
            epgLatency = busyState.latency
                .filterKeys { it.startsWith("epg:") }
                .mapKeys { it.key.removePrefix("epg:").toLong() },
            epgProgress = busyState.epgProgress
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ConfigUiState()
    )

    // ===== 测速 =====

    private val latencyClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(false)
        .build()

    /** 全部网络源的自动测速：频道源与节目单源并行，互不阻塞。由配置页按可见生命周期反复调用 */
    suspend fun measureAll() {
        val channels = sourceRepository.observeSources().first()
            .filter { it.type == SourceType.URL && it.url?.startsWith("http") == true }
        val epgs = epgRepository.observeSources().first()
            .filter { it.url.startsWith("http", ignoreCase = true) }
        coroutineScope {
            channels.forEach { source ->
                launch { measureAndStore("channel:${source.id}", source.url) }
            }
            epgs.forEach { source ->
                launch { measureAndStore("epg:${source.id}", source.url) }
            }
        }
    }

    private suspend fun measureAndStore(key: String, url: String?) {
        if (url.isNullOrBlank() || !url.startsWith("http", ignoreCase = true)) return
        // 首次测才显示进度；已有结果时后台静默刷新，避免数字周期性闪成转圈
        busy.update { current ->
            if (current.latency.containsKey(key)) current
            else current.copy(latency = current.latency + (key to LatencyState.Testing))
        }
        val state = withContext(Dispatchers.IO) { measure(url) }
        busy.update { current ->
            current.copy(latency = current.latency + (key to state))
        }
    }

    private fun measure(url: String): LatencyState {
        val start = System.currentTimeMillis()
        return try {
            var response = latencyClient.newCall(
                Request.Builder().url(url).head().build()
            ).execute()
            if (response.code == 405 || response.code == 501 || response.code == 403) {
                response.close()
                response = latencyClient.newCall(
                    Request.Builder().url(url).header("Range", "bytes=0-0").get().build()
                ).execute()
            }
            val elapsed = System.currentTimeMillis() - start
            val ok = response.isSuccessful || response.code in 300..399
            response.close()
            if (ok) LatencyState.Success(elapsed) else LatencyState.Timeout
        } catch (_: Exception) {
            LatencyState.Timeout
        }
    }

    /** 手动刷新时顺带重新测一次延迟 */
    private fun refreshLatency(key: String, url: String?) {
        viewModelScope.launch { measureAndStore(key, url) }
    }

    // ===== 节目源 =====

    fun refreshSource(source: LiveSource) {
        viewModelScope.launch {
            busy.value = busy.value.copy(sourceId = source.id)
            refreshLatency("channel:${source.id}", source.url)
            when (val result = sourceRepository.refreshSource(source.id)) {
                is ImportResult.Success -> _events.emit(ConfigEvent.SourceRefreshed(result.channelCount))
                is ImportResult.Duplicate -> _events.emit(ConfigEvent.Duplicate)
                is ImportResult.Failure -> {
                    if (result.message.contains("链接") || result.message.contains("本地内容")) {
                        _events.emit(ConfigEvent.SourceRefreshNeedUrl)
                    } else {
                        _events.emit(ConfigEvent.SourceRefreshFailed(result.message))
                    }
                }
            }
            busy.value = busy.value.copy(sourceId = null)
        }
    }

    /** 编辑已导入的节目源：名称必填，链接/内容按类型可选（为 null 表示沿用原内容） */
    fun updateSource(
        source: LiveSource,
        name: String,
        url: String?,
        content: String?,
        fileName: String? = null
    ) {
        viewModelScope.launch {
            busy.value = busy.value.copy(sourceId = source.id)
            when (val result = sourceRepository.updateSource(source.id, name, url, content, fileName)) {
                is ImportResult.Success ->
                    _events.emit(ConfigEvent.SourceUpdated(name.trim(), result.channelCount))
                is ImportResult.Duplicate -> _events.emit(ConfigEvent.Duplicate)
                is ImportResult.Failure -> _events.emit(ConfigEvent.Failure(result.message))
            }
            busy.value = busy.value.copy(sourceId = null)
        }
    }

    /** 编辑框打开前读取原始内容，用于文本源回显 */
    fun loadSourceContent(source: LiveSource, onLoaded: (String?) -> Unit) {
        viewModelScope.launch {
            onLoaded(sourceRepository.getSourceContent(source.id))
        }
    }

    fun renameSource(source: LiveSource, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch { sourceRepository.rename(source.id, newName) }
    }

    /** 长按拖动排序：先本地换位即时刷新，再写库 */
    fun moveSource(from: Int, to: Int) {
        val list = uiState.value.sources.toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return
        list.add(to, list.removeAt(from))
        val ids = list.map { it.id }
        pendingSourceOrder.value = ids
        viewModelScope.launch {
            runCatching { sourceRepository.reorderSources(ids) }
                .onFailure { if (pendingSourceOrder.value == ids) pendingSourceOrder.value = null }
        }
    }

    fun setDefaultSource(source: LiveSource) {
        viewModelScope.launch {
            // 默认源 = 当前正在使用的源：同时更新数据层的默认标记和「当前选中源」，
            // 否则频道页会继续按旧的 selectedSourceId 过滤，看起来像切换无效。
            sourceRepository.setDefault(source.id)
            settings.setSelectedSourceId(source.id)
        }
    }

    fun setSourceEnabled(source: LiveSource, enabled: Boolean) {
        viewModelScope.launch { sourceRepository.setEnabled(source.id, enabled) }
    }

    fun deleteSource(source: LiveSource) {
        viewModelScope.launch {
            if (settings.selectedSourceId.first() == source.id) {
                settings.setSelectedSourceId(null)
            }
            sourceRepository.delete(source.id)
            _events.emit(ConfigEvent.SourceDeleted(source.name))
        }
    }

    fun assignEpgToSource(sourceId: Long, epgSourceId: Long?) {
        viewModelScope.launch { sourceRepository.setEpgSource(sourceId, epgSourceId) }
    }

    // ===== EPG =====

    fun addEpgSource(name: String, url: String) {
        if (name.isBlank() || url.isBlank()) return
        viewModelScope.launch {
            busy.value = busy.value.copy(epgId = -1L)
            // 源立即入库，配置页马上出现卡片；下载过程中行内显示百分比
            val result = epgRepository.addSource(name = name, url = url) { id, percent ->
                busy.value = busy.value.copy(
                    epgId = id,
                    epgProgress = busy.value.epgProgress + (id to percent)
                )
            }
            when (result) {
                is ImportResult.Success -> _events.emit(
                    ConfigEvent.EpgUpdated(result.channelCount, result.groupCount)
                )
                is ImportResult.Duplicate -> _events.emit(ConfigEvent.Duplicate)
                is ImportResult.Failure -> _events.emit(ConfigEvent.EpgFailed(result.message))
            }
            busy.value = busy.value.copy(epgId = null, epgProgress = emptyMap())
        }
    }

    fun updateEpgSource(source: EpgSource, name: String, url: String) {
        viewModelScope.launch { epgRepository.updateSource(source.id, name, url) }
    }

    fun refreshEpg(source: EpgSource) {
        viewModelScope.launch {
            busy.value = busy.value.copy(epgId = source.id)
            refreshLatency("epg:${source.id}", source.url)
            when (val result = epgRepository.refreshSource(source.id)) {
                is ImportResult.Success -> _events.emit(
                    ConfigEvent.EpgUpdated(result.channelCount, result.groupCount)
                )
                is ImportResult.Duplicate -> _events.emit(ConfigEvent.Duplicate)
                is ImportResult.Failure -> _events.emit(ConfigEvent.EpgFailed(result.message))
            }
            busy.value = busy.value.copy(epgId = null)
        }
    }

    fun moveEpg(from: Int, to: Int) {
        val list = uiState.value.epgSources.toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return
        list.add(to, list.removeAt(from))
        val ids = list.map { it.id }
        pendingEpgOrder.value = ids
        viewModelScope.launch {
            runCatching { epgRepository.reorderSources(ids) }
                .onFailure { if (pendingEpgOrder.value == ids) pendingEpgOrder.value = null }
        }
    }

    fun setDefaultEpg(source: EpgSource) {
        viewModelScope.launch { epgRepository.setDefault(source.id) }
    }

    fun setEpgEnabled(source: EpgSource, enabled: Boolean) {
        viewModelScope.launch { epgRepository.setEnabled(source.id, enabled) }
    }

    fun deleteEpg(source: EpgSource) {
        viewModelScope.launch { epgRepository.deleteSource(source.id) }
    }

    // ===== 播放器设置 =====

    fun setDecoderMode(mode: DecoderMode) {
        viewModelScope.launch { settings.setDecoderMode(mode) }
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        viewModelScope.launch { settings.setAspectRatio(mode) }
    }

    fun setAutoNextChannel(value: Boolean) {
        viewModelScope.launch { settings.setAutoNextChannel(value) }
    }

    fun setAutoResumeLast(value: Boolean) {
        viewModelScope.launch { settings.setAutoResumeLast(value) }
    }

    fun setAudioLanguage(value: String) {
        viewModelScope.launch { settings.setAudioLanguage(value) }
    }

    fun setSubtitleLanguage(value: String) {
        viewModelScope.launch { settings.setSubtitleLanguage(value) }
    }

    fun setBufferForLive(ms: Int) {
        viewModelScope.launch { settings.setBufferForLive(ms) }
    }

    fun setBufferForPlayback(ms: Int) {
        viewModelScope.launch { settings.setBufferForPlayback(ms) }
    }

    fun setConnectTimeout(ms: Int) {
        viewModelScope.launch { settings.setConnectTimeout(ms) }
    }

    fun setReadTimeout(ms: Int) {
        viewModelScope.launch { settings.setReadTimeout(ms) }
    }

    fun clearHistory() {
        viewModelScope.launch { channelRepository.clearHistory() }
    }
}
