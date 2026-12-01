package com.iptv.player.core.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * 频道卡片上的真实流信息：用一枚静音、不出画面的 ExoPlayer 探测流的
 * 视频/音频 Format（分辨率、帧率、码率、声道、编码），结果按 URL 缓存在内存里。
 * 探测不播放、不出声，只等 STATE_READY 后读取轨道信息，最多等 8 秒。
 */
@OptIn(UnstableApi::class)
object StreamProbe {

    data class Info(
        val width: Int? = null,
        val height: Int? = null,
        val frameRate: Float? = null,
        val bitrate: Long? = null,
        val videoCodec: String? = null,
        val audioCodec: String? = null,
        val audioChannels: Int? = null
    ) {
        val isEmpty: Boolean
            get() = width == null && height == null && frameRate == null &&
                bitrate == null && videoCodec == null && audioCodec == null &&
                audioChannels == null
    }

    private const val TIMEOUT_MS = 8_000L

    /** 同时最多探测两路，避免一屏卡片一起拉流把带宽占满 */
    private val gate = Semaphore(2, 2)

    private val cache = HashMap<String, Info?>()

    suspend fun probe(context: Context, url: String): Info? {
        if (url.isBlank()) return null
        synchronized(cache) { cache[url]?.let { return it } }
        val info = gate.withPermit { runProbe(context.applicationContext, url) }
        synchronized(cache) { cache[url] = info }
        return info
    }

    private suspend fun runProbe(context: Context, url: String): Info? =
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { cont ->
                val player = ExoPlayer.Builder(context).build()
                val handler = Handler(Looper.getMainLooper())
                var finished = false

                fun finish(info: Info?) {
                    if (finished) return
                    finished = true
                    handler.removeCallbacksAndMessages(null)
                    runCatching { player.release() }
                    if (cont.isActive) cont.resume(info)
                }

                fun readFormats(): Info? {
                    val video = player.videoFormat
                    val audio = player.audioFormat
                    if (video == null && audio == null) return null
                    return Info(
                        width = video?.width?.takeIf { it > 0 },
                        height = video?.height?.takeIf { it > 0 },
                        frameRate = video?.frameRate?.takeIf { it > 0f },
                        bitrate = video?.bitrate?.toLong()?.takeIf { it > 0 },
                        videoCodec = video?.let { codecLabel(it.sampleMimeType, it.codecs) },
                        audioCodec = audio?.let { codecLabel(it.sampleMimeType, it.codecs) },
                        audioChannels = audio?.channelCount?.takeIf { it > 0 }
                    )
                }

                player.addListener(object : Player.Listener {
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        finish(null)
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            readFormats()?.let { finish(it) } ?: finish(null)
                        }
                    }
                })

                runCatching {
                    player.volume = 0f
                    player.playWhenReady = false
                    player.setMediaItem(MediaItem.fromUri(url))
                    player.prepare()
                }.onFailure { finish(null) }

                handler.postDelayed({ finish(readFormats()) }, TIMEOUT_MS)
                cont.invokeOnCancellation {
                    handler.removeCallbacksAndMessages(null)
                    runCatching { player.release() }
                }
            }
        }

    /** 把 mime 或 codecs 串转成更好读的编码名（H.264 / AAC 等） */
    fun friendlyCodec(value: String?): String? {
        val raw = value?.takeIf { it.isNotBlank() } ?: return null
        // MPEG 音频按层区分：audio/mpeg-L1/L2/L3 → MP1/MP2/MP3
        if (raw.startsWith("audio/mpeg", true)) {
            return when {
                raw.contains("L1", true) -> "MP1"
                raw.contains("L2", true) -> "MP2"
                else -> "MP3"
            }
        }
        if (raw.contains("/")) return codecLabel(raw, null)
        val name = when {
            raw.startsWith("avc", true) || raw.startsWith("h264", true) -> "H.264"
            raw.startsWith("hev", true) || raw.startsWith("hvc", true) || raw.startsWith("h265", true) -> "H.265"
            raw.startsWith("av01", true) -> "AV1"
            raw.startsWith("vp9", true) -> "VP9"
            raw.startsWith("vp08", true) -> "VP8"
            raw.startsWith("mp4a", true) || raw.startsWith("aac", true) -> "AAC"
            raw.startsWith("ac-3", true) -> "AC-3"
            raw.startsWith("ec-3", true) -> "E-AC-3"
            raw.startsWith("opus", true) -> "Opus"
            raw.startsWith("flac", true) -> "FLAC"
            raw.startsWith("mp3", true) -> "MP3"
            else -> null
        }
        return name ?: raw
    }

    /** 把 mime 转成更读得懂的编码名；取不到就回落到 codecs 串 */
    private fun codecLabel(mime: String?, codecs: String?): String? {
        val name = when (mime) {
            "video/avc" -> "H.264"
            "video/hevc" -> "H.265"
            "video/av01" -> "AV1"
            "video/x-vnd.on2.vp9" -> "VP9"
            "video/x-vnd.on2.vp8" -> "VP8"
            "video/mp4v-es" -> "MPEG-4"
            "audio/mp4a-latm" -> "AAC"
            "audio/ac3" -> "AC-3"
            "audio/eac3" -> "E-AC-3"
            "audio/eac3-joc" -> "E-AC-3 JOC"
            "audio/opus" -> "Opus"
            "audio/flac" -> "FLAC"
            "audio/mpeg" -> "MP3"
            "audio/vnd.dts" -> "DTS"
            else -> null
        }
        return name ?: codecs?.takeIf { it.isNotBlank() } ?: mime
    }
}
