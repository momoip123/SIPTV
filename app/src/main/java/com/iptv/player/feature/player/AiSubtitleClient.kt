package com.iptv.player.feature.player

import com.iptv.player.domain.model.AiSubtitleConfig
import java.io.IOException
import java.util.Locale
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class AiSubtitleAsrResult(
    val text: String,
    /** 接口返回的检测语言；接口不返回时为 null */
    val language: String? = null
)

data class AiSubtitleTestResult(
    val ok: Boolean,
    val message: String
)

/**
 * OpenAI 兼容的语音识别 + 文本翻译客户端。
 *
 * 识别：POST {baseUrl}{asrPath}，multipart 上传 16k 单声道 WAV；
 * 翻译：POST {baseUrl}{translationPath}，标准 chat/completions 请求。
 * 不写死语言参数，识别语言由服务端自动判断。
 */
class AiSubtitleClient(private val client: OkHttpClient) {

    fun transcribe(wav: ByteArray, config: AiSubtitleConfig): AiSubtitleAsrResult {
        val url = resolveAiEndpoint(config.baseUrl, config.asrPath)
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "audio.wav",
                wav.toRequestBody("audio/wav".toMediaType())
            )
            .addFormDataPart("model", config.asrModel.trim().ifEmpty { "whisper-1" })
            .addFormDataPart("response_format", "json")
            .addFormDataPart("temperature", "0")
            .apply {
                val language = config.sourceLanguage.trim()
                if (language.isNotEmpty() && !language.equals("auto", true)) {
                    addFormDataPart("language", language)
                }
            }
            .build()

        val request = Request.Builder()
            .url(url)
            .post(body)
            .apply {
                val key = config.apiKey.trim()
                if (key.isNotEmpty()) header("Authorization", "Bearer $key")
            }
            .build()

        val raw = execute(request)
        if (raw.isBlank()) return AiSubtitleAsrResult("")
        val text = runCatching {
            val json = JSONObject(raw)
            json.optString("text").ifBlank {
                json.optString("transcription").ifBlank {
                    json.optJSONArray("segments")?.let { segments ->
                        buildList {
                            for (i in 0 until segments.length()) {
                                val segment = segments.optJSONObject(i)
                                segment?.optString("text")?.trim()?.takeIf { it.isNotEmpty() }
                                    ?.let(::add)
                            }
                        }.joinToString(" ")
                    }.orEmpty()
                }
            }
        }.getOrElse {
            // 有些兼容实现直接返回纯文本，不包 JSON
            raw.trim()
        }
        val language = runCatching { JSONObject(raw).optString("language").takeIf { it.isNotBlank() } }
            .getOrNull()
        return AiSubtitleAsrResult(text.trim(), language)
    }

    fun translate(text: String, config: AiSubtitleConfig, targetLanguage: String): String {
        if (text.isBlank()) return ""
        val target = aiLanguageName(targetLanguage)
        val prompt = "You are a subtitle translator. Translate the user's subtitle into $target. " +
            "Keep the original meaning and tone, keep line breaks when useful, and output only the translation. " +
            "Do not add explanations, quotes, or language labels."
        val body = JSONObject()
            .put("model", config.translationModel.trim().ifEmpty { "gpt-4o-mini" })
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", prompt))
                    .put(JSONObject().put("role", "user").put("content", text))
            )
            .put("temperature", 0.2)
            .put("max_tokens", 512)
            .toString()

        val request = Request.Builder()
            .url(resolveAiEndpoint(config.baseUrl, config.translationPath))
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .apply {
                val key = config.apiKey.trim()
                if (key.isNotEmpty()) header("Authorization", "Bearer $key")
            }
            .build()

        val raw = execute(request)
        val json = JSONObject(raw)
        val choices = json.optJSONArray("choices")
            ?: throw AiSubtitleException("翻译接口没有返回 choices")
        val content = choices.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            ?.trim()
            .orEmpty()
        if (content.isEmpty()) throw AiSubtitleException("翻译接口返回为空")
        return content
    }

    /**
     * 真连一次语音识别接口：上传 2 秒测试音，确认地址、Key、模型名和网络都通。
     * 测试音没有语义，接口返回空文本也算连接成功。
     */
    fun testRecognition(config: AiSubtitleConfig): AiSubtitleTestResult {
        return runCatching {
            val wav = pcm16ToWav(testTonePcm(), 16_000, 1)
            val result = transcribe(wav, config)
            val message = result.text.trim().take(80)
                .ifEmpty { "接口已连通，测试音未产生文本" }
            AiSubtitleTestResult(true, message)
        }.getOrElse { error ->
            AiSubtitleTestResult(false, error.message ?: error.javaClass.simpleName)
        }
    }

    fun testTranslation(config: AiSubtitleConfig, targetLanguage: String): AiSubtitleTestResult {
        return runCatching {
            val translated = translate("Hello, this is a subtitle test.", config, targetLanguage)
            AiSubtitleTestResult(true, translated)
        }.getOrElse { error ->
            AiSubtitleTestResult(false, error.message ?: error.javaClass.simpleName)
        }
    }

    /** 2 秒 / 440Hz 低音量测试音，仅用于验证接口连通性。 */
    private fun testTonePcm(): ByteArray {
        val sampleRate = 16_000
        val samples = sampleRate * 2
        val pcm = ByteArray(samples * 2)
        for (i in 0 until samples) {
            val value = (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 0.25 * 32767)
                .toInt()
            pcm[i * 2] = (value and 0xFF).toByte()
            pcm[i * 2 + 1] = ((value shr 8) and 0xFF).toByte()
        }
        return pcm
    }

    private fun execute(request: Request): String {
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw AiSubtitleException(
                    "HTTP ${response.code}: ${body.take(300).ifBlank { response.message }}"
                )
            }
            return body
        }
    }
}

class AiSubtitleException(message: String) : IOException(message)

internal fun resolveAiEndpoint(baseUrl: String, path: String): String {
    val pathValue = path.trim()
    if (pathValue.startsWith("http://", true) || pathValue.startsWith("https://", true)) {
        return pathValue
    }
    val base = baseUrl.trim().trimEnd('/')
    val suffix = pathValue.trimStart('/')
    return if (suffix.isEmpty()) base else "$base/$suffix"
}

/** 把语言代码转成给翻译模型的自然语言名；未知代码原样返回。 */
internal fun aiLanguageName(tag: String): String {
    val normalized = tag.trim().lowercase(Locale.ROOT)
    return when {
        normalized == "zh-tw" || normalized == "tw" -> "Traditional Chinese"
        normalized.startsWith("zh") || normalized == "cn" || normalized == "chinese" ->
            "Simplified Chinese"
        normalized.startsWith("en") || normalized == "english" -> "English"
        normalized.startsWith("ja") || normalized == "jp" || normalized == "japanese" -> "Japanese"
        normalized.startsWith("ko") || normalized == "kr" || normalized == "korean" -> "Korean"
        normalized.startsWith("fr") || normalized == "french" -> "French"
        normalized.startsWith("de") || normalized == "german" -> "German"
        normalized.startsWith("es") || normalized == "spanish" -> "Spanish"
        normalized.startsWith("pt") || normalized == "portuguese" -> "Portuguese"
        normalized.startsWith("ru") || normalized == "russian" -> "Russian"
        normalized.startsWith("ar") || normalized == "arabic" -> "Arabic"
        normalized.startsWith("th") || normalized == "thai" -> "Thai"
        normalized.startsWith("vi") || normalized == "vietnamese" -> "Vietnamese"
        normalized.startsWith("id") || normalized == "indonesian" -> "Indonesian"
        else -> tag.ifBlank { "English" }
    }
}
