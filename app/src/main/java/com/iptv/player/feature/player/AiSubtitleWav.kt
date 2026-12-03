package com.iptv.player.feature.player

import java.io.ByteArrayOutputStream

/** 把 16-bit little-endian PCM 包成 WAV，供 OpenAI 兼容的语音识别接口上传。 */
internal fun pcm16ToWav(pcm: ByteArray, sampleRate: Int, channelCount: Int): ByteArray {
    val channels = channelCount.coerceAtLeast(1)
    val byteRate = sampleRate * channels * 2
    val blockAlign = channels * 2
    val out = ByteArrayOutputStream(pcm.size + 44)
    out.write(byteArrayOf(0x52, 0x49, 0x46, 0x46)) // RIFF
    out.writeIntLe(36 + pcm.size)
    out.write(byteArrayOf(0x57, 0x41, 0x56, 0x45)) // WAVE
    out.write(byteArrayOf(0x66, 0x6D, 0x74, 0x20)) // fmt 
    out.writeIntLe(16)
    out.writeShortLe(1) // PCM
    out.writeShortLe(channels)
    out.writeIntLe(sampleRate)
    out.writeIntLe(byteRate)
    out.writeShortLe(blockAlign)
    out.writeShortLe(16)
    out.write(byteArrayOf(0x64, 0x61, 0x74, 0x61)) // data
    out.writeIntLe(pcm.size)
    out.write(pcm)
    return out.toByteArray()
}

private fun ByteArrayOutputStream.writeShortLe(value: Int) {
    write(value and 0xFF)
    write(value shr 8 and 0xFF)
}

private fun ByteArrayOutputStream.writeIntLe(value: Int) {
    write(value and 0xFF)
    write(value shr 8 and 0xFF)
    write(value shr 16 and 0xFF)
    write(value shr 24 and 0xFF)
}
