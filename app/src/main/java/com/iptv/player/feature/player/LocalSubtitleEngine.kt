package com.iptv.player.feature.player

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.iptv.player.domain.model.AiSubtitleConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * 纯本地字幕引擎：
 * 1. 播放器 PCM -> Silero VAD 断句；
 * 2. SenseVoiceSmall（sherpa-onnx）离线识别，自动判断中/英/日/韩/粤；
 * 3. ML Kit 离线翻译成设置里勾选的目标语言。
 *
 * 不访问任何云端字幕接口。
 */
class LocalSubtitleEngine(
    private val context: Context,
    private val config: AiSubtitleConfig,
    private val onLine: (AiSubtitleLine) -> Unit,
    private val onStatus: (String?) -> Unit
) {

    companion object {
        private const val TAG = "LocalSubtitle"
        private const val SAMPLE_RATE = 16_000
        private const val MAX_QUEUE = 64

        /**
         * 识别模型常驻约 250MB。切台/换回看时旧引擎的 native 释放要等当前 decode 返回，
         * 新引擎如果马上再拉一份，内存里就会出现两份模型——低内存机上直接崩。
         * 用一把全局锁保证「加载…使用…释放」整段串行。
         */
        private val MODEL_LOCK = kotlinx.coroutines.sync.Mutex()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pcmQueue = Channel<FloatArray>(
        capacity = MAX_QUEUE,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    private var recognizer: OfflineRecognizer? = null
    private var vad: Vad? = null
    private val translators = mutableMapOf<Pair<String, String>, Translator>()
    private val unavailableTranslators = mutableSetOf<Pair<String, String>>()
    private var workerJob: Job? = null
    private var stopped = false
    private var lastShownText: String? = null
    private var lastFinalText: String? = null
    private var lineJob: Job? = null

    fun start() {
        if (workerJob != null) return
        onStatus("正在加载本地识别模型…")
        workerJob = scope.launch {
            var locked = false
            try {
                // 等上一份模型彻底释放再加载，避免两份模型同时占内存
                MODEL_LOCK.lock()
                locked = true
                initModels()
                onStatus(null)
                // 翻译模型缺失时在后台补齐，不阻塞音频识别
                if (config.bilingual) {
                    scope.launch {
                        LocalSubtitleModels.prepareTranslation(
                            context,
                            config.sourceLanguage,
                            config.targetLanguage
                        )
                    }
                }
                runLoop()
            } catch (error: Throwable) {
                Log.e(TAG, "Local subtitle engine failed", error)
                if (error is kotlinx.coroutines.CancellationException) throw error
                onStatus("本地识别引擎启动失败：${error.message ?: error.javaClass.simpleName}")
            } finally {
                releaseModels()
                if (locked) runCatching { MODEL_LOCK.unlock() }
            }
        }
    }

    /** 接收 16k 单声道 PCM16；只做轻量转换，识别在后台协程完成。 */
    fun acceptPcm(pcm16: ByteArray) {
        if (pcm16.size < 2 || stopped) return
        val samples = FloatArray(pcm16.size / 2)
        for (i in samples.indices) {
            val low = pcm16[i * 2].toInt() and 0xFF
            val high = pcm16[i * 2 + 1].toInt()
            samples[i] = ((high shl 8) or low) / 32768.0f
        }
        pcmQueue.trySend(samples)
    }

    fun stop() {
        stopped = true
        pcmQueue.close()
        workerJob?.cancel()
        workerJob = null
        // 模型由 worker 的 finally 释放，避免正在 decode 时被主线程提前 release
        scope.cancel()
        onStatus(null)
    }

    private suspend fun runLoop() {
        val vad = vad ?: return
        val buffer = SampleBuffer(SAMPLE_RATE * 8)
        var lastInterimAt = 0L
        var interimIntervalMs = 700L
        var lastDecodeMs = 0L
        for (samples in pcmQueue) {
            if (stopped) break
            vad.acceptWaveform(samples)
            val speaking = vad.isSpeechDetected()
            if (speaking) buffer.append(samples)

            // 说完一句：用完整语句识别并翻译，作为最终字幕
            while (!vad.empty()) {
                val segment = vad.front()
                vad.pop()
                buffer.clear()
                lastInterimAt = 0L
                if (segment.samples.size < SAMPLE_RATE / 10) continue
                recognize(segment.samples, final = true)
            }

            // 还在说话：每 1.2 秒左右把已收到的语音先识别一遍，先出原文，避免等整句
            if (speaking && buffer.size >= SAMPLE_RATE / 2) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastInterimAt >= interimIntervalMs) {
                    lastInterimAt = now
                    val started = SystemClock.elapsedRealtime()
                    recognize(buffer.toFloatArray(), final = false)
                    lastDecodeMs = SystemClock.elapsedRealtime() - started
                    // 设备较慢时拉长间隔，避免识别把音频线程拖垮
                    interimIntervalMs = if (lastDecodeMs > 700) 1_600L else 700L
                }
            }
        }
    }

    private fun initModels() {
        if (!LocalSubtitleModels.isAsrReady(context)) {
            throw IllegalStateException("识别模型未下载，请先在「我的」下载离线模型")
        }
        val vadConfig = VadModelConfig(
            sileroVadModelConfig = SileroVadModelConfig(
                model = LocalSubtitleModels.vadFile(context).absolutePath,
                threshold = 0.5f,
                minSilenceDuration = 0.25f,
                minSpeechDuration = 0.1f,
                windowSize = 512,
                maxSpeechDuration = 5.0f
            ),
            sampleRate = SAMPLE_RATE,
            numThreads = 1,
            provider = "cpu",
            debug = false
        )
        vad = Vad(assetManager = null, config = vadConfig)

        val modelConfig = OfflineModelConfig(
            senseVoice = OfflineSenseVoiceModelConfig(
                model = LocalSubtitleModels.asrModelFile(context).absolutePath,
                language = LocalSubtitleLanguages.senseVoiceLanguage(config.sourceLanguage),
                useInverseTextNormalization = true
            ),
            tokens = LocalSubtitleModels.tokensFile(context).absolutePath,
            numThreads = LocalSubtitleModels.decodeThreads(),
            debug = false,
            provider = "cpu",
            modelType = "sense_voice"
        )
        recognizer = OfflineRecognizer(
            assetManager = null,
            config = OfflineRecognizerConfig(modelConfig = modelConfig)
        )
    }

    private fun recognize(samples: FloatArray, final: Boolean) {
        val recognizer = recognizer ?: return
        val stream = recognizer.createStream()
        try {
            stream.acceptWaveform(samples, SAMPLE_RATE)
            recognizer.decode(stream)
            val result = recognizer.getResult(stream)
            val text = cleanText(result.text)
            if (text.isEmpty()) return
            if (final) {
                if (text == lastFinalText) return
                lastFinalText = text
                lastShownText = null
            } else {
                // 实时预览只保留正在说的最后一句，避免整段话不断累加
                val preview = LocalSubtitleSegments.display(LocalSubtitleSegments.latest(text))
                if (preview.isEmpty() || preview == lastShownText) return
                lastShownText = preview
            }
            val source = if (config.sourceLanguage.equals("auto", true)) {
                LocalSubtitleLanguages.normalize(result.lang)
            } else {
                LocalSubtitleLanguages.normalize(config.sourceLanguage)
            }
            val parts = if (final) {
                LocalSubtitleSegments.split(text)
                    .map(LocalSubtitleSegments::display)
                    .filter { it.isNotBlank() }
            } else {
                listOf(LocalSubtitleSegments.display(LocalSubtitleSegments.latest(text)))
                    .filter { it.isNotBlank() }
            }
            if (parts.isEmpty()) return
            lineJob?.cancel()
            lineJob = scope.launch {
                for ((index, part) in parts.withIndex()) {
                    emitLine(part, source)
                    if (index < parts.lastIndex) delay(450)
                }
            }
        } finally {
            stream.release()
        }
    }

    /** 原文和译文一起发出，保证两行同时出现。 */
    private suspend fun emitLine(text: String, source: String) {
        val translations = if (config.bilingual) {
            val targets = LocalSubtitleLanguages.targetsFor(source, config.targetLanguage)
            targets.mapNotNull { target ->
                val langCode = LocalSubtitleLanguages.mlKitCode(target) ?: return@mapNotNull null
                val sourceCode = LocalSubtitleLanguages.mlKitCode(source)
                    ?: TranslateLanguage.CHINESE
                runCatching {
                    translate(text, sourceCode, langCode)
                }.onFailure {
                    Log.w(TAG, "Local translation $sourceCode->$langCode failed", it)
                }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    AiSubtitleTranslation(target, it)
                }
            }
        } else {
            emptyList()
        }
        onLine(
            AiSubtitleLine(
                original = text,
                translations = translations,
                detectedLanguage = source
            )
        )
    }

    /** SenseVoice 的结果可能带 <|zh|><|NEUTRAL|><|Speech|> 这类标记，显示前统一清掉。 */
    private fun cleanText(raw: String): String =
        raw.replace(Regex("<\\|[^|]*\\|>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun translate(text: String, source: String, target: String): String {
        val key = source to target
        if (key in unavailableTranslators) throw IllegalStateException("翻译模型不可用")
        val translator = translators.getOrPut(key) {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(source)
                    .setTargetLanguage(target)
                    .build()
            )
        }
        try {
            // 模型没下好时最多等 6 秒，避免整条字幕链路被下载卡死
            Tasks.await(translator.downloadModelIfNeeded(), 6, TimeUnit.SECONDS)
        } catch (error: Throwable) {
            unavailableTranslators += key
            throw error
        }
        return Tasks.await(translator.translate(text), 8, TimeUnit.SECONDS)
    }

    private fun releaseModels() {
        runCatching { recognizer?.release() }
        recognizer = null
        runCatching { vad?.release() }
        vad = null
        translators.values.forEach { runCatching { it.close() } }
        translators.clear()
    }

    /** 只追加、可整体清空的 float 采样缓冲，避免中途反复分配大数组。 */
    private class SampleBuffer(private val capacity: Int) {
        private val data = FloatArray(capacity.coerceAtLeast(1))
        var size = 0
            private set

        fun append(samples: FloatArray) {
            if (samples.size >= data.size) {
                System.arraycopy(samples, samples.size - data.size, data, 0, data.size)
                size = data.size
                return
            }
            if (size + samples.size > data.size) {
                // 超出上限：丢掉最旧的一段，保留刚说的话
                val overflow = size + samples.size - data.size
                System.arraycopy(data, overflow, data, 0, size - overflow)
                size -= overflow
            }
            System.arraycopy(samples, 0, data, size, samples.size)
            size += samples.size
        }

        fun clear() {
            size = 0
        }

        fun toFloatArray(): FloatArray = data.copyOf(size)
    }

}
