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

/** 频道页分类的排列方式 */
enum class ChannelGroupMode {
    /** 合并同名分类：多个源里都叫「央视」的频道并进同一个 Tab（默认，历史行为） */
    MERGED,
    /** 按源内顺序：严格按每个源文件里分类出现的先后依次排，不同源的同名分类各占一个 Tab */
    SOURCE_ORDER
}

/** 应用级偏好 */
data class AppPreferences(
    val appLanguage: String = "system",
    val channelSort: ChannelSort = ChannelSort.DEFAULT,
    /** 频道页排列方式，默认沿用现有单列列表 */
    val channelLayout: ChannelLayout = ChannelLayout.LIST,
    /** 频道页分类方式：合并同名分类 / 按源内分类顺序 */
    val channelGroupMode: ChannelGroupMode = ChannelGroupMode.MERGED,
    /** 用户在「我的」里配置的天气 API 地址列表；按列表顺序依次尝试 */
    val weatherApiUrls: List<String> = emptyList(),
)
