package com.iptv.player.feature.player

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer

/** 把 MediaRecorder 生成的无声 MP4 与采集到的 PCM 合成为带 AAC 音轨的 MP4。 */
object ScreenRecordMuxer {

    private const val SAMPLE_RATE = 44_100
    private const val CHANNEL_COUNT = 2
    private const val AAC_BITRATE = 128_000
    private const val TIMEOUT_US = 10_000L

    private data class AudioChunk(val data: ByteArray, val ptsUs: Long)

    fun mux(videoFile: File, pcmFile: File, audioOffsetUs: Long, outputFile: File): Boolean {
        if (!videoFile.exists() || videoFile.length() == 0L) return false
        if (!pcmFile.exists() || pcmFile.length() == 0L) return false
        val encoded = encodeAudio(pcmFile, audioOffsetUs) ?: return false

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
            while (!videoDone || audioIndex < encoded.chunks.size) {
                val videoPts = if (videoDone) Long.MAX_VALUE else ex.sampleTime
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
                        info.set(0, size, ex.sampleTime, ex.sampleFlags)
                        mx.writeSampleData(outVideo, videoBuffer, info)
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

    private data class EncodedAudio(val format: MediaFormat, val chunks: List<AudioChunk>)

    private fun encodeAudio(pcmFile: File, offsetUs: Long): EncodedAudio? {
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            SAMPLE_RATE,
            CHANNEL_COUNT
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AAC_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
        }
        val chunks = ArrayList<AudioChunk>()
        var outputFormat: MediaFormat? = null
        var inputDone = false
        var outputDone = false
        var totalSamples = 0L
        val inputBuffer = ByteArray(16 * 1024)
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
                            val read = stream.read(inputBuffer, 0, minOf(inputBuffer.size, buffer.capacity()))
                            if (read < 0) {
                                codec.queueInputBuffer(
                                    inputIndex, 0, 0,
                                    offsetUs + totalSamples * 1_000_000L / SAMPLE_RATE,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                buffer.put(inputBuffer, 0, read)
                                codec.queueInputBuffer(
                                    inputIndex, 0, read,
                                    offsetUs + totalSamples * 1_000_000L / SAMPLE_RATE,
                                    0
                                )
                                totalSamples += read / 2L / CHANNEL_COUNT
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
        return EncodedAudio(audioFormat, chunks)
    }
}
