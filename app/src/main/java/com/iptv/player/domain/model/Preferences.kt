package com.iptv.player.domain.model

/** 播放器相关设置，由 DataStore 持久化 */
data class PlayerSettings(
    val decoderMode: DecoderMode = DecoderMode.HARDWARE,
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
    val verticalPosition: Float = 0.9f,
    /** AI 字幕覆盖层整体透明度，1f 为完全不透明 */
    val aiSubtitleAlpha: Float = 1f,
    /** AI 字幕字号相对倍数，1f 为默认 */
    val aiSubtitleFontScale: Float = 1f,
    /** AI 字幕框中心在屏幕上的纵向位置，0f 顶部、1f 底部 */
    val aiSubtitleVerticalPosition: Float = 0.9f,
    /** AI 字幕框中心在屏幕上的横向位置，0f 左侧、1f 右侧 */
    val aiSubtitleHorizontalPosition: Float = 0.5f,
    /** AI 字幕框宽度，单位 dp */
    val aiSubtitleWidthDp: Float = 520f,
    /** AI 字幕框高度，单位 dp */
    val aiSubtitleHeightDp: Float = 84f
)

/** AI 字幕配置：本地 SenseVoice 识别 + ML Kit 本地翻译，完全离线。 */
data class AiSubtitleConfig(
    val enabled: Boolean = false,
    /** auto / zh / en / ja；auto 表示由模型自动判断 */
    val sourceLanguage: String = "auto",
    /** zh / en / ja；双语开启时显示在原文下方 */
    val targetLanguage: String = "en",
    /** true：原文 + 译文；false：只显示识别出的原文 */
    val bilingual: Boolean = true
) {
    fun isUsable(): Boolean = enabled
}

/** 频道列表排列方式 */
enum class ChannelLayout {
    /** 现有单列列表：台标 + 频道名 + 当前节目 */
    LIST,
    /** 双列 16:9 大图卡片 */
    POSTER,
    /** 四列台标宫格 */
    LOGO_GRID,
    /** 双列瀑布卡片，实时画面每 30 秒刷新 */
    LIVE_WALL
}

/** 应用级偏好 */
data class AppPreferences(
    val appLanguage: String = "system",
    val channelSort: ChannelSort = ChannelSort.DEFAULT,
    /** 频道页排列方式，默认沿用现有单列列表 */
    val channelLayout: ChannelLayout = ChannelLayout.LIST,
    /** 用户在「我的」里配置的天气 API 地址列表；按列表顺序依次尝试 */
    val weatherApiUrls: List<String> = emptyList(),
    /** 用户在「我的」里配置的 AI 字幕接口 */
    val aiSubtitle: AiSubtitleConfig = AiSubtitleConfig()
)
