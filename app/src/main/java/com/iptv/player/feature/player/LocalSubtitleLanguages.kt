package com.iptv.player.feature.player

import com.google.mlkit.nl.translate.TranslateLanguage
import java.util.Locale

/** 本地字幕的语言代码归一化与多语言去重规则（纯函数，便于单测）。 */
object LocalSubtitleLanguages {

    fun normalize(raw: String?): String {
        val cleaned = raw?.replace("<|", "")?.replace("|>", "")?.trim()
            ?.lowercase(Locale.ROOT).orEmpty()
        return when {
            cleaned.startsWith("zh") -> "zh"
            cleaned.startsWith("en") -> "en"
            cleaned.startsWith("ja") -> "ja"
            cleaned.startsWith("ko") -> "ko"
            cleaned.startsWith("yue") || cleaned.startsWith("can") -> "yue"
            else -> "zh"
        }
    }

    /**
     * 返回需要显示的译文语言。原文语言会被跳过，避免中文视频再显示一遍“中文译文”。
     * 最多返回 3 个目标，配合原文最多四行；默认配置只有中/英/日，正好三行。
     */
    fun targetsFor(source: String, selected: List<String>): List<String> {
        val sourceCode = normalize(source)
        return selected
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() && mlKitCode(it) != null && !sameLanguage(it, sourceCode) }
            .distinct()
            .take(3)
    }

    fun sameLanguage(target: String, source: String): Boolean {
        val normalized = target.lowercase(Locale.ROOT).substringBefore('-')
        return normalized == source || (source == "zh" && normalized == "cn")
    }

    fun mlKitCode(tag: String): String? = when (tag.trim().lowercase(Locale.ROOT)) {
        "zh", "zh-cn", "zh-tw", "cn", "chinese" -> TranslateLanguage.CHINESE
        "en", "english" -> TranslateLanguage.ENGLISH
        "ja", "jp", "japanese" -> TranslateLanguage.JAPANESE
        "ko", "kr", "korean" -> TranslateLanguage.KOREAN
        "fr", "french" -> TranslateLanguage.FRENCH
        "de", "german" -> TranslateLanguage.GERMAN
        "es", "spanish" -> TranslateLanguage.SPANISH
        else -> null
    }
}
