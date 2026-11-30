package com.iptv.player.core.media

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes

/** 视频流本身的 HDR 类型（来自实际轨道信息，不靠猜测） */
enum class HdrFormat {
    SDR,
    HDR10,
    HDR10_PLUS,
    DOLBY_VISION,
    HLG,
    UNKNOWN
}

data class HdrReport(
    val format: HdrFormat,
    /** 流为 HDR/DV 编码，但像素传输特性未携带 HDR 元数据（无法确认） */
    val note: String? = null
)

/**
 * 根据 Media3 暴露的真实轨道信息推断 HDR 类型：
 * - 编码字符串含 dvhe / dvh1 / dav1 / dvav → Dolby Vision
 * - ColorInfo.colorTransfer == ST2084 → HDR10 系列（HDR10 / HDR10+ 共享 PQ 传输函数）
 * - ColorInfo.colorTransfer == HLG → HLG
 * - 其他 → SDR
 *
 * 注意：Media3 的 ColorInfo.hdrStaticInfo 不解析 HDR10+ 的动态元数据（ST2094-40），
 * 因此本应用无法用公开 API 区分 HDR10 与 HDR10+，界面会明确标注这一点，不做伪造。
 */
object HdrDetection {

    fun classify(format: Format?): HdrReport {
        if (format == null) return HdrReport(HdrFormat.UNKNOWN)
        if (format.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION ||
            isDolbyVisionCodec(format.codecs)
        ) {
            return HdrReport(HdrFormat.DOLBY_VISION)
        }

        val colorInfo = format.colorInfo
        val transfer = colorInfo?.colorTransfer
        return when (transfer) {
            C.COLOR_TRANSFER_ST2084 -> HdrReport(
                format = HdrFormat.HDR10,
                note = "PQ (ST2084) 传输；HDR10+ 动态元数据无法通过公开 API 读取"
            )

            C.COLOR_TRANSFER_HLG -> HdrReport(HdrFormat.HLG)
            else -> HdrReport(HdrFormat.SDR)
        }
    }

    fun isDolbyVisionCodec(codecs: String?): Boolean {
        val value = codecs?.lowercase() ?: return false
        return listOf("dvhe", "dvh1", "dav1", "dvav", "dolby").any { value.contains(it) }
    }

    /** 供界面使用的展示名 */
    fun displayName(format: HdrFormat): String = when (format) {
        HdrFormat.SDR -> "SDR"
        HdrFormat.HDR10 -> "HDR10"
        HdrFormat.HDR10_PLUS -> "HDR10+"
        HdrFormat.DOLBY_VISION -> "Dolby Vision"
        HdrFormat.HLG -> "HLG"
        HdrFormat.UNKNOWN -> "未知"
    }
}
