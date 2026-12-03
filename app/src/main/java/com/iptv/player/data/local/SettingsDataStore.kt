package com.iptv.player.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.json.JSONArray
import androidx.datastore.preferences.preferencesDataStore
import com.iptv.player.domain.model.AppPreferences
import com.iptv.player.domain.model.AiSubtitleConfig
import com.iptv.player.domain.model.AiSubtitleEngine
import com.iptv.player.domain.model.AspectRatioMode
import com.iptv.player.domain.model.ChannelSort
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.domain.model.PlayerSettings
import com.iptv.player.domain.model.SubtitleStyle
import com.iptv.player.domain.model.ThemeModeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "iptv_preferences")

private fun parseWeatherApiUrls(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                array.optString(index).trim().takeIf { it.isNotEmpty() }?.let(::add)
            }
        }
    }.getOrDefault(emptyList())
}

/**
 * DataStore 封装：用户偏好统一入口，避免各页面自行读写 SharedPreferences。
 */
class SettingsDataStore(private val context: Context) {

    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val appLanguage = stringPreferencesKey("app_language")
        val channelSort = stringPreferencesKey("channel_sort")

        val decoderMode = stringPreferencesKey("decoder_mode")
        val aspectRatio = stringPreferencesKey("aspect_ratio")
        val autoNextChannel = booleanPreferencesKey("auto_next_channel")
        val autoResumeLast = booleanPreferencesKey("auto_resume_last_channel")
        val audioLanguage = stringPreferencesKey("audio_language")
        val subtitleLanguage = stringPreferencesKey("subtitle_language")
        val bufferLive = intPreferencesKey("buffer_live_ms")
        val bufferPlayback = intPreferencesKey("buffer_playback_ms")
        val connectTimeout = intPreferencesKey("connect_timeout_ms")
        val readTimeout = intPreferencesKey("read_timeout_ms")

        val subtitleFontSize = intPreferencesKey("subtitle_font_size")
        val subtitleColor = longPreferencesKey("subtitle_color")
        val subtitleOutline = booleanPreferencesKey("subtitle_outline")
        val subtitleBackgroundAlpha = floatPreferencesKey("subtitle_bg_alpha")
        val subtitlePosition = floatPreferencesKey("subtitle_position")
        val aiSubtitleAlpha = floatPreferencesKey("ai_subtitle_alpha")
        val aiSubtitleFontScale = floatPreferencesKey("ai_subtitle_font_scale")
        val aiSubtitleVerticalPosition = floatPreferencesKey("ai_subtitle_vertical_position")
        val aiSubtitleHorizontalPosition = floatPreferencesKey("ai_subtitle_horizontal_position")
        val aiSubtitleWidthDp = floatPreferencesKey("ai_subtitle_width_dp")
        val aiSubtitleHeightDp = floatPreferencesKey("ai_subtitle_height_dp")

        val selectedSourceId = longPreferencesKey("selected_source_id")

        /** 频道页上次选中的分组名（"全部" 用空串表示），用于重进 App 时恢复 */
        val selectedChannelGroup = stringPreferencesKey("selected_channel_group")

        /** 本地台标文件夹（SAF 树 URI），空表示未选择 */
        val logoFolderUri = stringPreferencesKey("logo_folder_uri")

        /** 代理配置列表 JSON */
        val proxyProfiles = stringPreferencesKey("proxy_profiles")

        /** RTSP 是否强制 TCP（RTP over RTSP） */
        val rtspForceTcp = booleanPreferencesKey("rtsp_force_tcp")

        /** 旧版单接口配置，保留用于迁移 */
        val legacyWeatherApiUrl = stringPreferencesKey("weather_api_url")

        /** 用户自定义天气 API 地址列表（JSON 数组，完整 URL 可含 Key） */
        val weatherApiUrls = stringPreferencesKey("weather_api_urls")

        val aiSubtitleEnabled = booleanPreferencesKey("ai_subtitle_enabled")
        val aiSubtitleEngine = stringPreferencesKey("ai_subtitle_engine")
        val aiSubtitleSourceLanguage = stringPreferencesKey("ai_subtitle_source_language")
        val aiSubtitleTargetLanguage = stringPreferencesKey("ai_subtitle_target_language")
        val aiSubtitleBilingual = booleanPreferencesKey("ai_subtitle_bilingual")
        val aiSubtitleBaseUrl = stringPreferencesKey("ai_subtitle_base_url")
        val aiSubtitleApiKey = stringPreferencesKey("ai_subtitle_api_key")
        val aiSubtitleAsrModel = stringPreferencesKey("ai_subtitle_asr_model")
        val aiSubtitleTranslationModel = stringPreferencesKey("ai_subtitle_translation_model")
        val aiSubtitleAsrPath = stringPreferencesKey("ai_subtitle_asr_path")
        val aiSubtitleTranslationPath = stringPreferencesKey("ai_subtitle_translation_path")
    }

    val appPreferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = runCatching {
                ThemeModeOption.valueOf(prefs[Keys.themeMode] ?: ThemeModeOption.LIGHT.name)
            }.getOrDefault(ThemeModeOption.LIGHT),
            appLanguage = prefs[Keys.appLanguage] ?: "system",
            channelSort = runCatching {
                ChannelSort.valueOf(prefs[Keys.channelSort] ?: ChannelSort.DEFAULT.name)
            }.getOrDefault(ChannelSort.DEFAULT),
            weatherApiUrls = parseWeatherApiUrls(prefs[Keys.weatherApiUrls]).ifEmpty {
                listOfNotNull(prefs[Keys.legacyWeatherApiUrl]?.trim()?.takeIf { it.isNotEmpty() })
            },
            aiSubtitle = AiSubtitleConfig(
                enabled = prefs[Keys.aiSubtitleEnabled] ?: false,
                engine = runCatching {
                    AiSubtitleEngine.valueOf(
                        prefs[Keys.aiSubtitleEngine] ?: AiSubtitleEngine.LOCAL.name
                    )
                }.getOrDefault(AiSubtitleEngine.LOCAL),
                sourceLanguage = prefs[Keys.aiSubtitleSourceLanguage] ?: "auto",
                targetLanguage = prefs[Keys.aiSubtitleTargetLanguage] ?: "en",
                bilingual = prefs[Keys.aiSubtitleBilingual] ?: true,
                baseUrl = prefs[Keys.aiSubtitleBaseUrl] ?: "https://api.openai.com/v1",
                apiKey = prefs[Keys.aiSubtitleApiKey].orEmpty(),
                asrModel = prefs[Keys.aiSubtitleAsrModel] ?: "whisper-1",
                translationModel = prefs[Keys.aiSubtitleTranslationModel] ?: "gpt-4o-mini",
                asrPath = prefs[Keys.aiSubtitleAsrPath] ?: "/audio/transcriptions",
                translationPath = prefs[Keys.aiSubtitleTranslationPath] ?: "/chat/completions"
            )
        )
    }

    val playerSettings: Flow<PlayerSettings> = context.dataStore.data.map { prefs ->
        PlayerSettings(
            decoderMode = runCatching {
                DecoderMode.valueOf(prefs[Keys.decoderMode] ?: DecoderMode.HARDWARE.name)
            }.getOrDefault(DecoderMode.HARDWARE),
            aspectRatioMode = runCatching {
                AspectRatioMode.valueOf(prefs[Keys.aspectRatio] ?: AspectRatioMode.FIT.name)
            }.getOrDefault(AspectRatioMode.FIT),
            autoNextChannel = prefs[Keys.autoNextChannel] ?: false,
            autoResumeLastChannel = prefs[Keys.autoResumeLast] ?: false,
            audioLanguage = prefs[Keys.audioLanguage] ?: "auto",
            subtitleLanguage = prefs[Keys.subtitleLanguage] ?: "auto",
            bufferForLiveMs = prefs[Keys.bufferLive] ?: 1500,
            bufferForPlaybackMs = prefs[Keys.bufferPlayback] ?: 2000,
            connectTimeoutMs = prefs[Keys.connectTimeout] ?: 8000,
            readTimeoutMs = prefs[Keys.readTimeout] ?: 8000,
            rtspForceTcp = prefs[Keys.rtspForceTcp] ?: false
        )
    }

    val subtitleStyle: Flow<SubtitleStyle> = context.dataStore.data.map { prefs ->
        SubtitleStyle(
            fontSizeSp = prefs[Keys.subtitleFontSize] ?: 18,
            textColorArgb = prefs[Keys.subtitleColor] ?: 0xFFFFFFFF,
            outlineEnabled = prefs[Keys.subtitleOutline] ?: true,
            // 旧版默认 35% 太浅；升级后把仍停留在旧默认值的用户提升到 60%，自定义值保持不变
            backgroundColorAlpha = (prefs[Keys.subtitleBackgroundAlpha] ?: 0.6f)
                .let { if (it == 0.35f) 0.6f else it },
            verticalPosition = prefs[Keys.subtitlePosition] ?: 0.9f,
            aiSubtitleAlpha = prefs[Keys.aiSubtitleAlpha] ?: 1f,
            aiSubtitleFontScale = (prefs[Keys.aiSubtitleFontScale] ?: 1f).coerceIn(0.7f, 1.6f),
            aiSubtitleVerticalPosition =
                (prefs[Keys.aiSubtitleVerticalPosition] ?: 0.9f).coerceIn(0f, 1f),
            aiSubtitleHorizontalPosition =
                (prefs[Keys.aiSubtitleHorizontalPosition] ?: 0.5f).coerceIn(0f, 1f),
            aiSubtitleWidthDp =
                (prefs[Keys.aiSubtitleWidthDp] ?: 520f).coerceIn(160f, 900f),
            aiSubtitleHeightDp =
                (prefs[Keys.aiSubtitleHeightDp] ?: 84f).coerceIn(44f, 260f)
        )
    }

    val selectedSourceId: Flow<Long?> = context.dataStore.data.map { it[Keys.selectedSourceId] }

    /** 上次选中的分组；空串代表「全部」 */
    val selectedChannelGroup: Flow<String?> = context.dataStore.data.map {
        it[Keys.selectedChannelGroup]?.takeIf { group -> group.isNotBlank() }
    }

    /** 代理配置 JSON，空表示未配置 */
    val proxyProfilesJson: Flow<String?> = context.dataStore.data.map { it[Keys.proxyProfiles] }

    suspend fun setProxyProfilesJson(json: String?) {
        edit { prefs ->
            if (json.isNullOrBlank()) prefs.remove(Keys.proxyProfiles) else prefs[Keys.proxyProfiles] = json
        }
    }

    /** 台标文件夹树 URI */
    val logoFolderUri: Flow<String?> = context.dataStore.data.map {
        it[Keys.logoFolderUri]?.takeIf { uri -> uri.isNotBlank() }
    }

    suspend fun setLogoFolderUri(uri: String?) {
        edit { prefs ->
            if (uri.isNullOrBlank()) prefs.remove(Keys.logoFolderUri) else prefs[Keys.logoFolderUri] = uri
        }
    }

    suspend fun setSelectedChannelGroup(group: String?) {
        edit { prefs ->
            if (group.isNullOrBlank()) prefs.remove(Keys.selectedChannelGroup)
            else prefs[Keys.selectedChannelGroup] = group
        }
    }

    suspend fun setThemeMode(mode: ThemeModeOption) = edit { it[Keys.themeMode] = mode.name }

    suspend fun setAppLanguage(tag: String) = edit { it[Keys.appLanguage] = tag }

    suspend fun setChannelSort(sort: ChannelSort) = edit { it[Keys.channelSort] = sort.name }

    suspend fun setWeatherApiUrls(urls: List<String>) = edit {
        val cleaned = urls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) {
            it.remove(Keys.weatherApiUrls)
        } else {
            it[Keys.weatherApiUrls] = JSONArray(cleaned).toString()
        }
        // 写入新列表后不再保留旧版单接口，避免迁移逻辑重复补回
        it.remove(Keys.legacyWeatherApiUrl)
    }

    suspend fun setAiSubtitleConfig(config: AiSubtitleConfig) = edit {
        it[Keys.aiSubtitleEnabled] = config.enabled
        it[Keys.aiSubtitleEngine] = config.engine.name
        it[Keys.aiSubtitleSourceLanguage] =
            config.sourceLanguage.trim().ifEmpty { "auto" }
        it[Keys.aiSubtitleTargetLanguage] =
            config.targetLanguage.trim().ifEmpty { "en" }
        it[Keys.aiSubtitleBilingual] = config.bilingual
        it[Keys.aiSubtitleBaseUrl] =
            config.baseUrl.trim().ifEmpty { "https://api.openai.com/v1" }
        it[Keys.aiSubtitleApiKey] = config.apiKey.trim()
        it[Keys.aiSubtitleAsrModel] =
            config.asrModel.trim().ifEmpty { "whisper-1" }
        it[Keys.aiSubtitleTranslationModel] =
            config.translationModel.trim().ifEmpty { "gpt-4o-mini" }
        it[Keys.aiSubtitleAsrPath] =
            config.asrPath.trim().ifEmpty { "/audio/transcriptions" }
        it[Keys.aiSubtitleTranslationPath] =
            config.translationPath.trim().ifEmpty { "/chat/completions" }
    }

    suspend fun setDecoderMode(mode: DecoderMode) = edit { it[Keys.decoderMode] = mode.name }

    suspend fun setAspectRatio(mode: AspectRatioMode) = edit { it[Keys.aspectRatio] = mode.name }

    suspend fun setAutoNextChannel(value: Boolean) = edit { it[Keys.autoNextChannel] = value }

    suspend fun setAutoResumeLast(value: Boolean) = edit { it[Keys.autoResumeLast] = value }

    suspend fun setAudioLanguage(value: String) = edit { it[Keys.audioLanguage] = value }

    suspend fun setSubtitleLanguage(value: String) = edit { it[Keys.subtitleLanguage] = value }

    suspend fun setBufferForLive(ms: Int) = edit { it[Keys.bufferLive] = ms }

    suspend fun setBufferForPlayback(ms: Int) = edit { it[Keys.bufferPlayback] = ms }

    suspend fun setConnectTimeout(ms: Int) = edit { it[Keys.connectTimeout] = ms }

    suspend fun setReadTimeout(ms: Int) = edit { it[Keys.readTimeout] = ms }

    suspend fun setRtspForceTcp(value: Boolean) = edit { it[Keys.rtspForceTcp] = value }

    suspend fun setSubtitleFontSize(size: Int) = edit { it[Keys.subtitleFontSize] = size }

    suspend fun setSubtitleColor(argb: Long) = edit { it[Keys.subtitleColor] = argb }

    suspend fun setSubtitleOutline(value: Boolean) = edit { it[Keys.subtitleOutline] = value }

    suspend fun setSubtitleBackgroundAlpha(alpha: Float) = edit { it[Keys.subtitleBackgroundAlpha] = alpha }

    suspend fun setSubtitlePosition(position: Float) = edit { it[Keys.subtitlePosition] = position }

    suspend fun setAiSubtitleAlpha(alpha: Float) =
        edit { it[Keys.aiSubtitleAlpha] = alpha.coerceIn(0.3f, 1f) }

    suspend fun setAiSubtitleFontScale(scale: Float) =
        edit { it[Keys.aiSubtitleFontScale] = scale.coerceIn(0.7f, 1.6f) }

    suspend fun setAiSubtitleVerticalPosition(position: Float) =
        edit { it[Keys.aiSubtitleVerticalPosition] = position.coerceIn(0f, 1f) }

    suspend fun setAiSubtitleHorizontalPosition(position: Float) =
        edit { it[Keys.aiSubtitleHorizontalPosition] = position.coerceIn(0f, 1f) }

    suspend fun setAiSubtitleWidthDp(width: Float) =
        edit { it[Keys.aiSubtitleWidthDp] = width.coerceIn(160f, 900f) }

    suspend fun setAiSubtitleHeightDp(height: Float) =
        edit { it[Keys.aiSubtitleHeightDp] = height.coerceIn(44f, 260f) }

    suspend fun setSelectedSourceId(id: Long?) = edit {
        if (id == null) it.remove(Keys.selectedSourceId) else it[Keys.selectedSourceId] = id
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }
}
