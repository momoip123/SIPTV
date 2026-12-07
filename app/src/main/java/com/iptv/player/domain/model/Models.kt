package com.iptv.player.domain.model

/** 直播源类型 */
enum class SourceType {
    LOCAL_FILE,
    TEXT,
    URL,
    WEB,

    /** 自动更新：定期/失效后重新下载该列表，按频道名把地址换成新的 */
    AUTO_M3U,

    /** 收音机：纯音频电台列表，只在收音机页展示 */
    RADIO
}

/** 通道类型（用于界面标签） */
enum class ChannelTab { ALL, FAVORITE, RECENT }

/** 频道排序方式 */
enum class ChannelSort { DEFAULT, NAME, GROUP, RECENT }

/** 解码方式 */
enum class DecoderMode {
    /** 自动：优先硬解，硬解不可用时回退到 FFmpeg 软解 */
    AUTO,
    HARDWARE,
    SOFTWARE,
    /** 内置 FFmpeg 软解，优先于系统解码器 */
    FFMPEG
}

/** 画面比例 */
enum class AspectRatioMode { FIT, RATIO_16_9, RATIO_4_3, FILL, ZOOM, CINEMA }

data class LiveSource(
    val id: Long,
    val name: String,
    val type: SourceType,
    val url: String?,
    val fileName: String?,
    val channelCount: Int,
    val enabled: Boolean,
    val isDefault: Boolean,
    val epgSourceId: Long?,
    val updatedAt: Long,
    /** 拉取/刷新该源时使用的 User-Agent，空表示默认 */
    val userAgent: String? = null
)

data class ChannelGroup(
    val id: Long,
    val sourceId: Long,
    val name: String,
    val channelCount: Int
)

/** 同一频道名下的一个可播放地址（线路） */
data class ChannelLine(
    val channelId: Long,
    val url: String,
    val sourceId: Long,
    val sourceName: String = "",
    val catchup: String? = null,
    val catchupSource: String? = null,
    val catchupDays: Int? = null
)

data class Channel(
    val id: Long,
    val sourceId: Long,
    val sourceName: String = "",
    val groupId: Long?,
    val groupName: String?,
    val name: String,
    val logoUrl: String?,
    val streamUrl: String,
    val tvgId: String?,
    val tvgName: String?,
    val epgChannelId: String?,
    val isFavorite: Boolean,
    val orderIndex: Int,
    /** 同名频道合并后的全部线路；单地址频道只有一条 */
    val lines: List<ChannelLine> = emptyList(),
    /** 回看方式：append / default，来自 M3U 的 catchup 属性 */
    val catchup: String? = null,
    /** 回看地址模板（catchup-source），没有时按 PLTV 默认模板拼 */
    val catchupSource: String? = null,
    /** 可回看天数（catchup-days / tvg-rec） */
    val catchupDays: Int? = null,
    /**
     * 分组是不是自动补出来的：源文件里没写分组（txt 没有 `xx,#genre#` 段、
     * m3u 没有 group-title）时，按同名频道继承或按源名补一个分类，这里为 true。
     * 分类栏排序时源文件自带的分组优先。
     */
    val groupImplicit: Boolean = false
) {
    val lineCount: Int get() = lines.size.coerceAtLeast(if (streamUrl.isNotBlank()) 1 else 0)

    /** 与 EPG 关联时使用的频道 ID：用户映射优先，其次 tvg-id */
    val resolvedEpgChannelId: String?
        get() = epgChannelId?.takeIf { it.isNotBlank() } ?: tvgId?.takeIf { it.isNotBlank() }
}

data class EpgSource(
    val id: Long,
    val name: String,
    val url: String,
    val enabled: Boolean,
    val isDefault: Boolean,
    val channelCount: Int,
    val programCount: Int,
    val updatedAt: Long
)

data class EpgChannel(
    val id: Long,
    val epgSourceId: Long,
    val channelId: String,
    val displayName: String,
    val iconUrl: String?
)

data class EpgProgram(
    val id: Long,
    val channelId: String,
    val title: String,
    val description: String?,
    val startTime: Long,
    val endTime: Long,
    val channelName: String? = null
) {
    val durationMs: Long get() = (endTime - startTime).coerceAtLeast(0)
}

data class PlaybackRecord(
    val id: Long,
    val channelId: Long,
    val channelName: String,
    val channelLogo: String?,
    val sourceId: Long?,
    val lastWatchedAt: Long,
    val watchDurationMs: Long,
    val playCount: Int
)

data class FavoriteItem(
    val channelId: Long,
    val addedAt: Long,
    val channel: Channel?
)
