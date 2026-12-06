package com.iptv.player.data.playback

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface

/**
 * 组播 UDP 直播源的数据源（`udp://239.x.x.x:8001` / `rtp://239.x.x.x:8001`）。
 *
 * Media3 本身不提供 UDP 组播支持，但国内 IPTV 的 `udp://` 源基本都是
 * “UDP 组播 + MPEG-TS（多数还包了一层 RTP）”。这里把数据报读出来、剥掉 RTP 头，
 * 再把裸 TS 字节交给 ProgressiveMediaSource 的 TsExtractor 解析，
 * 从而让播放信息和轨道弹窗（分辨率/帧率/码率/音轨）能像常规定源一样工作。
 */
class UdpTsDataSource(
    private val context: Context? = null,
    private val timeoutMs: Int = 10_000
) : BaseDataSource(/* isNetwork = */ true) {

    /** Wi-Fi 下接收组播需要持有的锁，close 时释放 */
    private var multicastLock: WifiManager.MulticastLock? = null

    private var socket: MulticastSocket? = null
    private var currentUri: Uri? = null
    private val buffer = ByteArray(MAX_DATAGRAM)
    private val packet = DatagramPacket(buffer, buffer.size)

    /** 上一个数据报还没喂完的剩余载荷 */
    private var pending: ByteArray? = null
    private var pendingOffset = 0

    override fun getUri(): Uri? = currentUri

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        val uri = dataSpec.uri
        val host = uri.host ?: throw IOException("UDP 地址缺少主机")
        val port = if (uri.port > 0) uri.port else DEFAULT_PORT

        try {
            val created = MulticastSocket(null as InetSocketAddress?)
            created.reuseAddress = true
            created.bind(InetSocketAddress(port))
            created.soTimeout = timeoutMs
            socket = created

            val group = InetAddress.getByName(host)
            if (group.isMulticastAddress) {
                acquireMulticastLock()
                joinMulticast(created, group, port)
            }

            currentUri = uri
            pending = null
            pendingOffset = 0
            transferStarted(dataSpec)
            return C.LENGTH_UNSET.toLong()
        } catch (e: IOException) {
            closeQuietly()
            throw e
        } catch (e: RuntimeException) {
            // 端口被占用、网卡被系统回收、组播地址非法等系统异常都折算成 IO 失败
            closeQuietly()
            throw IOException("UDP 打开失败：${e.message ?: e.javaClass.simpleName}", e)
        }
    }

    private fun closeQuietly() {
        runCatching { socket?.close() }
        socket = null
        runCatching { multicastLock?.release() }
        multicastLock = null
    }

    private fun acquireMulticastLock() {
        val wifiManager = context?.applicationContext
            ?.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
        runCatching {
            multicastLock = wifiManager.createMulticastLock("iptv-udp-multicast").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    /**
     * 组播必须绑定到具体网卡才能收到包；Wi-Fi / 有线 / 移动网络的接口名各不相同，
     * 因此把所有可用接口都尝试加入一次，只要有一个成功即可。
     */
    private fun joinMulticast(socket: MulticastSocket, group: InetAddress, port: Int) {
        var joined = false
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || !iface.supportsMulticast()) continue
                runCatching {
                    socket.joinGroup(InetSocketAddress(group, port), iface)
                    joined = true
                }
            }
        }
        if (!joined) {
            // 退回到默认路由接口
            runCatching { socket.joinGroup(group) }
                .getOrElse { throw IOException("无法加入组播 ${group.hostAddress}:$port") }
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val socket = socket ?: throw IOException("UDP 数据源未打开")
        if (length == 0) return 0

        // 先把上一个数据报剩下的字节吐完
        pending?.let { rest ->
            if (pendingOffset < rest.size) {
                val count = minOf(length, rest.size - pendingOffset)
                System.arraycopy(rest, pendingOffset, buffer, offset, count)
                pendingOffset += count
                bytesTransferred(count)
                return count
            }
            pending = null
            pendingOffset = 0
        }

        while (true) {
            packet.length = this.buffer.size
            socket.receive(packet)
            val raw = this.buffer
            val rawLength = packet.length
            if (rawLength <= 0) continue

            val payloadOffset = RtpPayloadOffset.compute(raw, rawLength).coerceIn(0, rawLength)
            val payloadLength = rawLength - payloadOffset
            if (payloadLength <= 0) continue

            val count = minOf(length, payloadLength)
            System.arraycopy(raw, payloadOffset, buffer, offset, count)
            if (count < payloadLength) {
                pending = raw.copyOfRange(payloadOffset + count, rawLength)
                pendingOffset = 0
            }
            bytesTransferred(count)
            return count
        }
    }

    override fun close() {
        socket?.let { socket ->
            currentUri?.host?.let { host ->
                runCatching {
                    socket.leaveGroup(InetAddress.getByName(host))
                }
            }
            runCatching { socket.close() }
        }
        socket = null
        currentUri = null
        pending = null
        pendingOffset = 0
        runCatching { multicastLock?.release() }
        multicastLock = null
        transferEnded()
    }

    class Factory(
        private val context: Context?,
        private val timeoutMs: Int = 10_000
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = UdpTsDataSource(context, timeoutMs)
    }

    private companion object {
        const val MAX_DATAGRAM = 64 * 1024
        const val DEFAULT_PORT = 8001
    }
}


/**
 * 组播数据报的 RTP 头长度计算。
 *
 * 单独抽成纯函数是为了能单测：组播里混着各种长度的小杂包（邻居设备、扫描包），
 * 这里任何一个越界都会在播放器读取线程抛异常，最终表现为「点 UDP 源闪退」。
 */
internal object RtpPayloadOffset {

    const val RTP_HEADER_MIN = 12
    private const val MAX_HEADER = 12 + 60
    private val TS_SYNC = 0x47.toByte()

    /**
     * 判断这个数据报是否需要剥掉 RTP 头，返回负载起始偏移。
     * - RTP + MPEG-TS：剥掉 12 字节固定头（含 CSRC / 扩展时按长度跳过）
     * - 裸 MPEG-TS：起始就是 0x47 同步字节，不剥
     * - 过短/其他：返回 0，交给上层按原样处理
     */
    fun compute(data: ByteArray, length: Int): Int {
        if (length < 2 || data.size < length) return 0
        val version = (data[0].toInt() shr 6) and 0x3
        val payloadType = data[1].toInt() and 0x7f
        val looksRtp = version == 2 && payloadType == RTP_PAYLOAD_TYPE_MPEG_TS
        if (!looksRtp && data[0] != TS_SYNC) {
            // 非 RTP、也非 TS 同步：看是否为动态 payload type 的 RTP，用同步字节反推头长
            val candidate = standardHeaderLength(data, length)
            if (candidate in 8 until length && data[candidate] == TS_SYNC) return candidate
            return 0
        }
        if (data[0] == TS_SYNC) return 0
        val candidate = standardHeaderLength(data, length)
        return if (candidate in 0 until length) candidate else 0
    }

    private fun standardHeaderLength(data: ByteArray, length: Int): Int {
        // 小于一个最小 RTP 头的数据报（组播里的小杂包）整包丢弃。
        // 以前这里对 length < 13 的包做 coerceIn(12, length - 1)，上界小于下界会抛
        // IllegalArgumentException，把播放器读取线程直接带崩。
        if (length <= RTP_HEADER_MIN) return length
        val csrcCount = data[0].toInt() and 0x0F
        val hasExtension = (data[0].toInt() and 0x10) != 0
        var header = RTP_HEADER_MIN + csrcCount * 4
        if (hasExtension && header + 4 <= length) {
            val words = ((data[header + 2].toInt() and 0xFF) shl 8) or
                (data[header + 3].toInt() and 0xFF)
            header += 4 + words * 4
        }
        val maxHeader = minOf(length - 1, MAX_HEADER)
        return if (maxHeader < RTP_HEADER_MIN) length else header.coerceIn(RTP_HEADER_MIN, maxHeader)
    }

    private const val RTP_PAYLOAD_TYPE_MPEG_TS = 33 // RFC 3551: MP2T
}
