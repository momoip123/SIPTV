package com.iptv.player.feature.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream

/** 通过 MediaProjection 捕获本机播放声音，写成 16-bit PCM 临时文件。 */
@RequiresApi(Build.VERSION_CODES.Q)
class PlaybackAudioCapture(
    private val context: Context,
    private val projection: MediaProjection
) {
    private val sampleRate = 44_100
    private val channelCount = 2
    private var audioRecord: AudioRecord? = null
    private var thread: Thread? = null
    @Volatile private var running = false
    var startedAtUs: Long = 0L
        private set

    fun start(outputFile: File): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) return false

        return runCatching {
            val captureConfig = AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                .build()
            val record = AudioRecord.Builder()
                .setAudioFormat(format)
                .setBufferSizeInBytes(minBuffer * 2)
                .setAudioPlaybackCaptureConfig(captureConfig)
                .build()
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                return false
            }
            val stream = FileOutputStream(outputFile)
            try {
                audioRecord = record
                record.startRecording()
                startedAtUs = System.nanoTime() / 1_000
                running = true
                thread = Thread {
                    val buffer = ShortArray(minBuffer / 2)
                    val bytes = ByteArray(buffer.size * 2)
                    try {
                        while (running) {
                            val read = record.read(buffer, 0, buffer.size)
                            if (read == AudioRecord.ERROR_DEAD_OBJECT) break
                            if (read <= 0) continue
                            var index = 0
                            for (i in 0 until read) {
                                val value = buffer[i].toInt()
                                bytes[index++] = value.toByte()
                                bytes[index++] = (value shr 8).toByte()
                            }
                            stream.write(bytes, 0, index)
                        }
                    } catch (_: Throwable) {
                        // 录制停止或设备不支持时静默结束
                    } finally {
                        runCatching { stream.close() }
                    }
                }.apply { name = "SIPTV-AudioCapture"; start() }
            } catch (t: Throwable) {
                running = false
                runCatching { record.stop() }
                runCatching { record.release() }
                runCatching { stream.close() }
                audioRecord = null
                return false
            }
            true
        }.getOrDefault(false)
    }

    fun stop() {
        running = false
        runCatching { audioRecord?.stop() }
        runCatching { thread?.join(1000) }
        thread = null
        runCatching { audioRecord?.release() }
        audioRecord = null
    }
}
