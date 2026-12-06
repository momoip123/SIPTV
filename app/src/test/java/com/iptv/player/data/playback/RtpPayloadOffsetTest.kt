package com.iptv.player.data.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RTP 头长度计算：组播里混着各种长度的小杂包，
 * 这里任何一个越界异常都会在播放器读取线程里把进程带崩（表现为点 UDP 源闪退）。
 */
class RtpPayloadOffsetTest {

    private fun rtpPacket(csrcCount: Int = 0, payloadSize: Int = 188): ByteArray {
        val headerSize = 12 + csrcCount * 4
        val data = ByteArray(headerSize + payloadSize)
        data[0] = (0x80 or csrcCount).toByte() // version 2
        data[1] = 33.toByte()                  // MP2T payload type
        data[headerSize] = 0x47.toByte()        // TS 同步字节
        return data
    }

    @Test
    fun `plain rtp mpeg ts packet skips 12 byte header`() {
        val packet = rtpPacket()
        assertEquals(12, RtpPayloadOffset.compute(packet, packet.size))
    }

    @Test
    fun `csrc entries extend the header`() {
        val packet = rtpPacket(csrcCount = 2)
        assertEquals(20, RtpPayloadOffset.compute(packet, packet.size))
    }

    @Test
    fun `tiny datagram does not throw`() {
        val packet = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05)
        val offset = RtpPayloadOffset.compute(packet, packet.size)
        assertTrue(offset in 0..packet.size)
    }

    @Test
    fun `datagram just above header minimum does not throw`() {
        // 13 字节：正好比 RTP 最小头多 1 字节，老实现会在这里抛 IllegalArgumentException
        val packet = ByteArray(13) { 0x00.toByte() }
        packet[0] = 0x01.toByte()
        val offset = RtpPayloadOffset.compute(packet, packet.size)
        assertTrue(offset in 0..packet.size)
    }

    @Test
    fun `bare mpeg ts packet needs no strip`() {
        val packet = ByteArray(188) { 0x47.toByte() }
        assertEquals(0, RtpPayloadOffset.compute(packet, packet.size))
    }

    @Test
    fun `payload offset never exceeds datagram length`() {
        val packet = byteArrayOf(0x80.toByte(), 33.toByte(), 0.toByte(), 0.toByte())
        val offset = RtpPayloadOffset.compute(packet, packet.size)
        assertTrue(offset <= packet.size)
    }
}
