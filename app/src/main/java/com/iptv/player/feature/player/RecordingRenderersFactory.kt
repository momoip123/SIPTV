package com.iptv.player.feature.player

import android.content.Context
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/** 在默认音频输出链路上挂一个 Tee，录制时旁路一份解码后的频道音频。 */
class RecordingRenderersFactory(
    context: Context,
    selector: MediaCodecSelector
) : DefaultRenderersFactory(context) {

    init {
        setMediaCodecSelector(selector)
        setEnableDecoderFallback(true)
        setExtensionRendererMode(EXTENSION_RENDERER_MODE_OFF)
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
