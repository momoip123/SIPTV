package com.iptv.player.data.matcher

/**
 * M3U 频道与 XMLTV 频道的匹配器。
 *
 * 现实中 M3U 的 `tvg-id` 经常为空、或者与 XMLTV 的 id 不是同一套命名（
 * 比如频道名是「RTHK33 香港」，XMLTV 里叫 `RTHK33` / `RTHK 33`），
 * 只靠 id 精确匹配会大量漏配。这里做分档打分：
 *
 * 1. tvg-id 与 XMLTV channel id 精确相等 —— 100
 * 2. 频道名 / tvg-name 与 XMLTV channel id 相等 —— 92
 * 3. 频道名 / tvg-name 与 XMLTV 显示名（归一化后）相等 —— 90
 * 4. 一方包含另一方 —— 50~70，并按长度占比加权
 *
 * 两个安全阀：末尾数字不同的不匹配（CCTV1 ≠ CCTV10），
 * 最高分并列且只靠包含关系时不匹配（避免把频道映射到错误节目单）。
 */
object EpgChannelMatcher {

    data class EpgChannelKey(val channelId: String, val displayName: String)

    private const val MIN_SCORE = 50

    // 正则编译放在 runCatching 里：不同 Android 版本的 ICU 引擎对字符类的宽严不一致，
    // 一旦编译失败会变成 ExceptionInInitializerError，把整个匹配器（进而播放页）带崩。
    // 失败时退回手写实现，匹配质量略降但功能不受影响。
    private val spaces: Regex? = runCatching { Regex("[\\s\\u3000]+") }.getOrNull()
    private val punct: Regex? =
        runCatching { Regex("[\\p{Punct}（）()【】《》「」『』·—–_:：,，。、]") }.getOrNull()
    private val trailingDigits: Regex? = runCatching { Regex("(\\d+)$") }.getOrNull()

    fun normalize(raw: String?): String {
        if (raw == null) return ""
        var out = raw.lowercase()
        out = spaces?.replace(out, "") ?: out.replace(" ", "").replace("\u3000", "")
        // 正则不可用时只保留字母和数字，中文、全角字符都算字母，效果等价于去标点
        out = punct?.replace(out, "") ?: out.filter { it.isLetterOrDigit() }
        return out.trim()
    }

    private fun trailingNumber(normalized: String): String? {
        trailingDigits?.let { return it.find(normalized)?.value }
        val start = normalized.indexOfLast { !it.isDigit() } + 1
        return normalized.substring(start).takeIf { it.isNotEmpty() }
    }

    private fun digitsConflict(a: String, b: String): Boolean {
        val x = trailingNumber(a) ?: return false
        val y = trailingNumber(b) ?: return false
        return x != y
    }

    /**
     * 包含关系下的编号冲突检测：若短的结尾是数字，而它在长的字符串里紧跟着还是数字，
     * 说明这是不同频道（CCTV1 vs CCTV10），不能算包含匹配。
     */
    private fun numberPrefixConflict(short: String, long: String): Boolean {
        val index = long.indexOf(short)
        if (index < 0) return false
        val next = long.getOrNull(index + short.length) ?: return false
        return short.lastOrNull()?.isDigit() == true && next.isDigit()
    }

    private fun scoreOf(
        candidate: EpgChannelKey,
        channelName: String,
        tvgId: String?,
        tvgName: String?
    ): Int? {
        val idKey = normalize(tvgId)
        val idNameKey = normalize(tvgName)
        val nameKey = normalize(channelName)
        val epgId = normalize(candidate.channelId)
        val epgName = normalize(candidate.displayName)

        if (idKey.isNotEmpty() && idKey == epgId) return 100
        if (nameKey.isNotEmpty() && nameKey == epgId) return 92
        if (idNameKey.isNotEmpty() && idNameKey == epgId) return 92
        if (nameKey.isNotEmpty() && nameKey == epgName) return 90
        if (idNameKey.isNotEmpty() && idNameKey == epgName) return 88

        // 包含关系：两边的末尾编号必须一致，否则 CCTV1 会误配到 CCTV10
        val pairs = listOf(nameKey to epgName, idNameKey to epgName)
        for ((left, right) in pairs) {
            if (left.isEmpty() || right.isEmpty()) continue
            val short = if (left.length <= right.length) left else right
            val long = if (left.length <= right.length) right else left
            if (short.length < 4) continue
            if (!long.contains(short)) continue
            if (digitsConflict(short, long)) continue
            if (numberPrefixConflict(short, long)) continue
            val ratio = short.length.toFloat() / long.length
            if (ratio < 0.45f) continue
            return 50 + (ratio * 20f).toInt().coerceAtMost(20)
        }
        return null
    }

    /**
     * @return 最佳匹配的 XMLTV channelId；无可靠匹配时返回 null
     */
    fun bestMatch(
        candidates: List<EpgChannelKey>,
        channelName: String,
        tvgId: String? = null,
        tvgName: String? = null
    ): String? {
        if (candidates.isEmpty() || channelName.isBlank()) return null
        var bestScore = 0
        var bestId: String? = null
        var tie = false
        candidates.forEach { candidate ->
            val score = scoreOf(candidate, channelName, tvgId, tvgName) ?: return@forEach
            if (score > bestScore) {
                bestScore = score
                bestId = candidate.channelId
                tie = false
            } else if (score == bestScore) {
                tie = true
            }
        }
        if (bestId == null || bestScore < MIN_SCORE) return null
        // 仅靠“包含”得到的最高分若有并列，宁可让用户手动指定
        if (tie && bestScore < 88) return null
        return bestId
    }
}
