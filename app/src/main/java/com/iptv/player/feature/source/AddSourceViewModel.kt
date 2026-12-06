package com.iptv.player.feature.source

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.data.network.SourceDownloader
import com.iptv.player.data.parser.M3uParser
import com.iptv.player.data.parser.ParseException
import com.iptv.player.di.AppContainer
import com.iptv.player.domain.model.SourceType
import com.iptv.player.domain.repository.ImportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ImportTab { FILE, TEXT, URL }

sealed interface AddSourceEvent {
    data class Parsed(val channels: Int, val groups: Int) : AddSourceEvent
    data class ParseFailed(val reason: String) : AddSourceEvent
    data class Saved(val name: String, val channels: Int) : AddSourceEvent
    data object Duplicate : AddSourceEvent
    data class Failure(val reason: String) : AddSourceEvent
    data object NeedName : AddSourceEvent
    data object NoFile : AddSourceEvent
    data object EmptyInput : AddSourceEvent
    data object InvalidUrl : AddSourceEvent
    data object NeedParseFirst : AddSourceEvent
    data class ReadFileFailed(val reason: String) : AddSourceEvent
}

data class AddSourceUiState(
    val tab: ImportTab = ImportTab.FILE,
    val name: String = "",
    val url: String = "",
    val content: String = "",
    val userAgent: String = "",
    val fileName: String? = null,
    val previewChannels: Int? = null,
    val previewGroups: Int? = null,
    val isParsing: Boolean = false,
    val isSaving: Boolean = false,
    val savedCount: Int = 0
)

class AddSourceViewModel(
    private val container: AppContainer,
    /** 这次要建的源类型：普通网络源 / 自动更新 M3U / 收音机 */
    private val sourceType: SourceType = SourceType.URL
) : ViewModel() {

    private val autoRefresh = sourceType == SourceType.AUTO_M3U
    private val radio = sourceType == SourceType.RADIO

    /** 收音机模式默认落在链接导入（电台列表基本都是 URL） */
    private val defaultTab: ImportTab =
        if (autoRefresh || radio) ImportTab.URL else ImportTab.FILE

    private val context: Context = container.context
    private val repository = container.sourceRepository
    private val downloader: SourceDownloader = container.downloader
    private val parser = M3uParser()

    private val _uiState = MutableStateFlow(AddSourceUiState(tab = defaultTab))
    val uiState: StateFlow<AddSourceUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AddSourceEvent>()
    val events: SharedFlow<AddSourceEvent> = _events.asSharedFlow()

    fun onTabChange(tab: ImportTab) {
        // 自动更新模式只走链接导入，不允许切到文本/文件
        if (autoRefresh) return
        _uiState.update { it.copy(tab = tab) }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value) }
    }

    fun onUserAgentChange(value: String) = _uiState.update { it.copy(userAgent = value) }

    fun onUrlChange(value: String) {
        _uiState.update {
            it.copy(url = value, previewChannels = null, previewGroups = null, content = "")
        }
    }

    fun onContentChange(value: String) {
        _uiState.update {
            it.copy(content = value, previewChannels = null, previewGroups = null)
        }
    }

    /** 通过系统文件选择器 (SAF) 选取文件后读取内容 */
    fun onFileSelected(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isParsing = true) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = displayName(uri)
                    val text = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader().readText()
                    } ?: throw IllegalStateException("无法打开文件")
                    name to text
                }
            }
            result.onSuccess { (fileName, text) ->
                _uiState.update { state ->
                    state.copy(
                        fileName = fileName,
                        content = text,
                        name = state.name.ifBlank { fileName.substringBeforeLast('.') },
                        isParsing = false
                    )
                }
                parsePreview(text, fromFile = true)
            }.onFailure { error ->
                _uiState.update { it.copy(isParsing = false) }
                _events.tryEmit(AddSourceEvent.ReadFileFailed(error.message ?: "读取失败"))
            }
        }
    }

    /** 解析预览：本地内容直接解析，网络链接先下载再解析 */
    fun parse() {
        val state = _uiState.value
        when (state.tab) {
            ImportTab.FILE -> {
                if (state.content.isBlank()) {
                    emit(AddSourceEvent.NoFile)
                    return
                }
                parsePreview(state.content, fromFile = true)
            }

            ImportTab.TEXT -> {
                if (state.content.isBlank()) {
                    emit(AddSourceEvent.EmptyInput)
                    return
                }
                parsePreview(state.content, fromFile = false)
            }

            ImportTab.URL -> parseUrl(state.url)
        }
    }

    private fun parsePreview(content: String, fromFile: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isParsing = true) }
            runCatching { parser.parse(content) }
                .onSuccess { playlist ->
                    _uiState.update {
                        it.copy(
                            isParsing = false,
                            content = content,
                            previewChannels = playlist.channels.size,
                            previewGroups = playlist.groups.size
                        )
                    }
                    emit(AddSourceEvent.Parsed(playlist.channels.size, playlist.groups.size))
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isParsing = false,
                            previewChannels = null,
                            previewGroups = null
                        )
                    }
                    val reason = if (error is ParseException) error.message ?: "解析失败"
                    else error.message ?: "解析失败"
                    emit(AddSourceEvent.ParseFailed(reason))
                }
            if (fromFile) {
                // 文件解析结果只用于预览，保存时走文件导入路径
            }
        }
    }

    private fun parseUrl(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            emit(AddSourceEvent.EmptyInput)
            return
        }
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) {
            emit(AddSourceEvent.InvalidUrl)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isParsing = true) }
            val downloaded = runCatching { downloader.downloadText(trimmed, 8000, 8000, _uiState.value.userAgent) }
            downloaded.onSuccess { content ->
                runCatching { parser.parse(content) }
                    .onSuccess { playlist ->
                        _uiState.update {
                            it.copy(
                                isParsing = false,
                                content = content,
                                previewChannels = playlist.channels.size,
                                previewGroups = playlist.groups.size
                            )
                        }
                        emit(AddSourceEvent.Parsed(playlist.channels.size, playlist.groups.size))
                    }
                    .onFailure { error ->
                        _uiState.update { it.copy(isParsing = false) }
                        emit(
                            AddSourceEvent.ParseFailed(
                                (error as? ParseException)?.message ?: error.message ?: "解析失败"
                            )
                        )
                    }
            }.onFailure { error ->
                _uiState.update { it.copy(isParsing = false) }
                val message = when {
                    error is SourceDownloader.DownloadException && error.message == "timeout" ->
                        "网络请求超时"

                    else -> error.message ?: "下载失败"
                }
                emit(AddSourceEvent.ParseFailed(message))
            }
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.name.isBlank()) {
            emit(AddSourceEvent.NeedName)
            return
        }
        if (state.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result: ImportResult = when (state.tab) {
                ImportTab.FILE -> {
                    if (state.content.isBlank()) {
                        _uiState.update { it.copy(isSaving = false) }
                        emit(AddSourceEvent.NoFile)
                        return@launch
                    }
                    repository.importFromFile(
                        name = state.name,
                        fileName = state.fileName ?: "playlist.m3u",
                        content = state.content,
                        type = if (radio) SourceType.RADIO else SourceType.LOCAL_FILE
                    )
                }

                ImportTab.TEXT -> {
                    if (state.content.isBlank()) {
                        _uiState.update { it.copy(isSaving = false) }
                        emit(AddSourceEvent.EmptyInput)
                        return@launch
                    }
                    repository.importFromText(
                        state.name,
                        state.content,
                        type = if (radio) SourceType.RADIO else SourceType.TEXT
                    )
                }

                ImportTab.URL -> {
                    val url = state.url.trim()
                    if (url.isEmpty()) {
                        _uiState.update { it.copy(isSaving = false) }
                        emit(AddSourceEvent.EmptyInput)
                        return@launch
                    }
                    val type = sourceType
                    if (state.content.isNotBlank()) {
                        repository.importFromUrlWithContent(
                            state.name, url, state.content, state.userAgent, type
                        )
                    } else {
                        repository.importFromUrl(
                            state.name, url, userAgent = state.userAgent, type = type
                        )
                    }
                }
            }

            _uiState.update { it.copy(isSaving = false) }
            when (result) {
                is ImportResult.Success -> {
                    // 新导入的源直接设为当前源，回到频道页即可看到它
                    container.settings.setSelectedSourceId(result.sourceId)
                    _uiState.update { it.copy(savedCount = result.channelCount) }
                    emit(AddSourceEvent.Saved(state.name.trim(), result.channelCount))
                }

                is ImportResult.Duplicate -> emit(AddSourceEvent.Duplicate)
                is ImportResult.Failure -> emit(AddSourceEvent.Failure(result.message))
            }
        }
    }

    fun reset() {
        _uiState.value = AddSourceUiState(tab = defaultTab)
    }

    private fun displayName(uri: Uri): String {
        var name = "playlist.m3u"
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(index) ?: name
                }
            }
        }
        return name
    }

    private fun emit(event: AddSourceEvent) {
        viewModelScope.launch { _events.emit(event) }
    }
}
