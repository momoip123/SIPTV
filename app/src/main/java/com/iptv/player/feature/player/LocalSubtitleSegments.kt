package com.iptv.player.feature.player

/**
 * 把 SenseVoice 返回的连续文本按标点切成短句。
 *
 * 实时字幕只显示“正在说的这一句”，避免整段话越滚越长；
 * 一句话里如果有逗号、句号、问号等，就拆成多条依次显示。
 */
object LocalSubtitleSegments {

    private val breakChars = setOf(
        '。', '！', '？', '；', '，', '、',
        '.', '!', '?', ';', ','
    )

    fun split(text: String): List<String> {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        var start = 0
        for (index in cleaned.indices) {
            if (cleaned[index] !in breakChars) continue
            val piece = cleaned.substring(start, index + 1).trim()
            if (piece.isNotEmpty()) result += piece
            start = index + 1
        }
        val tail = cleaned.substring(start).trim()
        if (tail.isNotEmpty()) result += tail
        return result
    }

    /** 实时识别时只取最后一句，避免把前面说过的话重复拼在字幕里。 */
    fun latest(text: String): String = split(text).lastOrNull().orEmpty()

    /** 去掉句子末尾标点，字幕更干净；问号、感叹号保留语气。 */
    fun display(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return trimmed
        val last = trimmed.last()
        return if (last == '，' || last == ',' || last == '、') {
            trimmed.dropLast(1).trimEnd()
        } else {
            trimmed
        }
    }
}
