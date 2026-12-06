package com.iptv.player.core.util

/**
 * 「自动更新 M3U」源的频道匹配。
 *
 * 这类源的列表地址固定、但里面每个频道的播放地址会变（token / CDN 节点轮换），
 * 刷新时如果只按地址比对，旧频道会被整批删掉再新增，收藏、历史、EPG 映射全丢。
 * 所以刷新时先按地址、再按归一化后的频道名配对，让频道 id 保持稳定。
 *
 * 抽成纯函数，便于单测覆盖。
 */
object AutoSourceMatcher {

    data class Candidate(val id: Long, val name: String, val url: String)

    /**
     * 频道名归一化：忽略大小写与全/半角空格。
     * “CCTV-1”“cctv1 ”“CCTV 1” 视为同一个频道。
     */
    fun normalizeName(name: String): String =
        name.replace(" ", "").replace("\u3000", "").lowercase()

    /**
     * 把新列表里的每一项配到旧频道上。
     *
     * @param allowNameFallback 地址对不上时是否再用频道名兜底（自动更新源才开启）
     * @return 新列表下标 -> 旧频道 id；同一个旧频道不会被匹配两次
     */
    fun match(
        existing: List<Candidate>,
        incoming: List<Candidate>,
        allowNameFallback: Boolean
    ): Map<Int, Long> {
        if (existing.isEmpty() || incoming.isEmpty()) return emptyMap()

        val byUrl = HashMap<String, ArrayDeque<Candidate>>()
        existing.forEach { byUrl.getOrPut(it.url) { ArrayDeque() }.addLast(it) }
        val byName = HashMap<String, ArrayDeque<Candidate>>()
        existing.forEach { byName.getOrPut(normalizeName(it.name)) { ArrayDeque() }.addLast(it) }

        val result = LinkedHashMap<Int, Long>()
        incoming.forEachIndexed { index, item ->
            var hit = byUrl[item.url]?.removeFirstOrNull()
            if (hit == null && allowNameFallback) {
                hit = byName[normalizeName(item.name)]?.removeFirstOrNull()
                // 名字兜底命中的也要从地址表里摘掉，避免再被别的新频道按地址重复匹配
                if (hit != null) byUrl[hit.url]?.remove(hit)
            }
            if (hit != null) result[index] = hit.id
        }
        return result
    }
}
