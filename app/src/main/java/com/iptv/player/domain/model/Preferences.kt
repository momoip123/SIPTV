package com.iptv.player.domain.model

/** 播放器相关设置，由 DataStore 持久化 */
data class PlayerSettings(
    val decoderMode: DecoderMode = DecoderMode.AUTO,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val autoNextChannel: Boolean = false,
    val autoResumeLastChannel: Boolean = false,
    val audioLanguage: String = "auto",
    val subtitleLanguage: String = "auto",
    val bufferForLiveMs: Int = 1500,
    val bufferForPlaybackMs: Int = 2000,
    val connectTimeoutMs: Int = 8000,
    val readTimeoutMs: Int = 8000,
    /** RTSP 强制 RTP-over-RTSP（TCP）；绑定代理时会自动启用，避免 UDP 媒体流绕过代理 */
    val rtspForceTcp: Boolean = false
)

/** 字幕样式设置，真实作用于播放器字幕渲染 */
data class SubtitleStyle(
    val fontSizeSp: Int = 18,
    val textColorArgb: Long = 0xFFFFFFFF,
    val outlineEnabled: Boolean = true,
    val backgroundColorAlpha: Float = 0.6f,
    val verticalPosition: Float = 0.9f
)

/** 频道列表排列方式 */
enum class ChannelLayout {
    /** 现有单列列表：台标 + 频道名 + 当前节目 */
    LIST,
    /** 双列 16:9 大图卡片 */
    POSTER,
    /** 四列台标宫格 */
    LOGO_GRID
}

/** 应用级偏好 */
data class AppPreferences(
    val appLanguage: String = "system",
    val channelSort: ChannelSort = ChannelSort.DEFAULT,
    /** 频道页排列方式，默认沿用现有单列列表 */
    val channelLayout: ChannelLayout = ChannelLayout.LIST,
    /** 用户在「我的」里配置的天气 API 地址列表；按列表顺序依次尝试 */
    val weatherApiUrls: List<String> = emptyList(),
)
