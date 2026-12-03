package com.iptv.player.feature.player

import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 本地字幕模型管理。
 *
 * 识别模型来自 sherpa-onnx 的 SenseVoiceSmall（中/英/日/韩/粤），
 * 翻译模型由 ML Kit 按语言对动态下载；下载完成后完全离线运行。
 */
object LocalSubtitleModels {

    data class DownloadProgress(
        val label: String,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) {
        val fraction: Float
            get() = if (totalBytes > 0) {
                (downloadedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
    }

    private const val MODEL_DIR = "local-subtitle"
    private const val ASR_MODEL_NAME = "model.int8.onnx"
    private const val TOKENS_NAME = "tokens.txt"
    private const val VAD_NAME = "silero_vad.onnx"

    /**
     * 模型下载地址：国内优先走 hf-mirror 镜像，失败再回退到 huggingface 原始地址。
     * 每个文件按顺序尝试，前一个非 2xx 时自动换下一个。
     */
    private val ASR_MODEL_URLS = listOf(
        "https://hf-mirror.com/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/model.int8.onnx",
        "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/model.int8.onnx"
    )
    private val TOKENS_URLS = ASR_MODEL_URLS.map { it.substringBeforeLast('/') + "/tokens.txt" }
    private val VAD_URLS = listOf(
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx",
        "https://hf-mirror.com/csukuangfj/vad/resolve/main/silero_vad.onnx",
        "https://huggingface.co/csukuangfj/vad/resolve/main/silero_vad.onnx"
    )

    /** SenseVoice int8 的稳定大小约 228MB；低于该值视为不完整。 */
    private const val ASR_MODEL_MIN_BYTES = 200_000_000L
    private const val TOKENS_MIN_BYTES = 100_000L
    private const val VAD_MIN_BYTES = 100_000L

    private const val TRANSLATION_READY_KEY = "local_subtitle_translation_ready"

    private val downloadMutex = Mutex()
    private val translationMutex = Mutex()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    fun modelDir(context: Context): File =
        File(context.filesDir, MODEL_DIR).apply { mkdirs() }

    fun asrModelFile(context: Context): File = File(modelDir(context), ASR_MODEL_NAME)
    fun tokensFile(context: Context): File = File(modelDir(context), TOKENS_NAME)
    fun vadFile(context: Context): File = File(modelDir(context), VAD_NAME)

    fun isAsrReady(context: Context): Boolean =
        asrModelFile(context).length() >= ASR_MODEL_MIN_BYTES &&
            tokensFile(context).length() >= TOKENS_MIN_BYTES &&
            vadFile(context).length() >= VAD_MIN_BYTES

    fun isTranslationReady(context: Context): Boolean =
        context.getSharedPreferences(MODEL_DIR, Context.MODE_PRIVATE)
            .getBoolean(TRANSLATION_READY_KEY, false)

    /** 下载识别模型、词表和 VAD；支持断点续传。 */
    suspend fun ensureAsr(
        context: Context,
        onProgress: (DownloadProgress) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        downloadMutex.withLock {
            runCatching {
                if (asrModelFile(context).length() < ASR_MODEL_MIN_BYTES) {
                    download(
                        ASR_MODEL_URLS,
                        asrModelFile(context),
                        "SenseVoice 识别模型",
                        onProgress
                    )
                }
                if (tokensFile(context).length() < TOKENS_MIN_BYTES) {
                    download(TOKENS_URLS, tokensFile(context), "SenseVoice 词表", onProgress)
                }
                if (vadFile(context).length() < VAD_MIN_BYTES) {
                    download(VAD_URLS, vadFile(context), "VAD 断句模型", onProgress)
                }
                check(isAsrReady(context)) { "识别模型文件不完整，请重试" }
            }
        }
    }

    /**
     * 预下载中/英/日等语言对。ML Kit 的模型按语言下载，
     * 这里遍历所选语言之间的组合，确保首次播放不因下载停顿太久。
     */
    suspend fun prepareTranslation(
        context: Context,
        languages: List<String>,
        onProgress: (String) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        translationMutex.withLock {
            runCatching {
                val supported = languages.mapNotNull(::mlKitLanguage)
                    .distinct()
                if (supported.size < 2) return@runCatching
                var index = 0
                val total = supported.size * (supported.size - 1)
                for (source in supported) {
                    for (target in supported) {
                        if (source == target) continue
                        index++
                        onProgress("翻译模型 $source → $target（$index/$total）")
                        val translator = TranslatorOptions.Builder()
                            .setSourceLanguage(source)
                            .setTargetLanguage(target)
                            .build()
                            .let { com.google.mlkit.nl.translate.Translation.getClient(it) }
                        try {
                            Tasks.await(translator.downloadModelIfNeeded())
                        } finally {
                            translator.close()
                        }
                    }
                }
                context.getSharedPreferences(MODEL_DIR, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(TRANSLATION_READY_KEY, true)
                    .apply()
            }
        }
    }

    /**
     * 真正加载一次 SenseVoice 与 Silero VAD，验证 native 库、模型文件和 CPU 推理链路可用。
     * 解码 1 秒静音，文本为空也算通过（只关心能否加载与推理）。
     */
    suspend fun testRecognition(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isAsrReady(context)) error("识别模型未下载")
            val vadConfig = VadModelConfig(
                sileroVadModelConfig = SileroVadModelConfig(
                    model = vadFile(context).absolutePath,
                    threshold = 0.5f,
                    minSilenceDuration = 0.35f,
                    minSpeechDuration = 0.1f,
                    windowSize = 512,
                    maxSpeechDuration = 8.0f
                ),
                sampleRate = 16_000,
                numThreads = 1,
                provider = "cpu",
                debug = false
            )
            val modelConfig = OfflineModelConfig(
                senseVoice = OfflineSenseVoiceModelConfig(
                    model = asrModelFile(context).absolutePath,
                    language = "auto",
                    useInverseTextNormalization = true
                ),
                tokens = tokensFile(context).absolutePath,
                numThreads = 2,
                debug = false,
                provider = "cpu",
                modelType = "sense_voice"
            )
            val vad = Vad(assetManager = null, config = vadConfig)
            val recognizer = OfflineRecognizer(
                assetManager = null,
                config = OfflineRecognizerConfig(modelConfig = modelConfig)
            )
            try {
                val stream = recognizer.createStream()
                try {
                    val silence = FloatArray(16_000)
                    stream.acceptWaveform(silence, 16_000)
                    recognizer.decode(stream)
                    recognizer.getResult(stream)
                } finally {
                    stream.release()
                }
                vad.acceptWaveform(FloatArray(1600))
                "识别模型加载正常"
            } finally {
                recognizer.release()
                vad.release()
            }
        }
    }

    /** 用一句英文测试本地翻译链路；不存在模型时会自动下载。 */
    suspend fun testTranslation(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val translator = TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.CHINESE)
                .build()
                .let { com.google.mlkit.nl.translate.Translation.getClient(it) }
            try {
                Tasks.await(translator.downloadModelIfNeeded())
                Tasks.await(translator.translate("Hello, this is a subtitle test."))
            } finally {
                translator.close()
            }
        }
    }

    fun clearTranslationReady(context: Context) {
        context.getSharedPreferences(MODEL_DIR, Context.MODE_PRIVATE)
            .edit()
            .remove(TRANSLATION_READY_KEY)
            .apply()
    }

    private fun download(
        urls: List<String>,
        target: File,
        label: String,
        onProgress: (DownloadProgress) -> Unit
    ) {
        var lastError: Throwable? = null
        for (url in urls) {
            try {
                downloadFrom(url, target, label, onProgress)
                return
            } catch (error: Throwable) {
                lastError = error
            }
        }
        throw IOException(
            "$label 下载失败：${lastError?.message ?: "网络不可用"}",
            lastError
        )
    }

    private fun downloadFrom(
        url: String,
        target: File,
        label: String,
        onProgress: (DownloadProgress) -> Unit
    ) {
        val part = File(target.parentFile, "${target.name}.part")
        var existing = if (part.exists()) part.length() else 0L
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "IPTVPlayer/1.0 (Android)")
        if (existing > 0) requestBuilder.header("Range", "bytes=$existing-")

        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("$label 下载失败：HTTP ${response.code}")
            }
            val body = response.body ?: throw IOException("$label 下载失败：响应为空")
            val append = response.code == 206 && existing > 0
            if (!append && existing > 0) {
                part.delete()
                existing = 0L
            }
            val contentLength = body.contentLength().takeIf { it > 0 } ?: 0L
            val total = if (contentLength > 0) existing + contentLength else 0L
            target.parentFile?.mkdirs()
            var downloaded = existing
            val buffer = ByteArray(64 * 1024)
            FileOutputStream(part, append).use { output ->
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(DownloadProgress(label, downloaded, total))
                    }
                }
                output.fd.sync()
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
        }
    }

    private fun mlKitLanguage(tag: String): String? = when (tag.trim().lowercase()) {
        "zh", "zh-cn", "zh-tw", "cn", "chinese" -> TranslateLanguage.CHINESE
        "en", "english" -> TranslateLanguage.ENGLISH
        "ja", "jp", "japanese" -> TranslateLanguage.JAPANESE
        "ko", "kr", "korean" -> TranslateLanguage.KOREAN
        "fr", "french" -> TranslateLanguage.FRENCH
        "de", "german" -> TranslateLanguage.GERMAN
        "es", "spanish" -> TranslateLanguage.SPANISH
        else -> null
    }
}
