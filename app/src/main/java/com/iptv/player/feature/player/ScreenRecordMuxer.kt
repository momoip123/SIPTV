package com.iptv.player.feature.player

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** 把编码后的 H.264 视频与分流得到的 PCM 合成为带 AAC 音轨的 MP4。 */
object ScreenRecordMuxer {

    private const val FRAME_DURATION_US = 33_333L
    private const val AAC_BITRATE = 128_000
    private const val TIMEOUT_US = 10_000L
    private const val MAX_AUDIO_INPUT = 16 * 1024

    private data class AudioChunk(val data: ByteArray, val ptsUs: Long)
    private data class EncodedAudio(val format: MediaFormat, val chunks: List<AudioChunk>)

    fun mux(
        videoFile: File,
        pcmFile: File,
        audioOffsetUs: Long,
        sampleRate: Int,
        channelCount: Int,
        encoding: Int,
        outputFile: File
    ): Boolean {
        if (!videoFile.exists() || videoFile.length() == 0L) return false
        if (!pcmFile.exists() || pcmFile.length() == 0L) return false
        val encoded = encodeAudio(pcmFile, audioOffsetUs, sampleRate, channelCount, encoding)
            ?: return false

        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        var success = false
        return try {
            val ex = MediaExtractor()
            extractor = ex
            ex.setDataSource(videoFile.absolutePath)
            val videoTrack = (0 until ex.trackCount).firstOrNull { index ->
                ex.getTrackFormat(index).getString(MediaFormat.KEY_MIME)
                    ?.startsWith("video/") == true
            } ?: return false
            ex.selectTrack(videoTrack)
            val videoFormat = ex.getTrackFormat(videoTrack)

            val mx = MediaMuxer(
                outputFile.absolutePath,
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            )
            muxer = mx
            val outVideo = mx.addTrack(videoFormat)
            val outAudio = mx.addTrack(encoded.format)
            mx.start()

            val videoBuffer = ByteBuffer.allocateDirect(2 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            var videoDone = false
            var audioIndex = 0
            var firstSourcePts = -1L
            var previousSourcePts = -1L
            var videoIndex = 0L
            var nextVideoPts = 0L

            while (!videoDone || audioIndex < encoded.chunks.size) {
                val videoPts = if (videoDone) Long.MAX_VALUE else nextVideoPts
                val audioPts = if (audioIndex < encoded.chunks.size) {
                    encoded.chunks[audioIndex].ptsUs
                } else {
                    Long.MAX_VALUE
                }

                if (!videoDone && videoPts <= audioPts) {
                    videoBuffer.clear()
                    val size = ex.readSampleData(videoBuffer, 0)
                    if (size <= 0) {
                        videoDone = true
                    } else {
                        val sourcePts = ex.sampleTime
                        val outPts = if (firstSourcePts < 0) {
                            firstSourcePts = sourcePts
                            0L
                        } else if (sourcePts > previousSourcePts) {
                            (sourcePts - firstSourcePts).coerceAtLeast(0L)
                        } else {
                            videoIndex * FRAME_DURATION_US
                        }
                        previousSourcePts = sourcePts
                        videoIndex++
                        // MediaExtractor 的 SAMPLE_FLAG_SYNC 不能直接当 BufferInfo.flags 用，
                        // 语义上要映射成 MediaCodec 的关键帧标记，否则封装器收到的标志位含义是错的
                        val keyFrame = if (
                            ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
                        ) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                        info.set(0, size, outPts, keyFrame)
                        mx.writeSampleData(outVideo, videoBuffer, info)
                        nextVideoPts = outPts + 1
                        if (!ex.advance()) videoDone = true
                    }
                } else if (audioIndex < encoded.chunks.size) {
                    val chunk = encoded.chunks[audioIndex++]
                    info.set(0, chunk.data.size, chunk.ptsUs, 0)
                    mx.writeSampleData(outAudio, ByteBuffer.wrap(chunk.data), info)
                } else {
                    videoDone = true
                }
            }
            mx.stop()
            success = true
            true
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor?.release() }
            if (!success) outputFile.delete()
        }
    }

    private fun encodeAudio(
        pcmFile: File,
        offsetUs: Long,
        sampleRate: Int,
        channelCount: Int,
        encoding: Int
    ): EncodedAudio? {
        if (sampleRate <= 0 || channelCount <= 0) return null
        val bytesPerSample = when (encoding) {
            AudioFormat.ENCODING_PCM_16BIT -> 2
            AudioFormat.ENCODING_PCM_FLOAT -> 4
            AudioFormat.ENCODING_PCM_8BIT -> 1
            else -> return null
        }
        val frameSize = bytesPerSample * channelCount
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            sampleRate,
            channelCount
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AAC_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, MAX_AUDIO_INPUT)
        }
        val chunks = ArrayList<AudioChunk>()
        var outputFormat: MediaFormat? = null
        var inputDone = false
        var outputDone = false
        var totalSamples = 0L
        val inputBuffer = ByteArray(MAX_AUDIO_INPUT)
        val bufferInfo = MediaCodec.BufferInfo()
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            FileInputStream(pcmFile).use { stream ->
                while (!outputDone) {
                    if (!inputDone) {
                        val inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                        if (inputIndex >= 0) {
                            val buffer = codec.getInputBuffer(inputIndex)!!
                            buffer.clear()
                            val maxBytes = minOf(MAX_AUDIO_INPUT, buffer.capacity())
                            val maxFrames = maxBytes / frameSize
                            if (maxFrames <= 0) {
                                codec.queueInputBuffer(
                                    inputIndex, 0, 0,
                                    offsetUs + totalSamples * 1_000_000L / sampleRate,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val read = stream.read(inputBuffer, 0, maxFrames * frameSize)
                                if (read < 0) {
                                    codec.queueInputBuffer(
                                        inputIndex, 0, 0,
                                        offsetUs + totalSamples * 1_000_000L / sampleRate,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    inputDone = true
                                } else {
                                    val frames = read / frameSize
                                    val validBytes = frames * frameSize
                                    if (frames > 0) {
                                        if (encoding == AudioFormat.ENCODING_PCM_16BIT) {
                                            buffer.put(inputBuffer, 0, validBytes)
                                        } else {
                                            val converted = ByteArray(frames * channelCount * 2)
                                            writePcm16(inputBuffer, frames * channelCount, encoding, converted)
                                            buffer.put(converted)
                                        }
                                        codec.queueInputBuffer(
                                            inputIndex,
                                            0,
                                            frames * channelCount * 2,
                                            offsetUs + totalSamples * 1_000_000L / sampleRate,
                                            0
                                        )
                                        totalSamples += frames
                                    } else {
                                        codec.queueInputBuffer(inputIndex, 0, 0, 0, 0)
                                    }
                                }
                            }
                        }
                    }

                    val outputIndex = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                    when {
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            outputFormat = codec.outputFormat
                        }
                        outputIndex >= 0 -> {
                            val buffer = codec.getOutputBuffer(outputIndex)!!
                            if (bufferInfo.size > 0 &&
                                bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0
                            ) {
                                val data = ByteArray(bufferInfo.size)
                                buffer.position(bufferInfo.offset)
                                buffer.get(data, 0, bufferInfo.size)
                                chunks.add(AudioChunk(data, bufferInfo.presentationTimeUs))
                            }
                            codec.releaseOutputBuffer(outputIndex, false)
                            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            return null
        }
        runCatching { codec.stop() }
        runCatching { codec.release() }
        val audioFormat = outputFormat ?: return null
        if (chunks.isEmpty()) return null
        return EncodedAudio(audioFormat, chunks)
    }

    private fun writePcm16(source: ByteArray, sampleCount: Int, encoding: Int, output: ByteArray) {
        when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val floats = ByteBuffer.wrap(source, 0, sampleCount * 4)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asFloatBuffer()
                for (i in 0 until sampleCount) {
                    val value = (floats.get().coerceIn(-1f, 1f) * 32767f).roundToInt()
                    output[i * 2] = value.toByte()
                    output[i * 2 + 1] = (value shr 8).toByte()
                }
            }
            AudioFormat.ENCODING_PCM_8BIT -> {
                for (i in 0 until sampleCount) {
                    val value = ((source[i].toInt() and 0xFF) - 128) * 256
                    output[i * 2] = value.toByte()
                    output[i * 2 + 1] = (value shr 8).toByte()
                }
            }
        }
    }
}
