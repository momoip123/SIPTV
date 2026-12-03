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
    val backgroundColorAlpha: Float = 0.35f,
    val verticalPosition: Float = 0.9f
)

/** AI 字幕引擎：本地离线，或调用 OpenAI 兼容的云端接口。 */
enum class AiSubtitleEngine {
    LOCAL,
    CLOUD
}

/** AI 字幕接口配置。本地引擎不读取 baseUrl / apiKey。 */
data class AiSubtitleConfig(
    val enabled: Boolean = false,
    val engine: AiSubtitleEngine = AiSubtitleEngine.LOCAL,
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val asrModel: String = "whisper-1",
    val translationModel: String = "gpt-4o-mini",
    /** 云端单目标语言；zh / en / ja ...；auto 表示跟随 App 语言 */
    val targetLanguage: String = "auto",
    /** 本地多目标语言；按顺序显示译文，原文语言会自动跳过 */
    val targetLanguages: List<String> = listOf("zh", "en", "ja"),
    /** true：原文 + 译文；false：只显示识别出的原文 */
    val bilingual: Boolean = true,
    val asrPath: String = "/audio/transcriptions",
    val translationPath: String = "/chat/completions"
) {
    fun isUsable(): Boolean = enabled && when (engine) {
        AiSubtitleEngine.LOCAL -> true
        AiSubtitleEngine.CLOUD -> baseUrl.trim().isNotEmpty()
    }
}

/** 应用级偏好 */
data class AppPreferences(
    val themeMode: ThemeModeOption = ThemeModeOption.LIGHT,
    val appLanguage: String = "system",
    val channelSort: ChannelSort = ChannelSort.DEFAULT,
    /** 用户在「我的」里配置的天气 API 地址列表；按列表顺序依次尝试 */
    val weatherApiUrls: List<String> = emptyList(),
    /** 用户在「我的」里配置的 AI 字幕接口 */
    val aiSubtitle: AiSubtitleConfig = AiSubtitleConfig()
)
