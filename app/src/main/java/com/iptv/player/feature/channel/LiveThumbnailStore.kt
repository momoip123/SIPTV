package com.iptv.player.feature.channel

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.LruCache
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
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
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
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
 * 用独立、静音的 ExoPlayer 把直播流渲染到一个隐藏的 TextureView，再通过
 * TextureView.getBitmap() 取真实节目画面。相比直接把 MediaCodec 输出接到
 * ImageReader，这条链路对硬解码器和厂商实现的兼容性更好，不会因某个源
 * 解码失败把整个进程带崩。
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
    private val mainHandler = Handler(Looper.getMainLooper())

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
                                    try {
                                        runInterruptible(Dispatchers.IO) {
                                            captureFrame(channel.streamUrl, proxy, settings)
                                        }
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (_: Throwable) {
                                        null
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

    /** 强制丢弃当前可见频道的旧帧，立即重新抓取一轮。 */
    fun refresh(channels: List<Channel>) {
        if (channels.isEmpty()) return
        val ids = channels.map { it.id }
        synchronized(jobs) {
            ids.forEach { id -> jobs.remove(id)?.cancel() }
        }
        ids.forEach { cache.remove(it) }
        // 保留旧画面直到新帧抓回来，刷新时卡片不会先闪回台标。
        request(channels)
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
        val activity = context.findActivity() ?: return null
        val decor = runCatching { activity.window.decorView as? ViewGroup }.getOrNull() ?: return null

        var playerThread: HandlerThread? = null
        var playerHandler: Handler? = null
        val playerRef = AtomicReference<ExoPlayer?>()
        val textureViewRef = AtomicReference<TextureView?>()
        val surfaceRef = AtomicReference<Surface?>()
        val frameRef = AtomicReference<Bitmap?>()
        val latch = CountDownLatch(1)
        val surfaceReady = CountDownLatch(1)

        try {
            playerThread = HandlerThread("iptv-thumb-player").apply { start() }
            playerHandler = Handler(playerThread.looper)

            mainHandler.post {
                try {
                    val textureView = TextureView(activity)
                    textureView.isOpaque = false
                    textureView.alpha = 0.01f
                    textureView.importantForAccessibility =
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            try {
                                val surface = Surface(surfaceTexture)
                                surfaceRef.set(surface)
                                val thread = playerThread
                                val handler = playerHandler
                                if (thread == null || handler == null) {
                                    latch.countDown()
                                    surfaceReady.countDown()
                                    return
                                }
                                handler.post {
                                    try {
                                        val player = ExoPlayer.Builder(context)
                                            .setLooper(thread.looper)
                                            .setLoadControl(
                                                DefaultLoadControl.Builder()
                                                    .setBufferDurationsMs(
                                                        5_000, 10_000, 1_000, 2_000
                                                    )
                                                    .build()
                                            )
                                            .build()
                                        playerRef.set(player)
                                        player.volume = 0f
                                        player.trackSelectionParameters =
                                            player.trackSelectionParameters
                                                .buildUpon()
                                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                                .build()
                                        player.addListener(object : Player.Listener {
                                            override fun onRenderedFirstFrame() {
                                                mainHandler.post {
                                                    grabTextureBitmap(
                                                        textureViewRef.get(),
                                                        frameRef,
                                                        latch,
                                                        0
                                                    )
                                                }
                                            }

                                            override fun onPlayerError(error: PlaybackException) {
                                                latch.countDown()
                                            }
                                        })
                                        player.setVideoSurface(surface)
                                        player.setMediaSource(
                                            buildMediaSource(url, proxy, settings)
                                        )
                                        player.prepare()
                                        player.playWhenReady = true
                                    } catch (_: Throwable) {
                                        latch.countDown()
                                    }
                                }
                            } catch (_: Throwable) {
                                latch.countDown()
                            } finally {
                                surfaceReady.countDown()
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) = Unit

                        override fun onSurfaceTextureDestroyed(
                            surfaceTexture: SurfaceTexture
                        ): Boolean = true

                        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                    }
                    textureViewRef.set(textureView)
                    decor.addView(
                        textureView,
                        0,
                        ViewGroup.LayoutParams(FRAME_WIDTH, FRAME_HEIGHT)
                    )
                    textureView.x = 0f
                    textureView.y = 0f
                } catch (_: Throwable) {
                    latch.countDown()
                    surfaceReady.countDown()
                }
            }

            val ready = runCatching {
                surfaceReady.await(SURFACE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            }.getOrDefault(false)
            if (!ready) return null

            val captured = runCatching {
                latch.await(FRAME_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            }.getOrDefault(false)
            val bitmap = frameRef.get()
            if (!captured || bitmap == null) return null
            return bitmap.asImageBitmap()
        } catch (_: Throwable) {
            return null
        } finally {
            val handler = playerHandler
            if (handler != null) {
                handler.post {
                    runCatching { playerRef.getAndSet(null)?.release() }
                    mainHandler.post { removeCaptureView(textureViewRef, surfaceRef, decor) }
                    runCatching { playerThread?.quitSafely() }
                }
            } else {
                mainHandler.post { removeCaptureView(textureViewRef, surfaceRef, decor) }
                runCatching { playerThread?.quitSafely() }
            }
        }
    }

    private fun grabTextureBitmap(
        textureView: TextureView?,
        frameRef: AtomicReference<Bitmap?>,
        latch: CountDownLatch,
        attempt: Int
    ) {
        if (textureView == null || frameRef.get() != null) return
        val bitmap = runCatching {
            textureView.getBitmap(FRAME_WIDTH, FRAME_HEIGHT)
        }.getOrNull()
        if (bitmap != null) {
            frameRef.compareAndSet(null, bitmap)
            latch.countDown()
            return
        }
        if (attempt < 5) {
            mainHandler.postDelayed({
                grabTextureBitmap(textureView, frameRef, latch, attempt + 1)
            }, 120)
        } else {
            latch.countDown()
        }
    }

    private fun removeCaptureView(
        textureViewRef: AtomicReference<TextureView?>,
        surfaceRef: AtomicReference<Surface?>,
        decor: ViewGroup
    ) {
        val textureView = textureViewRef.getAndSet(null)
        if (textureView != null) {
            runCatching { decor.removeView(textureView) }
            runCatching { textureView.surfaceTextureListener = null }
        }
        runCatching { surfaceRef.getAndSet(null)?.release() }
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

    private fun Context.findActivity(): Activity? {
        var current: Context = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    companion object {
        const val REFRESH_INTERVAL_MS = 30_000L
        private const val FRAME_TIMEOUT_MS = 8_000L
        private const val SURFACE_TIMEOUT_MS = 3_000L
        private const val LOAD_TIMEOUT_MS = 11_000L
        private const val FRAME_WIDTH = 480
        private const val FRAME_HEIGHT = 270
    }
}
