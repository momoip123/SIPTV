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
     * 按源语言 -> 目标语言的顺序只保留一条译文；原文永远在上。
     */
    fun targetsFor(source: String, target: String): List<String> {
        val sourceCode = normalize(source)
        val targetCode = target.trim().lowercase(Locale.ROOT)
        if (targetCode.isEmpty() || mlKitCode(targetCode) == null) return emptyList()
        if (sameLanguage(targetCode, sourceCode)) return emptyList()
        return listOf(targetCode)
    }

    fun displayName(tag: String): String = when (normalize(tag)) {
        "en" -> "英文"
        "ja" -> "日文"
        "ko" -> "韩文"
        "yue" -> "粤语"
        else -> "中文"
    }

    /** SenseVoice 的固定源语言参数；auto 交给模型自动判断。 */
    fun senseVoiceLanguage(tag: String): String = when (tag.trim().lowercase(Locale.ROOT)) {
        "zh", "zh-cn", "zh-tw", "cn" -> "zh"
        "en" -> "en"
        "ja", "jp" -> "ja"
        "ko", "kr" -> "ko"
        "yue" -> "yue"
        else -> "auto"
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
