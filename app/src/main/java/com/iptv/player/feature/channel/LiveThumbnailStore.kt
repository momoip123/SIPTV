package com.iptv.player.feature.channel

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.iptv.player.domain.model.Channel
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 频道实时画面抓帧缓存。
 *
 * M3U 源只提供 tvg-logo，没有预览图；这里对当前可见频道按需从流里抓一帧，
 * 缓存 30 秒后重新抓取。抓取失败时保留上一帧，从未成功则回退到台标。
 */
class LiveThumbnailStore {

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
        SupervisorJob() + Dispatchers.IO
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
                                val frame = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                                    runInterruptible(Dispatchers.IO) {
                                        loadFrame(channel.streamUrl)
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

    private fun loadFrame(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        var retriever: MediaMetadataRetriever? = null
        return try {
            retriever = MediaMetadataRetriever()
            retriever.setDataSource(url)
            val bitmap = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(-1, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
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
            scaled.asImageBitmap()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever?.release() }
        }
    }

    companion object {
        const val REFRESH_INTERVAL_MS = 30_000L
        private const val LOAD_TIMEOUT_MS = 15_000L
        private const val MAX_FRAME_WIDTH = 480
    }
}
