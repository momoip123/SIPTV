package com.iptv.player.feature.channel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import com.iptv.player.data.local.SettingsDataStore
import com.iptv.player.data.playback.UdpTsDataSource
import com.iptv.player.data.proxy.ProxyProfile
import com.iptv.player.data.proxy.ProxyStore
import com.iptv.player.data.proxy.ProxyType
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.PlayerSettings
import com.iptv.player.feature.player.UdpxyRewriter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient

/**
 * 频道直播画面抓帧缓存。
 *
 * 用独立、静音的 ExoPlayer 把直播流解码到 ImageReader，拿到真实节目画面；
 * 只抓当前可见频道，抓完立即释放解码器，缓存 30 秒后重新抓取。
 * 抓取失败时保留上一帧，从未成功则回退到台标。
 */
class LiveThumbnailStore(
    private val context: Context,
    private val proxyStore: ProxyStore,
    private val settingsStore: SettingsDataStore
) {

    data class CachedFrame(
        val url: String,
        val image: ImageBitmap,
        val updatedAt: Long
    )

    private val _frames = MutableStateFlow<Map<Long, ImageBitmap>>(emptyMap())
    val frames: StateFlow<Map<Long, ImageBitmap>> = _frames.asStateFlow()

    private val cache = object : LruCache<Long, CachedFrame>(32) {
        override fun entryRemoved(
            evicted: Boolean,
            key: Long,
            oldValue: CachedFrame,
            newValue: CachedFrame?
        ) {
            if (evicted) {
                _frames.update { current -> current - key }
            }
        }
    }

    private val scope = kotlinx.coroutines.CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )
    private val jobs = LinkedHashMap<Long, Job>()
    private val gate = Semaphore(3)

    /** 只请求当前可见频道；离屏任务取消，缓存未过期则跳过。 */
    fun request(channels: List<Channel>) {
        val activeIds = channels.mapTo(HashSet()) { it.id }
        synchronized(jobs) {
            val iterator = jobs.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.key !in activeIds) {
                    entry.value.cancel()
                    iterator.remove()
                }
            }
        }

        val now = SystemClock.elapsedRealtime()
        channels.forEach { channel ->
            val cached = cache.get(channel.id)
            val fresh = cached != null &&
                cached.url == channel.streamUrl &&
                now - cached.updatedAt < REFRESH_INTERVAL_MS
            if (fresh) return@forEach

            var startJob: Job? = null
            synchronized(jobs) {
                if (jobs[channel.id]?.isActive != true) {
                    val job = scope.launch(start = CoroutineStart.LAZY) {
                        try {
                            gate.withPermit {
                                val proxy = runCatching {
                                    proxyStore.proxyForSource(channel.sourceId)
                                }.getOrNull()
                                val settings = runCatching {
                                    settingsStore.playerSettings.first()
                                }.getOrDefault(PlayerSettings())
                                val frame = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                                    runInterruptible(Dispatchers.IO) {
                                        captureFrame(channel.streamUrl, proxy, settings)
                                    }
                                } ?: return@withPermit
                                cache.put(
                                    channel.id,
                                    CachedFrame(
                                        url = channel.streamUrl,
                                        image = frame,
                                        updatedAt = SystemClock.elapsedRealtime()
                                    )
                                )
                                _frames.update { it + (channel.id to frame) }
                            }
                        } finally {
                            synchronized(jobs) {
                                if (jobs[channel.id] === coroutineContext[Job]) {
                                    jobs.remove(channel.id)
                                }
                            }
                        }
                    }
                    jobs[channel.id] = job
                    startJob = job
                }
            }
            startJob?.start()
        }
    }

    fun close() {
        synchronized(jobs) {
            jobs.values.forEach { it.cancel() }
            jobs.clear()
        }
        scope.cancel()
        cache.evictAll()
        _frames.value = emptyMap()
    }

    private fun captureFrame(
        url: String,
        proxy: ProxyProfile?,
        settings: PlayerSettings
    ): ImageBitmap? {
        if (url.isBlank()) return null

        var playerThread: HandlerThread? = null
        var imageThread: HandlerThread? = null
        var playerHandler: Handler? = null
        var imageReader: ImageReader? = null
        var playerRef: AtomicReference<ExoPlayer?>? = null
        val frameRef = AtomicReference<Bitmap?>()
        val latch = CountDownLatch(1)

        try {
            playerThread = HandlerThread("iptv-thumb-player").apply { start() }
            imageThread = HandlerThread("iptv-thumb-image").apply { start() }
            playerHandler = Handler(playerThread.looper)
            val imageHandler = Handler(imageThread.looper)
            val reader = ImageReader.newInstance(
                FRAME_WIDTH,
                FRAME_HEIGHT,
                PixelFormat.RGBA_8888,
                2
            )
            imageReader = reader

            reader.setOnImageAvailableListener({ source ->
                var image: Image? = null
                try {
                    image = source.acquireLatestImage()
                    if (image != null && frameRef.get() == null) {
                        val bitmap = runCatching { image.toBitmap() }.getOrNull()
                        if (bitmap != null) {
                            frameRef.set(bitmap)
                            latch.countDown()
                        }
                    }
                } catch (_: Throwable) {
                    // 解码帧读取失败只影响当前频道，绝不能把异常抛到 HandlerThread。
                } finally {
                    runCatching { image?.close() }
                }
            }, imageHandler)

            val playerHolder = AtomicReference<ExoPlayer?>()
            playerRef = playerHolder
            playerHandler.post {
                try {
                    val player = ExoPlayer.Builder(context)
                        .setLooper(playerThread!!.looper)
                        .setLoadControl(
                            DefaultLoadControl.Builder()
                                .setBufferDurationsMs(5_000, 10_000, 1_000, 2_000)
                                .build()
                        )
                        .build()
                    playerHolder.set(player)
                    player.volume = 0f
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                    player.setVideoSurface(reader.surface)
                    player.setMediaSource(buildMediaSource(url, proxy, settings))
                    player.prepare()
                    player.playWhenReady = true
                } catch (_: Throwable) {
                    // 建源/解码失败时直接结束等待，回退台标。
                    latch.countDown()
                }
            }

            val captured = runCatching {
                latch.await(FRAME_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            }.getOrDefault(false)
            val bitmap = frameRef.get()
            if (!captured || bitmap == null) return null

            val scaled = if (bitmap.width > MAX_FRAME_WIDTH) {
                val height = (bitmap.height * (MAX_FRAME_WIDTH.toFloat() / bitmap.width))
                    .toInt()
                    .coerceAtLeast(1)
                Bitmap.createScaledBitmap(bitmap, MAX_FRAME_WIDTH, height, true).also {
                    if (it !== bitmap) bitmap.recycle()
                }
            } else {
                bitmap
            }
            return scaled.asImageBitmap()
        } catch (_: Throwable) {
            return null
        } finally {
            playerHandler?.post {
                runCatching { playerRef?.getAndSet(null)?.release() }
                runCatching { playerThread?.quitSafely() }
            }
            if (playerHandler == null) {
                runCatching { playerThread?.quitSafely() }
            }
            runCatching { imageReader?.close() }
            runCatching { imageThread?.quitSafely() }
        }
    }

    private fun buildMediaSource(
        url: String,
        proxy: ProxyProfile?,
        settings: PlayerSettings
    ): MediaSource {
        val httpProxy = proxy?.takeIf { it.type == ProxyType.HTTP }
        val route = UdpxyRewriter.rewrite(
            originalUrl = url,
            gatewayHost = httpProxy?.host,
            gatewayPort = httpProxy?.port
        )
        val effectiveUrl = route.url
        val lower = effectiveUrl.lowercase()
        val item = MediaItem.fromUri(effectiveUrl)

        if (lower.startsWith("rtsp://")) {
            return RtspMediaSource.Factory()
                .setTimeoutMs(settings.readTimeoutMs.toLong())
                .setForceUseRtpTcp(settings.rtspForceTcp || proxy != null)
                .createMediaSource(item)
        }

        if (lower.startsWith("udp://") || lower.startsWith("rtp://")) {
            return ProgressiveMediaSource.Factory(
                UdpTsDataSource.Factory(context, settings.readTimeoutMs),
                DefaultExtractorsFactory()
            ).createMediaSource(item)
        }

        val httpFactory: DataSource.Factory = when {
            // udpxy 网关本身就是 HTTP 源，不能再套一层正向代理
            route.viaUdpxy -> OkHttpDataSource.Factory(OkHttpClient())
                .setUserAgent("IPTVPlayer/1.0")

            proxy != null && (lower.startsWith("http://") || lower.startsWith("https://")) -> {
                val client = proxyStore.buildClient(
                    OkHttpClient(),
                    proxy,
                    settings.connectTimeoutMs,
                    settings.readTimeoutMs,
                    "SIPTV-Thumb"
                )
                OkHttpDataSource.Factory(client).setUserAgent("IPTVPlayer/1.0")
            }

            else -> DefaultHttpDataSource.Factory()
                .setUserAgent("IPTVPlayer/1.0")
                .setConnectTimeoutMs(settings.connectTimeoutMs)
                .setReadTimeoutMs(settings.readTimeoutMs)
        }
        return DefaultMediaSourceFactory(
            DefaultDataSource.Factory(context, httpFactory)
        ).createMediaSource(item)
    }

    private fun Image.toBitmap(): Bitmap {
        val plane = planes[0]
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val paddedWidth = if (pixelStride > 0) rowStride / pixelStride else width
        val padded = Bitmap.createBitmap(
            maxOf(paddedWidth, width),
            height,
            Bitmap.Config.ARGB_8888
        )
        padded.copyPixelsFromBuffer(plane.buffer)
        if (padded.width == width) return padded
        return Bitmap.createBitmap(padded, 0, 0, width, height).also {
            padded.recycle()
        }
    }

    companion object {
        const val REFRESH_INTERVAL_MS = 30_000L
        private const val FRAME_TIMEOUT_MS = 8_000L
        private const val LOAD_TIMEOUT_MS = 10_000L
        private const val FRAME_WIDTH = 640
        private const val FRAME_HEIGHT = 360
        private const val MAX_FRAME_WIDTH = 480
    }
}
