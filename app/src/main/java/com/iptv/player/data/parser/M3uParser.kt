package com.iptv.player.data.parser

import com.iptv.player.data.proxy.InlineProxyLinkParser

import java.util.Locale

/**
 * M3U / M3U8 播放列表解析器。
 *
 * 说明：M3U 是播放列表格式而不是视频解码格式。解析的目的是从播放列表里取出
 * “频道名 + 实际媒体地址 + 分组 + 台标”，真正的解码交给 Media3。
 *
 * 同时兼容两种常见的 TXT 直播源写法：
 *  1) 标准 #EXTM3U：#EXTINF:-1 tvg-id="x" tvg-logo="..." group-title="央视",CCTV-1
 *  2) 简易列表：频道名,http://example.com/live.m3u8
 *  3) 带分组的 TXT：分组名,#genre# 作为分隔行，其后每一行都归入该分组
 */
class M3uParser {

    private companion object {
        const val TAG_EXTINF = "#EXTINF:"
        const val TAG_EXTGRP = "#EXTGRP:"
        const val TAG_PLAYLIST = "#EXTM3U"
        /** TXT 分组分隔行标记，形如「央视,#genre#」 */
        const val TAG_GENRE = "#genre#"

        val ATTR_REGEX = Regex("""([a-zA-Z0-9_-]+)=("([^"]*)"|'([^']*)'|([^,\s]+))""")
        val DURATION_REGEX = Regex("""^#EXTINF:(-?\d+(?:\.\d+)?)?(.*)$""")
        val URL_SCHEME_REGEX = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*://""")
    }

    fun parse(raw: String): ParsedPlaylist {
        if (raw.isBlank()) throw ParseException("内容为空")

        val lines = raw.replace("\r\n", "\n").replace('\r', '\n').lines()
        val channels = mutableListOf<ParsedChannel>()
        val seenUrls = mutableSetOf<String>()

        var pendingName: String? = null
        var pendingAttrs: Map<String, String> = emptyMap()
        var pendingGroup: String? = null
        // TXT 写法中 #genre# 分隔行声明的「当前分组」，后续频道默认归入其中
        var currentGenreGroup: String? = null

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith(TAG_PLAYLIST, ignoreCase = true) -> Unit

                line.startsWith(TAG_EXTINF, ignoreCase = true) -> {
                    val match = DURATION_REGEX.find(line)
                    val rest = match?.groupValues?.get(2) ?: line.substringAfter(',', "")
                    pendingAttrs = parseAttributes(rest)
                    pendingName = extractDisplayName(rest)
                }

                line.contains(TAG_GENRE, ignoreCase = true) -> {
                    // 「分组名,#genre#」取逗号前的文字作为分组名；也兼容「分组名 #genre#」
                    currentGenreGroup = line
                        .substringBefore(',')
                        .replace(TAG_GENRE, "", ignoreCase = true)
                        .trim()
                        .trim('"')
                        .ifBlank { null }
                    pendingName = null
                    pendingAttrs = emptyMap()
                    pendingGroup = null
                }

                line.startsWith(TAG_EXTGRP, ignoreCase = true) -> {
                    pendingGroup = line.substring(TAG_EXTGRP.length).trim().ifBlank { null }
                }

                line.startsWith("#") -> {
                    // EXTVLCOPT / EXTM3U 头等其余指令忽略
                }

                else -> {
                    val parsed = parseOneEntry(
                        line = line,
                        pendingName = pendingName,
                        pendingAttrs = pendingAttrs,
                        pendingGroup = pendingGroup ?: currentGenreGroup
                    )
                    if (parsed != null && seenUrls.add(parsed.streamUrl)) {
                        channels += parsed
                    }
                    pendingName = null
                    pendingAttrs = emptyMap()
                    pendingGroup = null
                }
            }
        }

        if (channels.isEmpty()) throw ParseException("没有解析到任何频道，请检查内容格式或地址")

        val counts = channels.mapNotNull { it.groupName }.groupingBy { it }.eachCount()
        val groups = counts.keys.map { ParsedGroup(it, counts.getValue(it)) }

        return ParsedPlaylist(channels = channels, groups = groups)
    }

    /**
     * 解析单条记录。两种可能：
     * - EXTINF 之后的地址行（pendingName 非空）
     * - "名称,地址" 或纯地址的简易文本行
     */
    private fun parseOneEntry(
        line: String,
        pendingName: String?,
        pendingAttrs: Map<String, String>,
        pendingGroup: String?
    ): ParsedChannel? {
        // 简易格式：名称,地址。
        // 地址本身可能含逗号（华为 IPTV 的 rtsp smil 地址形如
        // rtsp://ip/PLTV/.../xxx.smil?rrsip=a,rrsip=b&...），
        // 所以不能取最后一个逗号切，要找「后面整段就是一个地址」的那个逗号。
        val commaIndex = firstCommaBeforeAddress(line)
        val looksLikePair = commaIndex > 0 &&
            isChannelAddress(line.substring(commaIndex + 1).trim())
        val looksLikeUrl = isChannelAddress(line.trim())

        if (!looksLikeUrl && !looksLikePair) return null

        return when {
            looksLikePair && pendingName == null -> {
                val name = line.substring(0, commaIndex).trim().trim('"').trim()
                val url = line.substring(commaIndex + 1).trim()
                ParsedChannel(
                    name = name.ifBlank { defaultName(url) },
                    streamUrl = url,
                    groupName = pendingGroup,
                    logoUrl = null
                )
            }

            isChannelAddress(line.trim()) -> {
                val url = line.trim()
                ParsedChannel(
                    name = pendingName?.ifBlank { null } ?: defaultName(url),
                    streamUrl = url,
                    logoUrl = pendingAttrs["tvg-logo"].orEmpty().ifBlank { null },
                    groupName = pendingGroup
                        ?: pendingAttrs["group-title"].orEmpty().ifBlank { null },
                    tvgId = pendingAttrs["tvg-id"].orEmpty().ifBlank { null },
                    tvgName = pendingAttrs["tvg-name"].orEmpty().ifBlank { null },
                    catchup = pendingAttrs["catchup"].orEmpty().ifBlank { null },
                    catchupSource = pendingAttrs["catchup-source"].orEmpty().ifBlank { null },
                    catchupDays = (pendingAttrs["catchup-days"] ?: pendingAttrs["tvg-rec"])
                        .orEmpty()
                        .trim()
                        .toIntOrNull()
                )
            }

            else -> null
        }
    }

    /** 从 EXTINF 行中取出频道显示名（最后一个逗号之后） */
    private fun extractDisplayName(rest: String): String? {
        val idx = rest.lastIndexOf(',')
        if (idx < 0) return null
        return rest.substring(idx + 1).trim().ifBlank { null }
    }

    /** 解析 key="value" 形式的属性 */
    private fun parseAttributes(text: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        ATTR_REGEX.findAll(text).forEach { match ->
            val key = match.groupValues[1].lowercase(Locale.US)
            val value = match.groupValues[3].ifBlank { match.groupValues[4] }
                .ifBlank { match.groupValues[5] }
            if (value.isNotBlank()) map[key] = unescape(value)
        }
        return map
    }

    private fun unescape(value: String): String = value
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")

    /** 没有名称时用地址末尾作为频道名 */
    private fun defaultName(url: String): String {
        val realUrl = InlineProxyLinkParser.parse(url)?.targetUrl ?: url
        val path = realUrl.substringBefore('?').trimEnd('/')
        val last = path.substringAfterLast('/')
        return if (last.isBlank() || last.contains("://")) "未命名频道" else last
    }

    /** 找第一个「逗号后面整段就是地址」的位置；地址内的逗号不会被当成名称分隔符 */
    private fun firstCommaBeforeAddress(line: String): Int {
        var index = line.indexOf(',')
        while (index > 0) {
            val rest = line.substring(index + 1).trimStart()
            if (isChannelAddress(rest)) return index
            index = line.indexOf(',', index + 1)
        }
        return -1
    }

    /** 普通 URL，或 `socks5=host:port&u=rtsp://...` 这种内联代理地址 */
    private fun isChannelAddress(value: String): Boolean =
        URL_SCHEME_REGEX.containsMatchIn(value) ||
            (value.startsWith("socks5=", ignoreCase = true) && value.contains("&u=", ignoreCase = true))
}
