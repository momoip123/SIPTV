package com.iptv.player.feature.player

import kotlin.math.abs

/**
 * 清晰度列表的选中态必须跟随“解码器实际输出的画面尺寸”，而不是只信 TrackGroup 上一次的快照。
 * 直播 HLS/DASH 切档时 Tracks 与 VideoSize 的回调顺序并不固定，仅按 isTrackSelected
 * 会出现“画面已经是 720p，列表仍高亮 1080p”的错位。
 */
object VideoTrackMatch {

    data class Candidate(
        val id: String,
        val width: Int,
        val height: Int
    )

    /**
     * 返回应该高亮的档位 id：
     * 1. 当前选中档位的尺寸与实际画面一致时保持不变；
     * 2. 否则在同一尺寸（允许 8% 的裁剪/对齐误差）的档位里选最接近的一个；
     * 3. 没有匹配档位时保留原选中项，避免误判。
     */
    fun bestId(
        currentId: String?,
        candidates: List<Candidate>,
        videoWidth: Int,
        videoHeight: Int
    ): String? {
        if (videoWidth <= 0 || videoHeight <= 0 || candidates.size <= 1) return currentId

        val matching = candidates.filter { candidate ->
            candidate.width > 0 && candidate.height > 0 &&
                abs(candidate.width - videoWidth).toFloat() / videoWidth <= 0.08f &&
                abs(candidate.height - videoHeight).toFloat() / videoHeight <= 0.08f
        }
        if (matching.isEmpty()) return currentId
        if (matching.any { it.id == currentId }) return currentId

        return matching.minByOrNull { candidate ->
            abs(candidate.width - videoWidth) + abs(candidate.height - videoHeight)
        }?.id ?: currentId
    }
}
