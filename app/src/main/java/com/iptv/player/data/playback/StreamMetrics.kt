package com.iptv.player.data.playback

import android.net.Uri
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.util.concurrent.atomic.AtomicLong

/**
 * 播放流量的实时计量器。
 *
 * 用途：HLS/DASH 的 Format 里自带码率，但 UDP / RTP / RTSP 这类直播源几乎不带，
 * 于是改为“实测”：由 [CountingDataSource] 统计真正从网络读出的字节数，
 * 播放页按 1 秒滚动窗口换算成 kbps 显示。
 */
object StreamMetrics {

    private val bytes = AtomicLong(0)

    /** 每次开始播放 / 换台时归零，避免上一个频道的流量算到新频道头上 */
    fun reset() {
        bytes.set(0)
    }

    fun add(count: Long) {
        if (count > 0) bytes.addAndGet(count)
    }

    fun snapshot(): Long = bytes.get()
}

/** 统计读取字节数的 DataSource 包装：对上层完全透明，仅做计数 */
class CountingDataSource(private val delegate: DataSource) : DataSource {

    override fun addTransferListener(transferListener: TransferListener) =
        delegate.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long = delegate.open(dataSpec)

    override fun getUri(): Uri? = delegate.uri

    override fun getResponseHeaders(): Map<String, List<String>> = delegate.responseHeaders

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val read = delegate.read(buffer, offset, length)
        if (read > 0) StreamMetrics.add(read.toLong())
        return read
    }

    override fun close() = delegate.close()
}

class CountingDataSourceFactory(private val upstream: DataSource.Factory) : DataSource.Factory {
    override fun createDataSource(): DataSource = CountingDataSource(upstream.createDataSource())
}
