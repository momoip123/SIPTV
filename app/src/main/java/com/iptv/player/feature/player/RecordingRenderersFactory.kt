package com.iptv.player.feature.player

import android.content.Context
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.iptv.player.domain.model.DecoderMode
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory

/** 在默认音频输出链路上挂一个 Tee，录制时旁路一份解码后的频道音频。 */
class RecordingRenderersFactory(
    context: Context,
    selector: MediaCodecSelector,
    decoderMode: DecoderMode = DecoderMode.AUTO
) : NextRenderersFactory(context) {

    init {
        setMediaCodecSelector(selector)
        setEnableDecoderFallback(true)
        setExtensionRendererMode(
            when (decoderMode) {
                // 自动：平台硬解优先，平台不支持该编码时由 FFmpeg 接手
                DecoderMode.AUTO -> EXTENSION_RENDERER_MODE_ON
                // FFmpeg：FFmpeg 解码器排在平台解码器前面
                DecoderMode.FFMPEG -> EXTENSION_RENDERER_MODE_PREFER
                // 硬件 / 系统软件：不挂 FFmpeg，保证用户选择真实生效
                else -> EXTENSION_RENDERER_MODE_OFF
            }
        )
        setEnableAudioFloatOutput(false)
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink = DefaultAudioSink.Builder(context)
        .setAudioProcessors(arrayOf(TeeAudioProcessor(RecordingAudioTap)))
        .setEnableFloatOutput(false)
        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        .build()
}
