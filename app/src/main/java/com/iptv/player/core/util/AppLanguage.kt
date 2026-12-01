package com.iptv.player.core.util

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList

/**
 * 应用语言切换。
 *
 * Android 13（API 33）及以上通过系统 per-app language 生效；
 * 更低版本受系统限制无法在应用内切换，需要在界面提示（首版默认简体中文）。
 */
object AppLanguage {

    const val SYSTEM = "system"

    val supported: List<Pair<String, String>> = listOf(
        SYSTEM to "跟随系统",
        "zh-CN" to "简体中文",
        "zh-TW" to "繁體中文",
        "en" to "English",
        "ja" to "日本語",
        "ko" to "한국어",
        "fr" to "Français",
        "de" to "Deutsch",
        "es" to "Español"
    )

    fun apply(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        // 已经生效的语言不再重复设置：重复设置会触发 Activity 反复重建，界面持续闪烁
        if (currentTag(context) == tag) return
        val manager = context.getSystemService(LocaleManager::class.java) ?: return
        manager.applicationLocales = if (tag == SYSTEM) {
            LocaleList.getEmptyLocaleList()
        } else {
            LocaleList.forLanguageTags(tag)
        }
    }

    fun currentTag(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return SYSTEM
        val manager = context.getSystemService(LocaleManager::class.java) ?: return SYSTEM
        val locales = manager.applicationLocales
        return if (locales.isEmpty) SYSTEM else locales.toLanguageTags()
    }

    /** 供界面选择列表展示名称 */
    fun displayName(tag: String): String =
        supported.firstOrNull { it.first == tag }?.second ?: tag
}
