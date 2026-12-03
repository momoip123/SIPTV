package com.iptv.player.feature.player

import android.media.AudioFormat
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * 从 ExoPlayer 解码后的 PCM 中分流出一份 16kHz 单声道音频，按固定时长切片交给 AI 字幕。
 *
 * TeeAudioProcessor 回调的是播放器实际解码后的 PCM；这里只做降混和降采样，
 * 不写文件、不占用 MediaProjection，也不影响正常的播放器音频输出。
 */
object AiSubtitleAudioTap {

    private const val TARGET_SAMPLE_RATE = 16_000
    private const val DEFAULT_CHUNK_SECONDS = 4
    private const val MAX_PENDING_SECONDS = 12

    private val lock = Any()
    private var enabled = false
    private var listener: ((ByteArray) -> Unit)? = null
    private var pending = ByteArrayOutputStream()
    private var chunkBytes = TARGET_SAMPLE_RATE * 2 * DEFAULT_CHUNK_SECONDS
    private var maxPendingBytes = chunkBytes * 3
    private var sampleRate = 0
    private var channelCount = 0
    private var encoding = 0

    fun start(
        chunkMillis: Int = DEFAULT_CHUNK_SECONDS * 1000,
        onChunk: (ByteArray) -> Unit
    ) = synchronized(lock) {
        listener = onChunk
        pending = ByteArrayOutputStream()
        chunkBytes = (TARGET_SAMPLE_RATE * 2L * chunkMillis.coerceAtLeast(50) / 1000L)
            .toInt()
            .coerceAtLeast(1)
        maxPendingBytes = (TARGET_SAMPLE_RATE * 2L * MAX_PENDING_SECONDS).toInt()
        enabled = true
    }

    fun isRunning(): Boolean = synchronized(lock) { enabled }

    fun stop() = synchronized(lock) {
        enabled = false
        listener = null
        pending = ByteArrayOutputStream()
    }

    fun setFormat(sampleRateHz: Int, channels: Int, encodingValue: Int) = synchronized(lock) {
        if (sampleRate != sampleRateHz || channelCount != channels || encoding != encodingValue) {
            pending = ByteArrayOutputStream()
        }
        sampleRate = sampleRateHz
        channelCount = channels
        encoding = encodingValue
    }

    fun handlePcm(data: ByteArray, sampleRateHz: Int, channels: Int, encodingValue: Int) {
        if (data.isEmpty() || encodingValue != AudioFormat.ENCODING_PCM_16BIT) return
        var readyChunk: ByteArray? = null
        var callback: ((ByteArray) -> Unit)? = null
        synchronized(lock) {
            if (!enabled) return
            val effectiveRate = sampleRateHz.takeIf { it > 0 } ?: sampleRate
            val effectiveChannels = channels.takeIf { it > 0 } ?: channelCount
            if (effectiveRate <= 0 || effectiveChannels <= 0) return
            if (pending.size() + data.size > maxPendingBytes) {
                // 网络或接口卡住时丢弃旧音频，避免无限积压
                pending = ByteArrayOutputStream()
            }
            pending.write(convertTo16kMono(data, effectiveRate, effectiveChannels))
            if (pending.size() >= chunkBytes) {
                readyChunk = pending.toByteArray()
                pending = ByteArrayOutputStream()
                callback = listener
            }
        }
        readyChunk?.let { callback?.invoke(it) }
    }

    private fun convertTo16kMono(data: ByteArray, sourceRate: Int, channels: Int): ByteArray {
        val frames = data.size / 2 / channels
        if (frames <= 0) return ByteArray(0)
        val outFrames = (frames.toDouble() * TARGET_SAMPLE_RATE / sourceRate)
            .roundToInt()
            .coerceAtLeast(1)
        val out = ByteArray(outFrames * 2)
        for (i in 0 until outFrames) {
            val position = i.toDouble() * sourceRate / TARGET_SAMPLE_RATE
            val index0 = position.toInt().coerceIn(0, frames - 1)
            val index1 = (index0 + 1).coerceAtMost(frames - 1)
            val fraction = position - index0
            val sample0 = readMonoFrame(data, index0, channels)
            val sample1 = readMonoFrame(data, index1, channels)
            val sample = (sample0 + (sample1 - sample0) * fraction)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i * 2] = (sample and 0xFF).toByte()
            out[i * 2 + 1] = (sample shr 8 and 0xFF).toByte()
        }
        return out
    }

    private fun readMonoFrame(data: ByteArray, frameIndex: Int, channels: Int): Int {
        var sum = 0
        for (channel in 0 until channels) {
            val offset = (frameIndex * channels + channel) * 2
            if (offset + 1 >= data.size) break
            val low = data[offset].toInt() and 0xFF
            val high = data[offset + 1].toInt()
            sum += (high shl 8) or low
        }
        return sum / channels.coerceAtLeast(1)
    }
}
