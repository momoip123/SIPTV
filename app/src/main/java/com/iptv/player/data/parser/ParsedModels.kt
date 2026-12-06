package com.iptv.player.data.parser

/** 解析出的频道条目（尚未落库） */
data class ParsedChannel(
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val groupName: String? = null,
    val tvgId: String? = null,
    val tvgName: String? = null,
    /** 回看方式：append（默认，拼在直播地址后）/ default（模板本身就是完整地址） */
    val catchup: String? = null,
    /** 回看地址模板，支持 ${(b)yyyyMMddHHmmss} / ${(e)yyyyMMddHHmmss} 占位符 */
    val catchupSource: String? = null,
    /** 可回看天数，来自 catchup-days 或 tvg-rec */
    val catchupDays: Int? = null
)

/** 解析出的分组信息（按出现顺序） */
data class ParsedGroup(
    val name: String,
    val channelCount: Int
)

data class ParsedPlaylist(
    val channels: List<ParsedChannel>,
    val groups: List<ParsedGroup>
) {
    val groupCount: Int get() = groups.size
}

class ParseException(message: String) : Exception(message)

/** XMLTV 频道 */
data class ParsedEpgChannel(
    val channelId: String,
    val displayName: String,
    val iconUrl: String? = null
)

/** XMLTV 节目 */
data class ParsedEpgProgram(
    val channelId: String,
    val channelName: String?,
    val title: String,
    val description: String?,
    val startTime: Long,
    val endTime: Long,
    val category: String? = null
)

data class ParsedEpg(
    val channels: List<ParsedEpgChannel>,
    val programs: List<ParsedEpgProgram>
)
