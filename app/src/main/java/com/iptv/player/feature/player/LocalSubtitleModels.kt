package com.iptv.player.feature.player

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import com.iptv.player.core.storage.SIPTVStorage
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 本地字幕模型管理。
 *
 * 识别模型来自 sherpa-onnx 的 SenseVoiceSmall（中/英/日/韩/粤），
 * 翻译模型由 ML Kit 按语言下载；下载完成后完全离线运行。
 *
 * 下载放在应用级协程里，关闭配置弹窗不会中断；「我的」页可以继续看到百分比。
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

        val text: String
            get() {
                val percent = (fraction * 100).toInt()
                val mb = downloadedBytes / 1024.0 / 1024.0
                return if (totalBytes > 0) {
                    "$label · $percent%"
                } else {
                    "$label · ${"%.1f".format(mb)} MB"
                }
            }
    }

    data class ModelTask(
        val active: Boolean = false,
        val fraction: Float = 0f,
        val label: String = "",
        val error: String? = null
    ) {
        val percent: Int get() = (fraction * 100).toInt().coerceIn(0, 100)
    }

    data class DownloadState(
        val asr: ModelTask = ModelTask(),
        val translation: ModelTask = ModelTask()
    ) {
        val isDownloading: Boolean get() = asr.active || translation.active

        /** 「我的」页只显示一行摘要：翻译优先，其次识别 */
        val summary: ModelTask?
            get() = when {
                translation.active -> translation
                asr.active -> asr
                translation.error != null -> translation
                asr.error != null -> asr
                else -> null
            }
    }

    private const val TAG = "LocalSubtitleModels"
    private const val MODEL_DIR = "local-subtitle"
    /** APK 内置模型目录：安装即可用，不再要求用户先联网下载 228MB */
    private const val ASSET_DIR = "local-subtitle"
    private const val ASR_MODEL_NAME = "model.int8.onnx"
    private const val TOKENS_NAME = "tokens.txt"
    private const val VAD_NAME = "silero_vad.onnx"

    private const val PREF_NAME = "local-subtitle"
    private const val READY_PAIRS_KEY = "local_subtitle_translation_pairs"

    private const val ASR_MODEL_MIN_BYTES = 200_000_000L
    private const val TOKENS_MIN_BYTES = 100_000L
    private const val VAD_MIN_BYTES = 100_000L

    private val ASR_MODEL_URLS = listOf(
        "https://hf-mirror.com/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/model.int8.onnx",
        "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/model.int8.onnx"
    )
    private val TOKENS_URLS = ASR_MODEL_URLS.map { it.substringBeforeLast('/') + "/tokens.txt" }
    private val VAD_URLS = listOf(
        "https://hf-mirror.com/csukuangfj/vad/resolve/main/silero_vad.onnx",
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx",
        "https://huggingface.co/csukuangfj/vad/resolve/main/silero_vad.onnx"
    )

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadMutex = Mutex()

    private val _downloadState = MutableStateFlow(DownloadState())
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    fun modelDir(context: Context): File =
        SIPTVStorage.dir(context, SIPTVStorage.LOCAL_SUBTITLE)

    fun asrModelFile(context: Context): File = File(modelDir(context), ASR_MODEL_NAME)
    fun tokensFile(context: Context): File = File(modelDir(context), TOKENS_NAME)
    fun vadFile(context: Context): File = File(modelDir(context), VAD_NAME)

    fun isAsrReady(context: Context): Boolean =
        asrModelFile(context).length() >= ASR_MODEL_MIN_BYTES &&
            tokensFile(context).length() >= TOKENS_MIN_BYTES &&
            vadFile(context).length() >= VAD_MIN_BYTES

    /** 识别模型常驻内存约 250MB（int8 权重 228MB + onnxruntime 运行时）。 */
    private const val MODEL_RAM_MB_64BIT = 420L

    /** 32 位进程地址空间更紧、堆更碎，留更高余量，否则容易在加载时直接崩。 */
    private const val MODEL_RAM_MB_32BIT = 620L

    private fun is64Bit(): Boolean = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()

    /** 当前剩余内存够不够把识别模型拉起来；不够就别拉，否则就是闪退。 */
    fun memoryHeadroomOk(context: Context): Boolean {
        val info = memoryInfo(context) ?: return true
        return info.availMem >= requiredRamMb() * 1024L * 1024L
    }

    fun requiredRamMb(): Long = if (is64Bit()) MODEL_RAM_MB_64BIT else MODEL_RAM_MB_32BIT

    /** 给界面用的一句话描述，方便用户知道为什么字幕起不来、该怎么处理。 */
    fun memoryBlockedReason(context: Context): String? {
        val info = memoryInfo(context) ?: return null
        if (info.availMem >= requiredRamMb() * 1024L * 1024L) return null
        val availMb = info.availMem / 1024 / 1024
        val arch = if (is64Bit()) "64 位" else "32 位"
        return "可用内存不足（剩余 ${availMb}MB，$arch 设备加载离线识别模型需要 ${requiredRamMb()}MB），请关掉其他应用后重试"
    }

    private fun memoryInfo(context: Context): ActivityManager.MemoryInfo? = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    }.getOrNull()

    /** 线程数按核心数收敛：低端机开 2 线程反而更容易把内存和 CPU 一起打满。 */
    fun decodeThreads(): Int =
        if (Runtime.getRuntime().availableProcessors() >= 8) 2 else 1

    /** 是否已经为当前「源语言 -> 目标语言」下载过模型。源语言自动时检查全部候选。 */
    fun isTranslationReady(context: Context, source: String, target: String): Boolean {
        val pairs = translationPairs(source, target)
        if (pairs.isEmpty()) return true
        val ready = readyPairs(context)
        return pairs.all { (from, to) -> "$from:$to" in ready }
    }

    /** 关闭弹窗后仍继续下载识别模型。 */
    fun startAsrDownload(context: Context) {
        if (_downloadState.value.asr.active) return
        val appContext = context.applicationContext
        appScope.launch {
            _downloadState.update {
                it.copy(asr = ModelTask(active = true, label = "准备内置识别模型…"))
            }
            val result = ensureAsr(appContext) { progress ->
                _downloadState.update {
                    it.copy(
                        asr = ModelTask(
                            active = true,
                            fraction = progress.fraction,
                            label = progress.text
                        )
                    )
                }
            }
            _downloadState.update {
                it.copy(
                    asr = if (result.isSuccess) {
                        ModelTask(active = false, fraction = 1f, label = "识别模型已就绪")
                    } else {
                        ModelTask(
                            active = false,
                            label = "识别模型准备失败",
                            error = result.exceptionOrNull()?.message ?: "模型准备失败"
                        )
                    }
                )
            }
        }
    }

    /** 关闭弹窗后仍继续下载翻译模型；源语言自动时预下载中/英/日三种源语言到目标语言。 */
    fun startTranslationDownload(context: Context, source: String, target: String) {
        if (_downloadState.value.translation.active) return
        val appContext = context.applicationContext
        appScope.launch {
            _downloadState.update {
                it.copy(
                    translation = ModelTask(
                        active = true,
                        fraction = 0.02f,
                        label = "准备下载翻译模型…"
                    )
                )
            }
            // ML Kit 不暴露下载字节数，用时间做一个平滑的百分比，避免一直停在 0%
            val ticker = launch {
                while (isActive && _downloadState.value.translation.active) {
                    delay(400)
                    _downloadState.update { state ->
                        val task = state.translation
                        if (!task.active) state
                        else state.copy(
                            translation = task.copy(
                                fraction = (task.fraction + 0.008f).coerceAtMost(0.9f)
                            )
                        )
                    }
                }
            }
            val result = prepareTranslation(appContext, source, target) { label, index, total ->
                _downloadState.update {
                    it.copy(
                        translation = ModelTask(
                            active = true,
                            fraction = if (total > 0) {
                                ((index - 1).toFloat() / total + 0.02f).coerceAtMost(0.9f)
                            } else {
                                0.02f
                            },
                            label = label
                        )
                    )
                }
            }
            ticker.cancel()
            _downloadState.update {
                it.copy(
                    translation = if (result.isSuccess) {
                        ModelTask(active = false, fraction = 1f, label = "翻译模型已就绪")
                    } else {
                        ModelTask(
                            active = false,
                            label = "翻译模型下载失败",
                            error = result.exceptionOrNull()?.message ?: "下载失败"
                        )
                    }
                )
            }
        }
    }

    /** 下载识别模型、词表和 VAD；支持断点续传。 */
    suspend fun ensureAsr(
        context: Context,
        onProgress: (DownloadProgress) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        downloadMutex.withLock {
            runCatching {
                ensureModelFile(
                    context, ASR_MODEL_NAME, asrModelFile(context), ASR_MODEL_MIN_BYTES,
                    ASR_MODEL_URLS, "SenseVoice 识别模型", onProgress
                )
                ensureModelFile(
                    context, TOKENS_NAME, tokensFile(context), TOKENS_MIN_BYTES,
                    TOKENS_URLS, "SenseVoice 词表", onProgress
                )
                ensureModelFile(
                    context, VAD_NAME, vadFile(context), VAD_MIN_BYTES,
                    VAD_URLS, "VAD 断句模型", onProgress
                )
                check(isAsrReady(context)) { "识别模型文件不完整，请重试" }
            }
        }
    }

    /** 预下载源语言到目标语言的 ML Kit 模型。 */
    suspend fun prepareTranslation(
        context: Context,
        source: String,
        target: String,
        onProgress: (String, Int, Int) -> Unit = { _, _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val pairs = translationPairs(source, target)
            var index = 0
            for ((from, to) in pairs) {
                index++
                val sourceLabel = LocalSubtitleLanguages.displayName(from)
                val targetLabel = LocalSubtitleLanguages.displayName(to)
                onProgress(
                    "翻译模型 $sourceLabel → $targetLabel（$index/${pairs.size}）",
                    index,
                    pairs.size
                )
                val translator = Translation.getClient(
                    TranslatorOptions.Builder()
                        .setSourceLanguage(from)
                        .setTargetLanguage(to)
                        .build()
                )
                try {
                    Tasks.await(translator.downloadModelIfNeeded())
                    markPair(context, from, to)
                } finally {
                    translator.close()
                }
            }
        }
    }

    /** 用当前语言对真实跑一次翻译；模型已存在时不会重复下载。 */
    suspend fun testTranslation(
        context: Context,
        source: String,
        target: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val pairs = translationPairs(source, target)
            if (pairs.isEmpty()) return@runCatching "源语言与目标语言相同，无需翻译"
            val pair = pairs.first()
            val translator = Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(pair.first)
                    .setTargetLanguage(pair.second)
                    .build()
            )
            try {
                Tasks.await(translator.downloadModelIfNeeded(), 20, TimeUnit.SECONDS)
                markPair(context, pair.first, pair.second)
                val sample = when (pair.first) {
                    TranslateLanguage.CHINESE -> "你好，这是本地字幕测试。"
                    TranslateLanguage.JAPANESE -> "こんにちは、これは字幕テストです。"
                    else -> "Hello, this is a local subtitle test."
                }
                Tasks.await(translator.translate(sample), 20, TimeUnit.SECONDS)
            } finally {
                translator.close()
            }
        }
    }

    /**
     * 真实加载一次 SenseVoice 与 Silero VAD，验证 native 库、模型文件和 CPU 推理链路可用。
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

    fun clearTranslationReady(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(READY_PAIRS_KEY)
            .apply()
    }

    private fun translationPairs(source: String, target: String): List<Pair<String, String>> {
        val targetCode = LocalSubtitleLanguages.mlKitCode(target) ?: return emptyList()
        val sources = if (source.trim().lowercase() == "auto") {
            listOf("zh", "en", "ja")
        } else {
            listOf(source.trim().lowercase())
        }
        return sources.mapNotNull { raw ->
            val from = LocalSubtitleLanguages.mlKitCode(raw) ?: return@mapNotNull null
            if (from == targetCode) null else from to targetCode
        }.distinct()
    }

    private fun readyPairs(context: Context): Set<String> =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getStringSet(READY_PAIRS_KEY, emptySet())
            ?.toSet()
            .orEmpty()

    private fun markPair(context: Context, source: String, target: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(READY_PAIRS_KEY, emptySet()).orEmpty().toMutableSet()
        current += "$source:$target"
        prefs.edit().putStringSet(READY_PAIRS_KEY, current).apply()
    }

    /**
     * 单个模型文件就绪：优先从 APK 内置 assets 复制（无需联网），
     * 内置缺失或复制失败时才退回网络下载，兼容未打包模型的构建。
     */
    private suspend fun ensureModelFile(
        context: Context,
        assetName: String,
        target: File,
        minBytes: Long,
        urls: List<String>,
        label: String,
        onProgress: (DownloadProgress) -> Unit
    ) {
        if (target.length() >= minBytes) return
        val bundled = runCatching {
            copyBundledAsset(context, "$ASSET_DIR/$assetName", target, label, onProgress)
        }
        if (bundled.isSuccess && target.length() >= minBytes) return
        Log.w(TAG, "内置模型缺失，改为联网下载 $assetName", bundled.exceptionOrNull())
        download(urls, target, label, onProgress)
    }

    /** 把 assets 里的模型拷到私有目录；中途写 .part 再改名，避免半个文件被当成就绪 */
    private fun copyBundledAsset(
        context: Context,
        assetPath: String,
        target: File,
        label: String,
        onProgress: (DownloadProgress) -> Unit
    ) {
        // 未压缩资产能拿到真实长度用于进度；万一被压缩也能照常拷贝，只是没有百分比
        val total = runCatching {
            context.assets.openFd(assetPath).use { it.length }
        }.getOrDefault(0L)
        val part = File(target.parentFile, "${target.name}.part")
        target.parentFile?.mkdirs()
        var copied = 0L
        context.assets.open(assetPath, android.content.res.AssetManager.ACCESS_STREAMING).use { input ->
            FileOutputStream(part, false).use { output ->
                val buffer = ByteArray(256 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    copied += read
                    onProgress(DownloadProgress(label, copied, total))
                }
                output.fd.sync()
            }
        }
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            part.copyTo(target, overwrite = true)
            part.delete()
        }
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
}
