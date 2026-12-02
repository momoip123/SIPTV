package com.iptv.player.core.media

import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import org.junit.Assert.assertEquals
import org.junit.Test

class HdrDetectionTest {

    private fun format(
        mimeType: String = MimeTypes.VIDEO_H265,
        codecs: String? = "hvc1.2.4",
        colorTransfer: Int = C.COLOR_TRANSFER_SDR
    ) = Format.Builder()
        .setSampleMimeType(mimeType)
        .setCodecs(codecs)
        .setColorInfo(
            ColorInfo.Builder()
                .setColorTransfer(colorTransfer)
                .setColorSpace(C.COLOR_SPACE_BT2020)
                .setColorRange(C.COLOR_RANGE_LIMITED)
                .build()
        )
        .build()

    @Test
    fun `pq is reported as hdr`() {
        assertEquals(
            HdrFormat.HDR10,
            HdrDetection.classify(format(colorTransfer = C.COLOR_TRANSFER_ST2084)).format
        )
    }

    @Test
    fun `hlg is reported as hdr`() {
        assertEquals(
            HdrFormat.HLG,
            HdrDetection.classify(format(colorTransfer = C.COLOR_TRANSFER_HLG)).format
        )
    }

    @Test
    fun `dolby vision codec is reported as hdr`() {
        assertEquals(
            HdrFormat.DOLBY_VISION,
            HdrDetection.classify(format(codecs = "dvhe.05.06")).format
        )
    }

    @Test
    fun `sdr stays sdr`() {
        assertEquals(HdrFormat.SDR, HdrDetection.classify(format()).format)
    }
}
