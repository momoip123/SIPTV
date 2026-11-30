package com.iptv.player.core.media

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build

/**
 * 设备解码能力查询：用于“软件解码”选项是否可用、以及 HDR 支持判断的真实数据来源。
 */
object DecoderCapabilities {

    fun hasSoftwareVideoDecoder(): Boolean = runCatching {
        MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.any { info ->
            !info.isEncoder && isSoftwareCodec(info) && info.supportedTypes.any { it.startsWith("video/") }
        }
    }.getOrDefault(false)

    fun isSoftwareCodec(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return info.isSoftwareOnly
        }
        val name = info.name.lowercase()
        return name.startsWith("omx.google") || name.startsWith("c2.android") ||
            name.contains("software") || name.contains("sw")
    }
}
