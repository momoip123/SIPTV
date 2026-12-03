package com.iptv.player.feature.player

import android.media.AudioFormat
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

/** 从 ExoPlayer 解码后的 PCM 中分流一份，录制频道声音，不需要 MediaProjection 或录音权限。 */
object RecordingAudioTap : TeeAudioProcessor.AudioBufferSink {

    data class CapturedAudio(
        val file: File,
        val sampleRate: Int,
        val channelCount: Int,
        val encoding: Int,
        val startedAtUs: Long
    )

    private val lock = Any()
    private var stream: FileOutputStream? = null
    private var file: File? = null
    @Volatile private var enabled = false
    private var failed = false
    private var sampleRate = 48_000
    private var channelCount = 2
    private var encoding = AudioFormat.ENCODING_PCM_16BIT
    private var bytes = 0L
    private var firstBufferUs = 0L
    private var requestedStartUs = 0L

    fun start(output: File, atUs: Long): Boolean = synchronized(lock) {
        runCatching { stream?.close() }
        stream = null
        file = output
        enabled = true
        failed = false
        bytes = 0L
        firstBufferUs = 0L
        requestedStartUs = atUs
        runCatching {
            stream = FileOutputStream(output)
            true
        }.getOrElse {
            enabled = false
            file = null
            false
        }
    }

    fun stop(): CapturedAudio? = synchronized(lock) {
        enabled = false
        runCatching { stream?.flush() }
        runCatching { stream?.close() }
        stream = null
        val capturedFile = file
        file = null
        if (failed || capturedFile == null || bytes <= 0L || !capturedFile.exists()) {
            capturedFile?.delete()
            return@synchronized null
        }
        CapturedAudio(
            file = capturedFile,
            sampleRate = sampleRate,
            channelCount = channelCount,
            encoding = encoding,
            startedAtUs = firstBufferUs.takeIf { it > 0 } ?: requestedStartUs
        )
    }

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        synchronized(lock) {
            this.sampleRate = sampleRateHz
            this.channelCount = channelCount
            this.encoding = encoding
        }
        AiSubtitleAudioTap.setFormat(sampleRateHz, channelCount, encoding)
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        // AI 字幕未开启且不在录音时直接返回，避免每个音频缓冲都复制一遍
        if (!enabled && !AiSubtitleAudioTap.isRunning()) return
        val copy = buffer.duplicate()
        val data = ByteArray(copy.remaining())
        copy.get(data)
        if (data.isEmpty()) return
        val format = synchronized(lock) {
            Triple(sampleRate, channelCount, encoding)
        }
        // AI 字幕与录音共用同一路解码后的 PCM；AI 未开启时这里会立即返回。
        AiSubtitleAudioTap.handlePcm(data, format.first, format.second, format.third)
        if (!enabled) return
        synchronized(lock) {
            if (!enabled) return
            val output = stream ?: return
            if (firstBufferUs == 0L) firstBufferUs = System.nanoTime() / 1_000
            try {
                output.write(data)
                bytes += data.size
            } catch (_: Throwable) {
                failed = true
                enabled = false
            }
        }
    }
}
