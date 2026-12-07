package com.iptv.player.feature.player

import android.content.Context
import android.net.TrafficStats
import android.net.Uri
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import javax.net.SocketFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.iptv.player.core.media.HdrDetection
import com.iptv.player.core.media.HdrReport
import com.iptv.player.core.media.HdrFormat
import com.iptv.player.data.repository.normalizeChannelName
import com.iptv.player.data.local.SettingsDataStore
import com.iptv.player.data.playback.CountingDataSourceFactory
import com.iptv.player.data.playback.RtspTsDataSource
import com.iptv.player.data.playback.RtspTsProbe
import com.iptv.player.data.playback.StreamMetrics
import com.iptv.player.data.playback.UdpTsDataSource
import com.iptv.player.data.proxy.HttpConnectSocketFactory
import com.iptv.player.data.proxy.InlineProxyLinkParser
import com.iptv.player.data.proxy.ProxyStore
import com.iptv.player.data.proxy.ProxyProfile
import com.iptv.player.data.proxy.ProxyProtocolPolicy
import com.iptv.player.data.proxy.ProxyType
import com.iptv.player.data.proxy.Socks5SocketFactory
import com.iptv.player.data.proxy.describe
import com.iptv.player.di.AppContainer
import com.iptv.player.domain.model.AiSubtitleConfig
import com.iptv.player.domain.model.AspectRatioMode
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelLine
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.core.util.CatchupResolver
import com.iptv.player.core.util.ChannelListOrder
import com.iptv.player.core.util.WebChannel
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.PlayerSettings
import com.iptv.player.domain.model.SourceType
import com.iptv.player.domain.model.SubtitleStyle
import com.iptv.player.domain.repository.ChannelRepository
import com.iptv.player.domain.repository.EpgRepository
import com.iptv.player.domain.repository.ImportResult
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Response

data class TrackOption(
    val id: String,
    val label: String,
    val detail: String,
    val trackGroup: TrackGroup,
    val trackIndex: Int,
    val selected: Boolean
)

/** 视频档位（来自 Tracks 中的视频 TrackGroup，多码率时每个 track 就是一档） */
data class VideoTrackOption(
    val id: String,
    val label: String,
    val detail: String,
    val trackGroup: TrackGroup,
    val trackIndex: Int,
    val width: Int,
    val height: Int,
    val bitrate: Int,
    val selected: Boolean
)

data class VideoInfo(
    val width: Int? = null,
    val height: Int? = null,
    val frameRate: Float? = null,
    /** true 表示该值来自播放中的实测采样（流本身没带元数据），UI 直接显示实测值 */
    val frameRateMeasured: Boolean = false,
    val bitrate: Int? = null,
    /** true 表示该值来自播放中的实测流量/带宽（流本身没带元数据），UI 直接显示实测值 */
    val bitrateMeasured: Boolean = false,
    val codecs: String? = null,
    val mimeType: String? = null,
    val container: String? = null,
    val hdr: HdrReport = HdrReport(HdrFormat.UNKNOWN),
    val decoderMode: DecoderMode = DecoderMode.AUTO,
    val audioLanguage: String? = null,
    val audioChannels: Int? = null,
    val audioCodecs: String? = null,
    val audioBitrate: Int? = null,
    val droppedFrames: Int = 0
)

data class AiSubtitleTranslation(
    /** 目标语言代码：zh / en / ja ... */
    val language: String,
    val text: String
)

data class AiSubtitleLine(
    val original: String,
    /** 可同时有多条译文；本地三语模式会返回 en / ja 两条 */
    val translations: List<AiSubtitleTranslation> = emptyList(),
    val detectedLanguage: String? = null
)

data class PlayerUiState(
    val channel: Channel? = null,
    val channelList: List<Channel> = emptyList(),
    /** 当前频道合并后的全部线路；长度大于 1 时播放页显示「线路」入口 */
    val channelLines: List<ChannelLine> = emptyList(),
    /** 当前正在播放的线路对应的频道 id */
    val currentLineId: Long? = null,
    val videoInfo: VideoInfo? = null,
    val videoTracks: List<VideoTrackOption> = emptyList(),
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    /** null 表示“自动/自适应”，与 ExoPlayer 的“无 override”状态一致 */
    val selectedVideoId: String? = null,
    val selectedAudioId: String? = null,
    val selectedSubtitleId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null,
    val epgNow: EpgProgram? = null,
    val epgUpcoming: List<EpgProgram> = emptyList(),
    /** 当前频道全部可展示节目（播放页下方节目单列表用） */
    val epgPrograms: List<EpgProgram> = emptyList(),
    /** 正在回看的节目；null 表示看的是直播 */
    val catchupProgram: EpgProgram? = null,
    /** 回看窗口（整期节目）的起止时间；窗口固定不随拖动变化，进度条才不会跳动 */
    val catchupWindowStart: Long? = null,
    val catchupWindowEnd: Long? = null,
    /** 当前这条回看流的实际起点：拖到 22:10 后它是 22:10，指针=流起点+播放位置 */
    val catchupStreamStart: Long? = null,
    /** 正在切换轨道：直播切码率会短暂重缓冲，用轻量指示代替全屏遮挡 */
    val isSwitchingTrack: Boolean = false,
    val externalSubtitleName: String? = null,
    val subtitleEnabled: Boolean = true,
    /** 直播点解析出的地址类型：IPv4 / IPv6；解析中或失败时为 null */
    val ipFamily: String? = null,
    /** AI 字幕当前识别到的一句原文/译文；null 表示暂时没有字幕 */
    val aiSubtitle: AiSubtitleLine? = null,
    /** 本地引擎加载、模型下载或翻译中的状态；null 表示正常 */
    val aiSubtitleStatus: String? = null,
    /** AI 字幕功能是否开启 */
    val aiSubtitleEnabled: Boolean = false,
    /** 当前 AI 字幕配置，播放页的字幕设置直接基于它修改 */
    val aiSubtitleConfig: AiSubtitleConfig = AiSubtitleConfig()
) {
    val nextProgram: EpgProgram? get() = epgUpcoming.firstOrNull()

    /** 当前频道是否支持回看：决定播放页要不要显示时间轴进度条 */
    val catchupAvailable: Boolean
        get() = CatchupResolver.supports(channel?.streamUrl, channel?.catchupSource)
}

class PlayerViewModel(
    private val container: AppContainer,
    private val channelRepository: ChannelRepository,
    private val epgRepository: EpgRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val context: Context = container.context

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    /**
     * 播放位置单独成流：进度条每秒都要刷新，塞进 uiState 会让整个播放页每秒重组一次。
     */
    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()
    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    /** 当前频道是 H5 直播页时，把地址交给 WebPlayerActivity 打开并接管播放 */
    private val _webPage = MutableStateFlow<WebPageTarget?>(null)
    val webPage: StateFlow<WebPageTarget?> = _webPage.asStateFlow()

    private val _settings = settingsDataStore.playerSettings
    val playerSettings: StateFlow<PlayerSettings> = _settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerSettings())

    val subtitleStyle: StateFlow<SubtitleStyle> = settingsDataStore.subtitleStyle
        .stateIn(viewModelScope, SharingStarted.Eagerly, SubtitleStyle())

    private var playerSettingsValue: PlayerSettings = PlayerSettings()

    /** 按协议分流的 MediaSource 工厂：HTTP/HLS/DASH 走默认，udp/rtp 走自建组播数据源，rtsp 走官方 RTSP 模块 */
    private var defaultSourceFactory: MediaSource.Factory? = null
    private var udpSourceFactory: MediaSource.Factory? = null
    private var rtspSourceFactory: MediaSource.Factory? = null
    private var statsJob: Job? = null
    /** 渲染器回调的真实帧数（每帧 +1），用于计算真实 FPS */
    private val frameEvents = java.util.concurrent.atomic.AtomicLong(0)
    private var lastFrameSource = -1
    private var frameWindowReset = false
    private var measuredFps: Float? = null
    private var measuredBitrate: Int? = null
    private var currentChannel: Channel? = null
    /** 当前实际播放路由，便于错误日志里还原原始地址与转换后地址 */
    private var currentRoute: PlaybackRoute? = null
    /** 当前频道实际使用的代理；外部字幕重载等二次请求必须继续走同一代理 */
    private var currentProxy: ProxyProfile? = null
    /** 当前 RTSP 源是否已被探测为 MP2T/MPEG-TS over RTP，需要走自定义 TS 数据源 */
    private var currentRtspMpegTs = false
    /** 「自动」模式下硬解运行期失败后，本频道已切到 FFmpeg，避免重复回退 */
    private var autoFfmpegFallback = false

    /** 自动更新源的刷新只跑一份，避免错误回调连续触发时并发下载 */
    private var autoSourceRefreshing = false
    private var externalSubtitleUri: String? = null
    private var externalSubtitleMime: String? = null
    private var externalSubtitleLabel: String? = null

    private var aiSubtitleConfig: AiSubtitleConfig = AiSubtitleConfig()
    private var aiSubtitleClearJob: Job? = null
    private var localSubtitleEngine: LocalSubtitleEngine? = null
    private var aiSubtitleToken = AtomicLong(0)
    private val _exoPlayer = MutableStateFlow<ExoPlayer?>(null)
    val exoPlayer: StateFlow<ExoPlayer?> = _exoPlayer.asStateFlow()

    private var channelListCache: List<Channel> = emptyList()
    private var channelListJob: Job? = null
    private var epgJob: Job? = null
    private var lastEpgPrograms: List<EpgProgram> = emptyList()
    private var sessionStartMs: Long = 0

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    init {
        viewModelScope.launch {
            settingsDataStore.playerSettings.collect { value ->
                playerSettingsValue = value
            }
        }
        viewModelScope.launch {
            settingsDataStore.appPreferences.collect { prefs ->
                val next = prefs.aiSubtitle
                if (next != aiSubtitleConfig) {
                    aiSubtitleConfig = next
                    _uiState.value = _uiState.value.copy(
                        aiSubtitleEnabled = next.enabled,
                        aiSubtitleConfig = next
                    )
                    if (currentChannel != null) startAiSubtitle()
                }
            }
        }
        // 每 20 秒推进节目进度与“即将播出”，保证节目单跟随真实时间
        viewModelScope.launch {
            while (true) {
                delay(20_000)
                refreshEpgWindow()
            }
        }
    }

    /** 读取当前频道所属节目源的自定义 UA，用于判断投屏是否需要请求头鉴权 */
    suspend fun sourceUserAgent(sourceId: Long): String? =
        container.sourceRepository.getSource(sourceId)?.userAgent

    /** 播放页外部流程（例如启动网页播放页）失败时，把原因交给播放页展示 */
    fun reportExternalError(message: String) {
        _uiState.value = _uiState.value.copy(errorMessage = message)
    }

    /** 网页播放页已经交给 WebPlayerActivity，清掉待处理标记 */
    fun consumeWebPage() {
        _webPage.value = null
    }

    fun openChannel(channelId: Long) {
        if (currentChannel?.id == channelId) return
        autoFfmpegFallback = false
        viewModelScope.launch {
            val channel = try {
                channelRepository.getChannel(channelId)
            } catch (e: Exception) {
                // 数据库异常（例如升级迁移失败、索引损坏）不能直接抛到主线程把 App 杀掉
                Log.e(TAG, "openChannel: read channel failed id=$channelId", e)
                _uiState.value = _uiState.value.copy(
                    errorMessage = e.message ?: "读取频道失败"
                )
                return@launch
            } ?: return@launch
            // .html/.shtml 这类 H5 直播页交给网页播放页，ExoPlayer 解析不了页面地址
            if (WebChannel.isWebPage(channel.streamUrl)) {
                _webPage.value = WebPageTarget(channel.id, channel.name, channel.streamUrl)
                return@launch
            }
            currentChannel = channel
            _uiState.value = _uiState.value.copy(
                channel = channel,
                channelLines = channel.lines,
                currentLineId = channel.id,
                errorMessage = null,
                ipFamily = null,
                catchupProgram = null,
                catchupWindowStart = null,
                catchupWindowEnd = null,
                catchupStreamStart = null
            )
            _positionMs.value = 0L
            _durationMs.value = 0L
            // 兼容 socks5=host:port&u=rtsp://... 这种内联代理地址：
            // 播放时临时拆成 SOCKS5 配置 + 真正的 RTSP 目标，不要求用户再建代理。
            val inline = InlineProxyLinkParser.parse(channel.streamUrl)
            val playbackChannel = inline?.let { channel.copy(streamUrl = it.targetUrl) } ?: channel
            detectIpFamily(playbackChannel)
            observeChannelList()
            loadEpg(channel)
            val proxy = resolveProxy(channel)
            startPlayback(playbackChannel, proxy)
            if (_uiState.value.errorMessage == null) startAiSubtitle()
            channelRepository.recordPlayback(channel, 0)
        }
    }

    /** 在同一频道名下的不同地址之间切换，保持当前频道/EPG 不变，只重载播放。 */
    /** 播放页切换解码模式：落库后释放并重建播放器，立即按新模式重连当前频道 */
    fun setDecoderMode(mode: DecoderMode) {
        if (playerSettingsValue.decoderMode == mode) return
        viewModelScope.launch {
            autoFfmpegFallback = false
            settingsDataStore.setDecoderMode(mode)
            playerSettingsValue = playerSettingsValue.copy(decoderMode = mode)
            _uiState.value = _uiState.value.copy(isBuffering = true)
            val channel = currentChannel ?: return@launch
            _exoPlayer.value?.let { player ->
                runCatching {
                    player.stop()
                    player.release()
                }
            }
            _exoPlayer.value = null
            stopAiSubtitle()
            val inline = InlineProxyLinkParser.parse(channel.streamUrl)
            val playbackChannel = inline?.let { channel.copy(streamUrl = it.targetUrl) } ?: channel
            val proxy = resolveProxy(channel)
            startPlayback(playbackChannel, proxy)
            if (_uiState.value.errorMessage == null) startAiSubtitle()
        }
    }

    fun switchLine(channelId: Long) {
        val channel = currentChannel ?: return
        if (channel.id == channelId) return
        autoFfmpegFallback = false
        val knownLine = _uiState.value.channelLines.firstOrNull { it.channelId == channelId }
        viewModelScope.launch {
            val next = try {
                channelRepository.getChannel(channelId)
            } catch (e: Exception) {
                Log.e(TAG, "switchLine: read channel failed id=$channelId", e)
                _uiState.value = _uiState.value.copy(
                    errorMessage = e.message ?: "读取频道失败"
                )
                return@launch
            } ?: return@launch
            currentChannel = next
            _uiState.value = _uiState.value.copy(
                channel = next,
                channelLines = next.lines.ifEmpty {
                    knownLine?.let { listOf(it) } ?: emptyList()
                },
                currentLineId = channelId,
                errorMessage = null,
                ipFamily = null,
                isBuffering = true,
                catchupProgram = null,
                catchupWindowStart = null,
                catchupWindowEnd = null,
                catchupStreamStart = null
            )
            observeChannelList()
            loadEpg(next)
            val inline = InlineProxyLinkParser.parse(next.streamUrl)
            val playbackChannel = inline?.let { next.copy(streamUrl = it.targetUrl) } ?: next
            detectIpFamily(playbackChannel)
            val proxy = resolveProxy(next)
            startPlayback(playbackChannel, proxy)
            if (_uiState.value.errorMessage == null) startAiSubtitle()
        }
    }

    /**
     * 播放某一期已结束节目的回看。
     *
     * 节目单里点击「回看」时调用：按频道的 catchup 标签（或 PLTV 默认模板）
     * 拼出带 playseek 时间段的地址，只替换媒体源，当前频道与 EPG 保持不变。
     */
    fun playCatchup(program: EpgProgram) {
        startCatchupAt(program, program.startTime)
    }

    /**
     * 从节目的某个时间点开始回看。
     *
     * 时移服务器接受任意起止时间，所以拖进度条时直接把目标时刻当作流的起点，
     * 不依赖播放器的 seek（很多运营商时移流是"文件式"，seek 并不可靠）。
     */
    private fun startCatchupAt(program: EpgProgram, fromMs: Long) {
        val channel = currentChannel ?: return
        val from = fromMs.coerceIn(program.startTime, (program.endTime - 1_000L).coerceAtLeast(program.startTime))
        val url = CatchupResolver.urlFor(channel, from, program.endTime)
        if (url.isNullOrBlank()) return
        autoFfmpegFallback = false
        viewModelScope.launch {
            saveWatchDuration()
            _positionMs.value = 0L
            _durationMs.value = 0L
            _uiState.value = _uiState.value.copy(
                catchupProgram = program,
                // 窗口固定为整期节目，流的起点单独记：这样换时间点起播时进度条不会重排
                catchupWindowStart = program.startTime,
                catchupWindowEnd = program.endTime,
                catchupStreamStart = from,
                isBuffering = true,
                errorMessage = null
            )
            val inline = InlineProxyLinkParser.parse(url)
            val playbackChannel = channel.copy(streamUrl = inline?.targetUrl ?: url)
            val proxy = resolveProxy(channel)
            startPlayback(playbackChannel, proxy)
        }
    }

    /**
     * 时间轴拖动落点。
     *
     * 注意这里不再用 player.seekTo：运营商时移流本质是「从某个时刻开始的直播流」，
     * 窗口是 live window，seek 会被拉回直播边缘（表现为拖完又跳回原处）。
     * 时移服务器接受任意起点，所以直接按目标时刻重新拼一条 playseek 地址最可靠。
     */
    fun seekTimeline(targetMs: Long) {
        val state = _uiState.value
        val channel = currentChannel ?: return
        if (!CatchupResolver.supports(channel)) return
        val now = System.currentTimeMillis()
        if (targetMs >= now - 15_000L) {
            backToLive()
            return
        }
        val program = state.epgPrograms.firstOrNull { it.startTime <= targetMs && it.endTime > targetMs }
            ?: state.epgPrograms.lastOrNull { it.endTime <= targetMs && it.endTime > 0L }
            ?: return
        startCatchupAt(program, targetMs)
    }

    /**
     * 回看时快退/快进（左右两侧按钮，±10 秒）。
     *
     * 直播状态下只有「快退」有意义：它把播放位置带到 10 秒前并进入回看；
     * 快进在直播状态原地不动（已经在直播边缘）。
     */
    fun skipBy(deltaMs: Long) {
        val state = _uiState.value
        val channel = currentChannel ?: return
        if (!CatchupResolver.supports(channel)) return
        val now = System.currentTimeMillis()
        val program = state.catchupProgram
        if (program == null) {
            if (deltaMs >= 0) return
            val currentProgram = state.epgPrograms
                .firstOrNull { it.startTime <= now && it.endTime > now }
                ?: return
            val target = (now + deltaMs).coerceAtLeast(currentProgram.startTime)
            startCatchupAt(currentProgram, target)
            return
        }
        val streamStart = state.catchupStreamStart ?: program.startTime
        val target = (streamStart + _positionMs.value + deltaMs)
            .coerceIn(program.startTime, (program.endTime - 1_000L).coerceAtLeast(program.startTime))
        if (target >= now - 15_000L) {
            backToLive()
            return
        }
        startCatchupAt(program, target)
    }

    /** 从回看切回直播：用频道原始地址重新起播，EPG 与线路不变 */
    fun backToLive() {
        val channel = currentChannel ?: return
        autoFfmpegFallback = false
        viewModelScope.launch {
            saveWatchDuration()
            _positionMs.value = 0L
            _durationMs.value = 0L
            _uiState.value = _uiState.value.copy(
                catchupProgram = null,
                catchupWindowStart = null,
                catchupWindowEnd = null,
                catchupStreamStart = null,
                isBuffering = true,
                errorMessage = null
            )
            val inline = InlineProxyLinkParser.parse(channel.streamUrl)
            val playbackChannel = inline?.let { channel.copy(streamUrl = it.targetUrl) } ?: channel
            val proxy = resolveProxy(channel)
            startPlayback(playbackChannel, proxy)
        }
    }

    private var ipJob: Job? = null

    /**
     * 分析直播点用的是 IPv4 还是 IPv6：
     * 字面量地址直接判断，域名则做一次 DNS 解析——有 A 记录即算 IPv4，
     * 只有 AAAA 记录才算 IPv6（与常见网络栈的优先级顺序一致）。
     */
    private fun detectIpFamily(channel: Channel) {
        ipJob?.cancel()
        ipJob = viewModelScope.launch(Dispatchers.IO) {
            val family = runCatching {
                val host = android.net.Uri.parse(channel.streamUrl).host ?: return@runCatching null
                val bare = host.trim('[', ']')
                when {
                    bare.contains(':') -> "IPV6"
                    bare.matches(Regex("^[0-9]{1,3}(\\.[0-9]{1,3}){3}$")) -> "IPV4"
                    else -> {
                        val addresses = InetAddress.getAllByName(bare)
                        if (addresses.any { it is Inet4Address }) "IPV4"
                        else if (addresses.any { it is Inet6Address }) "IPV6"
                        else null
                    }
                }
            }.getOrNull()
            if (family != null && currentChannel?.id == channel.id) {
                _uiState.value = _uiState.value.copy(ipFamily = family)
            }
        }
    }

    private fun observeChannelList() {
        // 多个节目源可以同时启用，左侧抽屉里的频道列表同样用合并后的全量列表，
        // 和频道页保持一致；切线路换了源也不会把抽屉换成另一个源的列表。
        channelListJob?.cancel()
        channelListJob = viewModelScope.launch {
            channelRepository.observeChannels().collect { list ->
                // 按频道页「全部」的顺序（分类顺序 + 组内自然序）排好：
                // 上一台/下一台和左侧抽屉都跟着用户在频道页看到的顺序走。
                val ordered = ChannelListOrder.order(list)
                channelListCache = ordered
                _uiState.value = _uiState.value.copy(channelList = ordered)
            }
        }
    }

    private suspend fun startPlayback(channel: Channel, proxy: ProxyProfile?) {
        // 协议解析、地址改写、RTSP 探测这些步骤以前没有兜底：
        // 一旦抛异常就会顺着 viewModelScope 冒到未捕获处理器，直接把播放页带走（表现为点 UDP/RTSP 源闪退）。
        try {
            startPlaybackInternal(channel, proxy)
        } catch (t: Throwable) {
            Log.e(TAG, "startPlayback crashed channel=${channel.name} url=${channel.streamUrl}", t)
            _uiState.value = _uiState.value.copy(
                errorMessage = t.message ?: t.javaClass.simpleName,
                isBuffering = false,
                isPlaying = false
            )
        }
    }

    private suspend fun startPlaybackInternal(channel: Channel, proxy: ProxyProfile?) {
        sessionStartMs = System.currentTimeMillis()
        // udpxy 场景：绑定了启用中的 HTTP 代理且源地址是 udp/rtp 时，改写成网关 HTTP 地址
        val route = resolveRoute(channel.streamUrl, proxy)
        currentRoute = route
        currentProxy = proxy
        val protocol = channel.streamUrl.substringBefore("://").lowercase()
        // Media3 1.4.1 的 RtspMediaSource 不支持 MP2T/AVP 33。国内 IPTV 的 .smil 源
        // 常常是 MP2T，先用一次 DESCRIBE 探测；是 MP2T 就改走自定义 RTSP TS 数据源。
        val mpegTs = if (protocol == "rtsp") {
            withContext(Dispatchers.IO) {
                runCatching {
                    RtspTsProbe.describe(route.url, proxy, playerSettingsValue)?.isMpegTs == true
                }.getOrDefault(false)
            }
        } else false
        currentRtspMpegTs = mpegTs
        Log.d(
            TAG,
            "startPlayback channel=${channel.name} protocol=$protocol " +
                "original=${route.originalUrl} resolved=${route.url} viaUdpxy=${route.viaUdpxy} " +
                "proxy=${proxy?.let { "${it.name}(${it.type}) ${it.host}:${it.port}" } ?: "none"} " +
                "remoteDns=${ProxyProtocolPolicy.usesRemoteDns(protocol, proxy)} " +
                "rtspMpegTs=$mpegTs"
        )
        // 播放初始化失败（而非网络失败）不应该让整个 App 崩溃，转成页面内的错误提示
        runCatching {
            val exo = ensurePlayer()
            val item = buildMediaItem(channel, route.url)
            exo.setMediaSource(
                if (mpegTs) createRtspTsMediaSource(item, proxy, playerSettingsValue)
                else createMediaSource(item, route, proxy)
            )
            exo.prepare()
            exo.playWhenReady = true
            startStatsTracking(route.url)
        }.onFailure { throwable ->
            Log.e(TAG, "startPlayback failed original=${route.originalUrl} resolved=${route.url}", throwable)
            _uiState.value = _uiState.value.copy(
                errorMessage = throwable.message ?: throwable.javaClass.simpleName,
                isBuffering = false,
                isPlaying = false
            )
            return
        }
        _uiState.value = _uiState.value.copy(
            errorMessage = null,
            isBuffering = true,
            selectedSubtitleId = if (externalSubtitleUri != null) "external" else _uiState.value.selectedSubtitleId
        )
    }

    /**
     * 该频道实际使用的代理。
     *
     * 优先级：设置页里「已启用并绑定到该节目源」的代理 > 频道地址内嵌的 socks5= 代理。
     * 以前的顺序是反的，导致频道 URL 里一旦写死了 socks5=旧IP:端口，
     * 用户在代理设置里把失效 IP 改成新 IP 后，这些频道照旧连旧地址，改动等于没生效。
     * 绑定关系是用户的当前意图，内联地址只作为没绑定时的兜底。
     */
    private suspend fun resolveProxy(channel: Channel): ProxyProfile? {
        val bound = container.proxies.proxyForSource(channel.sourceId)
        val inline = InlineProxyLinkParser.parse(channel.streamUrl)?.proxy
        if (bound != null && inline != null) {
            Log.d(
                TAG,
                "proxy: bound ${bound.host}:${bound.port} 覆盖内联 ${inline.host}:${inline.port}"
            )
        }
        return bound ?: inline
    }

    /** 只有启用中的 HTTP 代理才可能是 udpxy 网关；SOCKS5 不参与 UDP 改写 */
    private fun resolveRoute(url: String, proxy: ProxyProfile?): PlaybackRoute {
        val httpProxy = proxy?.takeIf { it.type == ProxyType.HTTP }
        return UdpxyRewriter.rewrite(
            originalUrl = url,
            gatewayHost = httpProxy?.host,
            gatewayPort = httpProxy?.port
        )
    }

    private fun createMediaSource(
        item: MediaItem,
        route: PlaybackRoute,
        proxy: ProxyProfile?
    ): MediaSource {
        val lower = route.url.lowercase()
        val settings = playerSettingsValue
        val factory = when {
            lower.startsWith("rtsp://") -> buildRtspFactory(settings, proxy)
            // 没有绑定可用的 UDP 网关时保持原有 UDP/RTP 直连；
            // 普通 SOCKS5 只保证 TCP，不承诺代理 UDP 组播，日志里明确提示。
            lower.startsWith("udp://") || lower.startsWith("rtp://") -> {
                if (ProxyProtocolPolicy.udpStaysDirect(ProxyProtocolPolicy.schemeOf(route.url), proxy) && proxy != null) {
                    Log.w(
                        TAG,
                        "UDP/RTP 直连：${proxy.type} 不保证 UDP 组播；如需代理请配置 udpxy 网关"
                    )
                }
                udpSourceFactory
            }
            // udpxy 转出来的 HTTP 地址：普通 OkHttp 播放，绝不能再套一层正向代理
            route.viaUdpxy -> {
                val loggingClient = okHttpClient.newBuilder()
                    .connectTimeout(settings.connectTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
                    .readTimeout(settings.readTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
                    .eventListener(udpxyEventListener)
                    .build()
                Log.d(TAG, "udpxy playback url=${route.url} (udp/rtp -> http gateway)")
                DefaultMediaSourceFactory(
                    CountingDataSourceFactory(
                        DefaultDataSource.Factory(context, OkHttpDataSource.Factory(loggingClient))
                    )
                )
            }
            // HTTP(S)/HLS/DASH：按代理实例构建独立 DataSource；HLS 分片与密钥沿用同一 Factory
            ProxyProtocolPolicy.usesForwardProxy(route.url, proxy) && proxy != null -> {
                val client = container.proxies.buildClient(
                    okHttpClient,
                    proxy,
                    settings.connectTimeoutMs,
                    settings.readTimeoutMs,
                    TAG
                )
                Log.d(
                    TAG,
                    "HTTP playback via ${proxy.type} ${proxy.host}:${proxy.port} " +
                        "remoteDns=${ProxyProtocolPolicy.usesRemoteDns(ProxyProtocolPolicy.schemeOf(route.url), proxy)}"
                )
                DefaultMediaSourceFactory(
                    CountingDataSourceFactory(
                        DefaultDataSource.Factory(context, OkHttpDataSource.Factory(client))
                    )
                )
            }
            else -> defaultSourceFactory
        } ?: throw IllegalStateException("播放源未初始化")
        return factory.createMediaSource(item)
    }

    /**
     * 自定义 RTSP+MPEG-TS 源：控制面仍然走用户配置的 SOCKS5/HTTP CONNECT，
     * 媒体面从 RTSP TCP 交错通道读取 RTP，去掉 RTP 头后交给 TsExtractor。
     */
    private fun createRtspTsMediaSource(
        item: MediaItem,
        proxy: ProxyProfile?,
        settings: PlayerSettings
    ): MediaSource = ProgressiveMediaSource.Factory(
        RtspTsDataSource.Factory(proxy, settings),
        DefaultExtractorsFactory()
    ).createMediaSource(item)

    /**
     * RTSP 工厂：
     * - 绑定代理时强制 RTP-over-RTSP（TCP），否则 UDP 媒体流会绕过代理，形成“控制面代理、媒体面直连”的假象；
     * - SOCKS5 用自定义 SocketFactory 走 TCP 隧道；HTTP 代理用 CONNECT 隧道（部分代理限制 554 端口）；
     * - 未绑定代理时遵循用户设置里的 RTSP TCP 开关。
     */
    private fun buildRtspFactory(
        settings: PlayerSettings,
        proxy: ProxyProfile?
    ): MediaSource.Factory {
        val forceTcp = ProxyProtocolPolicy.rtspForceTcp(settings.rtspForceTcp, proxy)
        val factory = RtspMediaSource.Factory()
            .setTimeoutMs(settings.readTimeoutMs.toLong())
            .setUserAgent("IPTVPlayer/1.0")
            .setForceUseRtpTcp(forceTcp)
        Log.d(
            TAG,
            "RTSP factory forceTcp=$forceTcp proxy=${proxy?.let { "${it.type} ${it.host}:${it.port}" } ?: "none"}"
        )
        if (proxy != null) {
            val socketFactory: SocketFactory? = when (proxy.type) {
                ProxyType.SOCKS5 -> Socks5SocketFactory(
                    proxyHost = ProxyStore.normalizeHost(proxy.host),
                    proxyPort = proxy.port,
                    username = proxy.username,
                    password = proxy.password,
                    timeoutMs = settings.connectTimeoutMs
                )
                ProxyType.HTTP -> HttpConnectSocketFactory(
                    proxyHost = ProxyStore.normalizeHost(proxy.host),
                    proxyPort = proxy.port,
                    username = proxy.username,
                    password = proxy.password,
                    timeoutMs = settings.connectTimeoutMs
                )
            }
            socketFactory?.let(factory::setSocketFactory)
        }
        return factory
    }

    /**
     * 直播源实测：很多 udp/rtp/rtsp 源在 SDP / Format 里根本没有帧率和码率，
     * 只能边播边测，并把实测值直接显示在信息面板（不加近似符号）。
     * - 帧率：取解码器已渲染帧数的增量 / 采样窗口时长（不受封装格式限制，HLS/DASH 也能用）
     * - 码率：取 [StreamMetrics] 统计的真实读取字节；RTSP 走自身内部通道、计数拿不到时，
     *   退回到 UID 接收流量（同一时刻通常只有一路流在播，误差可接受）
     */
    private fun startStatsTracking(url: String) {
        statsJob?.cancel()
        StreamMetrics.reset()
        frameEvents.set(0)
        measuredFps = null
        measuredBitrate = null
        lastFrameSource = -1
        val lower = url.lowercase()
        // 本地文件读取是突发式的，按字节/时间换算出来的“码率”没有意义，只对网络流做实测
        val isNetworkStream = lower.startsWith("http://") || lower.startsWith("https://") ||
            lower.startsWith("rtsp://") || lower.startsWith("udp://") || lower.startsWith("rtp://")

        statsJob = viewModelScope.launch {
            var winStart = SystemClock.elapsedRealtime()
            var winFrames = currentFrameCount()
            var winDecoded = currentDecodedCount()
            var winBytes = StreamMetrics.snapshot()
            var winRx = safeUidRxBytes()
            var dropped = 0

            while (true) {
                delay(STATS_SAMPLE_MS)
                val activePlayer = _exoPlayer.value ?: continue
                // 进度条需要秒级位置；duration 对直播是 TIME_UNSET(负值)，统一按 0 处理
                val currentPosition = runCatching { activePlayer.currentPosition }.getOrDefault(0L)
                val currentDuration = runCatching { activePlayer.duration }.getOrDefault(0L)
                if (_positionMs.value != currentPosition) _positionMs.value = currentPosition
                val normalizedDuration = if (currentDuration > 0L) currentDuration else 0L
                if (_durationMs.value != normalizedDuration) _durationMs.value = normalizedDuration
                val now = SystemClock.elapsedRealtime()
                val span = now - winStart
                if (span < STATS_WINDOW_MS) continue

                val frames = currentFrameCount()
                val decoded = currentDecodedCount()
                if (frameWindowReset) {
                    // 帧数来源切换（回调 / 计数器），重新建立基线，避免一次跳变算出离谱帧率
                    frameWindowReset = false
                    winFrames = frames
                    winDecoded = decoded
                    winStart = now
                    continue
                }
                if (frames >= winFrames && decoded >= winDecoded) {
                    val renderedDelta = frames - winFrames
                    val decodedDelta = decoded - winDecoded
                    // 正常取“已渲染帧数”增量；渲染计数异常停摆但解码仍在推进时用解码增量兜底，
                    // 避免面板冻结在一个明显偏低的帧率上
                    val delta = if (renderedDelta > 0) renderedDelta else decodedDelta
                    if (delta > 0) measuredFps = delta * 1000f / span
                }
                winFrames = frames
                winDecoded = decoded

                val bytes = StreamMetrics.snapshot()
                val byteDelta = (bytes - winBytes).coerceAtLeast(0)
                winBytes = bytes
                val rx = safeUidRxBytes()
                val rxDelta = if (rx > 0 && winRx > 0) (rx - winRx).coerceAtLeast(0) else 0
                winRx = rx

                if (isNetworkStream) {
                    val measured = when {
                        byteDelta > 0 -> (byteDelta * 8000L / span).toInt()
                        rxDelta > 0 -> (rxDelta * 8000L / span).toInt()
                        else -> 0
                    }
                    if (bitratePlausible(measured)) measuredBitrate = measured
                }

                dropped = runCatching {
                    _exoPlayer.value?.videoDecoderCounters?.droppedBufferCount ?: 0
                }.getOrDefault(0)

                winStart = now

                val info = _uiState.value.videoInfo ?: continue
                val newFps = measuredFps?.roundTo1Decimal()
                val newBitrate = measuredBitrate
                val fpsChanged = newFps != null && newFps != info.frameRate
                val bitrateChanged = newBitrate != null && newBitrate != info.bitrate
                val droppedChanged = dropped != info.droppedFrames
                if (fpsChanged || bitrateChanged || droppedChanged) {
                    _uiState.value = _uiState.value.copy(
                        videoInfo = info.copy(
                            frameRate = newFps ?: info.frameRate,
                            bitrate = newBitrate ?: info.bitrate,
                            droppedFrames = dropped
                        )
                    )
                }
            }
        }
    }

    /**
     * 帧数来源（优先级按可靠性排序）：
     * 1) 首选 DecoderCounters.renderedOutputBufferCount —— 播放线程每把一帧交给显示就 +1
     *    （普通解码 renderOutputBuffer(V21) / 隧道模式 onProcessedTunneledBuffer 三处均有自增），
     *    是真正的“每秒显示帧数”，也是唯一能持续增长的稳定计数；
     * 2) onVideoFrameProcessingOffset 只在渲染器停止等时机批量上报，不能当逐帧心跳，
     *    因此仅在该计数器不可用时兜底。
     * 来源一旦切换就重置窗口基线，避免跨来源计数跳变算出离谱帧率。
     */
    private fun currentFrameCount(): Long {
        val counters = runCatching { _exoPlayer.value?.videoDecoderCounters }.getOrNull()
        val rendered = counters?.renderedOutputBufferCount?.toLong()
        val sourceType = if (rendered != null) 1 else 2
        if (sourceType != lastFrameSource) {
            lastFrameSource = sourceType
            frameWindowReset = true
        }
        if (rendered != null) return rendered
        return frameEvents.get()
    }

    /**
     * 兜底帧数：DecoderCounters.videoFrameProcessingOffsetCount 在渲染路径里逐帧 +1
     * （每次 updateVideoFrameProcessingOffsetCounters 加一），渲染计数停摆时用它继续推算。
     */
    private fun currentDecodedCount(): Long = runCatching {
        _exoPlayer.value?.videoDecoderCounters?.videoFrameProcessingOffsetCount?.toLong()
    }.getOrNull() ?: 0L

    private fun bitratePlausible(value: Int): Boolean = value in 24_000..300_000_000

    private fun Float.roundTo1Decimal(): Float = (this * 10f).toInt() / 10f

    private fun safeUidRxBytes(): Long = runCatching {
        TrafficStats.getUidRxBytes(Process.myUid())
    }.getOrDefault(0L)

    private fun buildMediaItem(channel: Channel, playUrl: String): MediaItem {
        val mime = when {
            playUrl.contains(".m3u8", true) -> MimeTypes.APPLICATION_M3U8
            playUrl.contains(".mpd", true) -> MimeTypes.APPLICATION_MPD
            else -> null
        }
        val builder = MediaItem.Builder().setUri(playUrl)
        if (mime != null) builder.setMimeType(mime)
        builder.setMediaId(channel.id.toString())
        externalSubtitleUri?.let { uri ->
            builder.setSubtitleConfigurations(
                listOf(
                    MediaItem.SubtitleConfiguration.Builder(Uri.parse(uri))
                        .setMimeType(externalSubtitleMime ?: MimeTypes.APPLICATION_SUBRIP)
                        .setLanguage("und")
                        .setLabel(externalSubtitleLabel ?: "外部字幕")
                        .build()
                )
            )
        }
        return builder.build()
    }

    /** udpxy 请求日志：记录 HTTP 状态码与失败原因，便于定位网关是否真的在转发组播 */
    private val udpxyEventListener = object : EventListener() {
        override fun responseHeadersEnd(call: Call, response: Response) {
            Log.d(TAG, "udpxy HTTP ${response.code} ${call.request().url}")
        }

        override fun callFailed(call: Call, e: java.io.IOException) {
            Log.e(TAG, "udpxy request failed ${call.request().url}", e)
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        _exoPlayer.value?.let { return it }
        val settings = playerSettingsValue
        // 自动模式运行期硬解失败后，本频道改用 FFmpeg 重建播放器
        val effectiveMode = if (autoFfmpegFallback) DecoderMode.FFMPEG else settings.decoderMode
        val selector = if (effectiveMode == DecoderMode.SOFTWARE) {
            MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                MediaCodecSelector.DEFAULT
                    .getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
                    .sortedBy { info ->
                        val name = info.name.lowercase()
                        if (name.startsWith("c2.android") || name.startsWith("omx.google")) 0 else 1
                    }
            }
        } else {
            MediaCodecSelector.DEFAULT
        }

        val renderersFactory = RecordingRenderersFactory(context, selector, effectiveMode)

        val httpFactory = OkHttpDataSource.Factory(
            okHttpClient.newBuilder()
                .connectTimeout(settings.connectTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .readTimeout(settings.readTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .build()
        )
        // 所有走 DataSource 的读取都包一层计数，用于 UDP/RTP/RTSP 等无码率元数据的源做实测
        val dataSourceFactory = CountingDataSourceFactory(DefaultDataSource.Factory(context, httpFactory))
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        defaultSourceFactory = mediaSourceFactory
        udpSourceFactory = ProgressiveMediaSource.Factory(
            CountingDataSourceFactory(UdpTsDataSource.Factory(context, settings.readTimeoutMs)),
            DefaultExtractorsFactory()
        )
        rtspSourceFactory = RtspMediaSource.Factory()
            .setTimeoutMs(settings.readTimeoutMs.toLong())
            .setUserAgent("IPTVPlayer/1.0")
            .setForceUseRtpTcp(settings.rtspForceTcp)

        // 注意：setBufferDurationsMs 的参数顺序是
        // (minBufferMs, maxBufferMs, bufferForPlaybackMs, bufferForPlaybackAfterRebufferMs)，
        // 且 Media3 会强校验 minBufferMs >= bufferForPlaybackMs / bufferForPlaybackAfterRebufferMs
        // 与 maxBufferMs >= minBufferMs，不满足会直接抛 IllegalArgumentException 导致启动播放时崩溃。
        val playbackBufferMs = settings.bufferForPlaybackMs.coerceIn(200, 10_000)
        val liveBufferMs = settings.bufferForLiveMs.coerceIn(500, 30_000)
        val minBufferMs = maxOf(playbackBufferMs, liveBufferMs)
        val maxBufferMs = maxOf(minBufferMs + liveBufferMs, 30_000)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ minBufferMs,
                /* maxBufferMs = */ maxBufferMs,
                /* bufferForPlaybackMs = */ playbackBufferMs,
                /* bufferForPlaybackAfterRebufferMs = */ playbackBufferMs
            )
            .build()

        val player = ExoPlayer.Builder(context, renderersFactory, mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()

        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setPreferredTextLanguages(*preferredTextLanguages(settings))
            .build()

        player.addListener(playerListener)
        player.addAnalyticsListener(analyticsListener)
        _exoPlayer.value = player
        return player
    }

    private fun preferredTextLanguages(settings: PlayerSettings): Array<String> =
        if (settings.subtitleLanguage == "auto") emptyArray() else arrayOf(settings.subtitleLanguage)

    private val analyticsListener = object : AnalyticsListener {
        override fun onVideoFrameProcessingOffset(
            eventTime: AnalyticsListener.EventTime,
            totalProcessingOffsetUs: Long,
            frameCount: Int
        ) {
            if (frameCount > 0) frameEvents.addAndGet(frameCount.toLong())
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val state = _uiState.value
            _uiState.value = state.copy(
                isBuffering = playbackState == Player.STATE_BUFFERING,
                isPlaying = playbackState == Player.STATE_READY && (_exoPlayer.value?.isPlaying == true)
            )
            if (playbackState == Player.STATE_READY && _uiState.value.isSwitchingTrack) {
                switchTimeoutJob?.cancel()
                _uiState.value = _uiState.value.copy(isSwitchingTrack = false)
            }
            if (playbackState == Player.STATE_ENDED && playerSettingsValue.autoNextChannel) {
                playNext()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
        }

        override fun onTracksChanged(tracks: Tracks) {
            updateTrackState(tracks)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            updateTrackState(_exoPlayer.value?.currentTracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(
                TAG,
                "player error=${error.errorCodeName}(${error.errorCode}) " +
                    "original=${currentRoute?.originalUrl} resolved=${currentRoute?.url}",
                error
            )
            // ExoPlayer 只会给一个笼统的 IO 错误码；代理失败的真实原因在 cause 链里，
            // 这里挖出来直接展示（“代理认证失败”“代理无法访问目标主机”等），并落一份日志
            val proxyFailure = generateSequence<Throwable>(error.cause) { it.cause }
                .filterIsInstance<com.iptv.player.data.proxy.ProxyConnectException>()
                .firstOrNull()
            if (proxyFailure != null) {
                com.iptv.player.core.util.CrashLogger.record(
                    context,
                    "proxy-error",
                    proxyFailure
                )
                Log.e(
                    TAG,
                    "proxy failure reason=${proxyFailure.reason} proxy=${currentProxy?.displayAddress} " +
                        "target=${currentRoute?.url}",
                    proxyFailure
                )
            }
            _uiState.value = _uiState.value.copy(
                errorMessage = proxyFailure?.let {
                    val used = currentProxy?.displayAddress
                    "代理${if (used != null) " $used" else ""}：${it.reason.describe(it.message)}"
                } ?: "${error.errorCodeName} (${error.errorCode})",
                isBuffering = false,
                isPlaying = false
            )

            // 自动模式：硬解初始化/解码运行失败时，本频道用 FFmpeg 软解重建一次
            val name = error.errorCodeName
            val isDecoderFailure = name.contains("DECODER") || name.contains("DECODING")
            if (isDecoderFailure &&
                playerSettingsValue.decoderMode == DecoderMode.AUTO &&
                !autoFfmpegFallback
            ) {
                val fallbackChannel = currentChannel
                val fallbackProxy = currentProxy
                if (fallbackChannel != null) {
                    autoFfmpegFallback = true
                    Log.w(TAG, "auto decoder fallback -> FFmpeg for ${fallbackChannel.name}")
                    _exoPlayer.value?.let { failed ->
                        failed.removeListener(this)
                        failed.removeAnalyticsListener(analyticsListener)
                        failed.release()
                    }
                    _exoPlayer.value = null
                    viewModelScope.launch { startPlayback(fallbackChannel, fallbackProxy) }
                }
            }

            // 「自动更新 M3U」源：地址失效（404 / 连不上 / 播放清单损坏）时重新拉一次列表换新地址
            if (!isDecoderFailure) {
                val code = error.errorCode
                val addressFailed =
                    code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                        code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                        code == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                        code == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ||
                        code == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                        code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                        code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
                        code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED
                if (addressFailed) maybeRefreshAutoSource()
            }
        }
    }

    /**
     * 唯一的轨道数据来源：Player.Listener.onTracksChanged 回调里传入的 Tracks 快照。
     * - track 数量、编码、语言全部现场解析，不做任何硬编码
     * - 跳过 isSupported=false 的 group，避免把设备解不了的档位展示出来
     */
    private fun updateTrackState(tracks: Tracks?) {
        if (tracks == null) return
        val player = _exoPlayer.value ?: return

        val audioOptions = mutableListOf<TrackOption>()
        val subtitleOptions = mutableListOf<TrackOption>()
        val videoOptions = mutableListOf<VideoTrackOption>()
        var videoFormat: Format? = null
        var selectedAudioId: String? = null
        var selectedTextId: String? = null
        var selectedVideoId: String? = null

        tracks.groups.forEachIndexed { groupIndex, group ->
            if (!group.isSupported) return@forEachIndexed
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val id = "$groupIndex:$i"
                        videoOptions += VideoTrackOption(
                            id = id,
                            label = resolutionLabel(format),
                            detail = videoDetail(format),
                            trackGroup = group.mediaTrackGroup,
                            trackIndex = i,
                            width = format.width,
                            height = format.height,
                            bitrate = format.bitrate,
                            selected = group.isTrackSelected(i)
                        )
                        if (group.isTrackSelected(i)) {
                            selectedVideoId = id
                            videoFormat = format
                        }
                    }
                }

                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val id = "$groupIndex:$i"
                        audioOptions += TrackOption(
                            id = id,
                            label = audioLabel(format),
                            detail = audioDetail(format),
                            trackGroup = group.mediaTrackGroup,
                            trackIndex = i,
                            selected = group.isTrackSelected(i)
                        )
                        if (group.isTrackSelected(i)) selectedAudioId = id
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val id = "$groupIndex:$i"
                        subtitleOptions += TrackOption(
                            id = id,
                            label = format.label ?: languageName(format.language) ?: "字幕",
                            detail = buildString {
                                append(format.sampleMimeType ?: "文本字幕")
                                format.language?.let { append(" · ").append(languageName(it) ?: it) }
                                if (format.codecs?.contains("wvtt", true) == true) append(" · WebVTT")
                            },
                            trackGroup = group.mediaTrackGroup,
                            trackIndex = i,
                            selected = group.isTrackSelected(i)
                        )
                        if (group.isTrackSelected(i)) selectedTextId = id
                    }
                }
            }
        }

        // 直播切档时以解码器实际输出尺寸为准校正清晰度高亮，避免 720p 画面仍高亮 1080p
        val actualWidth = player.videoSize.width.takeIf { it > 0 }
        val actualHeight = player.videoSize.height.takeIf { it > 0 }
        selectedVideoId = VideoTrackMatch.bestId(
            currentId = selectedVideoId,
            candidates = videoOptions.map {
                VideoTrackMatch.Candidate(it.id, it.width, it.height)
            },
            videoWidth = actualWidth ?: 0,
            videoHeight = actualHeight ?: 0
        )
        if (selectedVideoId != null) {
            videoOptions.firstOrNull { it.id == selectedVideoId }?.let { option ->
                videoFormat = option.trackGroup.getFormat(option.trackIndex)
            }
        }

        // 有外部字幕且开启字幕时，若没有任何文本轨被选中，自动选中一条
        if (selectedTextId == null && subtitleOptions.isNotEmpty() &&
            _uiState.value.subtitleEnabled && externalSubtitleUri != null
        ) {
            val first = subtitleOptions.first()
            selectSubtitleInternal(first)
            selectedTextId = first.id
        }

        val videoInfo = videoFormat?.let { format ->
            VideoInfo(
                width = actualWidth ?: format.width.takeIf { it > 0 },
                height = actualHeight ?: format.height.takeIf { it > 0 },
                frameRate = measuredFps?.roundTo1Decimal() ?: format.frameRate.takeIf { it > 0 },
                bitrate = measuredBitrate ?: format.bitrate.takeIf { it > 0 },
                codecs = format.codecs,
                mimeType = format.sampleMimeType,
                container = inferContainer(currentChannel?.streamUrl, format),
                hdr = HdrDetection.classify(format),
                decoderMode = playerSettingsValue.decoderMode,
                audioLanguage = languageName(selectedAudioFormat(tracks)?.language),
                audioChannels = selectedAudioFormat(tracks)?.channelCount,
                audioCodecs = selectedAudioFormat(tracks)?.codecs ?: selectedAudioFormat(tracks)?.sampleMimeType,
                audioBitrate = selectedAudioFormat(tracks)?.bitrate?.takeIf { it > 0 },
                droppedFrames = 0
            )
        }

        _uiState.value = _uiState.value.copy(
            videoInfo = videoInfo,
            videoTracks = videoOptions,
            selectedVideoId = selectedVideoId,
            audioTracks = audioOptions,
            subtitleTracks = subtitleOptions,
            selectedAudioId = selectedAudioId,
            selectedSubtitleId = if (_uiState.value.subtitleEnabled) selectedTextId else "off"
        )
    }

    private fun resolutionLabel(format: Format): String {
        val height = format.height
        if (height <= 0) return "自动"
        return when {
            height >= 2160 -> "2160p (4K)"
            height >= 1440 -> "1440p"
            height >= 1080 -> "1080p"
            height >= 720 -> "720p"
            height >= 576 -> "576p"
            height >= 480 -> "480p"
            height >= 360 -> "360p"
            else -> "${height}p"
        }
    }

    private fun videoDetail(format: Format): String = buildString {
        if (format.width > 0 && format.height > 0) append("${format.width}×${format.height}")
        if (format.bitrate > 0) {
            if (isNotEmpty()) append(" · ")
            append(
                if (format.bitrate >= 1_000_000) "%.1f Mbps".format(format.bitrate / 1_000_000f)
                else "${format.bitrate / 1000} kbps"
            )
        }
        if (format.frameRate > 0) {
            if (isNotEmpty()) append(" · ")
            append("${"%.0f".format(format.frameRate)} FPS")
        }
        format.codecs?.let {
            if (isNotEmpty()) append(" · ")
            append(it)
        }
        if (isEmpty()) append(format.sampleMimeType ?: "未知编码")
    }

    private fun selectedAudioFormat(tracks: Tracks): Format? {
        tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO }?.let { group ->
            for (i in 0 until group.length) {
                if (group.isTrackSelected(i)) return group.getTrackFormat(i)
            }
        }
        return null
    }

    private fun inferContainer(url: String?, format: Format): String? {
        val lower = url?.lowercase()
        val byUrl = when {
            lower == null -> null
            lower.contains(".m3u8") -> "HLS (M3U8)"
            lower.contains(".mpd") -> "MPEG-DASH"
            lower.contains(".ts") -> "MPEG-TS"
            lower.contains(".mp4") -> "MP4"
            lower.contains(".mkv") -> "Matroska"
            else -> null
        }
        if (byUrl != null) return byUrl
        return format.sampleMimeType?.substringAfter('/')?.uppercase()
    }

    private fun audioLabel(format: Format): String {
        val language = languageName(format.language) ?: "未知语言"
        val channels = when (format.channelCount) {
            1 -> "1.0"
            2 -> "2.0"
            6 -> "5.1"
            8 -> "7.1"
            else -> format.channelCount.takeIf { it > 0 }?.let { "${it}ch" }
        }
        return if (channels != null) "$language $channels" else language
    }

    private fun audioDetail(format: Format): String = buildString {
        append(format.codecs ?: format.sampleMimeType ?: "未知编码")
        if (format.bitrate > 0) append(" · ${format.bitrate / 1000} kbps")
        if (format.channelCount > 0) append(" · ${format.channelCount} 声道")
        if (format.sampleRate > 0) append(" · ${format.sampleRate / 1000} kHz")
    }

    fun languageName(tag: String?): String? {
        if (tag.isNullOrBlank() || tag == "und") return null
        return runCatching { java.util.Locale.forLanguageTag(tag).displayLanguage }.getOrNull()
            ?.takeIf { it.isNotBlank() && it != "und" } ?: tag
    }

    // ===== 轨道切换 =====

    /**
     * 直播切换码率 / 音轨的“优雅”处理：
     * 1) 不重新 prepare、不 seek，只在现有 MediaSource 上换渲染轨道，尽量缩短黑屏
     * 2) 400ms 内连点只认第一次，避免 HLS 变体反复切换导致长时间重缓冲
     * 3) 切换期间只显示轻量“切换中”条，等 STATE_READY 自动消失；超时 2s 兜底清除
     * 4) 若切换后一直缓冲，用户可再点“自动”回到自适应，或点重连
     */
    private var lastTrackSwitchAt = 0L
    private var switchTimeoutJob: Job? = null

    private companion object {
        const val TAG = "SIPTV-Playback"
        const val STATS_SAMPLE_MS = 1000L
        /** 统计窗口：3 秒，既能实时跳动，又不会因为单个采样毛刺抖成噪声 */
        const val STATS_WINDOW_MS = 3000L
        /** 一条 AI 字幕没有新结果时保留多久，避免静音时一直挂在画面上 */
        const val AI_SUBTITLE_LINGER_MS = 9_000L
    }

    private fun canSwitchTrack(): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastTrackSwitchAt < 400) return false
        lastTrackSwitchAt = now
        return true
    }

    private fun beginTrackSwitch() {
        _uiState.value = _uiState.value.copy(isSwitchingTrack = true)
        switchTimeoutJob?.cancel()
        switchTimeoutJob = viewModelScope.launch {
            delay(2000)
            _uiState.value = _uiState.value.copy(isSwitchingTrack = false)
        }
    }

    fun selectVideo(option: VideoTrackOption) {
        val player = _exoPlayer.value ?: return
        if (!canSwitchTrack()) return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setOverrideForType(TrackSelectionOverride(option.trackGroup, option.trackIndex))
            .build()
        _uiState.value = _uiState.value.copy(selectedVideoId = option.id)
        beginTrackSwitch()
        // 选中态由 onTracksChanged 回填，避免用旧的 currentTracks 覆盖刚设置的选中项
    }

    /** 回到自适应码率（多码率直播的默认状态） */
    fun autoVideo() {
        val player = _exoPlayer.value ?: return
        if (!canSwitchTrack()) return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .build()
        _uiState.value = _uiState.value.copy(selectedVideoId = null)
        beginTrackSwitch()
    }

    fun selectAudio(option: TrackOption) {
        val player = _exoPlayer.value ?: return
        if (!canSwitchTrack()) return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setOverrideForType(TrackSelectionOverride(option.trackGroup, option.trackIndex))
            .build()
        _uiState.value = _uiState.value.copy(selectedAudioId = option.id)
        beginTrackSwitch()
    }

    private fun selectSubtitleInternal(option: TrackOption) {
        val player = _exoPlayer.value ?: return
        val params = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setOverrideForType(TrackSelectionOverride(option.trackGroup, option.trackIndex))
            .build()
        player.trackSelectionParameters = params
    }

    fun selectSubtitle(option: TrackOption) {
        selectSubtitleInternal(option)
        switchTimeoutJob?.cancel()
        _uiState.value = _uiState.value.copy(
            selectedSubtitleId = option.id,
            subtitleEnabled = true,
            isSwitchingTrack = false
        )
    }

    fun disableSubtitle() {
        val player = _exoPlayer.value ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        _uiState.value = _uiState.value.copy(selectedSubtitleId = "off", subtitleEnabled = false)
    }

    /** 回到“自动”字幕（有字幕则按语言偏好自动选，无字幕则等于关闭） */
    fun autoSubtitle() {
        val player = _exoPlayer.value ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        _uiState.value = _uiState.value.copy(selectedSubtitleId = null, subtitleEnabled = true)
    }

    // ===== 播放控制 =====

    fun togglePlayPause() {
        val player = _exoPlayer.value ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun playNext() {
        navigate(1)
    }

    fun playPrevious() {
        navigate(-1)
    }

    private fun navigate(offset: Int) {
        val state = _uiState.value
        val channel = state.channel ?: return
        val list = channelListCache
        if (list.isEmpty()) return
        // 列表里同一频道只保留一条（多源合并），当前正在播的可能是它的某条线路，
        // 所以除主 id 外还要比对 lines 与频道名，否则上一台/下一台会错误地跳到第一个频道
        val index = list.indexOfFirst {
            it.id == channel.id ||
                it.lines.any { line -> line.channelId == channel.id } ||
                normalizeChannelName(it.name) == normalizeChannelName(channel.name)
        }.let {
            if (it < 0) 0 else it
        }
        val next = list[(index + offset + list.size) % list.size]
        openChannel(next.id)
    }

    /**
     * 「自动更新 M3U」源的自愈：重新下载该源的列表，按频道 id / 频道名找回新地址再重播。
     * 只有这类源会触发，普通源保持原样。
     */
    private fun maybeRefreshAutoSource() {
        val channel = currentChannel ?: return
        if (autoSourceRefreshing) return
        autoSourceRefreshing = true
        viewModelScope.launch {
            try {
                val source = runCatching { container.sourceRepository.getSource(channel.sourceId) }
                    .getOrNull()
                if (source == null || source.type != SourceType.AUTO_M3U) return@launch
                Log.i(TAG, "auto source refresh for ${channel.name}")
                _uiState.value = _uiState.value.copy(isBuffering = true)
                val result = container.sourceRepository.refreshAutoSource(channel.sourceId)
                if (result !is ImportResult.Success) {
                    Log.w(TAG, "auto source refresh failed: ${result}")
                    return@launch
                }
                // 列表刷新时按名匹配保留了频道 id，优先按 id 取回更新后的地址
                val byId = runCatching { channelRepository.getChannel(channel.id) }.getOrNull()
                val updated = when {
                    byId != null && byId.streamUrl != channel.streamUrl -> byId
                    else -> runCatching {
                        channelRepository.findChannelByName(channel.sourceId, channel.name)
                    }.getOrNull()
                }
                if (updated == null || updated.streamUrl == channel.streamUrl) {
                    Log.w(TAG, "auto source refresh: no new address for ${channel.name}")
                    return@launch
                }
                Log.i(TAG, "auto source refresh: ${channel.name} -> ${updated.streamUrl}")
                currentChannel = updated
                _uiState.value = _uiState.value.copy(
                    channel = updated,
                    channelLines = updated.lines,
                    currentLineId = updated.id,
                    errorMessage = null,
                    isBuffering = true
                )
                _exoPlayer.value?.stop()
                val inline = InlineProxyLinkParser.parse(updated.streamUrl)
                val playbackChannel =
                    inline?.let { updated.copy(streamUrl = it.targetUrl) } ?: updated
                val proxy = resolveProxy(updated)
                startPlayback(playbackChannel, proxy)
                if (_uiState.value.errorMessage == null) startAiSubtitle()
            } catch (e: Exception) {
                Log.e(TAG, "auto source refresh crashed for ${channel.name}", e)
            } finally {
                autoSourceRefreshing = false
            }
        }
    }

    fun retry() {
        val channel = currentChannel ?: return
        val player = _exoPlayer.value ?: return
        _uiState.value = _uiState.value.copy(errorMessage = null, isBuffering = true)
        player.stop()
        viewModelScope.launch {
            val inline = InlineProxyLinkParser.parse(channel.streamUrl)
            val playbackChannel = inline?.let { channel.copy(streamUrl = it.targetUrl) } ?: channel
            val proxy = resolveProxy(channel)
            startPlayback(playbackChannel, proxy)
            if (_uiState.value.errorMessage == null) startAiSubtitle()
        }
    }

    fun seekToLive() {
        val player = _exoPlayer.value ?: return
        if (player.isCurrentMediaItemLive && player.isCurrentMediaItemSeekable) {
            player.seekToDefaultPosition()
        }
    }

    // ===== AI 字幕 =====

    /** 本地模式：PCM 直接喂给 SenseVoice + VAD，完全离线。 */
    private fun startAiSubtitle() {
        stopAiSubtitle()
        val config = aiSubtitleConfig
        if (!config.isUsable()) return
        startLocalAiSubtitle(config)
    }

    private fun startLocalAiSubtitle(config: AiSubtitleConfig) {
        if (!LocalSubtitleModels.isAsrReady(context)) {
            _uiState.value = _uiState.value.copy(
                aiSubtitle = null,
                aiSubtitleStatus = "离线识别模型未下载，请到「我的」→ AI 字幕下载模型"
            )
            return
        }
        // 识别模型要占约 250MB；内存不够时先不加载，只提示，避免加载到一半被系统杀掉
        LocalSubtitleModels.memoryBlockedReason(context)?.let { reason ->
            _uiState.value = _uiState.value.copy(aiSubtitle = null, aiSubtitleStatus = reason)
            return
        }
        val engine = LocalSubtitleEngine(
            context = context,
            config = config,
            onLine = { line ->
                viewModelScope.launch(Dispatchers.Main) {
                    showAiSubtitle(line, aiSubtitleToken.incrementAndGet())
                }
            },
            onStatus = { status ->
                viewModelScope.launch(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(aiSubtitleStatus = status)
                }
            }
        )
        localSubtitleEngine = engine
        AiSubtitleAudioTap.start(chunkMillis = 100) { pcm ->
            engine.acceptPcm(pcm)
        }
        engine.start()
    }

    private fun showAiSubtitle(line: AiSubtitleLine, token: Long) {
        if (token != aiSubtitleToken.get()) return
        _uiState.value = _uiState.value.copy(aiSubtitle = line, aiSubtitleStatus = null)
        aiSubtitleClearJob?.cancel()
        aiSubtitleClearJob = viewModelScope.launch {
            delay(AI_SUBTITLE_LINGER_MS)
            if (token == aiSubtitleToken.get()) {
                _uiState.value = _uiState.value.copy(aiSubtitle = null)
            }
        }
    }

    private fun stopAiSubtitle() {
        aiSubtitleClearJob?.cancel()
        aiSubtitleClearJob = null
        localSubtitleEngine?.stop()
        localSubtitleEngine = null
        AiSubtitleAudioTap.stop()
        aiSubtitleToken.incrementAndGet()
        if (_uiState.value.aiSubtitle != null || _uiState.value.aiSubtitleStatus != null) {
            _uiState.value = _uiState.value.copy(
                aiSubtitle = null,
                aiSubtitleStatus = null
            )
        }
    }

    // ===== 字幕样式 =====

    fun setSubtitleFontSize(size: Int) = viewModelScope.launch { settingsDataStore.setSubtitleFontSize(size) }

    fun setSubtitleColor(argb: Long) = viewModelScope.launch { settingsDataStore.setSubtitleColor(argb) }

    fun setSubtitleOutline(enabled: Boolean) =
        viewModelScope.launch { settingsDataStore.setSubtitleOutline(enabled) }

    fun setSubtitleBackgroundAlpha(alpha: Float) =
        viewModelScope.launch { settingsDataStore.setSubtitleBackgroundAlpha(alpha) }

    fun setSubtitlePosition(position: Float) =
        viewModelScope.launch { settingsDataStore.setSubtitlePosition(position) }

    fun setAiSubtitleConfig(config: AiSubtitleConfig) =
        viewModelScope.launch { settingsDataStore.setAiSubtitleConfig(config) }

    fun setAiSubtitleAlpha(alpha: Float) =
        viewModelScope.launch { settingsDataStore.setAiSubtitleAlpha(alpha) }

    fun setAiSubtitleFontScale(scale: Float) =
        viewModelScope.launch { settingsDataStore.setAiSubtitleFontScale(scale) }

    fun setAiSubtitleVerticalPosition(position: Float) =
        viewModelScope.launch { settingsDataStore.setAiSubtitleVerticalPosition(position) }

    fun setAiSubtitleHorizontalPosition(position: Float) =
        viewModelScope.launch { settingsDataStore.setAiSubtitleHorizontalPosition(position) }

    fun setAiSubtitleWidthDp(width: Float) =
        viewModelScope.launch { settingsDataStore.setAiSubtitleWidthDp(width) }

    fun setAiSubtitleHeightDp(height: Float) =
        viewModelScope.launch { settingsDataStore.setAiSubtitleHeightDp(height) }

    /** 播放页 / 全屏页 AI 字幕开关：先同步 UI 状态，避免竖屏关闭后横屏仍显示旧字幕 */
    fun toggleAiSubtitle() {
        val target = !_uiState.value.aiSubtitleEnabled
        aiSubtitleConfig = aiSubtitleConfig.copy(enabled = target)
        _uiState.value = _uiState.value.copy(
            aiSubtitleEnabled = target,
            aiSubtitleConfig = aiSubtitleConfig,
            aiSubtitle = if (target) _uiState.value.aiSubtitle else null,
            aiSubtitleStatus = if (target) _uiState.value.aiSubtitleStatus else null
        )
        if (currentChannel != null) startAiSubtitle()
        viewModelScope.launch {
            settingsDataStore.setAiSubtitleConfig(aiSubtitleConfig)
        }
    }

    /** 播放页 / 全屏页切换画面比例 */
    fun setAspectRatio(mode: AspectRatioMode) {
        viewModelScope.launch { settingsDataStore.setAspectRatio(mode) }
    }

    /** 导入外部字幕（SRT / WebVTT），复制到应用私有目录并重新装载媒体项 */
    fun importExternalSubtitle(uri: Uri) {
        val channel = currentChannel ?: return
        viewModelScope.launch {
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "subtitle.srt"
                    val extension = name.substringAfterLast('.', "srt").lowercase()
                    val mime = if (extension == "vtt") MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
                    val dir = File(context.filesDir, "subtitles").apply { mkdirs() }
                    val target = File(dir, "external_${System.currentTimeMillis()}.$extension")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("无法读取字幕文件")
                    Triple(target.absolutePath, mime, name)
                }
            }
            copied.onSuccess { (path, mime, name) ->
                externalSubtitleUri = path
                externalSubtitleMime = mime
                externalSubtitleLabel = name
                _uiState.value = _uiState.value.copy(
                    externalSubtitleName = name,
                    subtitleEnabled = true,
                    selectedSubtitleId = "external"
                )
                val player = ensurePlayer()
                val route = currentRoute ?: resolveRoute(channel.streamUrl, currentProxy)
                val item = buildMediaItem(channel, route.url)
                player.setMediaSource(
                    if (currentRtspMpegTs) createRtspTsMediaSource(item, currentProxy, playerSettingsValue)
                    else createMediaSource(item, route, currentProxy)
                )
                player.prepare()
                player.playWhenReady = true
            }
        }
    }

    // ===== EPG =====

    private fun loadEpg(channel: Channel) {
        epgJob?.cancel()
        lastEpgPrograms = emptyList()
        _uiState.value = _uiState.value.copy(epgNow = null, epgUpcoming = emptyList(), epgPrograms = emptyList())
        epgJob = viewModelScope.launch {
            try {
                loadEpgBlock(channel)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "loadEpg failed channel=${channel.id}", e)
            }
        }
    }

    private suspend fun loadEpgBlock(channel: Channel) {
        // 节目单只是增强信息：任何异常（含第三方工具类的初始化失败）都不该把播放页带走
        try {
            // 节目单匹配要遍历整份 EPG 的频道，放到后台线程，别占着主线程
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                loadEpgBlockOrThrow(channel)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e("SIPTV-Playback", "loadEpgBlock failed channel=${channel.name}", t)
            com.iptv.player.core.util.CrashLogger.record(context, "epg-error", t)
        }
    }

    private suspend fun loadEpgBlockOrThrow(channel: Channel) {
        // 允许多个节目单源同时生效：没绑定具体源时逐个尝试，第一个真有节目的源胜出
        val epgSourceIds = epgRepository.resolveEpgSourceIds(channel.sourceId)
        if (epgSourceIds.isEmpty()) return
        // 回看窗口内（默认 7 天）的节目都要取，节目单才能给已播节目提供回看
        val windowDays = CatchupResolver.windowDays(channel.catchupDays)
        val fromTime = System.currentTimeMillis() - windowDays * 24L * 60L * 60L * 1000L
        var hitSourceId: Long? = null
        var hitChannelId: String? = null
        for (epgSourceId in epgSourceIds) {
            // 兜底匹配：M3U 的 tvg-id 往往为空或与 XMLTV 命名体系不一致，
            // 这里在播放时按名称再做一次匹配并把结果写回数据库，下次进页面就是直接命中
            val epgChannelId = runCatching {
                epgRepository.ensureMappedFor(
                    epgSourceId = epgSourceId,
                    channelId = channel.id,
                    name = channel.name,
                    tvgId = channel.tvgId,
                    tvgName = channel.tvgName,
                    epgChannelId = channel.epgChannelId
                )
            }.getOrNull() ?: continue
            // 匹配到名字不算数，得真有节目才用这个源
            val programs = runCatching {
                epgRepository.programsForChannel(epgSourceId, epgChannelId, fromTime, 1)
            }.getOrNull()
            if (programs.isNullOrEmpty()) continue
            hitSourceId = epgSourceId
            hitChannelId = epgChannelId
            break
        }
        val epgSourceId = hitSourceId ?: return
        val epgChannelId = hitChannelId ?: return
        channelListCache = channelListCache.map { existing ->
            if (existing.id == channel.id && existing.epgChannelId == null) {
                existing.copy(epgChannelId = epgChannelId)
            } else existing
        }
        epgRepository.observePrograms(
            epgSourceId = epgSourceId,
            channelId = epgChannelId,
            fromTime = fromTime
        ).collect { programs ->
            lastEpgPrograms = programs
            refreshEpgWindow()
        }
    }

    private fun refreshEpgWindow() {
        val now = System.currentTimeMillis()
        val programs = lastEpgPrograms
        if (programs.isEmpty()) return
        val current = programs.firstOrNull { it.startTime <= now && it.endTime > now }
        val upcoming = programs.filter { it.startTime > now }.take(8)
        val sorted = programs.sortedBy { it.startTime }
        _uiState.value = _uiState.value.copy(
            epgNow = current,
            epgUpcoming = upcoming,
            epgPrograms = sorted
        )
    }

    // ===== 生命周期 =====

    fun onPauseCalled() {
        val player = _exoPlayer.value
        if (player != null) {
            player.pause()
            player.playWhenReady = false
        }
        saveWatchDuration()
    }

    /**
     * 完全停止预览并清空当前频道。
     *
     * 仅 pause 时 ExoPlayer 仍持有媒体与音频焦点，页面被导航保存后
     * 可能继续出声；离开播放页时必须 stop + clear，并把当前频道
     * 置空，下一次进入才会重新走 openChannel 加载。
     */
    fun stopPreview() {
        saveWatchDuration()
        statsJob?.cancel()
        epgJob?.cancel()
        channelListJob?.cancel()
        aiSubtitleClearJob?.cancel()
        stopAiSubtitle()
        _exoPlayer.value?.let { player ->
            player.pause()
            player.stop()
            player.clearMediaItems()
        }
        currentChannel = null
        currentRoute = null
        currentProxy = null
        currentRtspMpegTs = false
        externalSubtitleUri = null
        externalSubtitleMime = null
        externalSubtitleLabel = null
        _uiState.value = PlayerUiState(
            aiSubtitleEnabled = aiSubtitleConfig.enabled,
            aiSubtitleConfig = aiSubtitleConfig
        )
    }

    private fun saveWatchDuration() {
        val channel = currentChannel ?: return
        if (sessionStartMs == 0L) return
        val duration = System.currentTimeMillis() - sessionStartMs
        sessionStartMs = 0
        if (duration > 3000) {
            viewModelScope.launch { channelRepository.recordPlayback(channel, duration) }
        }
    }

    override fun onCleared() {
        statsJob?.cancel()
        stopAiSubtitle()
        saveWatchDuration()
        _exoPlayer.value?.let { player ->
            player.removeListener(playerListener)
            player.removeAnalyticsListener(analyticsListener)
            player.release()
        }
        _exoPlayer.value = null
        super.onCleared()
    }
}

/** 网页频道：H5 直播页地址 + 频道名，供 WebPlayerActivity 打开 */
data class WebPageTarget(
    val channelId: Long,
    val name: String,
    val url: String
)
